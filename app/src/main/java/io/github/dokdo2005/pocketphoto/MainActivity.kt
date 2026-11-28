package io.github.dokdo2005.pocketphoto

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: DiagnosticViewModel
    private var exportJsonPending = true

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setPermissionState(granted)
    }
    private val enableBluetoothLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (hasConnectPermission()) viewModel.refreshPairedDevices()
    }
    private val createDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument()) { uri ->
        if (uri != null) writeExport(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[DiagnosticViewModel::class.java]
        viewModel.setPermissionState(hasConnectPermission())
        setContent {
            io.github.dokdo2005.pocketphoto.ui.PocketPhotoTheme {
                io.github.dokdo2005.pocketphoto.ui.DiagnosticScreen(
                    viewModel = viewModel,
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT >= 31) permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        else viewModel.setPermissionState(true)
                    },
                    onEnableBluetooth = { enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                    onExportJson = { exportJsonPending = true; createDocumentLauncher.launch(DiagnosticExporter.suggestedBaseName() + ".json") },
                    onExportText = { exportJsonPending = false; createDocumentLauncher.launch(DiagnosticExporter.suggestedBaseName() + ".txt") },
                )
            }
        }
    }

    override fun onStop() {
        if (::viewModel.isInitialized) viewModel.stopDiagnostic()
        super.onStop()
    }

    private fun hasConnectPermission(): Boolean = Build.VERSION.SDK_INT < 31 ||
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun writeExport(uri: Uri) {
        val content = if (exportJsonPending) viewModel.exportJson() else viewModel.exportText()
        contentResolver.openOutputStream(uri, "wt")?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }
}
