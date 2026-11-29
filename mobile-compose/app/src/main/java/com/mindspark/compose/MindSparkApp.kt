package com.mindspark.compose

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mindspark.compose.core.auth.AuthUiState
import com.mindspark.compose.core.auth.AuthViewModel
import com.mindspark.compose.core.session.SessionReset
import com.mindspark.compose.features.auth.LoginScreen
import com.mindspark.compose.features.billing.ui.BillingScreen
import com.mindspark.compose.features.billing.ui.BillingViewModel
import com.mindspark.compose.features.notifications.ui.BellButton
import com.mindspark.compose.features.notifications.ui.NotificationsSheet
import com.mindspark.compose.features.notifications.ui.NotificationsViewModel
import com.mindspark.compose.features.rooms.ui.HomeScreen
import com.mindspark.compose.features.sessions.ui.SessionsScreen
import com.mindspark.compose.features.whiteboard.ui.RoomScreen
import com.mindspark.compose.ui.Routes
import com.mindspark.compose.ui.shell.MainScaffold
import com.mindspark.compose.ui.theme.MindSparkTheme

@Composable
fun MindSparkApp() {
    MindSparkTheme {
        val context = LocalContext.current
        val app = context.applicationContext as MindSparkApplication
        val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
        val authState by authViewModel.uiState.collectAsState()
        val notificationsViewModel: NotificationsViewModel = viewModel(factory = NotificationsViewModel.Factory)
        val billingViewModel: BillingViewModel = viewModel(
            factory = BillingViewModel.Factory(
                repository = app.container.billingRepository,
                pendingStore = app.container.pendingCheckoutStore,
                refreshToken = {
                    try {
                        app.container.authService.refreshAccessToken(null)
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            )
        )
        val sessionReset = remember(app, notificationsViewModel, billingViewModel) {
            SessionReset(
                resetNotifications = { notificationsViewModel.reset() },
                resetBilling = { billingViewModel.reset() },
                clearPendingCheckout = { app.container.pendingCheckoutStore.clear() },
                clearImageCache = { app.container.imageCache.clear() }
            )
        }
        val notifState by notificationsViewModel.uiState.collectAsState()
        val navigateTo by notificationsViewModel.navigateTo.collectAsState()
        var showNotifications by remember { mutableStateOf(false) }
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        LaunchedEffect(authState) {
            sessionReset.onAuthState(authState)
            when (authState) {
                is AuthUiState.SignedIn -> {
                    if (navController.currentDestination?.route == Routes.LOGIN ||
                        navController.currentDestination?.route == null
                    ) {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                is AuthUiState.SignedOut -> {
                    showNotifications = false
                    if (navController.currentDestination?.route != Routes.LOGIN) {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.HOME) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                else -> Unit
            }
        }

        LaunchedEffect(navigateTo) {
            val target = navigateTo ?: return@LaunchedEffect
            showNotifications = false
            navController.navigate(target) {
                launchSingleTop = true
            }
            notificationsViewModel.navigated()
        }

        val username = (authState as? AuthUiState.SignedIn)?.user?.username

        val updatePasswordLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            app.container.loginLauncher.handleResult(
                data = result.data,
                onTokens = { tokens -> authViewModel.onLoginResult(tokens) },
                onError = {},
                onCancelled = {}
            )
        }

        val deleteAccountLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val status = app.container.loginLauncher.actionStatus(result.data)
            if (status == "success") {
                authViewModel.signOut()
            } else if (status != "cancelled") {
                app.container.loginLauncher.handleResult(
                    data = result.data,
                    onTokens = {},
                    onError = { authViewModel.signOut() },
                    onCancelled = {}
                )
            }
        }

        MainScaffold(
            currentRoute = currentRoute,
            username = username,
            isSignedIn = authState is AuthUiState.SignedIn,
            onStartPolling = { notificationsViewModel.startPolling() },
            onStopPolling = { notificationsViewModel.stopPolling() },
            onEditPassword = {
                updatePasswordLauncher.launch(app.container.loginLauncher.updatePasswordIntent())
            },
            onDeleteAccount = {
                deleteAccountLauncher.launch(app.container.loginLauncher.deleteAccountIntent())
            },
            bell = {
                BellButton(
                    unread = notifState.unread,
                    onClick = {
                        showNotifications = true
                        notificationsViewModel.load()
                    }
                )
            },
            onSelectRoute = { route ->
                navController.navigate(route) {
                    popUpTo(Routes.HOME)
                    launchSingleTop = true
                }
            },
            onSignOut = { authViewModel.signOut() }
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.LOGIN
            ) {
                composable(Routes.LOGIN) {
                    LoginScreen(
                        viewModel = authViewModel,
                        loginLauncher = app.container.loginLauncher
                    )
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        onOpenRoom = { roomId ->
                            navController.navigate(Routes.room(roomId))
                        },
                        onSignOut = { authViewModel.signOut() },
                        onUpgrade = {
                            navController.navigate(Routes.BILLING) {
                                popUpTo(Routes.HOME)
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(Routes.SESSIONS) {
                    val sessionsVm: com.mindspark.compose.features.sessions.ui.SessionsViewModel = viewModel(
                        factory = com.mindspark.compose.features.sessions.ui.SessionsViewModel.Factory(
                            app.container.sessionRepository
                        )
                    )
                    SessionsScreen(
                        viewModel = sessionsVm,
                        onOpenReport = { id -> navController.navigate("session-detail/$id") }
                    )
                }
                composable("session-detail/{id}") { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    val detailVm: com.mindspark.compose.features.sessions.ui.SessionDetailViewModel = viewModel(
                        key = "session-$id",
                        factory = com.mindspark.compose.features.sessions.ui.SessionDetailViewModel.Factory(
                            snapshotId = id,
                            repository = app.container.sessionRepository
                        )
                    )
                    com.mindspark.compose.features.sessions.ui.SessionDetailScreen(
                        viewModel = detailVm,
                        exportSaver = app.container.exportSaver,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.BILLING) {
                    BillingScreen(viewModel = billingViewModel)
                }
                composable(Routes.ROOM) { entry ->
                    val roomId = entry.arguments?.getString("roomId").orEmpty()
                    RoomScreen(
                        roomId = roomId,
                        onBack = { navController.popBackStack() },
                        onOpenBilling = {
                            navController.navigate(Routes.BILLING) {
                                popUpTo(Routes.HOME)
                                launchSingleTop = true
                            }
                        },
                        onOpenSession = { sessionId ->
                            navController.navigate(Routes.sessionDetail(sessionId))
                        }
                    )
                }
            }
        }
        if (showNotifications) {
            NotificationsSheet(
                state = notifState,
                onDismiss = { showNotifications = false },
                onMarkAllRead = { notificationsViewModel.markAllRead() },
                onItemClick = { item -> notificationsViewModel.onItemClick(item) },
                onDelete = { id -> notificationsViewModel.delete(id) }
            )
        }
    }
}
