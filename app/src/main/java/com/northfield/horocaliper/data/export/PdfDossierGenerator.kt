package com.northfield.horocaliper.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.northfield.horocaliper.domain.BackupDriftRecord
import com.northfield.horocaliper.domain.BackupTimepieceRecord
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.CaliperReadingSet
import com.northfield.horocaliper.domain.TimepieceAnalytics
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates insurance-grade horological PDF dossiers and manages FileProvider export URIs.
 */
object PdfDossierGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    suspend fun generateInsuranceDossierPdf(
        context: Context,
        watch: BackupTimepieceRecord,
        drifts: List<BackupDriftRecord>,
    ): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val safeName =
                    "${watch.brand}_${watch.model}"
                        .replace(Regex("[^A-Za-z0-9_-]"), "_")
                        .take(40)
                        .ifBlank { "timepiece" }
                val pdfFile = File(exportDir, "HoroCaliper_${safeName}_Dossier.pdf")

                val document = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
                val page = document.startPage(pageInfo)
                renderDossierPage(page.canvas, watch, drifts)
                document.finishPage(page)

                FileOutputStream(pdfFile).use { out -> document.writeTo(out) }
                document.close()
                pdfFile
            }
        }

    private fun renderDossierPage(
        canvas: Canvas,
        watch: BackupTimepieceRecord,
        drifts: List<BackupDriftRecord>,
    ) {
        val titlePaint =
            Paint().apply {
                color = Color.rgb(16, 21, 30)
                textSize = 22f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
        val subPaint =
            Paint().apply {
                color = Color.rgb(133, 93, 20)
                textSize = 11f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        val bodyPaint =
            Paint().apply {
                color = Color.rgb(40, 48, 60)
                textSize = 11f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
        val linePaint =
            Paint().apply {
                color = Color.rgb(184, 134, 45)
                strokeWidth = 2f
            }

        var y = 52f
        canvas.drawText("HOROCALIPER COLLECTOR DOSSIER", 44f, y, subPaint)
        y += 28f
        canvas.drawText("${watch.brand} ${watch.model}".trim(), 44f, y, titlePaint)
        y += 14f
        canvas.drawLine(44f, y, (PAGE_WIDTH - 44).toFloat(), y, linePaint)
        y += 26f

        for (line in buildDossierLines(watch, drifts.size)) {
            for (wLine in wrapText(line, 74)) {
                canvas.drawText(wLine, 44f, y, bodyPaint)
                y += 18f
            }
        }
        drawDriftSection(canvas, bodyPaint, drifts, y)
    }

    private fun buildDossierLines(watch: BackupTimepieceRecord, driftCount: Int): List<String> {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val fit =
            CaliperEngine.assessWristFit(
                CaliperReadingSet(
                    caseDiameterMm = watch.caseDiameterMm,
                    lugToLugMm = watch.lugToLugMm,
                    lugWidthMm = watch.lugWidthMm,
                    thicknessMm = watch.thicknessMm,
                ),
                watch.wristWidthMm,
            )
        return listOf(
            "Generated: $dateStr UTC",
            "Reference: ${watch.referenceNumber.ifBlank { "Unspecified" }}",
            "Serial: ${watch.serialNumber.ifBlank { "Unspecified" }} | Era: ${watch.estimatedYear.ifBlank { "N/A" }}",
            "Caliber: ${watch.caliber.ifBlank { "Unspecified" }} | Beat Rate: ${watch.beatRateVph} vph",
            "Hallmark / Case Assay: ${watch.hallmarkNote.ifBlank { "None recorded" }}",
            "",
            "--- CALIBRATED CASE GEOMETRY ---",
            "Case Diameter: ${CaliperEngine.formatMm(watch.caseDiameterMm)} mm",
            "Lug-to-Lug Span: ${CaliperEngine.formatMm(watch.lugToLugMm)} mm",
            "Lug Width (Strap): ${CaliperEngine.formatMm(watch.lugWidthMm)} mm (${fit.recommendedStrapTaper})",
            "Case Thickness: ${CaliperEngine.formatMm(watch.thicknessMm)} mm",
            "Wrist-Fit Verdict: ${fit.fitZone.label} (L2L/Wrist ${fit.lugToLugToWristRatio})",
            "",
            "--- AI / PROVENANCE NOTES ---",
            watch.aiProvenanceSummary.ifBlank { "No macro provenance dossier attached yet." },
            "",
            "--- ACCURACY DRIFT LOG ($driftCount entries) ---",
        )
    }

    private fun drawDriftSection(
        canvas: Canvas,
        bodyPaint: Paint,
        drifts: List<BackupDriftRecord>,
        startY: Float,
    ) {
        var y = startY
        if (drifts.isEmpty()) {
            canvas.drawText("No drift observations logged yet.", 44f, y, bodyPaint)
            return
        }
        drifts.take(12).forEach { log ->
            val logDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(log.recordedAtEpochMs))
            val driftTxt = TimepieceAnalytics.formatDrift(log.driftSecondsPerDay)
            canvas.drawText("$logDate  $driftTxt  [${log.positionNote}]", 44f, y, bodyPaint)
            y += 17f
        }
    }

    suspend fun writeTextExportFile(
        context: Context,
        filename: String,
        content: String,
    ): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(exportDir, filename)
                file.writeText(content, Charsets.UTF_8)
                file
            }
        }

    fun launchShareIntent(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        val chooser = Intent.createChooser(intent, chooserTitle).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(chooser)
    }

    private fun wrapText(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = mutableListOf<String>()
        var remaining = text
        while (remaining.length > maxChars) {
            val splitAt = remaining.lastIndexOf(' ', maxChars).takeIf { it > 10 } ?: maxChars
            result.add(remaining.substring(0, splitAt))
            remaining = remaining.substring(splitAt).trimStart()
        }
        if (remaining.isNotEmpty()) result.add(remaining)
        return result
    }
}
