package com.northfield.horocaliper.data.ai

import android.content.Context
import android.graphics.Bitmap
import com.google.firebase.ai.ai
import com.google.firebase.ai.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.Schema
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.northfield.horocaliper.domain.HallmarkAndCaliberDatabase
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
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val provenanceSchema = Schema.obj(
        properties = mapOf(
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
    ): Result<CasebackProvenanceResult> = withContext(Dispatchers.IO) {
        val firebaseReady = FirebaseApp.getApps(context).isNotEmpty()
        if (!firebaseReady || bitmap == null) {
            return@withContext Result.success(buildOfflineFallback(userHint, hasPhoto = bitmap != null))
        }

        runCatching {
            val scaled = scaleForInference(bitmap)
            val model =
                Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(
                        modelName = "gemini-2.5-flash",
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                            responseSchema = provenanceSchema
                            temperature = 0.2f
                        },
                    )
            val promptText =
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

    internal fun buildOfflineFallback(
        userHint: String,
        hasPhoto: Boolean,
        fallbackNote: String? = null,
    ): CasebackProvenanceResult {
        val hintLower = userHint.lowercase()
        val matchedCaliber =
            HallmarkAndCaliberDatabase.calibers.firstOrNull { cal ->
                hintLower.contains(cal.maker.lowercase()) ||
                    hintLower.contains(cal.caliberName.lowercase().removePrefix("cal. "))
            }
        val matchedHallmark =
            HallmarkAndCaliberDatabase.hallmarks.firstOrNull { hm ->
                hintLower.contains(hm.purityCode.lowercase()) ||
                    hintLower.contains(hm.name.lowercase()) ||
                    (hm.purityCode.contains("750") && hintLower.contains("750")) ||
                    (hm.purityCode.contains("585") && hintLower.contains("585"))
            }

        val maker = matchedCaliber?.maker ?: when {
            hintLower.contains("omega") -> "Omega"
            hintLower.contains("rolex") -> "Rolex"
            hintLower.contains("seiko") -> "Seiko"
            hintLower.contains("longines") -> "Longines"
            else -> "Unverified Maker (Macro Hint)"
        }

        val caliberText =
            matchedCaliber?.let { "${it.caliberName} (${it.beatRateVph} vph, ${it.jewels}J)" }
                ?: if (userHint.isNotBlank()) {
                    "Parsed note: ${userHint.take(48)}"
                } else {
                    "Manual caliber verification needed"
                }

        val hallmarkText =
            matchedHallmark?.let { "${it.name} (${it.origin.label})" }
                ?: if (hintLower.contains("18k") || hintLower.contains("750")) {
                    "750 / 18K Assay Signature"
                } else {
                    "Check inner caseback punch under 10x loupe"
                }

        val purity = matchedHallmark?.karatLabel ?: "Verify 375 / 585 / 750 / 925 / 950 stamp"
        val serialHint = matchedCaliber?.era ?: "Cross-check serial in Hallmark & Serial tab"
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
            metalPurityEstimate = purity,
            serialRangeHint = serialHint,
            confidenceNote = note,
            sourceMode = "Offline Reference Analyzer",
        )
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
