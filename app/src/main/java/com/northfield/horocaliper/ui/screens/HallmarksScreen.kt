package com.northfield.horocaliper.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.northfield.horocaliper.data.ai.CasebackProvenanceResult
import com.northfield.horocaliper.domain.CaliberEntry
import com.northfield.horocaliper.domain.HallmarkAndCaliberDatabase
import com.northfield.horocaliper.domain.HallmarkEntry
import com.northfield.horocaliper.domain.HallmarkOrigin
import com.northfield.horocaliper.domain.PreciousMetal
import com.northfield.horocaliper.domain.WatchHouse
import com.northfield.horocaliper.ui.state.HoroViewModel
import com.northfield.horocaliper.ui.state.ReferenceStudioState
import com.northfield.horocaliper.ui.state.ReferenceTab
import com.northfield.horocaliper.ui.state.StudioDestination

@Composable
fun HallmarksScreen(
    state: ReferenceStudioState,
    isPro: Boolean,
    viewModel: HoroViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Hallmarks, Calibers & Provenance",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReferenceTab.entries.forEach { tab ->
                FilterChip(
                    selected = state.activeTab == tab,
                    onClick = { viewModel.selectReferenceTab(tab) },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("ref_tab_${tab.name.lowercase()}"),
                )
            }
        }

        when (state.activeTab) {
            ReferenceTab.HALLMARKS -> HallmarksTabBody(state = state, viewModel = viewModel)
            ReferenceTab.CALIBERS -> CalibersTabBody(state = state, viewModel = viewModel)
            ReferenceTab.SERIAL -> SerialEstimatorTabBody(state = state, viewModel = viewModel)
            ReferenceTab.AI_MACRO -> AiMacroTabBody(state = state, isPro = isPro, viewModel = viewModel)
        }
    }
}

@Composable
private fun HallmarksTabBody(
    state: ReferenceStudioState,
    viewModel: HoroViewModel,
) {
    val entries =
        remember(state.hallmarkQuery, state.selectedOrigin, state.selectedMetal) {
            HallmarkAndCaliberDatabase.searchHallmarks(
                query = state.hallmarkQuery,
                origin = state.selectedOrigin,
                metal = state.selectedMetal,
            )
        }

    OutlinedTextField(
        value = state.hallmarkQuery,
        onValueChange = viewModel::updateHallmarkQuery,
        label = { Text("Search punch, purity (750, 585, 925), or animal mark") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        singleLine = true,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("hallmark_search_input"),
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HallmarkOrigin.entries.forEach { origin ->
            FilterChip(
                selected = state.selectedOrigin == origin,
                onClick = { viewModel.selectHallmarkOrigin(origin) },
                label = { Text(origin.label) },
            )
        }
        PreciousMetal.entries.filter { it != PreciousMetal.ALL }.forEach { metal ->
            FilterChip(
                selected = state.selectedMetal == metal,
                onClick = {
                    val next = if (state.selectedMetal == metal) PreciousMetal.ALL else metal
                    viewModel.selectHallmarkMetal(next)
                },
                label = { Text(metal.label) },
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (entries.isEmpty()) {
            item {
                EmptyReferenceCard("No hallmarks matched '${state.hallmarkQuery}'. Clear filters to view all 16 marks.")
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                HallmarkCard(entry)
            }
        }
    }
}

@Composable
private fun HallmarkCard(entry: HallmarkEntry) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = entry.purityCode,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = "${entry.origin.label} Â· ${entry.karatLabel} Â· ${entry.eraRange}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = entry.motifDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = entry.assayNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CalibersTabBody(
    state: ReferenceStudioState,
    viewModel: HoroViewModel,
) {
    val calibers =
        remember(state.caliberQuery) {
            HallmarkAndCaliberDatabase.searchCalibers(state.caliberQuery)
        }

    OutlinedTextField(
        value = state.caliberQuery,
        onValueChange = viewModel::updateCaliberQuery,
        label = { Text("Search caliber (Valjoux 72, 321, 2824, 3135, 6139)") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        singleLine = true,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("caliber_search_input"),
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (calibers.isEmpty()) {
            item {
                EmptyReferenceCard("No calibers matched '${state.caliberQuery}'.")
            }
        } else {
            items(calibers, key = { it.id }) { caliber ->
                CaliberCard(caliber)
            }
        }
    }
}

@Composable
private fun CaliberCard(caliber: CaliberEntry) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${caliber.maker} ${caliber.caliberName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${caliber.beatRateVph} vph",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text =
                    "${caliber.jewels}J Â· ${caliber.powerReserveHours}h reserve Â· " +
                        "${caliber.diameterMm} x ${caliber.heightMm} mm Â· ${caliber.era}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = caliber.complication,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Service Note: ${caliber.serviceNote}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SerialEstimatorTabBody(
    state: ReferenceStudioState,
    viewModel: HoroViewModel,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WatchHouse.entries.forEach { house ->
                FilterChip(
                    selected = state.selectedHouse == house,
                    onClick = { viewModel.selectWatchHouse(house) },
                    label = { Text(house.displayName) },
                )
            }
        }

        OutlinedTextField(
            value = state.serialInput,
            onValueChange = viewModel::updateSerialInput,
            label = { Text("Movement / Case Serial (${state.selectedHouse.placeholder})") },
            singleLine = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("serial_number_input"),
        )

        val estimate = state.serialEstimate
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.medium,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (estimate == null) {
                    Text(
                        text = "Enter at least 4 characters of a ${state.selectedHouse.displayName} serial.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "ESTIMATED PRODUCTION ERA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = estimate.estimatedPeriod,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("serial_estimate_result"),
                    )
                    Text(
                        text = estimate.confidenceNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMacroTabBody(
    state: ReferenceStudioState,
    isPro: Boolean,
    viewModel: HoroViewModel,
) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                viewModel.loadMacroPhotoFromUri(uri)
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.medium,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Gemini 2.5 Flash Caseback & Dial Analyzer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        "Reads tiny movement bridge caliber engravings, serial-year hints, " +
                            "and inner-caseback precious-metal assay stamps from macro photos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!isPro) {
                    Button(
                        onClick = { viewModel.navigateTo(StudioDestination.PRO_SYNC) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Unlock Pro for AI Macro Inspection")
                    }
                }
            }
        }

        val previewBmp = remember(state.macroBitmap) { state.macroBitmap?.asImageBitmap() }
        if (previewBmp != null) {
            Image(
                bitmap = previewBmp,
                contentDescription = "Selected macro watch photo",
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp)),
            )
        }

        OutlinedTextField(
            value = state.macroHintInput,
            onValueChange = viewModel::updateMacroHintInput,
            label = { Text("Visible Engraving / Hallmark Hint (e.g. Omega 564 750 Helvetia)") },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("macro_hint_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 3.dp))
                Text("Pick Photo")
            }
            Button(
                onClick = viewModel::runAiMacroAnalysis,
                enabled = !state.isAnalyzingMacro,
                modifier =
                    Modifier
                        .weight(1f)
                        .testTag("run_ai_macro_button"),
            ) {
                if (state.isAnalyzingMacro) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Analyze Macro")
                }
            }
        }

        state.macroError?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }

        state.macroResult?.let { result ->
            ProvenanceResultCard(
                result = result,
                onSaveToVault = { viewModel.createWatchDraftFromAiResult(result) },
            )
        }
    }
}

@Composable
private fun ProvenanceResultCard(
    result: CasebackProvenanceResult,
    onSaveToVault: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
                .testTag("ai_result_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = result.sourceMode.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text("Maker: ${result.suspectedMaker}", style = MaterialTheme.typography.titleMedium)
            Text("Caliber: ${result.caliberMarking}", style = MaterialTheme.typography.bodyMedium)
            Text("Hallmarks: ${result.hallmarkCodes}", style = MaterialTheme.typography.bodyMedium)
            Text("Metal Purity: ${result.metalPurityEstimate}", style = MaterialTheme.typography.bodyMedium)
            Text("Era Hint: ${result.serialRangeHint}", style = MaterialTheme.typography.bodyMedium)
            Text(
                text = result.confidenceNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onSaveToVault,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("save_ai_to_vault_button"),
            ) {
                Icon(Icons.Outlined.Watch, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Create Watch Box Entry")
            }
        }
    }
}

@Composable
private fun EmptyReferenceCard(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}
