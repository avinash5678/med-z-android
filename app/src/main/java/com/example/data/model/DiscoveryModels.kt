package com.example.data.model

data class Medicine(
    val id: String,
    val name: String,
    val genericName: String,
    val category: String,
    val form: String, // Tablet, Capsule, Syrup, Inhaler, Injection, Ointment
    val strength: String, // e.g. "500 mg", "10 mg"
    val manufacturer: String,
    val description: String,
    val uses: List<String>,
    val dosageInfo: String,
    val sideEffects: List<String>,
    val warnings: String,
    val prescriptionRequired: Boolean = true,
    val priceEstimate: String = "$$"
)

data class LabTest(
    val id: String,
    val testName: String,
    val category: String, // Blood Test, Radiology, Hormones, Urine, Cardiac
    val description: String,
    val sampleType: String, // Blood, Fasting Blood, Urine, Saliva, Imaging
    val fastingHours: Int = 0,
    val turnaroundTime: String, // e.g. "12-24 hours"
    val whyTaken: String,
    val normalRange: String,
    val priceEstimate: String = "$$"
)
