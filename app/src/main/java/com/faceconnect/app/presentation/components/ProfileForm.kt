@file:OptIn(ExperimentalMaterial3Api::class)

package com.faceconnect.app.presentation.components

import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.faceconnect.app.domain.model.Gender
import com.faceconnect.app.domain.model.ProfileDetails
import com.faceconnect.app.domain.model.RelationshipStatus
import com.faceconnect.app.domain.model.User
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

val ProfileDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)
private const val MIN_AGE = 13

/** Editable profile details as typed in the form. Shared by sign-up and edit profile. */
data class ProfileForm(
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val dateOfBirth: LocalDate? = null,
    val email: String = "",
    val status: String = "",
    val occupation: String = "",
    val workplace: String = "",
    val education: String = "",
    val gender: Gender? = null,
    val relationshipStatus: RelationshipStatus? = null,
    val partnerName: String = "",
    val currentCity: String = "",
    val hometown: String = "",
    val languages: String = "",
    val interests: String = "",
    val bio: String = "",
    val website: String = "",
    val instagram: String = "",
    val facebook: String = "",
    val linkedin: String = "",
    val twitter: String = "",
    val youtube: String = ""
) {
    /** Returns an error message, or null if the form is valid. */
    fun validate(): String? {
        val age = dateOfBirth?.let { Period.between(it, LocalDate.now()).years }
        return when {
            firstName.isBlank() -> "Enter your first name"
            lastName.isBlank() -> "Enter your surname"
            dateOfBirth == null -> "Select your date of birth"
            age == null || age < MIN_AGE -> "You must be at least $MIN_AGE years old"
            email.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() ->
                "Enter a valid email, or leave it empty"
            website.isNotBlank() && !Patterns.WEB_URL.matcher(website.trim()).matches() ->
                "Enter a valid website, or leave it empty"
            else -> null
        }
    }

    /** Call only after [validate] returned null. */
    fun toDetails() = ProfileDetails(
        firstName = firstName, middleName = middleName, lastName = lastName,
        dateOfBirth = requireNotNull(dateOfBirth), email = email, status = status,
        occupation = occupation, workplace = workplace, education = education, gender = gender,
        relationshipStatus = relationshipStatus, partnerName = partnerName, currentCity = currentCity,
        hometown = hometown, languages = languages, interests = interests, bio = bio, website = website,
        instagram = instagram, facebook = facebook, linkedin = linkedin, twitter = twitter, youtube = youtube
    )

    companion object {
        fun from(u: User) = ProfileForm(
            firstName = u.firstName, middleName = u.middleName.orEmpty(), lastName = u.lastName,
            dateOfBirth = u.dateOfBirth, email = u.email.orEmpty(), status = u.status.orEmpty(),
            occupation = u.occupation.orEmpty(), workplace = u.workplace.orEmpty(), education = u.education.orEmpty(),
            gender = u.gender, relationshipStatus = u.relationshipStatus, partnerName = u.partnerName.orEmpty(),
            currentCity = u.currentCity.orEmpty(), hometown = u.hometown.orEmpty(), languages = u.languages.orEmpty(),
            interests = u.interests.orEmpty(), bio = u.bio.orEmpty(), website = u.website.orEmpty(),
            instagram = u.instagram.orEmpty(), facebook = u.facebook.orEmpty(), linkedin = u.linkedin.orEmpty(),
            twitter = u.twitter.orEmpty(), youtube = u.youtube.orEmpty()
        )
    }
}

/** First name, middle name, surname, date of birth. */
@Composable
fun RequiredProfileFields(form: ProfileForm, onChange: (ProfileForm) -> Unit, enabled: Boolean) {
    var showDatePicker by remember { mutableStateOf(false) }
    if (showDatePicker) {
        DobPickerDialog(
            initial = form.dateOfBirth,
            onDismiss = { showDatePicker = false },
            onPicked = { date ->
                showDatePicker = false
                onChange(form.copy(dateOfBirth = date))
            }
        )
    }
    SectionTitle("About you", "Required")
    FormField(form.firstName, { onChange(form.copy(firstName = it)) }, "First name *", Icons.Outlined.Badge, enabled, words = true)
    FormField(form.middleName, { onChange(form.copy(middleName = it)) }, "Middle name (optional)", Icons.Outlined.Badge, enabled, words = true)
    FormField(form.lastName, { onChange(form.copy(lastName = it)) }, "Surname *", Icons.Outlined.Badge, enabled, words = true)
    PickerField(
        value = form.dateOfBirth?.format(ProfileDateFormat).orEmpty(),
        label = "Date of birth *",
        icon = Icons.Outlined.Cake,
        enabled = enabled,
        onClick = { showDatePicker = true }
    )
}

/** All optional details. Whatever is filled in appears on the profile. */
@Composable
fun OptionalProfileFields(form: ProfileForm, onChange: (ProfileForm) -> Unit, enabled: Boolean) {
    SectionTitle("More about you", "Optional")
    Text(
        "Everything you fill in here appears on your profile. Leave a field empty if you don't want to share it.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
    )
    FormField(
        form.status, { onChange(form.copy(status = it.take(80))) }, "Status (e.g. \"Exploring Goa 🌴\")",
        Icons.Outlined.ChatBubbleOutline, enabled, sentences = true
    )
    FormField(form.email, { onChange(form.copy(email = it)) }, "Email", Icons.Outlined.Email, enabled, keyboardType = KeyboardType.Email)
    FormField(form.occupation, { onChange(form.copy(occupation = it)) }, "Occupation", Icons.Outlined.Work, enabled, sentences = true)
    FormField(form.workplace, { onChange(form.copy(workplace = it)) }, "Works at (company)", Icons.Outlined.Business, enabled, words = true)
    FormField(form.education, { onChange(form.copy(education = it)) }, "Education", Icons.Outlined.School, enabled, sentences = true)
    ChoiceField(
        label = "Gender",
        icon = Icons.Outlined.Wc,
        options = Gender.entries.map { it to it.label },
        selected = form.gender,
        enabled = enabled,
        onSelected = { onChange(form.copy(gender = it)) }
    )
    ChoiceField(
        label = "Relationship status",
        icon = Icons.Outlined.Favorite,
        options = RelationshipStatus.entries.map { it to it.label },
        selected = form.relationshipStatus,
        enabled = enabled,
        onSelected = { onChange(form.copy(relationshipStatus = it)) }
    )
    val partnerLabel = form.relationshipStatus?.partnerLabel
    AnimatedVisibility(visible = partnerLabel != null) {
        FormField(
            form.partnerName, { onChange(form.copy(partnerName = it)) },
            "${partnerLabel ?: "Partner"}'s name", Icons.Outlined.Favorite, enabled, words = true
        )
    }
    FormField(form.currentCity, { onChange(form.copy(currentCity = it)) }, "Lives in (city)", Icons.Outlined.LocationCity, enabled, words = true)
    FormField(form.hometown, { onChange(form.copy(hometown = it)) }, "Hometown", Icons.Outlined.Home, enabled, words = true)
    FormField(form.languages, { onChange(form.copy(languages = it)) }, "Languages (e.g. Hindi, English)", Icons.Outlined.Translate, enabled, words = true)
    FormField(form.interests, { onChange(form.copy(interests = it)) }, "Interests (e.g. cricket, music)", Icons.Outlined.Interests, enabled, sentences = true)
    FormField(
        form.bio, { onChange(form.copy(bio = it.take(300))) }, "About me (short bio)",
        Icons.Outlined.Person, enabled, sentences = true, singleLine = false, imeAction = ImeAction.Default
    )

    SectionTitle("Links", "Optional")
    FormField(form.website, { onChange(form.copy(website = it.trim())) }, "Website", Icons.Outlined.Public, enabled, keyboardType = KeyboardType.Uri)
    FormField(form.instagram, { onChange(form.copy(instagram = it.trim())) }, "Instagram username", Icons.Outlined.AlternateEmail, enabled)
    FormField(form.facebook, { onChange(form.copy(facebook = it.trim())) }, "Facebook username or link", Icons.Outlined.Link, enabled, keyboardType = KeyboardType.Uri)
    FormField(form.linkedin, { onChange(form.copy(linkedin = it.trim())) }, "LinkedIn username or link", Icons.Outlined.WorkOutline, enabled, keyboardType = KeyboardType.Uri)
    FormField(form.twitter, { onChange(form.copy(twitter = it.trim())) }, "X (Twitter) username", Icons.Outlined.AlternateEmail, enabled)
    FormField(form.youtube, { onChange(form.copy(youtube = it.trim())) }, "YouTube channel link", Icons.Outlined.PlayCircle, enabled, keyboardType = KeyboardType.Uri)
}

@Composable
fun SectionTitle(title: String, tag: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(tag, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    words: Boolean = false,
    sentences: Boolean = false,
    singleLine: Boolean = true,
    imeAction: ImeAction = ImeAction.Next
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        enabled = enabled,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
            capitalization = when {
                words -> KeyboardCapitalization.Words
                sentences -> KeyboardCapitalization.Sentences
                else -> KeyboardCapitalization.None
            }
        ),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
    )
}

/** A read-only field that opens a picker when tapped. */
@Composable
fun PickerField(value: String, label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null) },
            enabled = enabled,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(4.dp))
                .clickable(enabled = enabled, onClick = onClick)
        )
    }
}

@Composable
fun <T> ChoiceField(
    label: String,
    icon: ImageVector,
    options: List<Pair<T, String>>,
    selected: T?,
    enabled: Boolean,
    onSelected: (T?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        PickerField(
            value = options.firstOrNull { it.first == selected }?.second.orEmpty(),
            label = label,
            icon = icon,
            enabled = enabled,
            onClick = { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("— Not set —") }, onClick = { expanded = false; onSelected(null) })
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { expanded = false; onSelected(value) })
            }
        }
    }
}

@Composable
fun DobPickerDialog(initial: LocalDate?, onDismiss: () -> Unit, onPicked: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        initialDisplayedMonthMillis = (initial ?: today.minusYears(25)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = 1900..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis <= today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        onPicked(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
                enabled = pickerState.selectedDateMillis != null
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = pickerState, title = { Text("Date of birth", Modifier.padding(start = 24.dp, top = 16.dp)) })
    }
}
