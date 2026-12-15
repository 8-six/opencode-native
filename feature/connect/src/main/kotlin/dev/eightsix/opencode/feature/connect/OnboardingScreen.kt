package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcIcon

/** First-run welcome (05 §1): scan a pairing code or type the address. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    onScan: () -> Unit,
    onManual: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val viewport = maxHeight
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewport)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        modifier = Modifier.size(160.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) { OcIcon(OcIcons.Terminal, null, Modifier.size(64.dp)) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.displayMediumEmphasized)
                    val command = stringResource(R.string.onboarding_command)
                    val steps = stringResource(R.string.onboarding_steps, command)
                    val mono = MaterialTheme.colorScheme.onSurface
                    Text(
                        remember(steps, command, mono) {
                            buildAnnotatedString {
                                append(steps)
                                val start = steps.indexOf(command)
                                if (start >= 0) {
                                    addStyle(
                                        SpanStyle(
                                            fontFamily =
                                                dev.eightsix.opencode.core.ui
                                                    .ocMonoFamily(),
                                            color = mono,
                                        ),
                                        start,
                                        start + command.length,
                                    )
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OcButton(
                        onClick = onScan,
                        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                        variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
                    ) {
                        OcIcon(OcIcons.QrCodeScanner, null, Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)))
                        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                        Text(
                            stringResource(R.string.onboarding_start),
                            style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                        )
                    }
                    OcButton(onClick = onManual, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Text(stringResource(R.string.onboarding_manual))
                    }
                }
            }
        }
    }
}
