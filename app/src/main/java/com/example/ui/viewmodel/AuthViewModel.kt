package com.example.ui.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data class Authenticated(val user: FirebaseUser) : AuthUiState
    data class Unauthenticated(val errorMessage: String? = null) : AuthUiState
}

class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val currentUserFlow: StateFlow<FirebaseUser?> = authRepository.observeAuthState()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = authRepository.currentUser
        )

    init {
        val user = authRepository.currentUser
        _uiState.value = if (user == null) AuthUiState.Unauthenticated() else AuthUiState.Authenticated(user)
    }

    fun signInWithGoogle(activity: Activity) {
        _uiState.value = AuthUiState.Loading
        authRepository.signInWithGoogle(
            activity = activity,
            scope = viewModelScope,
            onSuccess = {
                val user = authRepository.currentUser
                if (user != null) {
                    _uiState.value = AuthUiState.Authenticated(user)
                } else {
                    _uiState.value = AuthUiState.Unauthenticated("Authenticated user record is unavailable.")
                }
            },
            onError = { errorMsg ->
                _uiState.value = AuthUiState.Unauthenticated(errorMsg)
            },
            onCancelled = {
                _uiState.value = AuthUiState.Unauthenticated(null)
            }
        )
    }

    fun signOut(onComplete: () -> Unit = {}) {
        _uiState.value = AuthUiState.Loading
        authRepository.signOut(viewModelScope) {
            _uiState.value = AuthUiState.Unauthenticated()
            onComplete()
        }
    }
}
