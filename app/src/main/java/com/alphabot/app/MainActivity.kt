package com.alphabot.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import com.alphabot.app.data.local.LocalStore
import com.alphabot.app.presentation.MainScreen
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val store: LocalStore by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ميزة 45: منع لقطات الشاشة لو مفعّلة
        if (store.getBool("secure")) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                MainScreen()
            }
        }
    }
}
