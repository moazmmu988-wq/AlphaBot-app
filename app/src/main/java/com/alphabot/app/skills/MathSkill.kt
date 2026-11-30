package com.alphabot.app.skills

import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx

// ميزة 112 (حاسبة الفلوس) و 105 (كلمة "باكو")
// أمثلة: "اقسم 450 على 3" / "خصم 20% على 500" / "قسط 12000 على 12 شهر" / "احسب 5+3*2"
class MathSkill : Skill {

    private val num = "(\\d+(?:\\.\\d+)?)"
    private val cur = "(?:جنيه|ج(?=\\s|$))?"
    private val bakoRe = rx("$num\\s*باكو")
    private val splitRe = rx("(?:اقسم|قسم)\\s+$num\\s*$cur\\s*على\\s+(\\d+)")
    private val discountRe = rx("خصم\\s+$num\\s*%?\\s*(?:على|من)\\s+$num")
    private val installRe = rx("(?:قسط|تقسيط)\\s+$num\\s*$cur\\s*على\\s+(\\d+)")
    private val calcRe = rx("^(?:احسب|حاسب)\\s+(.+)$")

    override suspend fun handle(text: String): SkillResult? {
        val t = slang(ArabicText.clean(text))

        calcRe.find(t)?.let { m ->
            val expr = m.groupValues[1]
                .replace('×', '*').replace('÷', '/').replace('x', '*').replace(',', '.')
            if (!expr.all { it.isDigit() || it in "+-*/(). " }) return null
            val value = Parser(expr).parse()
            if (!value.isFinite()) return null
            return SkillResult.Direct("الناتج: ${fmtNum(value)}")
        }

        splitRe.find(t)?.let { m ->
            val total = m.groupValues[1].toDouble()
            val people = m.groupValues[2].toInt()
            if (people <= 0) return null
            return SkillResult.Direct("كل واحد من $people هيدفع ${fmtNum(total / people)} جنيه 💸")
        }

        discountRe.find(t)?.let { m ->
            val percent = m.groupValues[1].toDouble()
            val price = m.groupValues[2].toDouble()
            val saved = price * percent / 100
            return SkillResult.Direct(
                "الخصم ${fmtNum(saved)} جنيه، يعني السعر بعد الخصم ${fmtNum(price - saved)} جنيه"
            )
        }

        installRe.find(t)?.let { m ->
            val total = m.groupValues[1].toDouble()
            val months = m.groupValues[2].toInt()
            if (months <= 0) return null
            return SkillResult.Direct(
                "القسط الشهري ${fmtNum(total / months)} جنيه لمدة $months شهر (من غير فوايد)"
            )
        }
        return null
    }

    // "3 باكو" = 3000
    private fun slang(t: String): String =
        bakoRe.replace(t) { m -> fmtNum(m.groupValues[1].toDouble() * 1000) }
            .replace("باكو", "1000")

    // حاسبة صغيرة للجمع والطرح والضرب والقسمة والأقواس
    private class Parser(private val s: String) {
        private var i = 0

        fun parse(): Double {
            val v = expr()
            skip()
            require(i == s.length)
            return v
        }

        private fun skip() {
            while (i < s.length && s[i] == ' ') i++
        }

        private fun expr(): Double {
            var v = term()
            while (true) {
                skip()
                if (i < s.length && s[i] == '+') { i++; v += term() }
                else if (i < s.length && s[i] == '-') { i++; v -= term() }
                else return v
            }
        }

        private fun term(): Double {
            var v = factor()
            while (true) {
                skip()
                if (i < s.length && s[i] == '*') { i++; v *= factor() }
                else if (i < s.length && s[i] == '/') { i++; v /= factor() }
                else return v
            }
        }

        private fun factor(): Double {
            skip()
            if (i < s.length && s[i] == '-') { i++; return -factor() }
            if (i < s.length && s[i] == '(') {
                i++
                val v = expr()
                skip()
                require(i < s.length && s[i] == ')')
                i++
                return v
            }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start)
            return s.substring(start, i).toDouble()
        }
    }
}
