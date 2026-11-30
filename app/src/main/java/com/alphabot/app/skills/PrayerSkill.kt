package com.alphabot.app.skills

import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

// ميزة 103 (مواقيت الصلاة): حساب فلكي من غير نت، بطريقة الهيئة المصرية (فجر 19.5 وعشا 17.5)
// أمثلة: "مواقيت الصلاة" / "الصلاة الجاية" / "امتى المغرب في اسكندرية"
// الأوقات تقريبية وممكن تفرق دقيقة أو اتنين عن التقويم الرسمي
class PrayerSkill : Skill {

    private class City(val lat: Double, val lng: Double, val label: String)

    private val cairo = City(30.0444, 31.2357, "القاهرة")
    private val cities = mapOf(
        "القاهره" to cairo,
        "الجيزه" to City(30.0131, 31.2089, "الجيزة"),
        "اسكندريه" to City(31.2001, 29.9187, "الإسكندرية"),
        "اسوان" to City(24.0889, 32.8998, "أسوان"),
        "الاقصر" to City(25.6872, 32.6396, "الأقصر"),
        "المنصوره" to City(31.0409, 31.3785, "المنصورة"),
        "طنطا" to City(30.7865, 31.0004, "طنطا"),
        "بورسعيد" to City(31.2653, 32.3019, "بورسعيد"),
        "السويس" to City(29.9668, 32.5498, "السويس"),
        "الاسماعيليه" to City(30.5965, 32.2715, "الإسماعيلية"),
        "اسيوط" to City(27.1783, 31.1859, "أسيوط"),
        "شرم الشيخ" to City(27.9158, 34.3300, "شرم الشيخ"),
        "الغردقه" to City(27.2579, 33.8116, "الغردقة")
    )
    private val names = listOf("الفجر", "الشروق", "الضهر", "العصر", "المغرب", "العشا")
    private val trigger = rx(
        "(?:مواقيت الصلاه|مواعيد الصلاه|ميعاد الصلاه|الصلاه الجايه|اذان|" +
            "امتي (?:الفجر|الضهر|العصر|المغرب|العشا))"
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        if (!trigger.containsMatchIn(t)) return null

        val city = cities.entries.firstOrNull { t.contains(it.key) }?.value ?: cairo
        val tz = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000.0
        val hours = compute(LocalDate.now(), city.lat, city.lng, tz)

        val now = LocalTime.now()
        val nowH = now.hour + now.minute / 60.0
        val next = hours.indices.firstOrNull { it != 1 && hours[it] > nowH }

        val lines = names.indices.joinToString("\n") { "• ${names[it]}: ${fmtTime(hours[it])}" }
        val nextLine = if (next != null) {
            val mins = Math.round((hours[next] - nowH) * 60).toInt()
            "الصلاة الجاية: ${names[next]} بعد ${mins / 60} ساعة و${mins % 60} دقيقة"
        } else {
            "خلصت صلوات النهارده، والفجر بكرة إن شاء الله."
        }
        return SkillResult.Direct("مواقيت الصلاة في ${city.label} 🕌\n$lines\n\n$nextLine")
    }

    // بيرجّع الساعات بالترتيب: فجر، شروق، ضهر، عصر، مغرب، عشا
    private fun compute(date: LocalDate, lat: Double, lng: Double, tz: Double): List<Double> {
        val jd = julian(date) - lng / (15.0 * 24.0)
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0)
        val eqt = q / 15.0 - ra
        val decl = deg(asin(sin(rad(e)) * sin(rad(l))))
        val noon = fixHour(12 + tz - lng / 15.0 - eqt)

        fun at(angle: Double, after: Boolean): Double {
            val cosH = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) /
                (cos(rad(decl)) * cos(rad(lat)))
            val t = deg(acos(cosH.coerceIn(-1.0, 1.0))) / 15.0
            return if (after) noon + t else noon - t
        }

        val asrAngle = -deg(atan(1.0 / (1.0 + tan(rad(abs(lat - decl))))))
        return listOf(
            at(19.5, false), at(0.833, false), noon,
            at(asrAngle, true), at(0.833, true), at(17.5, true)
        )
    }

    private fun julian(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + date.dayOfMonth + b - 1524.5
    }

    private fun rad(x: Double) = Math.toRadians(x)
    private fun deg(x: Double) = Math.toDegrees(x)
    private fun fixAngle(a: Double): Double { var x = a % 360.0; if (x < 0) x += 360.0; return x }
    private fun fixHour(a: Double): Double { var x = a % 24.0; if (x < 0) x += 24.0; return x }

    private fun fmtTime(h: Double): String {
        val total = Math.round(fixHour(h) * 60).toInt() % 1440
        val hh = total / 60
        val mm = total % 60
        val h12 = if (hh % 12 == 0) 12 else hh % 12
        return String.format(Locale.US, "%d:%02d %s", h12, mm, if (hh < 12) "ص" else "م")
    }
}
