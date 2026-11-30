package com.alphabot.app.ai_engine

import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.domain.model.ChatMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ChatEngine(
    private val llama: LlamaBridge,
    private val dictionary: EgyptianDictionary,
    private val personas: PersonaManager
) {

    private val lock = Mutex()
    private var path: String? = null
    @Volatile private var loaded = false
    @Volatile private var lastUse = System.currentTimeMillis()

    private val _speed = MutableStateFlow(0f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    // بتحمّل موديل (أو بتبدّل الموديل الحالي)
    suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.Default) {
        lock.withLock {
            if (loaded) {
                llama.unloadModel()
                loaded = false
            }
            val ok = llama.loadModel(modelPath, 4)
            if (ok) {
                path = modelPath
                loaded = true
                lastUse = System.currentTimeMillis()
            }
            ok
        }
    }

    // ميزة 164: بعد دقيقة من غير استخدام بنفضّي الموديل من الرامات
    fun startIdleWatcher(scope: CoroutineScope) {
        scope.launch(Dispatchers.Default) {
            while (true) {
                delay(15_000)
                val idle = System.currentTimeMillis() - lastUse > IDLE_MS
                if (loaded && idle && lock.tryLock()) {
                    try {
                        if (loaded) {
                            llama.unloadModel()
                            loaded = false
                        }
                    } finally {
                        lock.unlock()
                    }
                }
            }
        }
    }

    fun reply(history: List<ChatMessage>, instruction: String? = null): Flow<String> = callbackFlow {
        val prompt = buildPrompt(history, instruction)
        val job = launch(Dispatchers.Default) {
            lock.withLock {
                // لو الموديل اتفضّى بسبب الخمول، نرجّعه
                if (!loaded) {
                    val p = path
                    if (p != null && llama.loadModel(p, 4)) {
                        loaded = true
                    } else {
                        trySend("[معرفتش أرجّع الموديل]")
                        return@withLock
                    }
                }
                val start = System.nanoTime()
                val code = llama.generate(
                    prompt.toByteArray(Charsets.UTF_8),
                    MAX_NEW_TOKENS
                ) { chunk -> trySend(String(chunk, Charsets.UTF_8)) }

                val seconds = (System.nanoTime() - start) / 1_000_000_000.0
                if (code > 0 && seconds > 0) _speed.value = (code / seconds).toFloat()
                if (code < 0) trySend("\n[مشكلة في المحرك، الكود: $code]")
                lastUse = System.currentTimeMillis()
            }
            close()
        }
        awaitClose { if (job.isActive) llama.stop() }
    }

    private fun buildPrompt(history: List<ChatMessage>, instruction: String?): String {
        val lastUser = history.lastOrNull { it.role == ChatMessage.Role.USER }?.text.orEmpty()
        val hints = dictionary.hintsFor(lastUser)

        val sb = StringBuilder()
        sb.append("<|im_start|>system\n").append(personas.current.prompt)
        if (instruction != null) {
            sb.append("\n\nمهمتك في الرد ده: ").append(instruction)
        }
        if (hints.isNotEmpty()) {
            sb.append("\n\nمعاني كلمات من قاموس العامية المصرية (استخدمها لو محتاجها):\n")
            sb.append(hints)
        }
        sb.append("<|im_end|>\n")

        for (msg in history.takeLast(MAX_TURNS)) {
            val role = if (msg.role == ChatMessage.Role.USER) "user" else "assistant"
            sb.append("<|im_start|>").append(role).append('\n')
            sb.append(msg.text).append("<|im_end|>\n")
        }
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }

    companion object {
        private const val MAX_NEW_TOKENS = 512
        private const val MAX_TURNS = 12
        private const val IDLE_MS = 60_000L
    }
}
