package com.luxxcas.tickhub.ui
/**
 * Trigger history list. Displays statuses, timings and errors; owns multi-selection UI state through HistoryPageController.
 */

import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.util.tFormat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.data.TriggerLog
import com.luxxcas.tickhub.data.TriggerStatus
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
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
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// DateTimeFormatter 线程安全，可跨重组/后台线程复用，替代非线程安全的 SimpleDateFormat
private val fmt: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
private fun formatEpoch(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(fmt)

class HistoryScreenState {
    var multiSelect by mutableStateOf(false)
    var selectedIds by mutableStateOf(setOf<String>())
}

/** Owns history-page UI state plus its top-bar actions and content. */
class HistoryPageController(val vm: HistoryViewModel) {
    val state = HistoryScreenState()

    fun resetTransientState() {
        state.multiSelect = false
        state.selectedIds = emptySet()
    }

    @Composable
    fun TopBarActions() {
        val logs by vm.logs.collectAsState()
        val selectedLogIds = remember(state.selectedIds, logs) {
            state.selectedIds.filter { id -> logs.any { it.id == id } }.toSet()
        }
        HistoryTopBarActions(
            state = state,
            logs = logs,
            selectedLogIds = selectedLogIds,
            onDeleteLogs = { ids -> ids.forEach { vm.deleteLog(it) } },
        )
    }

    @Composable
    fun Content(scrollBehavior: ScrollBehavior, contentPadding: PaddingValues, onScrolled: (Boolean) -> Unit) {
        HistoryScreen(
            vm = vm,
            state = state,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            onScrolled = onScrolled,
        )
    }
}

@Composable
fun rememberHistoryPageController(vm: HistoryViewModel): HistoryPageController =
    remember(vm) { HistoryPageController(vm) }

@Composable
fun HistoryTopBarActions(
    state: HistoryScreenState,
    logs: List<TriggerLog>,
    selectedLogIds: Set<String>,
    onDeleteLogs: (Set<String>) -> Unit,
) {
    if (!state.multiSelect) {
        if (logs.isNotEmpty()) {
            GlassBarAction(
                onClick = { state.multiSelect = true; state.selectedIds = emptySet() },
                description = t("多选"),
            ) {
                Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
            }
        }
        return
    }
    GlassBarAction(
        onClick = { state.selectedIds = if (selectedLogIds.size == logs.size) emptySet() else logs.map { it.id }.toSet() },
        description = t("全选"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
    }
    GlassBarAction(
        onClick = { onDeleteLogs(selectedLogIds); state.selectedIds = emptySet(); state.multiSelect = false },
        description = t("删除"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Delete.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
    }
    GlassBarAction(
        onClick = { state.multiSelect = false; state.selectedIds = emptySet() },
        description = t("取消"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Close1.toImageVector(), contentDescription = null, modifier = Modifier.size(28.dp), tint = MiuixTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun HistoryScreen(
    vm: HistoryViewModel,
    state: HistoryScreenState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onScrolled: (Boolean) -> Unit,
) {
    val logs by vm.logs.collectAsState()
    val runningExecutions by vm.runningExecutions.collectAsState()
    // 只有存在在途任务时才按秒刷新计时；离开记录页或任务结束后立即停止，空闲零唤醒。
    val hasTracking = logs.any { it.tracking }
    val nowMs by produceState(initialValue = System.currentTimeMillis(), hasTracking) {
        if (!hasTracking) return@produceState
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    // 选中集合随 logs 收敛：已删除记录残留的 id 不再算进全选判断与批量删除
    val selectedLogIds by remember(logs, state.selectedIds) {
        derivedStateOf { state.selectedIds.filter { id -> logs.any { it.id == id } }.toSet() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(listState.canScrollBackward) { onScrolled(listState.canScrollBackward) }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                overscrollEffect = null,
                state = listState,
                contentPadding = contentPadding,
            ) {
                item {
                    // Official SmallTitle matches every other section header:
                    // subtitle style, onBackgroundVariant color, 28.dp/8.dp inset.
                    SmallTitle(text = t("最近 ") + "${logs.size}" + t(" 条记录"))
                    if (logs.isEmpty()) {
                        Text(
                            t("还没有触发记录，创建规则到点后会显示在这里"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 28.dp),
                        )
                    }
                }
                items(logs, key = { it.id }) { log ->
                    SelectableCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        onClick = {
                            // Single haptic is owned by SelectableCard.
                            if (state.multiSelect) {
                                state.selectedIds = if (selectedLogIds.contains(log.id)) state.selectedIds - log.id else state.selectedIds + log.id
                            }
                        },
                        onSelect = { sel ->
                            state.multiSelect = true
                            state.selectedIds = if (sel) state.selectedIds + log.id else state.selectedIds - log.id
                        },
                        selected = selectedLogIds.contains(log.id),
                        selectionMode = state.multiSelect,
                        cardHeight = TickHubCardSpec.HistoryRowHeight,
                        // history is timeline-ordered: no drag handle passed, so cards never
                        // enter SelectableCard's dragging/dim state (长按只滑动不拖拽)
                        content = { LogCardContent(log, nowMs, runningExecutions) }
                    )
                }
            }
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = contentPadding,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
}

@Composable
private fun LogCardContent(
    log: TriggerLog,
    nowMs: Long,
    runningExecutions: Map<String, Long>,
) {
    val (label, color) = if (log.tracking) {
        t("执行中") to MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else when (log.status) {
        TriggerStatus.SUCCESS -> t("成功") to MiuixTheme.colorScheme.primary
        TriggerStatus.MAKEUP -> t("补触发") to MiuixTheme.colorScheme.primary
        TriggerStatus.FAILED -> t("失败") to MiuixTheme.colorScheme.error
        TriggerStatus.SKIPPED -> t("跳过") to MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val durationText = when {
        log.tracking -> {
            // 运行中按触发起点逐秒显示；与 RunTrackerWorker 已落盘的 live elapsed 取较大值，
            // 避免 GitHub run 尚未出现时只显示省略号。
            val sec = runningDurationSeconds(
                firedAt = log.firedAt,
                durationMs = log.durationMs,
                nowMs = nowMs,
                runningExecutions = runningExecutions,
                executionKey = if (log.isManual) log.id else log.ruleId,
            )
            if (sec > 0L) t("耗时 ") + formatDuration(sec) else t("耗时 ") + "…"
        }
        log.durationMs > 0 -> t("耗时 ") + formatDuration(log.durationMs / 1000)
        else -> null
    }
    val names = log.workflowNames.ifEmpty { listOfNotNull(log.workflowName.takeIf { it.isNotBlank() }) }
    val repoShort = log.repoFullName.split("/").lastOrNull() ?: log.repoFullName
    val errorText = log.errorKey?.let { tFormat(it, log.errorArgs) }
        ?: log.errorMessage?.let { t(it) }

    // Four distinct rows: workflow name, repository name, planned time, actual time.
    // Unified card language (TickHubCardSpec): fixed height, vertically centered
    // content (equal top/bottom whitespace), 4.dp line gap, single-line ellipsis.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(TickHubCardSpec.InsidePadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            CardTitle(
                if (names.isEmpty()) t("工作流") else names.joinToString(t("、")),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.padding(horizontal = 8.dp))
            CardTitle(label, color = color)
        }
        Spacer(Modifier.height(TickHubCardSpec.TitleToSummary))
        if (errorText != null) {
            CardSummary(errorText, color = MiuixTheme.colorScheme.error)
        } else {
            CardSummary(repoShort)
        }
        Spacer(Modifier.height(TickHubCardSpec.TitleToSummary))
        CardSummary(t("计划：") + formatEpoch(log.plannedAt))
        Spacer(Modifier.height(TickHubCardSpec.TitleToSummary))
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            log.firedAt?.let {
                CardSummary(
                    t("实际：") + formatEpoch(it),
                    modifier = Modifier.weight(1f),
                )
            } ?: Spacer(Modifier.weight(1f))
            durationText?.let { CardSummary(it, color = MiuixTheme.colorScheme.primary) }
        }
    }
}

/**
 * Elapsed seconds for a running trigger: prefer the wall-clock time since it fired,
 * fall back to the running-execution map, and never go below the worker's persisted
 * live elapsed. Returns 0 only when no start time is known yet.
 */
internal fun runningDurationSeconds(
    firedAt: Long?,
    durationMs: Long,
    nowMs: Long,
    runningExecutions: Map<String, Long>,
    executionKey: String,
): Long {
    val start = firedAt ?: runningExecutions[executionKey]
    val liveSec = start?.let { (nowMs - it).coerceAtLeast(0L) / 1000 } ?: 0L
    return maxOf(liveSec, durationMs / 1000)
}

/** mm:ss duration shown on trigger history cards (both running and finished). */
internal fun formatDuration(seconds: Long): String {
    val s = seconds.coerceAtLeast(0L)
    return "${(s / 60).toString().padStart(2, '0')}m${(s % 60).toString().padStart(2, '0')}s"
}
