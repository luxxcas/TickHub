package com.luxxcas.tickhub.ui
/**
 * Dashboard-first home. Turns the app from a config tool into a scheduler:
 * next trigger, live status and the one action that matters are visible first.
 */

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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.data.TriggerStatus
import com.luxxcas.tickhub.util.Haptics
import com.luxxcas.tickhub.util.t
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val fmtTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val fmtDay: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")

/** UI-only state for the dashboard. */
class HomeScreenState

@Composable
fun rememberHomeScreenState(): HomeScreenState = remember { HomeScreenState() }

/** Page controller: owns the single top-bar action and the dashboard content. */
class HomePageController(
    val ruleVm: RuleViewModel,
    val historyVm: HistoryViewModel,
    val repoVm: RepoViewModel,
) {
    val state = HomeScreenState()
    var onCreateRule: () -> Unit = {}
    var onOpenRepos: () -> Unit = {}
    var onOpenRules: () -> Unit = {}
    var onOpenHistory: () -> Unit = {}

    fun resetTransientState() = Unit

    @Composable
    fun TopBarActions() {
        val context = LocalContext.current
        val canCreate by repoVm.snapshot.collectAsState(
            initial = com.luxxcas.tickhub.data.ScanSnapshot()
        )
        val enabled = canCreate.workflows.any { it.selected }
        top.yukonga.miuix.kmp.glass.GlassIconButton(
            onClick = { Haptics.tick(context); if (enabled) onCreateRule() },
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                contentDescription = t("新建规则"),
            )
        }
    }

    @Composable
    fun Content(scrollBehavior: ScrollBehavior, contentPadding: PaddingValues) {
        HomeScreen(
            ruleVm = ruleVm,
            historyVm = historyVm,
            repoVm = repoVm,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            onCreateRule = { onCreateRule() },
            onOpenRepos = { onOpenRepos() },
            onOpenRules = { onOpenRules() },
            onOpenHistory = { onOpenHistory() },
        )
    }
}

@Composable
fun rememberHomePageController(
    ruleVm: RuleViewModel,
    historyVm: HistoryViewModel,
    repoVm: RepoViewModel,
): HomePageController = remember(ruleVm, historyVm, repoVm) {
    HomePageController(ruleVm, historyVm, repoVm)
}

@Composable
private fun nextTriggerLabel(rule: Rule): String {
    val at = rule.effectiveFireAt ?: rule.nextFireAt ?: return t("待安排")
    val dt = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val today = LocalDateTime.now().toLocalDate()
    val prefix = if (dt.toLocalDate() == today) "" else dt.format(fmtDay) + " "
    return prefix + dt.format(fmtTime)
}

@Composable
fun HomeScreen(
    ruleVm: RuleViewModel,
    historyVm: HistoryViewModel,
    repoVm: RepoViewModel,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onCreateRule: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val context = LocalContext.current
    val rules by ruleVm.rules.collectAsState(initial = emptyList())
    val logs by historyVm.logs.collectAsState(initial = emptyList())
    val snapshot by repoVm.snapshot.collectAsState(initial = com.luxxcas.tickhub.data.ScanSnapshot())
    val running by ruleVm.runningExecutions.collectAsState(initial = emptyMap())

    val enabledRules = rules.filter { it.status == RuleStatus.ENABLED }
    val now = System.currentTimeMillis()
    val upcoming = enabledRules.mapNotNull { rule ->
        val at = rule.effectiveFireAt ?: rule.nextFireAt ?: return@mapNotNull null
        if (at >= now) rule to at else null
    }.sortedBy { it.second }
    val nextRule = upcoming.firstOrNull()
    val todayCount = logs.count { log ->
        val at = log.firedAt ?: log.plannedAt
        val d = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
        d == LocalDateTime.now().toLocalDate()
    }
    val recent = logs.sortedByDescending { it.firedAt ?: it.plannedAt }.take(3)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        item {
            Spacer(Modifier.height(8.dp))

            // Hero: the single most important fact for a scheduler — what runs next.
            GlassCardSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        t("下一次触发"),
                        style = MiuixTheme.textStyles.subtitle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (nextRule != null) {
                        Text(
                            nextTriggerLabel(nextRule.first),
                            style = MiuixTheme.textStyles.title2,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            nextRule.first.workflowNames.joinToString(t("、"))
                                .ifBlank { nextRule.first.workflowName },
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        if (running.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                t("正在执行 ") + running.size + t(" 个任务"),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        Text(t("暂无待触发任务"), style = MiuixTheme.textStyles.title2)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t("新建规则后，这里会显示下一次触发时间"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    top.yukonga.miuix.kmp.basic.Button(
                        onClick = { Haptics.tick(context); onCreateRule() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = snapshot.workflows.any { it.selected },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(t("新建规则"))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            SmallTitle(
                text = t("概览"),
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            )
            GlassCardSurface(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = t("启用中的任务"),
                    summary = enabledRules.size.toString(),
                    onClick = { Haptics.tick(context); onOpenRules() },
                )
                HorizontalDivider()
                BasicComponent(
                    title = t("今日执行"),
                    summary = todayCount.toString(),
                    onClick = { Haptics.tick(context); onOpenHistory() },
                )
                HorizontalDivider()
                BasicComponent(
                    title = t("已纳管工作流"),
                    summary = snapshot.workflows.count { it.selected }.toString(),
                    onClick = { Haptics.tick(context); onOpenRepos() },
                )
            }
            Spacer(Modifier.height(16.dp))

            if (snapshot.workflows.none { it.selected }) {
                GlassCardSurface(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = t("先设置工作流"),
                        summary = t("扫描仓库并选择要纳管的 Actions 工作流"),
                        onClick = { Haptics.tick(context); onOpenRepos() },
                        endActions = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Next.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            if (recent.isNotEmpty()) {
                SmallTitle(
                    text = t("最近执行"),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
                GlassCardSurface(modifier = Modifier.fillMaxWidth()) {
                    recent.forEachIndexed { index, log ->
                        if (index > 0) HorizontalDivider()
                        val ok = log.status == TriggerStatus.SUCCESS || log.status == TriggerStatus.MAKEUP
                        BasicComponent(
                            title = log.workflowNames.joinToString(t("、")).ifBlank { log.workflowName },
                            summary = (log.firedAt ?: log.plannedAt).let { at ->
                                val dt = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDateTime()
                                dt.format(fmtDay) + " " + dt.format(fmtTime)
                            } + " · " + t(if (ok) "成功" else "失败"),
                            onClick = { Haptics.tick(context); onOpenHistory() },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
