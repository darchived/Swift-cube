package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.ActivationLinkStatus
import com.example.auth.AuthValidators
import com.example.cloud.BackendStatus
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun ForgotPasswordScreen(
    isBackendConfigured: Boolean,
    backendNotice: String,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onSubmitReset: (username: String) -> Unit,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    recoveryInstructions: String? = null,
    submittedUsername: String? = null,
    onClearInstructions: () -> Unit = {},
    backendStatus: BackendStatus = if (isBackendConfigured) {
        BackendStatus.AUTHENTICATION_REQUIRED
    } else {
        BackendStatus.CONFIGURATION_MISSING
    },
) {
    var username by rememberSaveable { mutableStateOf("") }
    var usernameError by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    if (recoveryInstructions != null) {
        AuthScreenScaffold(
            eyebrow = "RECOVERY INSTRUCTIONS",
            title = "Next steps for recovery.",
            subtitle = "Submitted username: @${submittedUsername.orEmpty()}",
            onBack = {
                onClearInstructions()
                onBack()
            },
            modifier = modifier,
        ) {
            HairlinePanel {
                Column(
                    modifier = Modifier.padding(SwiftCubeSpacing.Base),
                    verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                ) {
                    Text(
                        text = "PRIVACY & STATUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = recoveryInstructions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "SWIFT CUBE never reveals whether a username exists, never exposes registered email addresses, and does not generate fake reset links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AuthPrimaryButton(
                label = "Back to Sign In",
                loading = false,
                onClick = {
                    onClearInstructions()
                    onBack()
                },
                testTag = "forgot_password_return_login_button",
            )
        }
        return
    }

    AuthScreenScaffold(
        eyebrow = "PASSWORD RECOVERY",
        title = "Reset your password.",
        subtitle = "Enter your SWIFT username to view account recovery instructions. Registered email addresses are never displayed here.",
        onBack = onBack,
        modifier = modifier,
    ) {
        if (backendStatus != BackendStatus.CONNECTED) {
            AuthBackendNoticeBanner(notice = backendNotice, status = backendStatus)
        }
        if (errorMessage != null) {
            AuthMessageBanner(message = errorMessage, isError = true)
        }
        if (infoMessage != null) {
            AuthMessageBanner(message = infoMessage, isError = false)
        }

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it.take(AuthValidators.USERNAME_MAX_LENGTH)
                usernameError = null
                onClearMessages()
            },
            label = { Text("SWIFT username (max 8 characters)") },
            singleLine = true,
            isError = usernameError != null,
            supportingText = usernameError?.let { msg -> { Text(msg) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("forgot_password_username_input"),
        )

        AuthPrimaryButton(
            label = "Continue to Recovery Instructions",
            loading = isLoading,
            onClick = {
                val err = AuthValidators.validateUsername(username)
                usernameError = err
                if (err == null) {
                    onSubmitReset(username.trim())
                }
            },
            testTag = "forgot_password_submit_button",
        )

        OutlinedButton(
            onClick = onBack,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("forgot_password_back_login_button"),
        ) {
            Text(
                text = "Back to Sign In",
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun ActivationLinkScreen(
    email: String,
    status: ActivationLinkStatus,
    message: String?,
    isLoading: Boolean,
    onResendLink: () -> Unit,
    onBackToAuthEntry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToAuthEntry)

    val title = when (status) {
        ActivationLinkStatus.PENDING -> "Check your inbox."
        ActivationLinkStatus.EXPIRED -> "Activation link expired."
        ActivationLinkStatus.INVALID -> "Invalid activation link."
        ActivationLinkStatus.ALREADY_USED -> "Link already used."
        ActivationLinkStatus.ALREADY_VERIFIED -> "Email already verified."
        ActivationLinkStatus.VERIFIED -> "Account verified."
    }
    val subtitle = when (status) {
        ActivationLinkStatus.PENDING -> "Open the secure, single-use activation link sent to $email to finish creating your account."
        ActivationLinkStatus.EXPIRED -> "Request a fresh expiring activation link to complete verification."
        ActivationLinkStatus.INVALID -> "This activation link could not be verified. Request a new link or return to sign in."
        ActivationLinkStatus.ALREADY_USED -> "Single-use activation links cannot be reused. Sign in if your account is already active."
        ActivationLinkStatus.ALREADY_VERIFIED -> "Your email is already verified. You can continue to sign in."
        ActivationLinkStatus.VERIFIED -> "Your email is verified. Continuing to your workspace."
    }

    AuthScreenScaffold(
        eyebrow = "EMAIL ACTIVATION",
        title = title,
        subtitle = subtitle,
        onBack = onBackToAuthEntry,
        modifier = modifier,
    ) {
        if (message != null) {
            AuthMessageBanner(
                message = message,
                isError = status == ActivationLinkStatus.EXPIRED ||
                    status == ActivationLinkStatus.INVALID ||
                    status == ActivationLinkStatus.ALREADY_USED,
            )
        }

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "LINK-BASED VERIFICATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "SWIFT CUBE uses expiring single-use activation links—not manual verification codes. Once you tap the link in your email, verification completes automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (status == ActivationLinkStatus.PENDING ||
            status == ActivationLinkStatus.EXPIRED ||
            status == ActivationLinkStatus.INVALID
        ) {
            AuthPrimaryButton(
                label = "Resend Activation Link",
                loading = isLoading,
                onClick = onResendLink,
                testTag = "activation_resend_button",
            )
        }

        OutlinedButton(
            onClick = onBackToAuthEntry,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("activation_back_button"),
        ) {
            Text(
                text = "Back to Sign In",
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
