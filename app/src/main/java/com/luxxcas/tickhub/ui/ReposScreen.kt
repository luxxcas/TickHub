package com.luxxcas.tickhub.ui
/**
 * Repository management screen and its PageController: scan, manage, select workflows and trigger runs.
 */

import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.util.tFormat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import com.luxxcas.tickhub.data.RepoItem
import com.luxxcas.tickhub.data.WorkflowItem
import com.luxxcas.tickhub.util.Haptics
import sh.calvin.reorderable.ReorderableItem
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.PullToRefreshState
import top.yukonga.miuix.kmp.basic.RefreshState
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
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
        val snapshot by vm.snapshot.collectAsState()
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
                Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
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
        Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
    }
    GlassBarAction(
        onClick = {
            state.selectedRepoIds.forEach(onRemoveRepo)
            state.selectedRepoIds = emptySet()
            state.multiSelect = false
        },
        description = t("删除"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Delete.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
    }
    GlassBarAction(
        onClick = { state.multiSelect = false; state.selectedRepoIds = emptySet() },
        description = t("取消"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Close1.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun ReposScreen(
    vm: RepoViewModel,
    state: ReposScreenState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onScrolled: (Boolean) -> Unit,
) {
    fun haptic() = Haptics.tick()
    val snapshot by vm.snapshot.collectAsState()
    val user by vm.loggedInUser.collectAsState()
    val avatar by vm.avatarUrl.collectAsState()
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
    // 预分组：避免每个仓库卡在组合时都全量 filter 一遍 workflows。
    val workflowsByRepo = remember(snapshot.workflows) {
        snapshot.workflows.filter { it.state == "active" }.groupBy { it.repoId }
    }
    val lazyListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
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
            pullToRefreshState = pullToRefreshState,
            topAppBarScrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            refreshTexts = listOf(t("下拉刷新工作流"), t("松开刷新工作流"), t("正在刷新…"), t("刷新完成")),
        ) {
            Box {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().reposScrollEndHaptic(pullToRefreshState, refreshing),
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
                            val wfs = workflowsByRepo[repo.id].orEmpty()
                            SelectableCard(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                onClick = {
                                    // Single haptic is owned by SelectableCard.
                                    if (!state.multiSelect) {
                                        state.expandedRepo = if (state.expandedRepo == repo.id) null else repo.id
                                    } else {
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
                                cardHeight = if (state.expandedRepo == repo.id) null else TickHubCardSpec.CompactRowHeight,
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
                                    )
                                },
                            )
                        }
                    }
                }
                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(lazyListState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    trackPadding = contentPadding,
                    topAppBarScrollBehavior = scrollBehavior,
                )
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
) {
    // Unified card language (TickHubCardSpec): fixed collapsed height, official
    // 16.dp padding, headline1 Medium title, body2 summary, single-line ellipsis.
    // Expanding workflows intentionally grows the card only vertically by rows.
    val summaryText = "${if (private) t("私有") else t("公开")} · ${selectedIds.size}/${workflows.size}" + t(" 工作流")
    if (expanded) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TickHubCardSpec.CompactRowHeight)
                .padding(TickHubCardSpec.InsidePadding),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    CardTitle(repoName)
                    Spacer(Modifier.height(TickHubCardSpec.TitleToSummary))
                    CardSummary(summaryText)
                }
                Spacer(Modifier.padding(horizontal = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardSummary(t("纳管"), modifier = Modifier.padding(end = 8.dp))
                    AppSwitch(checked = managed, onCheckedChange = onManagedChange, description = t("纳管"))
                }
            }
            Spacer(Modifier.height(TickHubCardSpec.SummaryToBottom + 8.dp))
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
                    CardSummary(wf.name, modifier = Modifier.weight(1f))
                    ActionText(text = t("立即触发"), onClick = { onTriggerWorkflow(wf) })
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TickHubCardSpec.CompactRowHeight)
                .padding(TickHubCardSpec.InsidePadding),
        ) {
            Column(modifier = Modifier.fillMaxWidth().align(Alignment.CenterStart)) {
                CardTitle(
                    repoName,
                    modifier = Modifier.padding(end = TickHubCardSpec.SwitchAreaWidth),
                )
                Spacer(Modifier.height(TickHubCardSpec.TitleToSummary))
                CardSummary(summaryText)
            }
            // No text below the switch: center it vertically in the card.
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardSummary(t("纳管"), modifier = Modifier.padding(end = 8.dp))
                AppSwitch(checked = managed, onCheckedChange = onManagedChange, description = t("纳管"))
            }
        }
    }
}

private const val BOUNDARY_RESET_DP = 96

/**
 * Miuix 官方 `scrollEndHaptic()` 的仓库页兼容实现。
 *
 * 触发阈值与 `TextHandleMove` 事件完全沿用官方 `ScrollEndHaptic.kt`
 * （由 TickHubHapticFeedback 统一路由到全局唯一触感），针对仓库页的
 * `PullToRefresh` 组合做了三点修正：
 * 1. 状态重置从 `onPreScroll` 移到 `onPostScroll`：官方实现的状态重置会被
 *    PullToRefresh 在 Refreshing / RefreshComplete 时消费掉，导致刷新后卡在
 *    边界态、再也不振；子级先于 PullToRefresh 收到 `onPostScroll`，不受影响。
 * 2. 只有内容向「离开边界」方向滚动超过 [BOUNDARY_RESET_DP] 才重新武装：
 *    避免轻微回滚一点再朝边界滑就重复触发（官方 1px 阈值过于敏感）。
 * 3. 下拉刷新期间（isRefreshing / refreshState != Idle）直接禁用边界触感；
 *    实测下拉刷新时父级 PullToRefresh 已消费 fling 速度，子级 available.y = 0，
 *    本实现不会叠加触顶反馈，顶部下拉的触感由 PullToRefresh 官方阈值触感负责。
 */
@Composable
private fun Modifier.reposScrollEndHaptic(
    pullToRefreshState: PullToRefreshState,
    isRefreshing: Boolean,
): Modifier {
    val currentHaptic = rememberUpdatedState(LocalHapticFeedback.current)
    val resetPx = with(LocalDensity.current) { BOUNDARY_RESET_DP.dp.toPx() }
    // 0 = Idle, 1 = TopBoundaryHit, 2 = BottomBoundaryHit
    val boundary = remember { mutableIntStateOf(0) }
    val awayFromBoundary = remember { mutableFloatStateOf(0f) }
    val connection = remember(pullToRefreshState, isRefreshing, resetPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val dy = consumed.y
                // Compose nested scroll 与指针位移同号：dy > 0 = 手指下滑（看上面的内容），
                // dy < 0 = 手指上滑（看下面的内容）。
                when (boundary.intValue) {
                    // 触顶后，只有手指上滑（dy < 0）离开顶部足够距离才重新武装。
                    1 -> {
                        if (dy < 0f) awayFromBoundary.floatValue -= dy
                        else if (dy > 0f) awayFromBoundary.floatValue = 0f
                    }
                    // 触底后，只有手指下滑（dy > 0）离开底部足够距离才重新武装。
                    2 -> {
                        if (dy > 0f) awayFromBoundary.floatValue += dy
                        else if (dy < 0f) awayFromBoundary.floatValue = 0f
                    }
                }
                if (awayFromBoundary.floatValue >= resetPx) {
                    boundary.intValue = 0
                    awayFromBoundary.floatValue = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // 与下拉刷新互斥：刷新中直接禁用边界触感。
                if (isRefreshing ||
                    pullToRefreshState.refreshState != RefreshState.Idle ||
                    pullToRefreshState.fullDragProgress > 0f
                ) return Velocity.Zero
                val consumedLittle = abs(consumed.y) < 25f
                if (available.y > 1f && consumedLittle && boundary.intValue != 1) {
                    currentHaptic.value.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    boundary.intValue = 1
                    awayFromBoundary.floatValue = 0f
                } else if (available.y < -1f && consumedLittle && boundary.intValue != 2) {
                    currentHaptic.value.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    boundary.intValue = 2
                    awayFromBoundary.floatValue = 0f
                }
                return Velocity.Zero
            }
        }
    }
    return this.nestedScroll(connection)
}
