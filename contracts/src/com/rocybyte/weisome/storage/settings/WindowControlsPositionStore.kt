package com.rocybyte.weisome.storage.settings

import com.rocybyte.weisome.settings.WindowControlsPosition
import kotlinx.coroutines.flow.Flow

/** Persists the window title-bar button position. */
interface WindowControlsPositionStore {
    /** The platform-convention position used before anything is persisted. */
    val platformDefaultPosition: WindowControlsPosition

    /** Observes the current position, emitting updates on every write. */
    val windowControlsPosition: Flow<WindowControlsPosition>

    /** Writes a new position. */
    suspend fun save(position: WindowControlsPosition)
}
