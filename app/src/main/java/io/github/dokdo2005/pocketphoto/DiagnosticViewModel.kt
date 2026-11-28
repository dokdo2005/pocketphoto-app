package io.github.dokdo2005.pocketphoto

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.dokdo2005.pocketphoto.bluetooth.AndroidBluetoothDiagnostics
import io.github.dokdo2005.pocketphoto.bluetooth.BluetoothDiagnosticException
import io.github.dokdo2005.pocketphoto.bluetooth.BluetoothSocketConnection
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
import java.io.IOException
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive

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
    val diagnosticId: String = java.util.UUID.randomUUID().toString(),
    val bluetoothSupported: Boolean? = null,
    val bluetoothEnabled: Boolean? = null,
    val permissionGranted: Boolean = false,
    val permissionMessage: String? = null,
    val printers: List<PairedPrinter> = emptyList(),
    val discoveredDevices: List<PairedPrinter> = emptyList(),
    val searching: Boolean = false,
    val activeConnectionStatus: String = "Disconnected",
    val selectedPeerId: String? = null,
    val busyAction: String? = null,
    val sdpUuids: List<String>? = null,
    val sdpNote: String? = null,
    val oppConnected: Boolean? = null,
    val sppConnected: Boolean? = null,
    val sequentialResult: SequentialConnectionResult? = null,
    val obexResult: ObexDiagnosticResult? = null,
    val deviceInfo: SppDeviceInfo? = null,
    val identification: PrinterIdentificationResult? = null,
    val preparedImage: PreparedImage? = null,
    val imagePreview: Bitmap? = null,
    val imagePreparationMessage: String? = null,
) {
    val selectedPrinter: PairedPrinter? get() = printers.firstOrNull { it.device.address == selectedPeerId }
}

class DiagnosticViewModel(application: Application) : AndroidViewModel(application) {
    private val bluetooth = AndroidBluetoothDiagnostics(application)
    private val runner = DiagnosticRunner(bluetooth)
    private val registrations = PrinterRegistrationStore(application)
    private val mutableState = MutableStateFlow(DiagnosticUiState(bluetoothSupported = bluetooth.isSupported()))
    val state: StateFlow<DiagnosticUiState> = mutableState.asStateFlow()
    private val mutableLogs = MutableStateFlow<List<DiagnosticLog>>(emptyList())
    val logs: StateFlow<List<DiagnosticLog>> = mutableLogs.asStateFlow()
    private var actionJob: Job? = null
    private var imageJob: Job? = null
    private var imageGeneration = 0L
    private var isForeground = false
    private var allowAutoReconnect = true
    private var activeOpp: BluetoothSocketConnection? = null
    private var activeSpp: BluetoothSocketConnection? = null

    fun setPermissionState(granted: Boolean) {
        isForeground = true
        allowAutoReconnect = granted
        mutableState.update { it.copy(permissionGranted = granted, permissionMessage = if (granted) null else "Nearby devices permission is required") }
        if (granted) refreshPairedDevices() else {
            actionJob?.cancel()
            closeActiveConnections()
        }
    }

    fun refreshPairedDevices() = runAction("Refresh") {
        val enabled = bluetooth.isEnabled()
        mutableState.update { it.copy(bluetoothEnabled = enabled) }
        if (!enabled) {
            closeActiveConnections()
            mutableState.update { it.copy(activeConnectionStatus = "Bluetooth is disabled") }
            log(LogLevel.WARNING, "device", "Bluetooth is disabled; use Android system UI")
            return@runAction
        }
        val devices = bluetooth.pairedDevices()
        val last = registrations.lastPrinterId()
        if (last != null && devices.none { it.device.address == last }) registrations.removePrinter(last)
        val selected = last?.takeIf { id -> devices.any { it.device.address == id } }
            ?: mutableState.value.selectedPeerId?.takeIf { id -> devices.any { it.device.address == id } }
            ?: devices.firstOrNull()?.device?.address
        mutableState.update { current ->
            val changed = selected != current.selectedPeerId
            val printer = selected?.let { id -> devices.firstOrNull { it.device.address == id } }
            current.copy(
                printers = devices,
                selectedPeerId = selected,
                identification = printer?.let { PrinterIdentificationResult.fromEvidence(it.name, it.cachedServiceUuids, false, null, registrations.confirmedModel(it.device.address)) },
                sdpUuids = if (changed) null else current.sdpUuids,
                sdpNote = if (changed) null else current.sdpNote,
                oppConnected = if (changed) null else current.oppConnected,
                sppConnected = if (changed) null else current.sppConnected,
                sequentialResult = if (changed) null else current.sequentialResult,
                obexResult = if (changed) null else current.obexResult,
                deviceInfo = if (changed) null else current.deviceInfo,
            )
        }
        log(LogLevel.INFO, "device", "Loaded ${devices.size} paired device(s)")
        val savedId = registrations.lastPrinterId()
        val saved = devices.firstOrNull { it.device.address == savedId }
        if (saved != null && activeOpp == null && activeSpp == null) connectSavedPrinter(saved)
    }

    private suspend fun connectSavedPrinter(printer: PairedPrinter) {
        mutableState.update { it.copy(activeConnectionStatus = "Connecting to saved verified printer") }
        var opp: BluetoothSocketConnection? = null
        var spp: BluetoothSocketConnection? = null
        try {
            opp = bluetooth.connect(printer, RfcommService.OPP)
            spp = bluetooth.connect(printer, RfcommService.SPP)
            activeOpp = opp
            activeSpp = spp
            registrations.setLastPrinterId(printer.device.address)
            mutableState.update { it.copy(activeConnectionStatus = "Connected on OPP and SPP; no protocol command sent") }
        } catch (cancelled: CancellationException) {
            runCatching { spp?.close() }
            runCatching { opp?.close() }
            activeOpp = null
            activeSpp = null
            throw cancelled
        } catch (failure: Throwable) {
            runCatching { spp?.close() }
            runCatching { opp?.close() }
            activeOpp = null
            activeSpp = null
            mutableState.update { it.copy(activeConnectionStatus = "Connection failed; select another paired printer") }
            log(LogLevel.WARNING, "auto-connect", "Saved printer connection failed; no automatic retries", error = failure.javaClass.simpleName)
        }
    }

    private fun closeActiveConnections() {
        runCatching { activeSpp?.close() }
        runCatching { activeOpp?.close() }
        activeSpp = null
        activeOpp = null
        mutableState.update { it.copy(activeConnectionStatus = "Disconnected") }
    }

    fun searchNewDevices() = runAction("Bluetooth search") {
        mutableState.update { it.copy(searching = true, discoveredDevices = emptyList()) }
        try {
            val results = bluetooth.discover()
            mutableState.update { it.copy(discoveredDevices = results) }
            log(LogLevel.INFO, "discovery", "Found ${results.size} nearby device(s); pairing required before diagnostics")
        } finally {
            mutableState.update { it.copy(searching = false) }
        }
    }

    fun selectPrinter(peerId: String) {
        if (mutableState.value.selectedPeerId != peerId) closeActiveConnections()
        mutableState.update { current ->
            val printer = current.printers.firstOrNull { it.device.address == peerId }
            current.copy(selectedPeerId = peerId, sdpUuids = null, sdpNote = null, oppConnected = null, sppConnected = null, sequentialResult = null, obexResult = null, deviceInfo = null,
                identification = printer?.let { PrinterIdentificationResult.fromEvidence(it.name, it.cachedServiceUuids, false, null, registrations.confirmedModel(peerId)) })
        }
    }

    fun querySdp() = withSelected("SDP") { printer ->
        val started = System.currentTimeMillis()
        val result = bluetooth.querySdp(printer)
        mutableState.update { current ->
            val uuids = result.uuids.mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
            current.copy(sdpUuids = result.uuids, sdpNote = if (result.isStaleOrTimedOut) "SDP timeout; cached UUIDs shown if available" else "Fresh ACTION_UUID result", identification = PrinterIdentificationResult.fromEvidence(current.selectedPrinter?.name, uuids, false, null, registrations.confirmedModel(current.selectedPeerId.orEmpty())))
        }
        log(if (result.isStaleOrTimedOut) LogLevel.WARNING else LogLevel.SUCCESS, "SDP", "UUID query returned ${result.uuids.size} UUID(s)", duration = System.currentTimeMillis() - started, validation = if (result.isStaleOrTimedOut) "UNKNOWN" else "HARDWARE_VERIFIED")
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
        log(LogLevel.SUCCESS, "OBEX", "CONNECT/DISCONNECT succeeded; negotiated max=${result.negotiatedMaxPacketSize}", duration = System.currentTimeMillis() - started, validation = "HARDWARE_VERIFIED")
    }

    /** Called only by the positive action in the explicit user confirmation dialog. */
    fun requestDeviceInfoOnce() = withSelected("SPP device-info") { printer ->
        val started = System.currentTimeMillis()
        val tx = SppDeviceInfoProtocol.deviceInfoRequest()
        log(LogLevel.INFO, "SPP", "Starting one user-approved device-info query")
        try {
            val result = runner.readDeviceInfo(printer.device.address, RfcommService.SPP.uuid.toString())
            val masked = SppDeviceInfoProtocol.maskMac(result.rawResponse)
            val serviceIds = mutableState.value.sdpUuids.orEmpty().mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
            val allExchanges = mutableState.value.sequentialResult?.let { it.oppConnected && it.sppConnected } == true && mutableState.value.obexResult?.let { it.connectResponseCode == 0xA0 && it.disconnectResponseCode == 0xA0 } == true
            val identification = PrinterIdentificationResult.fromEvidence(printer.name, serviceIds, allExchanges, result.rawResponse, registrations.confirmedModel(printer.device.address))
            mutableState.update { it.copy(deviceInfo = result.deviceInfo.copy(maskedMac = "**:**:**:**:**:**", validationLevel = ValidationLevel.HARDWARE_VERIFIED), identification = identification) }
            if (identification.compatibility == CompatibilityState.PROTOCOL_VERIFIED) registrations.setLastPrinterId(printer.device.address)
            log(LogLevel.SUCCESS, "SPP", "Complete device-info response parsed; battery kept as raw value", tx = tx.hex(), rx = masked.hex(), duration = System.currentTimeMillis() - started, validation = "HARDWARE_VERIFIED")
        } catch (failure: IncompleteSppResponseException) {
            log(LogLevel.WARNING, "SPP", failure.message ?: "Incomplete response; not parsed", tx = tx.hex(), rx = SppDeviceInfoProtocol.maskMac(failure.rawResponse).hexOrNull(), duration = System.currentTimeMillis() - started, error = "Incomplete response; no retry sent", validation = "HARDWARE_VERIFIED")
            throw failure
        }
    }

    fun onBackground() {
        isForeground = false
        stopDiagnostic()
    }

    fun stopDiagnostic() {
        allowAutoReconnect = false
        imageGeneration += 1
        val active = actionJob
        active?.cancel()
        imageJob?.cancel()
        closeActiveConnections()
        if (active != null) log(LogLevel.INFO, "session", "Diagnostic stopped; active socket closure requested")
    }

    fun prepareImage(uri: Uri) {
        imageGeneration += 1
        val generation = imageGeneration
        imageJob?.cancel()
        val oldState = mutableState.value
        val previous = oldState.preparedImage?.file
        mutableState.update { it.copy(preparedImage = null, imagePreview = null, imagePreparationMessage = "Preparing image…") }
        previous?.delete()
        imageJob = viewModelScope.launch {
            var prepared: PreparedImage? = null
            try {
                val job = currentCoroutineContext()[Job]
                prepared = withContext(Dispatchers.IO) {
                    ImagePreparation(getApplication<Application>().contentResolver, getApplication<Application>().cacheDir)
                        .prepare(uri) { !job!!.isActive }
                }
                currentCoroutineContext().ensureActive()
                if (generation != imageGeneration) { prepared.file.delete(); return@launch }
                val preview = withContext(Dispatchers.IO) {
                    ImagePreparation(getApplication<Application>().contentResolver, getApplication<Application>().cacheDir).createPreview(prepared.file)
                } ?: throw IOException("Image preview could not be decoded")
                currentCoroutineContext().ensureActive()
                if (generation != imageGeneration) { prepared.file.delete(); preview.recycle(); return@launch }
                mutableState.update { it.copy(preparedImage = prepared, imagePreview = preview, imagePreparationMessage = null) }
            } catch (cancelled: CancellationException) {
                prepared?.file?.delete()
                throw cancelled
            } catch (failure: Throwable) {
                prepared?.file?.delete()
                if (generation == imageGeneration) mutableState.update { it.copy(preparedImage = null, imagePreview = null, imagePreparationMessage = failure.message ?: "Image preparation failed") }
            }
        }
    }

    fun clearPreparedImage() {
        imageGeneration += 1
        imageJob?.cancel()
        mutableState.value.preparedImage?.file?.delete()
        mutableState.update { it.copy(preparedImage = null, imagePreview = null, imagePreparationMessage = null) }
    }

    override fun onCleared() {
        imageGeneration += 1
        actionJob?.cancel()
        imageJob?.cancel()
        closeActiveConnections()
        mutableState.value.preparedImage?.file?.delete()
        super.onCleared()
    }

    fun clearLogs() { mutableLogs.value = emptyList() }
    fun confirmSelectedPd221() {
        val printer = mutableState.value.selectedPrinter ?: return
        registrations.setConfirmedModel(printer.device.address, "PD221")
        val ids = mutableState.value.sdpUuids.orEmpty().mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
        val verified = mutableState.value.sequentialResult?.let { it.oppConnected && it.sppConnected } == true && mutableState.value.obexResult?.let { it.connectResponseCode == 0xA0 && it.disconnectResponseCode == 0xA0 } == true
        mutableState.update { it.copy(identification = PrinterIdentificationResult.fromEvidence(printer.name, ids, verified, null, userConfirmedModel = "PD221")) }
    }
    fun forgetPrinters() { allowAutoReconnect = false; closeActiveConnections(); registrations.clear(); mutableState.update { it.copy(identification = null) } }
    fun exportJson(): String = DiagnosticExporter.toJson(mutableState.value, mutableLogs.value)
    fun exportText(): String = DiagnosticExporter.toText(mutableState.value, mutableLogs.value)

    private fun withSelected(action: String, block: suspend (PairedPrinter) -> Unit) = runAction(action) {
        val printer = mutableState.value.selectedPrinter ?: error("Select a paired device first")
        val resumeAutoSession = activeOpp != null || activeSpp != null
        closeActiveConnections()
        try {
            block(printer)
        } finally {
            if (resumeAutoSession && isForeground && allowAutoReconnect && printer.device.address == registrations.lastPrinterId()) connectSavedPrinter(printer)
        }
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
                mutableState.update { it.copy(searching = false) }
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
