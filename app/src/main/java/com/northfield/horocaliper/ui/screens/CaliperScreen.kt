package com.northfield.horocaliper.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.northfield.horocaliper.data.local.CaliperMeasurementEntity
import com.northfield.horocaliper.domain.CaliperAxis
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.ReferenceObject
import com.northfield.horocaliper.ui.components.VernierCaliperCanvas
import com.northfield.horocaliper.ui.components.WristFitProportionArc
import com.northfield.horocaliper.ui.state.CaliperAction
import com.northfield.horocaliper.ui.state.CaliperStudioState
import com.northfield.horocaliper.ui.state.HoroViewModel
import java.io.File

@Composable
fun CaliperScreen(
    state: CaliperStudioState,
    recentMeasurements: List<CaliperMeasurementEntity>,
    viewModel: HoroViewModel,
    modifier: Modifier = Modifier,
) {
    val photoLaunchers = rememberCaliperPhotoLaunchers(viewModel)

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Optical Vernier Caliper",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        CaliperPhotoToolbar(
            hasPhoto = state.photoBitmap != null,
            isCalibrationMode = state.isCalibrationMode,
            onToggleCalibration = {
                viewModel.onCaliper(CaliperAction.ToggleCalibration(!state.isCalibrationMode))
            },
            onCaptureCamera = photoLaunchers.onCaptureCamera,
            onPickPhoto = photoLaunchers.onPickPhoto,
            onClearPhoto = { viewModel.onCaliper(CaliperAction.ClearPhoto) },
        )

        ReferenceSelectorRow(
            selected = state.referenceObject,
            onSelect = { viewModel.onCaliper(CaliperAction.SelectReference(it)) },
        )

        AxisSelectorRow(
            selected = state.activeAxis,
            onSelect = { viewModel.onCaliper(CaliperAction.SelectAxis(it)) },
        )

        VernierCaliperCanvas(
            state = state,
            onReadingChanged = { viewModel.onCaliper(CaliperAction.UpdateReadingMm(it)) },
            onReferenceSpanChanged = { viewModel.onCaliper(CaliperAction.UpdateReferenceSpanPx(it)) },
            onZoomChanged = { viewModel.onCaliper(CaliperAction.SetZoom(it)) },
        )

        MicrometerControlBar(
            state = state,
            onNudge = { viewModel.onCaliper(CaliperAction.NudgeReadingMm(it)) },
            onZoomChanged = { viewModel.onCaliper(CaliperAction.SetZoom(it)) },
            onToggleZoomLock = { viewModel.onCaliper(CaliperAction.ToggleZoomLock) },
        )

        ReadingSummaryStrip(state = state)

        WristFitProportionArc(
            assessment = state.wristFit,
            lugToLugMm = state.readings.lugToLugMm,
            wristWidthMm = state.wristWidthMm,
        )

        WristWidthSliderCard(
            wristWidthMm = state.wristWidthMm,
            labelDraft = state.labelDraft,
            onWristWidthChanged = { viewModel.onCaliper(CaliperAction.SetWristWidthMm(it)) },
            onLabelChanged = { viewModel.onCaliper(CaliperAction.SetLabelDraft(it)) },
        )

        CaliperActionButtons(
            onSaveReading = { viewModel.onCaliper(CaliperAction.SaveReading) },
            onSendToVault = { viewModel.onCaliper(CaliperAction.SendToWatchDraft) },
        )

        if (recentMeasurements.isNotEmpty()) {
            RecentCalipersCard(recent = recentMeasurements.take(4))
        }

        Spacer(Modifier.height(12.dp))
    }
}

private class CaliperPhotoLaunchers(
    val onCaptureCamera: () -> Unit,
    val onPickPhoto: () -> Unit,
)

@Composable
private fun rememberCaliperPhotoLaunchers(viewModel: HoroViewModel): CaliperPhotoLaunchers {
    val context = LocalContext.current
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val uri = pendingCaptureUri
            if (success && uri != null) {
                viewModel.onCaliper(CaliperAction.LoadPhotoUri(uri))
            }
        }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                val uri = createCaptureUri(context)
                pendingCaptureUri = uri
                takePictureLauncher.launch(uri)
            } else {
                viewModel.postMessage("Camera permission declined. Pick a watch photo or use Studio mode.")
            }
        }

    val pickPhotoLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.onCaliper(CaliperAction.LoadPhotoUri(uri))
            }
        }

    return CaliperPhotoLaunchers(
        onCaptureCamera = {
            val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            if (granted) {
                val uri = createCaptureUri(context)
                pendingCaptureUri = uri
                takePictureLauncher.launch(uri)
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        },
        onPickPhoto = {
            pickPhotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
    )
}

@Composable
private fun CaliperActionButtons(
    onSaveReading: () -> Unit,
    onSendToVault: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onSaveReading,
            modifier = Modifier.weight(1f).testTag("save_caliper_reading_button"),
        ) {
            Icon(Icons.Outlined.Save, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("Save Reading")
        }
        Button(
            onClick = onSendToVault,
            modifier = Modifier.weight(1f).testTag("create_watch_from_caliper_button"),
        ) {
            Icon(Icons.Outlined.Watch, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("To Watch Box")
        }
    }
}

@Composable
private fun CaliperPhotoToolbar(
    hasPhoto: Boolean,
    isCalibrationMode: Boolean,
    onToggleCalibration: () -> Unit,
    onCaptureCamera: () -> Unit,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = isCalibrationMode,
            onClick = onToggleCalibration,
            label = { Text(if (isCalibrationMode) "Lock Ref Scale" else "Calibrate Ref") },
            leadingIcon = { Icon(Icons.Outlined.Straighten, contentDescription = null) },
            modifier = Modifier.testTag("calibrate_ref_chip"),
        )
        OutlinedButton(onClick = onCaptureCamera) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 3.dp))
            Text("Camera")
        }
        OutlinedButton(onClick = onPickPhoto) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 3.dp))
            Text("Photo")
        }
        if (hasPhoto) {
            TextButton(onClick = onClearPhoto) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear photo")
                Text("Studio")
            }
        }
    }
}

@Composable
private fun ReferenceSelectorRow(
    selected: ReferenceObject,
    onSelect: (ReferenceObject) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReferenceObject.entries.forEach { ref ->
            FilterChip(
                selected = selected == ref,
                onClick = { onSelect(ref) },
                label = { Text(ref.displayName) },
                modifier = Modifier.testTag("ref_chip_${ref.id}"),
            )
        }
    }
}

@Composable
private fun AxisSelectorRow(
    selected: CaliperAxis,
    onSelect: (CaliperAxis) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CaliperAxis.entries.forEach { axis ->
            FilterChip(
                selected = selected == axis,
                onClick = { onSelect(axis) },
                label = { Text(axis.label) },
                modifier = Modifier.testTag("axis_chip_${axis.id}"),
            )
        }
    }
}

@Composable
private fun MicrometerControlBar(
    state: CaliperStudioState,
    onNudge: (Double) -> Unit,
    onZoomChanged: (Float) -> Unit,
    onToggleZoomLock: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onNudge(-0.5) },
                        modifier = Modifier.testTag("nudge_minus_button"),
                    ) {
                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease 0.5 millimeter")
                    }
                    Text(
                        text = "${CaliperEngine.formatMm(state.activeReadingMm)} mm",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    IconButton(
                        onClick = { onNudge(0.5) },
                        modifier = Modifier.testTag("nudge_plus_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Increase 0.5 millimeter")
                    }
                }
                IconButton(
                    onClick = onToggleZoomLock,
                    modifier = Modifier.testTag("zoom_lock_button"),
                ) {
                    Icon(
                        imageVector = if (state.isZoomLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = if (state.isZoomLocked) "Unlock zoom" else "Lock zoom",
                    )
                }
            }
            Slider(
                value = state.zoomFactor,
                onValueChange = onZoomChanged,
                enabled = !state.isZoomLocked,
                valueRange = CaliperEngine.MIN_ZOOM..CaliperEngine.MAX_ZOOM,
            )
        }
    }
}

@Composable
private fun ReadingSummaryStrip(state: CaliperStudioState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricChip("DIA", "${CaliperEngine.formatMm(state.readings.caseDiameterMm)} mm", Modifier.weight(1f))
        MetricChip("L2L", "${CaliperEngine.formatMm(state.readings.lugToLugMm)} mm", Modifier.weight(1f))
        MetricChip("LUG", "${CaliperEngine.formatMm(state.readings.lugWidthMm)} mm", Modifier.weight(1f))
        MetricChip("THK", "${CaliperEngine.formatMm(state.readings.thicknessMm)} mm", Modifier.weight(1f))
    }
}

@Composable
private fun MetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun WristWidthSliderCard(
    wristWidthMm: Double,
    labelDraft: String,
    onWristWidthChanged: (Double) -> Unit,
    onLabelChanged: (String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = labelDraft,
                onValueChange = onLabelChanged,
                label = { Text("Watch / Scan Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("caliper_label_input"),
            )
            Text(
                text = "Flat Wrist Width: ${CaliperEngine.formatMm(wristWidthMm)} mm",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Slider(
                value = wristWidthMm.toFloat(),
                onValueChange = { onWristWidthChanged(it.toDouble()) },
                valueRange = 42f..78f,
            )
        }
    }
}

@Composable
private fun RecentCalipersCard(recent: List<CaliperMeasurementEntity>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Recent Caliper Captures",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            recent.forEach { item ->
                Text(
                    text =
                        "${item.label}: ${CaliperEngine.formatMm(item.caseDiameterMm)} x " +
                            "${CaliperEngine.formatMm(item.lugToLugMm)} mm Â· " +
                            "${CaliperEngine.formatMm(item.lugWidthMm)} mm lugs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun createCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "captures").apply { mkdirs() }
    val file = File(dir, "caliper_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
