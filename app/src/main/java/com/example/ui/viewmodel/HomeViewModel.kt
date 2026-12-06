package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.repository.HealthStore
import com.example.data.repository.SharedHealthState
import kotlinx.coroutines.flow.StateFlow

class HomeViewModel(
    private val healthStore: HealthStore
) : ViewModel() {

    val uiState: StateFlow<SharedHealthState> = healthStore.state

    fun refresh() {
        healthStore.refresh()
    }
}
