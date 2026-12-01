@file:OptIn(ExperimentalMaterial3Api::class)

package com.faceconnect.app.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.faceconnect.app.presentation.theme.BrandGradient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.SuggestionChip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.faceconnect.app.domain.model.FaceSearchOutcome
import com.faceconnect.app.domain.model.User
import com.faceconnect.app.presentation.components.Avatar

@Composable
fun HomeScreen(
    onUserClick: (String) -> Unit,
    onLensClick: () -> Unit,
    onMyProfileClick: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            HomeTopBar(
                search = state.search,
                viewModel = viewModel,
                onLensClick = onLensClick,
                me = state.me,
                onProfileClick = { state.me?.let { onMyProfileClick(it.id) } }
            )
        },
        floatingActionButton = {
            if (state.mode != HomeMode.FACE) {
                ExtendedFloatingActionButton(
                    onClick = onLensClick,
                    icon = { Icon(Icons.Outlined.CameraAlt, contentDescription = null) },
                    text = { Text("Scan a face") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                state.mode == HomeMode.EMPTY -> EmptyHome()

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        if (state.mode == HomeMode.FACE) {
                            FaceResultsHeader(state.faceOutcome, onClear = viewModel::clearFaceResults)
                        } else {
                            Text(
                                if (state.search.isUsernameMode) "Usernames (${state.items.size})"
                                else "Results (${state.items.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    if (state.items.isEmpty() && state.mode == HomeMode.TEXT) {
                        item {
                            Text(
                                "No one matches this search. Try removing a filter.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(state.items, key = { it.user.id }) { item ->
                        UserCard(item = item, onClick = { onUserClick(item.user.id) })
                    }
                }
            }
        }
    }
}

/** Search bar + lens (face search) + profile button, with filter chips underneath. */
@Composable
private fun HomeTopBar(
    search: SearchInput,
    viewModel: HomeViewModel,
    onLensClick: () -> Unit,
    me: User?,
    onProfileClick: () -> Unit
) {
    val active = search.activeFilter
    Surface(
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                if (me != null) "Hi, ${me.firstName} 👋" else "Hi 👋",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Who are you looking for?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search.currentText,
                    onValueChange = viewModel::onSearchTextChange,
                    placeholder = {
                        Text(
                            if (active != null) "${active.field.label}: ${active.field.hint}"
                            else "Name, @username, / for filters",
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        if (active != null) {
                            Text(
                                active.field.label.take(3),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(Icons.Outlined.Search, contentDescription = null)
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = onLensClick) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = "Search by face")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.commit() }),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Avatar(
                    name = me?.fullName ?: "?",
                    photo = me?.profilePhoto,
                    size = 44.dp,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onProfileClick)
                )
            }

            // Active filter chips: tap to edit, ✕ to remove, "+" to add another.
            if (search.filters.isNotEmpty() || search.base.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (search.filters.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = search.active == null,
                                onClick = viewModel::commit,
                                label = {
                                    Text(
                                        if (search.base.isBlank()) "Name: any"
                                        else if (search.isUsernameMode) "Username: ${search.base.trim().drop(1)}"
                                        else "Name: ${search.base.trim()}"
                                    )
                                }
                            )
                        }
                    }
                    itemsIndexed(search.filters) { index, filter ->
                        InputChip(
                            selected = search.active == index,
                            onClick = { viewModel.editFilter(index) },
                            label = { Text("${filter.field.label}: ${filter.value.ifBlank { "…" }}") },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove ${filter.field.label}",
                                    modifier = Modifier.size(16.dp).clickable { viewModel.removeFilter(index) }
                                )
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = viewModel::openPicker,
                            label = { Text("Filter") },
                            leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        AssistChip(onClick = viewModel::clearSearch, label = { Text("Clear all") })
                    }
                }
            }

            // Quick values for Gender / Relationship
            if (active != null && active.field.options.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(active.field.options) { option ->
                        SuggestionChip(onClick = { viewModel.setActiveValue(option) }, label = { Text(option) })
                    }
                }
            }

            // The "/" filter list
            if (search.pickerOpen) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Filter by", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::closePicker) { Text("Close") }
                }
                val used = search.filters.map { it.field }.toSet()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SearchField.entries.filter { it !in used }) { field ->
                        AssistChip(onClick = { viewModel.addFilter(field) }, label = { Text(field.label) })
                    }
                }
            }
        }
    }
}

@Composable
private fun FaceResultsHeader(outcome: FaceSearchOutcome?, onClear: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Face, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Face match", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onClear) { Text("Clear") }
        }
        if (outcome == null) return@Column
        if (outcome.matches.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("No match found", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        if (outcome.searchedFaces == 0)
                            "No one has turned on \"Let other users find my profile by face scan\" yet."
                        else
                            "This face doesn't match anyone who can be found by face. " +
                                "Try again in good, even light, a little closer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun UserCard(item: HomeItem, onClick: () -> Unit) {
    val user = item.user
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(user.fullName, size = 56.dp, photo = user.profilePhoto)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    user.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    "@${user.username}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                (user.status ?: user.occupation)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyHome() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BrandGradient)
                .padding(20.dp)
        ) {
            Column {
                Icon(Icons.Outlined.PersonSearch, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(8.dp))
                Text("Find anyone in seconds", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    "Search by name or details, or scan a face with the camera.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("How to search", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        TipRow(Icons.Outlined.Search, "Type a first name", "e.g. Shoaib")
        TipRow(Icons.Outlined.AlternateEmail, "Type @ for usernames", "e.g. @sohaib")
        TipRow(Icons.Outlined.FilterList, "Type / to add filters", "surname, date of birth, occupation, city…")
        TipRow(Icons.Outlined.CameraAlt, "Scan a face", "point the camera at someone for 3 seconds")
        Spacer(Modifier.height(88.dp)) // room for the floating button
    }
}

@Composable
private fun TipRow(icon: ImageVector, title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
