package com.alphabot.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabot.app.ai_engine.ChatEngine
import com.alphabot.app.ai_engine.ModelInstaller
import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.domain.model.ChatMessage
import com.alphabot.app.skills.SkillResult
import com.alphabot.app.skills.SkillRouter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainState(
    val status: String = "جاري التجهيز...",
    val progress: Int = 0,
    val ready: Boolean = false,
    val generating: Boolean = false,
    val speed: Float = 0f,
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            ChatMessage.Role.ASSISTANT,
            "أهلاً بيك! أنا ألفا بوت 👋 اكتبلي أي حاجة. جرّب: \"اقسم 450 على 3\" أو \"رمضان إمتى\" أو \"ظبطلي تايمر 10 دقايق\"."
        )
    )
)

class MainViewModel(
    private val installer: ModelInstaller,
    private val engine: ChatEngine,
    private val dictionary: EgyptianDictionary,
    private val skills: SkillRouter
) : ViewModel() {

    private val _state = MutableStateFlow(MainState())
    val state: StateFlow<MainState> = _state.asStateFlow()

    private var generationJob: Job? = null

    init {
        prepare()
        viewModelScope.launch {
            engine.speed.collect { v -> _state.update { s -> s.copy(speed = v) } }
        }
    }

    private fun prepare() {
        viewModelScope.launch {
            _state.update { s -> s.copy(status = "بجهّز الموديل لأول مرة...") }

            val file = installer.ensureInstalled { percent ->
                _state.update { s -> s.copy(progress = percent) }
            }.getOrElse { e ->
                _state.update { s -> s.copy(status = "حصلت مشكلة: ${e.message}") }
                return@launch
            }

            _state.update { s -> s.copy(status = "بحمّل القاموس والمحرك...", progress = 100) }
            runCatching { dictionary.load() }

            val ok = engine.load(file.absolutePath)
            if (!ok) {
                _state.update { s -> s.copy(status = "معرفتش أحمّل الموديل في المحرك") }
                return@launch
            }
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
                // الأول بنشوف لو الطلب ميزة جاهزة (رد فوري من غير الموديل)
                val routed = skills.route(clean)
                if (routed is SkillResult.Direct) {
                    setLast(routed.text)
                    return@launch
                }
                val instruction = (routed as? SkillResult.Instruction)?.text

                engine.reply(history, instruction)
                    .catch { e -> appendToLast("\n[خطأ: ${e.message}]") }
                    .collect { piece -> appendToLast(piece) }
            } finally {
                _state.update { s -> s.copy(generating = false) }
            }
        }
    }

    fun stop() {
        generationJob?.cancel()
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
}
