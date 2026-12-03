package com.rocybyte.weisome.di

import com.rocybyte.weisome.page.article.biz.ArticleHomeViewModel
import com.rocybyte.weisome.page.article.biz.WechatArticleViewModel
import com.rocybyte.weisome.page.settings.biz.SettingsViewModel
import com.rocybyte.weisome.window.biz.WindowStateViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val uiModule = module {
    viewModel { WindowStateViewModel(get()) }
    viewModel { SettingsViewModel(get(), get()) }
    viewModel { ArticleHomeViewModel(get()) }
    viewModel { parameters -> WechatArticleViewModel(get(), get(), get(), parameters.get<String>(), parameters.get<String>()) }
}
