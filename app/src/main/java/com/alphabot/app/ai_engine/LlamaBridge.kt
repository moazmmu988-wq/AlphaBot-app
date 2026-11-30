package com.alphabot.app.ai_engine

// الجسر بين كوتلن وكود C++ بتاع llama.cpp
class LlamaBridge {

    companion object {
        init {
            System.loadLibrary("alphabot_native")
        }
    }

    // بترجّع معلومات المحرك (بتثبت إن llama.cpp اتحمّل صح)
    external fun systemInfo(): String
}
