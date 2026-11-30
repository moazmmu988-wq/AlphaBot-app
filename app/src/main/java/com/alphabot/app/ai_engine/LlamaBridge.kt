package com.alphabot.app.ai_engine

// بيستقبل الكلام توكن ورا توكن وهو بيتولّد
fun interface TokenListener {
    fun onToken(bytes: ByteArray)
}

// الجسر بين كوتلن وكود C++ بتاع llama.cpp
class LlamaBridge {

    companion object {
        init {
            System.loadLibrary("alphabot_native")
        }
    }

    external fun systemInfo(): String
    external fun loadModel(path: String, threads: Int): Boolean
    external fun unloadModel()
    external fun generate(prompt: ByteArray, maxTokens: Int, listener: TokenListener): Int
    external fun stop()
}
