package com.example.ui.viewmodel

import android.app.Activity
import com.google.firebase.auth.AuthCredential
import com.example.util.FamilyProfileManager
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.HealthDataRepository
import com.example.data.repository.HealthStore
import com.example.data.repository.SharedHealthState
import com.example.util.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiControls(
    val isSaving: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val saveSuccess: Boolean = false,
    val actionError: String? = null
)

class ProfileViewModel(
    private val userId: String,
    private val firestoreRepository: HealthDataRepository,
    private val authRepository: AuthRepository,
    private val healthStore: HealthStore,
    private val accountPreferences: AppPreferences,
    private val familyProfileManager: FamilyProfileManager
) : ViewModel() {

    val sharedState: StateFlow<SharedHealthState> = healthStore.state

    private val _controls = MutableStateFlow(ProfileUiControls())
    val controls: StateFlow<ProfileUiControls> = _controls.asStateFlow()

    fun refresh() {
        healthStore.refresh()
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
            _controls.value = _controls.value.copy(isSaving = true, actionError = null)
            val existing = sharedState.value.userProfile
            if (fullName.isBlank()) {
                _controls.value = _controls.value.copy(isSaving = false, actionError = "Enter a name to save this profile.")
                return@launch
            }
            val updated = UserProfile(
                userId = userId,
                fullName = fullName.trim(),
                email = if (firestoreRepository is com.example.data.repository.LocalFamilyDataRepository) null else sharedState.value.authEmail,
                phoneNumber = phone.trim().ifBlank { null },
                age = age,
                gender = gender.trim().ifBlank { null },
                bloodGroup = bloodGroup.trim().ifBlank { null },
                allergies = allergies.trim().ifBlank { null },
                emergencyContact = emergencyContact.trim().ifBlank { null },
                createdAt = existing?.createdAt
            )

            try {
                firestoreRepository.saveUserProfile(updated)
                _controls.value = _controls.value.copy(isSaving = false, saveSuccess = true)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.value = _controls.value.copy(
                    isSaving = false,
                    actionError = e.localizedMessage ?: "Failed to update profile."
                )
            }
        }
    }

    fun buildExportJson(): String = sharedState.value.toExportJson()

    val deletionEmail: String?
        get() = authRepository.currentUser?.takeIf { user ->
            user.uid == userId && user.providerData.none { it.providerId == "google.com" }
        }?.email

    suspend fun deleteAccountAndAllData(activity: Activity, emailCredential: AuthCredential?, onComplete: () -> Unit) {
        if (_controls.value.isDeletingAccount || familyProfileManager.state.value.isViewingDependent) return
        _controls.value = _controls.value.copy(isDeletingAccount = true, actionError = null)
        var deletionStarted = false
        try {
            val user = authRepository.reauthenticate(activity, userId, emailCredential)
            withContext(NonCancellable) {
                check(firestoreRepository is FirestoreRepository) { "Switch to Self first." }
                deletionStarted = true
                firestoreRepository.deleteAllUserData()
                user.delete().await()
                familyProfileManager.clearAllFamilyData()
                accountPreferences.clearAllLocalData()
                _controls.value = _controls.value.copy(isDeletingAccount = false)
                onComplete()
            }
        } catch (e: CancellationException) {
            _controls.value = _controls.value.copy(isDeletingAccount = false)
            throw e
        } catch (e: Exception) {
            if (emailCredential != null && !deletionStarted) {
                _controls.value = _controls.value.copy(isDeletingAccount = false)
                throw e
            }
            _controls.value = _controls.value.copy(
                isDeletingAccount = false,
                actionError = if (deletionStarted) {
                    "Deletion was interrupted. Some records may already be gone. Reconnect and retry account deletion."
                } else {
                    "Account verification did not finish. No data was deleted. Use the same sign-in method."
                }
            )
        }
    }

    fun clearStatus() {
        _controls.value = _controls.value.copy(actionError = null, saveSuccess = false)
    }

    fun signOut(onComplete: () -> Unit) {
        authRepository.signOut(viewModelScope, onComplete)
    }
}
