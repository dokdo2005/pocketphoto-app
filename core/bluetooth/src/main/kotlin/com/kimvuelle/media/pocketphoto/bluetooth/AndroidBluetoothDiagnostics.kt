package com.kimvuelle.media.pocketphoto.bluetooth

import android.annotation.SuppressLint
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import com.kimvuelle.media.pocketphoto.protocol.ByteConnection
import com.kimvuelle.media.pocketphoto.protocol.TimeoutInputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

enum class RfcommService(val uuid: UUID, val label: String) {
    OPP(UUID.fromString("00001105-0000-1000-8000-00805f9b34fb"), "OPP"),
    SPP(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"), "SPP"),
}

data class PairedPrinter(
    val name: String,
    val device: BluetoothDevice,
    val isPd221Candidate: Boolean,
    val deviceClass: Int? = null,
    val cachedServiceUuids: Set<UUID> = emptySet(),
)

data class SdpResult(val uuids: List<String>, val isStaleOrTimedOut: Boolean = false)

class BluetoothDiagnosticException(
    val kind: Kind,
    message: String,
    cause: Throwable? = null,
    val rawBytes: ByteArray? = null,
) : IOException(message, cause) {
    enum class Kind { UNSUPPORTED, DISABLED, PERMISSION, NOT_PAIRED, CONNECT_TIMEOUT, READ_TIMEOUT, SDP_TIMEOUT, IO, PROTOCOL, CANCELLED }
}

class AndroidBluetoothDiagnostics(context: Context) : com.kimvuelle.media.pocketphoto.protocol.RfcommTransport {
    private val appContext = context.applicationContext
    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    fun isSupported(): Boolean = adapter != null

    fun isEnabled(): Boolean {
        checkConnectPermission()
        return adapter?.isEnabled ?: false
    }

    @SuppressLint("MissingPermission") // checkConnectPermission() is enforced before every Bluetooth access below.
    fun pairedDevices(): List<PairedPrinter> {
        checkConnectPermission()
        val bt = adapter ?: throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.UNSUPPORTED, "Bluetooth is not supported")
        if (!bt.isEnabled) throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.DISABLED, "Bluetooth is disabled")
        return bt.bondedDevices.orEmpty().map { device ->
            val safeName = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Unnamed device" }
            PairedPrinter(safeName, device, safeName.contains("PD221", ignoreCase = true), runCatching { device.bluetoothClass?.deviceClass }.getOrNull(), runCatching { device.uuids?.map { it.uuid }.orEmpty().toSet() }.getOrDefault(emptySet()))
        }.sortedWith(compareByDescending<PairedPrinter> { it.isPd221Candidate }.thenBy { it.name.lowercase() })
    }

    @SuppressLint("MissingPermission")
    suspend fun discover(timeoutMs: Long = 12_000): List<PairedPrinter> {
        checkConnectPermission()
        checkScanPermission()
        ensureEnabled()
        val bt = adapter ?: throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.UNSUPPORTED, "Bluetooth is not supported")
        return suspendCancellableCoroutine { continuation ->
            val found = linkedMapOf<String, PairedPrinter>()
            val finished = AtomicBoolean(false)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    when (intent?.action) {
                        BluetoothDevice.ACTION_FOUND -> {
                            val device = intent.parcelableBluetoothDevice(BluetoothDevice.EXTRA_DEVICE) ?: return
                            val name = runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Unnamed device" }
                            found[device.address] = PairedPrinter(name, device, name.contains("PD221", true), runCatching { device.bluetoothClass?.deviceClass }.getOrNull(), runCatching { device.uuids?.map { it.uuid }.orEmpty().toSet() }.getOrDefault(emptySet()))
                        }
                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> finish()
                    }
                }
                private fun finish() {
                    if (!finished.compareAndSet(false, true)) return
                    runCatching { appContext.unregisterReceiver(this) }
                    if (continuation.isActive) continuation.resumeWith(Result.success(found.values.sortedBy { it.name.lowercase() }))
                }
            }
            var registered = false
            val timeout = sdpTimer.schedule({
                if (finished.compareAndSet(false, true)) {
                    if (registered) runCatching { appContext.unregisterReceiver(receiver) }
                    runCatching { bt.cancelDiscovery() }
                    if (continuation.isActive) continuation.resumeWith(Result.success(found.values.sortedBy { it.name.lowercase() }))
                }
            }, timeoutMs, TimeUnit.MILLISECONDS)
            try {
                val filter = IntentFilter().apply { addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED) }
                if (Build.VERSION.SDK_INT >= 33) appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                else @Suppress("DEPRECATION") appContext.registerReceiver(receiver, filter)
                registered = true
                continuation.invokeOnCancellation {
                    timeout.cancel(false); finished.set(true)
                    if (registered) runCatching { appContext.unregisterReceiver(receiver) }
                    runCatching { bt.cancelDiscovery() }
                }
                if (!bt.startDiscovery()) throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.IO, "Bluetooth discovery could not start")
            } catch (failure: Throwable) {
                timeout.cancel(false)
                if (registered) runCatching { appContext.unregisterReceiver(receiver) }
                if (finished.compareAndSet(false, true) && continuation.isActive) continuation.resumeWithException(failure)
            }
        }
    }

    private fun checkScanPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_SCAN else Manifest.permission.ACCESS_FINE_LOCATION
        if (appContext.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.PERMISSION, "Bluetooth scan permission is required for device search")
        }
    }

    @SuppressLint("MissingPermission") // checkConnectPermission() is enforced before SDP calls.
    suspend fun querySdp(printer: PairedPrinter, timeoutMs: Long = 12_000): SdpResult {
        checkConnectPermission()
        ensureEnabled()
        return suspendCancellableCoroutine { continuation ->
            val completed = AtomicBoolean(false)
            var receiverRegistered = false
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    val foundDevice = intent?.parcelableBluetoothDevice(BluetoothDevice.EXTRA_DEVICE)
                    if (foundDevice?.address != printer.device.address || !completed.compareAndSet(false, true)) return
                    val uuids = intent.parcelableUuidArray(BluetoothDevice.EXTRA_UUID).map { it.toString() }
                    runCatching { appContext.unregisterReceiver(this) }
                    if (continuation.isActive) continuation.resumeWith(Result.success(SdpResult(uuids)))
                }
            }
            try {
                val filter = IntentFilter(BluetoothDevice.ACTION_UUID)
                if (Build.VERSION.SDK_INT >= 33) {
                    appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    appContext.registerReceiver(receiver, filter)
                }
                receiverRegistered = true
                continuation.invokeOnCancellation {
                    completed.set(true)
                    if (receiverRegistered) runCatching { appContext.unregisterReceiver(receiver) }
                }
                val started = printer.device.fetchUuidsWithSdp()
                if (!started && completed.compareAndSet(false, true)) {
                    appContext.unregisterReceiver(receiver)
                    continuation.resumeWithException(BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.IO, "Android could not start SDP discovery"))
                }
                sdpTimer.schedule({
                    if (completed.compareAndSet(false, true)) {
                        if (receiverRegistered) runCatching { appContext.unregisterReceiver(receiver) }
                        val cached = runCatching { printer.device.uuids?.map { it.toString() }.orEmpty() }.getOrDefault(emptyList())
                        if (continuation.isActive) continuation.resumeWith(Result.success(SdpResult(cached, isStaleOrTimedOut = true)))
                    }
                }, timeoutMs, TimeUnit.MILLISECONDS)
            } catch (security: SecurityException) {
                if (receiverRegistered) runCatching { appContext.unregisterReceiver(receiver) }
                if (completed.compareAndSet(false, true)) continuation.resumeWithException(permissionError(security))
            } catch (failure: Exception) {
                if (receiverRegistered) runCatching { appContext.unregisterReceiver(receiver) }
                if (completed.compareAndSet(false, true)) continuation.resumeWithException(BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.IO, "SDP discovery failed", failure))
            }
        }
    }

    suspend fun connect(printer: PairedPrinter, service: RfcommService, timeoutMs: Long = 12_000): BluetoothSocketConnection {
        checkConnectPermission()
        ensureEnabled()
        val socket = try {
            printer.device.createRfcommSocketToServiceRecord(service.uuid)
        } catch (security: SecurityException) {
            throw permissionError(security)
        } catch (failure: Exception) {
            throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.IO, "${service.label} socket creation failed", failure)
        }
        return suspendCancellableCoroutine { continuation ->
            val completed = AtomicBoolean(false)
            val timeout = connectTimer.schedule({
                if (completed.compareAndSet(false, true)) {
                    runCatching { socket.close() }
                    if (continuation.isActive) continuation.resumeWithException(
                        BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.CONNECT_TIMEOUT, "${service.label} connect timed out"),
                    )
                }
            }, timeoutMs, TimeUnit.MILLISECONDS)
            continuation.invokeOnCancellation {
                completed.set(true)
                timeout.cancel(false)
                runCatching { socket.close() }
            }
            connectExecutor.execute {
                try {
                    socket.connect()
                    timeout.cancel(false)
                    if (completed.compareAndSet(false, true)) {
                        if (continuation.isActive) continuation.resumeWith(Result.success(BluetoothSocketConnection(socket)))
                        else runCatching { socket.close() }
                    } else {
                        runCatching { socket.close() }
                    }
                } catch (security: SecurityException) {
                    timeout.cancel(false)
                    runCatching { socket.close() }
                    if (completed.compareAndSet(false, true) && continuation.isActive) continuation.resumeWithException(permissionError(security))
                } catch (failure: Exception) {
                    timeout.cancel(false)
                    runCatching { socket.close() }
                    if (completed.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resumeWithException(BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.IO, "${service.label} RFCOMM connection failed", failure))
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission") // checkConnectPermission() is enforced before adapter/device calls.
    override suspend fun open(peerId: String, serviceUuid: String, connectTimeoutMs: Long): BluetoothSocketConnection {
        checkConnectPermission()
        val bt = adapter ?: throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.UNSUPPORTED, "Bluetooth is not supported")
        if (!bt.isEnabled) throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.DISABLED, "Bluetooth is disabled")
        val device = try {
            bt.bondedDevices.firstOrNull { it.address == peerId }
        } catch (security: SecurityException) {
            throw permissionError(security)
        } ?: throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.NOT_PAIRED, "Selected device is no longer paired")
        val service = RfcommService.entries.firstOrNull { it.uuid.toString().equals(serviceUuid, ignoreCase = true) }
            ?: throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.IO, "Unsupported diagnostic UUID")
        return connect(PairedPrinter(device.name.orEmpty(), device, device.name.orEmpty().contains("PD221", true), runCatching { device.bluetoothClass?.deviceClass }.getOrNull(), runCatching { device.uuids?.map { it.uuid }.orEmpty().toSet() }.getOrDefault(emptySet())), service, connectTimeoutMs)
    }

    private fun ensureEnabled() {
        val bt = adapter ?: throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.UNSUPPORTED, "Bluetooth is not supported")
        if (!bt.isEnabled) throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.DISABLED, "Bluetooth is disabled")
    }

    private fun checkConnectPermission() {
        if (Build.VERSION.SDK_INT >= 31 && appContext.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            throw BluetoothDiagnosticException(BluetoothDiagnosticException.Kind.PERMISSION, "Nearby devices permission is required")
        }
    }

    private fun permissionError(cause: Throwable) = BluetoothDiagnosticException(
        BluetoothDiagnosticException.Kind.PERMISSION,
        "Bluetooth permission was denied or revoked",
        cause,
    )

    companion object {
        private val connectExecutor = Executors.newCachedThreadPool { runnable -> Thread(runnable, "pocketphoto-rfcomm-connect").apply { isDaemon = true } }
        private val connectTimer = Executors.newSingleThreadScheduledExecutor { runnable -> Thread(runnable, "pocketphoto-rfcomm-timeout").apply { isDaemon = true } }
        private val sdpTimer = Executors.newSingleThreadScheduledExecutor { runnable -> Thread(runnable, "pocketphoto-sdp-timeout").apply { isDaemon = true } }
    }
}

class BluetoothSocketConnection(internal val socket: BluetoothSocket) : ByteConnection {
    override val isConnected: Boolean get() = socket.isConnected
    private val timeoutInput by lazy { TimeoutInputStream(socket.inputStream) { socket.close() } }
    override val input get() = timeoutInput
    override val output get() = socket.outputStream
    override fun setReadTimeoutMillis(timeoutMs: Int) { timeoutInput.timeoutMillis = timeoutMs }
    override fun close() = socket.close()
}

private fun Intent.parcelableBluetoothDevice(name: String): BluetoothDevice? =
    if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(name, BluetoothDevice::class.java)
    else @Suppress("DEPRECATION") (getParcelableExtra(name) as? BluetoothDevice)

@Suppress("DEPRECATION")
private fun Intent.parcelableUuidArray(name: String): Array<android.os.ParcelUuid> =
    if (Build.VERSION.SDK_INT >= 33) getParcelableArrayExtra(name, android.os.ParcelUuid::class.java).orEmpty()
    else (getParcelableArrayExtra(name)?.filterIsInstance<android.os.ParcelUuid>()?.toTypedArray()).orEmpty()

private fun Array<android.os.ParcelUuid>?.orEmpty(): Array<android.os.ParcelUuid> = this ?: emptyArray()
