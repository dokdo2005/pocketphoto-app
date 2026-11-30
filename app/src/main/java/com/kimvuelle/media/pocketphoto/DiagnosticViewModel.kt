package com.kimvuelle.media.pocketphoto

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.content.ContextCompat
import com.kimvuelle.media.pocketphoto.bluetooth.AndroidBluetoothDiagnostics
import com.kimvuelle.media.pocketphoto.bluetooth.BluetoothDiagnosticException
import com.kimvuelle.media.pocketphoto.bluetooth.BluetoothSocketConnection
import com.kimvuelle.media.pocketphoto.bluetooth.PairedPrinter
import com.kimvuelle.media.pocketphoto.bluetooth.RfcommService
import com.kimvuelle.media.pocketphoto.protocol.DiagnosticRunner
import com.kimvuelle.media.pocketphoto.protocol.DiagnosticPrivacy
import com.kimvuelle.media.pocketphoto.protocol.IncompleteSppResponseException
import com.kimvuelle.media.pocketphoto.protocol.ObexDiagnosticResult
import com.kimvuelle.media.pocketphoto.protocol.SppDeviceInfo
import com.kimvuelle.media.pocketphoto.protocol.SppDeviceInfoProtocol
import com.kimvuelle.media.pocketphoto.protocol.NdefRecordData
import com.kimvuelle.media.pocketphoto.protocol.PocketPhotoNfcParser
import com.kimvuelle.media.pocketphoto.protocol.NfcPrinterConnectionCoordinator
import com.kimvuelle.media.pocketphoto.protocol.NfcPrinterAction
import com.kimvuelle.media.pocketphoto.protocol.SequentialConnectionResult
import com.kimvuelle.media.pocketphoto.protocol.ValidationLevel
import com.kimvuelle.media.pocketphoto.protocol.ObexPutSession
import com.kimvuelle.media.pocketphoto.protocol.PrintApprovalSnapshot
import com.kimvuelle.media.pocketphoto.protocol.PrintJob
import com.kimvuelle.media.pocketphoto.protocol.PrintJobState
import com.kimvuelle.media.pocketphoto.protocol.PrintSessionManager
import com.kimvuelle.media.pocketphoto.protocol.PrintResult
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.io.IOException
import java.io.File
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
import kotlinx.coroutines.delay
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
    val selectedPrinterCustomName: String? = null,
    val discoveryStatus: String = "",
    val registrationComplete: Boolean = false,
    val autoConnectAttempted: Boolean = false,
    val candidatePeerIds: Set<String> = emptySet(),
    val verifiedPeerIds: Set<String> = emptySet(),
    val selectedPeerId: String? = null,
    val busyAction: String? = null,
    val sdpUuids: List<String>? = null,
    val sdpNote: String? = null,
    val oppConnected: Boolean? = null,
    val sppConnected: Boolean? = null,
    val sequentialResult: SequentialConnectionResult? = null,
    val obexResult: ObexDiagnosticResult? = null,
    val deviceInfo: SppDeviceInfo? = null,
    val cachedDeviceInfo: SppDeviceInfo? = null,
    val deviceInfoObservedAt: Long? = null,
    val deviceInfoIsCurrent: Boolean = false,
    val deviceInfoPeerId: String? = null,
    val registrations: List<PrinterRegistration> = emptyList(),
    val nfcStatus: String = "Checking NFC support…",
    val nfcSupported: Boolean = false,
    val nfcSystemEnabled: Boolean = false,
    val nfcReaderActive: Boolean = false,
    val nfcPairingRequired: Boolean = false,
    val identification: PrinterIdentificationResult? = null,
    val preparedImage: PreparedImage? = null,
    val imagePreview: Bitmap? = null,
    val imagePreparationMessage: String? = null,
    val photoEditState: PhotoEditState = PhotoEditState(),
    val renderedPhotoEditState: PhotoEditState = PhotoEditState(),
    val isRenderingEdit: Boolean = false,
    val printJob: PrintJob = PrintJob(),
    val printProgressBytes: Long = 0,
    val printTotalBytes: Long = 0,
    val printMessage: String? = null,
    val printResult: PrintResult? = null,
) {
    val selectedPrinter: PairedPrinter? get() = printers.firstOrNull { it.device.address == selectedPeerId }
    val selectedPrinterProfile: PrinterProfile? get() = PrinterProfileRegistry.profileForRegistration(registrations.firstOrNull { it.deviceId == selectedPeerId })
    val selectedPrintMedia: PrintMediaProfile? get() = selectedPrinterProfile?.printMedia
}

class DiagnosticViewModel(application: Application) : AndroidViewModel(application) {
    private val bluetooth = AndroidBluetoothDiagnostics(application)
    private val runner = DiagnosticRunner(bluetooth)
    private val registrations = PrinterRegistrationStore(application)
    private val printSessions = PrintSessionManager()
    private val mutableState = MutableStateFlow(DiagnosticUiState(bluetoothSupported = bluetooth.isSupported()))
    val state: StateFlow<DiagnosticUiState> = mutableState.asStateFlow()
    private val mutableLogs = MutableStateFlow<List<DiagnosticLog>>(emptyList())
    val logs: StateFlow<List<DiagnosticLog>> = mutableLogs.asStateFlow()
    private var actionJob: Job? = null
    private var imageJob: Job? = null
    private var basePreparedImage: PreparedImage? = null
    private var imageGeneration = 0L
    private var isForeground = false
    private var allowAutoReconnect = true
    private val automaticSdpAttempts = mutableSetOf<String>()
    private var activeOpp: BluetoothSocketConnection? = null
    private var activeSpp: BluetoothSocketConnection? = null
    private var pendingNfcAddress: String? = null
    private var lastNfcAddress: String? = null
    private var lastNfcReadAt: Long = 0

    fun setNfcReaderStatus(readerActive: Boolean, supported: Boolean, systemEnabled: Boolean) {
        mutableState.update { it.copy(
            nfcSupported = supported,
            nfcSystemEnabled = systemEnabled,
            nfcReaderActive = readerActive,
            nfcStatus = when {
                !supported -> "NFC is not supported; Bluetooth remains available"
                !systemEnabled -> "NFC is disabled in Android settings; Bluetooth remains available"
                readerActive -> "NFC reader ready; waiting for a printer tag"
                else -> "NFC reader is paused; Bluetooth remains available"
            },
        ) }
        if (readerActive) log(LogLevel.INFO, "NFC", "NFC_READER_ENABLED", validation = ValidationLevel.HARDWARE_VERIFIED.name)
    }

    fun onNfcTagDetected() {
        mutableState.update { it.copy(nfcStatus = "NFC tag detected; reading tag data") }
        log(LogLevel.INFO, "NFC", "NFC_TAG_DETECTED", validation = ValidationLevel.HARDWARE_VERIFIED.name)
    }

    fun onNfcReadFailure() {
        mutableState.update { it.copy(nfcStatus = "Could not read this NFC tag; no connection was attempted") }
        log(LogLevel.WARNING, "NFC", "NFC_READ_FAILED", validation = ValidationLevel.HARDWARE_VERIFIED.name)
    }

    fun onNfcRecordsRead(records: List<NdefRecordData>) {
        val hardwareValidation = ValidationLevel.HARDWARE_VERIFIED.name
        log(LogLevel.SUCCESS, "NFC", "NFC_NDEF_READ_SUCCEEDED recordCount=${records.size}", validation = hardwareValidation)
        val identity = PocketPhotoNfcParser.parse(records).getOrElse {
            pendingNfcAddress = null
            mutableState.update { state -> state.copy(nfcStatus = "This is not a recognized Pocket Photo tag", nfcPairingRequired = false) }
            log(LogLevel.WARNING, "NFC", "NFC_INVALID_TAG reason=${it.message ?: "invalid NDEF"}")
            return
        }
        log(LogLevel.SUCCESS, "NFC", "NFC_POCKET_PHOTO_TAG_MATCHED", validation = hardwareValidation)
        val address = identity.bluetoothAddress
        if (!BluetoothAdapter.checkBluetoothAddress(address)) {
            pendingNfcAddress = null
            mutableState.update { it.copy(nfcStatus = "Tag contained an invalid Bluetooth address", nfcPairingRequired = false) }
            log(LogLevel.WARNING, "NFC", "NFC_INVALID_TAG invalid address format")
            return
        }
        val now = System.currentTimeMillis()
        if (address == lastNfcAddress && now - lastNfcReadAt < NFC_DUPLICATE_WINDOW_MS) {
            mutableState.update { it.copy(nfcStatus = "Repeated NFC scan ignored") }
            log(LogLevel.INFO, "NFC", "NFC_DUPLICATE_IGNORED", validation = hardwareValidation)
            return
        }
        if (mutableState.value.busyAction != null || mutableState.value.printJob.state in setOf(PrintJobState.CONNECTING, PrintJobState.OPENING_OBEX_SESSION, PrintJobState.TRANSFERRING)) {
            mutableState.update { it.copy(nfcStatus = "Printer is busy; NFC target was not selected") }
            log(LogLevel.WARNING, "NFC", "NFC_PRINTER_SELECTION_BLOCKED reason=printer operation active")
            return
        }
        lastNfcAddress = address
        lastNfcReadAt = now
        log(LogLevel.SUCCESS, "NFC", "NFC_ADDRESS_PARSED", validation = hardwareValidation)
        val record = registrations.registration(address)
        val action = NfcPrinterConnectionCoordinator.decide(
            address = address,
            pairedAddresses = mutableState.value.printers.map { it.device.address }.toSet(),
            verifiedAddresses = registrations.registrations().filter { it.compatibility == CompatibilityState.PROTOCOL_VERIFIED }.map { it.deviceId }.toSet(),
            selectedAddress = mutableState.value.selectedPeerId,
            bothSocketsConnected = activeOpp?.isConnected == true && activeSpp?.isConnected == true,
        )
        if (action == NfcPrinterAction.PAIR_REQUIRED) {
            pendingNfcAddress = address
            mutableState.update { it.copy(nfcStatus = "Pocket Photo tag recognized; matching printer is not paired. Pairing requires Android system confirmation.", nfcPairingRequired = true) }
            log(LogLevel.INFO, "NFC", "NFC_PAIRING_REQUIRED")
            return
        }
        pendingNfcAddress = null
        if (action == NfcPrinterAction.SELECT_FOR_REGISTRATION || record?.compatibility != CompatibilityState.PROTOCOL_VERIFIED) {
            selectPrinter(address)
            mutableState.update { it.copy(nfcStatus = "Paired printer matched; run the user-approved compatibility registration checks") }
            log(LogLevel.INFO, "NFC", "NFC_PRINTER_SELECTED; registration is not protocol verification")
            return
        }
        val alreadyConnected = action == NfcPrinterAction.ALREADY_CONNECTED
        if (address != mutableState.value.selectedPeerId) selectPrinter(address)
        log(LogLevel.SUCCESS, "NFC", "NFC_REGISTERED_PRINTER_MATCHED", validation = hardwareValidation)
        if (alreadyConnected) {
            mutableState.update { it.copy(nfcStatus = "Registered printer matched and already connected") }
            log(LogLevel.INFO, "NFC", "NFC_DUPLICATE_IGNORED already connected", validation = hardwareValidation)
        } else {
            mutableState.update { it.copy(nfcStatus = "Registered verified printer matched; connecting over Bluetooth") }
            log(LogLevel.INFO, "NFC", "NFC_CONNECTION_REQUESTED", validation = hardwareValidation)
            connectSelectedPrinter()
        }
    }

    fun pairNfcPrinter() {
        val address = pendingNfcAddress ?: return
        if (mutableState.value.busyAction != null) return
        if (ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            mutableState.update { it.copy(nfcStatus = "Grant Nearby devices permission before starting Bluetooth pairing") }
            return
        }
        runAction("Pair NFC printer") {
            val adapter = (getApplication<Application>().getSystemService(Application.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                ?: error("Bluetooth is not supported")
            val device = adapter.getRemoteDevice(address)
            if (device.bondState == android.bluetooth.BluetoothDevice.BOND_BONDED) {
                pendingNfcAddress = null
                mutableState.update { it.copy(nfcStatus = "Android pairing is already complete; refresh paired printers", nfcPairingRequired = false) }
                log(LogLevel.INFO, "NFC", "NFC_PAIRING_ALREADY_BONDED")
                return@runAction
            }
            if (device.bondState == android.bluetooth.BluetoothDevice.BOND_BONDING) {
                mutableState.update { it.copy(nfcStatus = "Android system pairing is already in progress", nfcPairingRequired = false) }
                log(LogLevel.INFO, "NFC", "NFC_PAIRING_REQUIRED Android pairing already in progress")
                return@runAction
            }
            val started = device.createBond()
            mutableState.update { it.copy(nfcStatus = if (started) "Android pairing started; approve the system pairing prompt" else "Android pairing did not start", nfcPairingRequired = false) }
            log(if (started) LogLevel.INFO else LogLevel.WARNING, "NFC", if (started) "NFC_PAIRING_REQUIRED Android system approval pending" else "NFC_PAIRING_FAILED")
        }
    }

    fun setPermissionState(granted: Boolean) {
        if (!shouldReconcilePrinterLifecycle(isForeground, mutableState.value.permissionGranted, granted)) return
        isForeground = true
        allowAutoReconnect = granted
        mutableState.update { it.copy(permissionGranted = granted, permissionMessage = if (granted) null else "Nearby devices permission is required") }
        if (granted) refreshPairedDevices() else {
            actionJob?.cancel()
            closeActiveConnections()
        }
    }

    fun refreshPairedDevices() = runAction("Refresh") {
        log(LogLevel.INFO, "discovery", "AUTO_DISCOVERY_STARTED")
        val enabled = bluetooth.isEnabled()
        mutableState.update { it.copy(bluetoothEnabled = enabled) }
        if (!enabled) {
            closeActiveConnections()
            mutableState.update { it.copy(activeConnectionStatus = "Bluetooth is disabled") }
            log(LogLevel.WARNING, "device", "Bluetooth is disabled; use Android system UI")
            return@runAction
        }
        val devices = bluetooth.pairedDevices()
        if (activeOpp?.isConnected == false || activeSpp?.isConnected == false) {
            log(LogLevel.WARNING, "connection", "AUTO_CONNECT_FAILED reason=socket disconnected")
            closeActiveConnections()
        }
        val pairedIds = devices.map { it.device.address }.toSet()
        registrations.knownDeviceIds().filterNot { it in pairedIds }.forEach { id ->
            val oldCompatibility = registrations.registration(id)?.compatibility ?: CompatibilityState.UNKNOWN
            registrations.removePrinter(id)
            log(LogLevel.INFO, "registration", "VERIFICATION_STATE_CHANGED $oldCompatibility → UNKNOWN reason=paired device was removed")
        }
        val last = registrations.lastPrinterId()
        log(LogLevel.INFO, "discovery", "PAIRED_DEVICES_LOADED count=${devices.size}")

        // Restore persistent evidence before deciding whether the selected device changed.
        val restored = devices.associate { printer ->
            val record = registrations.registration(printer.device.address)
            val uuids = printer.cachedServiceUuids.ifEmpty { record?.serviceUuids.orEmpty().mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet() }
            if (uuids.isNotEmpty()) log(LogLevel.INFO, "discovery", "SDP_CACHE_HIT")
            if (record?.compatibility == CompatibilityState.PROTOCOL_VERIFIED) log(LogLevel.INFO, "registration", "PRINTER_REGISTRATION_RESTORED protocol evidence available")
            val observed = PrinterIdentificationResult.fromEvidence(printer.name, uuids, false, null, record?.confirmedModel ?: registrations.confirmedModel(printer.device.address))
            val identification = mergeVerificationState(printer.device.address, printer.device.address, record?.restoredIdentification(), observed) ?: observed
            printer.device.address to (uuids to identification)
        }.toMutableMap()
        var verifiedIds = restored.filterValues { it.second.compatibility == CompatibilityState.PROTOCOL_VERIFIED }.keys.toList()
        var candidateIds = restored.filterValues { it.second.compatibility == CompatibilityState.SERVICE_MATCHED || it.second.compatibility == CompatibilityState.CANDIDATE }.keys.toList()

        // Query only plausible/partial candidates with no complete cached service set. Never send SPP here.
        val sdpEligible = devices.filter { printer ->
            val (uuids, identification) = restored.getValue(printer.device.address)
                identification.compatibility != CompatibilityState.PROTOCOL_VERIFIED && printer.device.address !in automaticSdpAttempts &&
                registrations.canAutomaticallyQuerySdp(printer.device.address) &&
                !(PrinterProfileRegistry.PD221.capabilities.oppUuid in uuids && PrinterProfileRegistry.PD221.capabilities.sppUuid in uuids) &&
                (printer.isPd221Candidate || printer.name.contains("pocket", true) || printer.name.contains("photo", true) ||
                    printer.name.contains("printer", true) || printer.deviceClass?.let { (it and 0x1f00) == 0x0600 } == true ||
                    uuids.contains(PrinterProfileRegistry.PD221.capabilities.oppUuid) || uuids.contains(PrinterProfileRegistry.PD221.capabilities.sppUuid))
        }.let { eligible ->
            if (eligible.isNotEmpty() || verifiedIds.isNotEmpty() || candidateIds.isNotEmpty()) eligible.take(MAX_AUTOMATIC_SDP_QUERIES)
            else devices.filter { printer ->
                printer.device.address !in automaticSdpAttempts && registrations.canAutomaticallyQuerySdp(printer.device.address) &&
                    restored.getValue(printer.device.address).first.isEmpty()
            }.take(1)
        }
        for (printer in sdpEligible) {
            automaticSdpAttempts += printer.device.address
            registrations.markAutomaticSdpAttempt(printer.device.address)
            try {
                log(LogLevel.INFO, "discovery", "SDP_QUERY_STARTED for plausible paired candidate")
                val result = bluetooth.querySdp(printer, AUTOMATIC_SDP_TIMEOUT_MS)
                val uuids = result.uuids.mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
                val identification = PrinterIdentificationResult.fromEvidence(printer.name, uuids, false, null, registrations.confirmedModel(printer.device.address))
                restored[printer.device.address] = uuids to identification
                if (identification.compatibility == CompatibilityState.SERVICE_MATCHED) candidateIds = (candidateIds + printer.device.address).distinct()
                log(if (result.isStaleOrTimedOut) LogLevel.WARNING else LogLevel.INFO, "discovery", "SDP_QUERY_COMPLETED uuidCount=${uuids.size} stale=${result.isStaleOrTimedOut}")
            } catch (failure: Throwable) {
                if (failure is CancellationException) throw failure
                log(LogLevel.WARNING, "discovery", "SDP lookup unavailable; candidate remains unconfirmed", error = failure.javaClass.simpleName)
            }
        }
        verifiedIds = devices.map { it.device.address }.filter { id -> restored[id]?.second?.compatibility == CompatibilityState.PROTOCOL_VERIFIED }
        candidateIds = devices.map { it.device.address }.filter { id ->
            val c = restored[id]?.second?.compatibility
            c == CompatibilityState.SERVICE_MATCHED || c == CompatibilityState.CANDIDATE
        }.toMutableList().apply {
            // v0.2.0-alpha.1 stored only last ID/model. Keep it as an unverified registration candidate,
            // never as verified evidence, so the user can complete the new checks after updating.
            if (last != null && devices.any { it.device.address == last } && last !in verifiedIds && last !in this) add(last)
        }
        val selected = choosePrinterId(verifiedIds, candidateIds, last, mutableState.value.selectedPeerId)
        val oldSelectedPeerId = mutableState.value.selectedPeerId
        val oldIdentification = mutableState.value.identification
        mutableState.update { current ->
            val changed = selected != current.selectedPeerId
            val printer = selected?.let { id -> devices.firstOrNull { it.device.address == id } }
            val evidence = printer?.let { restored[it.device.address] }
            val mergedIdentification = mergeVerificationState(current.selectedPeerId, selected, current.identification, evidence?.second)
            current.copy(
                printers = devices,
                selectedPeerId = selected,
                selectedPrinterCustomName = printer?.let { registrations.customName(it.device.address) },
                identification = mergedIdentification,
                discoveryStatus = when {
                    selected == null && devices.isEmpty() -> "No paired printer found; pair a printer in Android Bluetooth settings"
                    selected == null && verifiedIds.size > 1 -> "Several verified printers found; choose one"
                    selected == null && candidateIds.size > 1 -> "Several compatible candidates found; choose a device to register"
                    selected != null && evidence?.second?.compatibility == CompatibilityState.PROTOCOL_VERIFIED -> "Verified printer restored"
                    selected != null -> "Candidate found; registration and compatibility check required"
                    else -> "No compatible printer candidate found"
                },
                registrationComplete = evidence?.second?.compatibility == CompatibilityState.PROTOCOL_VERIFIED,
                candidatePeerIds = candidateIds.toSet(),
                verifiedPeerIds = verifiedIds.toSet(),
                sdpUuids = if (changed) null else current.sdpUuids,
                sdpNote = if (changed) null else current.sdpNote,
                oppConnected = if (changed) null else current.oppConnected,
                sppConnected = if (changed) null else current.sppConnected,
                sequentialResult = if (changed) null else current.sequentialResult,
                obexResult = if (changed) null else current.obexResult,
                deviceInfo = if (changed) null else current.deviceInfo,
                cachedDeviceInfo = printer?.let { registrations.registration(it.device.address) }?.let { record ->
                    record.evidenceHex?.hexToBytesOrNull()?.let { runCatching { SppDeviceInfoProtocol.parseDeviceInfo(it) }.getOrNull() }
                },
                deviceInfoObservedAt = printer?.let { registrations.registration(it.device.address)?.validatedAt },
                deviceInfoIsCurrent = false,
                registrations = registrations.registrations(),
            )
        }
        if (oldSelectedPeerId != mutableState.value.selectedPeerId && basePreparedImage != null) {
            mutableState.value.photoEditState.let(::updatePhotoEditState)
        }
        val newIdentification = mutableState.value.identification
        if (oldIdentification?.compatibility != newIdentification?.compatibility) {
            log(LogLevel.INFO, "discovery", "VERIFICATION_STATE_CHANGED ${oldIdentification?.compatibility ?: CompatibilityState.UNKNOWN} → ${newIdentification?.compatibility ?: CompatibilityState.UNKNOWN} reason=paired-device evidence restore")
        }
        restored[selected]?.first?.takeIf { selected != null }?.let { uuids -> mutableState.update { it.copy(sdpUuids = uuids.map(java.util.UUID::toString)) } }
        if (candidateIds.isNotEmpty()) log(LogLevel.INFO, "discovery", "PRINTER_CANDIDATE_FOUND count=${candidateIds.size}")
        if (devices.size > verifiedIds.size + candidateIds.size) log(LogLevel.INFO, "discovery", "CANDIDATE_FILTERED count=${devices.size - verifiedIds.size - candidateIds.size} reason=no sufficient service/model evidence")
        log(LogLevel.INFO, "discovery", "AUTO_SELECTION_COMPLETED verified=${verifiedIds.size} candidates=${candidateIds.size} selected=${selected != null}")
        val saved = selected?.takeIf { it in verifiedIds }?.let { id -> devices.firstOrNull { it.device.address == id } }
        if (saved != null && shouldAutoConnectRegisteredPrinter(
                restored.getValue(saved.device.address).second.compatibility,
                mutableState.value.permissionGranted,
                isForeground && allowAutoReconnect,
                activeOpp != null || activeSpp != null,
            )) {
            mutableState.update { it.copy(autoConnectAttempted = true) }
            log(LogLevel.INFO, "auto-connect", "AUTO_CONNECT_STARTED reason=verified registered printer")
            connectSavedPrinter(saved)
        } else {
            val reason = when {
                selected == null -> "no unambiguous verified printer"
                restored[selected]?.second?.compatibility != CompatibilityState.PROTOCOL_VERIFIED -> "candidate requires user-approved registration"
                activeOpp != null || activeSpp != null -> "connection already active"
                !allowAutoReconnect -> "lifecycle policy disabled auto-connect"
                else -> "permission or foreground unavailable"
            }
            log(LogLevel.INFO, "auto-connect", "AUTO_CONNECT_SKIPPED reason=$reason")
        }
    }

    private suspend fun connectSavedPrinter(printer: PairedPrinter) {
        mutableState.update { it.copy(activeConnectionStatus = "Connecting to saved verified printer", autoConnectAttempted = true) }
        var opp: BluetoothSocketConnection? = null
        var spp: BluetoothSocketConnection? = null
        try {
            opp = bluetooth.connect(printer, RfcommService.OPP)
            spp = bluetooth.connect(printer, RfcommService.SPP)
            activeOpp = opp
            activeSpp = spp
            registrations.setLastPrinterId(printer.device.address)
            registrations.recordConnected(printer.device.address)
            mutableState.update { it.copy(activeConnectionStatus = "Connected on OPP and SPP; no protocol command sent", registrations = registrations.registrations()) }
            log(LogLevel.SUCCESS, "auto-connect", "AUTO_CONNECT_SUCCEEDED; no print or state-changing command sent", validation = "HARDWARE_VERIFIED")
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
            log(LogLevel.WARNING, "auto-connect", "AUTO_CONNECT_FAILED; no automatic retries", error = failure.javaClass.simpleName)
            log(LogLevel.WARNING, "auto-connect", "Saved printer connection failed; no automatic retries", error = failure.javaClass.simpleName)
        }
    }

    private fun closeActiveConnections() {
        val wasConnected = activeSpp != null || activeOpp != null
        runCatching { activeSpp?.close() }
        runCatching { activeOpp?.close() }
        activeSpp = null
        activeOpp = null
        mutableState.update { it.copy(activeConnectionStatus = "Disconnected") }
        if (wasConnected) log(LogLevel.INFO, "connection", "CONNECTION_CLOSED; sockets released")
    }

    private fun retirePreview(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled) return
        viewModelScope.launch {
            delay(250)
            if (mutableState.value.imagePreview !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        }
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
        if (mutableState.value.busyAction != null) return
        val changed = mutableState.value.selectedPeerId != peerId
        if (changed) closeActiveConnections()
        mutableState.update { current ->
            val printer = current.printers.firstOrNull { it.device.address == peerId }
            current.copy(selectedPeerId = peerId, sdpUuids = null, sdpNote = null, oppConnected = null, sppConnected = null, sequentialResult = null, obexResult = null, deviceInfo = null,
                selectedPrinterCustomName = printer?.let { registrations.customName(peerId) },
                identification = printer?.let {
                    val saved = registrations.registration(peerId)
                    val observed = PrinterIdentificationResult.fromEvidence(it.name, it.cachedServiceUuids, false, null, saved?.confirmedModel ?: registrations.confirmedModel(peerId))
                    mergeVerificationState(peerId, peerId, saved?.restoredIdentification(), observed) ?: observed
                },
                registrationComplete = registrations.registration(peerId)?.compatibility == CompatibilityState.PROTOCOL_VERIFIED,
                cachedDeviceInfo = registrations.registration(peerId)?.evidenceHex
                    ?.let { raw -> runCatching { SppDeviceInfoProtocol.parseDeviceInfo(raw.chunked(2).map { it.toInt(16).toByte() }.toByteArray()) }.getOrNull() },
                deviceInfoPeerId = peerId,
                deviceInfoObservedAt = registrations.registration(peerId)?.validatedAt,
                deviceInfoIsCurrent = false,
                discoveryStatus = if (registrations.registration(peerId)?.compatibility == CompatibilityState.PROTOCOL_VERIFIED) "Verified printer selected" else "Compatibility registration needed")
        }
        if (changed) mutableState.value.photoEditState.let(::updatePhotoEditState)
    }

    fun querySdp() = withSelected("SDP") { printer ->
        val started = System.currentTimeMillis()
        log(LogLevel.INFO, "SDP", "SDP_QUERY_STARTED by user")
        val result = bluetooth.querySdp(printer)
        mutableState.update { current ->
            val uuids = result.uuids.mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
            val id = current.selectedPeerId
            val saved = id?.let(registrations::registration)
            val observed = if (saved?.compatibility == CompatibilityState.PROTOCOL_VERIFIED) saved.restoredIdentification()
                else PrinterIdentificationResult.fromEvidence(current.selectedPrinter?.name, uuids, false, null, saved?.confirmedModel ?: id?.let(registrations::confirmedModel))
            val identification = mergeVerificationState(id, current.selectedPeerId, current.identification, observed)
            current.copy(sdpUuids = result.uuids, sdpNote = if (result.isStaleOrTimedOut) "SDP timeout; cached UUIDs shown if available" else "Fresh ACTION_UUID result", identification = identification)
        }
        log(if (result.isStaleOrTimedOut) LogLevel.WARNING else LogLevel.INFO, "SDP", "SDP_QUERY_COMPLETED uuidCount=${result.uuids.size} stale=${result.isStaleOrTimedOut}")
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
        val previousCompatibility = mutableState.value.identification?.compatibility ?: CompatibilityState.UNKNOWN
        val tx = SppDeviceInfoProtocol.deviceInfoRequest()
        log(LogLevel.INFO, "SPP", "Starting one user-approved device-info query")
        try {
            val result = runner.readDeviceInfo(printer.device.address, RfcommService.SPP.uuid.toString())
            val masked = SppDeviceInfoProtocol.maskMac(result.rawResponse)
            val serviceIds = mutableState.value.sdpUuids.orEmpty().mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
            val allExchanges = mutableState.value.sequentialResult?.let { it.oppConnected && it.sppConnected } == true && mutableState.value.obexResult?.let { it.connectResponseCode == 0xA0 && it.disconnectResponseCode == 0xA0 } == true
            val observedServices = serviceIds + RfcommService.OPP.uuid + RfcommService.SPP.uuid
            val identification = PrinterIdentificationResult.fromEvidence(printer.name, observedServices, allExchanges, result.rawResponse, registrations.confirmedModel(printer.device.address))
            val observedAt = System.currentTimeMillis()
            mutableState.update { it.copy(deviceInfo = result.deviceInfo.copy(maskedMac = "**:**:**:**:**:**", validationLevel = ValidationLevel.HARDWARE_VERIFIED), cachedDeviceInfo = result.deviceInfo, deviceInfoObservedAt = observedAt, deviceInfoIsCurrent = true, deviceInfoPeerId = printer.device.address, identification = identification) }
            if (identification.compatibility == CompatibilityState.PROTOCOL_VERIFIED) {
                registrations.recordVerified(printer.device.address, printer.name, observedServices, result.rawResponse, registrations.confirmedModel(printer.device.address))
                registrations.setLastPrinterId(printer.device.address)
                mutableState.update { it.copy(registrations = registrations.registrations()) }
                mutableState.update { it.copy(registrationComplete = true, discoveryStatus = "Protocol verified and registration saved") }
                log(LogLevel.SUCCESS, "registration", "PRINTER_REGISTRATION_SAVED; verification evidence persisted", validation = "HARDWARE_VERIFIED")
                log(LogLevel.INFO, "registration", "VERIFICATION_STATE_CHANGED $previousCompatibility → PROTOCOL_VERIFIED reason=validated user-approved device-info response")
            }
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
        mutableState.update { it.copy(photoEditState = it.renderedPhotoEditState, isRenderingEdit = false) }
        closeActiveConnections()
        if (active != null) log(LogLevel.INFO, "session", "Diagnostic stopped; active socket closure requested")
    }

    fun prepareImage(uri: Uri) {
        if (mutableState.value.busyAction == "Print") return
        imageGeneration += 1
        val generation = imageGeneration
        imageJob?.cancel()
        val oldState = mutableState.value
        val previous = oldState.preparedImage?.file
        val oldBase = basePreparedImage?.file
        retirePreview(oldState.imagePreview)
        mutableState.update { it.copy(preparedImage = null, imagePreview = null, imagePreparationMessage = "Preparing image…", photoEditState = PhotoEditState(), renderedPhotoEditState = PhotoEditState(), isRenderingEdit = false) }
        previous?.takeIf { it != oldBase }?.delete()
        oldBase?.delete()
        basePreparedImage = null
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
                basePreparedImage = prepared
                val preview = withContext(Dispatchers.IO) {
                    ImagePreparation(getApplication<Application>().contentResolver, getApplication<Application>().cacheDir).createPreview(prepared.file)
                } ?: throw IOException("Image preview could not be decoded")
                currentCoroutineContext().ensureActive()
                if (generation != imageGeneration) { prepared.file.delete(); preview.recycle(); return@launch }
                mutableState.update { it.copy(preparedImage = prepared, imagePreview = preview, imagePreparationMessage = null, photoEditState = PhotoEditState(), renderedPhotoEditState = PhotoEditState()) }
                updatePhotoEditState(PhotoEditState())
            } catch (cancelled: CancellationException) {
                prepared?.file?.delete()
                if (basePreparedImage === prepared) basePreparedImage = null
                throw cancelled
            } catch (failure: Throwable) {
                prepared?.file?.delete()
                if (basePreparedImage === prepared) basePreparedImage = null
                if (generation == imageGeneration) mutableState.update { it.copy(preparedImage = null, imagePreview = null, photoEditState = PhotoEditState(), renderedPhotoEditState = PhotoEditState(), imagePreparationMessage = failure.message ?: "Image preparation failed") }
            }
        }
    }

    fun clearPreparedImage() {
        if (mutableState.value.busyAction == "Print") return
        imageGeneration += 1
        imageJob?.cancel()
        val current = mutableState.value.preparedImage?.file
        retirePreview(mutableState.value.imagePreview)
        basePreparedImage?.file?.delete()
        current?.takeIf { it != basePreparedImage?.file }?.delete()
        basePreparedImage = null
        mutableState.update { it.copy(preparedImage = null, imagePreview = null, imagePreparationMessage = null, photoEditState = PhotoEditState(), renderedPhotoEditState = PhotoEditState(), isRenderingEdit = false) }
    }

    fun updatePhotoEditState(editState: PhotoEditState) {
        if (mutableState.value.busyAction == "Print") return
        val base = basePreparedImage ?: return
        val normalized = editState.normalized()
        val profile = PrinterProfileRegistry.profileForRegistration(
            mutableState.value.selectedPeerId?.let(registrations::registration),
        )
        val media = profile?.printMedia
        imageGeneration += 1
        val generation = imageGeneration
        imageJob?.cancel()
        val previous = mutableState.value.preparedImage?.file
        mutableState.update { it.copy(photoEditState = normalized, isRenderingEdit = true, imagePreparationMessage = null) }
        imageJob = viewModelScope.launch {
            var generated: PreparedImage? = null
            try {
                delay(160)
                currentCoroutineContext().ensureActive()
                if (canReuseOriginalJpeg(
                        normalized,
                        base.route == ImageRoute.ORIGINAL_BASELINE_JPEG,
                        ImageValidation.exifOrientation(base.file),
                    )) {
                    val preview = withContext(Dispatchers.IO) {
                        ImagePreparation(getApplication<Application>().contentResolver, getApplication<Application>().cacheDir).createPreview(base.file)
                    } ?: throw IOException("Image preview could not be decoded")
                    if (generation != imageGeneration) { preview.recycle(); return@launch }
                    retirePreview(mutableState.value.imagePreview)
                    mutableState.update { it.copy(preparedImage = base.copy(printerProfileId = profile?.id, mediaProfileId = media?.id), imagePreview = preview, photoEditState = normalized, renderedPhotoEditState = normalized, isRenderingEdit = false, imagePreparationMessage = null) }
                    previous?.takeIf { it != base.file }?.delete()
                    return@launch
                }
                generated = withContext(Dispatchers.IO) {
                    val out = File.createTempFile("pocket-photo-edited-", ".jpg", getApplication<Application>().cacheDir)
                    try {
                        val (width, height) = PhotoImageRenderer.render(base.file, out, normalized, media)
                        currentCoroutineContext().ensureActive()
                        PreparedImage(out, "pocket-photo-edited.jpg", width, height, ImageRoute.CONVERTED_TO_JPEG, printerProfileId = profile?.id, mediaProfileId = media?.id)
                    } catch (failure: Throwable) { out.delete(); throw failure }
                }
                currentCoroutineContext().ensureActive()
                val preview = withContext(Dispatchers.IO) {
                    ImagePreparation(getApplication<Application>().contentResolver, getApplication<Application>().cacheDir).createPreview(generated.file)
                } ?: throw IOException("Edited preview could not be decoded")
                if (generation != imageGeneration) { generated.file.delete(); preview.recycle(); return@launch }
                retirePreview(mutableState.value.imagePreview)
                mutableState.update { it.copy(preparedImage = generated, imagePreview = preview, photoEditState = normalized, renderedPhotoEditState = normalized, isRenderingEdit = false, imagePreparationMessage = null) }
                previous?.takeIf { it != base.file && it != generated.file }?.delete()
            } catch (cancelled: CancellationException) {
                generated?.file?.delete()
                throw cancelled
            } catch (failure: Throwable) {
                generated?.file?.delete()
                if (generation == imageGeneration) mutableState.update { it.copy(photoEditState = it.renderedPhotoEditState, isRenderingEdit = false, imagePreparationMessage = failure.message ?: "Photo edit could not be rendered") }
            }
        }
    }

    /** Invoked only by the explicit confirmation dialog. Approval is one-shot and bound to this printer and JPEG digest. */
    fun approveAndPrint(modelConfirmed: Boolean, mediaConfirmed: Boolean, approvedPeerId: String, approvedImageIdentity: String, approvedImageLength: Long) = runAction("Print") {
        val frozenPrinter = mutableState.value.selectedPrinter ?: error("Select a registered printer")
        val frozenImage = mutableState.value.preparedImage ?: error("Prepare a JPEG first")
        require(frozenPrinter.device.address == approvedPeerId && frozenImage.file.canonicalPath == approvedImageIdentity &&
            frozenImage.file.length() == approvedImageLength) { "The printer or image changed after the approval dialog opened" }
        val record = registrations.registration(frozenPrinter.device.address) ?: error("Printer is not registered")
        require(record.compatibility == CompatibilityState.PROTOCOL_VERIFIED &&
            record.restoredIdentification().compatibility == CompatibilityState.PROTOCOL_VERIFIED &&
            record.profileId == PrinterProfileRegistry.PD221.id) { "A registered, protocol-verified PD221 profile is required" }
        require(record.confirmedModel.equals("PD221", true) && modelConfirmed) { "Confirm the target is a PD221" }
        val approvedProfile = PrinterProfileRegistry.profileForRegistration(record) ?: error("Printer media profile is not confirmed")
        require(frozenImage.matchesMediaProfile(approvedProfile)) { "Prepared JPEG belongs to another printer media profile; prepare it again" }
        val mediaProfileId = approvedProfile.printMedia?.id ?: error("Printer media profile is not available")
        require(mediaConfirmed) { "Confirm print media is loaded" }
        val digest = withContext(Dispatchers.IO) { sha256(frozenImage.file) }
        val snapshot = PrintApprovalSnapshot(
            peerId = frozenPrinter.device.address,
            profileId = record.profileId,
            mediaProfileId = mediaProfileId,
            imageIdentity = approvedImageIdentity,
            imageLength = approvedImageLength,
            imageSha256 = digest,
            modelConfirmed = modelConfirmed,
            mediaConfirmed = mediaConfirmed,
        )
        val jobId = java.util.UUID.randomUUID().toString()
        mutableState.update { it.copy(printJob = PrintJob(jobId, PrintJobState.PREPARING), printProgressBytes = 0, printTotalBytes = snapshot.imageLength, printResult = null) }
        val approval = printSessions.approve(snapshot)
        log(LogLevel.INFO, "print", "PRINT_JOB_CREATED job=$jobId")
        log(LogLevel.INFO, "print", "PRINT_JOB_APPROVAL_REQUIRED; target and image snapshot frozen")
        val currentPrinter = mutableState.value.selectedPrinter
        val currentImage = mutableState.value.preparedImage
        val currentRecord = currentPrinter?.let { registrations.registration(it.device.address) }
        require(currentPrinter?.device?.address == snapshot.peerId && currentRecord?.profileId == snapshot.profileId &&
            currentRecord?.compatibility == CompatibilityState.PROTOCOL_VERIFIED &&
            currentRecord?.restoredIdentification()?.compatibility == CompatibilityState.PROTOCOL_VERIFIED &&
            currentRecord?.profileId == PrinterProfileRegistry.PD221.id) { "Approved printer changed or is no longer verified" }
        require(currentImage?.file?.canonicalPath == snapshot.imageIdentity && currentImage.file.exists() &&
            currentImage.file.length() == snapshot.imageLength && currentImage.matchesMediaProfile(approvedProfile) &&
            approvedProfile.printMedia?.id == snapshot.mediaProfileId &&
            withContext(Dispatchers.IO) { sha256(currentImage.file) } == snapshot.imageSha256) {
            "Approved image changed before transfer"
        }
        val liveTransportEnabled = printSessions.consume(approval, snapshot, BuildConfig.REAL_BLUETOOTH_PUT_ENABLED)
        log(LogLevel.SUCCESS, "print", "PRINT_JOB_APPROVED one-shot approval consumed")
        if (!liveTransportEnabled) {
            mutableState.update { it.copy(printJob = PrintJob(jobId, PrintJobState.FAILED), printMessage = "Actual Bluetooth PUT is locked in this build; no data was sent") }
            log(LogLevel.WARNING, "print", "PRINT_JOB_BLOCKED reason=real Bluetooth PUT locked; no transport opened")
            return@runAction
        }
        val resumeAuto = activeOpp != null || activeSpp != null
        closeActiveConnections()
        var sessionDeadlineNanos = Long.MAX_VALUE
        try {
            printSessions.withExclusiveOwnership {
                sessionDeadlineNanos = System.nanoTime() + PRINT_SESSION_TIMEOUT_MS * 1_000_000L
                mutableState.update { it.copy(printJob = PrintJob(jobId, PrintJobState.CONNECTING), printProgressBytes = 0, printTotalBytes = snapshot.imageLength, printMessage = "Connecting to approved printer…", printResult = null) }
                log(LogLevel.INFO, "print", "PRINT_SESSION_STARTED transport=REAL_BLUETOOTH")
                val connection = bluetooth.connect(frozenPrinter, RfcommService.OPP)
                connection.setReadTimeoutMillis(30_000)
                activeOpp = connection
                log(LogLevel.SUCCESS, "print", "PRINT_TRANSPORT_CONNECTED channel=OPP")
                val sppConnection = bluetooth.connect(frozenPrinter, RfcommService.SPP)
                activeSpp = sppConnection
                log(LogLevel.SUCCESS, "print", "PRINT_TRANSPORT_CONNECTED channel=SPP")
                mutableState.update { it.copy(printJob = PrintJob(jobId, PrintJobState.OPENING_OBEX_SESSION), printMessage = "Opening OBEX session…") }
                val transferJob = currentCoroutineContext()[Job]
                val result = withContext(Dispatchers.IO) {
                    require(frozenImage.file.exists() && frozenImage.file.length() == snapshot.imageLength && sha256(frozenImage.file) == snapshot.imageSha256) {
                        "Approved image changed before PUT"
                    }
                    frozenImage.file.inputStream().use { input ->
                        ObexPutSession().send(connection, input, snapshot.imageLength, "pocket-photo.jpg", "image/jpeg",
                            cancelled = { transferJob?.isActive != true || System.nanoTime() >= sessionDeadlineNanos },
                            onProgress = { sent, total ->
                                mutableState.update { it.copy(printJob = PrintJob(jobId, PrintJobState.TRANSFERRING), printProgressBytes = sent, printTotalBytes = total, printMessage = "Image bytes acknowledged: $sent / $total") }
                                log(LogLevel.INFO, "print", "OBEX_PUT_PROGRESS acknowledged=$sent total=$total")
                            },
                            onObexConnected = { response ->
                                mutableState.update { it.copy(printMessage = "OBEX session opened") }
                                log(LogLevel.SUCCESS, "print", "OBEX_CONNECT_SUCCEEDED maxPacket=${response.maxPacketSize} connectionId=${response.connectionId?.let { "present" } ?: "absent"}")
                            },
                            onPutStarted = { log(LogLevel.INFO, "print", "OBEX_PUT_STARTED mime=image/jpeg bytes=${snapshot.imageLength}") },
                            onDisconnectCompleted = { log(LogLevel.INFO, "print", "OBEX_DISCONNECT_COMPLETED") })
                    }
                }
                val accepted = result.accepted
                val job = PrintJob(jobId, if (accepted) PrintJobState.TRANSFER_ACCEPTED else PrintJobState.TRANSFER_REJECTED)
                if (accepted) {
                    registrations.registration(snapshot.peerId)?.let { registrations.save(it.copy(printValidation = PrintValidation.TRANSFER_VERIFIED)) }
                }
                mutableState.update { it.copy(printJob = job, printProgressBytes = result.bytesSent, printTotalBytes = snapshot.imageLength,
                    printMessage = if (accepted) "Image transfer accepted; physical printing is not confirmed" else "Image transfer rejected",
                    identification = if (accepted) it.identification?.copy(printValidation = PrintValidation.TRANSFER_VERIFIED) else it.identification,
                    printResult = PrintResult(job, accepted, bytesAcknowledged = result.bytesSent, bytesTotal = snapshot.imageLength)) }
                log(if (accepted) LogLevel.SUCCESS else LogLevel.ERROR, "print", if (accepted) "OBEX_PUT_ACCEPTED physicalPrint=NOT_CONFIRMED" else "OBEX_PUT_REJECTED")
            }
        } catch (failure: ObexPutSession.TransferOutcomeUnknownException) {
            val job = PrintJob(jobId, PrintJobState.OUTCOME_UNKNOWN)
            mutableState.update { it.copy(printJob = job, printMessage = "Transfer outcome unknown; do not retry automatically", printResult = PrintResult(job, false, bytesAcknowledged = mutableState.value.printProgressBytes, bytesTotal = snapshot.imageLength)) }
            log(LogLevel.ERROR, "print", "PRINT_OUTCOME_UNKNOWN; automatic retry forbidden", error = failure.javaClass.simpleName)
        } catch (failure: ObexPutSession.TransferRejectedException) {
            val job = PrintJob(jobId, PrintJobState.TRANSFER_REJECTED)
            mutableState.update { it.copy(printJob = job, printMessage = "Printer rejected the image transfer (0x${failure.responseCode.toString(16)})", printResult = PrintResult(job, false, bytesAcknowledged = mutableState.value.printProgressBytes, bytesTotal = snapshot.imageLength)) }
            log(LogLevel.ERROR, "print", "OBEX_PUT_REJECTED response=0x${failure.responseCode.toString(16)}")
        } catch (cancelled: CancellationException) {
            if (System.nanoTime() >= sessionDeadlineNanos) {
                val sent = mutableState.value.printProgressBytes
                val job = PrintJob(jobId, if (sent > 0) PrintJobState.OUTCOME_UNKNOWN else PrintJobState.FAILED)
                mutableState.update { it.copy(printJob = job, printMessage = if (sent > 0) "Session timed out after data may have reached printer; do not retry" else "Print session timed out before image data was acknowledged") }
                log(if (sent > 0) LogLevel.ERROR else LogLevel.WARNING, "print", if (sent > 0) "PRINT_OUTCOME_UNKNOWN reason=session timeout; retry forbidden" else "PRINT_JOB_FAILED reason=session timeout")
                return@runAction
            }
            val job = PrintJob(jobId, PrintJobState.CANCELLED)
            mutableState.update { it.copy(printJob = job, printMessage = "Cancelled; printer may already have received data", printResult = PrintResult(job, false, bytesAcknowledged = mutableState.value.printProgressBytes, bytesTotal = snapshot.imageLength)) }
            log(LogLevel.WARNING, "print", "PRINT_JOB_CANCELLED")
            throw cancelled
        } catch (failure: Throwable) {
            val job = PrintJob(jobId, PrintJobState.FAILED)
            mutableState.update { it.copy(printJob = job, printMessage = failure.message ?: "Print transfer failed") }
            log(LogLevel.ERROR, "print", "PRINT_JOB_FAILED; automatic retry forbidden", error = failure.javaClass.simpleName)
            throw failure
        } finally {
            runCatching { activeSpp?.close() }; activeSpp = null
            runCatching { activeOpp?.close() }; activeOpp = null
            log(LogLevel.INFO, "print", "PRINT_SESSION_CLOSED; sockets released")
            if (resumeAuto && isForeground && allowAutoReconnect && frozenPrinter.device.address == registrations.lastPrinterId()) connectSavedPrinter(frozenPrinter)
        }
    }

    fun cancelPrint() {
        if (mutableState.value.busyAction == "Print") {
            actionJob?.cancel()
            closeActiveConnections()
        }
    }

    private fun sha256(file: java.io.File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }


    override fun onCleared() {
        imageGeneration += 1
        actionJob?.cancel()
        imageJob?.cancel()
        closeActiveConnections()
        mutableState.value.preparedImage?.file?.delete()
        mutableState.value.imagePreview?.takeUnless { it.isRecycled }?.recycle()
        basePreparedImage?.file?.takeIf { it != mutableState.value.preparedImage?.file }?.delete()
        basePreparedImage = null
        super.onCleared()
    }

    fun clearLogs() { mutableLogs.value = emptyList() }
    fun confirmSelectedPd221() {
        val printer = mutableState.value.selectedPrinter ?: return
        registrations.setConfirmedModel(printer.device.address, "PD221")
        val saved = registrations.registration(printer.device.address)
        val ids = mutableState.value.sdpUuids.orEmpty().mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }.toSet()
        mutableState.update { it.copy(identification = saved?.restoredIdentification() ?: PrinterIdentificationResult.fromEvidence(printer.name, ids, false, null, userConfirmedModel = "PD221"), registrations = registrations.registrations()) }
        mutableState.value.photoEditState.let(::updatePhotoEditState)
    }

    /** Applies the PC389 media geometry only. It never verifies PC389 transport or printing. */
    fun confirmSelectedPc389(model: String) {
        if (model !in PrinterProfileRegistry.PC389.modelNameTokens) return
        val printer = mutableState.value.selectedPrinter ?: return
        val prior = registrations.registration(printer.device.address)
        registrations.setConfirmedModel(printer.device.address, model)
        val saved = registrations.registration(printer.device.address) ?: return
        if (prior?.profileId != saved.profileId) closeActiveConnections()
        mutableState.update {
            it.copy(
                identification = saved.restoredIdentification(),
                registrationComplete = false,
                registrations = registrations.registrations(),
                deviceInfo = null,
                cachedDeviceInfo = null,
                deviceInfoPeerId = printer.device.address,
                deviceInfoObservedAt = null,
                deviceInfoIsCurrent = false,
                discoveryStatus = "PC389 media geometry selected for preview only; transport and printing remain unverified",
            )
        }
        mutableState.value.photoEditState.let(::updatePhotoEditState)
        log(LogLevel.INFO, "media-profile", "PC389 media profile selected for preview geometry only; protocol and print support remain unverified")
    }

    fun setSelectedPrinterCustomName(name: String?) {
        val id = mutableState.value.selectedPeerId ?: return
        registrations.setCustomName(id, name)
        mutableState.update { it.copy(selectedPrinterCustomName = registrations.customName(id), registrations = registrations.registrations()) }
    }

    /** One explicit user-approved registration pass. Device-info is queried exactly once and never retried. */
    fun registerSelectedPrinter(confirmPd221: Boolean) = runAction("Register printer") {
        val printer = mutableState.value.selectedPrinter ?: error("Select a paired candidate first")
        val previousCompatibility = mutableState.value.identification?.compatibility ?: CompatibilityState.UNKNOWN
        closeActiveConnections()
        mutableState.update { it.copy(discoveryStatus = "Checking services and protocols…", registrationComplete = false) }
        log(LogLevel.INFO, "registration", "PRINTER_REGISTRATION_STARTED; target selected by user")
        var services = printer.cachedServiceUuids
        try {
            log(LogLevel.INFO, "registration", "SDP_QUERY_STARTED")
            val sdp = bluetooth.querySdp(printer, REGISTRATION_SDP_TIMEOUT_MS)
            services = services + sdp.uuids.mapNotNull { runCatching { java.util.UUID.fromString(it) }.getOrNull() }
            mutableState.update { it.copy(sdpUuids = services.map(java.util.UUID::toString), sdpNote = if (sdp.isStaleOrTimedOut) "SDP timed out; using available evidence" else "Fresh ACTION_UUID result") }
            log(if (sdp.isStaleOrTimedOut) LogLevel.WARNING else LogLevel.SUCCESS, "registration", "SDP_QUERY_COMPLETED count=${services.size}")
        } catch (failure: Throwable) {
            if (failure is CancellationException) throw failure
            log(LogLevel.WARNING, "registration", "SDP unavailable; continue with explicit RFCOMM checks", error = failure.javaClass.simpleName)
        }

        var oppOk = false
        var sppOk = false
        var obexResult: ObexDiagnosticResult? = null
        var info: SppDeviceInfo? = null
        var rawInfo: ByteArray? = null
        try {
            oppOk = runner.connectionCheck(printer.device.address, RfcommService.OPP.uuid.toString())
            log(if (oppOk) LogLevel.SUCCESS else LogLevel.ERROR, "registration", "OPP RFCOMM ${if (oppOk) "connected" else "failed"}", validation = "HARDWARE_VERIFIED")
            sppOk = runner.connectionCheck(printer.device.address, RfcommService.SPP.uuid.toString())
            log(if (sppOk) LogLevel.SUCCESS else LogLevel.ERROR, "registration", "SPP RFCOMM ${if (sppOk) "connected" else "failed"}", validation = "HARDWARE_VERIFIED")
            if (!oppOk || !sppOk) error("Required OPP/SPP RFCOMM checks did not both succeed")
            val result = runner.obexConnectDisconnect(printer.device.address, RfcommService.OPP.uuid.toString())
            obexResult = result.copy(validationLevel = ValidationLevel.HARDWARE_VERIFIED)
            if (result.connectResponseCode != 0xA0 || result.disconnectResponseCode != 0xA0) error("OBEX session did not complete")
            log(LogLevel.SUCCESS, "registration", "OBEX CONNECT/DISCONNECT verified", validation = "HARDWARE_VERIFIED")
            log(LogLevel.INFO, "registration", "User-approved single SPP device-info request starting")
            val response = runner.readDeviceInfo(printer.device.address, RfcommService.SPP.uuid.toString())
            rawInfo = response.rawResponse
            info = response.deviceInfo.copy(maskedMac = "**:**:**:**:**:**", validationLevel = ValidationLevel.HARDWARE_VERIFIED)
            if (!PrinterIdentificationResult.isValidPd221DeviceInfo(response.rawResponse)) error("Device-info response structure was invalid")
            log(LogLevel.SUCCESS, "registration", "Device-info response structure validated", tx = SppDeviceInfoProtocol.deviceInfoRequest().hex(), rx = SppDeviceInfoProtocol.maskMac(response.rawResponse).hex(), validation = "HARDWARE_VERIFIED")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            mutableState.update { it.copy(discoveryStatus = "Registration incomplete; review connection and retry when ready", activeConnectionStatus = "Disconnected") }
            log(LogLevel.ERROR, "registration", "Registration did not complete; device-info was not retried", error = failure.javaClass.simpleName)
            throw failure
        }

        services = services + RfcommService.OPP.uuid + RfcommService.SPP.uuid
        if (confirmPd221) registrations.setConfirmedModel(printer.device.address, "PD221")
        val model = if (confirmPd221) "PD221" else registrations.confirmedModel(printer.device.address)
        val identity = PrinterIdentificationResult.fromEvidence(printer.name, services, oppOk && sppOk, rawInfo, model)
        if (identity.compatibility != CompatibilityState.PROTOCOL_VERIFIED) error("The printer protocol could not be verified")
        registrations.recordVerified(printer.device.address, printer.name, services, rawInfo, model)
        mutableState.update { it.copy(registrations = registrations.registrations(), cachedDeviceInfo = info, deviceInfoPeerId = printer.device.address, deviceInfoObservedAt = registrations.registration(printer.device.address)?.validatedAt, deviceInfoIsCurrent = true) }
        registrations.setLastPrinterId(printer.device.address)
        mutableState.update { it.copy(
            selectedPeerId = printer.device.address, identification = identity, deviceInfo = info, deviceInfoPeerId = printer.device.address,
            oppConnected = true, sppConnected = true, obexResult = obexResult,
            registrationComplete = true, discoveryStatus = "Protocol verified; printer registered",
        ) }
        mutableState.value.photoEditState.let(::updatePhotoEditState)
        log(LogLevel.SUCCESS, "registration", "PROTOCOL_VERIFIED; registration saved", validation = "HARDWARE_VERIFIED")
        log(LogLevel.INFO, "registration", "VERIFICATION_STATE_CHANGED $previousCompatibility → PROTOCOL_VERIFIED reason=validated single device-info exchange")
        connectSavedPrinter(printer)
    }

    fun forgetPrinters() = unregisterSelectedPrinter()
    fun unregisterSelectedPrinter() {
        val id = mutableState.value.selectedPeerId ?: return
        allowAutoReconnect = false
        closeActiveConnections()
        registrations.removePrinter(id)
        mutableState.update { it.copy(identification = null, registrationComplete = false, deviceInfo = null, cachedDeviceInfo = null, deviceInfoObservedAt = null, deviceInfoIsCurrent = false, deviceInfoPeerId = null, registrations = registrations.registrations(), verifiedPeerIds = it.verifiedPeerIds - id, candidatePeerIds = it.candidatePeerIds - id, discoveryStatus = "Registration removed; Android Bluetooth pairing is unchanged") }
        log(LogLevel.INFO, "registration", "Selected printer registration removed; Android pairing unchanged")
    }
    fun setDefaultPrinter(id: String) {
        if (registrations.registration(id)?.compatibility != CompatibilityState.PROTOCOL_VERIFIED) return
        registrations.setLastPrinterId(id)
        mutableState.update { it.copy(registrations = registrations.registrations()) }
    }
    fun disconnectPrinter() {
        allowAutoReconnect = false
        closeActiveConnections()
        mutableState.update { it.copy(activeConnectionStatus = "Disconnected by user") }
    }
    fun connectSelectedPrinter() {
        val printer = mutableState.value.selectedPrinter ?: return
        if (mutableState.value.identification?.compatibility != CompatibilityState.PROTOCOL_VERIFIED) return
        allowAutoReconnect = true
        runAction("Connect") {
            if (activeOpp?.isConnected == true && activeSpp?.isConnected == true) return@runAction
            closeActiveConnections()
            log(LogLevel.INFO, "auto-connect", "AUTO_CONNECT_STARTED reason=user retry")
            connectSavedPrinter(printer)
        }
    }
    fun exportJson(): String { val snapshot = mutableState.value to mutableLogs.value.toList(); return DiagnosticExporter.toJson(snapshot.first, snapshot.second) }
    fun exportText(): String { val snapshot = mutableState.value to mutableLogs.value.toList(); return DiagnosticExporter.toText(snapshot.first, snapshot.second) }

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

    private companion object {
        const val MAX_AUTOMATIC_SDP_QUERIES = 2
        const val AUTOMATIC_SDP_TIMEOUT_MS = 6_000L
        const val REGISTRATION_SDP_TIMEOUT_MS = 12_000L
        const val PRINT_SESSION_TIMEOUT_MS = 180_000L
        const val NFC_DUPLICATE_WINDOW_MS = 5_000L
    }
}

private fun ByteArray.hex(): String = joinToString(" ") { "%02X".format(it) }
private fun ByteArray.hexOrNull(): String? = takeIf { it.isNotEmpty() }?.hex()
private fun String.hexToBytesOrNull(): ByteArray? = runCatching { chunked(2).map { it.toInt(16).toByte() }.toByteArray() }.getOrNull()
