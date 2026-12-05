package com.rocybyte.weisome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.rocybyte.weisome.navigation.ArticleHomeRoute
import com.rocybyte.weisome.navigation.SettingsRoute
import com.rocybyte.weisome.navigation.WechatArticleRoute
import com.rocybyte.weisome.page.article.ArticleHomePage
import com.rocybyte.weisome.page.article.WechatArticlePage
import com.rocybyte.weisome.page.settings.SettingsPage
import com.rocybyte.weisome.page.settings.biz.SettingsViewModel
import com.rocybyte.weisome.page.settings.biz.selectedTextScale
import com.rocybyte.weisome.page.settings.biz.selectedUiScale
import com.rocybyte.weisome.widget.PlatformWindowDraggableArea
import com.rocybyte.weisome.widget.WindowControls
import com.rocybyte.weisome.widget.WindowTitleBar
import com.rocybyte.weisome.widget.WeiSomeCircularProgressIndicator
import com.rocybyte.weisome.widget.rememberDemoWindowControls
import com.rocybyte.weisome.widget.WeiSomeSnackbarHost
import com.rocybyte.weisome.widget.WeiSomeSnackbarState
import com.rocybyte.weisome.widget.LocalWeiSomeSnackbar
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.compose.viewmodel.koinViewModel

private val navigationStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(ArticleHomeRoute::class, ArticleHomeRoute.serializer())
            subclass(WechatArticleRoute::class, WechatArticleRoute.serializer())
            subclass(SettingsRoute::class, SettingsRoute.serializer())
        }
    }
}

/** Renders WeiSome with the shared title bar; hosts supply window actions via [windowControls]. */
@Composable
fun WeiSomeApp(
    fontFamily: FontFamily = FontFamily.SansSerif,
    windowControls: WindowControls = rememberDemoWindowControls(),
) {
    val settingsViewModel = koinViewModel<SettingsViewModel>()
    val textScaleState by settingsViewModel.textScaleState.collectAsState()
    val uiScaleState by settingsViewModel.uiScaleState.collectAsState()
    val windowControlsPosition by settingsViewModel.windowControlsPosition.collectAsState()
    val systemDensity = LocalDensity.current
    val backStack = rememberNavBackStack(navigationStateConfiguration, ArticleHomeRoute)

    val textScale = selectedTextScale(systemDensity.density, textScaleState.userScale)
    val uiScale = selectedUiScale(uiScaleState.userScale)

    WeiSomeTheme(textScale = textScale, uiScale = uiScale, fontFamily = fontFamily) {
        Column(modifier = Modifier.fillMaxSize().background(WeiSomeColors.background)) {
            PlatformWindowDraggableArea(onDoubleClick = windowControls.onToggleMaximized) {
                WindowTitleBar(
                    maximized = windowControls.maximized(),
                    controlsPosition = windowControlsPosition,
                    onClose = windowControls.onClose,
                    onMinimize = windowControls.onMinimize,
                    onToggleMaximized = windowControls.onToggleMaximized,
                )
            }

            if (!textScaleState.isLoaded || !uiScaleState.isLoaded) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    WeiSomeCircularProgressIndicator()
                }
                return@Column
            }

            val snackbarState = remember { WeiSomeSnackbarState() }
            CompositionLocalProvider(LocalWeiSomeSnackbar provides snackbarState) {
                Box(modifier = Modifier.fillMaxSize()) {
                    NavDisplay(
                        backStack = backStack,
                        onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        entryProvider = entryProvider {
                            entry<ArticleHomeRoute> {
                                ArticleHomePage(
                                    onOpenArticle = { id -> backStack.add(WechatArticleRoute(id)) },
                                    onOpenSettings = {
                                        if (backStack.lastOrNull() != SettingsRoute) {
                                            backStack.add(SettingsRoute)
                                        }
                                    },
                                )
                            }
                            entry<WechatArticleRoute> { route ->
                                WechatArticlePage(
                                    articleId = route.articleId,
                                    onBack = { backStack.removeLastOrNull() },
                                )
                            }
                            entry<SettingsRoute> {
                                SettingsPage(
                                    textState = textScaleState,
                                    uiState = uiScaleState,
                                    selectedTextScale = textScale,
                                    systemDensity = systemDensity,
                                    windowControlsPosition = windowControlsPosition,
                                    onTextScaleChanged = settingsViewModel::previewTextScale,
                                    onTextScaleChangeFinished = settingsViewModel::savePreviewedTextScale,
                                    onResetTextScale = settingsViewModel::resetTextScale,
                                    onUiScaleChanged = settingsViewModel::previewUiScale,
                                    onUiScaleChangeFinished = settingsViewModel::applyPreviewedUiScale,
                                    onResetUiScale = settingsViewModel::resetUiScale,
                                    onWindowControlsSelected = settingsViewModel::setWindowControlsPosition,
                                    onBack = { backStack.removeLastOrNull() },
                                )
                            }
                        },
                    )
                    WeiSomeSnackbarHost(
                        state = snackbarState,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}
