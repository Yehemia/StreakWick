package id.streakwick.app.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.streakwick.app.R
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.di.AppContainer
import id.streakwick.app.engine.StreakForegroundService
import id.streakwick.app.ui.components.StreakBottomBar
import id.streakwick.app.ui.components.StreakMainTab
import id.streakwick.app.ui.components.SystemPermissionHelper
import id.streakwick.app.ui.screens.history.HistoryDetailScreen
import id.streakwick.app.ui.screens.history.HistoryScreen
import id.streakwick.app.ui.screens.history.HistoryViewModel
import id.streakwick.app.ui.screens.home.HomeScreen
import id.streakwick.app.ui.screens.home.HomeViewModel
import id.streakwick.app.ui.screens.login.LoginViewModel
import id.streakwick.app.ui.screens.login.LoginWebViewScreen
import id.streakwick.app.ui.screens.messages.MessagePoolScreen
import id.streakwick.app.ui.screens.messages.MessagePoolViewModel
import id.streakwick.app.ui.screens.settings.AutostartGuideScreen
import id.streakwick.app.ui.screens.settings.SettingsScreen
import id.streakwick.app.ui.screens.settings.SettingsViewModel
import id.streakwick.app.ui.screens.targets.TargetsScreen
import id.streakwick.app.ui.screens.targets.TargetsViewModel
import id.streakwick.app.ui.theme.StreakTheme
import kotlinx.coroutines.launch

sealed interface PendingDeepLink {
    data object OpenLogin : PendingDeepLink
    data class OpenHistory(val runLogId: Long) : PendingDeepLink
    data class TriggerRunNow(val source: TriggerSource) : PendingDeepLink
}

private object StreakRoutes {
    const val LOGIN_BASE = "login"
    const val LOGIN = "login?verify={verify}"
    const val MESSAGES = "messages"
    const val HISTORY_DETAIL = "history/{runLogId}"
    const val AUTOSTART_GUIDE = "autostart_guide"

    fun loginRoute(verificationMode: Boolean) = "$LOGIN_BASE?verify=$verificationMode"
    fun historyDetailRoute(runLogId: Long) = "history/$runLogId"
}

@Composable
fun StreakNavHost(
    container: AppContainer,
    pendingDeepLink: PendingDeepLink?,
    onDeepLinkConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = StreakMainTab.entries.any { it.route == currentRoute }

    var permissionSnapshot by remember {
        mutableStateOf(SystemPermissionHelper.checkPermissions(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionSnapshot = SystemPermissionHelper.checkPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        permissionSnapshot = SystemPermissionHelper.checkPermissions(context)
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            SystemPermissionHelper.openNotificationSettings(context)
        }
    }

    LaunchedEffect(pendingDeepLink) {
        when (pendingDeepLink) {
            PendingDeepLink.OpenLogin -> {
                navController.navigate(StreakRoutes.loginRoute(verificationMode = false))
                onDeepLinkConsumed()
            }
            is PendingDeepLink.OpenHistory -> {
                navController.navigate(StreakRoutes.historyDetailRoute(pendingDeepLink.runLogId))
                onDeepLinkConsumed()
            }
            is PendingDeepLink.TriggerRunNow -> {
                StreakForegroundService.startRun(
                    context = context,
                    triggerSource = pendingDeepLink.source,
                )
                onDeepLinkConsumed()
            }
            null -> Unit
        }
    }

    Scaffold(
        containerColor = StreakTheme.colors.wine950,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                StreakBottomBar(
                    currentRoute = currentRoute.orEmpty(),
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(StreakMainTab.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StreakTheme.colors.wine950),
        ) {
            NavHost(
                navController = navController,
                startDestination = StreakMainTab.HOME.route,
                modifier = if (showBottomBar) Modifier else Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
                composable(StreakMainTab.HOME.route) {
                    val vm: HomeViewModel = viewModel(
                        factory = simpleFactory {
                            HomeViewModel(
                                preferencesDataSource = container.preferencesDataSource,
                                targetRepository = container.targetRepository,
                                runLogRepository = container.runLogRepository,
                                runStateHolder = container.runStateHolder,
                                alarmScheduler = container.alarmScheduler,
                            )
                        },
                    )
                    HomeScreen(
                        viewModel = vm,
                        permissionSnapshot = permissionSnapshot,
                        onRunNow = {
                            StreakForegroundService.startRun(context, TriggerSource.MANUAL)
                        },
                        onStopRun = {
                            StreakForegroundService.requestStop(context)
                        },
                        onRetryFailedTargets = { targetIds ->
                            StreakForegroundService.startRun(
                                context = context,
                                triggerSource = TriggerSource.RETRY_FAILED_ONLY,
                                targetIds = targetIds,
                            )
                        },
                        onOpenLogin = { verify ->
                            navController.navigate(StreakRoutes.loginRoute(verify))
                        },
                        onOpenTargetsTab = {
                            navController.navigate(StreakMainTab.TARGETS.route) {
                                popUpTo(StreakMainTab.HOME.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenHistoryDetail = { runId ->
                            navController.navigate(StreakRoutes.historyDetailRoute(runId))
                        },
                        onRequestNotificationPermission = requestNotifications,
                        onOpenExactAlarmSettings = { SystemPermissionHelper.openExactAlarmSettings(context) },
                        onOpenBatterySettings = { SystemPermissionHelper.openBatteryOptimizationSettings(context) },
                        contentPadding = innerPadding,
                    )
                }

                composable(StreakMainTab.TARGETS.route) {
                    val vm: TargetsViewModel = viewModel(
                        factory = simpleFactory {
                            TargetsViewModel(
                                targetRepository = container.targetRepository,
                                preferencesDataSource = container.preferencesDataSource,
                            )
                        },
                    )
                    TargetsScreen(
                        viewModel = vm,
                        onForceSendTarget = { targetId ->
                            StreakForegroundService.startRun(
                                context = context,
                                triggerSource = TriggerSource.MANUAL,
                                targetIds = listOf(targetId),
                                forceSingle = true,
                            )
                        },
                        contentPadding = innerPadding,
                    )
                }

                composable(StreakMainTab.HISTORY.route) {
                    val vm: HistoryViewModel = viewModel(
                        factory = simpleFactory {
                            HistoryViewModel(container.runLogRepository)
                        },
                    )
                    HistoryScreen(
                        viewModel = vm,
                        onOpenDetail = { runId ->
                            navController.navigate(StreakRoutes.historyDetailRoute(runId))
                        },
                        contentPadding = innerPadding,
                    )
                }

                composable(StreakMainTab.SETTINGS.route) {
                    val vm: SettingsViewModel = viewModel(
                        factory = simpleFactory {
                            SettingsViewModel(
                                preferencesDataSource = container.preferencesDataSource,
                                sessionRepository = container.sessionRepository,
                                messagePoolRepository = container.messagePoolRepository,
                                alarmScheduler = container.alarmScheduler,
                            )
                        },
                    )
                    SettingsScreen(
                        viewModel = vm,
                        permissionSnapshot = permissionSnapshot,
                        onOpenLoginWebView = { verify ->
                            navController.navigate(StreakRoutes.loginRoute(verify))
                        },
                        onOpenMessagePool = {
                            navController.navigate(StreakRoutes.MESSAGES)
                        },
                        onOpenAutostartGuide = {
                            navController.navigate(StreakRoutes.AUTOSTART_GUIDE)
                        },
                        onRequestNotificationPermission = requestNotifications,
                        onOpenExactAlarmSettings = { SystemPermissionHelper.openExactAlarmSettings(context) },
                        onOpenBatterySettings = { SystemPermissionHelper.openBatteryOptimizationSettings(context) },
                        contentPadding = innerPadding,
                    )
                }

                composable(
                    route = StreakRoutes.LOGIN,
                    arguments = listOf(
                        navArgument("verify") {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                    ),
                ) { entry ->
                    val verify = entry.arguments?.getBoolean("verify") == true
                    val vm: LoginViewModel = viewModel(
                        factory = simpleFactory {
                            LoginViewModel(container.sessionRepository)
                        },
                    )
                    LoginWebViewScreen(
                        viewModel = vm,
                        verificationMode = verify,
                        onBack = { navController.popBackStack() },
                        onLoginSuccess = {
                            navController.popBackStack()
                            scope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.login_success_snackbar))
                            }
                        },
                        onVerificationSuccess = {
                            navController.popBackStack()
                            scope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.login_verified_snackbar))
                            }
                        },
                    )
                }

                composable(StreakRoutes.MESSAGES) {
                    val vm: MessagePoolViewModel = viewModel(
                        factory = simpleFactory {
                            MessagePoolViewModel(container.messagePoolRepository)
                        },
                    )
                    MessagePoolScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = StreakRoutes.HISTORY_DETAIL,
                    arguments = listOf(
                        navArgument("runLogId") { type = NavType.LongType },
                    ),
                ) { entry ->
                    val runLogId = entry.arguments?.getLong("runLogId") ?: 0L
                    val vm: HistoryViewModel = viewModel(
                        factory = simpleFactory {
                            HistoryViewModel(container.runLogRepository)
                        },
                    )
                    HistoryDetailScreen(
                        runLogId = runLogId,
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(StreakRoutes.AUTOSTART_GUIDE) {
                    AutostartGuideScreen(
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

private inline fun <reified T : ViewModel> simpleFactory(
    crossinline creator: () -> T,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
}
