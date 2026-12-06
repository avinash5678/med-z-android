package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.LabTest
import com.example.data.model.Medicine
import com.example.data.repository.AiRepository
import com.example.data.repository.DiscoveryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class DiscoveryTab {
    MEDICINES,
    LAB_TESTS
}

data class DiscoveryState(
    val activeTab: DiscoveryTab = DiscoveryTab.MEDICINES,
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val medicines: List<Medicine> = emptyList(),
    val labTests: List<LabTest> = emptyList(),
    val selectedMedicine: Medicine? = null,
    val selectedLabTest: LabTest? = null,
    val aiInsightText: String? = null,
    val isAiLoading: Boolean = false
)

class DiscoveryViewModel(
    private val discoveryRepository: DiscoveryRepository = DiscoveryRepository(),
    private val aiRepository: AiRepository = AiRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DiscoveryState(
            medicines = discoveryRepository.sampleMedicines,
            labTests = discoveryRepository.sampleLabTests
        )
    )
    val uiState: StateFlow<DiscoveryState> = _uiState.asStateFlow()

    fun setTab(tab: DiscoveryTab) {
        _uiState.value = _uiState.value.copy(
            activeTab = tab,
            selectedCategory = "All",
            searchQuery = ""
        )
        filterList()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        filterList()
    }

    fun onCategorySelect(category: String) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
        filterList()
    }

    fun selectMedicine(medicine: Medicine?) {
        _uiState.value = _uiState.value.copy(
            selectedMedicine = medicine,
            aiInsightText = null
        )
        if (medicine != null) {
            fetchAiMedicineInsight(medicine.name)
        }
    }

    fun selectLabTest(labTest: LabTest?) {
        _uiState.value = _uiState.value.copy(selectedLabTest = labTest)
    }

    private fun fetchAiMedicineInsight(medicineName: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isAiLoading = true)
            try {
                val insight = aiRepository.getMedicineInfo(medicineName)
                _uiState.value = _uiState.value.copy(
                    aiInsightText = insight,
                    isAiLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    aiInsightText = "Unable to fetch AI overview: ${e.localizedMessage}",
                    isAiLoading = false
                )
            }
        }
    }

    private fun filterList() {
        val query = _uiState.value.searchQuery.trim().lowercase()
        val category = _uiState.value.selectedCategory

        val filteredMeds = discoveryRepository.sampleMedicines.filter { med ->
            val matchesQuery = query.isEmpty() ||
                med.name.lowercase().contains(query) ||
                med.genericName.lowercase().contains(query) ||
                med.description.lowercase().contains(query)

            val matchesCategory = category == "All" || med.category == category

            matchesQuery && matchesCategory
        }

        val filteredLabs = discoveryRepository.sampleLabTests.filter { test ->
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
