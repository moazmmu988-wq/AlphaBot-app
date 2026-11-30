package com.alphabot.app

import android.app.Application
import com.alphabot.app.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class AlphaBotApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@AlphaBotApp)
            modules(appModule)
        }
    }
}
