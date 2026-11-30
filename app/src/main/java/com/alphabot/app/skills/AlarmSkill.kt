package com.alphabot.app.skills

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx

// ميزة 150 (جزئي): منبه حقيقي
// أمثلة: "صحيني الساعة 7" / "منبه 6 ونص الصبح" / "صحيني 8 الا ربع" / "منبه 5 العصر"
class AlarmSkill(private val context: Context) : Skill {

    private val re = rx(
        "(?:صحيني|منبه|نبهني|صحي)\\s*(?:الساعه|ساعه)?\\s*(\\d{1,2})(?::(\\d{2}))?\\s*" +
            "(ونص|وربع|الا ربع|الا تلت)?\\s*" +
            "(صباحا|الصبح|مساء|بالليل|الليل|العصر|بعد الضهر|الضهر|المغرب)?"
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        val m = re.find(t) ?: return null

        var hour = m.groupValues[1].toInt()
        var min = m.groupValues[2].ifEmpty { "0" }.toInt()
        when (m.groupValues[3]) {
            "ونص" -> min = 30
            "وربع" -> min = 15
            "الا ربع" -> { hour -= 1; min = 45 }
            "الا تلت" -> { hour -= 1; min = 40 }
        }
        val period = m.groupValues[4]
        val evening = period in listOf("مساء", "بالليل", "الليل", "العصر", "المغرب") ||
            (period.contains("الضهر") && hour < 7)
        if (evening && hour < 12) hour += 12
        if ((period.startsWith("صباح") || period == "الصبح") && hour == 12) hour = 0
        hour = ((hour % 24) + 24) % 24
        if (min !in 0..59) return null

        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, min)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "ALPHA BOT")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            val h12 = if (hour % 12 == 0) 12 else hour % 12
            val label = if (hour < 12) "ص" else "م"
            SkillResult.Direct("ظبطتلك منبه الساعة $h12:${"%02d".format(min)} $label ⏰")
        } catch (e: Exception) {
            SkillResult.Direct("معرفتش أفتح تطبيق الساعة على موبايلك")
        }
    }
}
