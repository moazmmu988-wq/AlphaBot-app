package com.alphabot.app.skills

import com.alphabot.app.data.local.LocalStore
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx
import java.time.LocalDate
import org.json.JSONObject

// ميزة 118: خزنة الأفكار
// أمثلة: "سجل فكرة: تطبيق للمذاكرة" / "أفكاري"
class NotesSkill(private val store: LocalStore) : Skill {

    private val key = "ideas"
    private val saveRe1 = rx("^(?:سجل|احفظ|اكتب)\\s+(?:فكره|ملاحظه)")
    private val saveRe2 = rx("^(?:فكره|ملاحظه)\\s*[:：]")
    private val listRe = rx("(?:افكاري|ملاحظاتي)")

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)

        if (saveRe1.containsMatchIn(t) || saveRe2.containsMatchIn(t)) {
            val body = body(text.trim())
            if (body.isBlank()) return SkillResult.Direct("قولّي الفكرة نفسها، مثلاً: سجل فكرة: كذا")
            store.append(key, JSONObject().put("t", body).put("d", LocalDate.now().toString()))
            return SkillResult.Direct("حفظت الفكرة ✅")
        }

        if (listRe.containsMatchIn(t)) {
            val all = store.readList(key)
            if (all.isEmpty()) return SkillResult.Direct("مفيش أفكار متسجلة لسه")
            val lines = all.takeLast(10).reversed().mapIndexed { i, o ->
                "${i + 1}. ${o.optString("t")} (${o.optString("d")})"
            }
            return SkillResult.Direct("آخر أفكارك:\n" + lines.joinToString("\n"))
        }
        return null
    }

    // بياخد الكلام بعد النقطتين، أو بعد أول كلمتين
    private fun body(original: String): String {
        val idx = original.indexOfFirst { it == ':' || it == '：' }
        if (idx >= 0) return original.substring(idx + 1).trim()
        return original.split(Regex("\\s+"), limit = 3).getOrElse(2) { "" }.trim()
    }
}
