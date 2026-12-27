package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.findActivity
import com.example.cloud.BackendStatus
import com.example.ui.components.HairlinePanel
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun AuthEntryScreen(
    isBackendConfigured: Boolean,
    backendNotice: String,
    onSignIn: () -> Unit,
    onCreateAccount: () -> Unit,
    onContinueAsGuest: () -> Unit,
    modifier: Modifier = Modifier,
    onGoogleSignIn: (android.app.Activity?) -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null,
    backendStatus: BackendStatus = if (isBackendConfigured) BackendStatus.CONNECTED else BackendStatus.NOT_CONFIGURED,
) {
    val context = LocalContext.current
    AuthScreenScaffold(
        eyebrow = "ACCOUNT ENTRY",
        title = "Choose how to enter.",
        subtitle = if (isBackendConfigured) {
            "Continue with Google for cloud sync and online AI quota tracking, or continue locally as a guest."
        } else {
            "Sign in to sync once cloud accounts are connected, or continue locally as a guest."
        },
        onBack = null,
        modifier = modifier,
    ) {
        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xs))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
        ) {
            SwiftCubeBrandMark(
                contentDescription = stringResource(R.string.cd_brand_mark),
                size = 36.dp,
            )
            Column {
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = when (backendStatus) {
                        BackendStatus.CONNECTED -> "Google Sign-In · Connected"
                        BackendStatus.OFFLINE -> "Offline · Local guest access active"
                        BackendStatus.NOT_CONFIGURED -> "Not configured · Local guest access active"
                        BackendStatus.AUTH_UNAVAILABLE -> "Authentication unavailable · Local guest active"
                    },
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (backendStatus != BackendStatus.CONNECTED) {
            AuthBackendNoticeBanner(
                notice = backendNotice,
                status = backendStatus,
            )
        }
        if (errorMessage != null) {
            AuthMessageBanner(message = errorMessage, isError = true)
        }
        if (infoMessage != null) {
            AuthMessageBanner(message = infoMessage, isError = false)
        }

        Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))

        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
            if (isBackendConfigured) {
                Button(
                    onClick = { onGoogleSignIn(context.findActivity()) },
                    enabled = !isLoading,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("auth_entry_google_button"),
                ) {
                    Text(if (isLoading) "Connecting to Google…" else "Continue with Google")
                }

                OutlinedButton(
                    onClick = onSignIn,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("auth_entry_sign_in_button"),
                ) {
                    Text("Sign In Options", color = MaterialTheme.colorScheme.onSurface)
                }
            } else {
                Button(
                    onClick = onSignIn,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("auth_entry_sign_in_button"),
                ) {
                    Text("Sign In")
                }
            }

            OutlinedButton(
                onClick = onCreateAccount,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                    .testTag("auth_entry_create_account_button"),
            ) {
                Text(
                    text = "Create Account",
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        HairlinePanel {
            Column(
                modifier = Modifier.padding(SwiftCubeSpacing.Base),
                verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
            ) {
                Text(
                    text = "GUEST MODE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Use local features without an account. Your solves and settings stay on this device after restarts and can be merged safely into your Google account at any time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onContinueAsGuest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("auth_entry_guest_button"),
                ) {
                    Text(
                        text = "Continue as Guest",
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }
    }
}
