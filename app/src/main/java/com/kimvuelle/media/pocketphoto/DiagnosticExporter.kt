package com.kimvuelle.media.pocketphoto

import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.kimvuelle.media.pocketphoto.protocol.DiagnosticPrivacy

object DiagnosticExporter {
    private fun now() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date())
    fun suggestedBaseName() = SimpleDateFormat("'pd221-diagnostic-'yyyyMMdd-HHmmss", Locale.US).format(Date())

    fun toJson(state: DiagnosticUiState, logs: List<DiagnosticLog>): String {
        val info = state.deviceInfo?.let {
            """{"statusCode":${it.statusCode},"statusDescription":${q(it.statusLabel)},"printCount":${it.printCount},"printMode":${it.printMode},"batteryRaw":${it.batteryRaw},"firmwareVersion":${q(it.firmwareVersion)},"tmdVersion":${q(it.tmdVersion)},"micomVersion":${q(it.micomVersion)},"sppMaxPayload":${it.sppMaxPayload},"mac":"**:**:**:**:**:**","responseLength":32,"validationLevel":${q(it.validationLevel.name)}}"""
        } ?: "null"
        val sequence = state.sequentialResult?.let {
            """{"oppConnected":${it.oppConnected},"sppConnected":${it.sppConnected},"sppFailure":${it.sppFailure?.let(::q) ?: "null"}}"""
        } ?: "null"
        val obex = state.obexResult?.let {
            """{"connectResponseCode":${it.connectResponseCode},"disconnectResponseCode":${it.disconnectResponseCode},"remoteMaxPacketSize":${it.remoteMaxPacketSize},"negotiatedMaxPacketSize":${it.negotiatedMaxPacketSize},"connectionId":${it.connectionId ?: "null"},"validationLevel":${q(it.validationLevel.name)}}"""
        } ?: "null"
        val eventLines = logs.joinToString(",\n") { log ->
            """{"time":${q(log.time)},"level":${q(log.level.name)},"stage":${q(log.stage)},"channel":${q(log.channel)},"event":${q(log.event)},"txHex":${log.txHex?.let(::q) ?: "null"},"rxHex":${log.rxHex?.let(::q) ?: "null"},"durationMs":${log.durationMs ?: "null"},"error":${log.error?.let(::q) ?: "null"},"validation":${q(log.validation)}}"""
        }
        return DiagnosticPrivacy.redactMacAddresses("""{
  "diagnosticId":${q(state.diagnosticId)},
  "exportedAt":${q(now())},
  "appVersion":"${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
  "androidVersion":${q(Build.VERSION.RELEASE ?: "unknown")},
  "sdkInt":${Build.VERSION.SDK_INT},
  "deviceNameCandidate":${q(if (state.selectedPrinter?.isPd221Candidate == true) "PD221 candidate (name match)" else "unknown")},
  "userConfirmedModel":${state.identification?.takeIf { it.modelIdentity == ModelIdentity.USER_CONFIRMED }?.let { q("PD221") } ?: "null"},
  "compatibilityState":${state.identification?.let { q(it.compatibility.name) } ?: "\"UNKNOWN\""},
  "printValidation":${state.identification?.let { q(it.printValidation.name) } ?: "\"NOT_TESTED\""},
  "registeredPrinter":${state.registrationComplete},
  "activeConnectionStatus":${q(state.activeConnectionStatus)},
  "validationLevel":"STATIC_VERIFIED unless a test result says otherwise",
  "sdpServiceUuids":${state.sdpUuids?.let { it.joinToString(prefix = "[", postfix = "]", transform = ::q) } ?: "null"},
  "sdpNote":${state.sdpNote?.let(::q) ?: "null"},
  "bluetoothEnabled":${state.bluetoothEnabled ?: "null"},
  "oppConnected":${state.oppConnected ?: "null"},
  "sppConnected":${state.sppConnected ?: "null"},
  "sequentialConnection":$sequence,
  "obex":$obex,
  "sppDeviceInfo":$info,
  "logs":[
    $eventLines
  ]
}""")
    }

    fun toText(state: DiagnosticUiState, logs: List<DiagnosticLog>): String = DiagnosticPrivacy.redactMacAddresses(buildString {
        appendLine("# Pocket Photo PD221 Diagnostic")
        appendLine("Diagnostic ID: ${state.diagnosticId}")
        appendLine("Exported: ${now()}")
        appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android: ${Build.VERSION.RELEASE ?: "unknown"} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("Device name candidate: ${if (state.selectedPrinter?.isPd221Candidate == true) "PD221 candidate (name match only)" else "unknown"}")
        appendLine("User confirmed model: ${if (state.identification?.modelIdentity == ModelIdentity.USER_CONFIRMED) "PD221" else "unknown"}")
        appendLine("Protocol compatibility: ${state.identification?.compatibility ?: "UNKNOWN"}")
        appendLine("Print validation: ${state.identification?.printValidation ?: "NOT_TESTED"}")
        appendLine("Registered printer: ${state.registrationComplete}")
        appendLine("Current connection: ${state.activeConnectionStatus}")
        appendLine("Bluetooth enabled: ${state.bluetoothEnabled ?: "unknown"}")
        appendLine("SDP note: ${state.sdpNote ?: "not run"}")
        appendLine("SDP UUIDs: ${state.sdpUuids?.joinToString() ?: "not available"}")
        appendLine("OPP RFCOMM: ${state.oppConnected ?: "not run"}")
        appendLine("SPP RFCOMM: ${state.sppConnected ?: "not run"}")
        appendLine("OPP then SPP: ${state.sequentialResult ?: "not run"}")
        appendLine("OBEX: ${state.obexResult ?: "not run"}")
        state.deviceInfo?.let {
            appendLine("SPP response bytes: 32 (complete)")
            appendLine("Status code: ${it.statusCode} — ${it.statusLabel}")
            appendLine("Battery raw value: ${it.batteryRaw} (unit unknown; not a percentage)")
            appendLine("Firmware version: ${it.firmwareVersion}")
            appendLine("Print count: ${it.printCount}")
            appendLine("SPP max payload: ${it.sppMaxPayload}")
            appendLine("MAC: **:**:**:**:**:**")
            appendLine("Validation: ${it.validationLevel}")
        }
        appendLine()
        appendLine("## Events")
        logs.forEach { appendLine("${it.time} [${it.level}] ${it.stage} / ${it.channel}: ${it.event}; tx=${it.txHex ?: "-"}; rx=${it.rxHex ?: "-"}; durationMs=${it.durationMs ?: "-"}; error=${it.error ?: "-"}; validation=${it.validation}") }
    })

    private fun q(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char.code < 0x20) append("\\u%04x".format(char.code)) else append(char)
            }
        }
        append('"')
    }
}
