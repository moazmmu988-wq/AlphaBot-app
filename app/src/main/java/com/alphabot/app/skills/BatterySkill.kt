package com.alphabot.app.skills

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx
import kotlin.math.abs

// ميزة 167 (تحليل الشحن) و 163 (تحذير السخونة): تقرير فقط
// أمثلة: "البطارية عاملة إيه" / "الشاحن بطيء؟" / "الموبايل سخن"
class BatterySkill(private val context: Context) : Skill {

    private val trigger = rx("(?:البطاريه|شحن|الشاحن|سخن|حراره)")

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        if (!trigger.containsMatchIn(t)) return null

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1) / 10.0
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val lines = mutableListOf<String>()
        lines += "البطارية $level% ${if (charging) "⚡ على الشحن" else "🔋 مش على الشحن"}"
        if (temp > 0) lines += "حرارة البطارية: ${fmtNum(temp)}°"

        if (charging && raw != Int.MIN_VALUE && raw != 0) {
            val ma = if (abs(raw) > 10_000) abs(raw) / 1000 else abs(raw)
            lines += "تيار الشحن حوالي $ma مللي أمبير"
            if (ma < 500 && level < 95) {
                lines += "⚠️ الشحن بطيء. جرّب كابل أو شاحن تاني."
            }
        }
        if (temp >= 40) lines += "🔥 الموبايل سخن، ريّحه شوية بعيد عن الشمس والغطا."

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
                lines += "🔥 النظام بيقول إن حرارة الجهاز عالية."
            }
        }
        return SkillResult.Direct(lines.joinToString("\n"))
    }
}
