package com.faceconnect.app.domain.model

import java.time.LocalDate

enum class RelationshipStatus(val label: String, val partnerLabel: String?) {
    SINGLE("Single", null),
    IN_RELATIONSHIP("In a relationship", "Partner"),
    ENGAGED("Engaged", "Fiancé(e)"),
    MARRIED("Married", "Spouse"),
    CIVIL_UNION("In a civil union", "Partner"),
    SEPARATED("Separated", null),
    DIVORCED("Divorced", null),
    WIDOWED("Widowed", null),
    COMPLICATED("It's complicated", null),
    PREFER_NOT_TO_SAY("Prefer not to say", null);

    val hasPartner: Boolean get() = partnerLabel != null
}

enum class Gender(val label: String) {
    MALE("Male"), FEMALE("Female"), NON_BINARY("Non-binary"), OTHER("Other"), PREFER_NOT_TO_SAY("Prefer not to say")
}

/**
 * Everything a user fills in is shown on their profile (and to anyone who finds them with the
 * lens, if they allowed face search). Fields left empty are simply not shown.
 */
class User(
    val id: String,
    val username: String,
    val firstName: String,
    val middleName: String?,
    val lastName: String,
    val email: String?,
    val dateOfBirth: LocalDate?,
    val occupation: String?,
    val education: String?,
    val relationshipStatus: RelationshipStatus?,
    val partnerName: String?,
    val currentCity: String?,
    val hometown: String?,
    val bio: String?,
    val gender: Gender?,
    val instagram: String?,
    val facebook: String?,
    val status: String?,
    val workplace: String?,
    val languages: String?,
    val interests: String?,
    val website: String?,
    val linkedin: String?,
    val twitter: String?,
    val youtube: String?,
    val profilePhoto: ByteArray?,
    val faceLoginConsent: Boolean,
    val faceSearchConsent: Boolean,
    val faceEnrolled: Boolean
) {
    val fullName: String
        get() = listOfNotNull(firstName, middleName?.takeIf { it.isNotBlank() }, lastName)
            .joinToString(" ")
}

/** Output of a guided face scan. Contains only the numeric 3D template, never photos. */
class FaceEnrollment(
    val template: FloatArray,
    val templateVersion: String,
    /** How much the captures of this scan differed from each other (used to set the match limit). */
    val consistency: Float,
    val livenessMethod: String,
    val livenessPassed: Boolean,
    val posesCaptured: List<String>
)

/** Everything a user can write about themselves. Optional fields are null when left empty. */
class ProfileDetails(
    val firstName: String,
    val middleName: String?,
    val lastName: String,
    val dateOfBirth: LocalDate,
    val email: String?,
    val status: String?,
    val occupation: String?,
    val workplace: String?,
    val education: String?,
    val gender: Gender?,
    val relationshipStatus: RelationshipStatus?,
    val partnerName: String?,
    val currentCity: String?,
    val hometown: String?,
    val languages: String?,
    val interests: String?,
    val bio: String?,
    val website: String?,
    val instagram: String?,
    val facebook: String?,
    val linkedin: String?,
    val twitter: String?,
    val youtube: String?
)

class SignUpRequest(
    val details: ProfileDetails,
    val username: String,
    val password: String,
    val profilePhotoJpeg: ByteArray?,
    val personalInfoConsent: Boolean,
    val faceLoginConsent: Boolean,
    val faceSearchConsent: Boolean,
    val faceEnrollment: FaceEnrollment?
)

/** The person found by a lens scan. Needs human confirmation — not proof of identity. */
class FaceMatch(
    val user: User,
    val distance: Float,
    val limit: Float
)

class FaceSearchOutcome(
    val matches: List<FaceMatch>,
    /** Closest face found and its personal match limit, even when not a match (for tuning). */
    val bestDistance: Float?,
    val bestLimit: Float?,
    /** How many enrolled faces were searched (only people who allow face search). */
    val searchedFaces: Int
)
