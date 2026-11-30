package com.alphabot.app.di

import com.alphabot.app.ai_engine.LlamaBridge
import com.alphabot.app.ai_engine.ModelInstaller
import com.alphabot.app.presentation.MainViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { LlamaBridge() }
    single { ModelInstaller(androidContext()) }
    viewModel { MainViewModel(get(), get()) }
}
