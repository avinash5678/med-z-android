package com.example.ui.viewmodel

import com.example.data.repository.aiErrorMessage

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CareCategory
import com.example.data.model.CareSortOption
import com.example.data.model.GroundingSourceLink
import com.example.data.model.LabTest
import com.example.data.model.Medicine
import com.example.data.model.NearbyCarePlace
import com.example.data.repository.AiRepository
import com.example.data.repository.DiscoveryRepository
import com.example.util.AppPreferences
import com.example.util.CareLocationHelper
import com.example.util.IndiaLocationValidator
import com.example.util.NearbyCareParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class DiscoveryTab(val label: String) {
    LABS("Labs"),
    DOCTORS("Doctors"),
    LAB_TESTS("Lab Tests"),
    MEDICINES("Medicines")
}

val IndianDoctorSpecialties = listOf(
    "General Physician",
    "Cardiologist",
    "Dermatologist",
    "Orthopedic",
    "Pediatrician",
    "Gynecologist",
    "ENT",
    "Dentist"
)

data class DiscoveryState(
    val activeTab: DiscoveryTab = DiscoveryTab.LABS,
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    // Indian catalog
    val medicines: List<Medicine> = emptyList(),
    val labTests: List<LabTest> = emptyList(),
    val selectedMedicine: Medicine? = null,
    val selectedLabTest: LabTest? = null,
    val aiInsightText: String? = null,
    val aiInsightError: String? = null,
    val isAiLoading: Boolean = false,
    // Location & Live Nearby Discovery
    val locationLabel: String? = null,
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val isLocationManual: Boolean = false,
    val isDetectingLocation: Boolean = false,
    val locationError: String? = null,
    val selectedSpecialty: String = IndianDoctorSpecialties.first(),
    val sortOption: CareSortOption = CareSortOption.TOP_RATED,
    val isLoadingNearby: Boolean = false,
    val nearbyError: String? = null,
    val nearbyLabs: List<NearbyCarePlace> = emptyList(),
    val nearbyDoctors: List<NearbyCarePlace> = emptyList(),
    val groundingSources: List<GroundingSourceLink> = emptyList(),
    val usedGoogleMapsGrounding: Boolean = false,
    val hasFetchedLabs: Boolean = false,
    val hasFetchedDoctors: Boolean = false,
    val bookingLabTests: List<String> = emptyList()
) {
    val hasAreaSelected: Boolean
        get() = !locationLabel.isNullOrBlank() || (locationLat != null && locationLng != null)

    val sortedLabs: List<NearbyCarePlace>
        get() = NearbyCareParser.sortPlaces(nearbyLabs, sortOption)

    val sortedDoctors: List<NearbyCarePlace>
        get() = NearbyCareParser.sortPlaces(nearbyDoctors, sortOption)
}

private const val TAG = "DiscoveryViewModel"

@OptIn(FlowPreview::class)
class DiscoveryViewModel(
    private val discoveryRepository: DiscoveryRepository = DiscoveryRepository(),
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    private var appPreferences: AppPreferences? = null
    private var locationHelper: CareLocationHelper? = null
    private var medicineInsightJob: Job? = null

    private val searchInputFlow = MutableStateFlow("")

    private val _uiState = MutableStateFlow(
        DiscoveryState(
            medicines = discoveryRepository.medicineGuide,
            labTests = discoveryRepository.labGuide
        )
    )
    val uiState: StateFlow<DiscoveryState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            searchInputFlow
                .debounce(150L)
                .distinctUntilChanged()
                .collect { debouncedQuery ->
                    filterList(debouncedQuery)
                }
        }
    }

    fun attachContext(context: Context, preferences: AppPreferences) {
        appPreferences = preferences
        locationHelper = CareLocationHelper(context)
        val saved = preferences.state.value
        val existingLabel = saved.careLocationLabel
        if (!existingLabel.isNullOrBlank() || (saved.careLocationLat != null && saved.careLocationLng != null)) {
            val changed = _uiState.value.locationLabel != existingLabel ||
                _uiState.value.locationLat != saved.careLocationLat ||
                _uiState.value.locationLng != saved.careLocationLng
            _uiState.value = _uiState.value.copy(
                locationLabel = existingLabel,
                locationLat = saved.careLocationLat,
                locationLng = saved.careLocationLng,
                isLocationManual = saved.careLocationIsManual
            )
            if (changed) {
                fetchActiveNearbyIfReady()
            }
        }
    }

    fun hasLocationPermission(): Boolean = locationHelper?.hasLocationPermission() == true

    fun detectCurrentLocation() {
        val helper = locationHelper ?: return
        if (_uiState.value.isDetectingLocation) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDetectingLocation = true, locationError = null)
            val area = helper.detectCurrentArea()
            if (area == null) {
                _uiState.value = _uiState.value.copy(
                    isDetectingLocation = false,
                    locationError = "Couldn't detect GPS location. Enter your Indian city, locality, or 6-digit PIN code."
                )
                return@launch
            }
            appPreferences?.setCareLocationDetected(area.displayLabel, area.latitude, area.longitude)
            _uiState.value = _uiState.value.copy(
                locationLabel = area.displayLabel,
                locationLat = area.latitude,
                locationLng = area.longitude,
                isLocationManual = false,
                isDetectingLocation = false,
                locationError = null,
                hasFetchedLabs = false,
                hasFetchedDoctors = false
            )
            fetchActiveNearbyIfReady(force = true)
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.value = _uiState.value.copy(
            isDetectingLocation = false,
            locationError = "Location permission denied. Enter your Indian city, locality, or 6-digit PIN code manually."
        )
    }

    fun setManualLocation(rawInput: String): Boolean {
        val normalized = IndiaLocationValidator.normalizeInput(rawInput)
        if (!IndiaLocationValidator.isValidLocationInput(normalized)) {
            _uiState.value = _uiState.value.copy(
                locationError = "Enter a valid Indian city/locality name or 6-digit PIN code."
            )
            return false
        }
        appPreferences?.setCareLocationManual(normalized)
        _uiState.value = _uiState.value.copy(
            locationLabel = normalized,
            locationLat = null,
            locationLng = null,
            isLocationManual = true,
            locationError = null,
            hasFetchedLabs = false,
            hasFetchedDoctors = false
        )
        fetchActiveNearbyIfReady(force = true)
        return true
    }

    fun setTab(tab: DiscoveryTab) {
        searchInputFlow.value = ""
        _uiState.value = _uiState.value.copy(
            activeTab = tab,
            selectedCategory = "All",
            searchQuery = "",
            nearbyError = null
        )
        filterList("")
        if (tab == DiscoveryTab.LABS || tab == DiscoveryTab.DOCTORS) {
            fetchActiveNearbyIfReady()
        }
    }

    fun openLabsForTests(testNames: List<String>) {
        val clean = testNames.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        _uiState.value = _uiState.value.copy(
            activeTab = DiscoveryTab.LABS,
            bookingLabTests = clean,
            selectedCategory = "All",
            searchQuery = "",
            nearbyError = null
        )
        fetchActiveNearbyIfReady()
    }

    fun clearBookingLabTests() {
        _uiState.value = _uiState.value.copy(bookingLabTests = emptyList())
    }

    fun selectSpecialty(specialty: String) {
        if (_uiState.value.selectedSpecialty == specialty && _uiState.value.hasFetchedDoctors) return
        _uiState.value = _uiState.value.copy(
            selectedSpecialty = specialty,
            hasFetchedDoctors = false,
            nearbyError = null
        )
        if (_uiState.value.hasAreaSelected) {
            fetchNearby(CareCategory.DOCTORS)
        }
    }

    fun selectSortOption(option: CareSortOption) {
        _uiState.value = _uiState.value.copy(sortOption = option)
    }

    fun retryNearbyLookup() {
        val cat = when (_uiState.value.activeTab) {
            DiscoveryTab.LABS -> CareCategory.LABS
            DiscoveryTab.DOCTORS -> CareCategory.DOCTORS
            else -> return
        }
        fetchNearby(cat)
    }

    fun fetchActiveNearbyIfReady(force: Boolean = false) {
        val state = _uiState.value
        if (!state.hasAreaSelected) return
        when (state.activeTab) {
            DiscoveryTab.LABS -> if (force || !state.hasFetchedLabs) fetchNearby(CareCategory.LABS)
            DiscoveryTab.DOCTORS -> if (force || !state.hasFetchedDoctors) fetchNearby(CareCategory.DOCTORS)
            else -> Unit
        }
    }

    private var nearbyJob: kotlinx.coroutines.Job? = null

    private fun fetchNearby(category: CareCategory) {
        val state = _uiState.value
        if (!state.hasAreaSelected) return
        val area = state.locationLabel.orEmpty()
        val lat = state.locationLat
        val lng = state.locationLng
        val spec = if (category == CareCategory.DOCTORS) state.selectedSpecialty else null

        nearbyJob?.cancel()
        nearbyJob = viewModelScope.launch {
            _uiState.value = state.copy(isLoadingNearby = true, nearbyError = null,
                nearbyLabs = if (category == CareCategory.LABS) emptyList() else state.nearbyLabs,
                nearbyDoctors = if (category == CareCategory.DOCTORS) emptyList() else state.nearbyDoctors)
            try {
                val result = aiRepository.findNearbyCare(
                    category = category,
                    areaQuery = area,
                    latitude = lat,
                    longitude = lng,
                    specialty = spec
                )
                _uiState.value = if (category == CareCategory.LABS) {
                    _uiState.value.copy(
                        isLoadingNearby = false,
                        nearbyLabs = result.places,
                        groundingSources = result.groundingSources,
                        usedGoogleMapsGrounding = result.usedGoogleMapsGrounding,
                        hasFetchedLabs = true,
                        nearbyError = if (result.places.isEmpty()) {
                            "No verified labs found for this area yet. Try a nearby city or 6-digit PIN code."
                        } else null
                    )
                } else {
                    _uiState.value.copy(
                        isLoadingNearby = false,
                        nearbyDoctors = result.places,
                        groundingSources = result.groundingSources,
                        usedGoogleMapsGrounding = result.usedGoogleMapsGrounding,
                        hasFetchedDoctors = true,
                        nearbyError = if (result.places.isEmpty()) {
                            "No verified $spec listings found for this area yet. Try a different specialty or city."
                        } else null
                    )
                }
            } catch (_: TimeoutCancellationException) {
                _uiState.value = _uiState.value.copy(isLoadingNearby = false, nearbyError = "Search timed out. Retry when connected.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.aiErrorMessage("Couldn't load nearby listings. Check your internet connection and retry.")
                _uiState.value = _uiState.value.copy(
                    isLoadingNearby = false,
                    nearbyError = msg
                )
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        searchInputFlow.value = query
        if (query.isEmpty()) {
            filterList("")
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
        filterList(_uiState.value.searchQuery)
    }

    fun selectMedicine(medicine: Medicine?) {
        medicineInsightJob?.cancel()
        medicineInsightJob = null
        _uiState.value = _uiState.value.copy(
            selectedMedicine = medicine,
            aiInsightText = null,
            aiInsightError = null,
            isAiLoading = false
        )
        if (medicine != null) {
            fetchAiMedicineInsight(medicine.name)
        }
    }

    fun retryAiMedicineInsight() {
        val med = _uiState.value.selectedMedicine ?: return
        fetchAiMedicineInsight(med.name)
    }

    fun selectLabTest(labTest: LabTest?) {
        _uiState.value = _uiState.value.copy(selectedLabTest = labTest)
    }

    private fun fetchAiMedicineInsight(medicineName: String) {
        medicineInsightJob?.cancel()
        medicineInsightJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAiLoading = true, aiInsightError = null)
            try {
                val insight = aiRepository.getMedicineInfo(medicineName)
                if (_uiState.value.selectedMedicine?.name == medicineName) {
                    _uiState.value = _uiState.value.copy(
                        aiInsightText = insight,
                        aiInsightError = null,
                        isAiLoading = false
                    )
                }
            } catch (_: TimeoutCancellationException) {
                if (_uiState.value.selectedMedicine?.name == medicineName) {
                    _uiState.value = _uiState.value.copy(
                        aiInsightError = "Request timed out. Tap Retry to load the overview.",
                        isAiLoading = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value.selectedMedicine?.name == medicineName) {
                    _uiState.value = _uiState.value.copy(
                        aiInsightError = e.aiErrorMessage("Unable to load AI overview. Check your connection and retry."),
                        isAiLoading = false
                    )
                }
            }
        }
    }

    private fun filterList(queryInput: String = _uiState.value.searchQuery) {
        val query = queryInput.trim().lowercase()
        val category = _uiState.value.selectedCategory

        val filteredMeds = discoveryRepository.medicineGuide.filter { med ->
            val matchesQuery = query.isEmpty() ||
                med.name.lowercase().contains(query) ||
                med.genericName.lowercase().contains(query) ||
                med.description.lowercase().contains(query)
            val matchesCategory = category == "All" || med.category == category
            matchesQuery && matchesCategory
        }

        val filteredLabs = discoveryRepository.labGuide.filter { test ->
            val matchesQuery = query.isEmpty() ||
                test.testName.lowercase().contains(query) ||
                test.description.lowercase().contains(query)
            val matchesCategory = category == "All" || test.category == category
            matchesQuery && matchesCategory
        }

        _uiState.value = _uiState.value.copy(
            medicines = filteredMeds,
            labTests = filteredLabs
        )
    }
}
