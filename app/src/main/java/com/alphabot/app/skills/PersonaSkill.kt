package com.alphabot.app.skills

import com.alphabot.app.ai_engine.Persona
import com.alphabot.app.ai_engine.PersonaManager
import com.alphabot.app.domain.util.ArabicText

// أمثلة: "وضع رسمي" / "اتكلم عادي" / "وضع مدرس" / "وضع مبرمج" / "وضع سكرتير" / "الأوضاع"
class PersonaSkill(private val personas: PersonaManager) : Skill {

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)

        if (t.contains("الشخصيات") || t.contains("الاوضاع")) {
            val list = Persona.entries.joinToString("\n") { "• ${it.label}" }
            return SkillResult.Direct(
                "الأوضاع المتاحة (قول \"وضع\" وبعدها الاسم):\n$list\nالحالي: ${personas.current.label}"
            )
        }

        val target = when {
            t.contains("اتكلم رسمي") || t.contains("وضع رسمي") || t.contains("وضع الرسمي") -> Persona.FORMAL
            t.contains("اتكلم عادي") || t.contains("وضع صاحبي") || t.contains("وضع عادي") -> Persona.FRIEND
            t.contains("وضع مدرس") || t.contains("وضع المدرس") -> Persona.TUTOR
            t.contains("وضع مبرمج") || t.contains("وضع المبرمج") -> Persona.CODER
            t.contains("وضع سكرتير") || t.contains("وضع السكرتير") -> Persona.SECRETARY
            else -> null
        } ?: return null

        personas.set(target)
        return SkillResult.Direct("تمام، دخلت وضع «${target.label}» ✅")
    }
}
