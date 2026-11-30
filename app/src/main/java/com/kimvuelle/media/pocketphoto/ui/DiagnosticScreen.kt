package com.kimvuelle.media.pocketphoto.ui

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.provider.Settings
import java.text.DateFormat
import java.util.Date
import com.kimvuelle.media.pocketphoto.DiagnosticViewModel
import com.kimvuelle.media.pocketphoto.BuildConfig
import com.kimvuelle.media.pocketphoto.bluetooth.PairedPrinter

@Composable
fun DiagnosticScreen(
    viewModel: DiagnosticViewModel,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onRequestScanPermission: () -> Unit,
    onPickImage: () -> Unit,
    onExportJson: () -> Unit,
    onExportText: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val logs by viewModel.logs.collectAsState()
    var showPrinterMenu by remember { mutableStateOf(false) }
    var showDeviceInfoConsent by remember { mutableStateOf(false) }
    var showRegistrationConsent by remember { mutableStateOf(false) }
    var confirmModelPd221 by remember { mutableStateOf(false) }
    var showPc389ModelConfirm by remember { mutableStateOf(false) }
    var pc389ModelChoice by remember { mutableStateOf("PC389P") }
    var showAdvancedDiagnostics by remember { mutableStateOf(false) }
    var showPrinterNameDialog by remember { mutableStateOf(false) }
    var showPrintApproval by remember { mutableStateOf(false) }
    var confirmPrintModel by remember { mutableStateOf(false) }
    var confirmPrintMedia by remember { mutableStateOf(false) }
    var approvedPeerId by remember { mutableStateOf("") }
    var approvedImageIdentity by remember { mutableStateOf("") }
    var approvedImageLength by remember { mutableStateOf(0L) }
    var approvedPrinterLabel by remember { mutableStateOf("") }
    var approvedImageLabel by remember { mutableStateOf("") }
    var customPrinterName by remember { mutableStateOf("") }
    val selected = state.selectedPrinter
    val context = LocalContext.current
    val canRun = state.permissionGranted && state.bluetoothEnabled == true && selected != null && state.busyAction == null

    if (showDeviceInfoConsent) {
        AlertDialog(
            onDismissRequest = { showDeviceInfoConsent = false },
            title = { Text("Read printer information?") },
            text = {
                Text(
                    "This sends the single SPP device-info request 55 55 00 00 01 00 55 once and waits for one bounded response. " +
                        "No retry, print data, settings change, or firmware command will be sent. The response may contain a MAC address; it will be masked in logs and exports.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeviceInfoConsent = false
                    viewModel.requestDeviceInfoOnce()
                }) { Text("Send once") }
            },
            dismissButton = { TextButton(onClick = { showDeviceInfoConsent = false }) { Text("Cancel") } },
        )
    }

    if (showPrintApproval) {
        AlertDialog(
            onDismissRequest = { showPrintApproval = false },
            title = { Text("Approve one print transfer?") },
            text = {
                Column {
                    Text("Target: $approvedPrinterLabel · registered PD221")
                    Text("Image: $approvedImageLabel")
                    Text("This approval is for the currently selected registered printer and this prepared JPEG only. The app rechecks both immediately before transfer. An uncertain result is never retried automatically. OBEX acceptance does not confirm physical printing.")
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = confirmPrintModel, onCheckedChange = { confirmPrintModel = it })
                        Text("I confirm this is my registered PD221")
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = confirmPrintMedia, onCheckedChange = { confirmPrintMedia = it })
                        Text("Print media is loaded and ready")
                    }
                    Text(if (BuildConfig.REAL_BLUETOOTH_PUT_ENABLED) "This development build has live Bluetooth PUT enabled. The explicit approval below authorizes exactly one image transfer." else "Actual Bluetooth PUT is locked in this build. Confirming records the blocked attempt and sends no image data.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPrintApproval = false
                    viewModel.approveAndPrint(confirmPrintModel, confirmPrintMedia, approvedPeerId, approvedImageIdentity, approvedImageLength)
                    confirmPrintModel = false
                    confirmPrintMedia = false
                }, enabled = confirmPrintModel && confirmPrintMedia) { Text("Approve one attempt") }
            },
            dismissButton = { TextButton(onClick = { showPrintApproval = false }) { Text("Cancel") } },
        )
    }

    if (showRegistrationConsent) {
        AlertDialog(
            onDismissRequest = { showRegistrationConsent = false },
            title = { Text("Register this printer?") },
            text = {
                Column {
                    Text("This checks SDP, opens and closes OPP/SPP RFCOMM, performs one OBEX CONNECT/DISCONNECT session, then sends the read-only device-info request once. No printing, PUT, settings change, or automatic retry occurs. If the reply is incomplete, the registration is not verified.")
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = confirmModelPd221, onCheckedChange = { confirmModelPd221 = it })
                        Text("I confirm this is an LG Pocket Photo PD221")
                    }
                    Text("Leave unchecked if you only want to record protocol compatibility without claiming the exact model.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showRegistrationConsent = false
                    viewModel.registerSelectedPrinter(confirmModelPd221)
                }) { Text("Approve checks and register") }
            },
            dismissButton = { TextButton(onClick = { showRegistrationConsent = false }) { Text("Cancel") } },
        )
    }
    if (showPc389ModelConfirm) {
        AlertDialog(
            onDismissRequest = { showPc389ModelConfirm = false },
            title = { Text("Confirm PC389 model for preview geometry?") },
            text = {
                Column {
                    Text("This only selects the media dimensions used in photo previews. It does not verify PC389 Bluetooth transport or printing. Confirm the model printed on the device label.")
                    listOf("PC389P", "PC389S", "PC389SL").forEach { model ->
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(selected = pc389ModelChoice == model, onClick = { pc389ModelChoice = model })
                            Text(model)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmSelectedPc389(pc389ModelChoice); showPc389ModelConfirm = false }) { Text("Use dimensions for preview") }
            },
            dismissButton = { TextButton(onClick = { showPc389ModelConfirm = false }) { Text("Cancel") } },
        )
    }
    if (showPrinterNameDialog) {
        AlertDialog(
            onDismissRequest = { showPrinterNameDialog = false },
            title = { Text("Name this printer") },
            text = { OutlinedTextField(value = customPrinterName, onValueChange = { customPrinterName = it }, label = { Text("Private name on this phone") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { viewModel.setSelectedPrinterCustomName(customPrinterName); showPrinterNameDialog = false }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showPrinterNameDialog = false }) { Text("Cancel") }
                    TextButton(onClick = { viewModel.setSelectedPrinterCustomName(null); showPrinterNameDialog = false }) { Text("Clear name") }
                }
            },
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Pocket Photo", style = MaterialTheme.typography.headlineMedium)
            Text("Pocket Photo · ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text("Bluetooth image transfer remains locked by default; physical output is not validated.", style = MaterialTheme.typography.bodyMedium)

            SectionCard("Printer") {
                Text(state.discoveryStatus.ifBlank { "Looking for a paired compatible printer…" })
                ValueLine("Status", state.activeConnectionStatus)
                selected?.let { printer ->
                    val reg = printer.device.address in state.verifiedPeerIds
                    ValueLine("Selected", state.selectedPrinterCustomName ?: when {
                        state.identification?.modelIdentity == com.kimvuelle.media.pocketphoto.ModelIdentity.USER_CONFIRMED -> "LG Pocket Photo PD221"
                        reg -> "Pocket Photo printer · model unconfirmed"
                        else -> printer.name.ifBlank { "Unnamed printer candidate" }
                    })
                    ValueLine("Compatibility", if (reg) "Protocol verified" else "Check and register required")
                    TextButton(onClick = { customPrinterName = state.selectedPrinterCustomName.orEmpty(); showPrinterNameDialog = true }) { Text("Set a private printer name") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showDeviceInfoConsent = true }, enabled = canRun) { Text("Printer information") }
                        OutlinedButton(onClick = viewModel::disconnectPrinter, enabled = state.activeConnectionStatus.contains("Connected")) { Text("Disconnect") }
                    }
                    if (!reg) Button(onClick = { showRegistrationConsent = true }, enabled = canRun) { Text("Check compatibility and register") }
                    else if (state.activeConnectionStatus != "Connected on OPP and SPP; no protocol command sent") {
                        OutlinedButton(onClick = viewModel::connectSelectedPrinter, enabled = canRun) { Text("Connect again") }
                    }
                }
                if (state.candidatePeerIds.isEmpty() && state.verifiedPeerIds.isEmpty()) {
                    Text("No compatible candidate is selected. Pair the printer in Android Bluetooth settings, then refresh.", style = MaterialTheme.typography.bodySmall)
                }
                if (state.busyAction != null) Text("Working: ${state.busyAction}…")
            }

            SectionCard("NFC printer connection") {
                Text(state.nfcStatus)
                Text("Scan the printer tag while Pocket Photo is open. NFC selects a paired registered printer; it does not verify an unknown printer or start printing.", style = MaterialTheme.typography.bodySmall)
                if (state.nfcPairingRequired) OutlinedButton(onClick = viewModel::pairNfcPrinter, enabled = state.busyAction == null) { Text("Request Bluetooth pairing") }
            }

            SectionCard("Printer information") {
                val info = if (state.deviceInfoIsCurrent) state.deviceInfo else state.cachedDeviceInfo
                if (selected == null) Text("Select a registered printer to view its information.")
                else if (info == null) Text("No saved device information. Refreshing requires your approval for one read-only SPP request.")
                else {
                    ValueLine("Source", if (state.deviceInfoIsCurrent) "Current read · ${info.validationLevel}" else "Saved observation · cached")
                    ValueLine("Model", state.identification?.let { if (it.modelIdentity == com.kimvuelle.media.pocketphoto.ModelIdentity.USER_CONFIRMED) "PD221 · user confirmed" else "Not confirmed" } ?: "Not confirmed")
                    ValueLine("Status", "${info.statusCode} · ${info.statusLabel}")
                    ValueLine("Battery raw", "${info.batteryRaw} · unit unverified; shown without percentage")
                    ValueLine("Firmware", info.firmwareVersion)
                    ValueLine("Print count field", info.printCount.toString())
                    ValueLine("Print mode field", info.printMode.toString())
                    ValueLine("TMD / MICOM", "${info.tmdVersion} / ${info.micomVersion}")
                    ValueLine("SPP maximum payload raw", info.sppMaxPayload.toString())
                    ValueLine("Observed", state.deviceInfoObservedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "Unknown")
                    Text("Status 0 means the APK reports no error; it does not confirm paper is loaded or that printing is ready.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { showDeviceInfoConsent = true }, enabled = canRun) { Text("Refresh information · approve one request") }
                }
            }

            SectionCard("Manage registered printers") {
                if (state.registrations.isEmpty()) Text("No saved printer registrations.")
                state.registrations.forEach { registration ->
                    val label = registration.customName ?: registration.bluetoothName.ifBlank { "Pocket Photo · name unavailable" }
                    ValueLine(label, "${registration.confirmedModel ?: "Model unconfirmed"} · ${registration.compatibility} · ${registration.printValidation}")
                    ValueLine("Last connection", registration.lastConnectedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "Not recorded")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { viewModel.selectPrinter(registration.deviceId) }) { Text("Select") }
                        TextButton(onClick = { viewModel.setDefaultPrinter(registration.deviceId) }) { Text(if (registration.lastUsed) "Default" else "Make default") }
                        if (registration.deviceId == state.selectedPeerId) {
                            TextButton(onClick = { showRegistrationConsent = true }) { Text("Revalidate") }
                            TextButton(onClick = viewModel::unregisterSelectedPrinter) { Text("Unregister") }
                        }
                    }
                }
                Text("Unregistering removes app registration only. Android Bluetooth pairing remains intact.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) { Text("Open Bluetooth pairing settings") }
            }

            SectionCard("Photo preparation · Bluetooth transfer locked by default") {
                Text("Select and preview a local JPEG. Release builds do not send image data over Bluetooth.")
                Button(onClick = onPickImage) { Text("Choose photo") }
                state.imagePreparationMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                state.preparedImage?.let { image ->
                    state.imagePreview?.let { preview ->
                        Image(preview.asImageBitmap(), "Selected photo preview", Modifier.size(220.dp), contentScale = ContentScale.Fit)
                    }
                    ValueLine("Prepared route", image.route.name)
                    ValueLine("Image", "${image.width} × ${image.height} · ${image.file.length()} bytes")
                    ValueLine("Format", "JPEG baseline · ${image.mimeType}")
                    TextButton(onClick = viewModel::clearPreparedImage) { Text("Remove photo") }
                    Button(
                        onClick = {
                            val printer = state.selectedPrinter
                            val prepared = state.preparedImage
                            if (printer != null && prepared != null) {
                                approvedPeerId = printer.device.address
                                approvedImageIdentity = prepared.file.canonicalPath
                                approvedImageLength = prepared.file.length()
                                approvedPrinterLabel = state.selectedPrinterCustomName ?: printer.name.ifBlank { "PD221" }
                                approvedImageLabel = "${prepared.displayName} · ${prepared.width} × ${prepared.height} · ${prepared.file.length()} bytes"
                                confirmPrintModel = false
                                confirmPrintMedia = false
                                showPrintApproval = true
                            }
                        },
                        enabled = state.registrationComplete && state.identification?.modelIdentity == com.kimvuelle.media.pocketphoto.ModelIdentity.USER_CONFIRMED && state.busyAction == null,
                    ) { Text(if (BuildConfig.REAL_BLUETOOTH_PUT_ENABLED) "Review one-time print approval" else "Review one-time print approval · locked") }
                }
                state.printMessage?.let { Text(it) }
                if (state.printTotalBytes > 0) {
                    LinearProgressIndicator(progress = { (state.printProgressBytes.toFloat() / state.printTotalBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    ValueLine("Acknowledged image data", "${state.printProgressBytes} / ${state.printTotalBytes} bytes")
                    if (state.busyAction == "Print") OutlinedButton(onClick = viewModel::cancelPrint) { Text("Cancel transfer") }
                    ValueLine("Transfer state", state.printJob.state.name)
                    ValueLine("Physical print", "Not confirmed")
                }
            }

            SectionCard("Phone and permissions") {
                ValueLine("Android", "${Build.VERSION.RELEASE ?: "unknown"} · SDK ${Build.VERSION.SDK_INT}")
                ValueLine("Bluetooth hardware", state.bluetoothSupported?.let { if (it) "Supported" else "Not supported" } ?: "Unknown")
                ValueLine("Bluetooth", state.bluetoothEnabled?.let { if (it) "On" else "Off" } ?: "Unknown")
                ValueLine("Nearby devices permission", if (state.permissionGranted) "Granted" else "Not granted")
                if (!state.permissionGranted) Button(onClick = onRequestPermission) { Text("Grant Bluetooth permission") }
                if (state.permissionGranted && state.bluetoothEnabled != true) Button(onClick = onEnableBluetooth) { Text("Enable Bluetooth in Android settings") }
                if (state.permissionGranted) OutlinedButton(onClick = viewModel::refreshPairedDevices, enabled = state.busyAction == null) { Text("Refresh paired devices") }
                if (showAdvancedDiagnostics) {
                    if (state.permissionGranted) OutlinedButton(onClick = onRequestScanPermission) { Text("Allow permission for new device search") }
                    if (state.permissionGranted) Button(onClick = viewModel::searchNewDevices, enabled = state.busyAction == null) { Text(if (state.searching) "Searching…" else "Search nearby devices") }
                    if (state.discoveredDevices.isNotEmpty()) {
                        Text("Nearby devices must be paired in Android Bluetooth settings before diagnostics.")
                        state.discoveredDevices.forEach { ValueLine("Found", "${it.name} · ${if (it.isPd221Candidate) "name candidate only" else "unknown model"}") }
                    }
                }
                state.permissionMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            SectionCard("Printer selection") {
                if (!state.permissionGranted) {
                    Text("Grant Nearby devices permission to list already paired devices.")
                } else if (state.printers.isEmpty()) {
                    Text("No paired devices loaded. Pair the PD221 in Android Bluetooth settings, then refresh.")
                } else {
                    val printerOptions = if (showAdvancedDiagnostics) state.printers else state.printers.filter { it.device.address in state.candidatePeerIds || it.device.address in state.verifiedPeerIds }
                    val selectedLabel = selected?.let { printerLabel(it, state) } ?: "Choose compatible printer"
                    OutlinedButton(onClick = { showPrinterMenu = true }, enabled = printerOptions.isNotEmpty()) { Text(selectedLabel) }
                    DropdownMenu(expanded = showPrinterMenu, onDismissRequest = { showPrinterMenu = false }) {
                        printerOptions.forEach { printer ->
                            DropdownMenuItem(
                                text = { Text(printerLabel(printer, state)) },
                                onClick = {
                                    showPrinterMenu = false
                                    viewModel.selectPrinter(printer.device.address)
                                },
                            )
                        }
                    }
                    selected?.let {
                        ValueLine("Candidate", if (it.device.address in state.verifiedPeerIds) "Protocol verified" else if (it.device.address in state.candidatePeerIds) "Compatibility candidate" else "Unverified diagnostic device")
                        ValueLine("Pairing", "Bonded")
                        ValueLine("Saved connection", state.activeConnectionStatus)
                        ValueLine("Bluetooth Class", it.deviceClass?.toString() ?: "not available")
                        state.identification?.let { ValueLine("Compatibility", "${it.compatibility} · ${it.reason}") }
                        state.identification?.let { ValueLine("Model identity", "${it.modelIdentity}; print validation ${it.printValidation}") }
                        if (showAdvancedDiagnostics) TextButton(onClick = viewModel::confirmSelectedPd221) { Text("Confirm selected device is PD221") }
                        if (showAdvancedDiagnostics) TextButton(onClick = { showPc389ModelConfirm = true }) { Text("Select PC389 media profile · preview only") }
                        TextButton(onClick = viewModel::forgetPrinters) { Text("Forget saved printer selection") }
                    }
                }
            }

            OutlinedButton(onClick = { showAdvancedDiagnostics = !showAdvancedDiagnostics }) { Text(if (showAdvancedDiagnostics) "Hide advanced diagnostics" else "Advanced diagnostics") }
            if (showAdvancedDiagnostics) SectionCard("SDP and RFCOMM") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::querySdp, enabled = canRun) { Text("Query SDP") }
                    OutlinedButton(onClick = viewModel::testOppConnection, enabled = canRun) { Text("OPP connect") }
                    OutlinedButton(onClick = viewModel::testSppConnection, enabled = canRun) { Text("SPP connect") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = viewModel::testSequentialConnection, enabled = canRun) { Text("OPP → SPP") }
                    Button(onClick = viewModel::testObex, enabled = canRun) { Text("OBEX session") }
                }
                state.sdpNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                state.sdpUuids?.forEach { ValueLine("Service UUID", it) }
                state.oppConnected?.let { ValueLine("OPP RFCOMM", if (it) "Connected, then closed" else "Failed") }
                state.sppConnected?.let { ValueLine("SPP RFCOMM", if (it) "Connected, then closed" else "Failed") }
                state.sequentialResult?.let { ValueLine("Sequential", "OPP=${it.oppConnected}; SPP=${it.sppConnected}${it.sppFailure?.let { failure -> "; $failure" } ?: ""}") }
                state.obexResult?.let {
                    ValueLine("OBEX", "CONNECT 0x${it.connectResponseCode.toString(16)} / DISCONNECT 0x${it.disconnectResponseCode.toString(16)}")
                    ValueLine("Negotiated max packet", "${it.negotiatedMaxPacketSize} bytes")
                    ValueLine("Connection ID", it.connectionId?.toString() ?: "Not provided")
                }
            }

            if (showAdvancedDiagnostics) SectionCard("SPP device information") {
                Text("The query is sent only after you confirm the one-time prompt. No automatic retry.")
                Button(onClick = { showDeviceInfoConsent = true }, enabled = canRun) { Text("Review and request once") }
                state.deviceInfo?.let { info ->
                    ValueLine("Status", "${info.statusCode} · ${info.statusLabel}")
                    ValueLine("Battery raw", "${info.batteryRaw} (unit unknown; not a percentage)")
                    ValueLine("Firmware", info.firmwareVersion)
                    ValueLine("Print count", info.printCount.toString())
                    ValueLine("Print mode", info.printMode.toString())
                    ValueLine("TMD / MICOM", "${info.tmdVersion} / ${info.micomVersion}")
                    ValueLine("SPP max payload", "${info.sppMaxPayload} bytes")
                    ValueLine("Response bytes", "32; MAC masked")
                    ValueLine("Validation", info.validationLevel.name)
                }
            }

            if (showAdvancedDiagnostics) SectionCard("Diagnostic log") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::stopDiagnostic, enabled = state.busyAction != null) { Text("Stop") }
                    TextButton(onClick = viewModel::clearLogs) { Text("Clear") }
                    TextButton(onClick = onExportJson) { Text("Export JSON") }
                    TextButton(onClick = onExportText) { Text("Export TXT") }
                }
                state.busyAction?.let { Text("Running: $it") }
                if (logs.isEmpty()) Text("No events yet.")
                logs.asReversed().take(60).forEach { entry ->
                    Text("${entry.time} [${entry.level}] ${entry.channel}: ${entry.event}", style = MaterialTheme.typography.bodySmall)
                    entry.txHex?.let { Text("TX: $it", style = MaterialTheme.typography.labelSmall) }
                    entry.rxHex?.let { Text("RX: $it", style = MaterialTheme.typography.labelSmall) }
                    entry.error?.let { Text("Error: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Text("Validation: ${entry.validation}", style = MaterialTheme.typography.labelSmall)
                HorizontalDivider()
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ValueLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun printerLabel(printer: PairedPrinter, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState): String =
    "${printer.name} · ${when (printer.device.address) {
        in state.verifiedPeerIds -> "registered compatible"
        in state.candidatePeerIds -> "candidate"
        else -> "diagnostic only"
    }}"
