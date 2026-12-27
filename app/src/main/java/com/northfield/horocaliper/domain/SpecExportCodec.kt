package com.northfield.horocaliper.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable

@Serializable
data class BackupDriftRecord(
    val id: String,
    val timepieceId: String,
    val driftSecondsPerDay: Double,
    val positionNote: String,
    val recordedAtEpochMs: Long,
)

@Serializable
data class BackupTimepieceRecord(
    val id: String,
    val brand: String,
    val model: String,
    val referenceNumber: String,
    val serialNumber: String,
    val estimatedYear: String,
    val caliber: String,
    val caseDiameterMm: Double,
    val lugToLugMm: Double,
    val lugWidthMm: Double,
    val thicknessMm: Double,
    val wristWidthMm: Double,
    val hallmarkNote: String,
    val beatRateVph: Int,
    val lastServiceEpochMs: Long? = null,
    val serviceIntervalMonths: Int = 60,
    val aiProvenanceSummary: String = "",
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class WatchBoxBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val timepieces: List<BackupTimepieceRecord>,
    val driftLogs: List<BackupDriftRecord>,
)

/**
 * Pure serialization & spreadsheet-safe export codec for HoroCaliper Watch Box records.
 */
object SpecExportCodec {
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
    const val MAX_TIMEPIECES = 500
    const val MAX_DRIFT_LOGS = 2000

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val formulaTriggers = setOf('=', '+', '-', '@', '\t', '\r')

    /**
     * Neutralizes CSV/Excel formula injection (CWE-1236) on both raw and trimmed prefixes.
     */
    fun sanitizeCsvCell(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val trimmedStart = cleaned.trimStart()
        val needsNeutralize =
            (cleaned.isNotEmpty() && cleaned.first() in formulaTriggers) ||
                (trimmedStart.isNotEmpty() && trimmedStart.first() in formulaTriggers)
        val safeValue = if (needsNeutralize) "'$cleaned" else cleaned
        val needsQuotes =
            safeValue.contains(',') || safeValue.contains('"') || needsNeutralize
        return if (needsQuotes) {
            "\"${safeValue.replace("\"", "\"\"")}\""
        } else {
            safeValue
        }
    }

    fun formatForumSpecCard(
        watch: BackupTimepieceRecord,
        latestDriftSecPerDay: Double?,
    ): String {
        val fit =
            CaliperEngine.assessWristFit(
                readings = CaliperReadingSet(
                    caseDiameterMm = watch.caseDiameterMm,
                    lugToLugMm = watch.lugToLugMm,
                    lugWidthMm = watch.lugWidthMm,
                    thicknessMm = watch.thicknessMm,
                ),
                wristWidthMm = watch.wristWidthMm,
            )
        return buildString {
            appendLine("=== HOROCALIPER SPEC CARD ===")
            appendLine("${watch.brand} ${watch.model}".trim())
            if (watch.referenceNumber.isNotBlank()) {
                appendLine("Ref: ${watch.referenceNumber} | Era: ${watch.estimatedYear.ifBlank { "Unspecified" }}")
            }
            appendLine(
                "Case: ${CaliperEngine.formatMm(watch.caseDiameterMm)} mm dia | " +
                    "${CaliperEngine.formatMm(watch.lugToLugMm)} mm L2L | " +
                    "${CaliperEngine.formatMm(watch.lugWidthMm)} mm lugs | " +
                    "${CaliperEngine.formatMm(watch.thicknessMm)} mm thick",
            )
            appendLine("Strap Taper: ${fit.recommendedStrapTaper} | Fit: ${fit.fitZone.label}")
            appendLine("Caliber: ${watch.caliber.ifBlank { "Unspecified" }} (${watch.beatRateVph} vph)")
            if (watch.hallmarkNote.isNotBlank()) {
                appendLine("Hallmark: ${watch.hallmarkNote}")
            }
            appendLine("Accuracy Drift: ${TimepieceAnalytics.formatDrift(latestDriftSecPerDay)}")
        }.trim()
    }

    fun exportCsv(
        watches: List<BackupTimepieceRecord>,
        latestDriftByWatchId: Map<String, Double?>,
    ): String {
        val header = listOf(
            "Brand",
            "Model",
            "Reference",
            "Serial",
            "EstimatedYear",
            "Caliber",
            "BeatRateVPH",
            "CaseDiameterMm",
            "LugToLugMm",
            "LugWidthMm",
            "ThicknessMm",
            "Hallmark",
            "LatestDriftSecPerDay",
        ).joinToString(",") { sanitizeCsvCell(it) }

        val rows =
            watches.map { w ->
                val driftStr = latestDriftByWatchId[w.id]?.let { "%.1f".format(java.util.Locale.US, it) }.orEmpty()
                listOf(
                    w.brand,
                    w.model,
                    w.referenceNumber,
                    w.serialNumber,
                    w.estimatedYear,
                    w.caliber,
                    w.beatRateVph.toString(),
                    "%.1f".format(java.util.Locale.US, w.caseDiameterMm),
                    "%.1f".format(java.util.Locale.US, w.lugToLugMm),
                    "%.1f".format(java.util.Locale.US, w.lugWidthMm),
                    "%.1f".format(java.util.Locale.US, w.thicknessMm),
                    w.hallmarkNote,
                    driftStr,
                ).joinToString(",") { sanitizeCsvCell(it) }
            }

        return (listOf(header) + rows).joinToString("\n")
    }

    fun encodeBackupJson(payload: WatchBoxBackupPayload): String = json.encodeToString(payload)

    fun decodeBackupJson(rawJson: String): Result<WatchBoxBackupPayload> = runCatching {
        val byteLen = rawJson.toByteArray(Charsets.UTF_8).size
        require(byteLen in 2..MAX_IMPORT_BYTES) {
            "Backup file exceeds the 2 MB import safety limit."
        }
        val parsed = json.decodeFromString<WatchBoxBackupPayload>(rawJson)
        require(parsed.timepieces.size <= MAX_TIMEPIECES) {
            "Backup exceeds maximum of $MAX_TIMEPIECES timepieces."
        }
        require(parsed.driftLogs.size <= MAX_DRIFT_LOGS) {
            "Backup exceeds maximum of $MAX_DRIFT_LOGS drift records."
        }
        val sanitizedWatches =
            parsed.timepieces.map { w ->
                require(w.brand.isNotBlank() || w.model.isNotBlank()) {
                    "Watch entry must have a brand or model."
                }
                w.copy(
                    caseDiameterMm = w.caseDiameterMm.coerceIn(14.0, 65.0),
                    lugToLugMm = w.lugToLugMm.coerceIn(18.0, 75.0),
                    lugWidthMm = w.lugWidthMm.coerceIn(8.0, 34.0),
                    thicknessMm = w.thicknessMm.coerceIn(3.0, 30.0),
                    wristWidthMm = w.wristWidthMm.coerceIn(38.0, 85.0),
                    beatRateVph = w.beatRateVph.coerceIn(14400, 72000),
                )
            }
        parsed.copy(timepieces = sanitizedWatches)
    }
}
