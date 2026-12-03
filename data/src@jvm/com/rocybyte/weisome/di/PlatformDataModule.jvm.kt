package com.rocybyte.weisome.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.rocybyte.weisome.repository.article.ArticleLayoutRepo
import com.rocybyte.weisome.repository.article.ArticleLayoutRepository
import com.rocybyte.weisome.repository.article.ArticleRepo
import com.rocybyte.weisome.repository.article.ArticleRepository
import com.rocybyte.weisome.repository.article.WechatArticleRepo
import com.rocybyte.weisome.repository.article.WechatArticleRepository
import com.rocybyte.weisome.repository.article.writeDesktopHtml
import com.rocybyte.weisome.repository.code.CodeHighlightRepo
import com.rocybyte.weisome.repository.code.CodeHighlightRepository
import com.rocybyte.weisome.repository.settings.DisplaySettingsRepo
import com.rocybyte.weisome.repository.settings.DisplaySettingsRepository
import com.rocybyte.weisome.repository.window.WindowStateRepo
import com.rocybyte.weisome.repository.window.WindowStateRepository
import com.rocybyte.weisome.storage.article.ArticleDao
import com.rocybyte.weisome.storage.article.ArticleLayoutStorage
import com.rocybyte.weisome.storage.article.ArticleLayoutStore
import com.rocybyte.weisome.storage.article.WeisomeDatabase
import com.rocybyte.weisome.storage.article.WeisomeDatabaseMigrations
import com.rocybyte.weisome.storage.settings.DisplaySettingsStorage
import com.rocybyte.weisome.storage.settings.DisplaySettingsStore
import com.rocybyte.weisome.storage.settings.WindowControlsPositionStorage
import com.rocybyte.weisome.storage.settings.WindowControlsPositionStore
import com.rocybyte.weisome.storage.window.WindowStateStorage
import com.rocybyte.weisome.storage.window.WindowStateStore
import com.rocybyte.weisome.storage.window.settingsDataStore
import java.io.File
import org.koin.dsl.module

val platformDataModule = module {
    single<DataStore<Preferences>> { settingsDataStore }
    single<ArticleLayoutStore> { ArticleLayoutStorage(get()) }
    single<ArticleLayoutRepo> { ArticleLayoutRepository(get()) }
    single<DisplaySettingsStore> { DisplaySettingsStorage(get()) }
    single<DisplaySettingsRepo> { DisplaySettingsRepository(get()) }
    single<WindowControlsPositionStore> { WindowControlsPositionStorage(get()) }
    single<WindowStateStore> { WindowStateStorage(get()) }
    single<WindowStateRepo> { WindowStateRepository(get()) }
    single<CodeHighlightRepo> { CodeHighlightRepository() }
    single<WechatArticleRepo> { WechatArticleRepository(get(), ::writeDesktopHtml) }
    single<WeisomeDatabase> {
        Room.databaseBuilder<WeisomeDatabase>(
            File(System.getProperty("user.home"), ".weisome/articles.db").absolutePath,
        ).addMigrations(*WeisomeDatabaseMigrations)
            .setDriver(BundledSQLiteDriver()).build()
    }
    single<ArticleDao> { get<WeisomeDatabase>().articleDao() }
    single<ArticleRepo> { ArticleRepository(get()) }
}
