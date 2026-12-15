package com.rocybyte.weisome

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import com.rocybyte.weisome.generated.resources.Res
import com.rocybyte.weisome.generated.resources.app_name
import com.rocybyte.weisome.generated.resources.ic_app
import com.rocybyte.weisome.ui.WeiSomeApp
import com.rocybyte.weisome.ui.WeiSomeAppRoot
import com.rocybyte.weisome.widget.WindowControls
import com.rocybyte.weisome.window.SavedWindowState
import com.rocybyte.weisome.window.biz.WindowMode
import com.rocybyte.weisome.window.biz.WindowObservation
import com.rocybyte.weisome.window.biz.WindowStateViewModel
import java.awt.Dimension
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/** DESIGN.md `outline-variant` token, used for the floating window's self-drawn edge. */
private val WindowBorderColor = Color(0xFFC1C6D7)

/** Hosts the application-level ViewModel and creates the window after state restoration completes. */
@Composable
internal fun ApplicationScope.WeiSomeApplication() {
    WeiSomeAppRoot {
        val viewModel = koinViewModel<WindowStateViewModel>()
        val uiState by viewModel.uiState.collectAsState()

        if (uiState.isLoaded) {
            val initialState = remember(uiState.restoredState) {
                uiState.restoredState?.let { savedState ->
                    val (workAreas, defaultWorkArea) = currentScreenWorkAreas()
                    savedState.clampToVisibleScreen(workAreas, defaultWorkArea)
                }
            }
            WeiSomeWindow(initialState, viewModel)
        }
    }
}

/** Creates the desktop window and forwards platform window changes to the ViewModel. */
@Composable
private fun ApplicationScope.WeiSomeWindow(
    initialState: SavedWindowState?,
    viewModel: WindowStateViewModel,
) {
    val windowState = if (initialState == null) {
        rememberWindowState(
            width = MinimumWindowWidth.dp,
            height = MinimumWindowHeight.dp,
        )
    } else {
        rememberWindowState(
            placement = if (initialState.isMaximized) {
                WindowPlacement.Maximized
            } else {
                WindowPlacement.Floating
            },
            isMinimized = false,
            position = WindowPosition(initialState.x.dp, initialState.y.dp),
            width = initialState.width.dp,
            height = initialState.height.dp,
        )
    }
    val coroutineScope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(windowState, viewModel) {
        snapshotFlow { windowState.toObservation() }
            .collect(viewModel::onWindowChanged)
    }

    val closeApplication = {
        if (!isClosing) {
            isClosing = true
            coroutineScope.launch {
                viewModel.flush()
                exitApplication()
            }
        }
    }
    val toggleMaximized = {
        windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
            WindowPlacement.Floating
        } else {
            WindowPlacement.Maximized
        }
    }

    Window(
        onCloseRequest = closeApplication,
        state = windowState,
        icon = painterResource(Res.drawable.ic_app),
        title = stringResource(Res.string.app_name),
        undecorated = true,
        transparent = true,
    ) {
        DisposableEffect(window) {
            window.minimumSize = Dimension(MinimumWindowWidth, MinimumWindowHeight)
            onDispose {}
        }
        // 无边框窗口自绘圆角；透明窗口无法绘制窗外投影，阴影省略。
        // 浮动态沿圆角画 1dp outline-variant 边框，便于在桌面背景中辨认窗口边界；最大化时省略（与预览一致）。
        val isMaximized = windowState.placement == WindowPlacement.Maximized
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (isMaximized) {
                        Modifier
                    } else {
                        Modifier.border(1.dp, WindowBorderColor, RoundedCornerShape(16.dp))
                    },
                ),
        ) {
            WeiSomeApp(
                windowControls = WindowControls(
                    maximized = { windowState.placement == WindowPlacement.Maximized },
                    onClose = closeApplication,
                    onMinimize = { windowState.isMinimized = true },
                    onToggleMaximized = toggleMaximized,
                ),
            )
        }
        if (java.lang.Boolean.getBoolean("weisome.startup.training")) {
            LaunchedEffect(Unit) {
                delay(3_000)
                exitApplication()
            }
        }
    }
}

/** Converts Compose Desktop window state into a platform-independent observation. */
internal fun WindowState.toObservation(): WindowObservation {
    val x = position.x.value
    val y = position.y.value
    val width = size.width.value
    val height = size.height.value
    val hasValidBounds = position.isSpecified &&
        size.width.isSpecified &&
        size.height.isSpecified &&
        x.isFinite() &&
        y.isFinite() &&
        width.isFinite() &&
        height.isFinite() &&
        width > 0f &&
        height > 0f

    return WindowObservation(
        mode = placement.toWindowMode(),
        isMinimized = isMinimized,
        bounds = if (hasValidBounds) {
            SavedWindowState(
                x = x.roundToInt(),
                y = y.roundToInt(),
                width = width.roundToInt(),
                height = height.roundToInt(),
                isMaximized = false,
            )
        } else {
            null
        },
    )
}

/** Maps a Compose Desktop placement to the shared window mode. */
internal fun WindowPlacement.toWindowMode(): WindowMode = when (this) {
    WindowPlacement.Floating -> WindowMode.Floating
    WindowPlacement.Maximized -> WindowMode.Maximized
    WindowPlacement.Fullscreen -> WindowMode.Fullscreen
}
