package dev.eightsix.opencode.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.ServerProfile
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcIcon
import dev.eightsix.opencode.core.ui.OcTopBar
import dev.eightsix.opencode.core.ui.userMessage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddServerScreen(
    onBack: () -> Unit,
    onAdd: (ServerProfile) -> Unit,
    modifier: Modifier = Modifier,
    initialLink: String? = null,
    startScanning: Boolean = false,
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

    var scanning by rememberSaveable { mutableStateOf(startScanning) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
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
    val urlInvalid = url.isNotBlank() && !URL_PATTERN.matches(url.trim())
    val formScroll = rememberScrollState()
    LaunchedEffect(state.error) { if (state.error != null) formScroll.animateScrollTo(formScroll.maxValue) }
    val edited = { if (!state.busy) viewModel.consumed() }
    val authFailed = state.error is dev.eightsix.opencode.core.common.AppError.Unauthorized
    val errorText = state.error?.userMessage()
    val urlError = if (urlInvalid) stringResource(R.string.add_url_invalid) else errorText.takeIf { !authFailed }

    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            OcTopBar(
                scrollBehavior = scroll,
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
                .verticalScroll(formScroll)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.add_scan_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.add_scan_body), style = MaterialTheme.typography.bodyMedium)
                    OcButton(
                        onClick = { scanning = true },
                        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                        variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
                    ) {
                        OcIcon(OcIcons.QrCodeScanner, null, Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)))
                        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                        Text(stringResource(R.string.add_scan_open))
                    }
                    OutlinedTextField(
                        value = link,
                        onValueChange = {
                            link = it
                            edited()
                        },
                        label = { Text(stringResource(R.string.add_pair_or_paste)) },
                        isError = state.invalidLink,
                        supportingText = if (state.invalidLink) ({ Text(stringResource(R.string.add_pair_invalid)) }) else null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        trailingIcon = {
                            IconButton(onClick = { viewModel.pair(link) }, enabled = link.isNotBlank() && !state.busy) {
                                OcIcon(OcIcons.Link, stringResource(R.string.add_pair_button))
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (link.isNotBlank()) viewModel.pair(link) }),
                    )
                }
            }
            Text(
                stringResource(R.string.add_manual_section),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedTextField(
                name,
                {
                    name = it
                    edited()
                },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                url,
                {
                    url = it
                    edited()
                },
                Modifier.fillMaxWidth(),
                isError = urlError != null,
                supportingText = urlError?.let { e -> { Text(e, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
                label = { Text(stringResource(R.string.add_url)) },
                placeholder = { Text(stringResource(R.string.add_url_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                username,
                {
                    username = it
                    edited()
                },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_username)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                password,
                {
                    password = it
                    edited()
                },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.add_password)) },
                isError = authFailed,
                supportingText =
                    errorText.takeIf { authFailed }?.let { e ->
                        { Text(e, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                    },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    val label = stringResource(if (showPassword) R.string.add_hide_password else R.string.add_show_password)
                    IconButton(onClick = { showPassword = !showPassword }) {
                        OcIcon(if (showPassword) OcIcons.VisibilityOff else OcIcons.Visibility, label)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (url.isNotBlank()) connect() }),
            )
            OcButton(
                onClick = { connect() },
                enabled = url.isNotBlank() && !urlInvalid && !state.busy,
                modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
            ) {
                if (state.busy) {
                    LoadingIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(ButtonDefaults.MediumContainerHeight)))
                }
                Text(stringResource(R.string.add_connect_button))
            }
        }
    }
}

private val URL_PATTERN = Regex("^(https?://)?[^\\s/:]+(:\\d+)?(/\\S*)?$")
