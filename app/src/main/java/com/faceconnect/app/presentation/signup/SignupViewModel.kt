package com.faceconnect.app.presentation.signup

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceconnect.app.camera.FaceEnrollmentSession
import com.faceconnect.app.domain.model.SignUpRequest
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.presentation.components.ProfileForm
import com.faceconnect.app.presentation.components.toJpeg
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SignupUiState(
    val form: ProfileForm = ProfileForm(),
    val username: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val faceLoginConsent: Boolean = false,
    val faceSearchConsent: Boolean = false,
    val personalInfoConsent: Boolean = false,
    val acceptTerms: Boolean = false,
    val faceScanned: Boolean = false,
    val faceThumbnail: Bitmap? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val createdUsername: String? = null
)

private val USERNAME_REGEX = Regex("^[a-z0-9._]{3,20}$")

@HiltViewModel
class SignupViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val faceSession: FaceEnrollmentSession
) : ViewModel() {

    private val _state = MutableStateFlow(SignupUiState())
    val state: StateFlow<SignupUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            faceSession.result.collect { result ->
                _state.update { it.copy(faceScanned = result != null, faceThumbnail = result?.thumbnail, error = null) }
            }
        }
    }

    /** Any edit clears the previous error. */
    fun edit(transform: SignupUiState.() -> SignupUiState) =
        _state.update { it.transform().copy(error = null) }

    fun onFormChange(form: ProfileForm) = edit { copy(form = form) }

    /** Face ID consent must be given before the camera opens. */
    fun canStartFaceScan(): Boolean {
        if (!_state.value.faceLoginConsent) return false
        faceSession.clear()
        return true
    }

    fun signUp() {
        val s = _state.value
        if (s.isLoading) return
        validate(s)?.let { message ->
            _state.update { it.copy(error = message) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            authRepository.signUp(
                SignUpRequest(
                    details = s.form.toDetails(),
                    username = s.username,
                    password = s.password,
                    profilePhotoJpeg = s.faceThumbnail?.toJpeg(),
                    personalInfoConsent = s.personalInfoConsent,
                    faceLoginConsent = s.faceLoginConsent,
                    faceSearchConsent = s.faceSearchConsent,
                    faceEnrollment = faceSession.result.value?.enrollment
                )
            ).onSuccess {
                faceSession.clear()
                _state.update { it.copy(isLoading = false, createdUsername = s.username) }
            }.onFailure { e ->
                _state.update { it.copy(isLoading = false, error = e.message ?: "Sign-up failed") }
            }
        }
    }

    private fun validate(s: SignupUiState): String? = when {
        !s.faceLoginConsent || !s.faceScanned -> "Please complete the face scan (tap the face circle at the top)"
        else -> s.form.validate() ?: when {
            !USERNAME_REGEX.matches(s.username) ->
                "Username must be 3–20 characters: lowercase letters, numbers, dots or underscores"
            s.password.length < 8 -> "Password must be at least 8 characters"
            s.password != s.confirmPassword -> "Passwords don't match"
            !s.personalInfoConsent -> "Please agree to the personal information consent"
            !s.acceptTerms -> "Please accept the Terms and Privacy Policy to continue"
            else -> null
        }
    }

    override fun onCleared() {
        faceSession.clear()
    }
}
