package com.luxxcas.tickhub.repository
import androidx.datastore.preferences.core.edit

import androidx.datastore.preferences.core.MutablePreferences
import com.luxxcas.tickhub.data.RepoItem
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.ScanSnapshot
import com.luxxcas.tickhub.data.WorkflowItem
import com.luxxcas.tickhub.network.ApiResult
import com.luxxcas.tickhub.network.GitHubApi
import com.luxxcas.tickhub.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Repository/workflow scanning, selection state and rule pruning on upstream changes. */
class ScanRepository(
    private val store: TickHubDataStore,
    private val settings: SettingsStore,
    private val api: GitHubApi,
) {
    private val k = TickHubDataStore.Keys

    // 有限并发读取各仓库工作流：请求总数不变，只缩短多仓库场景的等待；
    // 4 路是 GitHub 认证 API 的安全并发度，避免触发二级限流。
    private val workflowReads = Semaphore(4)

    val snapshot = store.decodeFlow(k.SNAPSHOT, ScanSnapshot(), "snapshot") {
        store.json.decodeFromString<ScanSnapshot>(it)
    }

    suspend fun getSnapshotOnce(): ScanSnapshot = snapshot.first()

    suspend fun setSelected(workflowId: Long, selected: Boolean) {
        store.dataStore.edit { prefs ->
            val current = store.readSnapshot(prefs)
            val workflows = current.workflows.map {
                if (it.id == workflowId) it.copy(selected = selected) else it
            }
            val repos = current.repos.map { repo ->
                val wfs = workflows.filter { it.repoId == repo.id }
                repo.copy(managed = wfs.any { it.selected })
            }
            prefs[k.SNAPSHOT] = store.json.encodeToString(current.copy(workflows = workflows, repos = repos))
            if (!selected) {
                val selectedIds = workflows.filter { it.selected }.map { it.id }.toSet()
                prefs[k.RULES] = store.json.encodeToString(pruneRulesToSurvivingWorkflows(prefs, selectedIds))
            }
        }
    }

    suspend fun setManaged(repoId: Long, managed: Boolean) {
        store.dataStore.edit { prefs ->
            val current = store.readSnapshot(prefs)
            val updated = current.copy(
                repos = current.repos.map { if (it.id == repoId) it.copy(managed = managed) else it },
                workflows = current.workflows.map {
                    if (it.repoId == repoId) it.copy(selected = managed) else it
                }
            )
            prefs[k.SNAPSHOT] = store.json.encodeToString(updated)
            if (!managed) {
                val selectedIds = updated.workflows.filter { it.selected }.map { it.id }.toSet()
                prefs[k.RULES] = store.json.encodeToString(pruneRulesToSurvivingWorkflows(prefs, selectedIds))
            }
        }
    }

    suspend fun removeRepo(repoId: Long) {
        store.dataStore.edit { prefs ->
            val current = store.readSnapshot(prefs)
            val wfIds = current.workflows.filter { it.repoId == repoId }.map { it.id }
            prefs[k.SNAPSHOT] = store.json.encodeToString(
                current.copy(
                    repos = current.repos.filterNot { it.id == repoId },
                    workflows = current.workflows.filterNot { it.repoId == repoId }
                )
            )
            prefs[k.RULES] = store.json.encodeToString(
                store.readRules(prefs).filter { rule ->
                    rule.resolvedWorkflowIds().none { it in wfIds }
                }
            )
        }
    }

    /** Light pull-to-refresh: profile + managed repos only (no full enumeration). */
    suspend fun refreshManaged(token: String): ApiResult<Int> {
        var failures = 0
        when (val user = api.getCurrentUser(token)) {
            is ApiResult.Success -> settings.saveUser(user.data.login, user.data.avatarUrl)
            is ApiResult.Error -> {
                if (user.isUnauthorized) return user
                failures++
            }
        }
        val current = snapshot.first()
        val managedRepos = current.repos.filter { it.managed }
        if (managedRepos.isEmpty()) return ApiResult.Success(failures)

        val prevWf = current.workflows.associateBy { it.id }
        val refreshed = current.workflows.toMutableList()
        val successfulRepoIds = mutableSetOf<Long>()
        // 有限并发 + awaitAll 保持与 managedRepos 相同的顺序，合并语义不变。
        val wfResults: List<Pair<RepoItem, ApiResult<List<WorkflowItem>>>> = coroutineScope {
            managedRepos.map { repo ->
                async(Dispatchers.IO) {
                    workflowReads.withPermit {
                        Pair(repo, api.listWorkflows(token, repo.owner, repo.name))
                    }
                }
            }.awaitAll()
        }
        for ((repo, wfResult) in wfResults) {
            when (wfResult) {
                is ApiResult.Success -> {
                    successfulRepoIds.add(repo.id)
                    refreshed.removeAll { it.repoId == repo.id }
                    wfResult.data.forEach { wf ->
                        refreshed.add(wf.copy(repoId = repo.id, selected = prevWf[wf.id]?.selected ?: false))
                    }
                }
                is ApiResult.Error -> {
                    if (wfResult.isUnauthorized) return wfResult
                    failures++
                }
            }
        }
        store.dataStore.edit { prefs ->
            // Use latest.repos as base so selection/managed changes made during
            // the network calls are preserved, not overwritten by stale repo data.
            val latest = store.readSnapshot(prefs)
            persistFetched(prefs, latest.repos, refreshed, successfulRepoIds, updateLastScan = false)
        }
        return ApiResult.Success(failures)
    }

    /** Full scan preserving existing selection/managed state. */
    suspend fun scan(token: String): ApiResult<Int> {
        when (val reposResult = api.listOwnRepos(token)) {
            is ApiResult.Error -> return reposResult
            is ApiResult.Success -> {
                val freshRepos = reposResult.data
                val previous = snapshot.first()
                val prevWfState = previous.workflows.associateBy { it.id }
                val mergedRepos = mutableListOf<RepoItem>()
                val mergedWorkflows = mutableListOf<WorkflowItem>()
                val successfulRepoIds = mutableSetOf<Long>()
                var failures = 0

                // 有限并发读取工作流，结果按 freshRepos 顺序返回，合并顺序与串行版一致。
                val wfResults: List<Pair<RepoItem, ApiResult<List<WorkflowItem>>>> = coroutineScope {
                    freshRepos.map { repo ->
                        async(Dispatchers.IO) {
                            workflowReads.withPermit {
                                Pair(repo, api.listWorkflows(token, repo.owner, repo.name))
                            }
                        }
                    }.awaitAll()
                }
                for (repo in freshRepos) {
                    mergedRepos.add(repo.copy(managed = previous.repos.firstOrNull { it.id == repo.id }?.managed ?: false))
                }
                for ((repo, wfResult) in wfResults) {
                    when (wfResult) {
                        is ApiResult.Success -> {
                            successfulRepoIds.add(repo.id)
                            wfResult.data.forEach { wf ->
                                mergedWorkflows.add(wf.copy(
                                    repoId = repo.id,
                                    selected = prevWfState[wf.id]?.selected ?: false
                                ))
                            }
                        }
                        is ApiResult.Error -> {
                            // Failure is NOT proof of deletion: keep previous items
                            // so rules/alarms stay valid through transient errors.
                            failures++
                            previous.workflows.filter { it.repoId == repo.id }.forEach { old ->
                                mergedWorkflows.add(old)
                            }
                        }
                    }
                }
                store.dataStore.edit { prefs ->
                    persistFetched(prefs, mergedRepos, mergedWorkflows, successfulRepoIds, updateLastScan = true)
                }
                return ApiResult.Success(failures)
            }
        }
    }

    /** Shared merge + rule cleanup for scan() and refreshManaged(). */
    private fun persistFetched(
        prefs: MutablePreferences,
        baseRepos: List<RepoItem>,
        fetchedWorkflows: List<WorkflowItem>,
        successfulRepoIds: Set<Long>,
        updateLastScan: Boolean,
    ) {
        val latest = store.readSnapshot(prefs)
        val latestRepo = latest.repos.associateBy { it.id }
        val latestWf = latest.workflows.associateBy { it.id }
        val workflows = fetchedWorkflows.map { w ->
            // Respect selections made while network calls were in flight.
            w.copy(selected = latestWf[w.id]?.selected ?: w.selected)
        }
        val repos = baseRepos.map { r ->
            val managed = latestRepo[r.id]?.managed ?: r.managed
            val hasWorkflows = workflows.any { it.repoId == r.id }
            // A repo whose workflows were successfully read but are now empty
            // cannot stay managed.
            r.copy(managed = managed && (r.id !in successfulRepoIds || hasWorkflows))
        }
        val now = System.currentTimeMillis()
        prefs[k.SNAPSHOT] = store.json.encodeToString(ScanSnapshot(repos, workflows, now))
        if (updateLastScan) prefs[k.LAST_SCAN_AT] = now

        // Workflows missing from a SUCCESSFULLY fetched repo were really deleted.
        // Workflows kept due to a network failure are never treated as deleted.
        val survivingIds = workflows.map { it.id }.toSet()
        prefs[k.RULES] = store.json.encodeToString(
            syncRuleRepoNames(pruneRulesToSurvivingWorkflows(prefs, survivingIds), repos)
        )
    }

    private fun pruneRulesToSurvivingWorkflows(prefs: MutablePreferences, survivingIds: Set<Long>): List<Rule> =
        store.readRules(prefs).mapNotNull { rule ->
            val allIds = rule.resolvedWorkflowIds()
            val keptIds = allIds.filter { it in survivingIds }
            if (keptIds.isEmpty()) return@mapNotNull null
            // Names must be indexed by position in the ORIGINAL id list; indexing
            // by keptIds would misalign names after an earlier workflow is deleted.
            val keptNames = keptIds.map { id ->
                rule.workflowNames.getOrNull(allIds.indexOf(id)) ?: rule.workflowName
            }
            rule.copy(
                workflowId = 0L,
                workflowIds = keptIds,
                workflowName = keptNames.firstOrNull().orEmpty(),
                workflowNames = keptNames
            )
        }

    /** Sync rule repoFullName by repoId after a remote rename; logs only repoId (private names are sensitive). */
    private fun syncRuleRepoNames(rules: List<Rule>, repos: List<RepoItem>): List<Rule> {
        val updated = RepositoryPure.syncRuleRepoNames(rules, repos)
        rules.zip(updated).forEach { (old, new) ->
            if (old.repoFullName != new.repoFullName) {
                AppLogger.i("Repo", "rule repo ${old.repoId} full name updated")
            }
        }
        return updated
    }
}
