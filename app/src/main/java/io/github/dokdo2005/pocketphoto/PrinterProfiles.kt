package io.github.dokdo2005.pocketphoto

import java.util.UUID
import io.github.dokdo2005.pocketphoto.protocol.SppDeviceInfoProtocol

enum class CompatibilityState { UNKNOWN, CANDIDATE, SERVICE_MATCHED, PROTOCOL_VERIFIED, INCOMPATIBLE, UNREACHABLE }
enum class ModelIdentity { UNKNOWN, USER_CONFIRMED, PROFILE_MATCHED }
enum class PrintValidation { NOT_TESTED, TRANSFER_VERIFIED, PRINT_VERIFIED }

data class PrinterCapabilities(
    val oppUuid: UUID?,
    val sppUuid: UUID?,
    val supportsObexConnect: Boolean,
    val safeReadOnlyCommands: Set<String>,
    val imageMimeTypes: Set<String>,
    val hardwareEvidence: String?,
)

data class PrinterProfile(
    val id: String,
    val model: String?,
    val capabilities: PrinterCapabilities,
    val modelNameTokens: Set<String>,
)

object PrinterProfileRegistry {
    val PD221 = PrinterProfile(
        id = "lg-pocket-photo-pd221",
        model = "PD221",
        capabilities = PrinterCapabilities(
            oppUuid = UUID.fromString("00001105-0000-1000-8000-00805f9b34fb"),
            sppUuid = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"),
            supportsObexConnect = true,
            safeReadOnlyCommands = setOf("55 55 00 00 01 00 55"),
            imageMimeTypes = setOf("image/jpeg"),
            hardwareEvidence = "pd221-spp-device-info-20261128",
        ),
        modelNameTokens = setOf("PD221"),
    )
    val UNKNOWN = PrinterProfile("unknown", null, PrinterCapabilities(null, null, false, emptySet(), emptySet(), null), emptySet())
    fun candidates(name: String?, serviceUuids: Set<UUID>): List<PrinterProfile> = listOf(PD221).filter { profile ->
        profile.modelNameTokens.any { token -> name?.contains(token, ignoreCase = true) == true } ||
            (profile.capabilities.oppUuid in serviceUuids || profile.capabilities.sppUuid in serviceUuids)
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

        fun fromEvidence(name: String?, services: Set<UUID>, protocolVerified: Boolean, deviceInfo: ByteArray?, userConfirmedModel: String? = null): PrinterIdentificationResult {
            val validPd221DeviceInfo = deviceInfo?.let(::isValidPd221DeviceInfo) == true
            val tokenMatch = name?.contains("PD221", ignoreCase = true) == true
            val serviceMatch = PrinterProfileRegistry.PD221.capabilities.let { it.oppUuid in services || it.sppUuid in services }
            val compatibility = when {
                validPd221DeviceInfo && protocolVerified -> CompatibilityState.PROTOCOL_VERIFIED
                serviceMatch -> CompatibilityState.SERVICE_MATCHED
                tokenMatch -> CompatibilityState.CANDIDATE
                else -> CompatibilityState.UNKNOWN
            }
            return PrinterIdentificationResult(
                compatibility = compatibility,
                modelIdentity = if (userConfirmedModel.equals("PD221", ignoreCase = true)) ModelIdentity.USER_CONFIRMED else ModelIdentity.UNKNOWN,
                printValidation = PrintValidation.NOT_TESTED,
                profileId = if (userConfirmedModel.equals("PD221", ignoreCase = true)) PrinterProfileRegistry.PD221.id else PrinterProfileRegistry.UNKNOWN.id,
                reason = when (compatibility) {
                    CompatibilityState.PROTOCOL_VERIFIED -> "Valid PD221 device-info structure and protocol exchanges verified"
                    CompatibilityState.SERVICE_MATCHED -> "At least one expected service matches; product compatibility is not confirmed"
                    CompatibilityState.CANDIDATE -> "Device name is a weak candidate only"
                    else -> "No identifying evidence"
                },
            )
        }
    }
}

/** Stores local printer selections without exposing Bluetooth identifiers to logs or exports. */
class PrinterRegistrationStore(context: android.content.Context) {
    private val prefs = context.applicationContext.getSharedPreferences("registered-printers-v1", android.content.Context.MODE_PRIVATE)
    fun lastPrinterId(): String? = prefs.getString("last-printer-id", null)
    fun setLastPrinterId(id: String?) { prefs.edit().putString("last-printer-id", id).apply() }
    fun confirmedModel(id: String): String? = prefs.getString("confirmed-model:$id", null)
    fun setConfirmedModel(id: String, model: String?) { prefs.edit().putString("confirmed-model:$id", model).apply() }
    fun removePrinter(id: String) { prefs.edit().remove("confirmed-model:$id").apply(); if (lastPrinterId() == id) setLastPrinterId(null) }
    fun clear() { prefs.edit().clear().apply() }
}

fun selectVerifiedPrinter(
    verifiedIds: List<String>,
    lastPrinterId: String?,
): String? = when {
    lastPrinterId != null && lastPrinterId in verifiedIds -> lastPrinterId
    verifiedIds.size == 1 -> verifiedIds.single()
    else -> null
}
