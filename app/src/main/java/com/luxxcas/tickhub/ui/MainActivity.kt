package com.luxxcas.tickhub.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luxxcas.tickhub.R
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.ui.theme.TickHubTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 权限结果无需缓存：SettingsScreen 在 onResume 时重新读取系统状态 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Install the decor view once so all haptics go through the system's
        // performHapticFeedback — the crisp, device-tuned HyperOS "da" feel.
        com.luxxcas.tickhub.util.Haptics.install(window.decorView)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { TickHubApp() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TickHubApp() {
    // Domain ViewModels share one AppGraph, so state/instances stay consistent.
    val authVm: AuthViewModel = viewModel()
    val repoVm: RepoViewModel = viewModel()
    val ruleVm: RuleViewModel = viewModel()
    val historyVm: HistoryViewModel = viewModel()
    val settingsVm: SettingsViewModel = viewModel()
    val loginState by authVm.login.collectAsState()
    val themeMode by authVm.themeMode.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    val darkTheme = when (themeMode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    // 应用内切换主题后同步状态栏/导航栏图标颜色。
    DisposableEffect(darkTheme) {
        (context as? android.app.Activity)?.window?.let { window ->
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
        onDispose { }
    }

    TickHubTheme(darkTheme = darkTheme) {
        // Composition-scoped (NOT rememberSaveable): saved state survives process
        // death, which would skip catch-up / alarm re-registration after the OS
        // kills us. Re-running on config change is idempotent and cheap.
        val startupDone = remember { mutableStateOf(false) }
        LaunchedEffect(loginState.isLoggedIn) {
            if (!loginState.isLoggedIn) {
                startupDone.value = false
                return@LaunchedEffect
            }
            if (!startupDone.value) {
                startupDone.value = true
                settingsVm.onAppReady()
                settingsVm.maybeAnnualHolidayRefresh()
            }
        }

        LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            if (loginState.isLoggedIn) settingsVm.onAppReady()
        }

        // Navigation stack: the single source of truth for which screen is shown.
        // Login / Main / RuleEdit / LogViewer are real destinations with back
        // stack, predictive back and state restoration — no Boolean switching.
        val backStack = rememberNavBackStack<Route>(Route.Login)
        LaunchedEffect(loginState.isLoggedIn) {
            if (loginState.isLoggedIn && backStack.firstOrNull() == Route.Login) {
                backStack.clear()
                backStack.add(Route.Main)
            } else if (!loginState.isLoggedIn && backStack.firstOrNull() != Route.Login) {
                backStack.clear()
                backStack.add(Route.Login)
            }
        }

        val glassBackdrop = rememberAppGlassBackdrop()
        CompositionLocalProvider(LocalGlassBackdrop provides glassBackdrop) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                transition = NavTransitions.MiuixDefault,
                effects = NavDisplayEffects(),
            ) {
                entry<Route.Login> {
                    LoginScreen(state = loginState, vm = authVm, configured = authVm.clientConfigured())
                }
                entry<Route.Main> {
                    MainScreen(
                        repoVm = repoVm,
                        ruleVm = ruleVm,
                        historyVm = historyVm,
                        settingsVm = settingsVm,
                        backdrop = glassBackdrop,
                        onCreateRule = { backStack.add(Route.RuleEditNew) },
                        onEditRule = { backStack.add(Route.RuleEdit(it)) },
                        onOpenLogs = { backStack.add(Route.LogViewer) },
                    )
                }
                entry<Route.RuleEditNew>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    RuleEditHost(
                        vm = ruleVm,
                        repoVm = repoVm,
                        existing = null,
                        onDone = { backStack.removeLastOrNull() },
                    )
                }
                entry<Route.RuleEdit>(swipeDismiss = NavSwipeDirection.LeftToRight) { route ->
                    RuleEditHost(
                        vm = ruleVm,
                        repoVm = repoVm,
                        existing = route.rule,
                        onDone = { backStack.removeLastOrNull() },
                    )
                }
                entry<Route.LogViewer>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    LogScreen(onBack = { backStack.removeLastOrNull() })
                }
            }
        }
    }
}

/** Pager host: one Scaffold, glass bars, one backdrop, horizontal page swipes. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainScreen(
    repoVm: RepoViewModel,
    ruleVm: RuleViewModel,
    historyVm: HistoryViewModel,
    settingsVm: SettingsViewModel,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop,
    onCreateRule: () -> Unit,
    onEditRule: (Rule) -> Unit,
    onOpenLogs: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val labels = listOf(t("仓库"), t("规则"), t("历史"), t("设置"))
    val icons = listOf(
        R.drawable.ic_folder_outlined,
        R.drawable.ic_alarm_outlined,
        R.drawable.ic_history_outlined,
        R.drawable.ic_settings_outlined,
    )
    val navItems = labels.mapIndexed { index, label ->
        GlassNavigationItem(
            icon = ImageVector.vectorResource(icons[index]),
            label = label,
            contentDescription = label,
        )
    }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.background,
        bottomBar = {
            GlassNavigationBar(
                items = navItems,
                selectedIndex = pagerState.currentPage,
                onSelect = { index ->
                    scope.launch { pagerState.animateScrollToPage(index) }
                    com.luxxcas.tickhub.util.Haptics.tick(context)
                },
                backdrop = backdrop,
            )
        },
    ) { outerPadding ->
        val bottomPadding = outerPadding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(MiuixTheme.colorScheme.surface)
        ) {
            HorizontalPager(state = pagerState) { page ->
                when (page) {
                    0 -> ReposScreen(repoVm, bottomPadding)
                    1 -> RulesScreen(ruleVm, bottomPadding, onCreateRule, onEditRule)
                    2 -> HistoryScreen(historyVm, bottomPadding)
                    3 -> SettingsScreen(settingsVm, bottomPadding, onOpenLogs = onOpenLogs)
                }
            }
        }
    }
}

/** Host for RuleEditScreen: owns the edit-save semantics + navigation result. */
@Composable
private fun RuleEditHost(
    vm: RuleViewModel,
    repoVm: RepoViewModel,
    existing: Rule?,
    onDone: () -> Unit,
) {
    val snapshot by repoVm.snapshot.collectAsState(initial = com.luxxcas.tickhub.data.ScanSnapshot())
    val selectedWorkflows = snapshot.workflows.filter { it.selected }
    RuleEditScreen(
        workflows = selectedWorkflows,
        repoNames = snapshot.repos.associateBy { it.id }.mapValues { it.value.fullName },
        existing = existing,
        onSave = { rules ->
            // editing a single-repo rule keeps its id; multi-repo splits get fresh ids
            val finalRules = if (existing != null && rules.size == 1) {
                listOf(rules.first().copy(id = existing.id))
            } else rules
            finalRules.forEach { vm.saveRule(it) }
            if (existing != null && rules.size > 1) vm.deleteRule(existing.id)
            onDone()
        },
        onCancel = onDone,
    )
}
