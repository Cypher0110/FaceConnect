@file:OptIn(ExperimentalMaterial3Api::class)

package com.faceconnect.app.presentation.profile

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.faceconnect.app.domain.model.User
import com.faceconnect.app.presentation.components.Avatar
import com.faceconnect.app.presentation.components.rememberPhoto
import com.faceconnect.app.presentation.theme.BrandGradient
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.loggedOut) { if (state.loggedOut) onLoggedOut() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isMe) "My profile" else "Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.isMe) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings & privacy")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val user = state.user
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                user == null -> Text(
                    "This user doesn't exist or was removed.",
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> ProfileContent(
                    user = user,
                    isMe = state.isMe,
                    likeCount = state.likeCount,
                    likedByMe = state.likedByMe,
                    onLike = viewModel::toggleLike,
                    onEdit = onEditProfile,
                    onLogout = viewModel::logout
                )
            }
        }
    }
}

@Composable
private fun ProfileContent(
    user: User,
    isMe: Boolean,
    likeCount: Int,
    likedByMe: Boolean,
    onLike: () -> Unit,
    onEdit: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Wikipedia-style infobox
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(BrandGradient)
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    user.fullName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(12.dp))
                ProfilePhoto(user)
                Spacer(Modifier.height(8.dp))
                Text(
                    "@${user.username}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                user.status?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "“$it”",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(12.dp))

                // Like · Share · Edit
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isMe) {
                        AssistChip(
                            onClick = {},
                            label = { Text(likeLabel(likeCount)) },
                            leadingIcon = { Icon(Icons.Filled.Favorite, null, tint = LikeRed, modifier = Modifier.size(18.dp)) }
                        )
                    } else {
                        FilterChip(
                            selected = likedByMe,
                            onClick = onLike,
                            label = { Text(if (likedByMe) "Liked · $likeCount" else "Like · $likeCount") },
                            leadingIcon = {
                                Icon(
                                    if (likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (likedByMe) "Unlike" else "Like",
                                    tint = LikeRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    AssistChip(
                        onClick = { shareProfile(context, user) },
                        label = { Text("Share") },
                        leadingIcon = { Icon(Icons.Outlined.Share, null, modifier = Modifier.size(18.dp)) }
                    )
                    if (isMe) {
                        AssistChip(
                            onClick = onEdit,
                            label = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()

                // Every field the user filled in. Empty fields are not shown.
                InfoRow("Name", user.fullName)
                user.dateOfBirth?.let { InfoRow("Born", formatBorn(it)) }
                user.gender?.let { InfoRow("Gender", it.label) }
                user.occupation?.let { InfoRow("Occupation", it) }
                user.workplace?.let { InfoRow("Works at", it) }
                user.education?.let { InfoRow("Education", it) }
                user.relationshipStatus?.let { InfoRow("Relationship", it.label) }
                val partnerLabel = user.relationshipStatus?.partnerLabel
                if (partnerLabel != null && user.partnerName != null) InfoRow(partnerLabel, user.partnerName)
                user.currentCity?.let { InfoRow("Lives in", it) }
                user.hometown?.let { InfoRow("Hometown", it) }
                user.languages?.let { InfoRow("Languages", it) }
                user.interests?.let { InfoRow("Interests", it) }
                user.bio?.let { InfoRow("About", it) }
                user.website?.let { site ->
                    LinkRow("Website", site.removePrefix("https://").removePrefix("http://"), withScheme(site))
                }
                user.instagram?.let { handle ->
                    LinkRow("Instagram", "@$handle", "https://instagram.com/$handle")
                }
                user.facebook?.let { fb ->
                    val url = if (fb.startsWith("http")) fb else "https://facebook.com/$fb"
                    LinkRow("Facebook", fb.removePrefix("https://").removePrefix("www."), url)
                }
                user.linkedin?.let { li ->
                    LinkRow("LinkedIn", li.removePrefix("https://").removePrefix("www."),
                        if (li.contains("linkedin.com")) withScheme(li) else "https://www.linkedin.com/in/$li")
                }
                user.twitter?.let { handle -> LinkRow("X (Twitter)", "@$handle", "https://x.com/$handle") }
                user.youtube?.let { yt ->
                    LinkRow("YouTube", yt.removePrefix("https://").removePrefix("www."),
                        if (yt.contains("youtube.com") || yt.contains("youtu.be")) withScheme(yt) else "https://www.youtube.com/@$yt")
                }
                user.email?.let { InfoRow("Email", it) }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProfilePhoto(user: User) {
    val image = rememberPhoto(user.profilePhoto)
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = user.fullName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .aspectRatio(4f / 5f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        Avatar(user.fullName, size = 140.dp)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(0.4f)
            )
            Spacer(Modifier.width(12.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.6f))
        }
        HorizontalDivider()
    }
}

/** A row whose value opens a link (Instagram, Facebook) in the app or browser. */
@Composable
private fun LinkRow(label: String, text: String, url: String) {
    val uriHandler = LocalUriHandler.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { runCatching { uriHandler.openUri(url) } }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(0.4f)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(0.6f)
            )
        }
        HorizontalDivider()
    }
}

private val LikeRed = Color(0xFFE53935)

private fun likeLabel(count: Int) = if (count == 1) "1 like" else "$count likes"

private fun withScheme(url: String) = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"

/** Opens Android's share sheet (WhatsApp, Instagram, SMS, copy…) with this profile. A web link comes with the backend. */
private fun shareProfile(context: Context, user: User) {
    val text = buildString {
        append("${user.fullName} (@${user.username}) on FaceConnect")
        user.occupation?.let { append(" · $it") }
        user.status?.let { append("\n“$it”") }
        append("\n\nFind me on FaceConnect — search @${user.username}")
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${user.fullName} on FaceConnect")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share profile"))
}


private fun formatBorn(dob: LocalDate): String {
    val age = Period.between(dob, LocalDate.now()).years
    return "${dob.format(DateFormat)} (age $age)"
}
