package com.alphabot.app.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabot.app.ai_engine.ChatEngine
import com.alphabot.app.ai_engine.ModelInstaller
import com.alphabot.app.ai_engine.Persona
import com.alphabot.app.ai_engine.PersonaManager
import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.data.local.LocalStore
import com.alphabot.app.domain.model.ChatMessage
import com.alphabot.app.skills.SkillResult
import com.alphabot.app.skills.SkillRouter
import com.alphabot.app.voice.VoiceManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainState(
    val status: String = "جاري التجهيز...",
    val progress: Int = 0,
    val ready: Boolean = false,
    val generating: Boolean = false,
    val listening: Boolean = false,
    val speak: Boolean = false,
    val speed: Float = 0f,
    val notice: String? = null,
    val personaKey: String = "friend",
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            ChatMessage.Role.ASSISTANT,
            "أهلاً بيك! أنا ألفا بوت 👋 اكتبلي أو دوس 🎤 وكلمني. جرّب: \"مواقيت الصلاة\" أو \"افتح واتساب\" أو \"صحيني الساعة 7\"."
        )
    )
)

class MainViewModel(
    private val context: Context,
    private val installer: ModelInstaller,
    private val engine: ChatEngine,
    private val dictionary: EgyptianDictionary,
    private val skills: SkillRouter,
    private val voice: VoiceManager,
    private val personas: PersonaManager,
    val store: LocalStore
) : ViewModel() {

    private val _state = MutableStateFlow(MainState())
    val state: StateFlow<MainState> = _state.asStateFlow()

    private var generationJob: Job? = null

    init {
        _state.update { s ->
            s.copy(speak = store.getBool("speak"), personaKey = personas.current.key)
        }
        prepare()
        viewModelScope.launch {
            engine.speed.collect { v -> _state.update { s -> s.copy(speed = v) } }
        }
    }

    private fun prepare() {
        viewModelScope.launch {
            voice.init()
            _state.update { s -> s.copy(status = "بجهّز الموديل لأول مرة...") }

            val builtIn = installer.ensureInstalled { p ->
                _state.update { s -> s.copy(progress = p) }
            }.getOrElse { e ->
                _state.update { s -> s.copy(status = "حصلت مشكلة: ${e.message}") }
                return@launch
            }

            _state.update { s -> s.copy(status = "بحمّل القاموس والمحرك...", progress = 100) }
            runCatching { dictionary.load() }

            val custom = store.getString("model_path")?.takeIf { File(it).exists() }
            val ok = engine.load(custom ?: builtIn.absolutePath) ||
                (custom != null && engine.load(builtIn.absolutePath))
            if (!ok) {
                _state.update { s -> s.copy(status = "معرفتش أحمّل الموديل في المحرك") }
                return@launch
            }
            engine.startIdleWatcher(viewModelScope)
            _state.update { s -> s.copy(status = "جاهز ✅", ready = true) }
        }
    }

    fun send(text: String) {
        val clean = text.trim()
        val current = _state.value
        if (clean.isEmpty() || current.generating || !current.ready) return

        val history = current.messages + ChatMessage(ChatMessage.Role.USER, clean)
        _state.update { s ->
            s.copy(
                messages = history + ChatMessage(ChatMessage.Role.ASSISTANT, ""),
                generating = true
            )
        }

        generationJob = viewModelScope.launch {
            try {
                val routed = skills.route(clean)
                if (routed is SkillResult.Direct) {
                    setLast(routed.text)
                    speakLast()
                    return@launch
                }
                val instruction = (routed as? SkillResult.Instruction)?.text

                engine.reply(history, instruction)
                    .catch { e -> appendToLast("\n[خطأ: ${e.message}]") }
                    .collect { piece -> appendToLast(piece) }
                speakLast()
            } finally {
                _state.update { s -> s.copy(generating = false) }
            }
        }
    }

    fun stop() {
        voice.stopSpeaking()
        generationJob?.cancel()
    }

    // ===== الصوت =====
    fun listen() {
        _state.update { s -> s.copy(listening = true) }
        voice.listen(
            done = { text ->
                _state.update { s -> s.copy(listening = false) }
                send(text)
            },
            fail = { msg ->
                _state.update { s -> s.copy(listening = false) }
                showNotice(msg)
            }
        )
    }

    fun cancelListening() {
        voice.cancel()
        _state.update { s -> s.copy(listening = false) }
    }

    fun setSpeak(on: Boolean) {
        store.putBool("speak", on)
        if (!on) voice.stopSpeaking()
        _state.update { s -> s.copy(speak = on) }
    }

    private fun speakLast() {
        if (!_state.value.speak) return
        _state.value.messages.lastOrNull()?.let { voice.speak(it.text) }
    }

    // ===== الشخصية والموديل =====
    fun setPersona(p: Persona) {
        personas.set(p)
        _state.update { s -> s.copy(personaKey = p.key) }
    }

    // ميزة 171: استيراد موديل GGUF من الموبايل
    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _state.update { s ->
                s.copy(ready = false, status = "بنسخ الموديل الجديد... ممكن ياخد دقايق", progress = 0)
            }
            val target = File(context.filesDir, "models/custom.gguf")
            val valid = withContext(Dispatchers.IO) {
                runCatching {
                    target.parentFile?.mkdirs()
                    val tmp = File(target.parentFile, "custom.tmp")
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        tmp.outputStream().use { out -> input.copyTo(out) }
                    }
                    val magic = ByteArray(4)
                    val isGguf = tmp.inputStream().use { it.read(magic) == 4 } &&
                        String(magic, Charsets.US_ASCII) == "GGUF"
                    if (isGguf) tmp.renameTo(target) else { tmp.delete(); false }
                }.getOrDefault(false)
            }
            if (!valid) {
                showNotice("الملف ده مش GGUF أو معرفتش أنسخه")
            } else if (engine.load(target.absolutePath)) {
                store.putString("model_path", target.absolutePath)
                showNotice("اتغيّر الموديل ✅")
            } else {
                engine.load(installer.modelPath())
                showNotice("الموديل ده مشتغلش، رجعت للأصلي")
            }
            _state.update { s -> s.copy(ready = true, status = "جاهز ✅") }
        }
    }

    fun useBuiltInModel() {
        viewModelScope.launch {
            store.remove("model_path")
            val ok = engine.load(installer.modelPath())
            showNotice(if (ok) "رجعت للموديل الأصلي ✅" else "معرفتش أرجّع الموديل الأصلي")
        }
    }

    fun showNotice(msg: String) {
        _state.update { s -> s.copy(notice = msg) }
        viewModelScope.launch {
            delay(4000)
            _state.update { s -> s.copy(notice = null) }
        }
    }

    private fun setLast(text: String) {
        _state.update { s ->
            val list = s.messages.toMutableList()
            val last = list.lastOrNull() ?: return@update s
            list[list.lastIndex] = last.copy(text = text)
            s.copy(messages = list)
        }
    }

    private fun appendToLast(piece: String) {
        _state.update { s ->
            val list = s.messages.toMutableList()
            val last = list.lastOrNull() ?: return@update s
            list[list.lastIndex] = last.copy(text = last.text + piece)
            s.copy(messages = list)
        }
    }

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }
}
