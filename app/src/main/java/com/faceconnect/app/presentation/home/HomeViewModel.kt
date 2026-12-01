package com.faceconnect.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceconnect.app.camera.FaceSearchSession
import com.faceconnect.app.domain.model.FaceSearchOutcome
import com.faceconnect.app.domain.model.User
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class HomeMode { EMPTY, TEXT, FACE }

data class HomeItem(val user: User)

data class HomeUiState(
    val isLoading: Boolean = true,
    val search: SearchInput = SearchInput(),
    val me: User? = null,
    val mode: HomeMode = HomeMode.EMPTY,
    val items: List<HomeItem> = emptyList(),
    val faceOutcome: FaceSearchOutcome? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    userRepository: UserRepository,
    authRepository: AuthRepository,
    private val faceSearchSession: FaceSearchSession
) : ViewModel() {

    private val search = MutableStateFlow(SearchInput())

    val uiState: StateFlow<HomeUiState> = combine(
        search, userRepository.observeUsers(), authRepository.currentUser, faceSearchSession.outcome
    ) { s, users, current, outcome ->
        // Read "me" from the database so profile edits (new photo, name) show immediately.
        val me = current?.let { c -> users.firstOrNull { it.id == c.id } ?: c }
        when {
            // Lens results take over the list until cleared.
            outcome != null -> HomeUiState(
                isLoading = false, search = s, me = me, mode = HomeMode.FACE, faceOutcome = outcome,
                items = outcome.matches.map { HomeItem(it.user) }
            )
            s.hasCriteria -> HomeUiState(
                isLoading = false, search = s, me = me, mode = HomeMode.TEXT,
                items = users.filter { s.matches(it) }.map { HomeItem(it) }
            )
            else -> HomeUiState(isLoading = false, search = s, me = me, mode = HomeMode.EMPTY)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Typing in the search box. A "/" opens the filter list instead of being typed. */
    fun onSearchTextChange(value: String) {
        val opensPicker = value.contains('/')
        val text = value.replace("/", "")
        search.update { s ->
            val updated = if (s.activeFilter != null) {
                s.copy(filters = s.filters.mapIndexed { i, f -> if (i == s.active) f.copy(value = text) else f })
            } else {
                s.copy(base = text)
            }
            if (opensPicker) updated.copy(pickerOpen = true) else updated
        }
        if (text.isNotBlank()) faceSearchSession.clear()
    }

    /** User picked a field from the "/" list: add a chip and start typing its value. */
    fun addFilter(field: SearchField) = search.update { s ->
        val filters = s.filters + SearchFilter(field)
        s.copy(filters = filters, active = filters.lastIndex, pickerOpen = false)
    }

    /** Tap a chip to edit its value. */
    fun editFilter(index: Int) = search.update { it.copy(active = index, pickerOpen = false) }

    fun removeFilter(index: Int) = search.update { s ->
        val filters = s.filters.filterIndexed { i, _ -> i != index }
        val current = s.active
        val active = when {
            current == null || current == index -> null
            current > index -> current - 1
            else -> current
        }
        s.copy(filters = filters, active = active)
    }

    /** Pick a ready-made value (Gender, Relationship) for the chip being typed. */
    fun setActiveValue(value: String) = search.update { s ->
        val i = s.active ?: return@update s
        s.copy(filters = s.filters.mapIndexed { idx, f -> if (idx == i) f.copy(value = value) else f }, active = null)
    }

    /** Enter / search key: finish the current chip and go back to the name box. */
    fun commit() = search.update { it.copy(active = null, pickerOpen = false) }

    fun openPicker() = search.update { it.copy(pickerOpen = true) }
    fun closePicker() = search.update { it.copy(pickerOpen = false) }

    fun clearSearch() = search.update { SearchInput() }

    fun clearFaceResults() = faceSearchSession.clear()

    override fun onCleared() {
        faceSearchSession.clear()
    }
}
