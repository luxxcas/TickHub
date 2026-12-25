package com.luxxcas.tickhub.ui
/**
 * Single-Activity host. Owns the Miuix navigation stack and routes to page controllers;
 * the single Scaffold with glass bars lives inside [MainScreen].
 */

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.util.t
import com.luxxcas.tickhub.ui.theme.TickHubTheme
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Waiting
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects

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
    val prefsReady by settingsVm.prefsReady.collectAsState()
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
                        prefsReady = prefsReady,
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

/** Official floating-bar inset: keeps the capsule clear of rounded-screen corners. */
private val NavigationHorizontalInset = 24.dp

/**
 * Main shell: ONE Scaffold owns the glass top bar and bottom bar. Content pages
 * are pure content, so the backdrop records only opaque pages and never samples
 * the glass surfaces themselves.
 */
@Composable
private fun MainScreen(
    repoVm: RepoViewModel,
    ruleVm: RuleViewModel,
    historyVm: HistoryViewModel,
    settingsVm: SettingsViewModel,
    prefsReady: Boolean,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop,
    onCreateRule: () -> Unit,
    onEditRule: (Rule) -> Unit,
    onOpenLogs: () -> Unit,
) {
    // Tabs are switched by bottom-bar clicks, not horizontal swipes.
    var currentPage by rememberSaveable { mutableIntStateOf(0) }
    // One scroll behavior per page: switching tabs must not inherit the
    // previous page's collapsed/overscroll state.
    val reposScrollBehavior = rememberCollapsingTopBar()
    val rulesScrollBehavior = rememberCollapsingTopBar()
    val historyScrollBehavior = rememberCollapsingTopBar()
    val settingsScrollBehavior = rememberCollapsingTopBar()
    // Current page's listState.canScrollBackward, reported by the page itself.
    // Drives the official explicit-overlap GlassTopAppBar overload.
    var contentScrolled by remember { mutableStateOf(false) }
    val reportScrolled: (Boolean) -> Unit = { contentScrolled = it }
    val pageScrollBehaviors = listOf(
        reposScrollBehavior, rulesScrollBehavior, historyScrollBehavior, settingsScrollBehavior,
    )
    // Shell only routes. Each page controller owns its UI state, top-bar
    // actions and content — no god-shell state, no scattered top-bar helpers.
    val reposPage = rememberReposPageController(repoVm)
    val rulesPage = rememberRulesPageController(ruleVm, repoVm).also { it.onCreateRule = onCreateRule }
    val historyPage = rememberHistoryPageController(historyVm)
    val settingsPage = rememberSettingsPageController(settingsVm).also {
        it.onOpenLogs = onOpenLogs
    }

    val labels = listOf(t("仓库"), t("任务"), t("记录"), t("设置"))
    // ImageVector 转换与语言无关，重组时复用，避免每次重建 4 个矢量对象。
    val icons = remember {
        listOf(
            MiuixIcons.Symbol.Folder.toImageVector(),
            MiuixIcons.Symbol.Notes.toImageVector(),
            MiuixIcons.Symbol.Waiting.toImageVector(),
            MiuixIcons.Symbol.Settings.toImageVector(),
        )
    }
    val navItems = labels.mapIndexed { index, label ->
        GlassNavigationItem(icon = icons[index], label = label, contentDescription = label)
    }

    Scaffold(
        topBar = {
            when (currentPage) {
                0 -> CollapsingTopBar(
                    title = t("仓库与工作流"),
                    scrollBehavior = reposScrollBehavior,
                    isContentScrolled = contentScrolled,
                    actions = { GlassTopBarActions { reposPage.TopBarActions() } },
                )
                1 -> CollapsingTopBar(
                    title = t("任务"),
                    scrollBehavior = rulesScrollBehavior,
                    isContentScrolled = contentScrolled,
                    actions = { GlassTopBarActions { rulesPage.TopBarActions() } },
                )
                2 -> CollapsingTopBar(
                    title = t("记录"),
                    scrollBehavior = historyScrollBehavior,
                    isContentScrolled = contentScrolled,
                    actions = { GlassTopBarActions { historyPage.TopBarActions() } },
                )
                else -> CollapsingTopBar(
                    title = t("设置"),
                    scrollBehavior = settingsScrollBehavior,
                    isContentScrolled = contentScrolled,
                )
            }
        },
        bottomBar = {
            GlassNavigationBar(
                items = navItems,
                selectedIndex = currentPage,
                onSelect = { index ->
                    if (index != currentPage) {
                        reposPage.resetTransientState()
                        rulesPage.resetTransientState()
                        historyPage.resetTransientState()
                        settingsPage.resetTransientState()
                        // Reset the target page's collapsing top-bar state synchronously
                        // before composition; otherwise the entering page briefly renders
                        // with a stale collapsed title / band → a visible one-frame flicker.
                        pageScrollBehaviors[index].state.apply {
                            heightOffsetLimit = 0f
                            heightOffset = 0f
                            contentOffset = 0f
                            overscrollOffset = 0f
                        }
                        contentScrolled = false
                        currentPage = index
                    }
                    com.luxxcas.tickhub.util.Haptics.tick()
                },
                backdrop = backdrop,
                // Miuix official floating-bar usage: 24.dp keeps the capsule
                // away from the display corners. rc06 owns the bottom safe area.
                modifier = Modifier.padding(horizontal = NavigationHorizontalInset),
            )
        },
    ) { contentPadding ->
        // Record the FULL canvas (including the area behind the floating bars)
        // so glass bars refract real content. Pages receive the insets as their
        // own content padding; bars live in the Scaffold, outside this layer.
        PageCanvas(backdrop) {
            // 偏好与自定义排序首次读盘完成前不组合页面内容：否则首帧会按默认
            // 顺序渲染，随后 orders 回灌触发一次「默认 → 自定义」的重排动画。
            // 玻璃顶栏/底栏保持就位，读盘通常只需几十毫秒。
            if (prefsReady) {
                androidx.compose.runtime.key(currentPage) {
                    when (currentPage) {
                        0 -> reposPage.Content(reposScrollBehavior, contentPadding, reportScrolled)
                        1 -> rulesPage.Content(rulesScrollBehavior, contentPadding, onEditRule, reportScrolled)
                        2 -> historyPage.Content(historyScrollBehavior, contentPadding, reportScrolled)
                        3 -> settingsPage.Content(settingsScrollBehavior, contentPadding, reportScrolled)
                    }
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
    val snapshot by repoVm.snapshot.collectAsState()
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
        onBack = onDone,
    )
}
