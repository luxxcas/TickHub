package com.luxxcas.tickhub.ui
/**
 * Rule editor: grouped workflow/time/cycle/drift preferences with validation and navigation back.
 */

import androidx.compose.ui.input.nestedscroll.nestedScroll
import android.widget.Toast
import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.util.tFormat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.data.RuleType
import com.luxxcas.tickhub.data.WorkflowItem
import com.luxxcas.tickhub.domain.RuleEngine
import com.luxxcas.tickhub.util.Haptics
import java.time.LocalDate
import java.util.UUID

private val WEEKDAY_LABELS = mapOf(1 to "一", 2 to "二", 3 to "三", 4 to "四", 5 to "五", 6 to "六", 7 to "日")

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RuleEditScreen(
    workflows: List<WorkflowItem>,
    repoNames: Map<Long, String>,
    existing: Rule?,
    onSave: (List<Rule>) -> Unit,
    onCancel: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var selectedIds by remember {
        mutableStateOf(existing?.resolvedWorkflowIds()?.toSet() ?: emptySet())
    }
    var type by remember { mutableStateOf(existing?.type ?: RuleType.DAILY) }
    var timeSlots by remember {
        mutableStateOf(
            (existing?.timeSlots?.ifEmpty { listOf("%02d:%02d".format(existing.hour, existing.minute)) }
                ?: listOf("08:00")).distinct().sorted() // 历史重复/乱序数据统一归一化
        )
    }
    var onceDate by remember { mutableStateOf(existing?.onceDate ?: RuleEngine.formatDate(LocalDate.now().plusDays(1))) }
    var selectedDays by remember { mutableStateOf(existing?.weekdays ?: listOf(1)) }
    var interval by remember { mutableStateOf(existing?.intervalDays ?: 7) }
    var startDate by remember { mutableStateOf(existing?.startDate ?: RuleEngine.formatDate(LocalDate.now())) }
    var driftMinutes by remember { mutableStateOf(existing?.driftMinutes ?: 0) }
    var errorKey by remember { mutableStateOf<String?>(null) }
    var errorArgs by remember { mutableStateOf<List<String>>(emptyList()) }
    // 任何输入变更都清掉上一次的校验错误，避免提示与当前内容不符
    fun clearError() { errorKey = null; errorArgs = emptyList() }
    val retryClearedHint = t("工作流集合已变更，重试状态已清除")

    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showInterval by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var dateTarget by remember { mutableStateOf("once") }

    // editing shows only the repo this rule belongs to; creating shows all
    // 旧规则可能没有 repoId（=0）：用规则内的工作流反查所属仓库作为兜底
    val rawRepoId = existing?.repoId ?: 0L
    val editRepoId = if (rawRepoId == 0L && existing != null) {
        workflows.firstOrNull { it.id in existing.resolvedWorkflowIds() }?.repoId ?: 0L
    } else rawRepoId
    val visibleWorkflows = if (existing != null) workflows.filter { it.repoId == editRepoId } else workflows
    val grouped = visibleWorkflows.groupBy { it.repoId }
    var expandedRepo by remember {
        mutableStateOf<Long?>(if (existing != null) editRepoId else null)
    }
    @Composable
    fun repoLabel(id: Long) = (repoNames[id] ?: "${t("仓库 ")}$id").split("/").lastOrNull() ?: "${t("仓库 ")}$id"

    // Sub-page owns its own backdrop; the opaque sibling below is the only
    // sampled layer, so the glass top bar and cards never sample themselves.
    val scrollBehavior = rememberCollapsingTopBar()
    val scroll = androidx.compose.foundation.rememberScrollState()
    val contentScrolled by androidx.compose.runtime.derivedStateOf { scroll.value > 0 }
    // Own backdrop: never record into the main shell's shared backdrop, which
    // would self-sample during NavDisplay transitions.
    val editBackdrop = rememberAppGlassBackdrop()
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides editBackdrop) {
    top.yukonga.miuix.kmp.basic.Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            SubPageTopBar(
                title = if (existing == null) t("新建触发规则") else t("编辑触发规则"),
                scrollBehavior = scrollBehavior,
                isContentScrolled = contentScrolled,
                navigationIcon = {
                    if (onBack != null) {
                        GlassIconButton(onClick = onBack) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                contentDescription = com.luxxcas.tickhub.util.L10n.tNow("返回"),
                            )
                        }
                    }
                },
            )
        },
    ) { editPadding ->
        val backdrop = editBackdrop
        PageCanvas(backdrop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(scroll)
                .padding(editPadding)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
        // ① Workflow selection — collapsible repo rows with the ^v affordance.
        SmallTitle(text = t("① 选择仓库 / 工作流"), insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            if (grouped.isEmpty()) {
                Text(
                    t("还没有纳管的工作流，请先在「仓库」页勾选"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp),
                )
            }
            grouped.forEach { (repoId, wfs) ->
                val selectedCount = wfs.count { selectedIds.contains(it.id) }
                ArrowPreference(
                    title = repoLabel(repoId),
                    summary = if (selectedCount > 0) "$selectedCount/${wfs.size}" + t(" 已选") else "${wfs.size}" + t(" 个工作流"),
                    onClick = {
                        Haptics.tick(context)
                        clearError()
                        expandedRepo = if (expandedRepo == repoId) null else repoId
                    },
                )
                if (expandedRepo == repoId) {
                    wfs.forEach { wf ->
                        CheckboxPreference(
                            title = wf.name,
                            // Workflows are children of the repo row: render them in the
                            // muted summary colour so they don't compete with repo names.
                            titleColor = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.titleColor(
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            ),
                            checked = selectedIds.contains(wf.id),
                            // Our theme's `secondary` is blue (used for status chips), but
                            // miuix paints UNCHECKED boxes with secondary — override it to
                            // grey so only selected workflows show a blue box with a tick.
                            checkboxColors = top.yukonga.miuix.kmp.basic.CheckboxDefaults.checkboxColors(
                                uncheckedBackgroundColor = MiuixTheme.colorScheme.surfaceContainerHighest,
                            ),
                            // Miuix Checkbox performs its own haptic; no manual tick.
                            onCheckedChange = { checked ->
                                clearError()
                                selectedIds = if (checked) selectedIds + wf.id else selectedIds - wf.id
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // ② Trigger times — each slot is a row with a value and a right arrow.
        SmallTitle(text = t("② 触发时间"), insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            timeSlots.forEachIndexed { idx, slot ->
                // BasicComponent keeps the Miuix look; combinedClickable adds
                // long-press-to-delete, which miuix components don't expose.
                BasicComponent(
                    title = t("时间") + " ${idx + 1}",
                    summary = slot,
                    modifier = Modifier.combinedClickable(
                        role = androidx.compose.ui.semantics.Role.Button,
                        onClick = { Haptics.tick(context); clearError(); editingSlotIndex = idx },
                        onLongClick = {
                            // combinedClickable already fires a haptic via LocalHapticFeedback
                            // (routed to our tick) — no manual tick, or it vibrates twice.
                            if (timeSlots.size > 1) {
                                clearError()
                                timeSlots = timeSlots.filterIndexed { i, _ -> i != idx }.distinct().sorted()
                            }
                        },
                    ),
                    endActions = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Next.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(width = 10.dp, height = 16.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    },
                )
            }
            ArrowPreference(
                title = t("添加时间段"),
                enabled = (timeSlots.map { parseHour(it) }.maxOrNull() ?: -1) < 23,
                onClick = {
                    Haptics.tick(context)
                    clearError()
                    val nextHour = (timeSlots.map { parseHour(it) }.maxOrNull() ?: -1) + 1
                    if (nextHour in 0..23) {
                        timeSlots = (timeSlots + "${nextHour.toString().padStart(2, '0')}:00").distinct().sorted()
                    }
                },
            )
        }
        Spacer(Modifier.height(16.dp))

        // ③ Repeat pattern — dropdown value rows with the ^v affordance.
        SmallTitle(text = t("③ 重复周期"), insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            val repeatTypes = RuleType.entries.filter { it != RuleType.WEEKDAYS }
            val repeatLabels = repeatTypes.map { t(RULE_TYPE_LABELS[it] ?: it.name) }
            WindowDropdownPreference(
                title = t("重复方式"),
                items = repeatLabels,
                selectedIndex = repeatTypes.indexOf(type).coerceAtLeast(0),
                onSelectedIndexChange = { clearError(); type = repeatTypes[it] },
            )
            Text(
                t("需打开「中国法定节假日」，目前仅匹配中国地区法定日"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            when (type) {
                RuleType.ONCE -> ArrowPreference(
                    title = t("日期"),
                    summary = onceDate,
                    onClick = { Haptics.tick(context); clearError(); dateTarget = "once"; showDate = true },
                )
                RuleType.WEEKLY -> {
                    Text(
                        t("选择星期（可多选）"),
                        style = MiuixTheme.textStyles.subtitle,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                    ) {
                        (1..7).forEach { d ->
                            ChoiceChip(
                                text = t(WEEKDAY_LABELS[d] ?: d.toString()),
                                selected = selectedDays.contains(d),
                                onClick = {
                                    Haptics.tick(context)
                                    clearError()
                                    selectedDays = if (selectedDays.contains(d)) selectedDays - d else selectedDays + d
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                RuleType.EVERY_N_DAYS -> {
                    ArrowPreference(
                        title = t("间隔天数"),
                        summary = t("每隔 ") + "$interval" + t(" 天（1=每天）"),
                        onClick = { Haptics.tick(context); clearError(); showInterval = true },
                    )
                    ArrowPreference(
                        title = t("起始日期"),
                        summary = startDate,
                        onClick = { Haptics.tick(context); clearError(); dateTarget = "start"; showDate = true },
                    )
                }
                else -> Unit
            }
        }
        Spacer(Modifier.height(16.dp))

        // ④ Random drift — dropdown value row with the ^v affordance.
        SmallTitle(text = t("④ 随机漂移"), insideMargin = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            val driftOptions = listOf(0, 10, 30, 60)
            val driftLabels = driftOptions.map { if (it == 0) t("不漂移") else "$it" + t("分") }
            WindowDropdownPreference(
                title = t("随机漂移"),
                summary = t("规避签到规律检测"),
                items = driftLabels,
                selectedIndex = driftOptions.indexOf(driftMinutes).coerceAtLeast(0),
                onSelectedIndexChange = { clearError(); driftMinutes = driftOptions[it] },
            )
        }
        Spacer(Modifier.height(24.dp))

        errorKey?.let { key ->
            Text(
                tFormat(key, errorArgs),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            AppButton(onClick = {
                clearError()
                when {
                    selectedIds.isEmpty() -> errorKey = "请至少勾选一个工作流"
                    type == RuleType.WEEKLY && selectedDays.isEmpty() -> errorKey = "请至少选择一个星期"
                    type == RuleType.ONCE && !RuleEngine.onceDateValid(
                        onceDate, timeSlots, java.time.LocalDateTime.now()
                    ) -> errorKey = "一次性规则的日期或时间已过，请选择未来的时间"
                    else -> {
                        val chosen = workflows.filter { selectedIds.contains(it.id) }
                        if (chosen.isEmpty()) {
                            errorKey = "所选工作流不可用，请返回仓库页重新勾选"
                        } else {
                            val originalIds = existing?.resolvedWorkflowIds()?.toSet() ?: emptySet()
                            val originalByRepo = workflows.filter { it.id in originalIds }
                                .groupBy { it.repoId }
                                .mapValues { (_, wfs) -> wfs.map { it.id }.toSet() }
                            val grouped = chosen.groupBy { it.repoId }
                            val currentIds = chosen.map { it.id }.toSet()
                            val workflowSetChanged = existing != null && currentIds != originalIds
                            val rules = grouped.map { (repoId, wfs) ->
                                val retryChanged = existing != null &&
                                    wfs.map { it.id }.toSet() != (originalByRepo[repoId] ?: emptySet<Long>())
                                val status = if (type == RuleType.ONCE &&
                                    existing?.status == RuleStatus.COMPLETED &&
                                    RuleEngine.parseDate(onceDate)?.isAfter(LocalDate.now()) == true
                                ) RuleStatus.ENABLED else existing?.status ?: RuleStatus.ENABLED
                                Rule(
                                    id = UUID.randomUUID().toString(),
                                    workflowId = wfs.first().id,
                                    workflowIds = wfs.map { it.id },
                                    workflowName = wfs.first().name,
                                    workflowNames = wfs.map { it.name },
                                    repoFullName = repoNames[repoId] ?: "",
                                    repoId = repoId,
                                    type = type,
                                    hour = parseHour(timeSlots.first()),
                                    minute = parseMinute(timeSlots.first()),
                                    timeSlots = timeSlots,
                                    onceDate = if (type == RuleType.ONCE) onceDate else null,
                                    weekdays = if (type == RuleType.WEEKLY) selectedDays.sorted() else emptyList(),
                                    intervalDays = if (type == RuleType.EVERY_N_DAYS) interval else 7,
                                    startDate = if (type == RuleType.EVERY_N_DAYS) startDate else null,
                                    driftMinutes = driftMinutes,
                                    status = status,
                                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                                    retryAt = if (retryChanged) null else existing?.retryAt,
                                    retryPlannedAt = if (retryChanged) null else existing?.retryPlannedAt,
                                    retryFailedWfIds = if (retryChanged) emptyList() else existing?.retryFailedWfIds ?: emptyList()
                                )
                            }
                            if (workflowSetChanged) {
                                Toast.makeText(context, retryClearedHint, Toast.LENGTH_SHORT).show()
                            }
                            onSave(rules)
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) { Text(t("保存")) }
            Spacer(Modifier.width(16.dp))
            AppButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text(t("取消")) }
        }
        }
        // Pickers are hosted INSIDE the Miuix Scaffold (GlassDialog requires a
        // Scaffold host). Driven by `show` so exit animations still run.
        TimePickerDialog(
            show = editingSlotIndex != null,
            initial = editingSlotIndex?.let { timeSlots.getOrNull(it) } ?: "08:00",
            onConfirm = { v ->
                clearError()
                editingSlotIndex?.let { idx ->
                    timeSlots = timeSlots.mapIndexed { i, s -> if (i == idx) v else s }.distinct().sorted()
                }
                editingSlotIndex = null
            },
            onDismiss = { editingSlotIndex = null }
        )
        IntervalDialog(
            show = showInterval,
            initial = interval,
            onConfirm = { clearError(); interval = it; showInterval = false },
            onDismiss = { showInterval = false },
        )
        DatePickerDialog(
            show = showDate,
            initial = if (dateTarget == "once") onceDate else startDate,
            onConfirm = { v ->
                clearError()
                if (dateTarget == "once") onceDate = v else startDate = v
                showDate = false
            },
            onDismiss = { showDate = false },
        )
        }
    }
    }
}

private fun parseHour(slot: String) = slot.split(":").getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
private fun parseMinute(slot: String) = slot.split(":").getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0