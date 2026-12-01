package com.faceconnect.app.presentation.editprofile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.domain.repository.UserRepository
import com.faceconnect.app.presentation.components.ProfileForm
import com.faceconnect.app.presentation.components.loadProfilePhoto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class EditProfileUiState(
    val isLoading: Boolean = true,
    val fullName: String = "",
    val form: ProfileForm = ProfileForm(),
    /** The photo currently shown: the new one if picked, otherwise the saved one. */
    val photo: ByteArray? = null,
    val photoChanged: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false
)

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(EditProfileUiState())
    val state: StateFlow<EditProfileUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val meId = authRepository.currentUser.value?.id
            val me = userRepository.observeUsers().first().firstOrNull { it.id == meId }
            if (me == null) {
                _state.update { it.copy(isLoading = false, error = "Please log in again") }
            } else {
                _state.update {
                    it.copy(isLoading = false, fullName = me.fullName, form = ProfileForm.from(me), photo = me.profilePhoto)
                }
            }
        }
    }

    fun onFormChange(form: ProfileForm) = _state.update { it.copy(form = form, error = null) }

    fun onPhotoPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { loadProfilePhoto(context, uri) }
            if (bytes == null) {
                _state.update { it.copy(error = "Couldn't open that picture. Try another one.") }
            } else {
                _state.update { it.copy(photo = bytes, photoChanged = true, error = null) }
            }
        }
    }

    fun save() {
        val s = _state.value
        if (s.isSaving) return
        s.form.validate()?.let { msg ->
            _state.update { it.copy(error = msg) }
            return
        }
        val meId = authRepository.currentUser.value?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            userRepository.updateProfile(meId, s.form.toDetails(), if (s.photoChanged) s.photo else null)
                .onSuccess { _state.update { it.copy(isSaving = false, saved = true) } }
                .onFailure { e -> _state.update { it.copy(isSaving = false, error = e.message ?: "Couldn't save") } }
        }
    }
}
