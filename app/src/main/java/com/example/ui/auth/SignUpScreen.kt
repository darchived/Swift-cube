package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.AuthValidators
import com.example.auth.PasswordStrength
import com.example.auth.RegistrationLanguages
import com.example.cloud.BackendStatus
import com.example.ui.components.HairlinePanel
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

private const val SIGN_UP_STEP_EMAIL = 0
private const val SIGN_UP_STEP_LANGUAGE = 1
private const val SIGN_UP_STEP_USERNAME = 2
private const val SIGN_UP_STEP_PASSWORD = 3
private const val SIGN_UP_TOTAL_STEPS = 4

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
    backendStatus: BackendStatus = if (isBackendConfigured) BackendStatus.CONNECTED else BackendStatus.NOT_CONFIGURED,
) {
    var step by rememberSaveable { mutableIntStateOf(SIGN_UP_STEP_EMAIL) }
    var email by rememberSaveable { mutableStateOf("") }
    var languageCode by rememberSaveable { mutableStateOf(initialLanguageCode) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    var fieldError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmError by rememberSaveable { mutableStateOf<String?>(null) }

    fun handleBack() {
        fieldError = null
        confirmError = null
        onClearMessages()
        if (step > 0) {
            step -= 1
        } else {
            onBack()
        }
    }

    BackHandler(onBack = ::handleBack)

    AuthScreenScaffold(
        eyebrow = "CREATE ACCOUNT · 0${step + 1} / 0$SIGN_UP_TOTAL_STEPS",
        title = when (step) {
            SIGN_UP_STEP_EMAIL -> "Enter your email."
            SIGN_UP_STEP_LANGUAGE -> "Choose your language."
            SIGN_UP_STEP_USERNAME -> "Pick a username."
            else -> "Set a password."
        },
        subtitle = when (step) {
            SIGN_UP_STEP_EMAIL -> "We will send a secure, expiring single-use activation link once Firebase Auth is connected."
            SIGN_UP_STEP_LANGUAGE -> "Select your preferred display language for your account profile."
            SIGN_UP_STEP_USERNAME -> "Up to ${AuthValidators.USERNAME_MAX_LENGTH} characters. Letters, numbers, and underscores only."
            else -> "Use ${AuthValidators.PASSWORD_MIN_LENGTH} to ${AuthValidators.PASSWORD_MAX_LENGTH} characters and confirm it matches."
        },
        onBack = ::handleBack,
        modifier = modifier,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = ::handleBack,
                        enabled = !isLoading,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                            .testTag("sign_up_previous_button"),
                    ) {
                        Text(
                            text = "Back",
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                AuthPrimaryButton(
                    label = if (step < SIGN_UP_STEP_PASSWORD) "Continue" else "Create Account",
                    loading = isLoading,
                    onClick = {
                        fieldError = null
                        confirmError = null
                        onClearMessages()
                        when (step) {
                            SIGN_UP_STEP_EMAIL -> {
                                val err = AuthValidators.validateEmail(email)
                                if (err != null) fieldError = err else step = SIGN_UP_STEP_LANGUAGE
                            }
                            SIGN_UP_STEP_LANGUAGE -> step = SIGN_UP_STEP_USERNAME
                            SIGN_UP_STEP_USERNAME -> {
                                val err = AuthValidators.validateUsername(username)
                                if (err != null) fieldError = err else step = SIGN_UP_STEP_PASSWORD
                            }
                            else -> {
                                val pErr = AuthValidators.validateRegistrationPassword(password)
                                val cErr = AuthValidators.validateConfirmPassword(password, confirmPassword)
                                fieldError = pErr
                                confirmError = cErr
                                if (pErr == null && cErr == null) {
                                    onCreateAccount(email, username, languageCode, password, confirmPassword)
                                }
                            }
                        }
                    },
                    testTag = if (step < SIGN_UP_STEP_PASSWORD) "sign_up_continue_button" else "sign_up_submit_button",
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) {
        // Restrained step progress indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
        ) {
            repeat(SIGN_UP_TOTAL_STEPS) { idx ->
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp),
                    color = if (idx <= step) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    content = {},
                )
            }
        }

        if (backendStatus != BackendStatus.CONNECTED) {
            AuthBackendNoticeBanner(notice = backendNotice, status = backendStatus)
        }
        if (errorMessage != null) {
            AuthMessageBanner(message = errorMessage, isError = true)
        }
        if (infoMessage != null) {
            AuthMessageBanner(message = infoMessage, isError = false)
        }

        AnimatedContent(targetState = step, label = "sign_up_step") { currentStep ->
            when (currentStep) {
                SIGN_UP_STEP_EMAIL -> {
                    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                fieldError = null
                                onClearMessages()
                            },
                            label = { Text("Email address") },
                            singleLine = true,
                            isError = fieldError != null,
                            supportingText = fieldError?.let { msg -> { Text(msg) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_up_email_input"),
                        )
                        OutlinedButton(
                            onClick = onGoogleSignIn,
                            enabled = !isLoading,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                .testTag("sign_up_google_button"),
                        ) {
                            Text(
                                text = "Continue with Google",
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "Google Sign-In uses your verified Google identity and does not require a separate email activation link.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SIGN_UP_STEP_LANGUAGE -> {
                    HairlinePanel {
                        RegistrationLanguages.all.forEachIndexed { idx, lang ->
                            val selected = lang.code == languageCode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                                    .clickable { languageCode = lang.code }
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

                SIGN_UP_STEP_USERNAME -> {
                    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it
                                fieldError = null
                                onClearMessages()
                            },
                            label = { Text("Username") },
                            singleLine = true,
                            isError = fieldError != null,
                            supportingText = {
                                Text(
                                    text = fieldError
                                        ?: "${username.trim().length}/${AuthValidators.USERNAME_MAX_LENGTH} characters · unique check runs on backend",
                                )
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_up_username_input"),
                        )
                        HairlinePanel {
                            Column(
                                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "USERNAME RULES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Maximum 8 characters. Letters, numbers, and underscores only. Reserved or inappropriate names are blocked.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                else -> {
                    val strength = AuthValidators.evaluatePasswordStrength(password)
                    Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md)) {
                        AuthPasswordField(
                            value = password,
                            onValueChange = {
                                password = it
                                fieldError = null
                                onClearMessages()
                            },
                            label = "Password",
                            testTag = "sign_up_password_input",
                            isError = fieldError != null,
                            supportingText = fieldError
                                ?: "${password.length}/${AuthValidators.PASSWORD_MAX_LENGTH} characters",
                        )

                        // Minimal monochrome password strength bar
                        Column(verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "PASSWORD STRENGTH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = strength.label,
                                    style = MonoCodeStyle,
                                    color = if (strength.score >= 3) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.testTag("sign_up_password_strength"),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Xs),
                            ) {
                                repeat(4) { idx ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp),
                                        color = if (idx < strength.score) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        content = {},
                                    )
                                }
                            }
                        }

                        AuthPasswordField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it
                                confirmError = null
                                onClearMessages()
                            },
                            label = "Confirm password",
                            testTag = "sign_up_confirm_password_input",
                            isError = confirmError != null,
                            supportingText = confirmError,
                        )

                        HairlinePanel {
                            Column(
                                modifier = Modifier.padding(SwiftCubeSpacing.Md),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "EMAIL ACTIVATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Accounts verify via a secure, expiring single-use activation link sent to $email (no manual verification code). Passwords are never saved locally.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (strength == PasswordStrength.EMPTY) {
                            Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xs))
                        }
                    }
                }
            }
        }
    }
}
