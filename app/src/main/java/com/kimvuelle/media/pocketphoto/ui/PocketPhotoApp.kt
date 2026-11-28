package com.kimvuelle.media.pocketphoto.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import com.kimvuelle.media.pocketphoto.BuildConfig
import com.kimvuelle.media.pocketphoto.DiagnosticViewModel
import com.kimvuelle.media.pocketphoto.PhotoEditState
import com.kimvuelle.media.pocketphoto.PhotoFitMode
import com.kimvuelle.media.pocketphoto.R
import com.kimvuelle.media.pocketphoto.bluetooth.PairedPrinter
import com.kimvuelle.media.pocketphoto.protocol.PrintJobState
import java.text.DateFormat
import java.util.Date

private enum class AppPage { HOME, EDIT, PREVIEW, PRINTERS, SETTINGS, DIAGNOSTICS }
enum class AppThemeChoice { SYSTEM, LIGHT, DARK }

internal fun themeChoiceForToggles(useSystemTheme: Boolean, darkTheme: Boolean): AppThemeChoice = when {
    useSystemTheme -> AppThemeChoice.SYSTEM
    darkTheme -> AppThemeChoice.DARK
    else -> AppThemeChoice.LIGHT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketPhotoApp(
    viewModel: DiagnosticViewModel,
    onPickImage: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onChangeLanguage: (String) -> Unit,
    themeChoice: AppThemeChoice,
    onThemeChange: (AppThemeChoice) -> Unit,
    nfcEnabled: Boolean,
    onNfcChange: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onRequestScanPermission: () -> Unit,
    onExportJson: () -> Unit,
    onExportText: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val logs by viewModel.logs.collectAsState()
    var pageName by rememberSaveable { mutableStateOf(AppPage.HOME.name) }
    var approveDialog by remember { mutableStateOf(false) }
    var modelConfirmed by remember { mutableStateOf(false) }
    var mediaConfirmed by remember { mutableStateOf(false) }
    var approvedPeerId by remember { mutableStateOf("") }
    var approvedImageIdentity by remember { mutableStateOf("") }
    var approvedImageLength by remember { mutableStateOf(0L) }
    var approvedTargetName by remember { mutableStateOf("") }
    var approvedImageLabel by remember { mutableStateOf("") }
    val page = runCatching { AppPage.valueOf(pageName) }.getOrDefault(AppPage.HOME)
    val image = state.preparedImage
    val selected = state.selectedPrinter
    val targetName = state.selectedPrinterCustomName ?: selected?.name?.takeIf(String::isNotBlank) ?: "Pocket Photo · model unconfirmed"
    val connected = state.activeConnectionStatus.startsWith("Connected")
    val strings = listOf(R.string.home, R.string.printers, R.string.settings)
    val pages = listOf(AppPage.HOME, AppPage.PRINTERS, AppPage.SETTINGS)
    val iconPairs = listOf(
        R.drawable.ic_home_filled to R.drawable.ic_home_outlined,
        R.drawable.ic_print_filled to R.drawable.ic_print_outlined,
        R.drawable.ic_settings_filled to R.drawable.ic_settings_outlined,
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(when (page) {
            AppPage.HOME -> R.string.home
            AppPage.EDIT -> R.string.edit_photo
            AppPage.PREVIEW -> R.string.print_preview
            AppPage.PRINTERS -> R.string.printers
            AppPage.SETTINGS -> R.string.settings
            AppPage.DIAGNOSTICS -> R.string.advanced_diagnostics
        })) }) },
        bottomBar = {
            NavigationBar {
                pages.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = page == item,
                        onClick = { pageName = item.name },
                        icon = {
                            androidx.compose.material3.Icon(
                                painter = painterResource(if (page == item) iconPairs[index].first else iconPairs[index].second),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        label = { Text(stringResource(strings[index])) },
                    )
                }
            }
        },
    ) { padding ->
        when (page) {
            AppPage.HOME -> HomePage(
                modifier = Modifier.padding(padding), state = state, connected = connected, targetName = targetName,
                connectionLabel = stringResource(if (connected) R.string.printer_connected else if (state.activeConnectionStatus.startsWith("Connecting")) R.string.printer_connecting else R.string.printer_disconnected),
                onPick = onPickImage, onEdit = { pageName = AppPage.EDIT.name },
                onPreview = { pageName = AppPage.PREVIEW.name }, onPrinters = { pageName = AppPage.PRINTERS.name },
            )
            AppPage.EDIT -> EditorPage(Modifier.padding(padding), state.photoEditState, state.imagePreview, state.isRenderingEdit,
                message = state.imagePreparationMessage, onChange = viewModel::updatePhotoEditState, onPick = onPickImage)
            AppPage.PREVIEW -> PreviewPage(
                Modifier.padding(padding), state = state, imageLabel = image?.let { "${it.width} × ${it.height}" } ?: "—",
                targetName = targetName, connected = connected, onPick = onPickImage,
                onApprove = {
                    modelConfirmed = false; mediaConfirmed = false
                    approvedPeerId = selected?.device?.address.orEmpty()
                    approvedImageIdentity = image?.file?.canonicalPath.orEmpty()
                    approvedImageLength = image?.file?.length() ?: 0L
                    approvedTargetName = targetName
                    approvedImageLabel = image?.let { "${it.displayName} · ${it.width} × ${it.height} · ${it.file.length()} bytes" }.orEmpty()
                    approveDialog = true
                },
            )
            AppPage.PRINTERS -> PrinterPage(
                Modifier.padding(padding), state = state, onSelect = viewModel::selectPrinter,
                onDefault = viewModel::setDefaultPrinter, onConnect = viewModel::connectSelectedPrinter,
                onDisconnect = viewModel::disconnectPrinter, onBluetooth = onOpenBluetoothSettings,
                onDiagnostics = { pageName = AppPage.DIAGNOSTICS.name },
                onRename = viewModel::setSelectedPrinterCustomName,
                onUnregister = viewModel::unregisterSelectedPrinter,
                onPairNfc = viewModel::pairNfcPrinter,
            )
            AppPage.SETTINGS -> SettingsPage(
                Modifier.padding(padding), themeChoice, onThemeChange, nfcEnabled, onNfcChange, onChangeLanguage,
                onPermission = onRequestPermission, onBluetooth = onEnableBluetooth,
                onDiagnostics = { pageName = AppPage.DIAGNOSTICS.name },
            )
            AppPage.DIAGNOSTICS -> DiagnosticScreen(
                viewModel = viewModel,
                onRequestPermission = onRequestPermission,
                onEnableBluetooth = onEnableBluetooth,
                onRequestScanPermission = onRequestScanPermission,
                onPickImage = onPickImage,
                onExportJson = onExportJson, onExportText = onExportText,
            )
        }
    }
    if (approveDialog) {
        AlertDialog(
            onDismissRequest = { approveDialog = false },
            title = { Text(stringResource(R.string.approve_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${stringResource(R.string.target_printer)}: $approvedTargetName")
                    Text("${stringResource(R.string.image_details)}: $approvedImageLabel")
                    Text(stringResource(R.string.approve_body))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(modelConfirmed, { modelConfirmed = it }); Text(stringResource(R.string.approve_model))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(mediaConfirmed, { mediaConfirmed = it }); Text(stringResource(R.string.approve_media))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    approveDialog = false
                    if (approvedPeerId.isNotBlank() && approvedImageIdentity.isNotBlank()) {
                        viewModel.approveAndPrint(modelConfirmed, mediaConfirmed, approvedPeerId, approvedImageIdentity, approvedImageLength)
                    }
                    modelConfirmed = false; mediaConfirmed = false
                }, enabled = modelConfirmed && mediaConfirmed && image != null && selected != null) { Text(stringResource(R.string.approve_once)) }
            },
            dismissButton = { TextButton(onClick = { approveDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun HomePage(
    modifier: Modifier, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState, connected: Boolean,
    targetName: String, connectionLabel: String, onPick: () -> Unit, onEdit: () -> Unit, onPreview: () -> Unit, onPrinters: () -> Unit,
) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)) {
        item {
            Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge)
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (targetName.startsWith("Pocket Photo ·")) stringResource(R.string.printer_not_registered) else targetName, style = MaterialTheme.typography.titleLarge)
                    Text(connectionLabel)
                    Text(localizedNfcStatus(state.nfcStatus), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = onPrinters) { Text(stringResource(R.string.manage_printers)) }
                }
            }
        }
        item {
            state.imagePreview?.let { Image(it.asImageBitmap(), stringResource(R.string.image_details), Modifier.fillMaxWidth().height(360.dp), contentScale = ContentScale.Fit) }
                ?: Card(Modifier.fillMaxWidth().height(220.dp)) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) { Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Text(stringResource(R.string.no_photo)) } } }
        }
        item { Button(onClick = onPick, Modifier.fillMaxWidth()) { Text(stringResource(R.string.choose_photo)) } }
        if (state.preparedImage != null) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onEdit, Modifier.weight(1f)) { Text(stringResource(R.string.edit)) }
                Button(onClick = onPreview, Modifier.weight(1f), enabled = connected && !state.isRenderingEdit) { Text(stringResource(R.string.review_print)) }
            }
        }
        item { Text(stringResource(R.string.nfc_feedback), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun EditorPage(
    modifier: Modifier, edit: PhotoEditState, bitmap: android.graphics.Bitmap?, rendering: Boolean,
    message: String?, onChange: (PhotoEditState) -> Unit, onPick: () -> Unit,
) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp)) {
        item {
            if (bitmap != null) Image(bitmap.asImageBitmap(), stringResource(R.string.edit_photo), Modifier.fillMaxWidth().height(330.dp), contentScale = ContentScale.Fit)
            else Text(stringResource(R.string.no_photo))
            if (bitmap == null) Button(onClick = onPick) { Text(stringResource(R.string.choose_photo)) }
            if (rendering) Text(stringResource(R.string.rendering_preview))
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onChange(edit.copy(rotationQuarterTurns = edit.rotationQuarterTurns + 1)) }) { Text(stringResource(R.string.rotate)) }
                OutlinedButton(onClick = { onChange(edit.copy(flipHorizontal = !edit.flipHorizontal)) }) { Text(stringResource(R.string.flip)) }
                OutlinedButton(onClick = { onChange(edit.copy(flipVertical = !edit.flipVertical)) }) { Text(stringResource(R.string.flip_vertical)) }
            }
        }
        item { FitModeSelector(edit.fitMode) { onChange(edit.copy(fitMode = it)) } }
        item { EditSlider(stringResource(R.string.brightness), edit.brightness, -100f..100f) { onChange(edit.copy(brightness = it)) } }
        item { EditSlider(stringResource(R.string.contrast), edit.contrast, 0.5f..1.8f) { onChange(edit.copy(contrast = it)) } }
        item { EditSlider(stringResource(R.string.saturation), edit.saturation, 0f..2f) { onChange(edit.copy(saturation = it)) } }
        item { EditSlider(stringResource(R.string.zoom), edit.zoom, 1f..3f) { onChange(edit.copy(zoom = it)) } }
        item { EditSlider(stringResource(R.string.pan_horizontal), edit.panX, -1f..1f) { onChange(edit.copy(panX = it)) } }
        item { EditSlider(stringResource(R.string.pan_vertical), edit.panY, -1f..1f) { onChange(edit.copy(panY = it)) } }
        item { Text(stringResource(R.string.paper_ratio_note), style = MaterialTheme.typography.bodySmall) }
        item { TextButton(onClick = { onChange(PhotoEditState()) }) { Text(stringResource(R.string.reset_edits)) } }
    }
}

@Composable
private fun FitModeSelector(mode: PhotoFitMode, onMode: (PhotoFitMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            PhotoFitMode.FILL_PAPER to R.string.fill_paper,
            PhotoFitMode.FIT_FULL_IMAGE to R.string.fit_full,
            PhotoFitMode.ORIGINAL_ASPECT to R.string.original_ratio,
            PhotoFitMode.CUSTOM to R.string.custom_crop,
        ).forEach { (item, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = mode == item, onClick = { onMode(item) })
                Text(stringResource(label))
            }
        }
    }
}

@Composable
private fun EditSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text("$label · ${"%.2f".format(value)}")
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun PreviewPage(
    modifier: Modifier, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState,
    imageLabel: String, targetName: String, connected: Boolean, onPick: () -> Unit, onApprove: () -> Unit,
) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { state.imagePreview?.let { Image(it.asImageBitmap(), stringResource(R.string.print_preview), Modifier.fillMaxWidth().height(340.dp), contentScale = ContentScale.Fit) } ?: Text(stringResource(R.string.no_photo)) }
        item { InfoCard(stringResource(R.string.target_printer), targetName) }
        item { InfoCard(stringResource(R.string.image_details), imageLabel) }
        item { InfoCard(stringResource(R.string.format_jpeg), state.preparedImage?.mimeType ?: "—") }
        item { InfoCard(stringResource(R.string.image_size), "${state.preparedImage?.file?.length() ?: 0} bytes") }
        item { InfoCard(stringResource(R.string.paper), stringResource(R.string.paper_ratio_note)) }
        item { Text(stringResource(R.string.one_copy)) }
        item { Text(stringResource(R.string.print_locked), color = MaterialTheme.colorScheme.error) }
        item { Text(stringResource(R.string.not_print_verified), style = MaterialTheme.typography.bodySmall) }
        state.printMessage?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
        if (state.printJob.state != PrintJobState.IDLE) item { Text(stringResource(R.string.print_transfer_state, state.printJob.state.name)) }
        item { Button(onClick = onPick) { Text(stringResource(R.string.choose_photo)) } }
        item {
            Button(onClick = onApprove, enabled = connected && state.registrationComplete &&
                state.identification?.modelIdentity == com.kimvuelle.media.pocketphoto.ModelIdentity.USER_CONFIRMED &&
                state.preparedImage != null && !state.isRenderingEdit && state.busyAction == null) { Text(stringResource(R.string.review_print)) }
        }
    }
}

@Composable
private fun PrinterPage(
    modifier: Modifier, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState,
    onSelect: (String) -> Unit, onDefault: (String) -> Unit, onConnect: () -> Unit, onDisconnect: () -> Unit,
    onBluetooth: () -> Unit, onDiagnostics: () -> Unit,
    onRename: (String?) -> Unit, onUnregister: () -> Unit, onPairNfc: () -> Unit,
) {
    var renameValue by rememberSaveable { mutableStateOf("") }
    var showRename by rememberSaveable { mutableStateOf(false) }
    val selectedPrinter = state.selectedPrinter
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(stringResource(R.string.nfc_status), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.scan_nfc))
            Text(localizedNfcStatus(state.nfcStatus), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.nfc_feedback), style = MaterialTheme.typography.bodySmall)
            if (state.nfcPairingRequired) Button(onClick = onPairNfc, enabled = state.busyAction == null) { Text(stringResource(R.string.request_pairing)) }
            if (selectedPrinter != null && selectedPrinter.device.address in state.candidatePeerIds) {
                Text(stringResource(R.string.compatibility_required))
                OutlinedButton(onClick = onDiagnostics) { Text(stringResource(R.string.review_compatibility)) }
            }
        }
        if (state.registrations.isEmpty()) item { Text(stringResource(R.string.printer_not_registered)) }
        items(state.registrations, key = { it.deviceId }) { registration ->
            val name = registration.customName ?: registration.bluetoothName.ifBlank { "Pocket Photo" }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    val compatibilityLabel = when (registration.compatibility.name) {
                        "PROTOCOL_VERIFIED" -> stringResource(R.string.compatibility_verified)
                        "CANDIDATE", "SERVICE_MATCHED" -> stringResource(R.string.candidate_status)
                        else -> stringResource(R.string.model_unconfirmed)
                    }
                    Text("${registration.confirmedModel ?: stringResource(R.string.model_unconfirmed)} · $compatibilityLabel")
                    Text("${registration.printValidation} · ${stringResource(R.string.not_print_verified)}", style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.last_connection, registration.lastConnectedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "—"), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { onSelect(registration.deviceId) }) { Text(stringResource(R.string.select)) }
                        TextButton(onClick = { onDefault(registration.deviceId) }) { Text(stringResource(if (registration.lastUsed) R.string.default_printer else R.string.make_default)) }
                        if (registration.deviceId == state.selectedPeerId) {
                            TextButton(onClick = { renameValue = registration.customName.orEmpty(); showRename = true }) { Text(stringResource(R.string.rename)) }
                            TextButton(onClick = onUnregister) { Text(stringResource(R.string.remove)) }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBluetooth) { Text(stringResource(R.string.open_bluetooth_settings)) }
                if (state.activeConnectionStatus.startsWith("Connected")) OutlinedButton(onClick = onDisconnect) { Text(stringResource(R.string.disconnect)) }
                else Button(onClick = onConnect, enabled = state.selectedPrinter != null && state.busyAction == null) { Text(stringResource(R.string.connect)) }
            }
            OutlinedButton(onClick = onDiagnostics) { Text(stringResource(R.string.advanced_diagnostics)) }
        }
    }
    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(R.string.private_printer_name)) },
            text = { androidx.compose.material3.OutlinedTextField(renameValue, { renameValue = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { onRename(renameValue.ifBlank { null }); showRename = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SettingsPage(
    modifier: Modifier, theme: AppThemeChoice, onTheme: (AppThemeChoice) -> Unit,
    nfc: Boolean, onNfc: (Boolean) -> Unit, onLanguage: (String) -> Unit,
    onPermission: () -> Unit, onBluetooth: () -> Unit, onDiagnostics: () -> Unit,
) {
    val useSystemTheme = theme == AppThemeChoice.SYSTEM
    val darkTheme = when (theme) {
        AppThemeChoice.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        AppThemeChoice.LIGHT -> false
        AppThemeChoice.DARK -> true
    }
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(stringResource(R.string.display_settings), style = MaterialTheme.typography.titleLarge)
        }
        item { SettingsToggleRow(R.string.system_theme, null, useSystemTheme, enabled = true) { onTheme(themeChoiceForToggles(it, darkTheme)) } }
        item {
            SettingsToggleRow(
                label = if (darkTheme) R.string.dark_theme else R.string.light_theme,
                icon = if (darkTheme) R.drawable.ic_moon else R.drawable.ic_sun,
                checked = darkTheme,
                enabled = !useSystemTheme,
            ) { onTheme(themeChoiceForToggles(useSystemTheme = false, darkTheme = it)) }
        }
        item { Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onLanguage("") }) { Text(stringResource(R.string.use_system_language)) }
                OutlinedButton(onClick = { onLanguage("ko") }) { Text(stringResource(R.string.korean)) }
                OutlinedButton(onClick = { onLanguage("en") }) { Text(stringResource(R.string.english)) }
            }
        }
        item { Text(stringResource(R.string.connection_settings), style = MaterialTheme.typography.titleLarge) }
        item { SettingsToggleRow(R.string.nfc_enabled, null, nfc, enabled = true, onCheckedChange = onNfc) }
        item { Text(stringResource(R.string.nfc_feedback), style = MaterialTheme.typography.bodySmall) }
        item { OutlinedButton(onClick = onPermission) { Text(stringResource(R.string.bluetooth_permission)) } }
        item { OutlinedButton(onClick = onBluetooth) { Text(stringResource(R.string.open_bluetooth_settings)) } }
        item { OutlinedButton(onClick = onDiagnostics) { Text(stringResource(R.string.advanced_diagnostics)) } }
        item { Text(stringResource(R.string.app_information), style = MaterialTheme.typography.titleLarge) }
        item { Text(stringResource(R.string.privacy), style = MaterialTheme.typography.bodyMedium) }
        item { Text(stringResource(R.string.about), style = MaterialTheme.typography.titleMedium) }
        item { Text("${BuildConfig.VERSION_NAME} · ${BuildConfig.APPLICATION_ID}", style = MaterialTheme.typography.bodySmall) }
        item { Text(stringResource(R.string.licenses), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun SettingsToggleRow(
    label: Int,
    icon: Int?,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled) { onCheckedChange(!checked) }.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            androidx.compose.material3.Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun InfoCard(label: String, value: String) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(label, style = MaterialTheme.typography.labelLarge); Text(value, style = MaterialTheme.typography.bodyLarge) } }
}

@Composable
private fun localizedNfcStatus(status: String): String = when {
    status.contains("reader ready", true) -> stringResource(R.string.nfc_ready)
    status.contains("not supported", true) -> stringResource(R.string.nfc_missing)
    status.contains("NFC is disabled", true) || status.contains("NFC is off", true) -> stringResource(R.string.nfc_off)
    status.contains("already connected", true) -> stringResource(R.string.nfc_already_connected)
    status.contains("not paired", true) || status.contains("system confirmation", true) -> stringResource(R.string.nfc_pairing_needed)
    status.contains("connecting over Bluetooth", true) -> stringResource(R.string.nfc_connecting)
    status.contains("not a recognized Pocket Photo tag", true) -> stringResource(R.string.nfc_invalid)
    status.contains("Could not read this NFC tag", true) -> stringResource(R.string.nfc_read_error)
    else -> status
}
