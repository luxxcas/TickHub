package com.luxxcas.tickhub.ui
/**
 * Dashboard-first home with exactly two functional zones: repo setup and a
 * read-only status overview. Task creation and history stay on their own tabs.
 */

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.tickhub.data.RuleStatus
import com.luxxcas.tickhub.data.TriggerStatus
import com.luxxcas.tickhub.util.Haptics
import com.luxxcas.tickhub.util.t
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val fmtTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val fmtDay: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")

class HomeScreenState

@Composable
fun rememberHomeScreenState(): HomeScreenState = remember { HomeScreenState() }

/** Page controller: owns the scroll state, top-bar action slot and content. */
class HomePageController(
    val ruleVm: RuleViewModel,
    val historyVm: HistoryViewModel,
    val repoVm: RepoViewModel,
) {
    val state = HomeScreenState()
    var onOpenRepos: () -> Unit = {}
    var onContentScrolled: (Boolean) -> Unit = {}

    fun resetTransientState() = Unit

    @Composable
    fun TopBarActions() {
        // Home has no creation action — new rules live on the Tasks tab.
    }

    @Composable
    fun Content(scrollBehavior: ScrollBehavior, contentPadding: PaddingValues) {
        HomeScreen(
            ruleVm = ruleVm,
            historyVm = historyVm,
            repoVm = repoVm,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            onOpenRepos = { onOpenRepos() },
            onContentScrolled = onContentScrolled,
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
private fun nextTriggerSummary(rule: com.luxxcas.tickhub.data.Rule): String {
    val at = rule.effectiveFireAt ?: rule.nextFireAt ?: return t("待安排")
    val dt = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val prefix = if (dt.toLocalDate() == LocalDateTime.now().toLocalDate()) "" else dt.format(fmtDay) + " "
    return prefix + dt.format(fmtTime)
}

@Composable
fun HomeScreen(
    ruleVm: RuleViewModel,
    historyVm: HistoryViewModel,
    repoVm: RepoViewModel,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onOpenRepos: () -> Unit,
    onContentScrolled: (Boolean) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val rules by ruleVm.rules.collectAsState(initial = emptyList())
    val logs by historyVm.logs.collectAsState(initial = emptyList())
    val snapshot by repoVm.snapshot.collectAsState(initial = com.luxxcas.tickhub.data.ScanSnapshot())

    val listState = rememberLazyListState()
    LaunchedEffect(listState.canScrollBackward) { onContentScrolled(listState.canScrollBackward) }

    val enabledRules = rules.filter { it.status == RuleStatus.ENABLED }
    val now = System.currentTimeMillis()
    val upcoming = enabledRules.mapNotNull { rule ->
        val at = rule.effectiveFireAt ?: rule.nextFireAt ?: return@mapNotNull null
        if (at >= now) rule to at else null
    }.sortedBy { it.second }
    val nextRule = upcoming.firstOrNull()
    val todayLogs = logs.filter { log ->
        val at = log.firedAt ?: log.plannedAt
        Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDateTime.now().toLocalDate()
    }
    val successCount = todayLogs.count { it.status == TriggerStatus.SUCCESS || it.status == TriggerStatus.MAKEUP }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        item {
            Spacer(Modifier.height(8.dp))

            // Zone 1 — repo & workflow setup (the only actionable entry here).
            SmallTitle(
                text = t("仓库纳管"),
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = t("仓库与工作流"),
                    summary = t("扫描仓库，选择要纳管的 Actions 工作流"),
                    onClick = { Haptics.tick(context); onOpenRepos() },
                    endActions = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Next.toImageVector(SymbolWeights.Light),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    },
                )
            }
            Spacer(Modifier.height(16.dp))

            // Zone 2 — read-only status overview. No click, no navigation.
            SmallTitle(
                text = t("状态"),
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                StatusLine(t("下一次触发"), nextRule?.let { nextTriggerSummary(it.first) } ?: t("暂无"))
                HorizontalDivider()
                StatusLine(t("启用中的任务"), enabledRules.size.toString())
                HorizontalDivider()
                StatusLine(
                    t("今日执行"),
                    t("成功 ") + successCount + t(" / 共 ") + todayLogs.size + t(" 次"),
                )
                HorizontalDivider()
                StatusLine(t("已纳管工作流"), snapshot.workflows.count { it.selected }.toString())
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.weight(1f))
        Text(value, style = MiuixTheme.textStyles.headline2)
    }
}
