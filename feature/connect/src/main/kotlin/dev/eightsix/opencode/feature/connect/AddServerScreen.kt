package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.userMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddServerScreen(
    onBack: () -> Unit,
    onAdd: (ServerProfile) -> Unit,
    modifier: Modifier = Modifier,
    initialLink: String? = null,
    viewModel: ConnectViewModel = hiltViewModel(),
) {
    val state by viewModel.add.collectAsState()
    var link by rememberSaveable { mutableStateOf(initialLink.orEmpty()) }
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("opencode") }
    var password by rememberSaveable { mutableStateOf("") }

    val currentOnAdd by rememberUpdatedState(onAdd)
    val focusManager = LocalFocusManager.current
    LaunchedEffect(state.added) {
        state.added?.let {
            focusManager.clearFocus()
            viewModel.consumed()
            currentOnAdd(it)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.add_pair_section), style = MaterialTheme.typography.titleMedium)
            QrScanner(onScan = {
                link = it
                viewModel.pair(it)
            })
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                label = { Text(stringResource(R.string.add_pair_field)) },
                isError = state.invalidLink,
                supportingText = if (state.invalidLink) ({ Text(stringResource(R.string.add_pair_invalid)) }) else null,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            Button(onClick = { viewModel.pair(link) }, enabled = link.isNotBlank() && !state.busy) {
                Text(stringResource(R.string.add_pair_button))
            }
            HorizontalDivider()
            Text(stringResource(R.string.add_manual_section), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                name,
                { name = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_name)) },
                singleLine = true,
            )
            OutlinedTextField(
                url,
                { url = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_url)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            OutlinedTextField(
                username,
                { username = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_username)) },
                singleLine = true,
            )
            OutlinedTextField(
                password,
                { password = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_password)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            state.error?.let { Text(it.userMessage(), color = MaterialTheme.colorScheme.error) }
            Button(onClick = { viewModel.connect(name, url, username, password) }, enabled = url.isNotBlank() && !state.busy) {
                if (state.busy) CircularProgressIndicator(Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.add_connect_button))
            }
        }
    }
}
