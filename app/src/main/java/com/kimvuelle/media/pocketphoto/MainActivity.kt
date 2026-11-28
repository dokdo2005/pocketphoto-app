package com.kimvuelle.media.pocketphoto

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import java.io.IOException

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: DiagnosticViewModel
    private var nfcAdapter: NfcAdapter? = null
    private val nfcTagReader = com.kimvuelle.media.pocketphoto.nfc.NfcTagReader()
    private var exportJsonPending = true
    private var pendingExportContent: String? = null

    private val scanPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionPreferences().edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
        viewModel.setPermissionState(granted)
    }
    private val enableBluetoothLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (hasConnectPermission()) viewModel.refreshPairedDevices()
    }
    private val imagePicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) viewModel.prepareImage(uri) }
    private val createJsonDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) writeExport(uri)
    }
    private val createTextDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) writeExport(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[DiagnosticViewModel::class.java]
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        viewModel.setNfcReaderStatus(nfcAdapter?.isEnabled == true, nfcAdapter != null)
        viewModel.setPermissionState(hasConnectPermission())
        setContent {
            com.kimvuelle.media.pocketphoto.ui.PocketPhotoTheme {
                com.kimvuelle.media.pocketphoto.ui.DiagnosticScreen(
                    viewModel = viewModel,
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT < 31) {
                            viewModel.setPermissionState(true)
                        } else {
                            val requestedBefore = permissionPreferences().getBoolean(KEY_PERMISSION_REQUESTED, false)
                            if (requestedBefore && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)) {
                                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                            } else {
                                permissionPreferences().edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
                                permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        }
                    },
                    onEnableBluetooth = { enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                    onRequestScanPermission = {
                        if (Build.VERSION.SDK_INT >= 31) scanPermissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
                        else scanPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                    },
                    onPickImage = { imagePicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onExportJson = { exportJsonPending = true; pendingExportContent = viewModel.exportJson(); createJsonDocumentLauncher.launch(DiagnosticExporter.suggestedBaseName() + ".json") },
                    onExportText = { exportJsonPending = false; pendingExportContent = viewModel.exportText(); createTextDocumentLauncher.launch(DiagnosticExporter.suggestedBaseName() + ".txt") },
                )
            }
        }
    }

    override fun onStop() {
        if (::viewModel.isInitialized) viewModel.onBackground()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) viewModel.setPermissionState(hasConnectPermission())
        val adapter = nfcAdapter
        if (adapter != null) {
            val enabled = runCatching {
                if (adapter.isEnabled) {
                    adapter.enableReaderMode(this, { tag: Tag ->
                        viewModel.onNfcTagDetected()
                        try {
                            val records = nfcTagReader.read(tag)
                            runOnUiThread { viewModel.onNfcRecordsRead(records) }
                        } catch (_: Exception) {
                            runOnUiThread { viewModel.onNfcReadFailure() }
                        }
                    }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, null)
                    true
                } else false
            }.getOrDefault(false)
            viewModel.setNfcReaderStatus(enabled, true)
        }
    }

    override fun onPause() {
        runCatching { nfcAdapter?.disableReaderMode(this) }
        super.onPause()
    }

    private fun hasConnectPermission(): Boolean = Build.VERSION.SDK_INT < 31 ||
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun writeExport(uri: Uri) {
        try {
            val content = pendingExportContent ?: if (exportJsonPending) viewModel.exportJson() else viewModel.exportText()
            val output = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Unable to open selected file")
            output.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            pendingExportContent = null
            Toast.makeText(this, "Diagnostic report saved", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            pendingExportContent = null
            Toast.makeText(this, "Could not save diagnostic report", Toast.LENGTH_LONG).show()
        }
    }

    private fun permissionPreferences() = getSharedPreferences(PREFERENCES, MODE_PRIVATE)

    private companion object {
        const val PREFERENCES = "pocketphoto-permissions"
        const val KEY_PERMISSION_REQUESTED = "bluetooth-connect-requested"
    }
}
