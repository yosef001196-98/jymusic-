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
    val needsKey: Boolean = false,
    val showSearch: Boolean = false,
    val searchTitle: String = "",
    val searchArtist: String = "",
    val translationEngine: String = ""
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
            searchArtist = song.artist,
            translationEngine = repository.groqModel
        )
    )
    val state: StateFlow<AutoLyricsUiState> = _state.asStateFlow()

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
        _state.update {
            it.copy(
                loading = true,
                message = null,
                translation = null,
                showTranslation = false,
                translationMessage = null
            )
        }
        viewModelScope.launch {
            val result = repository.load(song, title, artist, force)
            _state.update { current ->
                current.copy(
                    loading = false,
                    auto = result,
                    message = result.message,
                    needsKey = false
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
        if (!repository.hasGroqKey()) {
            _state.update {
                it.copy(
                    needsKey = true,
                    translationMessage = "الترجمة محتاجة مفتاح Groq مجاني، حطه تحت"
                )
            }
            return
        }

        _state.update { it.copy(translating = true, translationMessage = null, needsKey = false) }
        viewModelScope.launch {
            val auto = _state.value.auto
            val result = if (auto != null && _state.value.manualLyrics.isNullOrBlank()) {
                repository.translate(song, auto, lines)
            } else {
                // Lyrics the user typed are not cached: they can change at any moment.
                repository.translatePlain(lines)
            }
            _state.update {
                it.copy(
                    translating = false,
                    translation = result.lines.takeIf { translated -> translated.isNotEmpty() },
                    showTranslation = result.lines.isNotEmpty(),
                    translationMessage = result.message,
                    needsKey = !result.ok && !repository.hasGroqKey()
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

    fun saveGroqKey(key: String, model: String) {
        repository.groqApiKey = key
        if (model.isNotBlank()) repository.groqModel = model
        _state.update {
            it.copy(
                needsKey = false,
                translationMessage = "اتحفظ المفتاح",
                translationEngine = repository.groqModel
            )
        }
    }

    fun onManualLyricsSaved(text: String) {
        _state.update {
            it.copy(
                manualLyrics = text.takeIf { value -> value.isNotBlank() },
                showTranslation = false,
                translation = null,
                translationMessage = null
            )
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null, translationMessage = null) }
    }

    fun showSearchFields() {
        _state.update { it.copy(showSearch = true) }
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
