package com.rocybyte.weisome.graal

import androidx.compose.ui.window.application
import com.rocybyte.weisome.di.platformDataModule
import com.rocybyte.weisome.di.uiModule
import org.koin.core.context.startKoin

/** Starts the isolated Graal host with the existing shared UI and data bindings. */
fun main() {
    val koin = startKoin {
        modules(uiModule, platformDataModule)
        if (System.getProperty("weisome.graal.readyFile") != null) {
            allowOverride(true)
            modules(StartupBenchmark.bindings)
        }
    }
    val smokeMode = System.getProperty("weisome.graal.smoke")
    if (smokeMode != null) {
        try {
            runNativeSmoke(koin.koin, smokeMode)
            kotlin.system.exitProcess(0)
        } catch (error: Throwable) {
            error.printStackTrace()
            kotlin.system.exitProcess(1)
        }
    }
    application {
        WeiSomeApplication()
    }
}
