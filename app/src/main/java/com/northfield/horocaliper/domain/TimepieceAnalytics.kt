package com.northfield.horocaliper.domain

import kotlin.math.abs

data class TimepieceSummaryInput(
    val id: String,
    val brand: String,
    val model: String,
    val caliber: String,
    val caseDiameterMm: Double,
    val lugToLugMm: Double,
    val lugWidthMm: Double,
    val beatRateVph: Int,
    val lastServiceEpochMs: Long?,
    val serviceIntervalMonths: Int,
    val driftReadingsSecPerDay: List<Double>,
)

data class CaliberComparisonRow(
    val timepieceId: String,
    val title: String,
    val caliber: String,
    val beatRateVph: Int,
    val avgDriftSecPerDay: Double?,
    val absDeviationSecPerDay: Double?,
    val withinCoscSpec: Boolean,
    val serviceOverdue: Boolean,
)

data class WatchBoxStats(
    val totalCount: Int,
    val avgDiameterMm: Double,
    val avgLugToLugMm: Double,
    val overdueCount: Int,
    val avgAbsDriftSecPerDay: Double?,
    val comparisonMatrix: List<CaliberComparisonRow>,
)

object TimepieceAnalytics {
    private const val MILLIS_PER_MONTH = 30.4375 * 24 * 60 * 60 * 1000L

    fun isServiceOverdue(
        lastServiceEpochMs: Long?,
        serviceIntervalMonths: Int,
        nowEpochMs: Long,
    ): Boolean {
        if (lastServiceEpochMs == null || lastServiceEpochMs <= 0L) return false
        val intervalMs = (serviceIntervalMonths.coerceIn(12, 120) * MILLIS_PER_MONTH).toLong()
        return (nowEpochMs - lastServiceEpochMs) >= intervalMs
    }

    fun isWithinCosc(avgDriftSecPerDay: Double?): Boolean {
        if (avgDriftSecPerDay == null) return false
        return avgDriftSecPerDay in -4.0..6.0
    }

    fun formatDrift(driftSecPerDay: Double?): String {
        if (driftSecPerDay == null || !driftSecPerDay.isFinite()) return "-- s/d"
        val rounded = CaliperEngine.roundToTenth(driftSecPerDay)
        val sign = if (rounded > 0.0) "+" else ""
        return "$sign${"%.1f".format(java.util.Locale.US, rounded)} s/d"
    }

    fun computeWatchBoxStats(
        watches: List<TimepieceSummaryInput>,
        nowEpochMs: Long,
    ): WatchBoxStats {
        if (watches.isEmpty()) {
            return WatchBoxStats(
                totalCount = 0,
                avgDiameterMm = 0.0,
                avgLugToLugMm = 0.0,
                overdueCount = 0,
                avgAbsDriftSecPerDay = null,
                comparisonMatrix = emptyList(),
            )
        }

        val rows =
            watches.map { watch ->
                val validDrifts = watch.driftReadingsSecPerDay.filter { it.isFinite() }
                val avgDrift = if (validDrifts.isEmpty()) null else validDrifts.average()
                val overdue = isServiceOverdue(watch.lastServiceEpochMs, watch.serviceIntervalMonths, nowEpochMs)
                CaliberComparisonRow(
                    timepieceId = watch.id,
                    title = "${watch.brand} ${watch.model}".trim(),
                    caliber = watch.caliber.ifBlank { "Unspecified" },
                    beatRateVph = watch.beatRateVph,
                    avgDriftSecPerDay = avgDrift?.let { CaliperEngine.roundToTenth(it) },
                    absDeviationSecPerDay = avgDrift?.let { CaliperEngine.roundToTenth(abs(it)) },
                    withinCoscSpec = isWithinCosc(avgDrift),
                    serviceOverdue = overdue,
                )
            }.sortedBy { it.absDeviationSecPerDay ?: Double.MAX_VALUE }

        val allAbsDrifts = rows.mapNotNull { it.absDeviationSecPerDay }
        return WatchBoxStats(
            totalCount = watches.size,
            avgDiameterMm = CaliperEngine.roundToTenth(watches.map { it.caseDiameterMm }.average()),
            avgLugToLugMm = CaliperEngine.roundToTenth(watches.map { it.lugToLugMm }.average()),
            overdueCount = rows.count { it.serviceOverdue },
            avgAbsDriftSecPerDay =
                if (allAbsDrifts.isEmpty()) null else CaliperEngine.roundToTenth(allAbsDrifts.average()),
            comparisonMatrix = rows,
        )
    }
}
