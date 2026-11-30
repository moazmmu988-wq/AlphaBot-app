package com.alphabot.app.skills

import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale

// ميزة 103 (جزئي): رمضان والأعياد والإجازات الرسمية. من غير مواقيت الصلاة لسه
// أمثلة: "رمضان إمتى" / "فاضل كام يوم على عيد الفطر" / "الإجازة الجاية إمتى"
class CalendarSkill : Skill {

    private val whenRe = rx("(?:امتي|فاضل|كام يوم|ميعاد|موعد|اجازه|اجازات)")
    private val format = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.forLanguageTag("ar-EG"))

    private val national = listOf(
        Triple(1, 7, "عيد الميلاد المجيد"),
        Triple(1, 25, "عيد الثورة وعيد الشرطة"),
        Triple(4, 25, "عيد تحرير سيناء"),
        Triple(5, 1, "عيد العمال"),
        Triple(6, 30, "ثورة 30 يونيو"),
        Triple(7, 23, "ثورة 23 يوليو"),
        Triple(10, 6, "عيد القوات المسلحة")
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        if (!whenRe.containsMatchIn(t)) return null
        val today = LocalDate.now()
        return when {
            t.contains("رمضان") -> hijri("رمضان", 9, 1, today)
            t.contains("عيد الفطر") || t.contains("العيد الصغير") -> hijri("عيد الفطر", 10, 1, today)
            t.contains("عيد الاضحي") || t.contains("العيد الكبير") -> hijri("عيد الأضحى", 12, 10, today)
            t.contains("اجازه") || t.contains("اجازات") -> nextNational(today)
            else -> null
        }
    }

    private fun hijri(name: String, month: Int, day: Int, from: LocalDate): SkillResult {
        var d = from
        repeat(400) {
            val h = HijrahDate.from(d)
            if (h.get(ChronoField.MONTH_OF_YEAR) == month && h.get(ChronoField.DAY_OF_MONTH) == day) {
                val left = ChronoUnit.DAYS.between(from, d)
                val when_ = if (left == 0L) "النهارده" else "فاضل $left يوم"
                return SkillResult.Direct(
                    "$name تقريباً يوم ${d.format(format)} ($when_).\n" +
                        "التاريخ الهجري ممكن يفرق يوم حسب رؤية الهلال."
                )
            }
            d = d.plusDays(1)
        }
        return SkillResult.Direct("معرفتش أحسب ميعاد $name")
    }

    private fun nextNational(today: LocalDate): SkillResult {
        val next = national.map { (m, day, name) ->
            var d = LocalDate.of(today.year, m, day)
            if (d.isBefore(today)) d = d.plusYears(1)
            d to name
        }.minByOrNull { it.first }!!
        val left = ChronoUnit.DAYS.between(today, next.first)
        return SkillResult.Direct(
            "أقرب إجازة رسمية ثابتة: ${next.second} يوم ${next.first.format(format)} (فاضل $left يوم).\n" +
                "الأعياد الدينية اسأل عنها بالاسم (رمضان، عيد الفطر، عيد الأضحى)."
        )
    }
}
