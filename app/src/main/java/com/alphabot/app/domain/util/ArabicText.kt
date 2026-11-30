package com.alphabot.app.domain.util

// أدوات لتوحيد شكل الكلام العربي والأرقام قبل التحليل
object ArabicText {

    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when {
                ch in '\u064B'..'\u0652' || ch == '\u0640' -> {}
                ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' -> sb.append('ا')
                ch == 'ى' -> sb.append('ي')
                ch == 'ة' -> sb.append('ه')
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    // الأرقام العربية والفارسية تتحول لأرقام عادية
    fun digits(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append('0' + (ch - '\u0660'))
                in '\u06F0'..'\u06F9' -> sb.append('0' + (ch - '\u06F0'))
                '\u066B' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun clean(s: String): String = digits(normalize(s)).lowercase()

    // بيعمل Regex من نمط مكتوب بالعربي ويوحّد حروفه
    fun rx(pattern: String): Regex = Regex(normalize(pattern))
}
