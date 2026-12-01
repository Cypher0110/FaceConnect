package com.faceconnect.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceconnect.app.domain.model.User
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val me: User? = null,
    val loggedOut: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val loggedOut = MutableStateFlow(false)

    val state: StateFlow<SettingsUiState> = combine(
        userRepository.observeUsers(), authRepository.currentUser, loggedOut
    ) { users, current, out ->
        SettingsUiState(me = current?.let { c -> users.firstOrNull { it.id == c.id } }, loggedOut = out)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setFindable(enabled: Boolean) {
        val id = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch { userRepository.setFindableByFace(id, enabled) }
    }

    fun deleteFaceData() {
        val id = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch { userRepository.deleteFaceData(id) }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            loggedOut.value = true
        }
    }
}
