package com.northfield.horocaliper.ui.state

import android.app.Activity
import android.net.Uri
import com.northfield.horocaliper.data.ai.CasebackProvenanceResult
import com.northfield.horocaliper.data.billing.ProPlan
import com.northfield.horocaliper.data.local.ThemeMode
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.TimepieceWithDrifts
import com.northfield.horocaliper.domain.CaliperAxis
import com.northfield.horocaliper.domain.ReferenceObject

sealed interface CaliperAction {
    data class SelectAxis(val axis: CaliperAxis) : CaliperAction

    data class SelectReference(val referenceObject: ReferenceObject) : CaliperAction

    data class SetCustomReferenceMm(val mm: Double) : CaliperAction

    data class ToggleCalibration(val enabled: Boolean) : CaliperAction

    data class UpdateReferenceSpanPx(val spanPx: Float) : CaliperAction

    data class SetZoom(val zoom: Float) : CaliperAction

    data object ToggleZoomLock : CaliperAction

    data class UpdateReadingMm(val mm: Double) : CaliperAction

    data class NudgeReadingMm(val deltaMm: Double) : CaliperAction

    data class SetWristWidthMm(val mm: Double) : CaliperAction

    data class SetLabelDraft(val label: String) : CaliperAction

    data class LoadPhotoUri(val uri: Uri) : CaliperAction

    data object ClearPhoto : CaliperAction

    data object SaveReading : CaliperAction

    data object SendToWatchDraft : CaliperAction
}

sealed interface ReferenceAction {
    data class SelectTab(val tab: ReferenceTab) : ReferenceAction

    data class UpdateHallmarkQuery(val query: String) : ReferenceAction

    data class SelectOrigin(val origin: com.northfield.horocaliper.domain.HallmarkOrigin) : ReferenceAction

    data class SelectMetal(val metal: com.northfield.horocaliper.domain.PreciousMetal) : ReferenceAction

    data class UpdateCaliberQuery(val query: String) : ReferenceAction

    data class SelectHouse(val house: com.northfield.horocaliper.domain.WatchHouse) : ReferenceAction

    data class UpdateSerialInput(val serial: String) : ReferenceAction

    data class UpdateMacroHint(val hint: String) : ReferenceAction

    data class LoadMacroPhoto(val uri: Uri) : ReferenceAction

    data object RunAiMacro : ReferenceAction

    data class CreateWatchFromAi(val result: CasebackProvenanceResult) : ReferenceAction
}

sealed interface VaultAction {
    data object OpenNewWatch : VaultAction

    data class OpenEditWatch(val watch: TimepieceEntity) : VaultAction

    data object DismissWatchDialog : VaultAction

    data class SaveTimepiece(val watch: TimepieceEntity) : VaultAction

    data class DeleteTimepiece(val watch: TimepieceEntity) : VaultAction

    data class OpenDriftDialog(val watchId: String) : VaultAction

    data object DismissDriftDialog : VaultAction

    data class LogDrift(
        val watchId: String,
        val driftSecPerDay: Double,
        val positionNote: String,
    ) : VaultAction

    data class MarkServicedToday(val watch: TimepieceEntity) : VaultAction

    data class SetRotationWatch(val watch: TimepieceEntity) : VaultAction

    data class LoadWatchInCaliper(val watch: TimepieceEntity) : VaultAction

    data object ExportCsv : VaultAction

    data class ExportPdf(val item: TimepieceWithDrifts) : VaultAction

    data object ExportJsonBackup : VaultAction

    data class ImportJsonBackup(val uri: Uri) : VaultAction
}

sealed interface ProSyncAction {
    data class LaunchPurchase(val activity: Activity, val plan: ProPlan) : ProSyncAction

    data object RestorePurchases : ProSyncAction

    data class SetDebugPreview(val enabled: Boolean) : ProSyncAction

    data class SetThemeMode(val mode: ThemeMode) : ProSyncAction

    data class SetDynamicColor(val enabled: Boolean) : ProSyncAction

    data class SignInGoogle(val activity: Activity) : ProSyncAction

    data object SignOut : ProSyncAction

    data object SyncCloudNow : ProSyncAction
}
