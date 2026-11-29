package com.agustincantero.myexpenses.ui.settings

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agustincantero.myexpenses.BuildConfig
import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.Credentials
import com.agustincantero.myexpenses.ui.components.InlineProgress
import com.agustincantero.myexpenses.ui.components.TabTopBar
import com.agustincantero.myexpenses.ui.theme.ExtendedTheme
import com.agustincantero.myexpenses.ui.theme.MyExpensesTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import java.net.URI

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showLicenses by rememberSaveable { mutableStateOf(false) }

    SettingsContent(
        state = state,
        onEditConnection = viewModel::openEditor,
        onTestConnection = viewModel::testConnection,
        onShowLicenses = { showLicenses = true },
    )

    state.editor?.let { editor ->
        ConnectionDialog(
            editor = editor,
            onUrlChange = viewModel::onUrlChange,
            onKeyChange = viewModel::onKeyChange,
            onSave = viewModel::saveEditor,
            onDismiss = viewModel::closeEditor,
        )
    }
    if (showLicenses) {
        LicensesDialog(onDismiss = { showLicenses = false })
    }
}

// List styled like the Android Settings app: sections with a title and their options grouped in a card.
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onEditConnection: () -> Unit,
    onTestConnection: () -> Unit,
    onShowLicenses: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TabTopBar(title = stringResource(R.string.tab_settings))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            val connectionCount = if (state.saved != null) 3 else 2
            SectionTitle(stringResource(R.string.settings_section_connection))
            SettingsGroup {
                ConnectionStatusItem(state, shapes = ListItemDefaults.segmentedShapes(index = 0, count = connectionCount))
                SettingsItem(
                    title = stringResource(
                        if (state.saved == null) R.string.settings_setup_connection else R.string.settings_edit_connection,
                    ),
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = connectionCount),
                    enabled = !state.isLoading,
                    onClick = onEditConnection,
                )
                if (state.saved != null) {
                    SettingsItem(
                        title = stringResource(R.string.settings_test_connection),
                        shapes = ListItemDefaults.segmentedShapes(index = 2, count = connectionCount),
                        enabled = state.status != ConnectionStatus.Testing,
                        onClick = onTestConnection,
                    )
                }
            }

            SectionTitle(stringResource(R.string.settings_section_about))
            SettingsGroup {
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    colors = settingsItemColors(),
                    trailingContent = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyLarge) },
                ) {
                    Text(stringResource(R.string.settings_version))
                }
                SettingsItem(
                    title = stringResource(R.string.settings_licenses),
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    onClick = onShowLicenses,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

// SegmentedListItem is the Material 3 Expressive segmented list: each option is a card and the ones in a group stick together with rounded corners only at the ends.
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        content()
    }
}

@Composable
private fun SettingsItem(title: String, shapes: ListItemShapes, onClick: () -> Unit, enabled: Boolean = true) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = settingsItemColors(),
        enabled = enabled,
        trailingContent = {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        },
    ) {
        Text(title)
    }
}

// liveRegion makes TalkBack read the status when it changes, without having to touch it.
@Composable
private fun ConnectionStatusItem(state: SettingsUiState, shapes: ListItemShapes) {
    val status = state.status
    val (title, dotColor) = when (status) {
        ConnectionStatus.NotConfigured -> stringResource(R.string.settings_status_not_configured) to MaterialTheme.colorScheme.outline
        ConnectionStatus.Saved -> stringResource(R.string.settings_status_saved) to MaterialTheme.colorScheme.onSurfaceVariant
        ConnectionStatus.Testing -> stringResource(R.string.settings_testing) to MaterialTheme.colorScheme.onSurfaceVariant
        ConnectionStatus.Connected -> stringResource(R.string.settings_status_connected) to ExtendedTheme.colors.success
        is ConnectionStatus.Failed -> stringResource(R.string.settings_status_failed) to MaterialTheme.colorScheme.error
    }
    val supporting = when {
        status is ConnectionStatus.Failed -> stringResource(status.message)
        state.saved != null -> shortUrl(state.saved.url)
        state.isLoading -> null
        else -> stringResource(R.string.settings_status_not_configured_hint)
    }
    SegmentedListItem(
        shapes = shapes,
        colors = settingsItemColors(),
        supportingContent = supporting?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        leadingContent = {
            if (status == ConnectionStatus.Testing) {
                InlineProgress()
            } else {
                // Same width as the spinner, so the text does not jump when the test starts and ends.
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(dotColor, CircleShape),
                    )
                }
            }
        },
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

// Shows "script.google.com/…/exec" instead of the full URL, which is long and adds nothing.
private fun shortUrl(url: String): String = runCatching {
    val uri = URI(url)
    val last = uri.path.trimEnd('/').substringAfterLast('/')
    if (last.isEmpty()) uri.host else "${uri.host}/…/$last"
}.getOrDefault(url)

@Composable
private fun ConnectionDialog(
    editor: ConnectionEditor,
    onUrlChange: (String) -> Unit,
    onKeyChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The secure field works with TextFieldState; it starts with the saved key and reports every change to the ViewModel.
    val keyState = rememberTextFieldState(initialText = editor.key)
    LaunchedEffect(keyState) {
        snapshotFlow { keyState.text.toString() }.drop(1).collect { onKeyChange(it) }
    }

    val focusManager = LocalFocusManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_dialog_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                // Tapping empty space inside the dialog releases the field and hides the keyboard; tapping outside still closes it.
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
            ) {
                OutlinedTextField(
                    value = editor.url,
                    onValueChange = onUrlChange,
                    enabled = !editor.isTesting,
                    label = { Text(stringResource(R.string.settings_url_label)) },
                    placeholder = { Text(stringResource(R.string.settings_url_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedSecureTextField(
                    state = keyState,
                    enabled = !editor.isTesting,
                    label = { Text(stringResource(R.string.settings_key_label)) },
                    placeholder = { Text(stringResource(R.string.settings_key_placeholder)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    onKeyboardAction = { onSave() },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (editor.error != null) {
                    Text(
                        text = stringResource(editor.error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = editor.canSave) {
                if (editor.isTesting) {
                    InlineProgress()
                    Spacer(Modifier.width(12.dp))
                }
                Text(stringResource(if (editor.isTesting) R.string.settings_testing else R.string.settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !editor.isTesting) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

// The Inter license text is read from assets off the main thread.
@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val interLicense by produceState(initialValue = "") {
        value = withContext(Dispatchers.IO) {
            context.assets.open("licenses/inter-ofl.txt").bufferedReader().use { it.readText() }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_licenses)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.settings_licenses_summary))
                Text(interLicense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
        },
    )
}

@Preview(name = "Connected", showBackground = true)
@Preview(name = "Connected dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPreview() {
    MyExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsContent(
                state = SettingsUiState(
                    saved = Credentials("https://script.google.com/macros/s/example/exec", "example-key"),
                    isLoading = false,
                    status = ConnectionStatus.Connected,
                ),
                onEditConnection = {},
                onTestConnection = {},
                onShowLicenses = {},
            )
        }
    }
}

@Preview(name = "Not configured", showBackground = true)
@Composable
private fun SettingsEmptyPreview() {
    MyExpensesTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsContent(SettingsUiState(isLoading = false), {}, {}, {})
        }
    }
}

// One tone lighter than the background so each option looks like a card, as in the Android settings.
@Composable
private fun settingsItemColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
