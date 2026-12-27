package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.cloud.BackendStatus
import com.example.ui.components.HairlinePanel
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
    onContinueAsGuest: () -> Unit = {},
    backendStatus: BackendStatus = if (isBackendConfigured) {
        BackendStatus.AUTHENTICATION_REQUIRED
    } else {
        BackendStatus.CONFIGURATION_MISSING
    },
) {
    BackHandler(onBack = onBack)

    AuthScreenScaffold(
        eyebrow = "SIGN IN",
        title = "Sign in with Google.",
        subtitle = "SWIFT CUBE uses Android Credential Manager and Firebase Google Sign-In so your identity is verified securely without storing a separate password.",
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

        AuthPrimaryButton(
            label = if (isLoading) "Connecting to Google…" else "Continue with Google",
            loading = isLoading,
            onClick = {
                onClearMessages()
                onGoogleSignIn()
            },
            testTag = "sign_in_google_button",
        )

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "HOW CLOUD SIGN-IN WORKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Your Google account signs in via Android Credential Manager and unlocks Cloud Firestore sync across devices. Guest solves stay safe on this device and can be merged anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
            onClick = onContinueAsGuest,
            enabled = !isLoading,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("sign_in_guest_button"),
        ) {
            Text(
                text = "Continue as Guest",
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
                    text = "Create Cloud Profile",
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}
