package com.northfield.horocaliper.data.ai

import android.content.Context
import android.graphics.Bitmap
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.Schema
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.northfield.horocaliper.domain.CaliberEntry
import com.northfield.horocaliper.domain.HallmarkAndCaliberDatabase
import com.northfield.horocaliper.domain.HallmarkEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable

@Serializable
data class CasebackProvenanceResult(
    val suspectedMaker: String,
    val caliberMarking: String,
    val hallmarkCodes: String,
    val metalPurityEstimate: String,
    val serialRangeHint: String,
    val confidenceNote: String,
    val sourceMode: String = "Gemini 2.5 Flash",
)

interface CasebackAnalyzer {
    suspend fun analyzeMacro(
        userHint: String,
        bitmap: Bitmap?,
    ): Result<CasebackProvenanceResult>
}

/**
 * Gemini 2.5 Flash macro analyzer for watch dials, movement bridges, and caseback hallmarks.
 * Falls back cleanly to deterministic offline reference matching when Firebase is unprovisioned
 * or offline.
 */
class CasebackAiAnalyzer(private val context: Context) : CasebackAnalyzer {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val provenanceSchema =
        Schema.obj(
            properties =
                mapOf(
                    "suspectedMaker" to Schema.string(),
                    "caliberMarking" to Schema.string(),
                    "hallmarkCodes" to Schema.string(),
                    "metalPurityEstimate" to Schema.string(),
                    "serialRangeHint" to Schema.string(),
                    "confidenceNote" to Schema.string(),
                ),
        )

    override suspend fun analyzeMacro(
        userHint: String,
        bitmap: Bitmap?,
    ): Result<CasebackProvenanceResult> {
        if (bitmap == null) {
            return Result.success(buildOfflineFallback(userHint, hasPhoto = false))
        }
        return withContext(Dispatchers.IO) {
            val firebaseReady = FirebaseApp.getApps(context).isNotEmpty()
            if (!firebaseReady) {
                return@withContext Result.success(buildOfflineFallback(userHint, hasPhoto = true))
            }

            runCatching {
                val scaled = scaleForInference(bitmap)
                val model =
                    Firebase.ai.generativeModel(
                        modelName = "gemini-2.5-flash",
                            generationConfig =
                                generationConfig {
                                    responseMimeType = "application/json"
                                    responseSchema = provenanceSchema
                                    temperature = 0.2f
                                },
                        )
                val promptText = buildPrompt(userHint)
                val response =
                    model.generateContent(
                        content {
                            image(scaled)
                            text(promptText)
                        },
                    )
                val raw = response.text ?: error("Empty Gemini response")
                json.decodeFromString<CasebackProvenanceResult>(raw)
                    .copy(sourceMode = "Gemini 2.5 Flash")
            }.recoverCatching { err ->
                buildOfflineFallback(
                    userHint = userHint,
                    hasPhoto = true,
                    fallbackNote = "Offline reference mode (${err.localizedMessage ?: "network unavailable"})",
                )
            }
        }
    }

    internal fun buildOfflineFallback(
        userHint: String,
        hasPhoto: Boolean,
        fallbackNote: String? = null,
    ): CasebackProvenanceResult {
        val hintLower = userHint.lowercase()
        val matchedCaliber = findCaliberMatch(hintLower)
        val matchedHallmark = findHallmarkMatch(hintLower)
        val maker = guessMaker(hintLower, matchedCaliber)
        val caliberText = formatCaliberHint(matchedCaliber, userHint)
        val hallmarkText = formatHallmarkHint(matchedHallmark, hintLower)
        val note =
            fallbackNote ?: if (hasPhoto) {
                "Offline preview analysis applied; connect Firebase AI Logic with live play build for vision OCR."
            } else {
                "Offline reference matcher used. Capture or pick a macro photo for Gemini 2.5 Flash inspection."
            }

        return CasebackProvenanceResult(
            suspectedMaker = maker,
            caliberMarking = caliberText,
            hallmarkCodes = hallmarkText,
            metalPurityEstimate = matchedHallmark?.karatLabel ?: "Verify 375 / 585 / 750 / 925 / 950 stamp",
            serialRangeHint = matchedCaliber?.era ?: "Cross-check serial in Hallmark & Serial tab",
            confidenceNote = note,
            sourceMode = "Offline Reference Analyzer",
        )
    }

    private fun buildPrompt(userHint: String): String =
        buildString {
            append(
                "You are a master Swiss horologist. Inspect this watch dial, movement bridge, " +
                    "or inner caseback macro photo. Extract visible maker engravings, caliber numbers, " +
                    "assay hallmark codes (750, 585, Helvetia, St. Bernard, Eagle, Anchor, etc.), " +
                    "metal purity estimate, and production serial-year hint. " +
                    "Be conservative and note uncertainty when markings are faint.",
            )
            if (userHint.isNotBlank()) {
                append("\nCollector notes / visible markings: ${userHint.take(240)}")
            }
        }

    private fun findCaliberMatch(hintLower: String): CaliberEntry? {
        val byCaliber =
            HallmarkAndCaliberDatabase.calibers.firstOrNull { cal ->
                cal.caliberName
                    .lowercase()
                    .removePrefix("cal. ")
                    .removePrefix("el primero cal. ")
                    .substringBefore(" (")
                    .split("/")
                    .map { it.trim() }
                    .any { token -> token.isNotBlank() && hintLower.contains(token) }
            }
        if (byCaliber != null) return byCaliber
        return HallmarkAndCaliberDatabase.calibers.firstOrNull { cal ->
            hintLower.contains(cal.maker.lowercase())
        }
    }

    private fun findHallmarkMatch(hintLower: String): HallmarkEntry? =
        HallmarkAndCaliberDatabase.hallmarks.firstOrNull { hm ->
            hintLower.contains(hm.purityCode.lowercase()) ||
                hintLower.contains(hm.name.lowercase())
        }

    private fun guessMaker(hintLower: String, matchedCaliber: CaliberEntry?): String {
        if (matchedCaliber != null) return matchedCaliber.maker
        val houses = listOf("omega" to "Omega", "rolex" to "Rolex", "seiko" to "Seiko", "longines" to "Longines")
        return houses.firstOrNull { hintLower.contains(it.first) }?.second ?: "Unverified Maker (Macro Hint)"
    }

    private fun formatCaliberHint(matchedCaliber: CaliberEntry?, userHint: String): String =
        when {
            matchedCaliber != null ->
                "${matchedCaliber.caliberName} (${matchedCaliber.beatRateVph} vph, ${matchedCaliber.jewels}J)"
            userHint.isNotBlank() -> "Parsed note: ${userHint.take(48)}"
            else -> "Manual caliber verification needed"
        }

    private fun formatHallmarkHint(matchedHallmark: HallmarkEntry?, hintLower: String): String =
        when {
            matchedHallmark != null -> "${matchedHallmark.name} (${matchedHallmark.origin.label})"
            hintLower.contains("18k") || hintLower.contains("750") -> "750 / 18K Assay Signature"
            else -> "Check inner caseback punch under 10x loupe"
        }

    private fun scaleForInference(source: Bitmap): Bitmap {
        val maxDim = 1024
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = maxDim.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
