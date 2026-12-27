package com.northfield.horocaliper.ui.state

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.northfield.horocaliper.data.ai.CasebackAnalyzer
import com.northfield.horocaliper.data.ai.CasebackProvenanceResult
import com.northfield.horocaliper.data.cloud.CloudVaultSyncRepository
import com.northfield.horocaliper.data.local.CaliperMeasurementDao
import com.northfield.horocaliper.data.local.CaliperMeasurementEntity
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.UserPreferencesRepository
import com.northfield.horocaliper.domain.CaliperAxis
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.CaliperReadingSet
import com.northfield.horocaliper.domain.HallmarkAndCaliberDatabase
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Pure coordinator helper for Caliper canvas, reference database, and AI macro state transitions.
 */
internal class StudioActionsDelegate(
    private val appContext: Context,
    private val measurementDao: CaliperMeasurementDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val casebackAnalyzer: CasebackAnalyzer,
    private val cloudSyncRepository: CloudVaultSyncRepository,
) {
    suspend fun handleCaliper(
        action: CaliperAction,
        caliperState: MutableStateFlow<CaliperStudioState>,
        onPostMessage: (String) -> Unit,
        onOpenDraft: (TimepieceEntity) -> Unit,
    ) {
        when (action) {
            is CaliperAction.SelectAxis -> caliperState.update { it.copy(activeAxis = action.axis) }
            is CaliperAction.SelectReference -> {
                caliperState.update { it.copy(referenceObject = action.referenceObject) }
                preferencesRepository.setPreferredReference(action.referenceObject.id)
            }
            is CaliperAction.SetCustomReferenceMm ->
                caliperState.update { it.copy(customReferenceMm = action.mm.coerceIn(5.0, 200.0)) }
            is CaliperAction.ToggleCalibration ->
                caliperState.update { it.copy(isCalibrationMode = action.enabled) }
            is CaliperAction.UpdateReferenceSpanPx ->
                caliperState.update { it.copy(referenceSpanPx = action.spanPx.coerceIn(80f, 1400f)) }
            is CaliperAction.SetZoom -> applyZoom(caliperState, action.zoom)
            CaliperAction.ToggleZoomLock -> caliperState.update { it.copy(isZoomLocked = !it.isZoomLocked) }
            is CaliperAction.UpdateReadingMm -> updateActiveReadingMm(caliperState, action.mm)
            is CaliperAction.NudgeReadingMm ->
                updateActiveReadingMm(caliperState, caliperState.value.activeReadingMm + action.deltaMm)
            is CaliperAction.SetWristWidthMm -> {
                val clamped = CaliperEngine.roundToTenth(action.mm.coerceIn(38.0, 85.0))
                caliperState.update { it.copy(wristWidthMm = clamped) }
                preferencesRepository.setWristWidthMm(clamped)
            }
            is CaliperAction.SetLabelDraft ->
                caliperState.update { it.copy(labelDraft = action.label.take(60)) }
            is CaliperAction.LoadPhotoUri -> {
                val bmp = decodeScaledBitmap(action.uri)
                if (bmp != null) {
                    caliperState.update { it.copy(photoBitmap = bmp) }
                    onPostMessage("Macro photo loaded onto caliper stage.")
                } else {
                    onPostMessage("Could not decode selected photo.")
                }
            }
            CaliperAction.ClearPhoto -> caliperState.update { it.copy(photoBitmap = null) }
            CaliperAction.SaveReading -> {
                val entity = buildMeasurementEntity(caliperState.value)
                measurementDao.insertMeasurement(entity)
                onPostMessage("Saved ${entity.label} (${CaliperEngine.formatMm(entity.lugWidthMm)} mm lugs).")
            }
            CaliperAction.SendToWatchDraft ->
                onOpenDraft(buildEmptyWatchDraft(caliperState.value, modelSeed = caliperState.value.labelDraft))
        }
    }

    suspend fun handleReference(
        action: ReferenceAction,
        referenceState: MutableStateFlow<ReferenceStudioState>,
        caliperState: CaliperStudioState,
        isPro: Boolean,
        onRequirePro: () -> Unit,
        onOpenDraft: (TimepieceEntity) -> Unit,
    ) {
        when (action) {
            is ReferenceAction.SelectTab -> referenceState.update { it.copy(activeTab = action.tab) }
            is ReferenceAction.UpdateHallmarkQuery -> referenceState.update { it.copy(hallmarkQuery = action.query) }
            is ReferenceAction.SelectOrigin -> referenceState.update { it.copy(selectedOrigin = action.origin) }
            is ReferenceAction.SelectMetal -> referenceState.update { it.copy(selectedMetal = action.metal) }
            is ReferenceAction.UpdateCaliberQuery -> referenceState.update { it.copy(caliberQuery = action.query) }
            is ReferenceAction.SelectHouse ->
                referenceState.update {
                    it.copy(
                        selectedHouse = action.house,
                        serialEstimate = HallmarkAndCaliberDatabase.estimateSerialYear(action.house, it.serialInput),
                    )
                }
            is ReferenceAction.UpdateSerialInput ->
                referenceState.update {
                    it.copy(
                        serialInput = action.serial,
                        serialEstimate = HallmarkAndCaliberDatabase.estimateSerialYear(it.selectedHouse, action.serial),
                    )
                }
            is ReferenceAction.UpdateMacroHint ->
                referenceState.update { it.copy(macroHintInput = action.hint.take(240)) }
            is ReferenceAction.LoadMacroPhoto -> {
                val bmp = decodeScaledBitmap(action.uri)
                if (bmp != null) {
                    referenceState.update { it.copy(macroBitmap = bmp, macroError = null) }
                } else {
                    referenceState.update { it.copy(macroError = "Failed to load macro photo.") }
                }
            }
            ReferenceAction.RunAiMacro -> runAiMacro(referenceState, isPro, onRequirePro)
            is ReferenceAction.CreateWatchFromAi ->
                onOpenDraft(buildAiWatchDraft(caliperState, action.result))
        }
    }

    fun buildEmptyWatchDraft(
        cal: CaliperStudioState,
        modelSeed: String = "",
    ): TimepieceEntity {
        val now = System.currentTimeMillis()
        return TimepieceEntity(
            id = UUID.randomUUID().toString(),
            brand = "",
            model = modelSeed,
            referenceNumber = "",
            serialNumber = "",
            estimatedYear = "",
            caliber = "",
            caseDiameterMm = cal.readings.caseDiameterMm,
            lugToLugMm = cal.readings.lugToLugMm,
            lugWidthMm = cal.readings.lugWidthMm,
            thicknessMm = cal.readings.thicknessMm,
            wristWidthMm = cal.wristWidthMm,
            hallmarkNote = "",
            beatRateVph = 28800,
            lastServiceEpochMs = null,
            serviceIntervalMonths = 60,
            aiProvenanceSummary = "",
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
    }

    private fun applyZoom(caliperState: MutableStateFlow<CaliperStudioState>, zoom: Float) {
        if (!caliperState.value.isZoomLocked) {
            caliperState.update {
                it.copy(zoomFactor = zoom.coerceIn(CaliperEngine.MIN_ZOOM, CaliperEngine.MAX_ZOOM))
            }
        }
    }

    private fun updateActiveReadingMm(caliperState: MutableStateFlow<CaliperStudioState>, mm: Double) {
        val clamped = CaliperEngine.roundToHalfTenth(mm.coerceIn(4.0, 80.0))
        caliperState.update { state ->
            val r = state.readings
            val updated =
                when (state.activeAxis) {
                    CaliperAxis.CASE_DIAMETER -> r.copy(caseDiameterMm = clamped)
                    CaliperAxis.LUG_TO_LUG -> r.copy(lugToLugMm = clamped)
                    CaliperAxis.LUG_WIDTH -> r.copy(lugWidthMm = clamped)
                    CaliperAxis.THICKNESS -> r.copy(thicknessMm = clamped)
                }
            state.copy(readings = updated)
        }
    }

    private fun buildMeasurementEntity(st: CaliperStudioState): CaliperMeasurementEntity =
        CaliperMeasurementEntity(
            id = UUID.randomUUID().toString(),
            label = st.labelDraft.ifBlank { "Case Measurement" },
            referenceObjectName = st.referenceObject.displayName,
            caseDiameterMm = st.readings.caseDiameterMm,
            lugToLugMm = st.readings.lugToLugMm,
            lugWidthMm = st.readings.lugWidthMm,
            thicknessMm = st.readings.thicknessMm,
            wristWidthMm = st.wristWidthMm,
            fitVerdict = st.wristFit.fitZone.label,
            createdAtEpochMs = System.currentTimeMillis(),
        )

    private suspend fun runAiMacro(
        referenceState: MutableStateFlow<ReferenceStudioState>,
        isPro: Boolean,
        onRequirePro: () -> Unit,
    ) {
        if (!isPro) {
            onRequirePro()
            return
        }
        val current = referenceState.value
        referenceState.update { it.copy(isAnalyzingMacro = true, macroError = null) }
        casebackAnalyzer.analyzeMacro(current.macroHintInput, current.macroBitmap)
            .onSuccess { provenance ->
                referenceState.update {
                    it.copy(isAnalyzingMacro = false, macroResult = provenance, macroError = null)
                }
                cloudSyncRepository.saveAiHistoryRecord(provenance)
            }
            .onFailure { err ->
                referenceState.update {
                    it.copy(isAnalyzingMacro = false, macroError = err.localizedMessage ?: "Analysis failed")
                }
            }
    }

    private fun buildAiWatchDraft(
        cal: CaliperStudioState,
        result: CasebackProvenanceResult,
    ): TimepieceEntity =
        buildEmptyWatchDraft(cal).copy(
            brand = result.suspectedMaker,
            estimatedYear = result.serialRangeHint,
            caliber = result.caliberMarking,
            hallmarkNote = "${result.hallmarkCodes} Â· ${result.metalPurityEstimate}",
            aiProvenanceSummary = "${result.sourceMode}: ${result.confidenceNote}",
        )

    private suspend fun decodeScaledBitmap(uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        }
}
