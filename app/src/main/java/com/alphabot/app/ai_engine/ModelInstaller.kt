package com.alphabot.app.ai_engine

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// بينسخ الموديل من جوه الـ APK لمخزن التطبيق مرة واحدة بس
class ModelInstaller(private val context: Context) {

    private val assetName = "models/model.gguf"
    private val modelFile = File(context.filesDir, "models/model.gguf")

    fun modelPath(): String = modelFile.absolutePath

    suspend fun ensureInstalled(onProgress: (Int) -> Unit = {}): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val total = context.assets.openFd(assetName).use { it.length }

                // لو الموديل منسوخ قبل كده بنفس الحجم، مفيش داعي ننسخ تاني
                if (modelFile.exists() && modelFile.length() == total) {
                    return@runCatching modelFile
                }

                modelFile.parentFile?.mkdirs()
                val tmp = File(modelFile.parentFile, "model.gguf.tmp")

                context.assets.open(assetName).use { input ->
                    tmp.outputStream().use { output ->
                        val buffer = ByteArray(1 shl 20)
                        var copied = 0L
                        var lastPercent = -1
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            copied += n
                            val percent = (copied * 100 / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }

                if (!tmp.renameTo(modelFile)) {
                    error("معرفتش أنقل الموديل لمكانه النهائي")
                }
                modelFile
            }
        }
}
