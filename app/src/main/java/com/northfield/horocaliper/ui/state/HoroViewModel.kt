package com.northfield.horocaliper.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.northfield.horocaliper.data.ai.CasebackAnalyzer
import com.northfield.horocaliper.data.billing.EntitlementRepository
import com.northfield.horocaliper.data.billing.EntitlementState
import com.northfield.horocaliper.data.cloud.CloudSyncState
import com.northfield.horocaliper.data.cloud.CloudVaultSyncRepository
import com.northfield.horocaliper.data.local.CaliperMeasurementDao
import com.northfield.horocaliper.data.local.DriftLogEntity
import com.northfield.horocaliper.data.local.TimepieceDao
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.UserPreferences
import com.northfield.horocaliper.data.local.UserPreferencesRepository
import com.northfield.horocaliper.domain.CaliperAxis
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.CaliperReadingSet
import com.northfield.horocaliper.domain.ReferenceObject
import com.northfield.horocaliper.domain.TimepieceAnalytics
import com.northfield.horocaliper.domain.TimepieceSummaryInput
import com.northfield.horocaliper.HoroCaliperApp
import com.northfield.horocaliper.widget.WatchRotationGlanceWidget
import java.util.UUID
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HoroViewModel(
    private val appContext: Context,
    private val timepieceDao: TimepieceDao,
    measurementDao: CaliperMeasurementDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val entitlementRepository: EntitlementRepository,
    casebackAnalyzer: CasebackAnalyzer,
    private val cloudSyncRepository: CloudVaultSyncRepository,
) : ViewModel() {
    private val backupDelegate = VaultBackupDelegate(appContext, timepieceDao)
    private val studioDelegate =
        StudioActionsDelegate(
            appContext = appContext,
            measurementDao = measurementDao,
            preferencesRepository = preferencesRepository,
            casebackAnalyzer = casebackAnalyzer,
            cloudSyncRepository = cloudSyncRepository,
        )

    private val _destination = MutableStateFlow(StudioDestination.CALIPER)
    val destination: StateFlow<StudioDestination> = _destination.asStateFlow()

    private val _caliperState = MutableStateFlow(CaliperStudioState())
    val caliperState: StateFlow<CaliperStudioState> = _caliperState.asStateFlow()

    private val _referenceState = MutableStateFlow(ReferenceStudioState())
    val referenceState: StateFlow<ReferenceStudioState> = _referenceState.asStateFlow()

    private val _pendingWatchDraft = MutableStateFlow<TimepieceEntity?>(null)
    val pendingWatchDraft: StateFlow<TimepieceEntity?> = _pendingWatchDraft.asStateFlow()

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
                stats = TimepieceAnalytics.computeWatchBoxStats(inputs, System.currentTimeMillis()),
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
            val refObj =
                ReferenceObject.entries.firstOrNull { it.id == snapshot.preferredReferenceId }
                    ?: ReferenceObject.ISO_CARD
            _caliperState.update {
                it.copy(wristWidthMm = snapshot.wristWidthMm, referenceObject = refObj)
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
            HoroCaliperApp.ACTION_MEASURE_LUG -> {
                _destination.value = StudioDestination.CALIPER
                _caliperState.update { it.copy(activeAxis = CaliperAxis.LUG_WIDTH) }
            }
            HoroCaliperApp.ACTION_LOG_DRIFT -> _destination.value = StudioDestination.WATCH_BOX
        }
    }

    fun navigateTo(dest: StudioDestination) {
        _destination.value = dest
    }

    fun onCaliper(action: CaliperAction) {
        viewModelScope.launch {
            studioDelegate.handleCaliper(
                action = action,
                caliperState = _caliperState,
                onPostMessage = ::postMessage,
                onOpenDraft = { draft ->
                    _pendingWatchDraft.value = draft
                    _destination.value = StudioDestination.WATCH_BOX
                },
            )
        }
    }

    fun onReference(action: ReferenceAction) {
        viewModelScope.launch {
            studioDelegate.handleReference(
                action = action,
                referenceState = _referenceState,
                caliperState = _caliperState.value,
                isPro = entitlementState.value.isPro,
                onRequirePro = {
                    postMessage("Gemini 2.5 Flash macro inspection requires HoroCaliper Pro.")
                    _destination.value = StudioDestination.PRO_SYNC
                },
                onOpenDraft = { draft ->
                    _pendingWatchDraft.value = draft
                    _destination.value = StudioDestination.WATCH_BOX
                },
            )
        }
    }

    fun onVault(action: VaultAction) {
        when (action) {
            VaultAction.OpenNewWatch ->
                _pendingWatchDraft.value = studioDelegate.buildEmptyWatchDraft(_caliperState.value)
            is VaultAction.OpenEditWatch -> _pendingWatchDraft.value = action.watch
            VaultAction.DismissWatchDialog -> _pendingWatchDraft.value = null
            is VaultAction.SaveTimepiece -> saveTimepiece(action.watch)
            is VaultAction.DeleteTimepiece -> deleteTimepiece(action.watch)
            is VaultAction.OpenDriftDialog -> _openDriftDialogWatchId.value = action.watchId
            VaultAction.DismissDriftDialog -> _openDriftDialogWatchId.value = null
            is VaultAction.LogDrift -> logAccuracyDrift(action.watchId, action.driftSecPerDay, action.positionNote)
            is VaultAction.MarkServicedToday -> markWatchServicedToday(action.watch)
            is VaultAction.SetRotationWatch -> setRotationWidgetWatch(action.watch)
            is VaultAction.LoadWatchInCaliper -> loadWatchIntoCaliper(action.watch)
            VaultAction.ExportCsv -> launchShare { backupDelegate.buildCsvShareRequest() }
            is VaultAction.ExportPdf -> {
                if (!entitlementState.value.isPro) {
                    postMessage("Insurance-grade PDF dossier requires HoroCaliper Pro.")
                    _destination.value = StudioDestination.PRO_SYNC
                } else {
                    launchShare { backupDelegate.buildPdfShareRequest(action.item) }
                }
            }
            VaultAction.ExportJsonBackup -> launchShare { backupDelegate.buildJsonBackupShareRequest() }
            is VaultAction.ImportJsonBackup -> importBackup(action.uri)
        }
    }

    fun onProSync(action: ProSyncAction) {
        when (action) {
            is ProSyncAction.LaunchPurchase -> entitlementRepository.launchPurchase(action.activity, action.plan)
            ProSyncAction.RestorePurchases -> viewModelScope.launch { entitlementRepository.restorePurchases() }
            is ProSyncAction.SetDebugPreview ->
                viewModelScope.launch { entitlementRepository.setDebugPreviewPro(action.enabled) }
            is ProSyncAction.SetThemeMode -> viewModelScope.launch { preferencesRepository.setThemeMode(action.mode) }
            is ProSyncAction.SetDynamicColor ->
                viewModelScope.launch { preferencesRepository.setUseDynamicColor(action.enabled) }
            is ProSyncAction.SignInGoogle ->
                viewModelScope.launch { cloudSyncRepository.signInWithGoogle(action.activity) }
            ProSyncAction.SignOut -> cloudSyncRepository.signOut()
            ProSyncAction.SyncCloudNow ->
                viewModelScope.launch { cloudSyncRepository.syncWatchBoxNow(entitlementState.value.isPro) }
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

    private fun saveTimepiece(watch: TimepieceEntity) {
        viewModelScope.launch {
            val cleaned =
                watch.copy(
                    brand = watch.brand.trim().take(64),
                    model = watch.model.trim().take(64),
                    referenceNumber = watch.referenceNumber.trim().take(40),
                    serialNumber = watch.serialNumber.trim().take(40),
                    estimatedYear = watch.estimatedYear.trim().take(40),
                    caliber = watch.caliber.trim().take(64),
                    hallmarkNote = watch.hallmarkNote.trim().take(120),
                    updatedAtEpochMs = System.currentTimeMillis(),
                )
            timepieceDao.upsertTimepiece(cleaned)
            _pendingWatchDraft.value = null
            postMessage("Saved ${cleaned.brand} ${cleaned.model} to Watch Box.")
            if (preferences.value.rotationWatchId.isBlank()) {
                preferencesRepository.setRotationWatchId(cleaned.id)
            }
            WatchRotationGlanceWidget.refreshAll(appContext)
        }
    }

    private fun deleteTimepiece(watch: TimepieceEntity) {
        viewModelScope.launch {
            timepieceDao.deleteTimepieceById(watch.id)
            WatchRotationGlanceWidget.refreshAll(appContext)
            postMessage("Removed ${watch.brand} ${watch.model}.")
        }
    }

    private fun logAccuracyDrift(watchId: String, driftSecPerDay: Double, positionNote: String) {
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
            timepieceDao.getById(watchId)?.let {
                timepieceDao.upsertTimepiece(it.copy(updatedAtEpochMs = System.currentTimeMillis()))
            }
            WatchRotationGlanceWidget.refreshAll(appContext)
            _openDriftDialogWatchId.value = null
            postMessage("Logged ${TimepieceAnalytics.formatDrift(log.driftSecondsPerDay)} (${log.positionNote}).")
        }
    }

    private fun markWatchServicedToday(watch: TimepieceEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            timepieceDao.upsertTimepiece(watch.copy(lastServiceEpochMs = now, updatedAtEpochMs = now))
            WatchRotationGlanceWidget.refreshAll(appContext)
            postMessage("Recorded service date for ${watch.brand} ${watch.model}.")
        }
    }

    private fun setRotationWidgetWatch(watch: TimepieceEntity) {
        viewModelScope.launch {
            preferencesRepository.setRotationWatchId(watch.id)
            WatchRotationGlanceWidget.refreshAll(appContext)
            postMessage("Widget rotation set to ${watch.brand} ${watch.model}.")
        }
    }

    private fun loadWatchIntoCaliper(watch: TimepieceEntity) {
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

    private fun launchShare(block: suspend () -> Result<ShareRequest>) {
        viewModelScope.launch {
            block()
                .onSuccess { _shareRequest.value = it }
                .onFailure { postMessage(it.localizedMessage ?: "Export failed.") }
        }
    }

    private fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupDelegate.importJsonBackup(uri)
                .onSuccess { count -> postMessage("Imported $count watches.") }
                .onFailure { err -> postMessage("Import error: ${err.localizedMessage}") }
        }
    }

    class Factory(private val app: HoroCaliperApp) : ViewModelProvider.Factory {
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
