package com.alphabot.app.skills

import com.alphabot.app.data.local.LocalStore
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx
import java.time.LocalDate
import org.json.JSONObject

// ميزة 114: دفتر المصاريف
// أمثلة: "صرفت 150 جنيه مواصلات" / "صرفت كام النهاردة" / "مصاريف الشهر" / "امسح كل المصاريف"
class ExpenseSkill(private val store: LocalStore) : Skill {

    private val key = "expenses"
    private val recordRe = rx("(?:صرفت|دفعت|اشتريت)\\s+\\d")
    private val clearRe = rx("امسح\\s+(?:كل\\s+)?(?:المصاريف|المصروفات)")
    private val queryRe = rx("(?:صرفت كام|كام صرفت|مصاريفي|مصروفاتي|المصاريف|المصروفات)")
    private val amountTail = Regex(
        "(\\d+(?:\\.\\d+)?)\\s*(?:جنيه|جنية|ج(?=\\s|$))?\\s*(.*)",
        RegexOption.DOT_MATCHES_ALL
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)

        if (clearRe.containsMatchIn(t)) {
            store.clear(key)
            return SkillResult.Direct("مسحت كل المصاريف المسجلة 🗑️")
        }

        if (recordRe.containsMatchIn(t)) {
            val tail = amountTail.find(ArabicText.digits(text)) ?: return null
            val amount = tail.groupValues[1].toDouble()
            val note = tail.groupValues[2]
                .replace("النهاردة", "").replace("النهارده", "")
                .replace("امبارح", "")
                .trim().removePrefix("على").trim()
            var date = LocalDate.now()
            if (t.contains("امبارح")) date = date.minusDays(1)

            store.append(
                key,
                JSONObject().put("a", amount).put("n", note).put("d", date.toString())
            )
            val label = if (note.isNotEmpty()) " ($note)" else ""
            return SkillResult.Direct("سجلت ${fmtNum(amount)} جنيه$label ✅")
        }

        if (queryRe.containsMatchIn(t)) {
            val all = store.readList(key)
            val today = LocalDate.now()
            val (label, rows) = when {
                t.contains("النهارده") ->
                    "النهارده" to all.filter { it.optString("d") == today.toString() }
                t.contains("امبارح") ->
                    "امبارح" to all.filter { it.optString("d") == today.minusDays(1).toString() }
                t.contains("الشهر") ->
                    "الشهر ده" to all.filter { it.optString("d").startsWith(today.toString().substring(0, 7)) }
                else -> "الإجمالي" to all
            }
            if (rows.isEmpty()) return SkillResult.Direct("مفيش مصاريف متسجلة ($label)")

            val total = rows.sumOf { it.optDouble("a") }
            val top = rows
                .groupBy { it.optString("n").ifEmpty { "بدون وصف" } }
                .mapValues { e -> e.value.sumOf { it.optDouble("a") } }
                .entries.sortedByDescending { it.value }
                .take(5)
                .joinToString("\n") { "• ${it.key}: ${fmtNum(it.value)} جنيه" }
            return SkillResult.Direct("مصاريف $label: ${fmtNum(total)} جنيه (${rows.size} عملية)\n$top")
        }
        return null
    }
}
