package com.northfield.horocaliper.ui.screens

import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.TimepieceWithDrifts
import com.northfield.horocaliper.domain.BackupTimepieceRecord
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.SpecExportCodec
import com.northfield.horocaliper.domain.TimepieceAnalytics
import com.northfield.horocaliper.domain.WatchBoxStats
import com.northfield.horocaliper.ui.state.HoroViewModel
import com.northfield.horocaliper.ui.state.WatchBoxUiState

@Composable
fun WatchBoxScreen(
    uiState: WatchBoxUiState,
    isPro: Boolean,
    pendingWatchDraft: TimepieceEntity?,
    openDriftWatchId: String?,
    viewModel: HoroViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var deleteCandidate by remember { mutableStateOf<TimepieceEntity?>(null) }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Personal Watch Box",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = viewModel::exportCsvWatchBox,
                    modifier = Modifier.testTag("export_csv_button"),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("CSV")
                }
                Button(
                    onClick = viewModel::openNewWatchDialog,
                    modifier = Modifier.testTag("add_watch_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("Add")
                }
            }
        }

        when (uiState) {
            WatchBoxUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is WatchBoxUiState.Ready -> {
                if (uiState.watches.isEmpty()) {
                    EmptyWatchBoxCard(onAdd = viewModel::openNewWatchDialog)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            WatchBoxStatsCard(stats = uiState.stats, isPro = isPro)
                        }
                        items(uiState.watches, key = { it.timepiece.id }) { item ->
                            TimepieceCard(
                                item = item,
                                isRotation = item.timepiece.id == uiState.activeRotationId,
                                isPro = isPro,
                                onEdit = { viewModel.openEditWatchDialog(item.timepiece) },
                                onLogDrift = { viewModel.openDriftDialog(item.timepiece.id) },
                                onSetRotation = { viewModel.setRotationWidgetWatch(item.timepiece) },
                                onMeasureInCaliper = { viewModel.loadWatchIntoCaliper(item.timepiece) },
                                onMarkServiced = { viewModel.markWatchServicedToday(item.timepiece) },
                                onCopySpecCard = {
                                    val latestDrift =
                                        item.drifts.maxByOrNull { it.recordedAtEpochMs }?.driftSecondsPerDay
                                    val cardText =
                                        SpecExportCodec.formatForumSpecCard(
                                            watch = item.timepiece.toBackupModel(),
                                            latestDriftSecPerDay = latestDrift,
                                        )
                                    copyToClipboard(context, cardText)
                                    viewModel.postMessage("Copied forum spec card for ${item.timepiece.brand}.")
                                },
                                onExportPdf = { viewModel.exportInsurancePdf(item) },
                                onRequestDelete = { deleteCandidate = item.timepiece },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingWatchDraft?.let { draft ->
        WatchEditorDialog(
            initial = draft,
            onDismiss = viewModel::dismissWatchDialog,
            onSave = viewModel::saveTimepiece,
        )
    }

    openDriftWatchId?.let { watchId ->
        DriftLogDialog(
            onDismiss = viewModel::dismissDriftDialog,
            onSave = { drift, position -> viewModel.logAccuracyDrift(watchId, drift, position) },
        )
    }

    deleteCandidate?.let { victim ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Timepiece?") },
            text = {
                Text(
                    "Remove ${victim.brand} ${victim.model} and all of its accuracy drift logs from your Watch Box?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTimepiece(victim)
                        deleteCandidate = null
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun EmptyWatchBoxCard(onAdd: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Watch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Your Watch Box Is Empty",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                    "Log calibrated case geometry, movement caliber beat rates, hallmark stamps, " +
                        "and daily timing drift offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAdd,
                modifier = Modifier.testTag("empty_add_watch_button"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Add First Timepiece")
            }
        }
    }
}

@Composable
private fun WatchBoxStatsCard(stats: WatchBoxStats, isPro: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text =
                    "${stats.totalCount} Watches Â· Avg ${CaliperEngine.formatMm(stats.avgDiameterMm)} mm dia Â· " +
                        "Avg ${CaliperEngine.formatMm(stats.avgLugToLugMm)} mm L2L",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val driftText =
                stats.avgAbsDriftSecPerDay?.let { "Mean |drift|: $it s/d" } ?: "No drift logs recorded yet"
            Text(
                text = "$driftText Â· Service overdue: ${stats.overdueCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isPro && stats.comparisonMatrix.isNotEmpty()) {
                Text(
                    text = "PRO CALIBER ACCURACY MATRIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                stats.comparisonMatrix.take(5).forEach { row ->
                    val cosc = if (row.withinCoscSpec) "COSC" else "Check"
                    Text(
                        text =
                            "${row.title} (${row.caliber}) -> " +
                                "${TimepieceAnalytics.formatDrift(row.avgDriftSecPerDay)} [$cosc]",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimepieceCard(
    item: TimepieceWithDrifts,
    isRotation: Boolean,
    isPro: Boolean,
    onEdit: () -> Unit,
    onLogDrift: () -> Unit,
    onSetRotation: () -> Unit,
    onMeasureInCaliper: () -> Unit,
    onMarkServiced: () -> Unit,
    onCopySpecCard: () -> Unit,
    onExportPdf: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val w = item.timepiece
    val latestDrift = item.drifts.maxByOrNull { it.recordedAtEpochMs }?.driftSecondsPerDay
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(
                    width = if (isRotation) 2.dp else 1.dp,
                    color =
                        if (isRotation) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    shape = MaterialTheme.shapes.medium,
                ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${w.brand} ${w.model}".trim(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text =
                            "${w.caliber.ifBlank { "Mechanical" }} Â· ${w.beatRateVph} vph" +
                                if (w.estimatedYear.isNotBlank()) " Â· ${w.estimatedYear}" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(
                    text = TimepieceAnalytics.formatDrift(latestDrift),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                text =
                    "Case ${CaliperEngine.formatMm(w.caseDiameterMm)} mm Â· " +
                        "L2L ${CaliperEngine.formatMm(w.lugToLugMm)} mm Â· " +
                        "Lugs ${CaliperEngine.formatMm(w.lugWidthMm)} mm Â· " +
                        "Thick ${CaliperEngine.formatMm(w.thicknessMm)} mm",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (w.hallmarkNote.isNotBlank()) {
                Text(
                    text = "Hallmark: ${w.hallmarkNote}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onLogDrift, modifier = Modifier.testTag("log_drift_button")) {
                    Icon(Icons.Outlined.Timer, contentDescription = "Log accuracy drift")
                }
                IconButton(onClick = onMeasureInCaliper) {
                    Icon(Icons.Outlined.Straighten, contentDescription = "Load into caliper")
                }
                IconButton(onClick = onSetRotation) {
                    Icon(Icons.Outlined.Star, contentDescription = "Pin to widget rotation")
                }
                IconButton(onClick = onCopySpecCard) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy forum spec card")
                }
                IconButton(onClick = onExportPdf, modifier = Modifier.testTag("export_pdf_button")) {
                    Icon(
                        Icons.Outlined.PictureAsPdf,
                        contentDescription = if (isPro) "Share insurance PDF" else "Insurance PDF (Pro)",
                    )
                }
                IconButton(onClick = onMarkServiced) {
                    Icon(Icons.Outlined.Build, contentDescription = "Mark serviced today")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit timepiece")
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete timepiece")
                }
            }
        }
    }
}

@Composable
private fun WatchEditorDialog(
    initial: TimepieceEntity,
    onDismiss: () -> Unit,
    onSave: (TimepieceEntity) -> Unit,
) {
    var brand by remember(initial) { mutableStateOf(initial.brand) }
    var model by remember(initial) { mutableStateOf(initial.model) }
    var refNum by remember(initial) { mutableStateOf(initial.referenceNumber) }
    var serial by remember(initial) { mutableStateOf(initial.serialNumber) }
    var era by remember(initial) { mutableStateOf(initial.estimatedYear) }
    var caliber by remember(initial) { mutableStateOf(initial.caliber) }
    var hallmark by remember(initial) { mutableStateOf(initial.hallmarkNote) }
    var diameter by remember(initial) { mutableStateOf(CaliperEngine.formatMm(initial.caseDiameterMm)) }
    var lugToLug by remember(initial) { mutableStateOf(CaliperEngine.formatMm(initial.lugToLugMm)) }
    var lugWidth by remember(initial) { mutableStateOf(CaliperEngine.formatMm(initial.lugWidthMm)) }
    var thickness by remember(initial) { mutableStateOf(CaliperEngine.formatMm(initial.thicknessMm)) }
    var beatRate by remember(initial) { mutableStateOf(initial.beatRateVph.toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Timepiece Specification") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Brand (e.g. Omega)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("watch_editor_brand"),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model (e.g. Constellation Pie-Pan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("watch_editor_model"),
                )
                OutlinedTextField(
                    value = caliber,
                    onValueChange = { caliber = it },
                    label = { Text("Caliber (e.g. Cal. 564)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("watch_editor_caliber"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = refNum,
                        onValueChange = { refNum = it },
                        label = { Text("Reference") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = era,
                        onValueChange = { era = it },
                        label = { Text("Era / Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = diameter,
                        onValueChange = { diameter = it },
                        label = { Text("Dia mm") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lugToLug,
                        onValueChange = { lugToLug = it },
                        label = { Text("L2L mm") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lugWidth,
                        onValueChange = { lugWidth = it },
                        label = { Text("Lug mm") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = thickness,
                        onValueChange = { thickness = it },
                        label = { Text("Thick mm") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = serial,
                        onValueChange = { serial = it },
                        label = { Text("Serial") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = beatRate,
                        onValueChange = { beatRate = it },
                        label = { Text("VPH") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = hallmark,
                    onValueChange = { hallmark = it },
                    label = { Text("Hallmark / Assay Stamp") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMsg?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (brand.isBlank() && model.isBlank()) {
                        errorMsg = "Enter a brand or model name."
                    } else {
                        onSave(
                            initial.copy(
                                brand = brand,
                                model = model,
                                referenceNumber = refNum,
                                serialNumber = serial,
                                estimatedYear = era,
                                caliber = caliber,
                                hallmarkNote = hallmark,
                                caseDiameterMm = diameter.toDoubleOrNull()?.coerceIn(14.0, 65.0)
                                    ?: initial.caseDiameterMm,
                                lugToLugMm = lugToLug.toDoubleOrNull()?.coerceIn(18.0, 75.0)
                                    ?: initial.lugToLugMm,
                                lugWidthMm = lugWidth.toDoubleOrNull()?.coerceIn(8.0, 34.0)
                                    ?: initial.lugWidthMm,
                                thicknessMm = thickness.toDoubleOrNull()?.coerceIn(3.0, 30.0)
                                    ?: initial.thicknessMm,
                                beatRateVph = beatRate.toIntOrNull()?.coerceIn(14400, 72000)
                                    ?: initial.beatRateVph,
                            ),
                        )
                    }
                },
                modifier = Modifier.testTag("watch_editor_save"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DriftLogDialog(
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit,
) {
    var driftText by remember { mutableStateOf("+1.8") }
    var position by remember { mutableStateOf("Dial Up") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Accuracy Drift") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = driftText,
                    onValueChange = { driftText = it },
                    label = { Text("Rate Deviation (sec / day)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("drift_input_field"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Dial Up", "Crown Down", "On Wrist").forEach { pos ->
                        FilterChip(
                            selected = position == pos,
                            onClick = { position = pos },
                            label = { Text(pos) },
                        )
                    }
                }
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = driftText.trim().toDoubleOrNull()
                    if (parsed == null) {
                        errorMsg = "Enter a valid numeric rate such as +2.4 or -3.1"
                    } else {
                        onSave(parsed, position)
                    }
                },
                modifier = Modifier.testTag("drift_save_button"),
            ) {
                Text("Log Rate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun TimepieceEntity.toBackupModel(): BackupTimepieceRecord =
    BackupTimepieceRecord(
        id = id,
        brand = brand,
        model = model,
        referenceNumber = referenceNumber,
        serialNumber = serialNumber,
        estimatedYear = estimatedYear,
        caliber = caliber,
        caseDiameterMm = caseDiameterMm,
        lugToLugMm = lugToLugMm,
        lugWidthMm = lugWidthMm,
        thicknessMm = thicknessMm,
        wristWidthMm = wristWidthMm,
        hallmarkNote = hallmarkNote,
        beatRateVph = beatRateVph,
        lastServiceEpochMs = lastServiceEpochMs,
        serviceIntervalMonths = serviceIntervalMonths,
        aiProvenanceSummary = aiProvenanceSummary,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("HoroCaliper Spec Card", text))
}
