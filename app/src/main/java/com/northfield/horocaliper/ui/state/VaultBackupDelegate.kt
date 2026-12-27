package com.northfield.horocaliper.ui.state

import android.content.Context
import android.net.Uri
import com.northfield.horocaliper.data.export.PdfDossierGenerator
import com.northfield.horocaliper.data.local.DriftLogEntity
import com.northfield.horocaliper.data.local.TimepieceDao
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.TimepieceWithDrifts
import com.northfield.horocaliper.domain.BackupDriftRecord
import com.northfield.horocaliper.domain.BackupTimepieceRecord
import com.northfield.horocaliper.domain.SpecExportCodec
import com.northfield.horocaliper.domain.WatchBoxBackupPayload
import com.northfield.horocaliper.widget.WatchRotationGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Handles bounded CSV, PDF dossier, and JSON backup import/export operations for Watch Box data.
 */
internal class VaultBackupDelegate(
    private val appContext: Context,
    private val timepieceDao: TimepieceDao,
) {
    suspend fun buildCsvShareRequest(): Result<ShareRequest> {
        val items = timepieceDao.getAllWithDriftsOnce()
        if (items.isEmpty()) {
            return Result.failure(IllegalStateException("Add at least one watch before exporting CSV."))
        }
        val latestDrifts =
            items.associate { item ->
                item.timepiece.id to item.drifts.maxByOrNull { it.recordedAtEpochMs }?.driftSecondsPerDay
            }
        val csv = SpecExportCodec.exportCsv(items.map { it.timepiece.toBackupRecord() }, latestDrifts)
        return PdfDossierGenerator.writeTextExportFile(appContext, "horocaliper_watchbox.csv", csv)
            .map { ShareRequest(it, "text/csv", "Export Watch Box CSV") }
    }

    suspend fun buildPdfShareRequest(item: TimepieceWithDrifts): Result<ShareRequest> {
        val drifts =
            item.drifts.sortedByDescending { it.recordedAtEpochMs }.map {
                BackupDriftRecord(
                    it.id,
                    it.timepieceId,
                    it.driftSecondsPerDay,
                    it.positionNote,
                    it.recordedAtEpochMs,
                )
            }
        return PdfDossierGenerator.generateInsuranceDossierPdf(
            context = appContext,
            watch = item.timepiece.toBackupRecord(),
            drifts = drifts,
        ).map { ShareRequest(it, "application/pdf", "Share Collector PDF") }
    }

    suspend fun buildJsonBackupShareRequest(): Result<ShareRequest> {
        val items = timepieceDao.getAllWithDriftsOnce()
        val payload =
            WatchBoxBackupPayload(
                exportedAtEpochMs = System.currentTimeMillis(),
                timepieces = items.map { it.timepiece.toBackupRecord() },
                driftLogs =
                    items.flatMap { it.drifts }.map {
                        BackupDriftRecord(
                            it.id,
                            it.timepieceId,
                            it.driftSecondsPerDay,
                            it.positionNote,
                            it.recordedAtEpochMs,
                        )
                    },
            )
        val jsonText = SpecExportCodec.encodeBackupJson(payload)
        return PdfDossierGenerator.writeTextExportFile(appContext, "horocaliper_backup.json", jsonText)
            .map { ShareRequest(it, "application/json", "Save JSON Backup") }
    }

    suspend fun importJsonBackup(uri: Uri): Result<Int> {
        val raw =
            withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > SpecExportCodec.MAX_IMPORT_BYTES) {
                            error("File exceeds 2 MB limit.")
                        }
                        bytes.toString(Charsets.UTF_8)
                    } ?: error("Unable to open selected file.")
                }
            }.getOrElse { return Result.failure(it) }

        val payload = SpecExportCodec.decodeBackupJson(raw).getOrElse { return Result.failure(it) }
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
                DriftLogEntity(d.id, d.timepieceId, d.driftSecondsPerDay, d.positionNote, d.recordedAtEpochMs),
            )
        }
        WatchRotationGlanceWidget.refreshAll(appContext)
        return Result.success(payload.timepieces.size)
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
}
