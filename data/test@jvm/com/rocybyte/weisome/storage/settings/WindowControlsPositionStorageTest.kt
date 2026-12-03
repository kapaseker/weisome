package com.rocybyte.weisome.storage.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rocybyte.weisome.settings.WindowControlsPosition
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowControlsPositionStorageTest {
    @Test
    /** Verifies the flow starts at the platform default and round-trips saved positions. */
    fun `position round trips with platform default`() = withPreferences { storage, dataStore ->
        assertEquals(storage.platformDefaultPosition, storage.windowControlsPosition.first())

        val other = if (storage.platformDefaultPosition == WindowControlsPosition.Left) {
            WindowControlsPosition.Right
        } else {
            WindowControlsPosition.Left
        }
        storage.save(other)
        assertEquals(other, storage.windowControlsPosition.first())

        storage.save(storage.platformDefaultPosition)
        assertEquals(
            storage.platformDefaultPosition,
            storage.windowControlsPosition.first(),
            "Expected ${storage.platformDefaultPosition} after saving the platform default",
        )
        assertEquals(
            storage.platformDefaultPosition.name,
            dataStore.data.first()[stringPreferencesKey("window_controls_position")],
        )
    }

    @Test
    /** Verifies an unknown persisted value falls back to the platform default. */
    fun `unknown stored value falls back to default`() = withPreferences { storage, dataStore ->
        dataStore.edit { it[stringPreferencesKey("window_controls_position")] = "Center" }

        assertEquals(storage.platformDefaultPosition, storage.windowControlsPosition.first())
    }

    /** Runs a storage assertion against an isolated temporary Preferences DataStore. */
    private fun withPreferences(
        test: suspend (WindowControlsPositionStorage, DataStore<Preferences>) -> Unit,
    ) = runBlocking {
        val directory = Files.createTempDirectory("weisome-window-controls-test").toFile()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dataStore = createDataStore(directory, scope)

        try {
            test(WindowControlsPositionStorage(dataStore), dataStore)
        } finally {
            scope.cancel()
            directory.deleteRecursively()
        }
    }

    /** Creates the file-backed Preferences DataStore used by a storage test. */
    private fun createDataStore(
        directory: File,
        scope: CoroutineScope,
    ): DataStore<Preferences> = DataStoreFactory.create(
        storage = OkioStorage(
            fileSystem = FileSystem.SYSTEM,
            serializer = PreferencesSerializer,
            producePath = { directory.resolve("test.preferences_pb").absolutePath.toPath() },
        ),
        scope = scope,
    )
}
