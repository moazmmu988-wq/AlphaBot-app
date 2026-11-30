package com.alphabot.app.di

import com.alphabot.app.ai_engine.ChatEngine
import com.alphabot.app.ai_engine.LlamaBridge
import com.alphabot.app.ai_engine.ModelInstaller
import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.presentation.MainViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { LlamaBridge() }
    single { EgyptianDictionary(androidContext()) }
    single { ModelInstaller(androidContext()) }
    single { ChatEngine(get(), get()) }
    viewModel { MainViewModel(get(), get(), get()) }
}
