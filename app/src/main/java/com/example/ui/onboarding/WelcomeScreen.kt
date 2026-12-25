package com.example.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppVersion
import com.example.ui.components.HairlinePanel
import com.example.ui.components.StatusTag
import com.example.ui.components.SwiftCubeBrandMark
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SwiftCubeSpacing

@Composable
fun WelcomeScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = SwiftCubeSpacing.Xl, vertical = SwiftCubeSpacing.Base),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                    ) {
                        SwiftCubeBrandMark(
                            contentDescription = stringResource(R.string.cd_brand_mark),
                            size = 24.dp,
                        )
                        Text(
                            text = stringResource(R.string.brand_wordmark),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    StatusTag(label = AppVersion.displayVersion, active = false)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))
                    SwiftCubeBrandMark(
                        contentDescription = stringResource(R.string.cd_brand_mark),
                        size = 72.dp,
                    )
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))
                    Text(
                        text = stringResource(R.string.welcome_eyebrow),
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Sm))
                    Text(
                        text = stringResource(R.string.welcome_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Md))
                    Text(
                        text = stringResource(R.string.welcome_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))
                    HairlinePanel {
                        Column(
                            modifier = Modifier.padding(SwiftCubeSpacing.Base),
                            verticalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Sm),
                        ) {
                            WelcomeFlowRow(index = "01", label = "Quick guided tour of planned & active tools")
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            WelcomeFlowRow(index = "02", label = "Choose your default event, method, and theme")
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            WelcomeFlowRow(index = "03", label = "Sign in, create an account, or continue as guest")
                        }
                    }
                    Spacer(modifier = Modifier.height(SwiftCubeSpacing.Xl))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(SwiftCubeSpacing.Base))

                Button(
                    onClick = onContinue,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SwiftCubeSpacing.MinTouchTarget)
                        .testTag("welcome_continue_button"),
                ) {
                    Text(text = stringResource(R.string.action_continue))
                }
            }
        }
    }
}

@Composable
private fun WelcomeFlowRow(
    index: String,
    label: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SwiftCubeSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = index,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
