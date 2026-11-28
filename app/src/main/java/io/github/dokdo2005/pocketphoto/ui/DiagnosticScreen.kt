package io.github.dokdo2005.pocketphoto.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import io.github.dokdo2005.pocketphoto.DiagnosticViewModel
import io.github.dokdo2005.pocketphoto.bluetooth.PairedPrinter

@Composable
fun DiagnosticScreen(
    viewModel: DiagnosticViewModel,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onExportJson: () -> Unit,
    onExportText: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val logs by viewModel.logs.collectAsState()
    var showPrinterMenu by remember { mutableStateOf(false) }
    var showDeviceInfoConsent by remember { mutableStateOf(false) }
    val selected = state.selectedPrinter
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

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Pocket Photo", style = MaterialTheme.typography.headlineMedium)
            Text("PD221 diagnostic · 0.1.0-alpha.1", style = MaterialTheme.typography.titleMedium)
            Text("Diagnostic only. This build has no image PUT or print command.", style = MaterialTheme.typography.bodyMedium)

            SectionCard("Phone and permissions") {
                ValueLine("Android", "${Build.VERSION.RELEASE ?: "unknown"} · SDK ${Build.VERSION.SDK_INT}")
                ValueLine("Bluetooth hardware", state.bluetoothSupported?.let { if (it) "Supported" else "Not supported" } ?: "Unknown")
                ValueLine("Bluetooth", state.bluetoothEnabled?.let { if (it) "On" else "Off" } ?: "Unknown")
                ValueLine("Nearby devices permission", if (state.permissionGranted) "Granted" else "Not granted")
                if (!state.permissionGranted) Button(onClick = onRequestPermission) { Text("Grant Bluetooth permission") }
                if (state.permissionGranted && state.bluetoothEnabled != true) Button(onClick = onEnableBluetooth) { Text("Enable Bluetooth in Android settings") }
                if (state.permissionGranted) OutlinedButton(onClick = viewModel::refreshPairedDevices, enabled = state.busyAction == null) { Text("Refresh paired devices") }
                state.permissionMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            SectionCard("Paired printer") {
                if (!state.permissionGranted) {
                    Text("Grant Nearby devices permission to list already paired devices.")
                } else if (state.printers.isEmpty()) {
                    Text("No paired devices loaded. Pair the PD221 in Android Bluetooth settings, then refresh.")
                } else {
                    val selectedLabel = selected?.let(::printerLabel) ?: "Choose paired device"
                    OutlinedButton(onClick = { showPrinterMenu = true }) { Text(selectedLabel) }
                    DropdownMenu(expanded = showPrinterMenu, onDismissRequest = { showPrinterMenu = false }) {
                        state.printers.forEach { printer ->
                            DropdownMenuItem(
                                text = { Text(printerLabel(printer)) },
                                onClick = {
                                    showPrinterMenu = false
                                    viewModel.selectPrinter(printer.device.address)
                                },
                            )
                        }
                    }
                    selected?.let {
                        ValueLine("Candidate", if (it.isPd221Candidate) "PD221 name match; compatibility not verified" else "Not identified as PD221")
                        ValueLine("Pairing", "Bonded")
                    }
                }
            }

            SectionCard("SDP and RFCOMM") {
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

            SectionCard("SPP device information") {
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

            SectionCard("Diagnostic log") {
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
                    Divider()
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

private fun printerLabel(printer: PairedPrinter): String =
    "${printer.name} · ${if (printer.isPd221Candidate) "PD221 candidate" else "other"}"
