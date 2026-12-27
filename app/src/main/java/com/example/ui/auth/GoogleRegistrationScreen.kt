package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.auth.AuthValidators
import com.example.auth.GoogleIdentity
import com.example.cloud.BackendStatus
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.SwiftCubeSpacing

/**
 * Registration screen for a NEW Google-linked SWIFT CUBE account.
 * Collects a SWIFT display name, unique username (max 8 chars), and an optional separate
 * SWIFT password. Never asks for or stores a Google account password.
 */
@Composable
fun GoogleRegistrationScreen(
    identity: GoogleIdentity,
    isBackendConfigured: Boolean,
    backendNotice: String,
    isLoading: Boolean,
    errorMessage: String?,
    onCompleteRegistration: (
        displayName: String,
        username: String,
        optionalPassword: String?,
        confirmPassword: String?,
    ) -> Unit,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backendStatus: BackendStatus = if (isBackendConfigured) {
        BackendStatus.AUTHENTICATION_REQUIRED
    } else {
        BackendStatus.CONFIGURATION_MISSING
    },
) {
    var displayName by rememberSaveable { mutableStateOf(identity.suggestedDisplayName.take(32)) }
    var username by rememberSaveable { mutableStateOf("") }
    var displayNameError by rememberSaveable { mutableStateOf<String?>(null) }
    var usernameError by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    AuthScreenScaffold(
        eyebrow = "GOOGLE ACCOUNT LINK",
        title = "Complete your SWIFT profile.",
        subtitle = "Verified Google account: ${identity.email}",
        onBack = onBack,
        modifier = modifier,
    ) {
        if (backendStatus != BackendStatus.CONNECTED) {
            AuthBackendNoticeBanner(notice = backendNotice, status = backendStatus)
        }
        if (errorMessage != null) {
            AuthMessageBanner(message = errorMessage, isError = true)
        }

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "GOOGLE IDENTITY NOTICE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "SWIFT CUBE authenticates solely through your Google account and never asks for or stores a separate password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedTextField(
            value = displayName,
            onValueChange = {
                displayName = it.take(32)
                displayNameError = null
                onClearMessages()
            },
            label = { Text("SWIFT display name") },
            singleLine = true,
            isError = displayNameError != null,
            supportingText = displayNameError?.let { msg -> { Text(msg) } },
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("google_reg_display_name"),
        )

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it.take(AuthValidators.USERNAME_MAX_LENGTH)
                usernameError = null
                onClearMessages()
            },
            label = { Text("SWIFT username (max 8 chars)") },
            singleLine = true,
            isError = usernameError != null,
            supportingText = usernameError?.let { msg -> { Text(msg) } },
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("google_reg_username"),
        )

        AuthPrimaryButton(
            label = "Create Google-Linked Account",
            loading = isLoading,
            onClick = {
                val nameErr = if (displayName.trim().length < 2) "Enter a display name (at least 2 characters)." else null
                val userErr = AuthValidators.validateUsername(username)
                displayNameError = nameErr
                usernameError = userErr
                if (nameErr == null && userErr == null) {
                    onCompleteRegistration(
                        displayName.trim(),
                        username.trim(),
                        null,
                        null,
                    )
                }
            },
            testTag = "google_reg_submit_button",
        )
    }
}
