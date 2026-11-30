package com.kimvuelle.media.pocketphoto.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.unit.dp
import com.kimvuelle.media.pocketphoto.BuildConfig
import com.kimvuelle.media.pocketphoto.DiagnosticViewModel
import com.kimvuelle.media.pocketphoto.PhotoEditState
import com.kimvuelle.media.pocketphoto.PhotoFitMode
import com.kimvuelle.media.pocketphoto.R
import com.kimvuelle.media.pocketphoto.matchesMediaProfile
import com.kimvuelle.media.pocketphoto.bluetooth.PairedPrinter
import com.kimvuelle.media.pocketphoto.protocol.PrintJobState
import java.text.DateFormat
import java.util.Date

private enum class AppPage { HOME, EDIT, PREVIEW, PRINTERS, SETTINGS, APP_INFO, DIAGNOSTICS }
private enum class EditTool { CROP, BRIGHTNESS, CONTRAST, SATURATION }
enum class AppThemeChoice { SYSTEM, LIGHT, DARK }

internal fun themeChoiceForToggles(useSystemTheme: Boolean, darkTheme: Boolean): AppThemeChoice = when {
    useSystemTheme -> AppThemeChoice.SYSTEM
    darkTheme -> AppThemeChoice.DARK
    else -> AppThemeChoice.LIGHT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketPhotoApp(
    viewModel: DiagnosticViewModel,
    onPickImage: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onChangeLanguage: (String) -> Unit,
    themeChoice: AppThemeChoice,
    onThemeChange: (AppThemeChoice) -> Unit,
    nfcEnabled: Boolean,
    currentLanguage: String,
    onNfcChange: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onRequestScanPermission: () -> Unit,
    onExportJson: () -> Unit,
    onExportText: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val logs by viewModel.logs.collectAsState()
    var pageName by rememberSaveable { mutableStateOf(AppPage.HOME.name) }
    var approveDialog by remember { mutableStateOf(false) }
    var modelConfirmed by remember { mutableStateOf(false) }
    var mediaConfirmed by remember { mutableStateOf(false) }
    var approvedPeerId by remember { mutableStateOf("") }
    var approvedImageIdentity by remember { mutableStateOf("") }
    var approvedImageLength by remember { mutableStateOf(0L) }
    var approvedTargetName by remember { mutableStateOf("") }
    var approvedImageLabel by remember { mutableStateOf("") }
    var showLeaveEditor by remember { mutableStateOf(false) }
    var showUnregister by remember { mutableStateOf(false) }
    var showDeviceInfoConsent by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }
    var languageTarget by remember { mutableStateOf(currentLanguage) }
    val page = runCatching { AppPage.valueOf(pageName) }.getOrDefault(AppPage.HOME)
    val image = state.preparedImage
    val selected = state.selectedPrinter
    val targetName = state.selectedPrinterCustomName ?: selected?.name?.takeIf(String::isNotBlank) ?: "Pocket Photo · model unconfirmed"
    val connected = state.activeConnectionStatus.startsWith("Connected")
    val strings = listOf(R.string.home, R.string.printers, R.string.settings)
    val pages = listOf(AppPage.HOME, AppPage.PRINTERS, AppPage.SETTINGS)
    val iconPairs = listOf(
        R.drawable.ic_home_filled to R.drawable.ic_home_outlined,
        R.drawable.ic_print_filled to R.drawable.ic_print_outlined,
        R.drawable.ic_settings_filled to R.drawable.ic_settings_outlined,
    )

    fun leaveEditor() {
        showLeaveEditor = false
        pageName = AppPage.HOME.name
    }
    BackHandler(enabled = page in setOf(AppPage.EDIT, AppPage.PREVIEW, AppPage.APP_INFO)) {
        when (page) {
            AppPage.EDIT -> showLeaveEditor = true
            AppPage.PREVIEW -> pageName = AppPage.HOME.name
            AppPage.APP_INFO -> pageName = AppPage.SETTINGS.name
            else -> Unit
        }
    }

    Scaffold(
        topBar = { TopAppBar(
            navigationIcon = {
                if (page in setOf(AppPage.EDIT, AppPage.PREVIEW, AppPage.APP_INFO)) {
                    IconButton(onClick = {
                        when (page) {
                            AppPage.EDIT -> showLeaveEditor = true
                            AppPage.PREVIEW -> pageName = AppPage.HOME.name
                            AppPage.APP_INFO -> pageName = AppPage.SETTINGS.name
                            else -> Unit
                        }
                    }) { androidx.compose.material3.Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                }
            },
            title = { Text(stringResource(when (page) {
            AppPage.HOME -> R.string.app_name
            AppPage.EDIT -> R.string.edit_photo
            AppPage.PREVIEW -> R.string.print_preview
            AppPage.PRINTERS -> R.string.printers
            AppPage.SETTINGS -> R.string.settings
            AppPage.APP_INFO -> R.string.view_app_details
            AppPage.DIAGNOSTICS -> R.string.advanced_diagnostics
        })) },
            actions = {
                if (page == AppPage.EDIT) IconButton(onClick = { viewModel.updatePhotoEditState(PhotoEditState()) }) {
                    androidx.compose.material3.Icon(painterResource(R.drawable.ic_reset), stringResource(R.string.reset))
                }
            },
        ) },
        bottomBar = {
            if (page !in setOf(AppPage.EDIT, AppPage.PREVIEW)) NavigationBar {
                pages.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = page == item,
                        onClick = { pageName = item.name },
                        icon = {
                            androidx.compose.material3.Icon(
                                painter = painterResource(if (page == item) iconPairs[index].first else iconPairs[index].second),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        label = { Text(stringResource(strings[index])) },
                    )
                }
            }
        },
    ) { padding ->
        when (page) {
            AppPage.HOME -> HomePage(
                modifier = Modifier.padding(padding), state = state, connected = connected, targetName = targetName,
                connectionLabel = stringResource(if (connected) R.string.printer_connected else if (state.activeConnectionStatus.startsWith("Connecting")) R.string.printer_connecting else R.string.printer_disconnected),
                onPick = onPickImage, onEdit = { pageName = AppPage.EDIT.name },
                onPreview = { pageName = AppPage.PREVIEW.name }, onPrinters = { pageName = AppPage.PRINTERS.name },
            )
            AppPage.EDIT -> EditorPage(Modifier.padding(padding), state.photoEditState, state.imagePreview, state.isRenderingEdit, state.selectedPrintMedia,
                message = state.imagePreparationMessage, onChange = viewModel::updatePhotoEditState, onDone = { pageName = AppPage.PREVIEW.name })
            AppPage.PREVIEW -> PreviewPage(
                Modifier.padding(padding), state = state, imageLabel = image?.let { "${it.width} × ${it.height}" } ?: "—",
                targetName = targetName, connected = connected, mediaProfile = state.selectedPrintMedia,
                onEdit = { pageName = AppPage.EDIT.name },
                onApprove = {
                    modelConfirmed = false; mediaConfirmed = false
                    approvedPeerId = selected?.device?.address.orEmpty()
                    approvedImageIdentity = image?.file?.canonicalPath.orEmpty()
                    approvedImageLength = image?.file?.length() ?: 0L
                    approvedTargetName = targetName
                    approvedImageLabel = image?.let { "${it.displayName} · ${it.width} × ${it.height} · ${it.file.length()} bytes" }.orEmpty()
                    approveDialog = true
                },
            )
            AppPage.PRINTERS -> PrinterPage(
                Modifier.padding(padding), state = state, onSelect = viewModel::selectPrinter,
                nfcEnabled = nfcEnabled,
                onDefault = viewModel::setDefaultPrinter, onConnect = viewModel::connectSelectedPrinter,
                onDisconnect = viewModel::disconnectPrinter, onBluetooth = onOpenBluetoothSettings,
                onRename = viewModel::setSelectedPrinterCustomName,
                onPairNfc = viewModel::pairNfcPrinter,
                onRevalidate = { pageName = AppPage.DIAGNOSTICS.name },
                onUnregister = { showUnregister = true },
                onReadInfo = { showDeviceInfoConsent = true },
            )
            AppPage.SETTINGS -> SettingsPage(
                Modifier.padding(padding), themeChoice, onThemeChange, nfcEnabled, onNfcChange, currentLanguage,
                onLanguageDialog = { languageTarget = currentLanguage; showLanguage = true }, onAppInfo = { pageName = AppPage.APP_INFO.name },
                onPermission = onRequestPermission, onBluetooth = onEnableBluetooth,
                onDiagnostics = { pageName = AppPage.DIAGNOSTICS.name },
            )
            AppPage.APP_INFO -> AppInfoPage(Modifier.padding(padding))
            AppPage.DIAGNOSTICS -> DiagnosticScreen(
                viewModel = viewModel,
                onRequestPermission = onRequestPermission,
                onEnableBluetooth = onEnableBluetooth,
                onRequestScanPermission = onRequestScanPermission,
                onPickImage = onPickImage,
                onExportJson = onExportJson, onExportText = onExportText,
            )
        }
    }
    if (showLeaveEditor) AlertDialog(
        onDismissRequest = { showLeaveEditor = false },
        title = { Text(stringResource(R.string.leave_editor_title)) },
        text = { Text(stringResource(R.string.leave_editor_body)) },
        confirmButton = { TextButton(onClick = ::leaveEditor) { Text(stringResource(R.string.leave_editor)) } },
        dismissButton = { TextButton(onClick = { showLeaveEditor = false }) { Text(stringResource(R.string.keep_editing)) } },
    )
    if (showUnregister) AlertDialog(
        onDismissRequest = { showUnregister = false },
        title = { Text(stringResource(R.string.unregister_confirm_title)) },
        text = { Text(stringResource(R.string.unregister_confirm_body)) },
        confirmButton = { TextButton(onClick = { showUnregister = false; viewModel.unregisterSelectedPrinter() }) { Text(stringResource(R.string.unregister_confirm_action)) } },
        dismissButton = { TextButton(onClick = { showUnregister = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (showDeviceInfoConsent) AlertDialog(
        onDismissRequest = { showDeviceInfoConsent = false },
        title = { Text(stringResource(R.string.refresh_info_title)) },
        text = { Text(stringResource(R.string.refresh_info_consent)) },
        confirmButton = { TextButton(onClick = { showDeviceInfoConsent = false; viewModel.requestDeviceInfoOnce() }) { Text(stringResource(R.string.refresh_info)) } },
        dismissButton = { TextButton(onClick = { showDeviceInfoConsent = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (showLanguage) AlertDialog(
        onDismissRequest = { showLanguage = false }, title = { Text(stringResource(R.string.select_language)) },
        text = {
            Column {
                listOf("" to R.string.use_system_language, "ko" to R.string.korean, "en" to R.string.english).forEach { (tag, label) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { languageTarget = tag }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = languageTarget == tag, onClick = { languageTarget = tag })
                        Text(stringResource(label))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showLanguage = false; onChangeLanguage(languageTarget) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = { showLanguage = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (approveDialog) {
        AlertDialog(
            onDismissRequest = { approveDialog = false },
            title = { Text(stringResource(R.string.approve_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${stringResource(R.string.target_printer)}: $approvedTargetName")
                    Text("${stringResource(R.string.image_details)}: $approvedImageLabel")
                    Text(stringResource(R.string.approve_body))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(modelConfirmed, { modelConfirmed = it }); Text(stringResource(R.string.approve_model))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(mediaConfirmed, { mediaConfirmed = it }); Text(stringResource(R.string.approve_media))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    approveDialog = false
                    if (approvedPeerId.isNotBlank() && approvedImageIdentity.isNotBlank()) {
                        viewModel.approveAndPrint(modelConfirmed, mediaConfirmed, approvedPeerId, approvedImageIdentity, approvedImageLength)
                    }
                    modelConfirmed = false; mediaConfirmed = false
                }, enabled = modelConfirmed && mediaConfirmed && image != null && selected != null) { Text(stringResource(R.string.approve_once)) }
            },
            dismissButton = { TextButton(onClick = { approveDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun HomePage(
    modifier: Modifier, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState, connected: Boolean,
    targetName: String, connectionLabel: String, onPick: () -> Unit, onEdit: () -> Unit, onPreview: () -> Unit, onPrinters: () -> Unit,
) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp)) {
        item {
            Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(Modifier.fillMaxWidth().clickable(onClick = onPrinters)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(painterResource(R.drawable.ic_print_outlined), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.printer_status_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (targetName.startsWith("Pocket Photo ·")) stringResource(R.string.printer_not_registered) else targetName, style = MaterialTheme.typography.titleMedium)
                    }
                        Text(connectionLabel, style = MaterialTheme.typography.labelLarge, color = connectionStatusColor(connected, state.activeConnectionStatus.startsWith("Connecting")))
                }
            }
        }
        item {
            state.imagePreview?.let { Image(it.asImageBitmap(), stringResource(R.string.image_details), Modifier.fillMaxWidth().height(360.dp), contentScale = ContentScale.Fit) }
                ?: Card(Modifier.fillMaxWidth().height(220.dp).clickable(onClick = onPick)) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.material3.Icon(painterResource(R.drawable.ic_photo_add), stringResource(R.string.photo_add), Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp)); Text(stringResource(R.string.no_photo))
                        }
                    }
                }
        }
        item { Button(onClick = onPick, Modifier.fillMaxWidth()) { androidx.compose.material3.Icon(painterResource(R.drawable.ic_gallery), null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.choose_photo)) } }
        if (state.preparedImage != null) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onEdit, Modifier.weight(1f)) { Text(stringResource(R.string.edit)) }
                Button(onClick = onPreview, Modifier.weight(1f), enabled = connected && !state.isRenderingEdit) { Text(stringResource(R.string.review_print)) }
            }
        }
    }
}

@Composable
private fun EditorPage(
    modifier: Modifier, edit: PhotoEditState, bitmap: Bitmap?, rendering: Boolean,
    mediaProfile: com.kimvuelle.media.pocketphoto.PrintMediaProfile?,
    message: String?, onChange: (PhotoEditState) -> Unit, onDone: () -> Unit,
) {
    var tool by rememberSaveable { mutableStateOf(EditTool.CROP.name) }
    val selectedTool = runCatching { EditTool.valueOf(tool) }.getOrDefault(EditTool.CROP)
    Column(modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp).padding(top = 4.dp), contentAlignment = Alignment.Center) {
            val outputAspect = bitmap?.takeUnless { it.isRecycled }?.let { it.width.toFloat() / it.height.toFloat() } ?: mediaProfile?.imageAreaAspect ?: 1f
            val gestureModifier = Modifier.fillMaxHeight().aspectRatio(outputAspect)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                .pointerInput(edit.zoom, edit.panX, edit.panY, selectedTool) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        if (selectedTool == EditTool.CROP) {
                            onChange(edit.copy(
                                zoom = edit.zoom * zoomChange,
                                panX = edit.panX + pan.x / (size.width / 2f).coerceAtLeast(1f),
                                panY = edit.panY + pan.y / (size.height / 2f).coerceAtLeast(1f),
                            ))
                        }
                    }
                }
            if (bitmap != null && !bitmap.isRecycled) Image(
                bitmap.asImageBitmap(), stringResource(R.string.edit_photo), gestureModifier, contentScale = ContentScale.Fit,
            ) else Surface(gestureModifier, color = MaterialTheme.colorScheme.surfaceVariant) { }
        }
        Text(
            if (mediaProfile == null) stringResource(R.string.media_area_guide_unknown)
            else stringResource(R.string.preview_crop_guide, mediaProfile.imageAreaWidthMm, mediaProfile.imageAreaHeightMm),
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        if (rendering) Text(stringResource(R.string.rendering_preview), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            EditorActionButton(R.drawable.ic_rotate, R.string.rotate_photo) { onChange(edit.copy(rotationQuarterTurns = edit.rotationQuarterTurns + 1)) }
            EditorActionButton(R.drawable.ic_flip, R.string.flip) { onChange(edit.copy(flipHorizontal = !edit.flipHorizontal)) }
            EditorActionButton(R.drawable.ic_flip_vertical, R.string.flip_vertical) { onChange(edit.copy(flipVertical = !edit.flipVertical)) }
            EditorActionButton(R.drawable.ic_crop, R.string.crop_tools, selectedTool == EditTool.CROP) { tool = EditTool.CROP.name }
            EditorActionButton(R.drawable.ic_brightness, R.string.brightness_adjust, selectedTool == EditTool.BRIGHTNESS) { tool = EditTool.BRIGHTNESS.name }
            EditorActionButton(R.drawable.ic_contrast, R.string.contrast_adjust, selectedTool == EditTool.CONTRAST) { tool = EditTool.CONTRAST.name }
            EditorActionButton(R.drawable.ic_saturation, R.string.saturation_adjust, selectedTool == EditTool.SATURATION) { tool = EditTool.SATURATION.name }
        }
        Column(Modifier.weight(0.62f).fillMaxWidth().heightIn(min = 76.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (selectedTool) {
                EditTool.CROP -> {
                    FitModeSelector(edit.fitMode) { onChange(edit.copy(fitMode = it)) }
                    SliderRow(stringResource(R.string.zoom), edit.zoom, 1f..3f, "%.1f×".format(edit.zoom)) { onChange(edit.copy(zoom = it)) }
                    SliderRow(stringResource(R.string.pan_horizontal), edit.panX, -1f..1f, "%+d".format((edit.panX * 100).toInt())) { onChange(edit.copy(panX = it)) }
                    SliderRow(stringResource(R.string.pan_vertical), edit.panY, -1f..1f, "%+d".format((edit.panY * 100).toInt())) { onChange(edit.copy(panY = it)) }
                    Text(stringResource(R.string.pinch_pan_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                EditTool.BRIGHTNESS -> SliderRow(stringResource(R.string.brightness_adjust), edit.brightness, -100f..100f, "%+d".format(edit.brightness.toInt())) { onChange(edit.copy(brightness = it)) }
                EditTool.CONTRAST -> { val value = (edit.contrast - 1f) * 100f; SliderRow(stringResource(R.string.contrast_adjust), value, -50f..80f, "%+d".format(value.toInt())) { onChange(edit.copy(contrast = 1f + it / 100f)) } }
                EditTool.SATURATION -> { val value = (edit.saturation - 1f) * 100f; SliderRow(stringResource(R.string.saturation_adjust), value, -100f..100f, "%+d".format(value.toInt())) { onChange(edit.copy(saturation = 1f + it / 100f)) } }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Button(onClick = onDone, Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), enabled = !rendering && bitmap != null) { Text(stringResource(R.string.done)) }
    }
}

@Composable
private fun EditorActionButton(icon: Int, label: Int, selected: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.width(68.dp).heightIn(min = 60.dp).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        androidx.compose.material3.Icon(painterResource(icon), null, Modifier.size(24.dp), tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = TextAlign.Center, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, displayed: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text(displayed, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
    Slider(value = value, onValueChange = onChange, valueRange = range)
}

@Composable
private fun FitModeSelector(mode: PhotoFitMode, onMode: (PhotoFitMode) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            PhotoFitMode.FILL_PAPER to R.string.fill_paper,
            PhotoFitMode.FIT_FULL_IMAGE to R.string.fit_full,
            PhotoFitMode.ORIGINAL_ASPECT to R.string.original_ratio,
            PhotoFitMode.CUSTOM to R.string.custom_crop,
        ).forEach { (item, label) ->
            FilterChip(
                selected = mode == item,
                onClick = { onMode(item) },
                label = { Text(stringResource(label), maxLines = 1) },
                leadingIcon = { androidx.compose.material3.Icon(painterResource(fitModeIcon(item)), null, Modifier.size(18.dp)) },
            )
        }
    }
}

private fun fitModeIcon(mode: PhotoFitMode): Int = when (mode) {
    PhotoFitMode.FILL_PAPER -> R.drawable.ic_fit_paper
    PhotoFitMode.FIT_FULL_IMAGE -> R.drawable.ic_fit_full
    PhotoFitMode.ORIGINAL_ASPECT -> R.drawable.ic_fit_original
    PhotoFitMode.CUSTOM -> R.drawable.ic_fit_custom
}

@Composable
private fun PreviewPage(
    modifier: Modifier, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState,
    imageLabel: String, targetName: String, connected: Boolean,
    mediaProfile: com.kimvuelle.media.pocketphoto.PrintMediaProfile?, onEdit: () -> Unit, onApprove: () -> Unit,
) {
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)) {
            item {
                Card(Modifier.fillMaxWidth().height(330.dp), shape = RoundedCornerShape(20.dp)) {
                    val imageAspect = state.preparedImage?.let { it.width.toFloat() / it.height.toFloat() } ?: mediaProfile?.imageAreaAspect ?: 1f
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val paperAspect = mediaProfile?.paperAspect ?: imageAspect
                        val paperWidth = minOf(maxWidth, maxHeight * paperAspect)
                        val paperHeight = paperWidth / paperAspect
                        Box(Modifier.width(paperWidth).height(paperHeight).background(Color.White), contentAlignment = Alignment.Center) {
                            val areaAspect = mediaProfile?.imageAreaAspect ?: imageAspect
                            Box(Modifier.fillMaxHeight().aspectRatio(areaAspect), contentAlignment = Alignment.Center) {
                                state.imagePreview?.takeUnless { it.isRecycled }?.let {
                                    Image(it.asImageBitmap(), stringResource(R.string.print_preview), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                                } ?: Text(stringResource(R.string.no_photo), color = Color.DarkGray)
                            }
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.preview_printer_state, targetName, stringResource(if (connected) R.string.status_connected else R.string.status_disconnected)), style = MaterialTheme.typography.titleMedium) }
            item { Text(stringResource(R.string.one_copy), style = MaterialTheme.typography.bodyLarge) }
            item {
                Text(
                    mediaProfile?.let { stringResource(R.string.paper_size, it.paperWidthMm, it.paperHeightMm) }
                        ?: stringResource(R.string.paper_size_unknown), style = MaterialTheme.typography.bodyLarge,
                )
            }
            item { OutlinedButton(onClick = onEdit, Modifier.fillMaxWidth()) { androidx.compose.material3.Icon(painterResource(R.drawable.ic_crop), null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.edit_photo_again)) } }
            item {
                Card(Modifier.fillMaxWidth().clickable { showDetails = !showDetails }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.preview_details), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Text(if (showDetails) "−" else "+", color = MaterialTheme.colorScheme.primary)
                        }
                        if (showDetails) {
                            InfoLine(stringResource(R.string.image_details), imageLabel)
                            InfoLine(stringResource(R.string.format_jpeg), state.preparedImage?.mimeType ?: stringResource(R.string.not_available))
                            InfoLine(stringResource(R.string.image_size), state.preparedImage?.file?.length()?.let(::readableFileSize) ?: stringResource(R.string.not_available))
                        }
                    }
                }
            }
            state.printMessage?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
            if (state.printJob.state != PrintJobState.IDLE) item { Text(stringResource(R.string.print_transfer_state, state.printJob.state.name)) }
        }
        if (!BuildConfig.REAL_BLUETOOTH_PUT_ENABLED) Text(stringResource(R.string.print_button_locked), Modifier.padding(horizontal = 4.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = onApprove,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            enabled = BuildConfig.REAL_BLUETOOTH_PUT_ENABLED && connected && state.registrationComplete &&
                state.identification?.modelIdentity == com.kimvuelle.media.pocketphoto.ModelIdentity.USER_CONFIRMED &&
                state.selectedPrinterProfile?.id == com.kimvuelle.media.pocketphoto.PrinterProfileRegistry.PD221.id &&
                state.preparedImage?.matchesMediaProfile(state.selectedPrinterProfile) == true && !state.isRenderingEdit && state.busyAction == null,
        ) { Text(stringResource(R.string.review_print)) }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value) }
}

private fun readableFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> "%.1f MiB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> "%.1f KiB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun PrinterPage(
    modifier: Modifier, state: com.kimvuelle.media.pocketphoto.DiagnosticUiState,
    nfcEnabled: Boolean,
    onSelect: (String) -> Unit, onDefault: (String) -> Unit, onConnect: () -> Unit, onDisconnect: () -> Unit,
    onBluetooth: () -> Unit,
    onRename: (String?) -> Unit, onUnregister: () -> Unit, onPairNfc: () -> Unit,
    onRevalidate: () -> Unit, onReadInfo: () -> Unit,
) {
    var renameValue by rememberSaveable { mutableStateOf("") }
    var showRename by rememberSaveable { mutableStateOf(false) }
    var menuDeviceId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPrinter = state.selectedPrinter
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.registered_printers), style = MaterialTheme.typography.titleLarge) }
        if (state.registrations.isEmpty()) item { Text(stringResource(R.string.no_saved_printers), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(state.registrations, key = { it.deviceId }) { registration ->
            val isSelected = registration.deviceId == state.selectedPeerId
            val name = registration.customName ?: registration.bluetoothName.ifBlank { stringResource(R.string.printer_name_fallback) }
            val connected = isSelected && state.activeConnectionStatus.startsWith("Connected")
            val connecting = isSelected && state.activeConnectionStatus.startsWith("Connecting")
            val info = if (state.deviceInfoPeerId == registration.deviceId) {
                if (state.deviceInfoIsCurrent) state.deviceInfo else state.cachedDeviceInfo
            } else null
            Card(Modifier.fillMaxWidth().clickable { onSelect(registration.deviceId) }, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(painterResource(R.drawable.ic_print_outlined), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                            Text(registration.confirmedModel ?: stringResource(R.string.printer_model_unknown), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (registration.lastUsed) Text(stringResource(R.string.default_printer_label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Box {
                            IconButton(onClick = { menuDeviceId = registration.deviceId }) {
                                androidx.compose.material3.Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menuDeviceId == registration.deviceId, onDismissRequest = { menuDeviceId = null }) {
                                if (!registration.lastUsed) DropdownMenuItem(text = { Text(stringResource(R.string.set_default)) }, onClick = { menuDeviceId = null; onDefault(registration.deviceId) })
                                DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menuDeviceId = null; onSelect(registration.deviceId); renameValue = registration.customName.orEmpty(); showRename = true })
                                DropdownMenuItem(text = { Text(stringResource(R.string.revalidate)) }, onClick = { menuDeviceId = null; onSelect(registration.deviceId); onRevalidate() })
                                DropdownMenuItem(text = { Text(stringResource(R.string.remove)) }, onClick = { menuDeviceId = null; onSelect(registration.deviceId); onUnregister() })
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("●", color = connectionStatusColor(connected, connecting))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (connected) R.string.status_connected else if (connecting) R.string.status_connecting else R.string.status_disconnected), style = MaterialTheme.typography.labelLarge, color = connectionStatusColor(connected, connecting))
                    }
                    Text(stringResource(R.string.last_connection, registration.lastConnectedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: stringResource(R.string.never_observed)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (info != null) {
                        HorizontalDivider()
                        val observed = state.deviceInfoObservedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: stringResource(R.string.never_observed)
                        Text(stringResource(if (state.deviceInfoIsCurrent) R.string.info_current else R.string.info_from_cache, observed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.battery_raw_value, info.batteryRaw), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.battery_original_display), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.print_count_value, info.printCount), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.preview_details) + ": " + stringResource(R.string.not_print_verified), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(localizedPrinterStatus(info.statusCode), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(stringResource(R.string.info_not_read), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isSelected && connected) OutlinedButton(onClick = onDisconnect) { Text(stringResource(R.string.disconnect)) }
                        else Button(onClick = { onSelect(registration.deviceId); onConnect() }, enabled = state.busyAction == null) { Text(stringResource(R.string.connect)) }
                        OutlinedButton(onClick = { onSelect(registration.deviceId); onReadInfo() }, enabled = isSelected && registration.confirmedModel == "PD221" && registration.compatibility == com.kimvuelle.media.pocketphoto.CompatibilityState.PROTOCOL_VERIFIED && state.busyAction == null) { Text(stringResource(R.string.refresh_info)) }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.add_printer), style = MaterialTheme.typography.titleLarge)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.nfcPairingRequired) {
                        OutlinedButton(onClick = onPairNfc, Modifier.fillMaxWidth(), enabled = state.busyAction == null) {
                            androidx.compose.material3.Icon(painterResource(R.drawable.ic_bluetooth), null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.nfc_pair_action))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.Icon(painterResource(R.drawable.ic_nfc), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(localizedNfcStatus(state.nfcStatus, state.nfcSupported, state.nfcSystemEnabled, state.nfcReaderActive, nfcEnabled), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = onBluetooth, Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(painterResource(R.drawable.ic_bluetooth), null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.connect_with_bluetooth))
                    }
                }
            }
        }
    }
    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(R.string.private_printer_name)) },
            text = { androidx.compose.material3.OutlinedTextField(renameValue, { renameValue = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { onRename(renameValue.ifBlank { null }); showRename = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun localizedPrinterStatus(code: Int): String = when (code) {
    0 -> stringResource(R.string.status_no_error)
    1 -> stringResource(R.string.status_busy)
    2, 15 -> stringResource(R.string.status_paper_jam)
    3 -> stringResource(R.string.status_no_paper)
    4 -> stringResource(R.string.status_wrong_paper)
    6 -> stringResource(R.string.status_cover_open)
    else -> stringResource(R.string.status_unknown)
}

@Composable
private fun SettingsPage(
    modifier: Modifier, theme: AppThemeChoice, onTheme: (AppThemeChoice) -> Unit,
    nfc: Boolean, onNfc: (Boolean) -> Unit, currentLanguage: String,
    onLanguageDialog: () -> Unit, onAppInfo: () -> Unit,
    onPermission: () -> Unit, onBluetooth: () -> Unit, onDiagnostics: () -> Unit,
) {
    val useSystemTheme = theme == AppThemeChoice.SYSTEM
    val darkTheme = when (theme) {
        AppThemeChoice.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        AppThemeChoice.LIGHT -> false
        AppThemeChoice.DARK -> true
    }
    val currentLanguageLabel = when (currentLanguage) { "ko" -> stringResource(R.string.korean); "en" -> stringResource(R.string.english); else -> stringResource(R.string.use_system_language) }
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)) {
        item { Text(stringResource(R.string.display_settings), style = MaterialTheme.typography.titleLarge) }
        item {
            SettingsCard {
                SettingsToggleRow(R.string.system_theme, R.drawable.ic_theme_system, useSystemTheme, enabled = true) { onTheme(themeChoiceForToggles(it, darkTheme)) }
                HorizontalDivider()
                SettingsToggleRow(
                    label = R.string.dark_mode,
                    icon = if (darkTheme) R.drawable.ic_moon else R.drawable.ic_sun,
                    checked = darkTheme,
                    enabled = !useSystemTheme,
                ) { onTheme(themeChoiceForToggles(useSystemTheme = false, darkTheme = it)) }
                if (useSystemTheme) Text(stringResource(R.string.system_theme_reason), Modifier.padding(horizontal = 14.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                SettingsListRow(R.drawable.ic_language, R.string.language, currentLanguageLabel, onLanguageDialog)
            }
        }
        item { Text(stringResource(R.string.connection_settings), style = MaterialTheme.typography.titleLarge) }
        item {
            SettingsCard {
                SettingsToggleRow(R.string.nfc_enabled, R.drawable.ic_nfc, nfc, enabled = true, onCheckedChange = onNfc)
                HorizontalDivider()
                SettingsListRow(R.drawable.ic_bluetooth, R.string.connect_with_bluetooth, null, onBluetooth)
                SettingsListRow(R.drawable.ic_permissions, R.string.permission_management, null, onPermission)
            }
        }
        item { Text(stringResource(R.string.app_information), style = MaterialTheme.typography.titleLarge) }
        item {
            SettingsCard {
                SettingsListRow(R.drawable.ic_diagnostics, R.string.advanced_diagnostics, null, onDiagnostics)
                SettingsListRow(R.drawable.ic_privacy, R.string.privacy_title, null, onAppInfo)
                SettingsListRow(R.drawable.ic_licenses, R.string.license_title, null, onAppInfo)
                SettingsListRow(R.drawable.ic_info, R.string.view_app_details, null, onAppInfo)
            }
        }
        item { Text(stringResource(R.string.app_version_short, BuildConfig.VERSION_NAME), Modifier.fillMaxWidth().padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) { Column(content = content) }
}

@Composable
private fun SettingsListRow(icon: Int, label: Int, value: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (value != null) Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AppInfoPage(modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(stringResource(R.string.about), style = MaterialTheme.typography.headlineSmall) }
        item { InfoCard(stringResource(R.string.app_version_short, BuildConfig.VERSION_NAME), stringResource(R.string.app_name)) }
        item { InfoCard(stringResource(R.string.app_package_details, BuildConfig.APPLICATION_ID), stringResource(R.string.about)) }
        item { InfoCard(stringResource(R.string.privacy_title), stringResource(R.string.privacy)) }
        item { InfoCard(stringResource(R.string.license_title), stringResource(R.string.licenses)) }
    }
}

@Composable
private fun SettingsToggleRow(
    label: Int,
    icon: Int?,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            androidx.compose.material3.Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun InfoCard(label: String, value: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) { Column(Modifier.padding(16.dp)) { Text(label, style = MaterialTheme.typography.labelLarge); Text(value, style = MaterialTheme.typography.bodyLarge) } }
}

@Composable
private fun localizedNfcStatus(status: String, supported: Boolean, systemEnabled: Boolean, readerActive: Boolean, preferenceEnabled: Boolean): String = when {
    !supported -> stringResource(R.string.nfc_missing)
    !systemEnabled -> stringResource(R.string.nfc_off)
    !preferenceEnabled -> stringResource(R.string.nfc_app_paused)
    status.contains("already connected", true) -> stringResource(R.string.nfc_already_connected)
    status.contains("not paired", true) || status.contains("system confirmation", true) -> stringResource(R.string.nfc_pairing_needed)
    status.contains("paired printer matched", true) || status.contains("pocket photo tag recognized", true) -> stringResource(R.string.nfc_tag_matched)
    status.contains("connecting over Bluetooth", true) -> stringResource(R.string.nfc_connecting)
    status.contains("invalid", true) || status.contains("not a recognized", true) -> stringResource(R.string.nfc_invalid)
    status.contains("could not read", true) || status.contains("read this NFC", true) -> stringResource(R.string.nfc_read_error)
    status.contains("tag detected", true) || status.contains("reading tag", true) -> stringResource(R.string.nfc_reading)
    status.contains("waiting for", true) || readerActive -> stringResource(R.string.nfc_waiting)
    status.contains("paused", true) -> stringResource(R.string.nfc_app_paused)
    else -> stringResource(R.string.nfc_ready)
}

@Composable
private fun connectionStatusColor(connected: Boolean, connecting: Boolean) = when {
    connected -> MaterialTheme.colorScheme.primary
    connecting -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}
