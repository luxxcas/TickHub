package com.luxxcas.tickhub.ui
/**
 * Trigger history list. Displays statuses, timings and errors; owns multi-selection UI state through HistoryPageController.
 */

import top.yukonga.miuix.kmp.basic.Card
import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.util.tFormat

import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.data.TriggerLog
import com.luxxcas.tickhub.data.TriggerStatus
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.MultiSelect
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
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

@Composable
fun rememberHistoryScreenState(): HistoryScreenState = remember { HistoryScreenState() }

/** Owns history-page UI state plus its top-bar actions and content. */
class HistoryPageController(val vm: HistoryViewModel) {
    val state = HistoryScreenState()

    fun resetTransientState() {
        state.multiSelect = false
        state.selectedIds = emptySet()
    }

    @Composable
    fun TopBarActions() {
        val logs by vm.logs.collectAsState(initial = emptyList())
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
                Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null)
            }
        }
        return
    }
    GlassBarAction(
        onClick = { state.selectedIds = if (selectedLogIds.size == logs.size) emptySet() else logs.map { it.id }.toSet() },
        description = t("全选"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(), contentDescription = null)
    }
    GlassBarAction(
        onClick = { onDeleteLogs(selectedLogIds); state.selectedIds = emptySet(); state.multiSelect = false },
        description = t("删除"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Delete.toImageVector(), contentDescription = null)
    }
    GlassBarAction(
        onClick = { state.multiSelect = false; state.selectedIds = emptySet() },
        description = t("取消"),
    ) {
        Icon(imageVector = MiuixIcons.Symbol.Close1.toImageVector(), contentDescription = null)
    }
}

@Composable
fun HistoryScreen(
    vm: HistoryViewModel,
    state: HistoryScreenState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onScrolled: (Boolean) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val logs by vm.logs.collectAsState(initial = emptyList())
    // 选中集合随 logs 收敛：已删除记录残留的 id 不再算进全选判断与批量删除
    val selectedLogIds by remember(logs, state.selectedIds) {
        derivedStateOf { state.selectedIds.filter { id -> logs.any { it.id == id } }.toSet() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(listState.canScrollBackward) { onScrolled(listState.canScrollBackward) }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                state = listState,
                contentPadding = contentPadding,
            ) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(t("最近 ") + "${logs.size}" + t(" 条记录"), style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(start = 28.dp))
                    Spacer(Modifier.height(12.dp))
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
                            if (state.multiSelect) {
                                com.luxxcas.tickhub.util.Haptics.tick(context)
                                state.selectedIds = if (selectedLogIds.contains(log.id)) state.selectedIds - log.id else state.selectedIds + log.id
                            }
                        },
                        onSelect = { sel ->
                            state.multiSelect = true
                            state.selectedIds = if (sel) state.selectedIds + log.id else state.selectedIds - log.id
                        },
                        selected = selectedLogIds.contains(log.id),
                        selectionMode = state.multiSelect,
                        // history is timeline-ordered: no drag handle passed, so cards never
                        // enter SelectableCard's dragging/dim state (长按只滑动不拖拽)
                        content = { LogCardContent(log) }
                    )
                }
            }
        }
}

@Composable
private fun LogCardContent(log: TriggerLog) {
    val (label, color) = if (log.tracking) {
        t("执行中") to MiuixTheme.colorScheme.secondary
    } else when (log.status) {
        TriggerStatus.SUCCESS -> t("成功") to MiuixTheme.colorScheme.primary
        TriggerStatus.MAKEUP -> t("补触发") to MiuixTheme.colorScheme.primary
        TriggerStatus.FAILED -> t("失败") to MiuixTheme.colorScheme.error
        TriggerStatus.SKIPPED -> t("跳过") to MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val durationText = when {
        log.tracking -> t("耗时 ") + "…"
        log.durationMs > 0 -> {
            val sec = log.durationMs / 1000
            t("耗时 ") + "${(sec / 60).toString().padStart(2, '0')}m${(sec % 60).toString().padStart(2, '0')}s"
        }
        else -> null
    }
    BasicComponent(modifier = Modifier.fillMaxWidth()) {
        val names = log.workflowNames.ifEmpty { listOfNotNull(log.workflowName.takeIf { it.isNotBlank() }) }
        // Status shares the top edge with the large title; duration shares the
        // bottom edge with the "实际：…" footnote in the row below.
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.Top,
        ) {
            Text(
                if (names.isEmpty()) t("工作流") else names.joinToString(t("、")),
                style = MiuixTheme.textStyles.headline1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.padding(horizontal = 8.dp))
            Text(label, color = color, style = MiuixTheme.textStyles.headline1)
        }
        if (log.repoFullName.isNotBlank()) {
            Text(
                log.repoFullName.split("/").lastOrNull() ?: log.repoFullName,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            t("计划：") + formatEpoch(log.plannedAt),
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.Bottom,
        ) {
            log.firedAt?.let {
                Text(
                    t("实际：") + formatEpoch(it),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                )
            } ?: Spacer(Modifier.weight(1f))
            durationText?.let {
                Text(
                    it,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
        }
        log.errorMessage?.let {
            val shown = if (log.errorKey != null) tFormat(log.errorKey!!, log.errorArgs) else t(it)
            Text(shown, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.error)
        }
    }
}
