package com.luxxcas.tickhub.ui
/**
 * Rule list screen and PageController: grouping, enable/disable, reorder, multi-select, edit and manual trigger.
 */

import com.luxxcas.tickhub.util.t

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.MultiSelect
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.data.RuleType
import com.luxxcas.tickhub.domain.RuleEngine
import com.luxxcas.tickhub.util.Haptics
import sh.calvin.reorderable.ReorderableItem

class RulesScreenState {
    var multiSelect by mutableStateOf(false)
    var selectedIds by mutableStateOf(setOf<String>())
    var confirmTrigger by mutableStateOf<Rule?>(null)
}

@Composable
fun rememberRulesScreenState(): RulesScreenState = remember { RulesScreenState() }

/** Owns rule-page UI state plus its top-bar actions and content. */
class RulesPageController(
    val vm: RuleViewModel,
    val repoVm: RepoViewModel,
) {
    val state = RulesScreenState()
    var onCreateRule: () -> Unit = {}

    fun resetTransientState() {
        state.multiSelect = false
        state.selectedIds = emptySet()
        state.confirmTrigger = null
    }

    @Composable
    fun TopBarActions() {
        val rules by vm.rules.collectAsState(initial = emptyList())
        val snapshot by repoVm.snapshot.collectAsState(initial = com.luxxcas.tickhub.data.ScanSnapshot())
        RulesTopBarActions(
            state = state,
            rules = rules,
            canCreateRule = snapshot.workflows.any { it.selected },
            onCreateRule = { onCreateRule() },
            onDeleteRules = { ids -> ids.forEach { vm.deleteRule(it) } },
        )
    }

    @Composable
    fun Content(
        scrollBehavior: ScrollBehavior,
        contentPadding: PaddingValues,
        onEditRule: (Rule) -> Unit,
    ) {
        RulesScreen(
            vm = vm,
            state = state,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            onEditRule = onEditRule,
        )
    }
}

@Composable
fun rememberRulesPageController(
    vm: RuleViewModel,
    repoVm: RepoViewModel,
): RulesPageController = remember(vm, repoVm) { RulesPageController(vm, repoVm) }

@Composable
fun RulesTopBarActions(
    state: RulesScreenState,
    rules: List<Rule>,
    canCreateRule: Boolean,
    onCreateRule: () -> Unit,
    onDeleteRules: (Set<String>) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    if (state.multiSelect) {
        IconButton(onClick = {
            Haptics.tick(context)
            state.selectedIds = if (state.selectedIds.size == rules.size) emptySet() else rules.map { it.id }.toSet()
        }) {
            Icon(
                imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(),
                contentDescription = t("全选"),
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
        IconButton(onClick = {
            Haptics.tick(context)
            onDeleteRules(state.selectedIds)
            state.selectedIds = emptySet()
            state.multiSelect = false
        }) {
            Icon(
                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                contentDescription = t("删除"),
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
        IconButton(onClick = {
            Haptics.tick(context)
            state.multiSelect = false
            state.selectedIds = emptySet()
        }) {
            Icon(
                imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                contentDescription = t("取消"),
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
    } else {
        IconButton(
            onClick = {
                Haptics.tick(context)
                state.multiSelect = true
                state.selectedIds = emptySet()
            },
            enabled = rules.isNotEmpty(),
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.MultiSelect.toImageVector(),
                contentDescription = t("多选"),
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
        val newRuleLabel = t("新建规则")
        IconButton(
            onClick = { Haptics.tick(context); onCreateRule() },
            enabled = canCreateRule,
            modifier = Modifier.semantics { contentDescription = newRuleLabel },
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                contentDescription = newRuleLabel,
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
fun RulesScreen(
    vm: RuleViewModel,
    state: RulesScreenState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onEditRule: (Rule) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val rules by vm.rules.collectAsState(initial = emptyList())
    val snapshot by vm.snapshot.collectAsState(initial = com.luxxcas.tickhub.data.ScanSnapshot())
    val running by vm.runningExecutions.collectAsState(initial = emptyMap())
    val showExec by vm.showExecutionStatusFlow.collectAsState()

    val orders by vm.orders.collectAsState()
    val savedRuleOrder = orders["rules"] ?: emptyList()
    val savedRepoOrder = orders["repos"] ?: emptyList()
    // 本地拖拽顺序只在 DataStore 回写前临时覆盖；savedRuleOrder 一变 remember
    // 自动失效，不再用 LaunchedEffect 把 Flow 数据镜像进 mutableState。
    var localOrder by remember(savedRuleOrder) { mutableStateOf<List<String>?>(null) }
    val orderedRules by remember(rules, savedRuleOrder) {
        derivedStateOf {
            val ordered = vm.applyOrder(rules, savedRuleOrder) { it.id }
            val override = localOrder
            if (override.isNullOrEmpty()) ordered
            else {
                val byId = ordered.associateBy { it.id }
                override.mapNotNull { byId[it] } + ordered.filter { it.id !in override }
            }
        }
    }
    // 分组 key 用 repoId（老数据回退 fullName），避免不同 owner 的同名仓库被合并；
    // fullName 只用来显示短名。
    fun groupKeyOf(rule: com.luxxcas.tickhub.data.Rule): String =
        if (rule.repoId != 0L) "id:${rule.repoId}" else "name:${rule.repoFullName}"

    @Composable
    fun groupNameOf(rule: com.luxxcas.tickhub.data.Rule): String =
        rule.repoFullName.split("/").lastOrNull().takeUnless { it.isNullOrBlank() } ?: t("未分类")

    // remember 包裹：避免每次重组生成新的 List 实例导致下游 groups 反复重算
    val repoKeyOrder = remember(snapshot.repos, savedRepoOrder) {
        vm.applyOrder(snapshot.repos, savedRepoOrder) { it.id.toString() }
            .map { "id:${it.id}" }
    }

    // Group rules by repo, ordered by the repo page's saved order.
    // Each group gets its OWN LazyColumn + Reorderable state, so a card physically
    // cannot leave its group — no cross-group ghost animation at all.
    val groups = remember(orderedRules, repoKeyOrder) {
        val g = linkedMapOf<String, List<com.luxxcas.tickhub.data.Rule>>()
        val raw = orderedRules.groupBy { groupKeyOf(it) }
        repoKeyOrder.forEach { raw[it]?.let { v -> g[it] = v } }
        raw.forEach { (k, v) -> if (!g.containsKey(k)) g[k] = v }
        g
    }

    val selectedWorkflows = snapshot.workflows.filter { it.selected }

    ConfirmDialog(
        show = state.confirmTrigger != null,
        title = t("确认立即触发"),
        text = state.confirmTrigger?.let { ruleToTrigger ->
            t("将立即触发「") + ruleToTrigger.workflowNames.joinToString(t("、")).ifBlank { ruleToTrigger.workflowName } + t("」，确定继续？")
        } ?: "",
        confirmLabel = t("确认触发"),
        onConfirm = {
            state.confirmTrigger?.let { vm.triggerNow(it) }
            state.confirmTrigger = null
        },
        onDismiss = { state.confirmTrigger = null },
    )

    // LazyColumn's nested-scroll reaches the shell's collapsing TopAppBar.
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
            item {
                if (selectedWorkflows.isEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        t("请先在「仓库」页勾选要纳管的工作流，再来创建规则"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(12.dp))
                } else if (rules.isEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        t("还没有规则，点击右上角 ＋ 新建规则"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
            groups.forEach { (_, groupRules) ->
                item(key = "header_${groupRules.first().id}") {
                    // SmallTitle's own 16.dp horizontal inset matches the card's
                    // BasicComponent inset, so section titles and card text align.
                    SmallTitle(
                        text = groupNameOf(groupRules.first()),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                item(key = "group_${groupRules.first().id}") {
                    RuleGroupList(
                        rules = groupRules,
                        context = context,
                        multiSelect = state.multiSelect,
                        selectedIds = state.selectedIds,
                        onSelect = { id, sel ->
                            state.multiSelect = true
                            state.selectedIds = if (sel) state.selectedIds + id else state.selectedIds - id
                        },
                        onClickRule = { id ->
                            Haptics.tick(context)
                            state.selectedIds = if (state.selectedIds.contains(id)) state.selectedIds - id else state.selectedIds + id
                        },
                        onDelete = { vm.deleteRule(it) },
                        onToggle = { vm.setRuleEnabled(it.first, it.second) },
                        onEdit = { onEditRule(it) },
                        onTriggerNow = { state.confirmTrigger = it },
                        showExec = showExec,
                        running = running,
                        onReorder = { newGroupRules ->
                            val idSet = groupRules.map { it.id }.toSet()
                            var cursor = 0
                            val newIds = orderedRules.map { r ->
                                if (r.id in idSet) newGroupRules.getOrNull(cursor++)?.id ?: r.id else r.id
                            }
                            localOrder = newIds
                            vm.saveOrder("rules", newIds)
                        }
                    )
                }
            }
        }
}

@Composable
private fun RuleCardContent(
    rule: Rule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onTriggerNow: () -> Unit,
    runningStart: Long? = null,
    selectionMode: Boolean = false,
) {
    val names = rule.workflowNames.ifEmpty {
        listOf(rule.workflowName.ifBlank { t("工作流 #") + "${rule.workflowId}" })
    }
    val timeText = rule.timeSlots
        .ifEmpty { listOf(String.format("%02d:%02d", rule.hour, rule.minute)) }
        .joinToString(t("、"))
    val cycleText = when (rule.type) {
        RuleType.EVERY_N_DAYS -> t("每隔 ") + "${rule.intervalDays}" + t(" 天")
        else -> t(RULE_TYPE_LABELS[rule.type] ?: rule.type.name)
    }

    // BasicComponent supplies Miuix's title/summary inset and action slots;
    // the card itself only provides the surface. No hand-rolled card padding.
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        // In selection mode the card reserves checkbox space; trailing actions
        // are hidden so long workflow names keep a single, readable line.
        endActions = if (!selectionMode) {
            {
                AppSwitch(
                    checked = rule.status == RuleStatus.ENABLED,
                    onCheckedChange = onToggle,
                    description = t("启用"),
                )
                Text(
                    t("启用"),
                    style = MiuixTheme.textStyles.footnote1,
                    modifier = Modifier.padding(start = 6.dp),
                )
                if (runningStart != null) {
                    Spacer(Modifier.padding(4.dp))
                    RunningIndicator(startAt = runningStart)
                }
            }
        } else null,
        bottomAction = if (!selectionMode) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionText(text = t("立即触发"), onClick = onTriggerNow)
                    Spacer(Modifier.padding(2.dp))
                    ActionText(text = t("编辑"), onClick = onEdit)
                }
            }
        } else null,
    ) {
        Text(
            names.joinToString(t("、")),
            style = MiuixTheme.textStyles.headline1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "$cycleText · $timeText",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        val nextAt = rule.effectiveFireAt ?: rule.nextFireAt
        nextAt?.let {
            val next = RuleEngine.fromEpochMillis(it)
            Text(
                t("下次：") + "${RuleEngine.formatDate(next.toLocalDate())} ${String.format("%02d:%02d", next.hour, next.minute)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.primary,
            )
        } ?: run {
            // Legal-holiday rules can have no next date when calendar data is unavailable.
            if (rule.type == RuleType.LEGAL_HOLIDAY || rule.type == RuleType.LEGAL_WORKDAY) {
                Text(
                    t("节假日数据未就绪，请在设置开启「中国法定节假日」"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

/**
 * One repo group with its own reorder state. Uses ReorderableColumn (plain Column,
 * height wraps content) so cards are never clipped, while each group stays an
 * isolated reorder scope — cards physically cannot be dragged outside the group.
 */
@Composable
private fun RuleGroupList(
    rules: List<com.luxxcas.tickhub.data.Rule>,
    context: android.content.Context,
    multiSelect: Boolean,
    selectedIds: Set<String>,
    onSelect: (String, Boolean) -> Unit,
    onClickRule: (String) -> Unit,
    onDelete: (String) -> Unit,
    onToggle: (Pair<String, Boolean>) -> Unit,
    onEdit: (com.luxxcas.tickhub.data.Rule) -> Unit,
    onTriggerNow: (com.luxxcas.tickhub.data.Rule) -> Unit,
    showExec: Boolean,
    running: Map<String, Long>,
    onReorder: (List<com.luxxcas.tickhub.data.Rule>) -> Unit
) {
    var groupRules by remember(rules) { mutableStateOf(rules) }
    val canDrag = groupRules.size > 1
    sh.calvin.reorderable.ReorderableColumn(
        modifier = Modifier.fillMaxWidth(),
        list = groupRules,
        onSettle = { fromIndex, toIndex ->
            groupRules = groupRules.toMutableList().apply {
                add(toIndex, removeAt(fromIndex))
            }
            onReorder(groupRules)
        },
        onMove = { Haptics.tick(context) }
    ) { _, rule, isDragging ->
        androidx.compose.runtime.key(rule.id) {
            ReorderableItem {
                SwipeableCard(
                    modifier = Modifier.fillMaxWidth(),
                    onDelete = { onDelete(rule.id) },
                    onClick = { if (multiSelect) onClickRule(rule.id) },
                    onSelect = { sel -> onSelect(rule.id, sel) },
                    selected = selectedIds.contains(rule.id),
                    selectionMode = multiSelect,
                    dragging = isDragging,
                    dragHandle = if (canDrag) with(this) {
                        Modifier.longPressDraggableHandle(
                            onDragStarted = { Haptics.tick(context) },
                            onDragStopped = { Haptics.tick(context) }
                        )
                    } else Modifier,
                    content = {
                        RuleCardContent(
                            rule = rule,
                            onToggle = { onToggle(rule.id to it) },
                            onEdit = { onEdit(rule) },
                            onTriggerNow = { onTriggerNow(rule) },
                            runningStart = if (showExec) running[rule.id] else null,
                            selectionMode = multiSelect,
                        )
                    }
                )
            }
        }
    }
}
