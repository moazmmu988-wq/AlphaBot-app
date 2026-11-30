package com.alphabot.app.skills

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx

// ميزة 113 (التايمر فقط): بيظبط تايمر حقيقي في تطبيق الساعة
// أمثلة: "ظبطلي تايمر 10 دقايق" / "فكرني بعد 30 ثانية"
class TimerSkill(private val context: Context) : Skill {

    private val timerRe = rx(
        "(?:تايمر|موقت|مؤقت|فكرني|نبهني)\\s*(?:لمده|بعد|خلال)?\\s*(\\d+)\\s*" +
            "(ثانيه|ثواني|ثوان|دقيقه|دقايق|دقائق|ساعه|ساعات)"
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        val m = timerRe.find(t) ?: return null
        val amount = m.groupValues[1].toInt()
        val unit = m.groupValues[2]

        val seconds = when {
            unit.startsWith("ثان") || unit.startsWith("ثوان") -> amount
            unit.startsWith("ساع") -> amount * 3600
            else -> amount * 60
        }
        if (seconds <= 0 || seconds > 86_400) {
            return SkillResult.Direct("المدة لازم تكون بين ثانية و24 ساعة")
        }

        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "ALPHA BOT")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            SkillResult.Direct("تمام ظبطتلك تايمر ${pretty(seconds)} ⏱️")
        } catch (e: Exception) {
            SkillResult.Direct("معرفتش أفتح تطبيق الساعة على موبايلك")
        }
    }

    private fun pretty(seconds: Int): String = when {
        seconds % 3600 == 0 -> "${seconds / 3600} ساعة"
        seconds % 60 == 0 -> "${seconds / 60} دقيقة"
        else -> "$seconds ثانية"
    }
}
