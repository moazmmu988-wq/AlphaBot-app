package com.alphabot.app.skills

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.alphabot.app.domain.util.ArabicText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ميزة 175: الكشاف وإشارة SOS بالمورس
// أمثلة: "شغل الكشاف" / "طفي الكشاف" / "SOS"
class FlashlightSkill(context: Context) : Skill {

    private val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var sosJob: Job? = null

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        val isSos = t.contains("sos") || t.contains("استغاثه")
        val mentions = t.contains("كشاف") || t.contains("فلاش") || isSos
        if (!mentions) return null

        val id = torchId() ?: return SkillResult.Direct("الموبايل ده مفيهوش فلاش.")

        val off = listOf("طفي", "اقفل", "وقف", "قفل").any { t.contains(it) }
        val on = listOf("شغل", "افتح", "ولع", "نور").any { t.contains(it) }

        return when {
            off -> {
                sosJob?.cancel()
                setTorch(id, false)
                SkillResult.Direct("طفيت الكشاف 🔦")
            }
            isSos -> {
                sosJob?.cancel()
                sosJob = scope.launch { runSos(id) }
                SkillResult.Direct("شغّلت إشارة SOS 🚨 قول \"طفي الكشاف\" عشان توقفها.")
            }
            on -> {
                sosJob?.cancel()
                setTorch(id, true)
                SkillResult.Direct("شغّلت الكشاف 🔦")
            }
            else -> null
        }
    }

    private fun torchId(): String? = try {
        cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (e: Exception) {
        null
    }

    private fun setTorch(id: String, on: Boolean) {
        try {
            cm.setTorchMode(id, on)
        } catch (e: Exception) {
            // الكاميرا مشغولة بتطبيق تاني
        }
    }

    // S = ... , O = --- , S = ... (النقطة 200 ملي ثانية، والشرطة 3 أضعافها)
    private suspend fun runSos(id: String) {
        val pattern = listOf(1, 1, 1, 3, 3, 3, 1, 1, 1)
        try {
            repeat(3) {
                for ((i, units) in pattern.withIndex()) {
                    setTorch(id, true)
                    delay(units * 200L)
                    setTorch(id, false)
                    delay(if (i == 2 || i == 5) 600L else 200L)
                }
                delay(1000)
            }
        } finally {
            setTorch(id, false)
        }
    }
}
