package com.northfield.horocaliper.ui.state

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.northfield.horocaliper.data.ai.CasebackAnalyzer
import com.northfield.horocaliper.data.ai.CasebackProvenanceResult
import com.northfield.horocaliper.data.billing.EntitlementRepository
import com.northfield.horocaliper.data.billing.EntitlementState
import com.northfield.horocaliper.data.billing.ProPlan
import com.northfield.horocaliper.data.cloud.CloudSyncState
import com.northfield.horocaliper.data.cloud.CloudVaultSyncRepository
import com.northfield.horocaliper.data.export.PdfDossierGenerator
import com.northfield.horocaliper.data.local.CaliperMeasurementDao
import com.northfield.horocaliper.data.local.CaliperMeasurementEntity
import com.northfield.horocaliper.data.local.DriftLogEntity
import com.northfield.horocaliper.data.local.ThemeMode
import com.northfield.horocaliper.data.local.TimepieceDao
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.TimepieceWithDrifts
import com.northfield.horocaliper.data.local.UserPreferences
import com.northfield.horocaliper.data.local.UserPreferencesRepository
import com.northfield.horocaliper.domain.BackupDriftRecord
import com.northfield.horocaliper.domain.BackupTimepieceRecord
import com.northfield.horocaliper.domain.CaliperAxis
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.CaliperReadingSet
import com.northfield.horocaliper.domain.HallmarkAndCaliberDatabase
import com.northfield.horocaliper.domain.HallmarkOrigin
import com.northfield.horocaliper.domain.PreciousMetal
import com.northfield.horocaliper.domain.ReferenceObject
import com.northfield.horocaliper.domain.SerialEstimateResult
import com.northfield.horocaliper.domain.SpecExportCodec
import com.northfield.horocaliper.domain.TimepieceAnalytics
import com.northfield.horocaliper.domain.TimepieceSummaryInput
import com.northfield.horocaliper.domain.WatchBoxBackupPayload
import com.northfield.horocaliper.domain.WatchBoxStats
import com.northfield.horocaliper.domain.WatchHouse
import com.northfield.horocaliper.domain.WristFitAssessment
import com.northfield.horocaliper.widget.WatchRotationGlanceWidget
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StudioDestination(val route: String, val label: String) {
    CALIPER("caliper", "Caliper"),
    HALLMARKS("hallmarks", "Hallmarks"),
    WATCH_BOX("watchbox", "Watch Box"),
    PRO_SYNC("pro_sync", "Pro & Sync"),
}

enum class ReferenceTab(val label: String) {
    HALLMARKS("Hallmarks"),
    CALIBERS("Calibers"),
    SERIAL("Serial Year"),
    AI_MACRO("AI Macro"),
}

data class CaliperStudioState(
    val activeAxis: CaliperAxis = CaliperAxis.CASE_DIAMETER,
    val referenceObject: ReferenceObject = ReferenceObject.ISO_CARD,
    val customReferenceMm: Double = 50.0,
    val isCalibrationMode: Boolean = false,
    val referenceSpanPx: Float = 520f,
    val zoomFactor: Float = 1.0f,
    val isZoomLocked: Boolean = false,
    val readings: CaliperReadingSet = CaliperReadingSet(),
    val wristWidthMm: Double = CaliperEngine.DEFAULT_WRIST_WIDTH_MM,
    val photoBitmap: Bitmap? = null,
    val labelDraft: String = "Vintage Case Scan",
) {
    val calibrationResult =
        CaliperEngine.computePixelsPerMm(
            referenceSpanPx = referenceSpanPx,
            referenceObject = referenceObject,
            customReferenceMm = customReferenceMm,
            zoomFactor = zoomFactor,
        )

    val activeReadingMm: Double
        get() =
            when (activeAxis) {
                CaliperAxis.CASE_DIAMETER -> readings.caseDiameterMm
                CaliperAxis.LUG_TO_LUG -> readings.lugToLugMm
                CaliperAxis.LUG_WIDTH -> readings.lugWidthMm
                CaliperAxis.THICKNESS -> readings.thicknessMm
            }

    val wristFit: WristFitAssessment
        get() = CaliperEngine.assessWristFit(readings, wristWidthMm)
}

data class ReferenceStudioState(
    val activeTab: ReferenceTab = ReferenceTab.HALLMARKS,
    val hallmarkQuery: String = "",
    val selectedOrigin: HallmarkOrigin = HallmarkOrigin.ALL,
    val selectedMetal: PreciousMetal = PreciousMetal.ALL,
    val caliberQuery: String = "",
    val selectedHouse: WatchHouse = WatchHouse.OMEGA,
    val serialInput: String = "",
    val serialEstimate: SerialEstimateResult? = null,
    val macroHintInput: String = "",
    val macroBitmap: Bitmap? = null,
    val isAnalyzingMacro: Boolean = false,
    val macroResult: CasebackProvenanceResult? = null,
    val macroError: String? = null,
)

sealed interface WatchBoxUiState {
    data object Loading : WatchBoxUiState

    data class Ready(
        val watches: List<TimepieceWithDrifts>,
        val stats: WatchBoxStats,
        val activeRotationId: String,
    ) : WatchBoxUiState
}

data class HoroUiEvent(
    val message: String,
    val id: Long = System.nanoTime(),
)

data class ShareRequest(
    val file: File,
    val mimeType: String,
    val title: String,
)

class HoroViewModel(
    private val appContext: Context,
    private val timepieceDao: TimepieceDao,
    private val measurementDao: CaliperMeasurementDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val entitlementRepository: EntitlementRepository,
    private val casebackAnalyzer: CasebackAnalyzer,
    private val cloudSyncRepository: CloudVaultSyncRepository,
) : ViewModel() {
    private val _destination = MutableStateFlow(StudioDestination.CALIPER)
    val destination: StateFlow<StudioDestination> = _destination.asStateFlow()

    private val _caliperState = MutableStateFlow(CaliperStudioState())
    val caliperState: StateFlow<CaliperStudioState> = _caliperState.asStateFlow()

    private val _referenceState = MutableStateFlow(ReferenceStudioState())
    val referenceState: StateFlow<ReferenceStudioState> = _referenceState.asStateFlow()

    private val _openAddWatchDialogSignal = MutableStateFlow<TimepieceEntity?>(null)
    val pendingWatchDraft: StateFlow<TimepieceEntity?> = _openAddWatchDialogSignal.asStateFlow()

    private val _openDriftDialogWatchId = MutableStateFlow<String?>(null)
    val openDriftDialogWatchId: StateFlow<String?> = _openDriftDialogWatchId.asStateFlow()

    private val _snackEvent = MutableStateFlow<HoroUiEvent?>(null)
    val snackEvent: StateFlow<HoroUiEvent?> = _snackEvent.asStateFlow()

    private val _shareRequest = MutableStateFlow<ShareRequest?>(null)
    val shareRequest: StateFlow<ShareRequest?> = _shareRequest.asStateFlow()

    val preferences: StateFlow<UserPreferences> =
        preferencesRepository.preferencesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences(),
        )

    val entitlementState: StateFlow<EntitlementState> = entitlementRepository.state

    val cloudSyncState: StateFlow<CloudSyncState> = cloudSyncRepository.state

    val recentMeasurements =
        measurementDao.observeRecentMeasurements().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val watchBoxState: StateFlow<WatchBoxUiState> =
        combine(
            timepieceDao.observeAllWithDrifts(),
            preferencesRepository.preferencesFlow,
        ) { items, prefs ->
            val now = System.currentTimeMillis()
            val inputs =
                items.map { item ->
                    TimepieceSummaryInput(
                        id = item.timepiece.id,
                        brand = item.timepiece.brand,
                        model = item.timepiece.model,
                        caliber = item.timepiece.caliber,
                        caseDiameterMm = item.timepiece.caseDiameterMm,
                        lugToLugMm = item.timepiece.lugToLugMm,
                        lugWidthMm = item.timepiece.lugWidthMm,
                        beatRateVph = item.timepiece.beatRateVph,
                        lastServiceEpochMs = item.timepiece.lastServiceEpochMs,
                        serviceIntervalMonths = item.timepiece.serviceIntervalMonths,
                        driftReadingsSecPerDay = item.drifts.map { it.driftSecondsPerDay },
                    )
                }
            WatchBoxUiState.Ready(
                watches = items,
                stats = TimepieceAnalytics.computeWatchBoxStats(inputs, now),
                activeRotationId = prefs.rotationWatchId,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = WatchBoxUiState.Loading,
        )

    init {
        entitlementRepository.startConnection()
        viewModelScope.launch {
            val snapshot = preferencesRepository.getSnapshot()
            val refObj = ReferenceObject.entries.firstOrNull { it.id == snapshot.preferredReferenceId }
                ?: ReferenceObject.ISO_CARD
            _caliperState.update {
                it.copy(
                    wristWidthMm = snapshot.wristWidthMm,
                    referenceObject = refObj,
                )
            }
        }
    }

    fun onResumeLifecycle() {
        viewModelScope.launch {
            entitlementRepository.refreshEntitlements()
            cloudSyncRepository.refreshSessionState()
        }
    }

    fun handleShortcutAction(action: String?) {
        when (action) {
            "com.northfield.horocaliper.action.MEASURE_LUG" -> {
                _destination.value = StudioDestination.CALIPER
                _caliperState.update { it.copy(activeAxis = CaliperAxis.LUG_WIDTH) }
            }
            "com.northfield.horocaliper.action.LOG_DRIFT" -> {
                _destination.value = StudioDestination.WATCH_BOX
            }
        }
    }

    fun navigateTo(dest: StudioDestination) {
        _destination.value = dest
    }

    fun selectCaliperAxis(axis: CaliperAxis) {
        _caliperState.update { it.copy(activeAxis = axis) }
    }

    fun selectReferenceObject(ref: ReferenceObject) {
        _caliperState.update { it.copy(referenceObject = ref) }
        viewModelScope.launch { preferencesRepository.setPreferredReference(ref.id) }
    }

    fun setCustomReferenceMm(mm: Double) {
        _caliperState.update { it.copy(customReferenceMm = mm.coerceIn(5.0, 200.0)) }
    }

    fun toggleCalibrationMode(enabled: Boolean) {
        _caliperState.update { it.copy(isCalibrationMode = enabled) }
    }

    fun updateReferenceSpanPx(spanPx: Float) {
        _caliperState.update { it.copy(referenceSpanPx = spanPx.coerceIn(80f, 1400f)) }
    }

    fun setZoomFactor(zoom: Float) {
        if (_caliperState.value.isZoomLocked) return
        _caliperState.update {
            it.copy(zoomFactor = zoom.coerceIn(CaliperEngine.MIN_ZOOM, CaliperEngine.MAX_ZOOM))
        }
    }

    fun toggleZoomLock() {
        _caliperState.update { it.copy(isZoomLocked = !it.isZoomLocked) }
    }

    fun updateActiveReadingMm(mm: Double) {
        val clamped = CaliperEngine.roundToHalfTenth(mm.coerceIn(4.0, 80.0))
        _caliperState.update { state ->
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

    fun nudgeActiveReadingMm(deltaMm: Double) {
        updateActiveReadingMm(_caliperState.value.activeReadingMm + deltaMm)
    }

    fun setWristWidthMm(mm: Double) {
        val clamped = CaliperEngine.roundToTenth(mm.coerceIn(38.0, 85.0))
        _caliperState.update { it.copy(wristWidthMm = clamped) }
        viewModelScope.launch { preferencesRepository.setWristWidthMm(clamped) }
    }

    fun setCaliperLabelDraft(label: String) {
        _caliperState.update { it.copy(labelDraft = label.take(60)) }
    }

    fun loadCaliperPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = decodeScaledBitmap(uri)
            if (bitmap != null) {
                _caliperState.update { it.copy(photoBitmap = bitmap) }
                postMessage("Macro photo loaded onto caliper stage.")
            } else {
                postMessage("Could not decode selected photo.")
            }
        }
    }

    fun clearCaliperPhoto() {
        _caliperState.update { it.copy(photoBitmap = null) }
    }

    fun saveCurrentCaliperSession() {
        val st = _caliperState.value
        val entity =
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
        viewModelScope.launch {
            measurementDao.insertMeasurement(entity)
            postMessage("Saved ${entity.label} (${CaliperEngine.formatMm(entity.lugWidthMm)} mm lugs).")
        }
    }

    fun sendCurrentReadingsToWatchDraft() {
        val st = _caliperState.value
        val now = System.currentTimeMillis()
        _openAddWatchDialogSignal.value =
            TimepieceEntity(
                id = UUID.randomUUID().toString(),
                brand = "",
                model = st.labelDraft.ifBlank { "" },
                referenceNumber = "",
                serialNumber = "",
                estimatedYear = "",
                caliber = "",
                caseDiameterMm = st.readings.caseDiameterMm,
                lugToLugMm = st.readings.lugToLugMm,
                lugWidthMm = st.readings.lugWidthMm,
                thicknessMm = st.readings.thicknessMm,
                wristWidthMm = st.wristWidthMm,
                hallmarkNote = "",
                beatRateVph = 28800,
                lastServiceEpochMs = null,
                serviceIntervalMonths = 60,
                aiProvenanceSummary = "",
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        _destination.value = StudioDestination.WATCH_BOX
    }

    fun selectReferenceTab(tab: ReferenceTab) {
        _referenceState.update { it.copy(activeTab = tab) }
    }

    fun updateHallmarkQuery(query: String) {
        _referenceState.update { it.copy(hallmarkQuery = query) }
    }

    fun selectHallmarkOrigin(origin: HallmarkOrigin) {
        _referenceState.update { it.copy(selectedOrigin = origin) }
    }

    fun selectHallmarkMetal(metal: PreciousMetal) {
        _referenceState.update { it.copy(selectedMetal = metal) }
    }

    fun updateCaliberQuery(query: String) {
        _referenceState.update { it.copy(caliberQuery = query) }
    }

    fun selectWatchHouse(house: WatchHouse) {
        _referenceState.update { state ->
            state.copy(
                selectedHouse = house,
                serialEstimate = HallmarkAndCaliberDatabase.estimateSerialYear(house, state.serialInput),
            )
        }
    }

    fun updateSerialInput(serial: String) {
        _referenceState.update { state ->
            state.copy(
                serialInput = serial,
                serialEstimate = HallmarkAndCaliberDatabase.estimateSerialYear(state.selectedHouse, serial),
            )
        }
    }

    fun updateMacroHintInput(hint: String) {
        _referenceState.update { it.copy(macroHintInput = hint.take(240)) }
    }

    fun loadMacroPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = decodeScaledBitmap(uri)
            if (bitmap != null) {
                _referenceState.update { it.copy(macroBitmap = bitmap, macroError = null) }
            } else {
                _referenceState.update { it.copy(macroError = "Failed to load macro photo.") }
            }
        }
    }

    fun runAiMacroAnalysis() {
        if (!entitlementState.value.isPro) {
            postMessage("Gemini 2.5 Flash macro inspection requires HoroCaliper Pro.")
            _destination.value = StudioDestination.PRO_SYNC
            return
        }
        val current = _referenceState.value
        _referenceState.update { it.copy(isAnalyzingMacro = true, macroError = null) }
        viewModelScope.launch {
            val result = casebackAnalyzer.analyzeMacro(current.macroHintInput, current.macroBitmap)
            result.onSuccess { provenance ->
                _referenceState.update {
                    it.copy(
                        isAnalyzingMacro = false,
                        macroResult = provenance,
                        macroError = null,
                    )
                }
                cloudSyncRepository.saveAiHistoryRecord(provenance)
            }.onFailure { err ->
                _referenceState.update {
                    it.copy(
                        isAnalyzingMacro = false,
                        macroError = err.localizedMessage ?: "Analysis failed",
                    )
                }
            }
        }
    }

    fun createWatchDraftFromAiResult(result: CasebackProvenanceResult) {
        val now = System.currentTimeMillis()
        val cal = _caliperState.value
        _openAddWatchDialogSignal.value =
            TimepieceEntity(
                id = UUID.randomUUID().toString(),
                brand = result.suspectedMaker,
                model = "",
                referenceNumber = "",
                serialNumber = "",
                estimatedYear = result.serialRangeHint,
                caliber = result.caliberMarking,
                caseDiameterMm = cal.readings.caseDiameterMm,
                lugToLugMm = cal.readings.lugToLugMm,
                lugWidthMm = cal.readings.lugWidthMm,
                thicknessMm = cal.readings.thicknessMm,
                wristWidthMm = cal.wristWidthMm,
                hallmarkNote = "${result.hallmarkCodes} Â· ${result.metalPurityEstimate}",
                beatRateVph = 28800,
                lastServiceEpochMs = null,
                serviceIntervalMonths = 60,
                aiProvenanceSummary = "${result.sourceMode}: ${result.confidenceNote}",
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        _destination.value = StudioDestination.WATCH_BOX
    }

    fun openNewWatchDialog() {
        val now = System.currentTimeMillis()
        val cal = _caliperState.value
        _openAddWatchDialogSignal.value =
            TimepieceEntity(
                id = UUID.randomUUID().toString(),
                brand = "",
                model = "",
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

    fun openEditWatchDialog(watch: TimepieceEntity) {
        _openAddWatchDialogSignal.value = watch
    }

    fun dismissWatchDialog() {
        _openAddWatchDialogSignal.value = null
    }

    fun saveTimepiece(watch: TimepieceEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cleaned =
                watch.copy(
                    brand = watch.brand.trim().take(64),
                    model = watch.model.trim().take(64),
                    referenceNumber = watch.referenceNumber.trim().take(40),
                    serialNumber = watch.serialNumber.trim().take(40),
                    estimatedYear = watch.estimatedYear.trim().take(40),
                    caliber = watch.caliber.trim().take(64),
                    hallmarkNote = watch.hallmarkNote.trim().take(120),
                    updatedAtEpochMs = now,
                )
            timepieceDao.upsertTimepiece(cleaned)
            if (preferences.value.rotationWatchId.isBlank()) {
                preferencesRepository.setRotationWatchId(cleaned.id)
            }
            WatchRotationGlanceWidget.refreshAll(appContext)
            _openAddWatchDialogSignal.value = null
            postMessage("Saved ${cleaned.brand} ${cleaned.model} to Watch Box.")
        }
    }

    fun deleteTimepiece(watch: TimepieceEntity) {
        viewModelScope.launch {
            timepieceDao.deleteTimepieceById(watch.id)
            WatchRotationGlanceWidget.refreshAll(appContext)
            postMessage("Removed ${watch.brand} ${watch.model}.")
        }
    }

    fun openDriftDialog(watchId: String) {
        _openDriftDialogWatchId.value = watchId
    }

    fun dismissDriftDialog() {
        _openDriftDialogWatchId.value = null
    }

    fun logAccuracyDrift(watchId: String, driftSecPerDay: Double, positionNote: String) {
        viewModelScope.launch {
            val log =
                DriftLogEntity(
                    id = UUID.randomUUID().toString(),
                    timepieceId = watchId,
                    driftSecondsPerDay = CaliperEngine.roundToTenth(driftSecPerDay.coerceIn(-120.0, 120.0)),
                    positionNote = positionNote.ifBlank { "Dial Up" },
                    recordedAtEpochMs = System.currentTimeMillis(),
                )
            timepieceDao.upsertDriftLog(log)
            val watch = timepieceDao.getById(watchId)
            if (watch != null) {
                timepieceDao.upsertTimepiece(watch.copy(updatedAtEpochMs = System.currentTimeMillis()))
            }
            WatchRotationGlanceWidget.refreshAll(appContext)
            _openDriftDialogWatchId.value = null
            postMessage("Logged ${TimepieceAnalytics.formatDrift(log.driftSecondsPerDay)} (${log.positionNote}).")
        }
    }

    fun markWatchServicedToday(watch: TimepieceEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            timepieceDao.upsertTimepiece(watch.copy(lastServiceEpochMs = now, updatedAtEpochMs = now))
            WatchRotationGlanceWidget.refreshAll(appContext)
            postMessage("Recorded service date for ${watch.brand} ${watch.model}.")
        }
    }

    fun setRotationWidgetWatch(watch: TimepieceEntity) {
        viewModelScope.launch {
            preferencesRepository.setRotationWatchId(watch.id)
            WatchRotationGlanceWidget.refreshAll(appContext)
            postMessage("Widget rotation set to ${watch.brand} ${watch.model}.")
        }
    }

    fun loadWatchIntoCaliper(watch: TimepieceEntity) {
        _caliperState.update {
            it.copy(
                labelDraft = "${watch.brand} ${watch.model}".trim(),
                readings =
                    CaliperReadingSet(
                        caseDiameterMm = watch.caseDiameterMm,
                        lugToLugMm = watch.lugToLugMm,
                        lugWidthMm = watch.lugWidthMm,
                        thicknessMm = watch.thicknessMm,
                    ),
                wristWidthMm = watch.wristWidthMm,
            )
        }
        _destination.value = StudioDestination.CALIPER
    }

    fun exportCsvWatchBox() {
        viewModelScope.launch {
            val items = timepieceDao.getAllWithDriftsOnce()
            if (items.isEmpty()) {
                postMessage("Add at least one watch before exporting CSV.")
                return@launch
            }
            val records = items.map { it.timepiece.toBackupRecord() }
            val latestDrifts =
                items.associate { item ->
                    item.timepiece.id to item.drifts.maxByOrNull { it.recordedAtEpochMs }?.driftSecondsPerDay
                }
            val csv = SpecExportCodec.exportCsv(records, latestDrifts)
            PdfDossierGenerator.writeTextExportFile(appContext, "horocaliper_watchbox.csv", csv)
                .onSuccess { file ->
                    _shareRequest.value = ShareRequest(file, "text/csv", "Export Watch Box CSV")
                }
                .onFailure {
                    postMessage("CSV export failed: ${it.localizedMessage}")
                }
        }
    }

    fun exportInsurancePdf(item: TimepieceWithDrifts) {
        if (!entitlementState.value.isPro) {
            postMessage("Insurance-grade PDF dossier requires HoroCaliper Pro.")
            _destination.value = StudioDestination.PRO_SYNC
            return
        }
        viewModelScope.launch {
            val record = item.timepiece.toBackupRecord()
            val drifts =
                item.drifts.sortedByDescending { it.recordedAtEpochMs }.map {
                    BackupDriftRecord(
                        id = it.id,
                        timepieceId = it.timepieceId,
                        driftSecondsPerDay = it.driftSecondsPerDay,
                        positionNote = it.positionNote,
                        recordedAtEpochMs = it.recordedAtEpochMs,
                    )
                }
            PdfDossierGenerator.generateInsuranceDossierPdf(appContext, record, drifts)
                .onSuccess { pdfFile ->
                    _shareRequest.value =
                        ShareRequest(pdfFile, "application/pdf", "Share Collector PDF Dossier")
                }
                .onFailure {
                    postMessage("PDF generation failed: ${it.localizedMessage}")
                }
        }
    }

    fun exportJsonBackup() {
        viewModelScope.launch {
            val items = timepieceDao.getAllWithDriftsOnce()
            val payload =
                WatchBoxBackupPayload(
                    exportedAtEpochMs = System.currentTimeMillis(),
                    timepieces = items.map { it.timepiece.toBackupRecord() },
                    driftLogs =
                        items.flatMap { it.drifts }.map {
                            BackupDriftRecord(
                                id = it.id,
                                timepieceId = it.timepieceId,
                                driftSecondsPerDay = it.driftSecondsPerDay,
                                positionNote = it.positionNote,
                                recordedAtEpochMs = it.recordedAtEpochMs,
                            )
                        },
                )
            val jsonText = SpecExportCodec.encodeBackupJson(payload)
            PdfDossierGenerator.writeTextExportFile(appContext, "horocaliper_backup.json", jsonText)
                .onSuccess { file ->
                    _shareRequest.value =
                        ShareRequest(file, "application/json", "Save Watch Box JSON Backup")
                }
                .onFailure {
                    postMessage("Backup export failed: ${it.localizedMessage}")
                }
        }
    }

    fun importJsonBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val raw =
                withContext(Dispatchers.IO) {
                    runCatching {
                        appContext.contentResolver.openInputStream(uri)?.use { stream ->
                            val bytes = stream.readBytes()
                            if (bytes.size > SpecExportCodec.MAX_IMPORT_BYTES) {
                                error("File exceeds 2 MB safety limit.")
                            }
                            bytes.toString(Charsets.UTF_8)
                        } ?: error("Unable to open selected file.")
                    }
                }
            raw.onFailure {
                postMessage("Import error: ${it.localizedMessage}")
                return@launch
            }
            SpecExportCodec.decodeBackupJson(raw.getOrThrow())
                .onSuccess { payload ->
                    payload.timepieces.forEach { r ->
                        timepieceDao.upsertTimepiece(
                            TimepieceEntity(
                                id = r.id,
                                brand = r.brand,
                                model = r.model,
                                referenceNumber = r.referenceNumber,
                                serialNumber = r.serialNumber,
                                estimatedYear = r.estimatedYear,
                                caliber = r.caliber,
                                caseDiameterMm = r.caseDiameterMm,
                                lugToLugMm = r.lugToLugMm,
                                lugWidthMm = r.lugWidthMm,
                                thicknessMm = r.thicknessMm,
                                wristWidthMm = r.wristWidthMm,
                                hallmarkNote = r.hallmarkNote,
                                beatRateVph = r.beatRateVph,
                                lastServiceEpochMs = r.lastServiceEpochMs,
                                serviceIntervalMonths = r.serviceIntervalMonths,
                                aiProvenanceSummary = r.aiProvenanceSummary,
                                createdAtEpochMs = r.createdAtEpochMs,
                                updatedAtEpochMs = r.updatedAtEpochMs,
                            ),
                        )
                    }
                    payload.driftLogs.forEach { d ->
                        timepieceDao.upsertDriftLog(
                            DriftLogEntity(
                                id = d.id,
                                timepieceId = d.timepieceId,
                                driftSecondsPerDay = d.driftSecondsPerDay,
                                positionNote = d.positionNote,
                                recordedAtEpochMs = d.recordedAtEpochMs,
                            ),
                        )
                    }
                    WatchRotationGlanceWidget.refreshAll(appContext)
                    postMessage("Imported ${payload.timepieces.size} watches.")
                }
                .onFailure { err ->
                    postMessage("Invalid backup: ${err.localizedMessage}")
                }
        }
    }

    fun launchProPurchase(activity: Activity, plan: ProPlan) {
        entitlementRepository.launchPurchase(activity, plan)
    }

    fun restorePurchases() {
        viewModelScope.launch { entitlementRepository.restorePurchases() }
    }

    fun setDebugPreviewPro(enabled: Boolean) {
        viewModelScope.launch { entitlementRepository.setDebugPreviewPro(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch { cloudSyncRepository.signInWithGoogle(activity) }
    }

    fun signOut() {
        cloudSyncRepository.signOut()
    }

    fun syncCloudNow() {
        viewModelScope.launch {
            cloudSyncRepository.syncWatchBoxNow(entitlementState.value.isPro)
        }
    }

    fun consumeShareRequest() {
        _shareRequest.value = null
    }

    fun consumeSnackEvent() {
        _snackEvent.value = null
    }

    fun postMessage(msg: String) {
        _snackEvent.value = HoroUiEvent(msg)
    }

    private suspend fun decodeScaledBitmap(uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        }

    private fun TimepieceEntity.toBackupRecord(): BackupTimepieceRecord =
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

    class Factory(private val app: com.northfield.horocaliper.HoroCaliperApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HoroViewModel(
                appContext = app,
                timepieceDao = app.database.timepieceDao(),
                measurementDao = app.database.caliperMeasurementDao(),
                preferencesRepository = app.preferencesRepository,
                entitlementRepository = app.entitlementRepository,
                casebackAnalyzer = app.casebackAnalyzer,
                cloudSyncRepository = app.cloudSyncRepository,
            ) as T
    }
}
