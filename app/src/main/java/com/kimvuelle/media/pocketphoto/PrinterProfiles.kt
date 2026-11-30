package com.kimvuelle.media.pocketphoto

import android.content.Context
import android.annotation.SuppressLint
import com.kimvuelle.media.pocketphoto.protocol.SppDeviceInfoProtocol
import java.util.UUID

enum class CompatibilityState { UNKNOWN, CANDIDATE, SERVICE_MATCHED, PROTOCOL_VERIFIED, INCOMPATIBLE, UNREACHABLE }
enum class ModelIdentity { UNKNOWN, USER_CONFIRMED, PROFILE_MATCHED }
enum class PrintValidation { NOT_TESTED, TRANSFER_VERIFIED, PRINT_VERIFIED }
enum class CapabilitySupport { SUPPORTED, UNSUPPORTED, UNVERIFIED }
enum class PrintTechnology { ZINK, DYE_SUBLIMATION, UNKNOWN }

/** Physical media and the printer image area are separate dimensions in the source APK. */
data class PrintMediaProfile(
    val id: String,
    val paperWidthMm: Int,
    val paperHeightMm: Int,
    val imageAreaWidthMm: Int,
    val imageAreaHeightMm: Int,
    val technology: PrintTechnology,
) {
    init {
        require(paperWidthMm > 0 && paperHeightMm > 0)
        require(imageAreaWidthMm in 1..paperWidthMm && imageAreaHeightMm in 1..paperHeightMm)
    }
    val paperAspect: Float get() = paperWidthMm.toFloat() / paperHeightMm
    val imageAreaAspect: Float get() = imageAreaWidthMm.toFloat() / imageAreaHeightMm
}

object PrintMediaProfiles {
    val PD221_ZINK = PrintMediaProfile("pd221-zink-50x76", 50, 76, 50, 76, PrintTechnology.ZINK)
    val PC389_DYE_SUBLIMATION = PrintMediaProfile("pc389-dyesub-63x94-image-59x88", 63, 94, 59, 88, PrintTechnology.DYE_SUBLIMATION)
}

private const val CURRENT_PROTOCOL_VERSION = "1"

data class PrinterCapabilities(
    val oppUuid: UUID?,
    val sppUuid: UUID?,
    val supportsObexConnect: CapabilitySupport,
    val safeReadOnlyCommands: Set<String>,
    val imageMimeTypes: Set<String>,
    val hardwareEvidence: String?,
    val deviceInfoRead: CapabilitySupport = CapabilitySupport.UNVERIFIED,
    val batteryPresentation: String = "Unverified raw value",
    val statusCodes: CapabilitySupport = CapabilitySupport.UNVERIFIED,
    val settingsRead: CapabilitySupport = CapabilitySupport.UNVERIFIED,
    val settingsChange: CapabilitySupport = CapabilitySupport.UNVERIFIED,
    val firmwareUpdate: CapabilitySupport = CapabilitySupport.UNVERIFIED,
    val printValidation: PrintValidation = PrintValidation.NOT_TESTED,
)

data class PrinterProfile(
    val id: String,
    val model: String?,
    val capabilities: PrinterCapabilities,
    val modelNameTokens: Set<String>,
    val printMedia: PrintMediaProfile? = null,
    /** Image transport compatibility is distinct from media dimensions and physical print validation. */
    val imageTransfer: CapabilitySupport = CapabilitySupport.UNVERIFIED,
)

object PrinterProfileRegistry {
    val PD221 = PrinterProfile(
        id = "lg-pocket-photo-pd221", model = "PD221",
        capabilities = PrinterCapabilities(
            oppUuid = UUID.fromString("00001105-0000-1000-8000-00805f9b34fb"),
            sppUuid = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"),
            supportsObexConnect = CapabilitySupport.SUPPORTED,
            safeReadOnlyCommands = setOf("55 55 00 00 01 00 55"),
            imageMimeTypes = setOf("image/jpeg"), hardwareEvidence = "pd221-spp-device-info-20261128",
            deviceInfoRead = CapabilitySupport.SUPPORTED,
            batteryPresentation = "Raw integer; physical unit unverified; original APK displays the integer with a percent sign",
            statusCodes = CapabilitySupport.SUPPORTED,
            settingsRead = CapabilitySupport.UNVERIFIED,
            settingsChange = CapabilitySupport.UNVERIFIED,
            firmwareUpdate = CapabilitySupport.UNVERIFIED,
            printValidation = PrintValidation.NOT_TESTED,
        ), modelNameTokens = setOf("PD221"), printMedia = PrintMediaProfiles.PD221_ZINK,
        imageTransfer = CapabilitySupport.SUPPORTED,
    )
    /** Geometry only. No PC389 RFCOMM/OBEX path or physical printing support is asserted. */
    val PC389 = PrinterProfile(
        id = "lg-pocket-photo-pc389-snap", model = "PC389",
        capabilities = PrinterCapabilities(
            oppUuid = null, sppUuid = null, supportsObexConnect = CapabilitySupport.UNVERIFIED, safeReadOnlyCommands = emptySet(),
            imageMimeTypes = emptySet(), hardwareEvidence = null,
            deviceInfoRead = CapabilitySupport.UNVERIFIED, statusCodes = CapabilitySupport.UNVERIFIED,
            settingsRead = CapabilitySupport.UNVERIFIED, settingsChange = CapabilitySupport.UNVERIFIED,
            firmwareUpdate = CapabilitySupport.UNVERIFIED, printValidation = PrintValidation.NOT_TESTED,
        ), modelNameTokens = setOf("PC389P", "PC389S", "PC389SL"),
        printMedia = PrintMediaProfiles.PC389_DYE_SUBLIMATION, imageTransfer = CapabilitySupport.UNVERIFIED,
    )
    val UNKNOWN = PrinterProfile("unknown", null, PrinterCapabilities(null, null, CapabilitySupport.UNVERIFIED, emptySet(), emptySet(), null), emptySet())
    val all: List<PrinterProfile> get() = listOf(PD221, PC389, UNKNOWN)

    fun profileForModel(model: String?): PrinterProfile? = when {
        model.equals("PD221", ignoreCase = true) -> PD221
        model.equals("PC389", ignoreCase = true) || PC389.modelNameTokens.any { it.equals(model?.trim(), ignoreCase = true) } -> PC389
        else -> null
    }

    fun profileForRegistration(registration: PrinterRegistration?): PrinterProfile? {
        if (registration == null) return null
        val modelProfile = profileForModel(registration.confirmedModel) ?: return null
        return modelProfile.takeIf { registration.profileId == it.id }
    }

    /** Names only nominate devices; both mandatory PD221 services or validated protocol evidence are needed for a match. */
    fun candidates(name: String?, serviceUuids: Set<UUID>): List<PrinterProfile> = listOf(PD221, PC389).filter { profile ->
        profile.modelNameTokens.any { name?.contains(it, ignoreCase = true) == true } ||
            profile === PD221 && profile.capabilities.let { it.oppUuid in serviceUuids && it.sppUuid in serviceUuids }
    }
}

data class PrinterIdentificationResult(
    val compatibility: CompatibilityState,
    val modelIdentity: ModelIdentity,
    val printValidation: PrintValidation,
    val profileId: String,
    val reason: String,
) {
    companion object {
        fun isValidPd221DeviceInfo(bytes: ByteArray): Boolean = runCatching { SppDeviceInfoProtocol.parseDeviceInfo(bytes) }.isSuccess

        fun fromEvidence(
            name: String?, services: Set<UUID>, protocolVerified: Boolean, deviceInfo: ByteArray?,
            userConfirmedModel: String? = null, printValidation: PrintValidation = PrintValidation.NOT_TESTED,
        ): PrinterIdentificationResult {
            val validDeviceInfo = deviceInfo?.let(::isValidPd221DeviceInfo) == true
            val tokenMatch = name?.contains("PD221", ignoreCase = true) == true
            val profile = PrinterProfileRegistry.PD221.capabilities
            val hasOpp = profile.oppUuid in services
            val hasSpp = profile.sppUuid in services
            val compatibility = when {
                protocolVerified && validDeviceInfo && hasOpp && hasSpp -> CompatibilityState.PROTOCOL_VERIFIED
                hasOpp && hasSpp -> CompatibilityState.SERVICE_MATCHED
                tokenMatch || hasOpp || hasSpp -> CompatibilityState.CANDIDATE
                else -> CompatibilityState.UNKNOWN
            }
            val confirmed = userConfirmedModel.equals("PD221", ignoreCase = true)
            return PrinterIdentificationResult(
                compatibility, if (confirmed) ModelIdentity.USER_CONFIRMED else ModelIdentity.UNKNOWN,
                printValidation,
                if (confirmed) PrinterProfileRegistry.PD221.id else PrinterProfileRegistry.UNKNOWN.id,
                when (compatibility) {
                    CompatibilityState.PROTOCOL_VERIFIED -> "Valid device-info structure and required protocol exchanges verified"
                    CompatibilityState.SERVICE_MATCHED -> "Both expected services are present; protocol compatibility is not confirmed"
                    CompatibilityState.CANDIDATE -> "Partial service or name evidence only; compatibility is not confirmed"
                    else -> "No identifying evidence"
                },
            )
        }
    }
}

/** Keeps historical protocol evidence across weak refreshes, but never carries it to another device. */
fun mergeVerificationState(
    previousDeviceId: String?, currentDeviceId: String?, previous: PrinterIdentificationResult?, observed: PrinterIdentificationResult?,
): PrinterIdentificationResult? {
    if (previousDeviceId == null || previousDeviceId != currentDeviceId) return observed
    if (previous?.compatibility == CompatibilityState.PROTOCOL_VERIFIED && observed?.compatibility != CompatibilityState.INCOMPATIBLE) {
        return previous
    }
    return observed ?: previous
}

fun shouldReconcilePrinterLifecycle(isAlreadyForeground: Boolean, oldPermission: Boolean, newPermission: Boolean): Boolean =
    !isAlreadyForeground || oldPermission != newPermission

fun shouldAutoConnectRegisteredPrinter(
    compatibility: CompatibilityState, permissionGranted: Boolean, foreground: Boolean, alreadyConnected: Boolean,
): Boolean = compatibility == CompatibilityState.PROTOCOL_VERIFIED && permissionGranted && foreground && !alreadyConnected

data class PrinterRegistration(
    val deviceId: String,
    val bluetoothName: String,
    val customName: String?,
    val confirmedModel: String?,
    val profileId: String,
    val serviceUuids: Set<String>,
    val compatibility: CompatibilityState,
    val evidenceHex: String?,
    val validatedAt: Long?,
    val appVersion: String,
    val protocolVersion: String,
    val printValidation: PrintValidation,
    val lastConnectedAt: Long?,
    val lastUsed: Boolean,
) {
    fun withConfirmedModel(model: String?): PrinterRegistration {
        val profileId = PrinterProfileRegistry.profileForModel(model)?.id ?: PrinterProfileRegistry.UNKNOWN.id
        val profileChanged = profileId != this.profileId || confirmedModel != model
        return copy(
            confirmedModel = model,
            profileId = profileId,
            compatibility = if (profileChanged) CompatibilityState.UNKNOWN else compatibility,
            evidenceHex = if (profileChanged) null else evidenceHex,
            validatedAt = if (profileChanged) null else validatedAt,
            printValidation = if (profileChanged) PrintValidation.NOT_TESTED else printValidation,
        )
    }

    fun restoredIdentification(): PrinterIdentificationResult = PrinterIdentificationResult.fromEvidence(
        bluetoothName,
        serviceUuids.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }.toSet(),
        protocolVerified = compatibility == CompatibilityState.PROTOCOL_VERIFIED && protocolVersion == CURRENT_PROTOCOL_VERSION,
        deviceInfo = evidenceHex?.hexBytes(),
        userConfirmedModel = confirmedModel,
        printValidation = printValidation,
    )
}

/** Private local registry. Version-one last-selection and model keys are migrated without inventing verification evidence. */
@SuppressLint("UseKtx")
class PrinterRegistrationStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("registered-printers-v2", Context.MODE_PRIVATE)
    private val legacy = context.applicationContext.getSharedPreferences("registered-printers-v1", Context.MODE_PRIVATE)

    fun lastPrinterId(): String? = prefs.getString(KEY_LAST, null) ?: legacy.getString("last-printer-id", null)
    fun registration(id: String): PrinterRegistration? {
        val raw = prefs.getString("record:$id", null) ?: return legacyModelOnly(id)
        return runCatching { decode(id, raw) }.getOrNull()
    }
    fun registrations(): List<PrinterRegistration> = prefs.all.keys.filter { it.startsWith("record:") }
        .mapNotNull { key -> key.removePrefix("record:").let(::registration) }
    fun knownDeviceIds(): Set<String> = buildSet {
        prefs.all.keys.filter { it.startsWith("record:") || it.startsWith("sdp-attempt:") }.forEach { key ->
            add(key.removePrefix("record:").removePrefix("sdp-attempt:"))
        }
        legacy.all.keys.filter { it.startsWith("confirmed-model:") }.forEach { add(it.removePrefix("confirmed-model:")) }
        lastPrinterId()?.let(::add)
    }
    fun canAutomaticallyQuerySdp(id: String, now: Long = System.currentTimeMillis()): Boolean =
        (now - (prefs.getLong("sdp-attempt:$id", 0L))).coerceAtLeast(0L) >= SDP_RETRY_INTERVAL_MS
    fun markAutomaticSdpAttempt(id: String, now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("sdp-attempt:$id", now).apply()
    }
    fun confirmedModel(id: String): String? = registration(id)?.confirmedModel ?: legacy.getString("confirmed-model:$id", null)
    fun customName(id: String): String? = registration(id)?.customName
    fun save(record: PrinterRegistration) {
        prefs.edit().putString("record:${record.deviceId}", encode(record)).apply()
        if (record.lastUsed) prefs.edit().putString(KEY_LAST, record.deviceId).apply()
    }
    fun setLastPrinterId(id: String?) {
        val previousId = lastPrinterId()
        if (previousId != null && previousId != id) registration(previousId)?.let { save(it.copy(lastUsed = false)) }
        prefs.edit().putString(KEY_LAST, id).apply()
        if (id != null) registration(id)?.let { save(it.copy(lastUsed = true)) }
    }
    fun setConfirmedModel(id: String, model: String?) {
        val previous = registration(id) ?: legacyModelOnly(id) ?: PrinterRegistration(
            deviceId = id, bluetoothName = "", customName = null, confirmedModel = null,
            profileId = PrinterProfileRegistry.UNKNOWN.id, serviceUuids = emptySet(),
            compatibility = CompatibilityState.UNKNOWN, evidenceHex = null, validatedAt = null,
            appVersion = CURRENT_APP_VERSION, protocolVersion = CURRENT_PROTOCOL_VERSION,
            printValidation = PrintValidation.NOT_TESTED, lastConnectedAt = null, lastUsed = lastPrinterId() == id,
        )
        save(previous.withConfirmedModel(model))
    }
    fun setCustomName(id: String, name: String?) {
        val previous = registration(id) ?: PrinterRegistration(
            id, "", null, confirmedModel(id), PrinterProfileRegistry.UNKNOWN.id, emptySet(), CompatibilityState.UNKNOWN,
            null, null, CURRENT_APP_VERSION, CURRENT_PROTOCOL_VERSION, PrintValidation.NOT_TESTED, null, lastPrinterId() == id,
        )
        save(previous.copy(customName = name?.trim()?.takeIf(String::isNotEmpty)))
    }
    fun recordVerified(
        id: String, name: String, uuids: Set<UUID>, evidence: ByteArray, model: String?,
    ) {
        save(PrinterRegistration(
            id, name, registration(id)?.customName, model,
            PrinterProfileRegistry.profileForModel(model)?.id ?: PrinterProfileRegistry.UNKNOWN.id,
            uuids.map(UUID::toString).toSet(), CompatibilityState.PROTOCOL_VERIFIED, evidence.hexBytesString(),
            System.currentTimeMillis(), CURRENT_APP_VERSION, CURRENT_PROTOCOL_VERSION, PrintValidation.NOT_TESTED,
            registration(id)?.lastConnectedAt, true,
        ))
    }
    fun recordConnected(id: String) { registration(id)?.let { save(it.copy(lastConnectedAt = System.currentTimeMillis(), lastUsed = true)) } }
    fun removePrinter(id: String) {
        prefs.edit().remove("record:$id").remove("sdp-attempt:$id").apply()
        if (lastPrinterId() == id) prefs.edit().remove(KEY_LAST).apply()
        if (legacy.getString("last-printer-id", null) == id) legacy.edit().remove("last-printer-id").apply()
        legacy.edit().remove("confirmed-model:$id").apply()
    }
    fun clear() { prefs.edit().clear().apply(); legacy.edit().clear().apply() }

    private fun legacyModelOnly(id: String): PrinterRegistration? {
        val model = legacy.getString("confirmed-model:$id", null) ?: return null
        return PrinterRegistration(id, "", null, model, PrinterProfileRegistry.PD221.id, emptySet(), CompatibilityState.UNKNOWN,
            null, null, CURRENT_APP_VERSION, CURRENT_PROTOCOL_VERSION, PrintValidation.NOT_TESTED, null, lastPrinterId() == id)
    }
    private fun encode(r: PrinterRegistration) = listOf(
        r.bluetoothName, r.customName.orEmpty(), r.confirmedModel.orEmpty(), r.profileId,
        r.serviceUuids.sorted().joinToString(","), r.compatibility.name, r.evidenceHex.orEmpty(),
        r.validatedAt?.toString().orEmpty(), r.appVersion, r.protocolVersion, r.printValidation.name,
        r.lastConnectedAt?.toString().orEmpty(), r.lastUsed.toString(),
    ).joinToString("\t") { java.util.Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8)) }
    private fun decode(id: String, raw: String): PrinterRegistration {
        val f = raw.split('\t').map { String(java.util.Base64.getDecoder().decode(it), Charsets.UTF_8) }
        require(f.size == 13)
        return PrinterRegistration(id, f[0], f[1].ifEmpty { null }, f[2].ifEmpty { null }, f[3], f[4].split(',').filter(String::isNotBlank).toSet(),
            enumValueOf(f[5]), f[6].ifEmpty { null }, f[7].toLongOrNull(), f[8], f[9], enumValueOf(f[10]), f[11].toLongOrNull(), f[12].toBoolean())
    }
    private companion object {
        const val KEY_LAST = "last-printer-id"
        const val CURRENT_APP_VERSION = "0.5.0-alpha.4"
        const val SDP_RETRY_INTERVAL_MS = 24L * 60 * 60 * 1000
    }
}

fun selectVerifiedPrinter(verifiedIds: List<String>, lastPrinterId: String?): String? = when {
    lastPrinterId != null && lastPrinterId in verifiedIds -> lastPrinterId
    verifiedIds.size == 1 -> verifiedIds.single()
    else -> null
}

fun choosePrinterId(
    verifiedIds: List<String>, candidateIds: List<String>, lastPrinterId: String?, currentId: String?,
): String? = selectVerifiedPrinter(verifiedIds, lastPrinterId)
    ?: currentId?.takeIf { it in candidateIds || it in verifiedIds }
    ?: candidateIds.singleOrNull()

private fun ByteArray.hexBytesString(): String = joinToString("") { "%02x".format(it) }
private fun String.hexBytes(): ByteArray? = runCatching { chunked(2).map { it.toInt(16).toByte() }.toByteArray() }.getOrNull()
