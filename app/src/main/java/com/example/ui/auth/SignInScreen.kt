package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.AuthValidators
import com.example.cloud.BackendStatus
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun SignInScreen(
    isBackendConfigured: Boolean,
    backendNotice: String,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onSignIn: (email: String, password: String) -> Unit,
    onGoogleSignIn: () -> Unit,
    onForgotPassword: () -> Unit,
    onNavigateToSignUp: () -> Unit,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backendStatus: BackendStatus = if (isBackendConfigured) BackendStatus.CONNECTED else BackendStatus.NOT_CONFIGURED,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    AuthScreenScaffold(
        eyebrow = "SIGN IN",
        title = "Welcome back.",
        subtitle = "Sign in with your SWIFT CUBE account or continue with Google.",
        onBack = onBack,
        modifier = modifier,
    ) {
        if (backendNotice.isNotBlank()) {
            AuthBackendNoticeBanner(notice = backendNotice, status = backendStatus)
        }
        if (errorMessage != null) {
            AuthMessageBanner(message = errorMessage, isError = true)
        }
        if (infoMessage != null) {
            AuthMessageBanner(message = infoMessage, isError = false)
        }

        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = null
                    onClearMessages()
                },
                label = { Text("Email address") },
                singleLine = true,
                isError = emailError != null,
                supportingText = emailError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_in_email_input"),
            )

            AuthPasswordField(
                value = password,
                onValueChange = {
                    password = it
                    passwordError = null
                    onClearMessages()
                },
                label = "Password",
                testTag = "sign_in_password_input",
                isError = passwordError != null,
                supportingText = passwordError,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onForgotPassword,
                    modifier = Modifier
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("sign_in_forgot_password_button"),
                ) {
                    Text(
                        text = "Forgot password?",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AuthPrimaryButton(
                label = "Sign In",
                loading = isLoading,
                onClick = {
                    val eErr = AuthValidators.validateEmail(email)
                    val pErr = AuthValidators.validateSignInPassword(password)
                    emailError = eErr
                    passwordError = pErr
                    if (eErr == null && pErr == null) {
                        onSignIn(email, password)
                    }
                },
                testTag = "sign_in_submit_button",
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "OR",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        }

        OutlinedButton(
            onClick = onGoogleSignIn,
            enabled = !isLoading,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("sign_in_google_button"),
        ) {
            Text(
                text = "Continue with Google",
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "New to Swift Cube?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onNavigateToSignUp,
                modifier = Modifier
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("sign_in_to_sign_up_button"),
            ) {
                Text(
                    text = "Create Account",
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}
