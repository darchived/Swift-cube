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
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun ForgotPasswordScreen(
    isBackendConfigured: Boolean,
    backendNotice: String,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onSubmitReset: (email: String) -> Unit,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    AuthScreenScaffold(
        eyebrow = "PASSWORD RESET",
        title = "Reset your password.",
        subtitle = "Enter the email linked to your account to request a reset link.",
        onBack = onBack,
        modifier = modifier,
    ) {
        if (!isBackendConfigured) {
            AuthBackendNoticeBanner(notice = backendNotice)
        }
        if (errorMessage != null) {
            AuthMessageBanner(message = errorMessage, isError = true)
        }
        if (infoMessage != null) {
            AuthMessageBanner(message = infoMessage, isError = false)
        }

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
                .testTag("forgot_password_email_input"),
        )

        AuthPrimaryButton(
            label = "Send Reset Link",
            loading = isLoading,
            onClick = {
                val err = AuthValidators.validateEmail(email)
                emailError = err
                if (err == null) {
                    onSubmitReset(email)
                }
            },
            testTag = "forgot_password_submit_button",
        )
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
