package com.faceconnect.app.camera

import android.graphics.Bitmap
import com.faceconnect.app.domain.model.FaceEnrollment
import com.faceconnect.app.domain.model.FaceSearchOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

class FaceCaptureResult(
    val enrollment: FaceEnrollment,
    /** Front-view selfie from the sign-up scan (becomes the profile picture). Null for lens scans. */
    val thumbnail: Bitmap?
)

/** Hands the sign-up scan result from the camera screen back to the sign-up form (memory only). */
@Singleton
class FaceEnrollmentSession @Inject constructor() {
    private val _result = MutableStateFlow<FaceCaptureResult?>(null)
    val result: StateFlow<FaceCaptureResult?> = _result.asStateFlow()

    fun set(result: FaceCaptureResult) {
        _result.value = result
    }

    fun clear() {
        _result.value?.enrollment?.template?.fill(0f)
        _result.value = null
    }
}

/** Hands the lens search results from the camera screen back to the home list. */
@Singleton
class FaceSearchSession @Inject constructor() {
    private val _outcome = MutableStateFlow<FaceSearchOutcome?>(null)
    val outcome: StateFlow<FaceSearchOutcome?> = _outcome.asStateFlow()

    fun set(outcome: FaceSearchOutcome) {
        _outcome.value = outcome
    }

    fun clear() {
        _outcome.value = null
    }
}
