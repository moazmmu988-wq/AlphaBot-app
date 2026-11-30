package com.alphabot.app.skills

import com.alphabot.app.domain.util.ArabicText

// ميزات 119 (اعتذار) و 109 (صياغة رسالة) و 110 (نكتة) و 111 (تصحيح) و 190 (Regex وCron)
// دي بتشتغل بالموديل، بس بتعليمة مخصوصة لكل مهمة
class PromptSkill : Skill {

    private class Rule(
        val starts: List<String>,
        val contains: List<String>,
        val instruction: String
    )

    private val rules = listOf(
        Rule(
            starts = listOf("اعتذر", "اعتذار", "عذر", "هات عذر", "اديني عذر"),
            contains = emptyList(),
            instruction = "اكتب اعتذار مهذب وصادق ومناسب للموقف اللي المستخدم هيوصفه، " +
                "بالعامية المصرية في سطرين أو تلاتة، من غير مبالغة."
        ),
        Rule(
            starts = listOf("صيغلي رساله", "رتبلي رساله", "حولي لرساله", "حول كلامي لرساله"),
            contains = emptyList(),
            instruction = "حوّل كلام المستخدم لرسالة مرتبة وواضحة ومهذبة وحافظ على المعنى. " +
                "اكتب الرسالة بس من غير شرح."
        ),
        Rule(
            starts = emptyList(),
            contains = listOf("نكته"),
            instruction = "قول نكتة مصرية خفيفة ونضيفة تنفع لكل الناس في سطرين أو تلاتة."
        ),
        Rule(
            starts = listOf("صحح", "صححلي"),
            contains = emptyList(),
            instruction = "صحّح الأخطاء الإملائية والنحوية في النص اللي المستخدم كتبه من غير ما " +
                "تغيّر المعنى، وارجع النص المصحح بس."
        ),
        Rule(
            starts = emptyList(),
            contains = listOf("regex", "ريجكس", "كرون", "cron"),
            instruction = "المستخدم عايز تعبير Regex أو Cron. اكتب التعبير الصحيح في سطر لوحده " +
                "وبعده شرح بسيط بالعامية المصرية."
        )
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        val rule = rules.firstOrNull { r ->
            r.starts.any { t.startsWith(it) } || r.contains.any { t.contains(it) }
        } ?: return null
        return SkillResult.Instruction(rule.instruction)
    }
}
