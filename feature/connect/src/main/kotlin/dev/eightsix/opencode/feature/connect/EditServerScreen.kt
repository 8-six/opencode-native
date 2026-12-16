package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.userMessage

/** Edit a saved server: name, several URLs (one per line, tried in order), credentials, connection test (04 §4). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditServerScreen(
    serverId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConnectViewModel = hiltViewModel(),
) {
    val state by viewModel.edit.collectAsState()
    LaunchedEffect(serverId) { viewModel.loadEdit(serverId) }
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(state.saved) { if (state.saved) currentOnBack() }
    val profile = state.profile
    Scaffold(
        modifier = modifier,
        topBar = {
            OcTopBar(
                title = { Text(stringResource(R.string.edit_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        if (profile == null) return@Scaffold
        var name by rememberSaveable(profile.id) {
            // A server saved without a name shows its address as the name; keep the optional field empty in that case.
            mutableStateOf(profile.name.takeUnless { n -> profile.baseUrls.any { it.contains(n) } }.orEmpty())
        }
        var showPassword by rememberSaveable { mutableStateOf(false) }
        var urls by rememberSaveable(profile.id) { mutableStateOf(profile.baseUrls.joinToString("\n")) }
        var username by rememberSaveable(profile.id) { mutableStateOf(profile.username) }
        var password by rememberSaveable(profile.id) { mutableStateOf("") }
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                name,
                { name = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                urls,
                { urls = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.edit_urls)) },
                supportingText = { Text(stringResource(R.string.edit_urls_hint)) },
                minLines = 2,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            OutlinedTextField(
                username,
                { username = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_username)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                password,
                { password = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.edit_password)) },
                supportingText = { Text(stringResource(R.string.edit_password_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    val label = stringResource(if (showPassword) R.string.add_hide_password else R.string.add_show_password)
                    IconButton(onClick = { showPassword = !showPassword }) {
                        OcIcon(if (showPassword) OcIcons.VisibilityOff else OcIcons.Visibility, label)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            OcButton(
                onClick = { viewModel.saveEdit(name, urls, username, password) },
                enabled = !state.busy && urls.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
            ) {
                Text(stringResource(R.string.edit_save))
            }
            OcButton(
                onClick = { viewModel.testEdit(urls, username, password) },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Outlined,
            ) {
                Text(stringResource(R.string.edit_test))
            }
            state.testVersion?.let { Text(stringResource(R.string.edit_test_ok, it), color = MaterialTheme.colorScheme.primary) }
            state.error?.let {
                dev.eightsix.opencode.core.ui
                    .OcErrorCard(it.userMessage())
            }
        }
    }
}
