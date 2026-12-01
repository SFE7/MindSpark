package com.mindspark.compose.features.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.R
import com.mindspark.compose.core.auth.AuthUiState
import com.mindspark.compose.core.auth.AuthViewModel
import com.mindspark.compose.core.auth.LoginLauncher
import com.mindspark.compose.ui.components.GlassPanel
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.StarfieldBackground
import com.mindspark.compose.ui.theme.MindSparkTheme
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    loginLauncher: LoginLauncher,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        loginLauncher.handleResult(
            data = result.data,
            onTokens = { tokens -> viewModel.onLoginResult(tokens) },
            onError = { msg -> viewModel.onLoginError(msg) },
            onCancelled = { viewModel.onLoginCancelled() }
        )
    }

    val errorState = uiState as? AuthUiState.Error
    LoginContent(
        isBusy = uiState is AuthUiState.Loading,
        errorMessage = errorState?.message,
        onSignInClick = { launcher.launch(loginLauncher.authIntent()) },
        onRetryClick = if (errorState?.showRetry == true) { { viewModel.retryRestore() } } else null,
        modifier = modifier
    )
}

@Composable
fun LoginContent(
    isBusy: Boolean,
    errorMessage: String?,
    onSignInClick: () -> Unit,
    onRetryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    StarfieldBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mindspark_mascot),
                        contentDescription = stringResource(R.string.brand_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(88.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.brand_name),
                        color = MsColors.Text,
                        fontFamily = MsFonts.Display,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.login_subtitle),
                        color = MsColors.TextSecondary,
                        fontFamily = MsFonts.Body,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(28.dp))

                    MsButton(
                        onClick = onSignInClick,
                        enabled = !isBusy,
                        kind = MsButtonKind.Primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.sign_in_button),
                                fontFamily = MsFonts.Body,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = errorMessage,
                            color = MsColors.Error,
                            fontFamily = MsFonts.Body,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        if (onRetryClick != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MsButton(
                                onClick = onRetryClick,
                                enabled = !isBusy,
                                kind = MsButtonKind.Ghost,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.action_retry),
                                    fontFamily = MsFonts.Body,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginContentPreview() {
    MindSparkTheme {
        LoginContent(
            isBusy = false,
            errorMessage = null,
            onSignInClick = {}
        )
    }
}
