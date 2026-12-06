package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class ProfileState(
    val userProfile: UserProfile? = null,
    val photoUrl: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null
)

class ProfileViewModel(
    private val userId: String,
    private val firestoreRepository: FirestoreRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private var observeJob: Job? = null

    private val _uiState = MutableStateFlow(
        ProfileState(
            photoUrl = authRepository.currentUser?.photoUrl?.toString(),
            isLoading = true
        )
    )
    val uiState: StateFlow<ProfileState> = _uiState.asStateFlow()

    init {
        observeProfile()
    }

    private fun observeProfile() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null,
                photoUrl = authRepository.currentUser?.photoUrl?.toString()
            )
            firestoreRepository.observeUserProfile(userId)
                .catch { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage ?: "Failed to load profile."
                    )
                }
                .collect { profile ->
                    _uiState.value = _uiState.value.copy(
                        userProfile = profile ?: UserProfile(
                            userId = userId,
                            fullName = authRepository.currentUser?.displayName ?: "Med Z Member",
                            email = authRepository.currentUser?.email
                        ),
                        isLoading = false
                    )
                }
        }
    }

    fun refresh() {
        observeProfile()
    }

    fun updateProfile(
        fullName: String,
        phone: String,
        age: Int?,
        gender: String,
        bloodGroup: String,
        allergies: String,
        emergencyContact: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, errorMessage = null)
            val updated = UserProfile(
                userId = userId,
                fullName = fullName.trim().ifBlank { authRepository.currentUser?.displayName ?: "Med Z Member" },
                email = authRepository.currentUser?.email,
                phoneNumber = phone.trim().ifBlank { null },
                age = age,
                gender = gender.trim().ifBlank { null },
                bloodGroup = bloodGroup.trim().ifBlank { null },
                allergies = allergies.trim().ifBlank { null },
                emergencyContact = emergencyContact.trim().ifBlank { null },
                createdAt = _uiState.value.userProfile?.createdAt
            )

            try {
                firestoreRepository.saveUserProfile(updated)
                _uiState.value = _uiState.value.copy(isSaving = false, saveSuccess = true)
                onSuccess()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = e.localizedMessage ?: "Failed to update profile."
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.value = _uiState.value.copy(errorMessage = null, saveSuccess = false)
    }

    fun signOut(onComplete: () -> Unit) {
        authRepository.signOut(viewModelScope, onComplete)
    }
}
