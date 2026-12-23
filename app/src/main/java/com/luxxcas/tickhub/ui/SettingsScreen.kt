package com.luxxcas.tickhub.ui
/**
 * Settings page. Functional partitions use Miuix preference rows on glass cards;
 * the About group carries the project links and the author-support (打Call) entry.
 */
/**
 * Settings screen and PageController: permissions, language/theme, holidays, feedback, debug log and logout.
 */

import com.luxxcas.tickhub.util.t

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.luxxcas.tickhub.util.Haptics
import com.luxxcas.tickhub.util.L10n
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Gift
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration

class SettingsScreenState {
    var resumeTick by mutableIntStateOf(0)
    var confirmLogout by mutableStateOf(false)
    var showReleaseNotes by mutableStateOf(false)
    var showReward by mutableStateOf(false)
}

@Composable
fun rememberSettingsScreenState(): SettingsScreenState = remember { SettingsScreenState() }

/** Owns settings-page UI state plus its top-bar action and content. */
class SettingsPageController(val vm: SettingsViewModel) {
    val state = SettingsScreenState()
    var onOpenLogs: () -> Unit = {}
    var onOpenRepos: () -> Unit = {}

    fun resetTransientState() {
        state.confirmLogout = false
        state.showReleaseNotes = false
        state.showReward = false
    }

    @Composable
    fun TopBarActions() {
        SettingsTopBarActions(vm)
    }

    @Composable
    fun Content(scrollBehavior: ScrollBehavior, contentPadding: PaddingValues, onScrolled: (Boolean) -> Unit) {
        SettingsScreen(
            vm = vm,
            state = state,
            scrollBehavior = scrollBehavior,
            contentPadding = contentPadding,
            onOpenLogs = { onOpenLogs() },
            onScrolled = onScrolled,
            onOpenRepos = { onOpenRepos() },
        )
    }
}

@Composable
fun rememberSettingsPageController(vm: SettingsViewModel): SettingsPageController =
    remember(vm) { SettingsPageController(vm) }

@Composable
fun SettingsTopBarActions(vm: SettingsViewModel) {
    // Theme lives in the 其他设置 dropdown; no top-bar action needed.
}

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    state: SettingsScreenState,
    scrollBehavior: ScrollBehavior,
    contentPadding: PaddingValues,
    onOpenLogs: (() -> Unit)? = null,
    onOpenRepos: (() -> Unit)? = null,
    onScrolled: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val showExec by vm.showExecutionStatusFlow.collectAsState()
    val runTrack by vm.runTrackingFlow.collectAsState()
    val haptics by vm.hapticsFlow.collectAsState()
    val debugLog by vm.debugLogFlow.collectAsState()
    val holidayEnabled by vm.holidayEnabledFlow.collectAsState()
    val updateState by vm.updateState.collectAsState()
    val lifecycle = (context as? androidx.activity.ComponentActivity)?.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.resumeTick++
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    val pm = context.getSystemService(PowerManager::class.java)
    val batteryOptimized = remember(state.resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) != true
        } else false
    }
    val notificationGranted = remember(state.resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else true
    }

    ConfirmDialog(
        show = state.confirmLogout,
        title = t("退出登录"),
        text = t("退出登录会清除本地规则、触发历史与调试日志，且不可恢复。确定继续？"),
        confirmLabel = t("确认退出"),
        danger = true,
        onConfirm = {
            state.confirmLogout = false
            vm.logout()
        },
        onDismiss = { state.confirmLogout = false },
    )

    val update = updateState
    // One-shot feedback: show a transient toast for up-to-date/failed checks,
    // then reset so the status does not stay pinned in the card.
    // t() is @Composable, so resolve the strings outside the effect lambda.
    val upToDateToast = t("已是最新版本")
    val failedToast = t("检查更新失败，请稍后重试")
    LaunchedEffect(update) {
        when (update) {
            UpdateState.UpToDate -> {
                Toast.makeText(context, upToDateToast, Toast.LENGTH_SHORT).show()
                vm.resetUpdateState()
            }
            UpdateState.Failed -> {
                Toast.makeText(context, failedToast, Toast.LENGTH_SHORT).show()
                vm.resetUpdateState()
            }
            is UpdateState.Available -> state.showReleaseNotes = true
            else -> Unit
        }
    }
    val holidayFeedback by vm.holidayFeedback.collectAsState()
    LaunchedEffect(holidayFeedback?.id) {
        holidayFeedback?.let { Toast.makeText(context, it.text, Toast.LENGTH_SHORT).show() }
        vm.consumeHolidayFeedback()
    }
    val release = (update as? UpdateState.Available)?.release
    MessageDialog(
        show = state.showReleaseNotes && release != null,
        title = release?.let { t("发现新版本") + " " + it.version } ?: "",
        text = release?.notes?.ifBlank { t("请前往浏览器查看并下载") } ?: "",
        confirmLabel = t("稍后"),
        actionLabel = t("去下载"),
        onAction = { release?.let { openUrl(context, it.url) } },
        onDismiss = { state.showReleaseNotes = false },
    )

    // Author-support QR in a Miuix glass dialog: the only content is the code
    // and a short hint; dismiss via the backdrop or the system back gesture.
    GlassDialog(
        show = state.showReward,
        onDismissRequest = { state.showReward = false },
        backdrop = LocalGlassBackdrop.current,
        title = t("给作者打Call"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(com.luxxcas.tickhub.R.drawable.author_reward_code),
                contentDescription = t("赞赏码"),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            RewardHint()
        }
    }

    val scheme = MiuixTheme.colorScheme
    // Cards live in a single item — there are few and it keeps the existing
    // card layout intact.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(listState.canScrollBackward) { onScrolled(listState.canScrollBackward) }
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        state = listState,
        contentPadding = contentPadding,
    ) {
        item {
        Column {
            SectionTitle(text = t("后台运行"))
            TickHubCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                ArrowPreference(
                    title = t("电池无限制"),
                    summary = if (batteryOptimized) t("⚠ 电池优化开启，定时可能延迟").removePrefix("⚠ ") else t("✓ 已加入电池白名单").removePrefix("✓ "),
                    summaryColor = BasicComponentDefaults.summaryColor(
                        color = if (batteryOptimized) scheme.error else scheme.primary,
                    ),
                    onClick = { Haptics.tick(context); openBatterySettings(context) },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
                    val canExact = remember(state.resumeTick) { alarmManager?.canScheduleExactAlarms() == true }
                    ArrowPreference(
                        title = t("精确闹钟"),
                        summary = if (canExact) t("✓ 已允许精确闹钟，触发更准时").removePrefix("✓ ") else t("⚠ 未允许精确闹钟，触发可能延迟数分钟").removePrefix("⚠ "),
                        summaryColor = BasicComponentDefaults.summaryColor(
                            color = if (canExact) scheme.primary else scheme.error,
                        ),
                        onClick = { Haptics.tick(context); openExactAlarmSettings(context) },
                    )
                }
                ArrowPreference(
                    title = t("自启动设置"),
                    summary = t("国产 ROM 请开启「自启动」，避免后台被杀"),
                    onClick = { Haptics.tick(context); openAppDetails(context) },
                )
            }
            // Everything else lives under one section, per the consolidated layout.
            SectionTitle(text = t("其他设置"))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                TickHubCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    ArrowPreference(
                        title = t("去开启通知权限"),
                        summary = t("未允许通知，执行结果与授权过期提醒不显示"),
                        summaryColor = BasicComponentDefaults.summaryColor(color = scheme.error),
                        onClick = { Haptics.tick(context); openNotificationSettings(context) },
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            TickHubCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                BasicComponent(
                    title = t("执行状态监测"),
                    summary = t("触发时显示进度与用时，仅前台刷新"),
                    endActions = {
                        AppSwitch(
                            checked = showExec,
                            onCheckedChange = { vm.setShowExecutionStatus(it) },
                            description = t("执行状态监测"),
                        )
                    },
                )
                BasicComponent(
                    title = t("执行结果通知"),
                    summary = t("任务完成后通知成功或失败，并显示真实用时"),
                    endActions = {
                        AppSwitch(
                            checked = runTrack,
                            onCheckedChange = { vm.setRunTrackingEnabled(it) },
                            description = t("执行结果通知"),
                        )
                    },
                )
                BasicComponent(
                    title = t("触感反馈"),
                    summary = t("开关、滑动、拨轮、页面切换的短震动反馈"),
                    endActions = {
                        AppSwitch(
                            checked = haptics,
                            onCheckedChange = {
                                // Miuix Switch invokes onCheckedChange BEFORE its own
                                // ToggleOn/ToggleOff haptic. Sync the flag immediately so
                                // turning OFF suppresses that final buzz and turning ON
                                // produces the first buzz, rather than feeling inverted.
                                com.luxxcas.tickhub.util.Haptics.enabled = it
                                vm.setHapticsEnabled(it)
                            },
                            description = t("触感反馈"),
                        )
                    },
                )
                // China-only statutory holiday calendar.
                BasicComponent(
                    title = t("中国法定节假日"),
                    summary = t("开启后可选用法定工作日/节假日周期，关闭则停用"),
                    endActions = {
                        AppSwitch(
                            checked = holidayEnabled,
                            onCheckedChange = { vm.setHolidayEnabled(it) },
                            description = t("中国法定节假日"),
                        )
                    },
                )
                // Text area opens the log page; the switch stays independent.
                val openLogsLabel = t("打开调试日志")
                val debugLogSwitchLabel = t("调试日志开关")
                BasicComponent(
                    title = t("调试日志"),
                    summary = t("开启后记录运行日志，点击此项查看详情与导出"),
                    onClick = { Haptics.tick(context); onOpenLogs?.invoke() },
                    onClickLabel = openLogsLabel,
                    endActions = {
                        Switch(
                            checked = debugLog,
                            onCheckedChange = { vm.setDebugLogEnabled(it) },
                            colors = tickHubSwitchColors(),
                            modifier = Modifier.semantics { contentDescription = debugLogSwitchLabel },
                        )
                    },
                )
                BasicComponent(
                    title = t("网络恢复机制"),
                    summary = t("到点唤醒手机，断网最多等 3 分钟，联网后触发"),
                )
                val curTheme by vm.themeMode.collectAsState()
                // Dropdown order: 跟随系统(2) / 浅色(0) / 深色(1)
                GlassDropdownPreference(
                    title = t("主题"),
                    items = listOf(t("跟随系统"), t("浅色"), t("深色")),
                    selectedIndex = when (curTheme) { 0 -> 1; 1 -> 2; else -> 0 },
                    onSelectedIndexChange = { idx -> vm.setThemeMode(when (idx) { 1 -> 0; 2 -> 1; else -> 2 }) },
                    backdrop = LocalGlassBackdrop.current,
                )
                val curLang by L10n.lang.collectAsState()
                GlassDropdownPreference(
                    title = t("语言"),
                    items = listOf("中文", "English"),
                    selectedIndex = if (curLang == L10n.Lang.EN) 1 else 0,
                    onSelectedIndexChange = {
                        vm.setLanguage(if (it == 1) L10n.Lang.EN else L10n.Lang.ZH)
                    },
                    backdrop = LocalGlassBackdrop.current,
                )
            }
            SectionTitle(text = t("关于项目"))
            TickHubCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                ArrowPreference(
                    title = if (update is UpdateState.Checking) t("正在检查更新…") else t("检查更新"),
                    summary = com.luxxcas.tickhub.BuildConfig.VERSION_NAME,
                    enabled = update !is UpdateState.Checking,
                    onClick = { vm.checkUpdate() },
                )
                ArrowPreference(
                    title = t("项目地址"),
                    summary = UpdateChecker.PROJECT_URL.removePrefix("https://"),
                    onClick = { openUrl(context, UpdateChecker.PROJECT_URL) },
                )
                ArrowPreference(
                    title = t("给作者打Call"),
                    bottomAction = { RewardHint() },
                    holdDownState = state.showReward,
                    onClick = { Haptics.tick(context); state.showReward = true },
                )
                if (update is UpdateState.Available) {
                    ArrowPreference(
                        title = t("发现新版本") + " " + update.release.version,
                        summary = t("查看更新日志"),
                        onClick = { state.showReleaseNotes = true },
                        endActions = {
                            ActionText(
                                text = t("在浏览器打开"),
                                onClick = { openUrl(context, update.release.url) },
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(40.dp))

            Button(
                onClick = { Haptics.tick(context); state.confirmLogout = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                colors = ButtonDefaults.buttonColors(color = scheme.secondary),
            ) { Text(t("退出登录"), color = scheme.primary) }
            // Extra breathing room below the destructive button: the outer
            // bottom inset only covers the nav bar, not visual comfort.
            Spacer(Modifier.height(32.dp))
        }
        }
        }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openBatterySettings(context: Context) {
    runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openExactAlarmSettings(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun openAppDetails(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openNotificationSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { openAppDetails(context) }
}

/** NotiLab-style author hint: the playful struck-through "Coffee" line. */
@Composable
private fun RewardHint() {
    Text(
        text = buildAnnotatedString {
            append("Buy Me a ")
            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append("Coffee") }
            append(" Mixue")
        },
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}
