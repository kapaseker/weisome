package com.rocybyte.weisome.storage.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rocybyte.weisome.settings.WindowControlsPosition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Stores the title-bar button position, defaulting to the platform convention. */
internal class WindowControlsPositionStorage(
    private val dataStore: DataStore<Preferences>,
) : WindowControlsPositionStore {
    /** Windows keeps controls on the right; other platforms follow the macOS convention. */
    override val platformDefaultPosition: WindowControlsPosition =
        if (System.getProperty("os.name", "").contains("windows", ignoreCase = true)) {
            WindowControlsPosition.Right
        } else {
            WindowControlsPosition.Left
        }

    /** Emits the persisted position, falling back to the OS default for missing or unknown values. */
    override val windowControlsPosition: Flow<WindowControlsPosition> = dataStore.data
        .catch { emit(defaultPreferences()) }
        .map { preferences -> parsePosition(preferences[PositionKey]) }

    /** Persists the chosen position. */
    override suspend fun save(position: WindowControlsPosition) {
        dataStore.edit { preferences -> preferences[PositionKey] = position.name }
    }

    private fun parsePosition(stored: String?): WindowControlsPosition =
        WindowControlsPosition.entries.firstOrNull { it.name == stored } ?: platformDefaultPosition

    private companion object {
        val PositionKey = stringPreferencesKey("window_controls_position")

        /** Builds an empty preferences snapshot so a read failure still yields the default. */
        fun defaultPreferences(): Preferences = emptyPreferences()
    }
}
