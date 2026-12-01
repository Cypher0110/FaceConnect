package com.faceconnect.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.util.Base64
import com.faceconnect.app.camera.FaceMatcher
import com.faceconnect.app.camera.FaceTemplateBuilder
import com.faceconnect.app.data.local.FaceTemplateEntity
import com.faceconnect.app.data.local.UserDao
import com.faceconnect.app.data.local.UserEntity
import com.faceconnect.app.data.local.toDomain
import com.faceconnect.app.domain.model.FaceMatch
import com.faceconnect.app.domain.model.FaceSearchOutcome
import com.faceconnect.app.domain.model.ProfileDetails
import com.faceconnect.app.domain.model.SignUpRequest
import com.faceconnect.app.domain.model.User
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.domain.repository.UserRepository
import com.faceconnect.app.security.EncryptedTemplate
import com.faceconnect.app.security.FaceTemplateCipher
import com.faceconnect.app.security.PasswordHasher
import com.faceconnect.app.security.SecureTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val SESSION_PREFIX = "local-session-"
const val CONSENT_VERSION = "face+profile-consent-v3"

private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/**
 * Accounts and face templates stored in the on-device Room database.
 * Phase 2 moves accounts to the FastAPI + PostgreSQL backend; only RepositoryModule changes.
 */
@Singleton
class LocalAuthRepository @Inject constructor(
    private val dao: UserDao,
    private val tokenStore: SecureTokenStore,
    private val templateCipher: FaceTemplateCipher
) : AuthRepository {

    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    override suspend fun login(username: String, password: String): Result<User> {
        val entity = dao.findByUsername(username.trim())
            ?: return Result.failure(IllegalArgumentException("Incorrect username or password"))
        val ok = entity.passwordHash.isNotEmpty() && withContext(Dispatchers.Default) {
            PasswordHasher.verify(password, entity.passwordSalt.decodeB64(), entity.passwordHash.decodeB64())
        }
        if (!ok) return Result.failure(IllegalArgumentException("Incorrect username or password"))

        val user = entity.toDomain(dao.hasFaceTemplate(entity.id))
        tokenStore.saveToken(SESSION_PREFIX + user.id)
        _currentUser.value = user
        return Result.success(user)
    }

    override suspend fun signUp(request: SignUpRequest): Result<User> {
        val enrollment = request.faceEnrollment
        if (enrollment == null || !request.faceLoginConsent || !enrollment.livenessPassed) {
            return Result.failure(IllegalStateException("A face scan is required to create an account"))
        }
        if (!request.personalInfoConsent) {
            return Result.failure(IllegalStateException("Please agree to the personal information consent"))
        }
        if (dao.findByUsername(request.username) != null) {
            return Result.failure(IllegalStateException("That username is already taken"))
        }
        val now = System.currentTimeMillis()
        val salt = PasswordHasher.newSalt()
        val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(request.password, salt) }

        val entity = buildUserEntity(
            id = "u_" + UUID.randomUUID().toString().replace("-", "").take(12),
            username = request.username,
            details = request.details,
            profilePhoto = request.profilePhotoJpeg,
            passwordHash = hash.encodeB64(),
            passwordSalt = salt.encodeB64(),
            personalInfoConsent = request.personalInfoConsent,
            faceLoginConsent = request.faceLoginConsent,
            faceSearchConsent = request.faceSearchConsent,
            consentVersion = CONSENT_VERSION,
            consentAt = now,
            createdAt = now
        )

        val encrypted = templateCipher.encrypt(enrollment.template, entity.id)
        val template = FaceTemplateEntity(
            userId = entity.id,
            templateVersion = enrollment.templateVersion,
            iv = encrypted.iv,
            ciphertext = encrypted.ciphertext,
            matchLimit = FaceMatcher.limitFor(enrollment.consistency),
            livenessMethod = enrollment.livenessMethod,
            livenessPassed = enrollment.livenessPassed,
            posesCaptured = enrollment.posesCaptured.joinToString(","),
            createdAt = now
        )

        return try {
            dao.insertUserWithTemplate(entity, template)
            Result.success(entity.toDomain(faceEnrolled = true))
        } catch (e: SQLiteConstraintException) {
            Result.failure(IllegalStateException("That username is already taken"))
        }
    }

    override suspend fun logout() {
        tokenStore.clear()
        _currentUser.value = null
    }
}

@Singleton
class LocalUserRepository @Inject constructor(
    private val dao: UserDao,
    private val templateCipher: FaceTemplateCipher
) : UserRepository {

    override fun observeUsers(): Flow<List<User>> =
        dao.observeUsers().map { rows -> rows.map { it.user.toDomain(it.faceEnrolled) } }

    override suspend fun updateProfile(userId: String, details: ProfileDetails, newPhotoJpeg: ByteArray?): Result<Unit> {
        val current = dao.findById(userId) ?: return Result.failure(IllegalStateException("Account not found"))
        dao.updateUser(
            buildUserEntity(
                id = current.id,
                username = current.username,
                details = details,
                profilePhoto = newPhotoJpeg ?: current.profilePhoto,
                passwordHash = current.passwordHash,
                passwordSalt = current.passwordSalt,
                personalInfoConsent = current.personalInfoConsent,
                faceLoginConsent = current.faceLoginConsent,
                faceSearchConsent = current.faceSearchConsent,
                consentVersion = current.consentVersion,
                consentAt = current.consentAt,
                createdAt = current.createdAt
            )
        )
        return Result.success(Unit)
    }

    override suspend fun setFindableByFace(userId: String, enabled: Boolean) =
        dao.setFaceSearchConsent(userId, enabled)

    override suspend fun deleteFaceData(userId: String) = dao.deleteFaceData(userId)

    override fun observeLikeCount(userId: String): Flow<Int> = dao.observeLikeCount(userId)

    override fun observeIsLiked(likerId: String, likedId: String): Flow<Boolean> =
        dao.observeIsLiked(likerId, likedId)

    override suspend fun toggleLike(likerId: String, likedId: String) {
        if (likerId == likedId) return // can't like your own profile
        dao.toggleLike(likerId, likedId)
    }

    private class Scored(val userId: String, val distance: Float, val limit: Float) {
        /** Below 1.0 = inside this person's match limit. Lower is better. */
        val score: Float get() = distance / limit
    }

    override suspend fun searchByFace(query: FloatArray): FaceSearchOutcome = withContext(Dispatchers.Default) {
        val gallery = dao.searchableTemplates().filter { it.templateVersion == FaceTemplateBuilder.VERSION }

        val scored = gallery.mapNotNull { row ->
            val stored = runCatching {
                templateCipher.decrypt(EncryptedTemplate(row.iv, row.ciphertext), row.userId)
            }.getOrNull() ?: return@mapNotNull null
            val distance = FaceMatcher.distance(query, stored)
            stored.fill(0f) // the decrypted template exists only for this comparison
            distance?.let { Scored(row.userId, it, row.matchLimit) }
        }.sortedBy { it.score }

        // Never force a match: only the single best face, only inside that person's limit,
        // and only if it is clearly better than the next-closest person.
        val best = scored.getOrNull(0)
        val runnerUp = scored.getOrNull(1)
        val confident = best != null && best.score <= 1f &&
            (runnerUp == null || runnerUp.score >= best.score * FaceMatcher.MIN_RATIO)

        val matches = if (confident && best != null) {
            listOfNotNull(dao.findById(best.userId)?.let { FaceMatch(it.toDomain(true), best.distance, best.limit) })
        } else emptyList()

        FaceSearchOutcome(
            matches = matches,
            bestDistance = best?.distance,
            bestLimit = best?.limit,
            searchedFaces = gallery.size
        )
    }
}

/** Builds the stored row from profile details (trimming text, dropping empty fields). */
private fun buildUserEntity(
    id: String,
    username: String,
    details: ProfileDetails,
    profilePhoto: ByteArray?,
    passwordHash: String,
    passwordSalt: String,
    personalInfoConsent: Boolean,
    faceLoginConsent: Boolean,
    faceSearchConsent: Boolean,
    consentVersion: String?,
    consentAt: Long?,
    createdAt: Long
) = UserEntity(
    id = id,
    username = username,
    firstName = details.firstName.trim(),
    middleName = details.middleName.clean(),
    lastName = details.lastName.trim(),
    email = details.email.clean(),
    dateOfBirth = details.dateOfBirth.toString(),
    occupation = details.occupation.clean(),
    education = details.education.clean(),
    relationshipStatus = details.relationshipStatus?.name,
    partnerName = details.partnerName.clean()?.takeIf { details.relationshipStatus?.hasPartner == true },
    currentCity = details.currentCity.clean(),
    hometown = details.hometown.clean(),
    bio = details.bio.clean(),
    gender = details.gender?.name,
    instagram = details.instagram.clean()?.removePrefix("@"),
    facebook = details.facebook.clean(),
    status = details.status.clean(),
    workplace = details.workplace.clean(),
    languages = details.languages.clean(),
    interests = details.interests.clean(),
    website = details.website.clean(),
    linkedin = details.linkedin.clean(),
    twitter = details.twitter.clean()?.removePrefix("@"),
    youtube = details.youtube.clean(),
    profilePhoto = profilePhoto,
    passwordHash = passwordHash,
    passwordSalt = passwordSalt,
    personalInfoConsent = personalInfoConsent,
    faceLoginConsent = faceLoginConsent,
    faceSearchConsent = faceSearchConsent,
    consentVersion = consentVersion,
    consentAt = consentAt,
    createdAt = createdAt
)

private fun ByteArray.encodeB64(): String = Base64.encodeToString(this, Base64.NO_WRAP)
private fun String.decodeB64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)
