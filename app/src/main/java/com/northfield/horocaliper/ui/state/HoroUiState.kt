package com.northfield.horocaliper.ui.state

import android.graphics.Bitmap
import com.northfield.horocaliper.data.ai.CasebackProvenanceResult
import com.northfield.horocaliper.data.local.TimepieceWithDrifts
import com.northfield.horocaliper.domain.CaliperAxis
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.CaliperReadingSet
import com.northfield.horocaliper.domain.HallmarkOrigin
import com.northfield.horocaliper.domain.PreciousMetal
import com.northfield.horocaliper.domain.ReferenceObject
import com.northfield.horocaliper.domain.SerialEstimateResult
import com.northfield.horocaliper.domain.WatchBoxStats
import com.northfield.horocaliper.domain.WatchHouse
import com.northfield.horocaliper.domain.WristFitAssessment
import java.io.File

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
