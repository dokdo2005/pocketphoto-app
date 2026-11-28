package io.github.dokdo2005.pocketphoto

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.dokdo2005.pocketphoto.bluetooth.AndroidBluetoothDiagnostics
import io.github.dokdo2005.pocketphoto.bluetooth.BluetoothDiagnosticException
import io.github.dokdo2005.pocketphoto.bluetooth.PairedPrinter
import io.github.dokdo2005.pocketphoto.bluetooth.RfcommService
import io.github.dokdo2005.pocketphoto.protocol.DiagnosticRunner
import io.github.dokdo2005.pocketphoto.protocol.DiagnosticPrivacy
import io.github.dokdo2005.pocketphoto.protocol.IncompleteSppResponseException
import io.github.dokdo2005.pocketphoto.protocol.ObexDiagnosticResult
import io.github.dokdo2005.pocketphoto.protocol.SppDeviceInfo
import io.github.dokdo2005.pocketphoto.protocol.SppDeviceInfoProtocol
import io.github.dokdo2005.pocketphoto.protocol.SequentialConnectionResult
import io.github.dokdo2005.pocketphoto.protocol.ValidationLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LogLevel { INFO, SUCCESS, WARNING, ERROR }

data class DiagnosticLog(
    val time: String,
    val level: LogLevel,
    val stage: String,
    val channel: String,
    val event: String,
    val txHex: String? = null,
    val rxHex: String? = null,
    val durationMs: Long? = null,
    val error: String? = null,
    val validation: String = ValidationLevel.STATIC_VERIFIED.name,
)

data class DiagnosticUiState(
    val bluetoothSupported: Boolean? = null,
    val bluetoothEnabled: Boolean? = null,
    val permissionGranted: Boolean = false,
    val permissionMessage: String? = null,
    val printers: List<PairedPrinter> = emptyList(),
    val selectedPeerId: String? = null,
    val busyAction: String? = null,
    val sdpUuids: List<String>? = null,
    val sdpNote: String? = null,
    val oppConnected: Boolean? = null,
    val sppConnected: Boolean? = null,
    val sequentialResult: SequentialConnectionResult? = null,
    val obexResult: ObexDiagnosticResult? = null,
    val deviceInfo: SppDeviceInfo? = null,
) {
    val selectedPrinter: PairedPrinter? get() = printers.firstOrNull { it.device.address == selectedPeerId }
}

class DiagnosticViewModel(application: Application) : AndroidViewModel(application) {
    private val bluetooth = AndroidBluetoothDiagnostics(application)
    private val runner = DiagnosticRunner(bluetooth)
    private val mutableState = MutableStateFlow(DiagnosticUiState(bluetoothSupported = bluetooth.isSupported()))
    val state: StateFlow<DiagnosticUiState> = mutableState.asStateFlow()
    private val mutableLogs = MutableStateFlow<List<DiagnosticLog>>(emptyList())
    val logs: StateFlow<List<DiagnosticLog>> = mutableLogs.asStateFlow()
    private var actionJob: Job? = null

    fun setPermissionState(granted: Boolean) {
        mutableState.update { it.copy(permissionGranted = granted, permissionMessage = if (granted) null else "Nearby devices permission is required") }
        if (granted) refreshPairedDevices()
    }

    fun refreshPairedDevices() = runAction("Refresh") {
        val enabled = bluetooth.isEnabled()
        mutableState.update { it.copy(bluetoothEnabled = enabled) }
        if (!enabled) {
            log(LogLevel.WARNING, "device", "Bluetooth is disabled; use Android system UI")
            return@runAction
        }
        val devices = bluetooth.pairedDevices()
        val selected = mutableState.value.selectedPeerId?.takeIf { id -> devices.any { it.device.address == id } }
            ?: devices.firstOrNull()?.device?.address
        mutableState.update { it.copy(printers = devices, selectedPeerId = selected) }
        log(LogLevel.INFO, "device", "Loaded ${devices.size} paired device(s)")
    }

    fun selectPrinter(peerId: String) = mutableState.update {
        it.copy(selectedPeerId = peerId, sdpUuids = null, sdpNote = null, oppConnected = null, sppConnected = null, sequentialResult = null, obexResult = null, deviceInfo = null)
    }

    fun querySdp() = withSelected("SDP") { printer ->
        val started = System.currentTimeMillis()
        val result = bluetooth.querySdp(printer)
        mutableState.update { it.copy(sdpUuids = result.uuids, sdpNote = if (result.isStaleOrTimedOut) "SDP timeout; cached UUIDs shown if available" else "Fresh ACTION_UUID result") }
        log(if (result.isStaleOrTimedOut) LogLevel.WARNING else LogLevel.SUCCESS, "SDP", "UUID query returned ${result.uuids.size} UUID(s)", rx = result.uuids.joinToString(", ").toByteArray().hexOrNull(), duration = System.currentTimeMillis() - started, validation = if (result.isStaleOrTimedOut) "UNKNOWN" else "HARDWARE_VERIFIED")
    }

    fun testOppConnection() = withSelected("OPP connect") { printer ->
        val started = System.currentTimeMillis()
        val connected = runner.connectionCheck(printer.device.address, RfcommService.OPP.uuid.toString())
        mutableState.update { it.copy(oppConnected = connected) }
        log(LogLevel.SUCCESS, "OPP", "RFCOMM connect then close succeeded", duration = System.currentTimeMillis() - started, validation = "HARDWARE_VERIFIED")
    }

    fun testSppConnection() = withSelected("SPP connect") { printer ->
        val started = System.currentTimeMillis()
        val connected = runner.connectionCheck(printer.device.address, RfcommService.SPP.uuid.toString())
        mutableState.update { it.copy(sppConnected = connected) }
        log(LogLevel.SUCCESS, "SPP", "RFCOMM connect then close succeeded", duration = System.currentTimeMillis() - started, validation = "HARDWARE_VERIFIED")
    }

    fun testSequentialConnection() = withSelected("OPP → SPP") { printer ->
        val started = System.currentTimeMillis()
        val result = runner.oppThenSppConnectionCheck(printer.device.address, RfcommService.OPP.uuid.toString(), RfcommService.SPP.uuid.toString())
        mutableState.update { it.copy(sequentialResult = result) }
        log(if (result.sppConnected) LogLevel.SUCCESS else LogLevel.WARNING, "OPP/SPP", "OPP connected=${result.oppConnected}; SPP connected=${result.sppConnected}", duration = System.currentTimeMillis() - started, error = result.sppFailure, validation = "HARDWARE_VERIFIED")
    }

    fun testObex() = withSelected("OBEX") { printer ->
        val started = System.currentTimeMillis()
        val result = runner.obexConnectDisconnect(printer.device.address, RfcommService.OPP.uuid.toString()).copy(validationLevel = ValidationLevel.HARDWARE_VERIFIED)
        mutableState.update { it.copy(obexResult = result) }
        val event = "CONNECT=0x${result.connectResponseCode.toString(16)}, DISCONNECT=0x${result.disconnectResponseCode.toString(16)}, max=${result.remoteMaxPacketSize}, cid=${result.connectionId ?: "none"}"
        log(LogLevel.SUCCESS, "OBEX", "CONNECT/DISCONNECT succeeded; negotiated max=${result.negotiatedMaxPacketSize}", duration = System.currentTimeMillis() - started, rx = event.toByteArray().hexOrNull(), validation = "HARDWARE_VERIFIED")
    }

    /** Called only by the positive action in the explicit user confirmation dialog. */
    fun requestDeviceInfoOnce() = withSelected("SPP device-info") { printer ->
        val started = System.currentTimeMillis()
        val tx = SppDeviceInfoProtocol.deviceInfoRequest()
        log(LogLevel.INFO, "SPP", "Starting one user-approved device-info query")
        try {
            val result = runner.readDeviceInfo(printer.device.address, RfcommService.SPP.uuid.toString())
            val masked = SppDeviceInfoProtocol.maskMac(result.rawResponse)
            mutableState.update { it.copy(deviceInfo = result.deviceInfo.copy(maskedMac = "**:**:**:**:**:**", validationLevel = ValidationLevel.HARDWARE_VERIFIED)) }
            log(LogLevel.SUCCESS, "SPP", "Complete device-info response parsed; battery kept as raw value", tx = tx.hex(), rx = masked.hex(), duration = System.currentTimeMillis() - started, validation = "HARDWARE_VERIFIED")
        } catch (failure: IncompleteSppResponseException) {
            log(LogLevel.WARNING, "SPP", failure.message ?: "Incomplete response; not parsed", tx = tx.hex(), rx = SppDeviceInfoProtocol.maskMac(failure.rawResponse).hexOrNull(), duration = System.currentTimeMillis() - started, error = "Incomplete response; no retry sent", validation = "HARDWARE_VERIFIED")
            throw failure
        }
    }

    fun stopDiagnostic() {
        val active = actionJob ?: return
        active.cancel()
        log(LogLevel.INFO, "session", "Diagnostic stopped; active socket closure requested")
    }

    fun clearLogs() { mutableLogs.value = emptyList() }
    fun exportJson(): String = DiagnosticExporter.toJson(mutableState.value, mutableLogs.value)
    fun exportText(): String = DiagnosticExporter.toText(mutableState.value, mutableLogs.value)

    private fun withSelected(action: String, block: suspend (PairedPrinter) -> Unit) = runAction(action) {
        block(mutableState.value.selectedPrinter ?: error("Select a paired device first"))
    }

    private fun runAction(action: String, block: suspend () -> Unit) {
        if (actionJob?.isCompleted == false) return
        lateinit var launched: Job
        launched = viewModelScope.launch(start = CoroutineStart.LAZY) {
            mutableState.update { it.copy(busyAction = action) }
            try {
                block()
            } catch (cancelled: CancellationException) {
                log(LogLevel.WARNING, action, "Cancelled; socket closure requested")
                throw cancelled
            } catch (failure: Throwable) {
                val kind = (failure as? BluetoothDiagnosticException)?.kind?.name
                log(LogLevel.ERROR, action, failure.message ?: failure.javaClass.simpleName, error = kind ?: failure.javaClass.simpleName)
            } finally {
                if (actionJob === launched) {
                    actionJob = null
                    mutableState.update { it.copy(busyAction = null) }
                }
            }
        }
        actionJob = launched
        launched.start()
    }

    private fun log(level: LogLevel, channel: String, event: String, tx: String? = null, rx: String? = null, duration: Long? = null, error: String? = null, validation: String = ValidationLevel.STATIC_VERIFIED.name) {
        val item = DiagnosticLog(
            time = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date()),
            level = level, stage = mutableState.value.busyAction ?: channel, channel = channel,
            event = DiagnosticPrivacy.redactMacAddresses(event),
            txHex = tx?.let(DiagnosticPrivacy::redactMacAddresses),
            rxHex = rx?.let(DiagnosticPrivacy::redactMacAddresses),
            durationMs = duration,
            error = error?.let(DiagnosticPrivacy::redactMacAddresses), validation = validation,
        )
        mutableLogs.update { (it + item).takeLast(300) }
    }
}

private fun ByteArray.hex(): String = joinToString(" ") { "%02X".format(it) }
private fun ByteArray.hexOrNull(): String? = takeIf { it.isNotEmpty() }?.hex()
