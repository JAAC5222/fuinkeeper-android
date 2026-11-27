package com.example.finance.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.remote.GroupPublicDto
import com.example.finance.data.sync.SyncManager
import com.example.finance.domain.repository.AuthRepository
import com.example.finance.domain.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val groups: List<GroupPublicDto> = emptyList(),
    val selectedGroupId: String? = null,
    val isLoggedIn: Boolean = false
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val appPreferences: AppPreferences,
    private val syncManager: SyncManager,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val token = appPreferences.jwtToken.first()
            val selectedGroup = appPreferences.selectedGroupId.first()
            _uiState.update { it.copy(isLoggedIn = !token.isNullOrBlank(), selectedGroupId = selectedGroup) }
            if (!token.isNullOrBlank()) {
                loadGroups()
            }
        }
    }

    fun onGroupSelected(groupId: String) {
        _uiState.update { it.copy(selectedGroupId = groupId) }
    }

    fun onSignInStarted() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }

    fun onSignInCancelled() {
        _uiState.update { it.copy(isLoading = false) }
    }

    fun onSignInFailed() {
        _uiState.update { it.copy(isLoading = false, errorMessage = "GOOGLE_ERROR") }
    }

    fun loginWithGoogle(idToken: String) {
        viewModelScope.launch {
            try {
                authRepository.loginWithGoogle(idToken)
                _uiState.update { it.copy(isLoggedIn = true) }
                loadGroups()
            } catch (_: IOException) {
                _uiState.update { it.copy(errorMessage = "NETWORK_ERROR") }
            } catch (e: HttpException) {
                val error = when (e.code()) {
                    401 -> "INVALID_CREDENTIALS"
                    403 -> "NOT_ALLOWED"
                    else -> "SERVER_ERROR"
                }
                _uiState.update { it.copy(errorMessage = error) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(errorMessage = "SERVER_ERROR") }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun continueToApp(onReady: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val groupId = _uiState.value.selectedGroupId
            if (!groupId.isNullOrBlank()) {
                authRepository.setSelectedGroup(groupId)
            }
            // Sync first, then check local DB for data pulled from backend
            val result = syncManager.sync()
            Log.d("LoginVM", "Sync result: pushed=${result.pushed} pulled=${result.pulled} errors=${result.errors}")
            val categoryCount = categoryRepository.getCategoryCount()
            Log.d("LoginVM", "Local category count after sync: $categoryCount")
            if (categoryCount > 0) {
                appPreferences.setSetupComplete(true)
            }
            _uiState.update { it.copy(isLoading = false) }
            onReady()
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _uiState.value = LoginUiState()
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private suspend fun loadGroups() {
        try {
            val groups = authRepository.listGroups()
            val selected = _uiState.value.selectedGroupId ?: groups.firstOrNull()?.id
            _uiState.update { it.copy(groups = groups, selectedGroupId = selected) }
        } catch (_: Exception) {
            _uiState.update { it.copy(groups = emptyList()) }
        }
    }
}


