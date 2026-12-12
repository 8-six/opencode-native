package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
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

    var scanning by rememberSaveable { mutableStateOf(false) }
    if (scanning) {
        QrScannerDialog(
            onScan = {
                scanning = false
                link = it
                viewModel.pair(it)
            },
            onDismiss = { scanning = false },
        )
    }
    val connect = { viewModel.connect(name, url, username, password) }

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
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OcIcon(OcIcons.QrCodeScanner, null, Modifier.size(28.dp))
                        Text(stringResource(R.string.add_scan_title), style = MaterialTheme.typography.titleLarge)
                    }
                    Text(stringResource(R.string.add_scan_body), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { scanning = true }) { Text(stringResource(R.string.add_scan_open)) }
                }
            }
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                label = { Text(stringResource(R.string.add_pair_or_paste)) },
                isError = state.invalidLink,
                supportingText = if (state.invalidLink) ({ Text(stringResource(R.string.add_pair_invalid)) }) else null,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                trailingIcon = {
                    TextButton(onClick = { viewModel.pair(link) }, enabled = link.isNotBlank() && !state.busy) {
                        Text(stringResource(R.string.add_pair_button))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (link.isNotBlank()) viewModel.pair(link) }),
            )
            Text(
                stringResource(R.string.add_manual_section),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedTextField(
                name,
                { name = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                url,
                { url = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_url)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                username,
                { username = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_username)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                password,
                { password = it },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_password)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (url.isNotBlank()) connect() }),
            )
            state.error?.let { Text(it.userMessage(), color = MaterialTheme.colorScheme.error) }
            Button(onClick = { connect() }, enabled = url.isNotBlank() && !state.busy, modifier = Modifier.fillMaxWidth()) {
                if (state.busy) CircularProgressIndicator(Modifier.size(18.dp).padding(end = 8.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.add_connect_button))
            }
        }
    }
}
