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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiRepository"

data class PrescriptionAnalysisResult(
    val doctorName: String,
    val diagnosis: String,
    val date: String,
    val medications: List<MedicationItem>,
    val generalAdvice: String,
    val followUp: String
)

class AiRepository {
    // Mandated low-latency model for rapid healthcare companion responses
    private val fastModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-lite",
            systemInstruction = content {
                text(
                    "You are Med Z, a knowledgeable, empathetic, and professional AI healthcare companion. " +
                    "Your role is to help users understand their health metrics, prescriptions, symptoms, and medical terms in plain language. " +
                    "Always emphasize that your guidance is informational and never replaces advice from a qualified doctor or emergency services. " +
                    "Be structured, concise, reassuring, and scientifically grounded."
                )
            }
        )
    }

    // Structured JSON model for Prescription Analysis
    private val prescriptionSchema = Schema.obj(
        properties = mapOf(
            "doctorName" to Schema.string(description = "Doctor's name or clinic identifier found on prescription"),
            "diagnosis" to Schema.string(description = "Diagnosis or condition described"),
            "date" to Schema.string(description = "Date on prescription or current date"),
            "medications" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Name of medicine"),
                        "dosage" to Schema.string(description = "Dosage e.g. 500mg, 1 tablet"),
                        "frequency" to Schema.string(description = "Frequency e.g. Once daily, Twice daily"),
                        "duration" to Schema.string(description = "Duration e.g. 5 days, 1 month"),
                        "timing" to Schema.string(description = "Before meal, After meal, Bedtime"),
                        "instructions" to Schema.string(description = "Important caveats or warnings")
                    )
                ),
                description = "List of prescribed medications"
            ),
            "generalAdvice" to Schema.string(description = "General dietary, lifestyle, or recovery precautions"),
            "followUp" to Schema.string(description = "Recommended follow up consultation timeline")
        )
    )

    private val structuredPrescriptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = prescriptionSchema
            },
            systemInstruction = content {
                text("You are an expert clinical prescription parser. Parse raw prescription text or images accurately into structured medical details.")
            }
        )
    }

    // 1. Streaming chat response for low-latency interactive conversations
    fun streamHealthAdvice(prompt: String): Flow<String> = flow {
        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            fastModel.generateContentStream(prompt).collect { chunk ->
                val chunkText = chunk.text.orEmpty()
                accumulated.append(chunkText)
                emit(accumulated.toString())
            }
        }
    }

    // 2. Multimodal prescription analysis with image bitmap
    suspend fun analyzePrescriptionImage(bitmap: Bitmap, additionalNotes: String = ""): PrescriptionAnalysisResult {
        return withTimeout(60_000L) {
            val response = structuredPrescriptionModel.generateContent(
                content {
                    image(bitmap)
                    text(
                        "Analyze this scanned prescription image. Extract the doctor name, date, diagnosis, " +
                        "all medications with dosages and schedules, and recovery advice. Additional user notes: $additionalNotes"
                    )
                }
            )

            val jsonString = response.text ?: throw IllegalStateException("Model returned empty text.")
            parsePrescriptionJson(jsonString)
        }
    }

    // 3. Text-based prescription analysis
    suspend fun analyzePrescriptionText(prescriptionText: String): PrescriptionAnalysisResult {
        return withTimeout(60_000L) {
            val response = structuredPrescriptionModel.generateContent(
                content {
                    text(
                        "Analyze this prescription content: \n$prescriptionText\n" +
                        "Extract doctor name, date, diagnosis, detailed medication items, and advice."
                    )
                }
            )

            val jsonString = response.text ?: throw IllegalStateException("Model returned empty text.")
            parsePrescriptionJson(jsonString)
        }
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

    private fun parsePrescriptionJson(jsonString: String): PrescriptionAnalysisResult {
        val json = JSONObject(jsonString)
        val doctorName = json.optString("doctorName", "Attending Physician")
        val diagnosis = json.optString("diagnosis", "Clinical Evaluation")
        val date = json.optString("date", "2026-11-07")
        val generalAdvice = json.optString("generalAdvice", "Follow physician instructions carefully.")
        val followUp = json.optString("followUp", "Consult if symptoms persist.")

        val medicationsList = mutableListOf<MedicationItem>()
        val medsArray = json.optJSONArray("medications")
        if (medsArray != null) {
            for (i in 0 until medsArray.length()) {
                val medObj = medsArray.getJSONObject(i)
                medicationsList.add(
                    MedicationItem(
                        name = medObj.optString("name", "Medication"),
                        dosage = medObj.optString("dosage", "As directed"),
                        frequency = medObj.optString("frequency", "Daily"),
                        duration = medObj.optString("duration", "Ongoing"),
                        timing = medObj.optString("timing", "After food"),
                        instructions = medObj.optString("instructions", "")
                    )
                )
            }
        }

        return PrescriptionAnalysisResult(
            doctorName = doctorName,
            diagnosis = diagnosis,
            date = date,
            medications = medicationsList,
            generalAdvice = generalAdvice,
            followUp = followUp
        )
    }
}
