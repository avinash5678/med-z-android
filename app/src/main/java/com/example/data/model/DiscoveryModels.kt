package com.example.data.model

data class Medicine(
    val id: String,
    val name: String,
    val genericName: String,
    val category: String,
    val form: String,
    val strength: String,
    val manufacturer: String,
    val description: String,
    val uses: List<String>,
    val dosageInfo: String,
    val sideEffects: List<String>,
    val warnings: String,
    val prescriptionRequired: Boolean,
    val priceEstimate: String
)

data class LabTest(
    val id: String,
    val testName: String,
    val category: String,
    val description: String,
    val sampleType: String,
    val fastingHours: Int,
    val turnaroundTime: String,
    val whyTaken: String,
    val normalRange: String,
    val priceEstimate: String
)

enum class CareCategory {
    LABS,
    DOCTORS
}

enum class CareSortOption(val label: String) {
    TOP_RATED("Top Rated"),
    NEAREST("Nearest")
}

data class GroundingSourceLink(
    val title: String,
    val uri: String
)

data class NearbyCarePlace(
    val id: String,
    val name: String,
    val categoryOrSpecialty: String,
    val rating: Double? = null,
    val reviewCount: Int? = null,
    val address: String? = null,
    val openStatus: String? = null,
    val hours: String? = null,
    val isNablAccredited: Boolean? = null,
    val homeCollectionAvailable: Boolean? = null,
    val mapsUri: String? = null,
    val distanceKm: Double? = null,
    val sourceLabel: String = "Public listing"
)

data class NearbyCareSearchResult(
    val places: List<NearbyCarePlace>,
    val groundingSources: List<GroundingSourceLink> = emptyList(),
    val usedGoogleMapsGrounding: Boolean = false
)
