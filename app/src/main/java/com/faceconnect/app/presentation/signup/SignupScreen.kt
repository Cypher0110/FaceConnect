@file:OptIn(ExperimentalMaterial3Api::class)

package com.faceconnect.app.presentation.signup

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.faceconnect.app.presentation.components.FormField
import com.faceconnect.app.presentation.login.GradientButton
import com.faceconnect.app.presentation.components.OptionalProfileFields
import com.faceconnect.app.presentation.components.RequiredProfileFields
import com.faceconnect.app.presentation.components.SectionTitle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Green = Color(0xFF2ECC71)

@Composable
fun SignupScreen(
    onSignedUp: (username: String) -> Unit,
    onBack: () -> Unit,
    onScanFace: () -> Unit,
    viewModel: SignupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val enabled = !state.isLoading
    var showFaceConsent by remember { mutableStateOf(false) }

    LaunchedEffect(state.createdUsername) { state.createdUsername?.let(onSignedUp) }

    if (showFaceConsent) {
        AlertDialog(
            onDismissRequest = { showFaceConsent = false },
            title = { Text("Face ID consent") },
            text = {
                Text(
                    "To create your account, FaceConnect will:\n\n" +
                        "• Use your camera to scan your face (front, right, left and a blink check).\n" +
                        "• Turn the scan into a 3D face template, encrypt it and store it on this phone.\n" +
                        "• Keep one small front-view picture as your profile photo. Other scan images are discarded.\n" +
                        "• Use the template for Face ID and — only if you turn it on — to let other users " +
                        "find your profile with the lens.\n\n" +
                        "You can withdraw consent and have your face data deleted later."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFaceConsent = false
                    viewModel.edit { copy(faceLoginConsent = true) }
                    if (viewModel.canStartFaceScan()) onScanFace()
                }) { Text("I agree, scan my face") }
            },
            dismissButton = { TextButton(onClick = { showFaceConsent = false }) { Text("Cancel") } }
        )
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create account") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Face ID first. Tapping shows the consent before the camera opens.
            FaceScanButton(
                thumbnail = state.faceThumbnail,
                scanned = state.faceScanned,
                enabled = enabled,
                onClick = {
                    if (state.faceLoginConsent && viewModel.canStartFaceScan()) onScanFace()
                    else showFaceConsent = true
                }
            )
            Spacer(Modifier.height(24.dp))

            // 2. Required details
            RequiredProfileFields(form = state.form, onChange = viewModel::onFormChange, enabled = enabled)

            SectionTitle("Account", "Required")
            FormField(
                state.username, { v -> viewModel.edit { copy(username = v.lowercase().trim()) } },
                "Username *", Icons.Outlined.Person, enabled
            )
            FormField(
                state.password, { v -> viewModel.edit { copy(password = v) } }, "Password * (8+ characters)",
                Icons.Outlined.Lock, enabled, keyboardType = KeyboardType.Password, isPassword = true
            )
            FormField(
                state.confirmPassword, { v -> viewModel.edit { copy(confirmPassword = v) } }, "Confirm password *",
                Icons.Outlined.Lock, enabled, keyboardType = KeyboardType.Password, isPassword = true
            )

            // 3. Optional details
            OptionalProfileFields(form = state.form, onChange = viewModel::onFormChange, enabled = enabled)

            Spacer(Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Consent", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    ConsentRow(
                        checked = state.personalInfoConsent,
                        onCheckedChange = { v -> viewModel.edit { copy(personalInfoConsent = v) } },
                        title = "Personal information consent (required)",
                        description = "I agree that FaceConnect stores the personal details I entered above and shows " +
                            "them on my profile to other FaceConnect users — including date of birth, gender, " +
                            "relationship, partner, city, hometown and social links if I filled them in. " +
                            "I can edit or delete them, or withdraw this consent, later.",
                        enabled = enabled
                    )
                    ConsentRow(
                        checked = state.faceSearchConsent,
                        onCheckedChange = { v -> viewModel.edit { copy(faceSearchConsent = v) } },
                        title = "Let other users find my profile by face scan",
                        description = "Optional. If on, anyone who scans your face with the lens can open your " +
                            "profile and see everything on it. Only people who turn this on can be found.",
                        enabled = enabled
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            ConsentRow(
                checked = state.acceptTerms,
                onCheckedChange = { v -> viewModel.edit { copy(acceptTerms = v) } },
                title = "I agree to the Terms and Privacy Policy",
                description = "Required to create an account.",
                enabled = enabled
            )

            AnimatedVisibility(visible = state.error != null) {
                Text(
                    state.error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(20.dp))
            GradientButton(text = "Create account", loading = state.isLoading, onClick = viewModel::signUp)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The face-scan circle. Tap → consent → camera → guided scan. */
@Composable
private fun FaceScanButton(thumbnail: Bitmap?, scanned: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(128.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(BorderStroke(3.dp, if (scanned) Green else MaterialTheme.colorScheme.primary), CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = "Your face scan",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Outlined.Face, contentDescription = "Scan your face",
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (scanned) "Face ID added ✓" else "Tap to add Face ID *",
            style = MaterialTheme.typography.titleSmall,
            color = if (scanned) Green else MaterialTheme.colorScheme.onSurface
        )
        Text(
            if (scanned) "This picture becomes your profile photo · tap to scan again"
            else "Front, right, left and a blink check",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ConsentRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    description: String,
    enabled: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Start
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
