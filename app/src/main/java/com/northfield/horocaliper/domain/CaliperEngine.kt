package com.northfield.horocaliper.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Standard physical reference objects used to calibrate optical vernier measurements.
 */
enum class ReferenceObject(
    val id: String,
    val displayName: String,
    val referenceWidthMm: Double,
    val secondaryHeightMm: Double,
) {
    ISO_CARD("iso_card", "ISO Credit Card", 85.60, 53.98),
    US_QUARTER("us_quarter", "US Quarter (24.26 mm)", 24.26, 24.26),
    EURO_ONE("euro_one", "Euro 1 Coin (23.25 mm)", 23.25, 23.25),
    UK_POUND("uk_pound", "UK 1 Pound (23.03 mm)", 23.03, 23.03),
    STRAP_20MM("strap_20mm", "Known 20 mm Strap", 20.00, 20.00),
    CUSTOM("custom", "Custom Reference", 50.00, 50.00),
}

enum class CaliperAxis(val id: String, val label: String) {
    CASE_DIAMETER("diameter", "Case Diameter"),
    LUG_TO_LUG("lug_to_lug", "Lug-to-Lug"),
    LUG_WIDTH("lug_width", "Lug Width"),
    THICKNESS("thickness", "Case Thickness"),
}

enum class FitZone(val label: String) {
    COMPACT_VINTAGE("Compact Vintage Fit"),
    BALANCED_DAILY("Balanced Daily Fit"),
    FULL_WRIST_SPAN("Max Wrist Span"),
    LUG_OVERHANG_RISK("Lug Overhang Risk"),
}

data class CalibrationResult(
    val pixelsPerMm: Double,
    val referenceObject: ReferenceObject,
    val effectiveReferenceMm: Double,
    val precisionStepMm: Double,
)

data class CaliperReadingSet(
    val caseDiameterMm: Double = 38.5,
    val lugToLugMm: Double = 46.0,
    val lugWidthMm: Double = 20.0,
    val thicknessMm: Double = 11.2,
)

data class WristFitAssessment(
    val lugToLugToWristRatio: Double,
    val thicknessToDiameterRatio: Double,
    val recommendedStrapTaper: String,
    val fitZone: FitZone,
    val guidanceText: String,
)

/**
 * Pure optical vernier calibration and wrist-fit proportion calculation engine.
 */
object CaliperEngine {
    const val MIN_ZOOM = 1.0f
    const val MAX_ZOOM = 4.0f
    const val DEFAULT_WRIST_WIDTH_MM = 56.0

    fun computePixelsPerMm(
        referenceSpanPx: Float,
        referenceObject: ReferenceObject,
        customReferenceMm: Double = referenceObject.referenceWidthMm,
        zoomFactor: Float = 1.0f,
    ): CalibrationResult {
        val clampedZoom = zoomFactor.coerceIn(MIN_ZOOM, MAX_ZOOM).toDouble()
        val effectiveMm =
            if (referenceObject == ReferenceObject.CUSTOM) {
                customReferenceMm.coerceIn(5.0, 200.0)
            } else {
                referenceObject.referenceWidthMm
            }
        val safeSpanPx = referenceSpanPx.toDouble().coerceAtLeast(12.0)
        val basePixelsPerMm = (safeSpanPx / clampedZoom) / effectiveMm
        val precisionStep = (1.0 / (basePixelsPerMm * clampedZoom)).coerceIn(0.05, 0.5)
        return CalibrationResult(
            pixelsPerMm = basePixelsPerMm * clampedZoom,
            referenceObject = referenceObject,
            effectiveReferenceMm = effectiveMm,
            precisionStepMm = roundToTenth(precisionStep),
        )
    }

    fun spanPxToMm(
        jawSpanPx: Float,
        pixelsPerMm: Double,
        fineOffsetMm: Double = 0.0,
    ): Double {
        if (pixelsPerMm <= 0.0 || !pixelsPerMm.isFinite()) return 0.0
        val rawMm = (jawSpanPx.toDouble().coerceAtLeast(0.0) / pixelsPerMm) + fineOffsetMm
        return roundToHalfTenth(rawMm.coerceIn(2.0, 95.0))
    }

    fun mmToSpanPx(
        targetMm: Double,
        pixelsPerMm: Double,
    ): Float {
        if (pixelsPerMm <= 0.0 || !pixelsPerMm.isFinite()) return 0f
        return (targetMm.coerceIn(2.0, 95.0) * pixelsPerMm).toFloat()
    }

    /**
     * Returns true when crossing a 0.5 mm vernier detent boundary for crisp tactile haptics.
     */
    fun crossedDetent(previousMm: Double, nextMm: Double, stepMm: Double = 0.5): Boolean {
        if (stepMm <= 0.0) return false
        val prevBucket = (previousMm / stepMm).roundToInt()
        val nextBucket = (nextMm / stepMm).roundToInt()
        return prevBucket != nextBucket && abs(nextMm - previousMm) >= stepMm * 0.45
    }

    fun assessWristFit(
        readings: CaliperReadingSet,
        wristWidthMm: Double,
    ): WristFitAssessment {
        val safeWrist = wristWidthMm.coerceIn(38.0, 85.0)
        val safeDiameter = readings.caseDiameterMm.coerceAtLeast(18.0)
        val lugRatio = readings.lugToLugMm / safeWrist
        val thicknessRatio = readings.thicknessMm / safeDiameter

        val zone =
            when {
                lugRatio < 0.72 -> FitZone.COMPACT_VINTAGE
                lugRatio <= 0.86 -> FitZone.BALANCED_DAILY
                lugRatio <= 0.94 -> FitZone.FULL_WRIST_SPAN
                else -> FitZone.LUG_OVERHANG_RISK
            }

        val buckleWidth = suggestBuckleWidthMm(readings.lugWidthMm)
        val lugRounded = formatMm(readings.lugWidthMm)
        val buckleRounded = formatMm(buckleWidth)
        val guidance =
            when (zone) {
                FitZone.COMPACT_VINTAGE ->
                    "Leaves generous wrist margin; classic 1950s-70s dress proportions."
                FitZone.BALANCED_DAILY ->
                    "Ideal lug-to-wrist span (${(lugRatio * 100).roundToInt()}%) for all-day ergonomics."
                FitZone.FULL_WRIST_SPAN ->
                    "Bold wrist presence; curved spring bars or tapering leather keep lugs tucked."
                FitZone.LUG_OVERHANG_RISK ->
                    "Lugs exceed 94% of wrist span; curved-end FKM strap recommended."
            }

        return WristFitAssessment(
            lugToLugToWristRatio = roundToHundredth(lugRatio),
            thicknessToDiameterRatio = roundToHundredth(thicknessRatio),
            recommendedStrapTaper = "$lugRounded -> $buckleRounded mm",
            fitZone = zone,
            guidanceText = guidance,
        )
    }

    fun suggestBuckleWidthMm(lugWidthMm: Double): Double {
        val evenWidth = lugWidthMm.roundToInt()
        return when {
            evenWidth >= 22 -> (evenWidth - 4).toDouble()
            evenWidth >= 18 -> (evenWidth - 2).toDouble()
            else -> (evenWidth - 2).coerceAtLeast(12).toDouble()
        }
    }

    fun roundToTenth(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    fun roundToHalfTenth(value: Double): Double = (value * 20.0).roundToInt() / 20.0

    fun roundToHundredth(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun formatMm(value: Double): String {
        val rounded = roundToTenth(value)
        return if (abs(rounded - rounded.toInt()) < 0.05) {
            "${rounded.toInt()}"
        } else {
            "%.1f".format(java.util.Locale.US, rounded)
        }
    }
}
