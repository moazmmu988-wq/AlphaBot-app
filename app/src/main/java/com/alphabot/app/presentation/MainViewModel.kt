package com.alphabot.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alphabot.app.ai_engine.LlamaBridge
import com.alphabot.app.ai_engine.ModelInstaller
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainState(
    val status: String = "جاري التجهيز...",
    val progress: Int = 0,
    val ready: Boolean = false,
    val engineInfo: String = ""
)

class MainViewModel(
    private val installer: ModelInstaller,
    private val llama: LlamaBridge
) : ViewModel() {

    private val _state = MutableStateFlow(MainState())
    val state: StateFlow<MainState> = _state.asStateFlow()

    init {
        prepare()
    }

    private fun prepare() {
        viewModelScope.launch {
            _state.update { s -> s.copy(status = "بجهّز الموديل لأول مرة...") }

            val result = installer.ensureInstalled { percent ->
                _state.update { s -> s.copy(progress = percent) }
            }

            result
                .onSuccess {
                    val info = runCatching { llama.systemInfo() }
                        .getOrElse { e -> "مشكلة في تحميل المحرك: ${e.message}" }
                    _state.update { s ->
                        s.copy(
                            status = "الموديل جاهز ✅",
                            ready = true,
                            progress = 100,
                            engineInfo = info
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { s -> s.copy(status = "حصلت مشكلة: ${e.message}") }
                }
        }
    }
}
