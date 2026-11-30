package com.alphabot.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabot.app.ai_engine.ChatEngine
import com.alphabot.app.ai_engine.ModelInstaller
import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.domain.model.ChatMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainState(
    val status: String = "جاري التجهيز...",
    val progress: Int = 0,
    val ready: Boolean = false,
    val generating: Boolean = false,
    val messages: List<ChatMessage> = listOf(
        ChatMessage(ChatMessage.Role.ASSISTANT, "أهلاً بيك! أنا ألفا بوت 👋 اكتبلي أي حاجة.")
    )
)

class MainViewModel(
    private val installer: ModelInstaller,
    private val engine: ChatEngine,
    private val dictionary: EgyptianDictionary
) : ViewModel() {

    private val _state = MutableStateFlow(MainState())
    val state: StateFlow<MainState> = _state.asStateFlow()

    private var generationJob: Job? = null

    init {
        prepare()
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
            engine.reply(history)
                .catch { e -> appendToLast("\n[خطأ: ${e.message}]") }
                .onCompletion { _state.update { s -> s.copy(generating = false) } }
                .collect { piece -> appendToLast(piece) }
        }
    }

    fun stop() {
        generationJob?.cancel()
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
