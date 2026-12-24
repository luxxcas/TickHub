package com.luxxcas.tickhub.ui
/**
 * Repository management screen and its PageController: scan, manage, select workflows and trigger runs.
 */

import top.yukonga.miuix.kmp.basic.Card
import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.util.tFormat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.data.RepoItem
import com.luxxcas.tickhub.data.ScanSnapshot
import com.luxxcas.tickhub.data.WorkflowItem
import com.luxxcas.tickhub.util.Haptics
import sh.calvin.reorderable.ReorderableItem
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.MultiSelect
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** UI-only state hoisted to the main shell so the top bar and content share it. */
class ReposScreenState {
    var multiSelect by mutableStateOf(false)
    var selectedRepoIds by mutableStateOf(setOf<Long>())
    var expandedRepo by mutableStateOf<Long?>(null)
    var confirmWf by mutableStateOf<Pair<String, WorkflowItem>?>(null)
}

@Composable
fun rememberReposScreenState(): ReposScreenState = remember { ReposScreenState() }

/**
 * Page-level controller. UI state, top-bar actions and content stay together;
 * the main shell only routes to them.
 */
class ReposPageController(val vm: RepoViewModel) {
    val state = ReposScreenState()

    fun resetTransientState() {
        state.multiSelect = false
        state.selectedRepoIds = emptySet()
        state.expandedRepo = null
        state.confirmWf = null
    }

    @Composable
    fun TopBarActions() {
        val snapshot by vm.snapshot.collectAsState(initial = ScanSnapshot())
        ReposTopBarActions(
            state = state,
            repos = snapshot.repos,
            onRemoveRepo = { vm.removeRepo(it) },
        )
    }

    @Composable
    fun Content(scrollBehavior: ScrollBehavior, contentPadding: PaddingValues, onScrolled: (Boolean) -> Unit) {
        ReposScreen(
            vm = vm,
            state = state,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            onScrolled = onScrolled,
        )
    }
}

@Composable
fun rememberReposPageController(vm: RepoViewModel): ReposPageController =
    remember(vm) { ReposPageController(vm) }

/** Top-bar actions belong to the page, but the glass bar itself lives in the single shell. */
@Composable
fun ReposTopBarActions(
    state: ReposScreenState,
    repos: List<RepoItem>,
    onRemoveRepo: (Long) -> Unit,
) {
    if (!state.multiSelect) {
        if (repos.isNotEmpty()) {
            GlassBarAction(
                onClick = { state.multiSelect = true; state.selectedRepoIds = emptySet() },
                description = t("多选"),
            ) {
                Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null)
            }
        }
        return
    }
    GlassBarAction(
        onClick = {
            state.selectedRepoIds = if (state.selectedRepoIds.size == repos.size) {
                emptySet()
            } else repos.map { it.id }.toSet()
        },
        description = t("全选"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null)
    }
    GlassBarAction(
        onClick = {
            state.selectedRepoIds.forEach(onRemoveRepo)
            state.selectedRepoIds = emptySet()
            state.multiSelect = false
        },
        description = t("删除"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Delete.toImageVector(), contentDescription = null)
    }
    GlassBarAction(
        onClick = { state.multiSelect = false; state.selectedRepoIds = emptySet() },
        description = t("取消"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Close1.toImageVector(), contentDescription = null)
    }
}

@Composable
fun ReposScreen(
    vm: RepoViewModel,
    state: ReposScreenState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onScrolled: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    fun haptic() = Haptics.tick(context)
    val snapshot by vm.snapshot.collectAsState(initial = ScanSnapshot())
    val user by vm.loggedInUser.collectAsState(initial = null)
    val avatar by vm.avatarUrl.collectAsState(initial = null)
    val repoState by vm.repo.collectAsState()
    val refreshing by vm.refreshing.collectAsState()

    val orders by vm.orders.collectAsState()
    val savedOrder = orders["repos"] ?: emptyList()
    var localOrder by remember(savedOrder) { mutableStateOf<List<String>?>(null) }
    val repos by remember(snapshot.repos, savedOrder) {
        derivedStateOf {
            val ordered = vm.applyOrder(snapshot.repos, savedOrder) { it.id.toString() }
            val override = localOrder
            if (override.isNullOrEmpty()) ordered
            else {
                val byId = ordered.associateBy { it.id.toString() }
                override.mapNotNull { byId[it] } + ordered.filter { it.id.toString() !in override }
            }
        }
    }
    val lazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(lazyListState.canScrollBackward) { onScrolled(lazyListState.canScrollBackward) }
    val reorderState = sh.calvin.reorderable.rememberReorderableLazyListState(lazyListState) { from, to ->
        if (to.index != 0 && from.index != 0 && repos.isNotEmpty()) {
            val source = (from.index - 1).coerceIn(0, repos.lastIndex)
            val target = (to.index - 1).coerceIn(0, repos.lastIndex)
            if (source != target) {
                val newIds = repos.toMutableList().apply {
                    add(target, removeAt(source))
                }.map { it.id.toString() }
                localOrder = newIds
                haptic()
                vm.saveOrder("repos", newIds)
            }
        }
    }

    ConfirmDialog(
        show = state.confirmWf != null,
        title = t("确认立即触发"),
        text = state.confirmWf?.let { (_, wf) ->
            t("将立即触发工作流「") + wf.name + t("」，确定继续？")
        } ?: "",
        confirmLabel = t("确认触发"),
        onConfirm = {
            state.confirmWf?.let { (fullName, wf) ->
                vm.triggerWorkflowNow(fullName, wf.id, wf.name)
            }
            state.confirmWf = null
        },
        onDismiss = { state.confirmWf = null },
    )

    Column(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        PullToRefresh(
            isRefreshing = refreshing,
            onRefresh = { haptic(); vm.refreshProfile() },
            pullToRefreshState = rememberPullToRefreshState(),
            topAppBarScrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            refreshTexts = listOf(t("下拉刷新工作流"), t("松开刷新工作流"), t("正在刷新…"), t("刷新完成")),
        ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    overscrollEffect = null,
                    state = lazyListState,
                    contentPadding = contentPadding,
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 14.dp)) {
                            AvatarImage(url = avatar, name = user ?: "?")
                            Spacer(Modifier.padding(8.dp))
                            Text(user ?: t("未登录"), style = MiuixTheme.textStyles.headline1)
                        }
                        AppButton(
                            onClick = { vm.scanRepos() },
                            enabled = !repoState.scanning,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(t("扫描仓库与工作流"))
                            if (repoState.scanning) {
                                Spacer(Modifier.padding(4.dp))
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            }
                        }
                        repoState.message?.let {
                            Text(
                                t(it),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        repoState.messageKey?.let { k ->
                            Text(
                                tFormat(k, repoState.messageArgs),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        repoState.errorKey?.let {
                            Text(
                                tFormat(it, repoState.errorArgs),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.error,
                            )
                        } ?: repoState.error?.let {
                            Text(
                                t(it),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                        Text(
                            t("已纳管 ") + "${snapshot.workflows.count { it.selected }}" + t(" 个工作流 / ") +
                                "${snapshot.repos.size}" + t(" 个仓库"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 28.dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                    items(repos, key = { it.id }) { repo ->
                        ReorderableItem(reorderState, key = repo.id) { isDragging ->
                            val wfs = snapshot.workflows.filter { it.repoId == repo.id && it.state == "active" }
                            SelectableCard(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                onClick = {
                                    if (!state.multiSelect) {
                                        state.expandedRepo = if (state.expandedRepo == repo.id) null else repo.id
                                        haptic()
                                    } else {
                                        haptic()
                                        state.selectedRepoIds = if (state.selectedRepoIds.contains(repo.id)) state.selectedRepoIds - repo.id else state.selectedRepoIds + repo.id
                                    }
                                },
                                onSelect = { sel ->
                                    state.multiSelect = true
                                    state.selectedRepoIds = if (sel) state.selectedRepoIds + repo.id else state.selectedRepoIds - repo.id
                                },
                                selected = state.selectedRepoIds.contains(repo.id),
                                selectionMode = state.multiSelect,
                                dragging = isDragging,
                                dragHandle = with(this) {
                                    Modifier.longPressDraggableHandle(
                                        onDragStarted = { haptic() },
                                        onDragStopped = { haptic() },
                                    )
                                },
                                content = {
                                    RepoCardContent(
                                        repoName = repo.name,
                                        private = repo.private,
                                        managed = repo.managed,
                                        workflows = wfs,
                                        expanded = state.expandedRepo == repo.id,
                                        selectedIds = wfs.filter { it.selected }.map { it.id }.toSet(),
                                        onManagedChange = { vm.toggleManaged(repo.id, it) },
                                        onWorkflowToggle = { id, checked -> vm.toggleWorkflow(id, checked) },
                                        onTriggerWorkflow = { wf -> state.confirmWf = repo.fullName to wf },
                                        selectionMode = state.multiSelect,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
}

@Composable
private fun RepoCardContent(
    repoName: String,
    private: Boolean,
    managed: Boolean,
    workflows: List<WorkflowItem>,
    expanded: Boolean,
    selectedIds: Set<Long>,
    onManagedChange: (Boolean) -> Unit,
    onWorkflowToggle: (Long, Boolean) -> Unit,
    onTriggerWorkflow: (WorkflowItem) -> Unit,
    selectionMode: Boolean = false,
) {
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        endActions = {
            Text(
                t("纳管"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically),
            )
            AppSwitch(
                checked = managed,
                onCheckedChange = onManagedChange,
                description = t("纳管"),
            )
        },
        bottomAction = if (expanded) {
            {
                Column {
                    Spacer(Modifier.height(4.dp))
                    workflows.forEach { wf ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            AppCheckbox(
                                checked = selectedIds.contains(wf.id),
                                onCheckedChange = { onWorkflowToggle(wf.id, it) },
                            )
                            Spacer(Modifier.padding(horizontal = 8.dp))
                            Text(
                                wf.name,
                                style = MiuixTheme.textStyles.body2,
                                modifier = Modifier.weight(1f),
                            )
                            ActionText(
                                text = t("立即触发"),
                                onClick = { onTriggerWorkflow(wf) },
                            )
                        }
                    }
                }
            }
        } else null,
    ) {
        Text(
            repoName,
            style = MiuixTheme.textStyles.headline1.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
            maxLines = if (selectionMode) 1 else 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "${if (private) t("私有") else t("公开")} · ${selectedIds.size}/${workflows.size}" + t(" 工作流"),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}
