package com.mindspark.compose.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mindspark.compose.ui.Routes
import com.mindspark.compose.ui.components.MindSparkWordmark
import com.mindspark.compose.ui.theme.MsColors

private val shellRoutes = setOf(
    Routes.HOME,
    Routes.SESSIONS,
    Routes.BILLING
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    currentRoute: String?,
    username: String?,
    onSelectRoute: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    isSignedIn: Boolean = false,
    onStartPolling: () -> Unit = {},
    onStopPolling: () -> Unit = {},
    onEditPassword: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    bell: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val showShellChrome = currentRoute in shellRoutes
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(isSignedIn, lifecycleOwner) {
        if (!isSignedIn) {
            onStopPolling()
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> onStartPolling()
                    Lifecycle.Event.ON_STOP -> onStopPolling()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                onStartPolling()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                onStopPolling()
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            if (showShellChrome) {
                TopAppBar(
                    title = { MindSparkWordmark(compact = true) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MsColors.Surface.copy(alpha = 0.85f),
                        titleContentColor = MsColors.Text
                    ),
                    actions = {
                        bell()
                        AccountMenu(
                            username = username,
                            onSignOut = onSignOut,
                            onEditPassword = onEditPassword,
                            onDeleteAccount = onDeleteAccount
                        )
                    }
                )
            }
        },
        bottomBar = {
            if (showShellChrome) {
                BottomNavBar(
                    currentRoute = currentRoute,
                    onSelectRoute = onSelectRoute
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            content(innerPadding)
        }
    }
}
