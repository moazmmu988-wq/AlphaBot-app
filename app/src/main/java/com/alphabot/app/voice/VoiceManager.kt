package com.alphabot.app.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.alphabot.app.data.local.LocalStore
import java.util.Locale

// السمع (عربي مصري) والنطق. لازم يتنادى عليه من الـ Main thread
class VoiceManager(private val context: Context, private val store: LocalStore) {

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false

    fun init() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            val engine = tts
            if (status == TextToSpeech.SUCCESS && engine != null) {
                val r = engine.setLanguage(Locale.forLanguageTag("ar-EG"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.forLanguageTag("ar"))
                }
                ttsReady = true
            }
        }
    }

    // ميزة 192: سرعة ونبرة الصوت من الإعدادات
    private fun applyVoice() {
        tts?.setSpeechRate(store.getFloat("tts_rate", 0.95f))
        tts?.setPitch(store.getFloat("tts_pitch", 0.9f))
    }

    fun speak(text: String) {
        if (!ttsReady) return
        val clean = text.replace(Regex("[*#_`]"), " ")
            .replace(Regex("[\\p{So}\\p{Cn}]"), "")
            .trim()
        if (clean.isEmpty()) return
        applyVoice()
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "alpha")
    }

    // ميزة 63: لما تدوس على المايك الصوت بيسكت فوراً
    fun stopSpeaking() {
        tts?.stop()
    }

    fun listen(done: (String) -> Unit, fail: (String) -> Unit) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            fail("مفيش خدمة تعرّف على الكلام على الموبايل ده")
            return
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                fail(describe(error))
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (text.isNullOrBlank()) fail("مسمعتش حاجة") else done(text)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        r.startListening(intent)
    }

    fun cancel() {
        recognizer?.cancel()
    }

    private fun describe(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "مسمعتش حاجة"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "محتاج إذن المايك"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER ->
            "نزّل الحزمة العربية (مصر) أوفلاين من إعدادات جوجل للتعرّف على الكلام"
        else -> "حصل خطأ في السمع ($error)"
    }

    fun release() {
        recognizer?.destroy()
        tts?.shutdown()
    }
}
