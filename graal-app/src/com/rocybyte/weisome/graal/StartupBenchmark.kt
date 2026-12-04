package com.rocybyte.weisome.graal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import com.rocybyte.weisome.page.article.biz.ArticleHomeViewModel
import java.awt.EventQueue
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Captures the actual home ViewModel only when the isolated benchmark is enabled. */
internal object StartupBenchmark {
    val home = CompletableDeferred<ArticleHomeViewModel>()
    val bindings = module {
        viewModel { ArticleHomeViewModel(get()).also { home.complete(it) } }
    }
}

/** Marks loaded home state after two Compose frame ticks and an AWT event-queue round trip. */
@Composable
internal fun StartupReadyProbe() {
    val path = System.getProperty("weisome.graal.readyFile") ?: return
    LaunchedEffect(path) {
        val model = StartupBenchmark.home.await()
        val state = model.uiState.first { it.isLoaded }
        withFrameNanos { }
        withFrameNanos { }
        EventQueue.invokeLater {
            File(path).writeText("READY articles=${state.articles.size}\n", Charsets.UTF_8)
        }
    }
}
