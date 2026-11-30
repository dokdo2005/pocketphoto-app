package com.kimvuelle.media.pocketphoto.protocol

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class PrintSessionManagerTest {
    private fun snapshot(peer: String = "private-peer", digest: String = "a".repeat(64), media: String = "pd221-zink-50x76") = PrintApprovalSnapshot(
        peerId = peer, profileId = "lg-pocket-photo-pd221", mediaProfileId = media, imageIdentity = "private-cache-file",
        imageLength = 128, imageSha256 = digest, modelConfirmed = true, mediaConfirmed = true,
    )

    @Test fun consumesOneShotApprovalOnlyForFrozenPrinterAndImage() {
        val manager = PrintSessionManager()
        val approved = snapshot()
        val token = manager.approve(approved)
        assertEquals(true, manager.consume(token, approved, liveTransportEnabled = true))
        assertFails { manager.consume(token, approved, liveTransportEnabled = true) }
    }

    @Test fun changedDestinationOrImageIsRejected() {
        val manager = PrintSessionManager()
        val token = manager.approve(snapshot())
        assertFails { manager.consume(token, snapshot(peer = "other"), liveTransportEnabled = true) }

        val imageToken = manager.approve(snapshot())
        assertFails { manager.consume(imageToken, snapshot(digest = "b".repeat(64)), liveTransportEnabled = true) }

        val mediaToken = manager.approve(snapshot())
        assertFails { manager.consume(mediaToken, snapshot(media = "other-paper-profile"), liveTransportEnabled = true) }
    }

    @Test fun lockedBuildConsumesApprovalAndCannotOpenLiveTransport() {
        val manager = PrintSessionManager()
        val snapshot = snapshot()
        val token = manager.approve(snapshot)
        assertEquals(false, manager.consume(token, snapshot, liveTransportEnabled = false))
        assertFails { manager.consume(token, snapshot, liveTransportEnabled = true) }
    }

    @Test fun printerIoOwnershipIsExclusive() = runBlocking {
        val manager = PrintSessionManager()
        var active = 0
        var maximum = 0
        val first = async { manager.withExclusiveOwnership { active++; maximum = maxOf(maximum, active); delay(30); active-- } }
        val second = async { manager.withExclusiveOwnership { active++; maximum = maxOf(maximum, active); active-- } }
        first.await(); second.await()
        assertEquals(1, maximum)
    }

    private fun assertFails(block: () -> Unit) {
        try { block(); fail("Expected approval validation to fail") } catch (_: IllegalArgumentException) {
        } catch (_: IllegalStateException) {
        }
    }
}
