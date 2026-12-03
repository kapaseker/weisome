package com.rocybyte.weisome.page.settings.biz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rocybyte.weisome.repository.settings.DisplaySettingsRepo
import com.rocybyte.weisome.settings.DefaultUiScale
import com.rocybyte.weisome.settings.WindowControlsPosition
import com.rocybyte.weisome.settings.normalizeDisplayScale
import com.rocybyte.weisome.storage.settings.WindowControlsPositionStore
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class TextScaleUiState(
    val isLoaded: Boolean = false,
    val userScale: Float? = null,
    /** Scale being dragged; null means follow the applied value. */
    val previewScale: Float? = null,
    val loadFailed: Boolean = false,
    val saveFailed: Boolean = false,
)

data class UiScaleUiState(
    val isLoaded: Boolean = false,
    val userScale: Float? = null,
    val previewScale: Float = DefaultUiScale,
    val loadFailed: Boolean = false,
    val saveFailed: Boolean = false,
)

@OptIn(ExperimentalAtomicApi::class)
class SettingsViewModel(
    private val repository: DisplaySettingsRepo,
    private val windowControlsStore: WindowControlsPositionStore,
) : ViewModel() {
    private val _textScaleState = MutableStateFlow(TextScaleUiState())
    val textScaleState: StateFlow<TextScaleUiState> = _textScaleState.asStateFlow()
    private val _uiScaleState = MutableStateFlow(UiScaleUiState())
    val uiScaleState: StateFlow<UiScaleUiState> = _uiScaleState.asStateFlow()
    val windowControlsPosition: StateFlow<WindowControlsPosition> = windowControlsStore.windowControlsPosition
        .stateIn(viewModelScope, SharingStarted.Eagerly, windowControlsStore.platformDefaultPosition)
    private val textSaveMutex = Mutex()
    private val uiSaveMutex = Mutex()
    private val textSaveGeneration = AtomicLong(0)
    private val uiSaveGeneration = AtomicLong(0)

    init {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val settings = repository.load()
                _textScaleState.value = TextScaleUiState(
                    isLoaded = true,
                    userScale = settings.userTextScale,
                )
                _uiScaleState.value = UiScaleUiState(
                    isLoaded = true,
                    userScale = settings.userUiScale,
                    previewScale = selectedUiScale(settings.userUiScale),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _textScaleState.value = TextScaleUiState(isLoaded = true, loadFailed = true)
                _uiScaleState.value = UiScaleUiState(isLoaded = true, loadFailed = true)
            }
        }
    }

    /** Updates only the slider preview until the text-scale slider interaction finishes. */
    fun previewTextScale(scale: Float) {
        _textScaleState.update { state ->
            state.copy(previewScale = normalizeDisplayScale(scale), saveFailed = false)
        }
    }

    /** Applies and persists the currently previewed text scale. */
    fun savePreviewedTextScale() {
        val scale = _textScaleState.value.previewScale ?: return
        _textScaleState.update { state -> state.copy(userScale = scale, saveFailed = false) }
        persistTextScale(scale)
    }

    /** Restores the device-default text scale and removes its persisted override. */
    fun resetTextScale() {
        _textScaleState.update { state ->
            state.copy(userScale = null, previewScale = null, saveFailed = false)
        }
        persistTextScale(null)
    }

    /** Updates only the button preview until the UI-scale slider interaction finishes. */
    fun previewUiScale(scale: Float) {
        _uiScaleState.update { state ->
            state.copy(previewScale = normalizeDisplayScale(scale), saveFailed = false)
        }
    }

    /** Applies and persists the currently previewed UI scale. */
    fun applyPreviewedUiScale() {
        val scale = _uiScaleState.value.previewScale
        _uiScaleState.update { state -> state.copy(userScale = scale, saveFailed = false) }
        persistUiScale(scale)
    }

    /** Restores the neutral UI scale and removes its persisted override. */
    fun resetUiScale() {
        _uiScaleState.update { state ->
            state.copy(userScale = null, previewScale = DefaultUiScale, saveFailed = false)
        }
        persistUiScale(null)
    }

    /** Persists the title-bar window-button position; the store flow drives the UI back on failure. */
    fun setWindowControlsPosition(position: WindowControlsPosition) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                windowControlsStore.save(position)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The store flow keeps the last persisted value; no extra UI state is needed.
            }
        }
    }

    /** Serializes text-scale writes and suppresses failures from superseded requests. */
    private fun persistTextScale(scale: Float?) {
        val generation = textSaveGeneration.addAndFetch(1L)
        viewModelScope.launch(Dispatchers.Default) {
            textSaveMutex.withLock {
                if (generation != textSaveGeneration.load()) return@withLock
                try {
                    repository.saveUserTextScale(scale)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (generation == textSaveGeneration.load()) {
                        _textScaleState.update { state -> state.copy(saveFailed = true) }
                    }
                }
            }
        }
    }

    /** Serializes UI-scale writes and suppresses failures from superseded requests. */
    private fun persistUiScale(scale: Float?) {
        val generation = uiSaveGeneration.addAndFetch(1L)
        viewModelScope.launch(Dispatchers.Default) {
            uiSaveMutex.withLock {
                if (generation != uiSaveGeneration.load()) return@withLock
                try {
                    repository.saveUserUiScale(scale)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (generation == uiSaveGeneration.load()) {
                        _uiScaleState.update { state -> state.copy(saveFailed = true) }
                    }
                }
            }
        }
    }
}
