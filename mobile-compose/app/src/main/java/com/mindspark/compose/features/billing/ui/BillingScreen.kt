package com.mindspark.compose.features.billing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mindspark.compose.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mindspark.compose.core.share.BrowserLauncher
import com.mindspark.compose.features.billing.logic.PlanRules
import com.mindspark.compose.features.billing.model.Plan
import com.mindspark.compose.ui.ConnectionErrorView
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.StarfieldBackground
import com.mindspark.compose.ui.components.StatusBadge
import com.mindspark.compose.ui.components.StatusBadgeKind
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun BillingScreen(
    viewModel: BillingViewModel,
    modifier: Modifier = Modifier,
    onOpenBrowser: ((String) -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()
    val openBrowser by viewModel.openBrowser.collectAsState()
    val simulatedPlan by viewModel.simulatedPlan.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showCancelDialog by remember { mutableStateOf(false) }
    var browserError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.verifyPending()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (state is BillingUiState.Loading) {
            viewModel.loadAll()
        }
    }

    LaunchedEffect(openBrowser) {
        val url = openBrowser ?: return@LaunchedEffect
        if (onOpenBrowser != null) {
            onOpenBrowser(url)
        } else if (!BrowserLauncher(context).open(url)) {
            browserError = "No browser available"
        }
        viewModel.browserOpened()
    }

    StarfieldBackground(modifier = modifier.fillMaxSize()) {
        when (val current = state) {
            is BillingUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MsColors.Primary)
                }
            }
            is BillingUiState.Error -> {
                ConnectionErrorView(
                    message = current.message,
                    onRetry = { viewModel.loadAll() }
                )
            }
            is BillingUiState.Ready -> {
                BillingReadyContent(
                    state = current,
                    browserError = browserError,
                    onDismissBrowserError = { browserError = null },
                    onRetryVerification = { viewModel.verifyPending() },
                    onDismissNotice = { viewModel.dismissPending() },
                    onDismissError = { viewModel.dismissError() },
                    onCancelClick = { showCancelDialog = true },
                    onPlanAction = { viewModel.openCheckout(it) }
                )
            }
        }
    }

    simulatedPlan?.let { plan ->
        val submitting = (state as? BillingUiState.Ready)?.submitting == true
        SimulatedCheckoutDialog(
            plan = plan,
            submitting = submitting,
            onConfirm = { viewModel.submitSimulated(plan) },
            onDismiss = { viewModel.dismissSimulated() }
        )
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            containerColor = MsColors.SurfaceRaised,
            title = {
                Text(
                    text = "Cancel subscription?",
                    color = MsColors.Text,
                    fontFamily = MsFonts.Display,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Your account will return to the Free plan. All existing rooms remain active.",
                    color = MsColors.TextMuted,
                    fontFamily = MsFonts.Body
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        viewModel.cancel()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MsColors.Error)
                ) {
                    Text("Cancel subscription", fontFamily = MsFonts.Body)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Keep plan", color = MsColors.TextMuted, fontFamily = MsFonts.Body)
                }
            }
        )
    }
}

@Composable
private fun BillingReadyContent(
    state: BillingUiState.Ready,
    browserError: String?,
    onDismissBrowserError: () -> Unit,
    onRetryVerification: () -> Unit,
    onDismissNotice: () -> Unit,
    onDismissError: () -> Unit,
    onCancelClick: () -> Unit,
    onPlanAction: (Plan) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.billing_title),
                    color = MsColors.Text,
                    fontFamily = MsFonts.Display,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall
                )
                val isPolar = state.paymentConfig.mode == "POLAR_SANDBOX"
                StatusBadge(
                    label = if (isPolar) "Polar Sandbox Checkout" else "Simulated Billing",
                    kind = if (isPolar) StatusBadgeKind.Info else StatusBadgeKind.Warning
                )
            }
        }

        if (state.verifying) {
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MsColors.Primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Verifying payment…",
                            color = MsColors.Text,
                            fontFamily = MsFonts.Body
                        )
                    }
                }
            }
        }

        state.notice?.let { notice ->
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = notice,
                            color = MsColors.Text,
                            fontFamily = MsFonts.Body
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onDismissNotice) {
                                Text("Dismiss", color = MsColors.TextMuted, fontFamily = MsFonts.Body)
                            }
                        }
                    }
                }
            }
        }

        val errText = browserError ?: state.error
        if (errText != null) {
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = errText,
                            color = MsColors.Error,
                            fontFamily = MsFonts.Body
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (browserError != null) {
                                TextButton(onClick = onDismissBrowserError) {
                                    Text("Dismiss", color = MsColors.TextMuted, fontFamily = MsFonts.Body)
                                }
                            } else {
                                if (state.hasPendingCheckout) {
                                    TextButton(onClick = onRetryVerification) {
                                        Text("Retry verification", color = MsColors.Primary, fontFamily = MsFonts.Body)
                                    }
                                }
                                TextButton(onClick = onDismissError) {
                                    Text("Dismiss", color = MsColors.TextMuted, fontFamily = MsFonts.Body)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            CurrentPlanCard(
                subscription = state.subscription,
                activeRooms = state.activeRooms,
                onCancelClick = onCancelClick
            )
        }

        item {
            Text(
                text = "Available Plans",
                color = MsColors.Text,
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(state.plans, key = { it.code }) { plan ->
            PlanCard(
                plan = plan,
                action = PlanRules.buttonFor(plan.code, state.subscription),
                submitting = state.submitting,
                onActionClick = onPlanAction
            )
        }

        if (state.history.isNotEmpty()) {
            item {
                Text(
                    text = "Billing History",
                    color = MsColors.Text,
                    fontFamily = MsFonts.Display,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(state.history, key = { it.id }) { record ->
                BillingHistoryItem(record = record)
            }
        }
    }
}
