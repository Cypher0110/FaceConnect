package com.faceconnect.app.presentation.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceconnect.app.domain.model.User
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val isLoading: Boolean = true,
    val user: User? = null,
    val isMe: Boolean = false,
    val likeCount: Int = 0,
    val likedByMe: Boolean = false,
    val loggedOut: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val userId: String = checkNotNull(savedStateHandle["userId"])
    private val loggedOut = MutableStateFlow(false)

    private val likedByMe = authRepository.currentUser.flatMapLatest { me ->
        if (me == null) flowOf(false) else userRepository.observeIsLiked(me.id, userId)
    }

    val state: StateFlow<ProfileUiState> = combine(
        userRepository.observeUsers(),
        authRepository.currentUser,
        userRepository.observeLikeCount(userId),
        likedByMe,
        loggedOut
    ) { users, me, likes, liked, out ->
        ProfileUiState(
            isLoading = false,
            user = users.find { it.id == userId },
            isMe = me?.id == userId,
            likeCount = likes,
            likedByMe = liked,
            loggedOut = out
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun toggleLike() {
        val me = authRepository.currentUser.value ?: return
        viewModelScope.launch { userRepository.toggleLike(me.id, userId) }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            loggedOut.value = true
        }
    }
}
