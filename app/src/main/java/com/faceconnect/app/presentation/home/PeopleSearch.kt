package com.faceconnect.app.presentation.home

import com.faceconnect.app.domain.model.Gender
import com.faceconnect.app.domain.model.RelationshipStatus
import com.faceconnect.app.domain.model.User
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Fields that can be added as filters by typing "/" in the search bar. */
enum class SearchField(
    val label: String,
    val hint: String,
    val options: List<String> = emptyList(),
    val text: (User) -> String? = { null }
) {
    SURNAME("Surname", "e.g. Ansari", text = { it.lastName }),
    MIDDLE_NAME("Middle name", "e.g. Kumar", text = { it.middleName }),
    DATE_OF_BIRTH("Date of birth", "year (1998) or date (6/11/1998)"),
    AGE("Age", "e.g. 25 or 20-30"),
    GENDER("Gender", "choose below", Gender.entries.map { it.label }, { it.gender?.label }),
    OCCUPATION("Occupation", "e.g. Engineer", text = { it.occupation }),
    WORKPLACE("Works at", "e.g. Infosys", text = { it.workplace }),
    EDUCATION("Education", "e.g. IIT Bombay", text = { it.education }),
    RELATIONSHIP("Relationship", "choose below", RelationshipStatus.entries.map { it.label }, { it.relationshipStatus?.label }),
    CITY("Lives in", "e.g. Pune", text = { it.currentCity }),
    HOMETOWN("Hometown", "e.g. Lucknow", text = { it.hometown }),
    LANGUAGES("Languages", "e.g. Hindi", text = { it.languages }),
    INTERESTS("Interests", "e.g. cricket", text = { it.interests }),
    USERNAME("Username", "e.g. sohaib", text = { it.username });

    fun matches(user: User, rawValue: String): Boolean {
        val value = rawValue.trim()
        if (value.isEmpty()) return true
        return when (this) {
            DATE_OF_BIRTH -> matchesDob(user.dateOfBirth, value)
            AGE -> matchesAge(user.dateOfBirth, value)
            GENDER, RELATIONSHIP -> text(user)?.equals(value, ignoreCase = true) == true ||
                text(user)?.contains(value, ignoreCase = true) == true
            else -> text(user)?.contains(value, ignoreCase = true) == true
        }
    }
}

data class SearchFilter(val field: SearchField, val value: String = "")

/**
 * What the user has typed in the search bar.
 *  • [base]: plain text = first name (or full name if it contains a space); "@text" = username.
 *  • [filters]: chips added with "/". All filters must match (AND).
 *  • [active]: index of the chip currently being typed into, or null when typing [base].
 */
data class SearchInput(
    val base: String = "",
    val filters: List<SearchFilter> = emptyList(),
    val active: Int? = null,
    val pickerOpen: Boolean = false
) {
    val activeFilter: SearchFilter? get() = active?.let { filters.getOrNull(it) }

    /** The text shown in the search box. */
    val currentText: String get() = activeFilter?.value ?: base

    val isUsernameMode: Boolean get() = activeFilter == null && base.trimStart().startsWith("@")

    val hasCriteria: Boolean
        get() = base.trim().removePrefix("@").isNotEmpty() || filters.any { it.value.isNotBlank() }

    fun matches(user: User): Boolean {
        val b = base.trim()
        when {
            b.startsWith("@") -> {
                val handle = b.drop(1)
                if (handle.isNotEmpty() && !user.username.contains(handle, ignoreCase = true)) return false
            }
            b.contains(' ') -> if (!user.fullName.contains(b, ignoreCase = true)) return false
            b.isNotEmpty() -> if (!user.firstName.contains(b, ignoreCase = true)) return false
        }
        return filters.all { it.field.matches(user, it.value) }
    }
}

private val DobFormats = listOf("d MMMM yyyy", "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "d-M-yyyy", "yyyy-MM-dd")
    .map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

private fun matchesDob(dob: LocalDate?, value: String): Boolean {
    dob ?: return false
    if (value.length == 4 && value.all { it.isDigit() }) return dob.year == value.toInt()
    return DobFormats.any { dob.format(it).contains(value, ignoreCase = true) }
}

private fun matchesAge(dob: LocalDate?, value: String): Boolean {
    dob ?: return false
    val age = Period.between(dob, LocalDate.now()).years
    val parts = value.split('-', '–').map { it.trim() }
    return if (parts.size == 2) {
        val lo = parts[0].toIntOrNull() ?: return false
        val hi = parts[1].toIntOrNull() ?: return false
        age in lo..hi
    } else {
        value.toIntOrNull()?.let { it == age } ?: false
    }
}
