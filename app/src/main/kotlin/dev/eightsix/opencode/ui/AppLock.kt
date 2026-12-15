package dev.eightsix.opencode.ui

import android.app.Activity
import android.hardware.biometrics.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.eightsix.opencode.R
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcIcon

/** Callbacks for the platform device-credential / biometric prompt used by the app lock. */
internal class DeviceAuth(
    private val activity: Activity,
) {
    fun isAvailable(): Boolean = (activity.getSystemService(Activity.KEYGUARD_SERVICE) as android.app.KeyguardManager).isDeviceSecure

    fun request(
        onSuccess: () -> Unit,
        onError: (String?) -> Unit,
    ) {
        val prompt =
            BiometricPrompt
                .Builder(activity)
                .setTitle(activity.getString(R.string.lock_title))
                .setDescription(activity.getString(R.string.lock_description))
                .setDeviceCredentialAllowed(true)
                .build()
        prompt.authenticate(
            android.os.CancellationSignal(),
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence?,
                ) {
                    onError(errString?.toString())
                }

                override fun onAuthenticationFailed() {
                    onError(activity.getString(R.string.lock_failed))
                }
            },
        )
    }
}

@Composable
fun AppLockScreen(
    error: String?,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OcIcon(OcIcons.Lock, null, Modifier.size(56.dp))
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.lock_heading),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                error ?: stringResource(R.string.lock_description),
                style = MaterialTheme.typography.bodyMedium,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            dev.eightsix.opencode.core.ui.OcButton(
                onClick = onUnlock,
                variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
            ) { Text(stringResource(R.string.lock_unlock)) }
        }
    }
}
