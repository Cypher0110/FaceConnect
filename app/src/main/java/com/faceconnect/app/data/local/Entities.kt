package com.faceconnect.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.faceconnect.app.domain.model.Gender
import com.faceconnect.app.domain.model.RelationshipStatus
import com.faceconnect.app.domain.model.User
import java.time.LocalDate

@Entity(tableName = "users", indices = [Index(value = ["username"], unique = true)])
class UserEntity(
    @PrimaryKey val id: String,
    val username: String,
    val firstName: String,
    val middleName: String?,
    val lastName: String,
    val email: String?,
    /** ISO date, e.g. 1988-11-06. */
    val dateOfBirth: String,
    val occupation: String?,
    val education: String?,
    /** [RelationshipStatus] name. */
    val relationshipStatus: String?,
    val partnerName: String?,
    val currentCity: String?,
    val hometown: String?,
    val bio: String?,
    /** [Gender] name. */
    val gender: String?,
    val instagram: String?,
    val facebook: String?,
    // Added in database version 6
    val status: String?,
    val workplace: String?,
    val languages: String?,
    val interests: String?,
    val website: String?,
    val linkedin: String?,
    val twitter: String?,
    val youtube: String?,
    /** Small JPEG profile picture (from the sign-up scan's front view). */
    val profilePhoto: ByteArray?,
    /** PBKDF2-HMAC-SHA256, Base64. */
    val passwordHash: String,
    val passwordSalt: String,
    /** Agreed that the profile details they enter are shown to other users. */
    val personalInfoConsent: Boolean,
    val faceLoginConsent: Boolean,
    val faceSearchConsent: Boolean,
    val consentVersion: String?,
    val consentAt: Long?,
    val createdAt: Long
)

/**
 * One encrypted 3D face template per user (AES-256-GCM, Android Keystore key, bound to userId).
 */
@Entity(
    tableName = "face_templates",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
class FaceTemplateEntity(
    @PrimaryKey val userId: String,
    val templateVersion: String,
    val iv: ByteArray,
    val ciphertext: ByteArray,
    /** Personal match limit, set from how consistent this person's sign-up captures were. */
    val matchLimit: Float,
    val livenessMethod: String,
    val livenessPassed: Boolean,
    val posesCaptured: String,
    val createdAt: Long
)

/** One user liking another user's profile. */
@Entity(
    tableName = "likes",
    primaryKeys = ["likerId", "likedId"],
    indices = [Index(value = ["likedId"])]
)
class LikeEntity(
    val likerId: String,
    val likedId: String,
    val createdAt: Long
)

class UserWithFace(
    @Embedded val user: UserEntity,
    val faceEnrolled: Boolean
)

fun UserEntity.toDomain(faceEnrolled: Boolean) = User(
    id = id,
    username = username,
    firstName = firstName,
    middleName = middleName,
    lastName = lastName,
    email = email,
    dateOfBirth = runCatching { LocalDate.parse(dateOfBirth) }.getOrNull(),
    occupation = occupation,
    education = education,
    relationshipStatus = relationshipStatus?.let { s -> RelationshipStatus.entries.firstOrNull { it.name == s } },
    partnerName = partnerName,
    currentCity = currentCity,
    hometown = hometown,
    bio = bio,
    gender = gender?.let { g -> Gender.entries.firstOrNull { it.name == g } },
    instagram = instagram,
    facebook = facebook,
    status = status,
    workplace = workplace,
    languages = languages,
    interests = interests,
    website = website,
    linkedin = linkedin,
    twitter = twitter,
    youtube = youtube,
    profilePhoto = profilePhoto,
    faceLoginConsent = faceLoginConsent,
    faceSearchConsent = faceSearchConsent,
    faceEnrolled = faceEnrolled
)
