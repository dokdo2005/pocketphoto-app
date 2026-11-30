package com.kimvuelle.media.pocketphoto.protocol

import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class PrintJobState {
    IDLE, PREPARING, CONNECTING, OPENING_OBEX_SESSION, TRANSFERRING,
    TRANSFER_ACCEPTED, TRANSFER_REJECTED, OUTCOME_UNKNOWN, CANCELLED, FAILED,
}

enum class PhysicalPrintState { NOT_CONFIRMED }

data class PrintJob(val id: String = UUID.randomUUID().toString(), val state: PrintJobState = PrintJobState.IDLE)

/** Identifiers/digests only; never place a Bluetooth address, content URI, or file name in logs. */
data class PrintApprovalSnapshot(
    val peerId: String,
    val profileId: String,
    val mediaProfileId: String,
    val imageIdentity: String,
    val imageLength: Long,
    val imageSha256: String,
    val modelConfirmed: Boolean,
    val mediaConfirmed: Boolean,
)

class SingleUsePrintApproval internal constructor(val id: String, internal val snapshot: PrintApprovalSnapshot)

/** One-shot approval and exclusive printer I/O ownership shared by diagnostics and print work. */
class PrintSessionManager {
    private val ownership = Mutex()
    private val approvals = mutableMapOf<String, PrintApprovalSnapshot>()

    @Synchronized
    fun approve(snapshot: PrintApprovalSnapshot): SingleUsePrintApproval {
        require(snapshot.peerId.isNotBlank() && snapshot.profileId.isNotBlank() && snapshot.mediaProfileId.isNotBlank())
        require(snapshot.imageIdentity.isNotBlank() && snapshot.imageLength > 0)
        require(snapshot.imageSha256.matches(Regex("[0-9a-fA-F]{64}")))
        require(snapshot.modelConfirmed && snapshot.mediaConfirmed)
        val id = UUID.randomUUID().toString()
        approvals[id] = snapshot
        return SingleUsePrintApproval(id, snapshot)
    }

    /** Consumes approval before any I/O. A failed job cannot be implicitly retried. */
    @Synchronized
    fun consume(approval: SingleUsePrintApproval, current: PrintApprovalSnapshot, liveTransportEnabled: Boolean): Boolean {
        val saved = approvals.remove(approval.id) ?: error("Print approval is missing or already used")
        require(saved == approval.snapshot && saved == current) { "Approved printer or image changed" }
        return liveTransportEnabled
    }

    suspend fun <T> withExclusiveOwnership(block: suspend () -> T): T = ownership.withLock { block() }
}

data class PrintResult(
    val job: PrintJob,
    val transferAccepted: Boolean,
    val physicalPrintState: PhysicalPrintState = PhysicalPrintState.NOT_CONFIRMED,
    val bytesAcknowledged: Long,
    val bytesTotal: Long,
)
