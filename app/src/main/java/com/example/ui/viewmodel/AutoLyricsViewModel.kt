package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.lyrics.AutoLyrics
import com.example.data.lyrics.AutoLyricsRepository
import com.example.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class AutoLyricsUiState(
    val loading: Boolean = false,
    val auto: AutoLyrics? = null,
    /** What the user typed themselves. Always wins over [auto] on screen. */
    val manualLyrics: String? = null,
    val translating: Boolean = false,
    val translation: List<String>? = null,
    val showTranslation: Boolean = false,
    val translationMessage: String? = null,
    val message: String? = null,
    val showSearch: Boolean = false,
    val searchTitle: String = "",
    val searchArtist: String = ""
) {
    val hasManual: Boolean get() = !manualLyrics.isNullOrBlank()
}

/**
 * State holder for the automatic-lyrics screen.
 *
 * Separate from [MusicViewModel] on purpose: the player screen is being redesigned
 * in another change, and this screen should not fight with it.
 */
class AutoLyricsViewModel(
    application: Application,
    private val song: Song,
    private val initialManualLyrics: String?
) : AndroidViewModel(application) {

    private val repository = AutoLyricsRepository(application)

    private val _state = MutableStateFlow(
        AutoLyricsUiState(
            manualLyrics = initialManualLyrics,
            searchTitle = song.title,
            searchArtist = song.artist
        )
    )
    val state: StateFlow<AutoLyricsUiState> = _state.asStateFlow()

    // One job and one generation counter per kind of work. A slow answer for lyrics
    // the user has already replaced must never land on the new lyrics, and tapping
    // translate twice must not send (and pay for) the same request twice.
    private var refreshJob: Job? = null
    private var translateJob: Job? = null
    private var generation = 0

    init {
        // A user who already typed lyrics does not need us to spend a network call.
        if (initialManualLyrics.isNullOrBlank()) {
            refresh()
        } else {
            _state.update { it.copy(loading = false) }
        }
    }

    fun refresh(
        force: Boolean = false,
        title: String? = null,
        artist: String? = null
    ) {
        val myGeneration = ++generation
        translateJob?.cancel()
        refreshJob?.cancel()
        _state.update {
            it.copy(
                loading = true,
                translating = false,
                message = null,
                translation = null,
                showTranslation = false,
                translationMessage = null
            )
        }
        refreshJob = viewModelScope.launch {
            val result = repository.load(song, title, artist, force)
            if (myGeneration != generation) return@launch
            _state.update { current ->
                current.copy(
                    loading = false,
                    auto = result,
                    message = result.message
                )
            }
        }
    }

    fun searchAgain() {
        val title = _state.value.searchTitle.trim()
        val artist = _state.value.searchArtist.trim()
        if (title.isBlank()) {
            _state.update { it.copy(message = "اكتب اسم الأغنية الأول") }
            return
        }
        refresh(force = true, title = title, artist = artist)
    }

    fun clearSavedAndSearch() {
        viewModelScope.launch {
            repository.clearCache(song.id)
            refresh(force = true)
        }
    }

    fun translate() {
        if (_state.value.translating) return
        val current = _state.value
        val lines = current.manualLyrics
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toList()
            ?.takeIf { it.isNotEmpty() }
            ?: current.auto?.displayLines.orEmpty()

        if (lines.isEmpty()) {
            _state.update { it.copy(translationMessage = "مفيش كلام أترجمه") }
            return
        }

        val myGeneration = generation
        val autoAtStart = current.auto
        val manualAtStart = current.manualLyrics
        _state.update { it.copy(translating = true, translationMessage = null) }
        translateJob = viewModelScope.launch {
            val result = if (autoAtStart != null && manualAtStart.isNullOrBlank()) {
                repository.translate(song, autoAtStart, lines)
            } else {
                repository.translatePlain(lines)
            }
            if (myGeneration != generation) return@launch
            _state.update {
                it.copy(
                    translating = false,
                    translation = result.lines.takeIf { translated -> translated.isNotEmpty() },
                    showTranslation = result.lines.isNotEmpty(),
                    translationMessage = result.message
                )
            }
        }
    }

    fun toggleTranslation() {
        val current = _state.value
        if (current.translation.isNullOrEmpty()) {
            translate()
        } else {
            _state.update { it.copy(showTranslation = !it.showTranslation) }
        }
    }

    fun onManualLyricsSaved(text: String) {
        generation++
        translateJob?.cancel()
        _state.update {
            it.copy(
                manualLyrics = text.takeIf { value -> value.isNotBlank() },
                translating = false,
                showTranslation = false,
                translation = null,
                translationMessage = null
            )
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null, translationMessage = null) }
    }

    /** Opens the name/artist fields, and closes them again on the second tap. */
    fun toggleSearchFields() {
        _state.update { it.copy(showSearch = !it.showSearch) }
    }

    fun updateSearchTitle(value: String) {
        _state.update { it.copy(searchTitle = value) }
    }

    fun updateSearchArtist(value: String) {
        _state.update { it.copy(searchArtist = value) }
    }

    companion object {
        fun factory(song: Song, manualLyrics: String?): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as Application
                    AutoLyricsViewModel(app, song, manualLyrics)
                }
            }
    }
}
