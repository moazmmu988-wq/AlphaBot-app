package com.alphabot.app.assistant

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

// مؤقت: لسه مفيش تعرّف على الكلام، هنكتبه في مرحلة الصوت
class AlphaRecognitionService : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent?, listener: Callback) {
        listener.error(SpeechRecognizer.ERROR_CLIENT)
    }

    override fun onCancel(listener: Callback) {}

    override fun onStopListening(listener: Callback) {}
}
