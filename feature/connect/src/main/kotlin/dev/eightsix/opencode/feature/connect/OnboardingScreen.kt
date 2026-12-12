package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** First-run welcome (05 §1): what the app is and how to connect, then on to Add server. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.displaySmallEmphasized,
                textAlign = TextAlign.Center,
            )
            Text(stringResource(R.string.onboarding_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(stringResource(R.string.onboarding_steps), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Button(onClick = onStart) { Text(stringResource(R.string.onboarding_start)) }
        }
    }
}
