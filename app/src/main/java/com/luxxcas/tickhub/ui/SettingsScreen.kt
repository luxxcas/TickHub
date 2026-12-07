package com.luxxcas.tickhub.ui

import com.luxxcas.tickhub.util.t

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(vm: SettingsViewModel, bottomPadding: Dp = Dp.Unspecified, onOpenLogs: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scrollBehavior = rememberCollapsingTopBar()
    val effectiveBottomPadding = if (bottomPadding == Dp.Unspecified) 0.dp else bottomPadding
    val themeMode by vm.themeMode.collectAsState()
    val showExec by vm.showExecutionStatusFlow.collectAsState()
    val runTrack by vm.runTrackingFlow.collectAsState()
    val haptics by vm.hapticsFlow.collectAsState()
    val debugLog by vm.debugLogFlow.collectAsState()
    val holidayEnabled by vm.holidayEnabledFlow.collectAsState()
    val updateState by vm.updateState.collectAsState()
    var resumeTick by remember { mutableIntStateOf(0) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showReleaseNotes by remember { mutableStateOf(false) }
    val lifecycle = (context as? androidx.activity.ComponentActivity)?.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    val pm = context.getSystemService(PowerManager::class.java)
    val batteryOptimized = remember(resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) != true
        } else false
    }
    val notificationGranted = remember(resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else true
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = t("退出登录"),
            text = t("退出登录会清除本地规则、触发历史与调试日志，且不可恢复。确定继续？"),
            confirmLabel = t("确认退出"),
            danger = true,
            onConfirm = {
                Haptics.tick(context)
                confirmLogout = false
                vm.logout()
            },
            onDismiss = { confirmLogout = false },
        )
    }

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
            is UpdateState.Available -> showReleaseNotes = true
            else -> Unit
        }
    }
    if (showReleaseNotes && update is UpdateState.Available) {
        val release = update.release
        MessageDialog(
            title = t("发现新版本") + " " + release.version,
            text = release.notes.ifBlank { t("请前往浏览器查看并下载") },
            confirmLabel = t("稍后"),
            actionLabel = t("去下载"),
            onAction = { openUrl(context, release.url) },
            onDismiss = { showReleaseNotes = false },
        )
    }

    val scheme = MiuixTheme.colorScheme
    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            CollapsingTopBar(
                title = t("设置"),
                scrollBehavior = scrollBehavior,
                actions = {
                    val themeLabel = t("切换主题")
                    val themeState = when (themeMode) {
                        0 -> t("浅色")
                        1 -> t("深色")
                        else -> t("跟随系统")
                    }
                    IconButton(
                        onClick = { Haptics.tick(context); vm.cycleTheme() },
                        modifier = Modifier.semantics {
                            contentDescription = themeLabel
                            stateDescription = themeState
                        },
                    ) {
                        Text(
                            when (themeMode) {
                                0 -> "☀"
                                1 -> "☾"
                                else -> "◐"
                            },
                            style = MiuixTheme.textStyles.title2,
                        )
                    }
                },
            )
        },
    ) { padding ->
        // LazyColumn so nested scroll reaches the collapsing TopAppBar. All
        // cards live in a single item — there are few and it keeps the existing
        // card layout intact.
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(bottom = effectiveBottomPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
        item {
        Column {
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Text(t("后台运行"), style = MiuixTheme.textStyles.headline1)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (batteryOptimized) t("⚠ 电池优化开启，定时可能延迟") else t("✓ 已加入电池白名单"),
                    color = if (batteryOptimized) scheme.error else scheme.primary,
                    style = MiuixTheme.textStyles.body2,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    t("国产 ROM 请开启「自启动」，避免后台被杀"),
                    style = MiuixTheme.textStyles.body2,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                Row {
                    Button(
                        onClick = { Haptics.tick(context); openBatterySettings(context) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text(t("电池无限制"), maxLines = 1) }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = { Haptics.tick(context); openAppDetails(context) },
                        modifier = Modifier.weight(1f),
                    ) { Text(t("自启动设置"), maxLines = 1) }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
                val canExact = remember(resumeTick) { alarmManager?.canScheduleExactAlarms() == true }
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Text(t("精确闹钟"), style = MiuixTheme.textStyles.headline1)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (canExact) t("✓ 已允许精确闹钟，触发更准时") else t("⚠ 未允许精确闹钟，触发可能延迟数分钟"),
                        color = if (canExact) scheme.primary else scheme.error,
                        style = MiuixTheme.textStyles.body2,
                    )
                    if (!canExact) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { Haptics.tick(context); openExactAlarmSettings(context) },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) { Text(t("去开启精确闹钟")) }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Text(t("通知权限"), style = MiuixTheme.textStyles.headline1)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        t("未允许通知，执行结果与授权过期提醒不显示"),
                        color = scheme.error,
                        style = MiuixTheme.textStyles.body2,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { Haptics.tick(context); openNotificationSettings(context) },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text(t("去开启通知权限")) }
                }
                Spacer(Modifier.height(16.dp))
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                SwitchPreference(
                    checked = showExec,
                    onCheckedChange = { vm.setShowExecutionStatus(it) },
                    title = t("执行状态监测"),
                    summary = t("触发时显示进度与用时，仅前台刷新"),
                    switchColors = tickHubSwitchColors(),
                )
                SwitchPreference(
                    checked = runTrack,
                    onCheckedChange = { vm.setRunTrackingEnabled(it) },
                    title = t("执行结果通知"),
                    summary = t("任务完成后通知成功或失败，并显示真实用时"),
                    switchColors = tickHubSwitchColors(),
                )
                SwitchPreference(
                    checked = haptics,
                    onCheckedChange = { vm.setHapticsEnabled(it) },
                    title = t("触感反馈"),
                    summary = t("开关、滑动、拨轮、页面切换的短震动反馈"),
                    switchColors = tickHubSwitchColors(),
                )
            }
            Spacer(Modifier.height(16.dp))

            // China-only statutory holiday calendar — directly above debug log.
            Card(modifier = Modifier.fillMaxWidth()) {
                SwitchPreference(
                    checked = holidayEnabled,
                    onCheckedChange = { vm.setHolidayEnabled(it) },
                    title = t("中国法定节假日"),
                    summary = t("开启后可选用法定工作日/节假日周期，关闭则停用"),
                    switchColors = tickHubSwitchColors(),
                )
            }
            Spacer(Modifier.height(16.dp))

            // 点文字区进入日志页，右侧开关独立切换：用 BasicComponent + Switch。
            val openLogsLabel = t("打开调试日志")
            val debugLogSwitchLabel = t("调试日志开关")
            Card(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = t("调试日志"),
                    summary = t("点此查看/导出日志，分享前请检查隐私信息"),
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
            }
            Spacer(Modifier.height(16.dp))

            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Text(t("网络恢复机制"), style = MiuixTheme.textStyles.headline1)
                Spacer(Modifier.height(8.dp))
                Text(
                    t("到点唤醒手机，断网最多等 3 分钟，联网后触发"),
                    style = MiuixTheme.textStyles.body2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(16.dp))

            val curLang by L10n.lang.collectAsState()
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Text(t("语言"), style = MiuixTheme.textStyles.headline1)
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(
                        onClick = {
                            vm.setLanguage(L10n.Lang.ZH)
                            Haptics.tick(context)
                        },
                        enabled = curLang != L10n.Lang.ZH,
                        modifier = Modifier.weight(1f),
                    ) { Text("中文") }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = {
                            vm.setLanguage(L10n.Lang.EN)
                            Haptics.tick(context)
                        },
                        enabled = curLang != L10n.Lang.EN,
                        modifier = Modifier.weight(1f),
                    ) { Text("English") }
                }
            }
            Spacer(Modifier.height(16.dp))

            // About: version, update check with release notes, project link.
            Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                Text(t("关于"), style = MiuixTheme.textStyles.headline1)
                Spacer(Modifier.height(4.dp))
                Text(
                    t("当前版本") + " " + com.luxxcas.tickhub.BuildConfig.VERSION_NAME,
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActionText(
                        text = if (update is UpdateState.Checking) t("正在检查更新…") else t("检查更新"),
                        onClick = { vm.checkUpdate() },
                        enabled = update !is UpdateState.Checking,
                    )
                    Spacer(Modifier.width(20.dp))
                    ActionText(
                        text = t("项目地址"),
                        onClick = { openUrl(context, UpdateChecker.PROJECT_URL) },
                    )
                }
                if (update is UpdateState.Available) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        t("发现新版本") + " " + update.release.version,
                        style = MiuixTheme.textStyles.body2,
                        color = scheme.primary,
                    )
                    Row {
                        ActionText(
                            text = t("查看更新日志"),
                            onClick = { showReleaseNotes = true },
                        )
                        Spacer(Modifier.width(12.dp))
                        ActionText(
                            text = t("在浏览器打开"),
                            onClick = { openUrl(context, update.release.url) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(40.dp))

            Button(
                onClick = { Haptics.tick(context); confirmLogout = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(t("退出登录"), color = scheme.primary) }
            // Extra breathing room below the destructive button: the outer
            // bottom inset only covers the nav bar, not visual comfort.
            Spacer(Modifier.height(32.dp))
        }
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
