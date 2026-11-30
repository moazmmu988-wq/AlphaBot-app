package com.alphabot.app.ai_engine

import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.domain.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// المخ: بيجهّز الكلام للموديل ويرجّع الرد وهو بيتكتب
class ChatEngine(
    private val llama: LlamaBridge,
    private val dictionary: EgyptianDictionary
) {

    private val lock = Mutex()

    suspend fun load(modelPath: String): Boolean = withContext(Dispatchers.Default) {
        llama.loadModel(modelPath, 4)
    }

    fun reply(history: List<ChatMessage>): Flow<String> = callbackFlow {
        val prompt = buildPrompt(history)
        val job = launch(Dispatchers.Default) {
            lock.withLock {
                val code = llama.generate(
                    prompt.toByteArray(Charsets.UTF_8),
                    MAX_NEW_TOKENS
                ) { chunk -> trySend(String(chunk, Charsets.UTF_8)) }
                if (code < 0) trySend("\n[مشكلة في المحرك، الكود: $code]")
            }
            close()
        }
        awaitClose { if (job.isActive) llama.stop() }
    }

    // الصيغة اللي Qwen بيفهمها (ChatML)
    private fun buildPrompt(history: List<ChatMessage>): String {
        val lastUser = history.lastOrNull { it.role == ChatMessage.Role.USER }?.text.orEmpty()
        val hints = dictionary.hintsFor(lastUser)

        val sb = StringBuilder()
        sb.append("<|im_start|>system\n").append(SYSTEM_PROMPT)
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
        private const val SYSTEM_PROMPT =
            "إنت مساعد ذكي اسمك ألفا بوت. بتتكلم بالعامية المصرية البسيطة بأسلوب هادي ومهذب وودود. " +
            "ردودك قصيرة وواضحة. لو مش فاهم حاجة اسأل سؤال قصير."
    }
}
