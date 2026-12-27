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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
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
import com.northfield.horocaliper.ui.state.VaultAction
import com.northfield.horocaliper.ui.state.WatchBoxUiState

@OptIn(ExperimentalComposeUiApi::class)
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
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WatchBoxHeader(
            onExportCsv = { viewModel.onVault(VaultAction.ExportCsv) },
            onAddWatch = { viewModel.onVault(VaultAction.OpenNewWatch) },
        )

        WatchBoxListContent(
            uiState = uiState,
            isPro = isPro,
            viewModel = viewModel,
            context = context,
            onRequestDelete = { deleteCandidate = it },
        )
    }

    WatchBoxDialogs(
        pendingWatchDraft = pendingWatchDraft,
        openDriftWatchId = openDriftWatchId,
        deleteCandidate = deleteCandidate,
        onClearDelete = { deleteCandidate = null },
        viewModel = viewModel,
    )
}

@Composable
private fun WatchBoxHeader(
    onExportCsv: () -> Unit,
    onAddWatch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Personal Watch Box", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onExportCsv, modifier = Modifier.testTag("export_csv_button")) {
                Icon(Icons.Outlined.Download, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 2.dp))
                Text("CSV")
            }
            Button(onClick = onAddWatch, modifier = Modifier.testTag("add_watch_button")) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 2.dp))
                Text("Add")
            }
        }
    }
}

@Composable
private fun WatchBoxListContent(
    uiState: WatchBoxUiState,
    isPro: Boolean,
    viewModel: HoroViewModel,
    context: Context,
    onRequestDelete: (TimepieceEntity) -> Unit,
) {
    when (uiState) {
        WatchBoxUiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is WatchBoxUiState.Ready -> {
            if (uiState.watches.isEmpty()) {
                EmptyWatchBoxCard(onAdd = { viewModel.onVault(VaultAction.OpenNewWatch) })
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { WatchBoxStatsCard(stats = uiState.stats, isPro = isPro) }
                    items(uiState.watches, key = { it.timepiece.id }) { item ->
                        TimepieceCard(
                            item = item,
                            isRotation = item.timepiece.id == uiState.activeRotationId,
                            isPro = isPro,
                            onEdit = { viewModel.onVault(VaultAction.OpenEditWatch(item.timepiece)) },
                            onLogDrift = { viewModel.onVault(VaultAction.OpenDriftDialog(item.timepiece.id)) },
                            onSetRotation = { viewModel.onVault(VaultAction.SetRotationWatch(item.timepiece)) },
                            onMeasureInCaliper = { viewModel.onVault(VaultAction.LoadWatchInCaliper(item.timepiece)) },
                            onMarkServiced = { viewModel.onVault(VaultAction.MarkServicedToday(item.timepiece)) },
                            onCopySpecCard = {
                                val latestDrift = item.drifts.maxByOrNull { it.recordedAtEpochMs }?.driftSecondsPerDay
                                val cardText = SpecExportCodec.formatForumSpecCard(
                                    watch = item.timepiece.toBackupModel(),
                                    latestDriftSecPerDay = latestDrift,
                                )
                                copyToClipboard(context, cardText)
                                viewModel.postMessage("Copied forum spec card for ${item.timepiece.brand}.")
                            },
                            onExportPdf = { viewModel.onVault(VaultAction.ExportPdf(item)) },
                            onRequestDelete = { onRequestDelete(item.timepiece) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchBoxDialogs(
    pendingWatchDraft: TimepieceEntity?,
    openDriftWatchId: String?,
    deleteCandidate: TimepieceEntity?,
    onClearDelete: () -> Unit,
    viewModel: HoroViewModel,
) {
    pendingWatchDraft?.let { draft ->
        WatchEditorDialog(
            initial = draft,
            onDismiss = { viewModel.onVault(VaultAction.DismissWatchDialog) },
            onSave = { viewModel.onVault(VaultAction.SaveTimepiece(it)) },
        )
    }

    openDriftWatchId?.let { watchId ->
        DriftLogDialog(
            onDismiss = { viewModel.onVault(VaultAction.DismissDriftDialog) },
            onSave = { drift, position -> viewModel.onVault(VaultAction.LogDrift(watchId, drift, position)) },
        )
    }

    deleteCandidate?.let { victim ->
        AlertDialog(
            onDismissRequest = onClearDelete,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = { Text("Delete Timepiece?") },
            text = {
                Text("Remove ${victim.brand} ${victim.model} and all drift logs from your Watch Box?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.onVault(VaultAction.DeleteTimepiece(victim))
                        onClearDelete()
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = onClearDelete) { Text("Cancel") } },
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
            Icon(Icons.Outlined.Watch, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Your Watch Box Is Empty", style = MaterialTheme.typography.headlineSmall)
            Text(
                text =
                    "Log calibrated case geometry, movement caliber beat rates, hallmark stamps, " +
                        "and daily timing drift offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onAdd, modifier = Modifier.testTag("empty_add_watch_button")) {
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
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text =
                    "${stats.totalCount} Watches Â· Avg ${CaliperEngine.formatMm(stats.avgDiameterMm)} mm dia Â· " +
                        "Avg ${CaliperEngine.formatMm(stats.avgLugToLugMm)} mm L2L",
                style = MaterialTheme.typography.labelLarge,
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
                        if (isRotation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.medium,
                ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${w.brand} ${w.model}".trim(), style = MaterialTheme.typography.titleMedium)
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
            )
            if (w.hallmarkNote.isNotBlank()) {
                Text(
                    text = "Hallmark: ${w.hallmarkNote}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TimepieceActionRow(
                isPro = isPro,
                onLogDrift = onLogDrift,
                onMeasureInCaliper = onMeasureInCaliper,
                onSetRotation = onSetRotation,
                onCopySpecCard = onCopySpecCard,
                onExportPdf = onExportPdf,
                onMarkServiced = onMarkServiced,
                onEdit = onEdit,
                onRequestDelete = onRequestDelete,
            )
        }
    }
}

@Composable
private fun TimepieceActionRow(
    isPro: Boolean,
    onLogDrift: () -> Unit,
    onMeasureInCaliper: () -> Unit,
    onSetRotation: () -> Unit,
    onCopySpecCard: () -> Unit,
    onExportPdf: () -> Unit,
    onMarkServiced: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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

private data class WatchEditorDraftState(
    var brand: String,
    var model: String,
    var refNum: String,
    var serial: String,
    var era: String,
    var caliber: String,
    var hallmark: String,
    var diameter: String,
    var lugToLug: String,
    var lugWidth: String,
    var thickness: String,
    var beatRate: String,
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WatchEditorDialog(
    initial: TimepieceEntity,
    onDismiss: () -> Unit,
    onSave: (TimepieceEntity) -> Unit,
) {
    var draft by remember(initial) {
        mutableStateOf(
            WatchEditorDraftState(
                brand = initial.brand,
                model = initial.model,
                refNum = initial.referenceNumber,
                serial = initial.serialNumber,
                era = initial.estimatedYear,
                caliber = initial.caliber,
                hallmark = initial.hallmarkNote,
                diameter = CaliperEngine.formatMm(initial.caseDiameterMm),
                lugToLug = CaliperEngine.formatMm(initial.lugToLugMm),
                lugWidth = CaliperEngine.formatMm(initial.lugWidthMm),
                thickness = CaliperEngine.formatMm(initial.thicknessMm),
                beatRate = initial.beatRateVph.toString(),
            ),
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text("Timepiece Specification") },
        text = {
            WatchEditorFormFields(
                draft = draft,
                errorMsg = errorMsg,
                onChange = { draft = it },
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (draft.brand.isBlank() && draft.model.isBlank()) {
                        errorMsg = "Enter a brand or model name."
                    } else {
                        onSave(mergeDraftIntoEntity(initial, draft))
                    }
                },
                modifier = Modifier.testTag("watch_editor_save"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun WatchEditorFormFields(
    draft: WatchEditorDraftState,
    errorMsg: String?,
    onChange: (WatchEditorDraftState) -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = draft.brand,
            onValueChange = { onChange(draft.copy(brand = it)) },
            label = { Text("Brand (e.g. Omega)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("watch_editor_brand"),
        )
        OutlinedTextField(
            value = draft.model,
            onValueChange = { onChange(draft.copy(model = it)) },
            label = { Text("Model (e.g. Constellation)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("watch_editor_model"),
        )
        OutlinedTextField(
            value = draft.caliber,
            onValueChange = { onChange(draft.copy(caliber = it)) },
            label = { Text("Caliber (e.g. Cal. 564)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("watch_editor_caliber"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft.refNum,
                onValueChange = { onChange(draft.copy(refNum = it)) },
                label = { Text("Reference") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = draft.era,
                onValueChange = { onChange(draft.copy(era = it)) },
                label = { Text("Era / Year") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        WatchEditorDimensionsRows(draft = draft, onChange = onChange)
        OutlinedTextField(
            value = draft.hallmark,
            onValueChange = { onChange(draft.copy(hallmark = it)) },
            label = { Text("Hallmark / Assay Stamp") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        errorMsg?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun WatchEditorDimensionsRows(
    draft: WatchEditorDraftState,
    onChange: (WatchEditorDraftState) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = draft.diameter,
            onValueChange = { onChange(draft.copy(diameter = it)) },
            label = { Text("Dia mm") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = draft.lugToLug,
            onValueChange = { onChange(draft.copy(lugToLug = it)) },
            label = { Text("L2L mm") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = draft.lugWidth,
            onValueChange = { onChange(draft.copy(lugWidth = it)) },
            label = { Text("Lug mm") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = draft.thickness,
            onValueChange = { onChange(draft.copy(thickness = it)) },
            label = { Text("Thick mm") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun mergeDraftIntoEntity(
    initial: TimepieceEntity,
    draft: WatchEditorDraftState,
): TimepieceEntity =
    initial.copy(
        brand = draft.brand,
        model = draft.model,
        referenceNumber = draft.refNum,
        serialNumber = draft.serial,
        estimatedYear = draft.era,
        caliber = draft.caliber,
        hallmarkNote = draft.hallmark,
        caseDiameterMm = draft.diameter.toDoubleOrNull()?.coerceIn(14.0, 65.0) ?: initial.caseDiameterMm,
        lugToLugMm = draft.lugToLug.toDoubleOrNull()?.coerceIn(18.0, 75.0) ?: initial.lugToLugMm,
        lugWidthMm = draft.lugWidth.toDoubleOrNull()?.coerceIn(8.0, 34.0) ?: initial.lugWidthMm,
        thicknessMm = draft.thickness.toDoubleOrNull()?.coerceIn(3.0, 30.0) ?: initial.thicknessMm,
        beatRateVph = draft.beatRate.toIntOrNull()?.coerceIn(14400, 72000) ?: initial.beatRateVph,
    )

@OptIn(ExperimentalComposeUiApi::class)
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
        modifier = Modifier.semantics { testTagsAsResourceId = true },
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
                        FilterChip(selected = position == pos, onClick = { position = pos }, label = { Text(pos) })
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
            ) { Text("Log Rate") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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
