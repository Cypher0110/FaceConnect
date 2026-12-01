package com.faceconnect.app.presentation.facecapture

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceconnect.app.camera.EngineState
import com.faceconnect.app.camera.FaceEnrollmentEngine
import com.faceconnect.app.camera.FaceEnrollmentSession
import com.faceconnect.app.camera.FaceSearchSession
import com.faceconnect.app.camera.ScanMode
import com.faceconnect.app.domain.model.FaceSearchOutcome
import com.faceconnect.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.inject.Inject

data class FaceCaptureUiState(
    val engine: EngineState = EngineState(),
    /** Sign-up scan finished. */
    val completed: Boolean = false,
    /** Lens scan finished; now matching against the database. */
    val searching: Boolean = false,
    /** Lens search finished; results are waiting on the home page. */
    val searchDone: Boolean = false,
    val cameraError: String? = null
)

@HiltViewModel
class FaceCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val enrollmentSession: FaceEnrollmentSession,
    private val searchSession: FaceSearchSession,
    private val userRepository: UserRepository
) : ViewModel() {

    val mode: ScanMode = runCatching { ScanMode.valueOf(savedStateHandle.get<String>("mode").orEmpty()) }
        .getOrDefault(ScanMode.ENROLL)

    private val _state = MutableStateFlow(FaceCaptureUiState(engine = EngineState(requiredBlinks = mode.requiredBlinks)))
    val state: StateFlow<FaceCaptureUiState> = _state.asStateFlow()

    /** All frame analysis runs on this single background thread. */
    val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    val engine = FaceEnrollmentEngine(
        mode = mode,
        onState = { s -> _state.update { it.copy(engine = s) } },
        onComplete = { result ->
            when (mode) {
                ScanMode.ENROLL -> {
                    enrollmentSession.set(result)
                    _state.update { it.copy(completed = true) }
                }
                ScanMode.SEARCH -> {
                    _state.update { it.copy(searching = true) }
                    viewModelScope.launch {
                        val query = result.enrollment.template
                        val outcome = runCatching { userRepository.searchByFace(query) }
                            .getOrElse { FaceSearchOutcome(emptyList(), null, null, 0) }
                        query.fill(0f)
                        searchSession.set(outcome)
                        _state.update { it.copy(searching = false, searchDone = true) }
                    }
                }
            }
        }
    )

    fun restart() {
        _state.update { it.copy(completed = false, cameraError = null) }
        analysisExecutor.execute { engine.restart(null) }
    }

    fun onCameraError(message: String) = _state.update { it.copy(cameraError = message) }

    override fun onCleared() {
        analysisExecutor.execute { engine.close() }
        analysisExecutor.shutdown()
    }
}
