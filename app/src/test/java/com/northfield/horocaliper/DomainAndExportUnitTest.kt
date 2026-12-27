package com.northfield.horocaliper

import com.northfield.horocaliper.domain.BackupTimepieceRecord
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.CaliperReadingSet
import com.northfield.horocaliper.domain.FitZone
import com.northfield.horocaliper.domain.HallmarkAndCaliberDatabase
import com.northfield.horocaliper.domain.HallmarkOrigin
import com.northfield.horocaliper.domain.PreciousMetal
import com.northfield.horocaliper.domain.ReferenceObject
import com.northfield.horocaliper.domain.SpecExportCodec
import com.northfield.horocaliper.domain.TimepieceAnalytics
import com.northfield.horocaliper.domain.TimepieceSummaryInput
import com.northfield.horocaliper.domain.WatchBoxBackupPayload
import com.northfield.horocaliper.domain.WatchHouse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainAndExportUnitTest {
    @Test
    fun calibrationAndSpanConversionAreAccurate() {
        val cal =
            CaliperEngine.computePixelsPerMm(
                referenceSpanPx = 856f,
                referenceObject = ReferenceObject.ISO_CARD,
                zoomFactor = 1.0f,
            )
        assertEquals(10.0, cal.pixelsPerMm, 0.01)

        val measuredLug = CaliperEngine.spanPxToMm(jawSpanPx = 200f, pixelsPerMm = cal.pixelsPerMm)
        assertEquals(20.0, measuredLug, 0.05)
    }

    @Test
    fun wristFitAssessmentDetectsBalancedAndOverhangZones() {
        val balanced =
            CaliperEngine.assessWristFit(
                readings =
                    CaliperReadingSet(
                        caseDiameterMm = 38.0,
                        lugToLugMm = 45.0,
                        lugWidthMm = 20.0,
                        thicknessMm = 11.0,
                    ),
                wristWidthMm = 56.0,
            )
        assertEquals(FitZone.BALANCED_DAILY, balanced.fitZone)
        assertEquals("20 -> 18 mm", balanced.recommendedStrapTaper)

        val overhang =
            CaliperEngine.assessWristFit(
                readings =
                    CaliperReadingSet(
                        caseDiameterMm = 45.0,
                        lugToLugMm = 54.0,
                        lugWidthMm = 22.0,
                        thicknessMm = 14.0,
                    ),
                wristWidthMm = 54.0,
            )
        assertEquals(FitZone.LUG_OVERHANG_RISK, overhang.fitZone)
    }

    @Test
    fun hallmarkAndCaliberDatabaseFiltersAccurately() {
        val swissGold =
            HallmarkAndCaliberDatabase.searchHallmarks(
                query = "750",
                origin = HallmarkOrigin.SWISS,
                metal = PreciousMetal.GOLD,
            )
        assertTrue(swissGold.any { it.id == "ch_helvetia" })

        val valjoux = HallmarkAndCaliberDatabase.searchCalibers("Valjoux 72")
        assertEquals(1, valjoux.size)
        assertEquals(18000, valjoux.first().beatRateVph)

        val seikoEstimate = HallmarkAndCaliberDatabase.estimateSerialYear(WatchHouse.SEIKO, "7N0412")
        assertNotNull(seikoEstimate)
        assertTrue(seikoEstimate!!.estimatedPeriod.contains("November"))
        assertTrue(seikoEstimate.estimatedPeriod.contains("1977"))
    }

    @Test
    fun analyticsComputesCoscAndServiceOverdue() {
        val now = 1_780_000_000_000L
        val sixYearsAgo = now - (72L * 31L * 24L * 60L * 60L * 1000L)
        val stats =
            TimepieceAnalytics.computeWatchBoxStats(
                watches =
                    listOf(
                        TimepieceSummaryInput(
                            id = "w1",
                            brand = "Omega",
                            model = "Constellation",
                            caliber = "Cal. 564",
                            caseDiameterMm = 35.0,
                            lugToLugMm = 42.0,
                            lugWidthMm = 19.0,
                            beatRateVph = 19800,
                            lastServiceEpochMs = sixYearsAgo,
                            serviceIntervalMonths = 60,
                            driftReadingsSecPerDay = listOf(1.5, 2.5),
                        ),
                    ),
                nowEpochMs = now,
            )
        assertEquals(1, stats.totalCount)
        assertEquals(1, stats.overdueCount)
        assertTrue(stats.comparisonMatrix.first().withinCoscSpec)
    }

    @Test
    fun csvSanitizationEscapesFormulaInjectionPayloads() {
        assertEquals("\"'=cmd|' /C calc'!A0\"", SpecExportCodec.sanitizeCsvCell("=cmd|' /C calc'!A0"))
        assertEquals("\"'+1+1\"", SpecExportCodec.sanitizeCsvCell("+1+1"))
        assertEquals("\"'-2*3\"", SpecExportCodec.sanitizeCsvCell("-2*3"))
        assertEquals("\"'@SUM(1,2)\"", SpecExportCodec.sanitizeCsvCell("@SUM(1,2)"))
        assertEquals("\"' =1+1\"", SpecExportCodec.sanitizeCsvCell(" =1+1"))
        assertEquals("Omega", SpecExportCodec.sanitizeCsvCell("Omega"))
    }

    @Test
    fun backupCodecRejectsOversizedAndMalformedPayloads() {
        val valid =
            WatchBoxBackupPayload(
                exportedAtEpochMs = 1_750_000_000_000L,
                timepieces =
                    listOf(
                        BackupTimepieceRecord(
                            id = "id-1",
                            brand = "Longines",
                            model = "Flagship",
                            referenceNumber = "3410",
                            serialNumber = "12450100",
                            estimatedYear = "1964",
                            caliber = "Cal. 30L",
                            caseDiameterMm = 35.5,
                            lugToLugMm = 43.0,
                            lugWidthMm = 18.0,
                            thicknessMm = 9.5,
                            wristWidthMm = 56.0,
                            hallmarkNote = "Helvetia 750",
                            beatRateVph = 18000,
                        ),
                    ),
                driftLogs = emptyList(),
            )
        val encoded = SpecExportCodec.encodeBackupJson(valid)
        val decoded = SpecExportCodec.decodeBackupJson(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals("Longines", decoded.getOrThrow().timepieces.first().brand)

        val oversized = "a".repeat(SpecExportCodec.MAX_IMPORT_BYTES + 64)
        assertFalse(SpecExportCodec.decodeBackupJson(oversized).isSuccess)
        assertFalse(SpecExportCodec.decodeBackupJson("{not-json}").isSuccess)
    }
}
