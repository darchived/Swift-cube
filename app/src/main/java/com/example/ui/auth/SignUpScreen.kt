package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.auth.RegistrationLanguages
import com.example.cloud.BackendStatus
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun SignUpScreen(
    initialLanguageCode: String,
    isBackendConfigured: Boolean,
    backendNotice: String,
    isLoading: Boolean,
    errorMessage: String?,
    infoMessage: String?,
    onCreateAccount: (
        email: String,
        username: String,
        languageCode: String,
        password: String,
        confirmPassword: String,
    ) -> Unit,
    onGoogleSignIn: () -> Unit,
    onClearMessages: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectLanguage: (String) -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
    backendStatus: BackendStatus = if (isBackendConfigured) {
        BackendStatus.AUTHENTICATION_REQUIRED
    } else {
        BackendStatus.CONFIGURATION_MISSING
    },
) {
    var languageCode by rememberSaveable { mutableStateOf(initialLanguageCode) }

    BackHandler(onBack = onBack)

    AuthScreenScaffold(
        eyebrow = "CREATE CLOUD PROFILE",
        title = "Create your account with Google.",
        subtitle = "Pick your display language, then sign in with Google via Android Credential Manager to reserve your unique @username.",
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

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
            ) {
                Text(
                    text = "GOOGLE VERIFIED IDENTITY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Google verifies your account directly—no email activation link or separate SWIFT password is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
            Text(
                text = "PREFERRED LANGUAGE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HairlinePanel {
                RegistrationLanguages.all.forEachIndexed { idx, lang ->
                    val selected = lang.code == languageCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .clickable {
                                languageCode = lang.code
                                onSelectLanguage(lang.code)
                                onClearMessages()
                            }
                            .testTag("sign_up_lang_${lang.code}")
                            .padding(horizontal = SwiftCubeSpacing.Base, vertical = SwiftCubeSpacing.Md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = lang.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (selected) "SELECTED" else "",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (idx < RegistrationLanguages.all.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }

        AuthPrimaryButton(
            label = if (isLoading) "Connecting to Google…" else "Continue with Google",
            loading = isLoading,
            onClick = {
                onClearMessages()
                onGoogleSignIn()
            },
            testTag = "sign_up_google_button",
        )

        OutlinedButton(
            onClick = onContinueAsGuest,
            enabled = !isLoading,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                .testTag("sign_up_guest_button"),
        ) {
            Text(
                text = "Continue as Guest Instead",
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
