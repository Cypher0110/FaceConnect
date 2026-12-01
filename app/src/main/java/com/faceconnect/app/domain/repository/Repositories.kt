package com.faceconnect.app.domain.repository

import com.faceconnect.app.domain.model.FaceSearchOutcome
import com.faceconnect.app.domain.model.ProfileDetails
import com.faceconnect.app.domain.model.SignUpRequest
import com.faceconnect.app.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val currentUser: StateFlow<User?>
    suspend fun login(username: String, password: String): Result<User>
    /** Creates the account. Does NOT log in — the user is sent to the login page afterwards. */
    suspend fun signUp(request: SignUpRequest): Result<User>
    suspend fun logout()
}

interface UserRepository {
    fun observeUsers(): Flow<List<User>>
    /** 1:N search over people who consented to face search. */
    suspend fun searchByFace(query: FloatArray): FaceSearchOutcome

    /** Saves edited profile details. [newPhotoJpeg] replaces the picture when not null. */
    suspend fun updateProfile(userId: String, details: ProfileDetails, newPhotoJpeg: ByteArray?): Result<Unit>

    suspend fun setFindableByFace(userId: String, enabled: Boolean)
    suspend fun deleteFaceData(userId: String)

    fun observeLikeCount(userId: String): Flow<Int>
    fun observeIsLiked(likerId: String, likedId: String): Flow<Boolean>
    suspend fun toggleLike(likerId: String, likedId: String)
}
