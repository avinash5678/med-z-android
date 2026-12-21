package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.MedicationItem
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import com.example.data.model.CareCategory
import com.example.data.model.GroundingSourceLink
import com.example.data.model.NearbyCareSearchResult
import com.example.data.model.RecommendedLabTest
import com.example.util.NearbyCareParser
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.LatLng
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.ToolConfig
import com.google.firebase.ai.type.retrievalConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiRepository"

data class PrescriptionAnalysisResult(
    val doctorName: String,
    val diagnosis: String,
    val date: String,
    val medications: List<MedicationItem>,
    val recommendedLabTests: List<RecommendedLabTest> = emptyList(),
    val generalAdvice: String,
    val followUp: String
)

object PrescriptionJsonParser {
    fun parse(jsonString: String): PrescriptionAnalysisResult {
        val json = JSONObject(jsonString)
        val doctorName = json.optString("doctorName")
        val diagnosis = json.optString("diagnosis")
        val date = json.optString("date", "")
        val generalAdvice = json.optString("generalAdvice", "")
        val followUp = json.optString("followUp", "")

        val medicationsList = mutableListOf<MedicationItem>()
        val medsArray = json.optJSONArray("medicines") ?: json.optJSONArray("medications")
        if (medsArray != null) {
            for (i in 0 until medsArray.length()) {
                val medObj = medsArray.optJSONObject(i) ?: continue
                val name = medObj.optString("name", "").trim()
                if (name.isBlank()) continue
                medicationsList.add(
                    MedicationItem(
                        name = name,
                        strength = medObj.optString("strength", "").trim(),
                        dosage = medObj.optString("dosage").trim(),
                        frequency = medObj.optString("frequency").trim(),
                        duration = medObj.optString("duration", "").trim(),
                        timing = medObj.optString("timing", "").trim(),
                        instructions = medObj.optString("instructions", "").trim()
                    )
                )
            }
        }

        val labTestsList = mutableListOf<RecommendedLabTest>()
        val labsArray = json.optJSONArray("recommendedLabTests")
        if (labsArray != null) {
            for (i in 0 until labsArray.length()) {
                val labObj = labsArray.optJSONObject(i) ?: continue
                val testName = labObj.optString("testName", "").trim()
                if (testName.isBlank()) continue
                labTestsList.add(
                    RecommendedLabTest(
                        testName = testName,
                        notes = labObj.optString("notes", "").trim()
                    )
                )
            }
        }

        return PrescriptionAnalysisResult(
            doctorName = doctorName,
            diagnosis = diagnosis,
            date = date,
            medications = medicationsList,
            recommendedLabTests = labTestsList,
            generalAdvice = generalAdvice,
            followUp = followUp
        )
    }
}

fun Exception.aiErrorMessage(fallback: String): String {
    val detail = message.orEmpty().lowercase()
    return if (listOf("api key", "api_key", "permission_denied", "not configured", "not enabled").any { it in detail }) {
        "AI is unavailable. Check the Firebase AI configuration and API access."
    } else fallback
}

class AiRepository {
    private fun buildChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are Med Z, a knowledgeable, empathetic, and professional AI healthcare companion. " +
                    "Your role is to help users understand their health metrics, prescriptions, symptoms, and medical terms in plain language. " +
                    "Always emphasize that your guidance is informational and never replaces advice from a qualified doctor or emergency services. " +
                    "Be structured, concise, reassuring, and scientifically grounded."
                )
            }
        )

    private val fastModel by lazy {
        buildChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        buildChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    // Structured JSON schema for Prescription Analysis (Medicines + Recommended Lab Tests)
    private val prescriptionSchema = Schema.obj(
        properties = mapOf(
            "doctorName" to Schema.string(description = "Doctor's name or clinic identifier found on prescription"),
            "diagnosis" to Schema.string(description = "Diagnosis or condition described"),
            "date" to Schema.string(description = "Date on prescription in YYYY-MM-DD or text written on slip"),
            "medicines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Brand or generic name of medicine (e.g., Dolo, Augmentin)"),
                        "strength" to Schema.string(description = "Strength written on slip (e.g., 650mg, 625 Duo, 10mg), empty if unspecified"),
                        "dosage" to Schema.string(description = "Dose per intake (e.g., 1 tablet, 5 ml)"),
                        "frequency" to Schema.string(description = "Frequency (e.g., Once daily, Twice daily, 1-0-1)"),
                        "duration" to Schema.string(description = "Duration (e.g., 5 days, 1 month)"),
                        "timing" to Schema.string(description = "Before food, After food, Bedtime"),
                        "instructions" to Schema.string(description = "Important caveats or warnings")
                    ),
                    optionalProperties = listOf("strength", "timing", "instructions")
                ),
                description = "List of prescribed medications"
            ),
            "recommendedLabTests" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "testName" to Schema.string(description = "Name of diagnostic or blood test (e.g., CBC, HbA1c, Lipid Profile, Thyroid Profile, Vitamin D)"),
                        "notes" to Schema.string(description = "Preparation note if written (e.g., Fasting required, Morning sample)")
                    ),
                    optionalProperties = listOf("notes")
                ),
                description = "Diagnostic or pathology lab tests advised on the prescription; empty array if none written"
            ),
            "generalAdvice" to Schema.string(description = "General dietary, lifestyle, or recovery precautions"),
            "followUp" to Schema.string(description = "Recommended follow up consultation timeline")
        ),
        optionalProperties = listOf("diagnosis", "date", "generalAdvice", "followUp")
    )

    private fun buildPrescriptionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = prescriptionSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are an expert Indian clinical prescription parser. Extract two distinct structured lists strictly from the provided prescription: " +
                        "1) medicines (with exact brand/salt name, strength, dosage, frequency, duration, timing, instructions) and " +
                        "2) recommendedLabTests (any blood/pathology/imaging tests advised such as CBC, HbA1c, Lipid Profile, LFT, KFT, Thyroid Profile, Vitamin D, plus prep notes like Fasting required if written). " +
                        "Do NOT invent medicines or tests that are not written on the prescription."
                )
            }
        )

    private val primaryPrescriptionModel by lazy {
        buildPrescriptionModel(modelName = "gemini-3.8-flash", level = ThinkingLevel.LOW)
    }

    private val fallbackPrescriptionModel by lazy {
        buildPrescriptionModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientChatError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "resource exhausted", "quota", "rate limit", "too many requests")
                    .any { it in msg }
        }
        return false
    }

    // 1. Streaming chat response with split-timeout failover (25s primary -> 35s fallback)
    fun streamHealthAdvice(prompt: String): Flow<String> = flow {
        val accumulated = StringBuilder()
        var succeededPrimary = false
        try {
            withTimeout(25_000L) {
                fastModel.generateContentStream(prompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
            succeededPrimary = true
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary chat model timed out; failing over to flash-lite")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientChatError(e)) throw e
            Log.w(TAG, "Primary chat model hit transient error; failing over to flash-lite")
        }

        if (!succeededPrimary) {
            accumulated.clear()
            withTimeout(35_000L) {
                fallbackChatModel.generateContentStream(prompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
        }
    }

    private suspend fun runPrescriptionExtraction(inputContent: com.google.firebase.ai.type.Content): PrescriptionAnalysisResult {
        val jsonString = try {
            withTimeout(25_000L) {
                val buf = StringBuilder()
                primaryPrescriptionModel.generateContentStream(inputContent).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Rx model timed out; failing over to flash-lite")
            withTimeout(35_000L) {
                val buf = StringBuilder()
                fallbackPrescriptionModel.generateContentStream(inputContent).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientChatError(e)) throw e
            Log.w(TAG, "Primary Rx model hit transient error; failing over to flash-lite")
            withTimeout(35_000L) {
                val buf = StringBuilder()
                fallbackPrescriptionModel.generateContentStream(inputContent).collect { chunk ->
                    buf.append(chunk.text.orEmpty())
                }
                buf.toString()
            }
        }

        if (jsonString.isBlank()) throw IllegalStateException("Model returned empty response.")
        return PrescriptionJsonParser.parse(jsonString)
    }

    // 2. Multimodal prescription analysis (single image or multi-page PDF bitmaps)
    suspend fun analyzePrescriptionImage(bitmap: Bitmap, additionalNotes: String = ""): PrescriptionAnalysisResult {
        return analyzePrescriptionImages(listOf(bitmap), additionalNotes)
    }

    suspend fun analyzePrescriptionImages(bitmaps: List<Bitmap>, additionalNotes: String = ""): PrescriptionAnalysisResult {
        val promptContent = content {
            bitmaps.take(4).forEach { image(it) }
            text(
                "Analyze this scanned prescription carefully. Extract doctor name, date, diagnosis, " +
                    "ALL prescribed medicines (separated into name, strength, dosage, frequency, duration, timing, instructions), " +
                    "AND ALL recommended lab/diagnostic tests (with any prep notes like fasting required). " +
                    "Leave recommendedLabTests empty if no tests are advised. Additional user notes: $additionalNotes"
            )
        }
        return runPrescriptionExtraction(promptContent)
    }

    // 3. Text-based prescription analysis
    suspend fun analyzePrescriptionText(prescriptionText: String): PrescriptionAnalysisResult {
        val promptContent = content {
            text(
                "Analyze this prescription content:\n$prescriptionText\n" +
                    "Extract doctor name, date, diagnosis, detailed medicines list (with strength, dosage, frequency, duration), " +
                    "and any recommended lab tests (with prep notes like fasting required)."
            )
        }
        return runPrescriptionExtraction(promptContent)
    }

    // 4. Medicine Q&A / interaction check
    suspend fun getMedicineInfo(medicineName: String): String {
        return withTimeout(60_000L) {
            val response = fastModel.generateContent(
                "Provide a comprehensive summary of the medication '$medicineName', including: " +
                "1. Primary therapeutic uses\n" +
                "2. Standard adult dosage form & precautions\n" +
                "3. Common and serious side effects\n" +
                "4. Important drug-drug or food interactions\n" +
                "Keep formatting clean with bullet points and bold headers."
            )
            response.text ?: "No details available for $medicineName."
        }
    }

    // 5. Live grounded discovery of real Indian labs & doctors (Google Maps -> Google Search fallback)
    suspend fun findNearbyCare(
        category: CareCategory,
        areaQuery: String,
        latitude: Double? = null,
        longitude: Double? = null,
        specialty: String? = null
    ): NearbyCareSearchResult {
        val cleanArea = areaQuery.trim()
        val hasCoords = latitude != null && longitude != null
        val prompt = buildNearbyCarePrompt(category, cleanArea, specialty, hasCoords)

        // Attempt 1: Google Maps grounding with LatLng retrievalConfig when coordinates exist
        if (hasCoords) {
            try {
                return executeGroundedCareSearch(
                    prompt = prompt,
                    category = category,
                    specialty = specialty,
                    tools = listOf(Tool.googleMaps()),
                    toolConfig = ToolConfig(
                        functionCallingConfig = null,
                        retrievalConfig = retrievalConfig {
                            latLng = LatLng(latitude!!, longitude!!)
                            languageCode = "en-IN"
                        }
                    ),
                    usedMapsGrounding = true
                )
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Google Maps grounding timed out; falling back to Google Search")
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                if ("app check" in msg || "403" in msg) throw e
                Log.w(TAG, "Google Maps grounding unavailable (${e.javaClass.simpleName}); falling back to Google Search")
            }
        }

        // Attempt 2: Google Search grounding with city / locality / PIN code
        return executeGroundedCareSearch(
            prompt = prompt,
            category = category,
            specialty = specialty,
            tools = listOf(Tool.googleSearch()),
            toolConfig = null,
            usedMapsGrounding = false
        )
    }

    private suspend fun executeGroundedCareSearch(
        prompt: String,
        category: CareCategory,
        specialty: String?,
        tools: List<Tool>,
        toolConfig: ToolConfig?,
        usedMapsGrounding: Boolean
    ): NearbyCareSearchResult {
        val primary = buildGroundedModel("gemini-4-hydrogen", ThinkingLevel.LOW, tools, toolConfig)
        val fallback = buildGroundedModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, tools, toolConfig)

        val response = try {
            withTimeout(25_000L) { primary.generateContent(prompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary grounded model timed out; trying fallback")
            withTimeout(35_000L) { fallback.generateContent(prompt) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isTransient = e is RequestTimeoutException || e is QuotaExceededException ||
                (e is ServerException && !e.message.orEmpty().contains("app check", true) &&
                    !Regex("\\b(?:400|401|403)\\b").containsMatchIn(e.message.orEmpty()))
            if (!isTransient) throw e
            Log.w(TAG, "Primary grounded model hit transient error; trying fallback")
            withTimeout(35_000L) { fallback.generateContent(prompt) }
        }

        val groundingMetadata = response.candidates.firstOrNull()?.groundingMetadata
        val sources = groundingMetadata?.groundingChunks.orEmpty().mapNotNull { chunk ->
            val maps = chunk.maps
            val web = chunk.web
            when {
                maps != null && !maps.title.isNullOrBlank() && !maps.uri.isNullOrBlank() ->
                    GroundingSourceLink(title = maps.title!!, uri = maps.uri!!)
                web != null && !web.title.isNullOrBlank() && !web.uri.isNullOrBlank() ->
                    GroundingSourceLink(title = web.title!!, uri = web.uri!!)
                else -> null
            }
        }.distinctBy { it.uri }

        val places = NearbyCareParser.parsePlaces(
            rawText = response.text.orEmpty(),
            category = category,
            specialtyFilter = specialty,
            groundingSources = sources,
            usedMapsGrounding = usedMapsGrounding
        )
        return NearbyCareSearchResult(
            places = places,
            groundingSources = sources,
            usedGoogleMapsGrounding = usedMapsGrounding
        )
    }

    private fun buildGroundedModel(
        modelName: String,
        level: ThinkingLevel,
        tools: List<Tool>,
        toolConfig: ToolConfig?
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = tools,
        toolConfig = toolConfig
    )

    private fun buildNearbyCarePrompt(
        category: CareCategory,
        areaQuery: String,
        specialty: String?,
        hasCoords: Boolean
    ): String {
        val locationDesc = when {
            areaQuery.isNotBlank() && hasCoords -> "near $areaQuery, India (around the provided GPS coordinates)"
            areaQuery.isNotBlank() -> "in or near $areaQuery, India"
            else -> "near the provided GPS coordinates in India"
        }
        val targetDesc = if (category == CareCategory.LABS) {
            "top-rated real diagnostic and pathology labs (prioritize NABL-accredited labs if verified, and note home sample collection only if explicitly listed)"
        } else {
            val spec = specialty?.takeIf { it.isNotBlank() } ?: "General Physician"
            "top-rated real $spec doctors, clinics, or hospitals"
        }
        return """
            Find up to 8 real, verified, highly rated $targetDesc $locationDesc.
            STRICT ACCURACY RULES:
            - Only include REAL places verified by the grounding tool.
            - NEVER invent, guess, or fabricate doctor names, clinic names, addresses, ratings, review counts, hours, NABL status, or phone numbers.
            - Omit any field (use null) if it is not verified by the tool results.
            - Do NOT include phone numbers or USD prices.
            - Return ONLY a valid JSON object matching this exact structure (no extra commentary):
            {
              "places": [
                {
                  "name": "Verified Name",
                  "specialty": "Category or Specialty",
                  "rating": 4.6,
                  "reviewCount": 120,
                  "address": "Area or street address",
                  "openStatus": "Open now" or null,
                  "hours": "Opening hours string" or null,
                  "nablAccredited": true or null,
                  "homeCollection": true or null,
                  "distanceKm": 1.8 or null,
                  "mapsUrl": "https://maps.google.com/..." or null
                }
              ]
            }
        """.trimIndent()
    }

    // 6. AI Lab Report Biomarker Extractor (strictly from uploaded lab report photo)
    private val labReportSchema = Schema.obj(
        properties = mapOf(
            "reportTitle" to Schema.string(description = "Panel or report title (e.g., Complete Blood Count, HbA1c, Lipid Profile)"),
            "labName" to Schema.string(description = "Diagnostic lab or hospital name written on report, empty if missing"),
            "reportDate" to Schema.string(description = "Report date formatted as YYYY-MM-DD if visible, empty if unclear"),
            "biomarkersSummary" to Schema.string(
                description = "Comma or newline-separated extracted biomarkers formatted strictly as 'Name: value unit', e.g. 'HbA1c: 5.9 %, Hemoglobin: 13.4 g/dL, TSH: 2.3 mIU/L'. Only include values explicitly printed on the report."
            ),
            "clinicalNotes" to Schema.string(description = "Concise factual summary of key flagged results or notes printed on report")
        ),
        optionalProperties = listOf("labName", "reportDate", "clinicalNotes")
    )

    private fun buildLabReportModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = labReportSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are an accurate clinical lab report OCR parser. Extract ONLY lab test names, numeric values, units, report date, and lab name visibly printed on the report. " +
                        "Never fabricate or guess missing values. Format biomarkers cleanly as 'Biomarker: value unit' so longitudinal trends can track them."
                )
            }
        )

    suspend fun extractLabReportFromImage(bitmap: Bitmap): LabReportAnalysisResult {
        val primary = buildLabReportModel("gemini-3.8-flash", ThinkingLevel.LOW)
        val fallback = buildLabReportModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
        val inputContent = content {
            image(bitmap)
            text(
                "Extract the lab report title, diagnostic lab name, report date (YYYY-MM-DD), " +
                    "and all printed numeric biomarkers (e.g. HbA1c, Hemoglobin, Vitamin D, TSH, Cholesterol, LDL, Fasting Glucose, Creatinine) with their exact values and units."
            )
        }
        val rawJson = try {
            withTimeout(25_000L) { primary.generateContent(inputContent).text.orEmpty() }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(35_000L) { fallback.generateContent(inputContent).text.orEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientChatError(e)) throw e
            withTimeout(35_000L) { fallback.generateContent(inputContent).text.orEmpty() }
        }
        if (rawJson.isBlank()) throw IllegalStateException("Could not read lab report text.")
        return LabReportJsonParser.parse(rawJson)
    }

}

data class LabReportAnalysisResult(
    val reportTitle: String,
    val labName: String,
    val reportDate: String,
    val biomarkersSummary: String,
    val clinicalNotes: String
)

object LabReportJsonParser {
    fun parse(jsonString: String): LabReportAnalysisResult {
        val json = JSONObject(jsonString)
        return LabReportAnalysisResult(
            reportTitle = json.optString("reportTitle").trim(),
            labName = json.optString("labName", "").trim(),
            reportDate = json.optString("reportDate", "").trim(),
            biomarkersSummary = json.optString("biomarkersSummary", "").trim(),
            clinicalNotes = json.optString("clinicalNotes", "").trim()
        )
    }
}
