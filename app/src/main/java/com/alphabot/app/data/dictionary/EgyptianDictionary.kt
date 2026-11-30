package com.alphabot.app.data.dictionary

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class DictEntry(val word: String, val meaning: String, val example: String)

// قاموس العامية المصرية: بيتحمّل من ملف جوه التطبيق ويتدوّر فيه بسرعة
class EgyptianDictionary(private val context: Context) {

    private var map: Map<String, DictEntry> = emptyMap()
    @Volatile private var loaded = false

        suspend fun load() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        val result = HashMap<String, DictEntry>()
        val files = context.assets.list("dictionary") ?: emptyArray()
        for (file in files.filter { it.endsWith(".json") }) {
            val json = context.assets.open("dictionary/$file")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val entry = DictEntry(o.getString("w"), o.getString("m"), o.optString("ex"))
                result[normalize(entry.word)] = entry
            }
        }
        map = result
        loaded = true
        }

    // بيوحّد شكل الحروف عشان "إيه" و"ايه" يتعاملوا كنفس الكلمة
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when {
                ch in '\u064B'..'\u0652' || ch == '\u0640' -> {}
                ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' -> sb.append('ا')
                ch == 'ى' -> sb.append('ي')
                ch == 'ة' -> sb.append('ه')
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().trim()
    }

    // بيدوّر على كلمات وعبارات (لحد 3 كلمات) من كلامك ويرجّع معانيها
    fun hintsFor(text: String, maxHints: Int = 8): String {
        if (map.isEmpty()) return ""
        val words = normalize(text)
            .split(Regex("[\\s،,.؟?!:;()\"']+"))
            .filter { it.isNotEmpty() }
        val used = BooleanArray(words.size)
        val found = LinkedHashMap<String, DictEntry>()

        for (n in 3 downTo 1) {
            for (start in 0..(words.size - n)) {
                if ((start until start + n).any { used[it] }) continue
                val key = words.subList(start, start + n).joinToString(" ")
                val entry = map[key] ?: continue
                found[key] = entry
                for (i in start until start + n) used[i] = true
            }
        }
        return found.values.take(maxHints).joinToString("\n") { "- ${it.word} = ${it.meaning}" }
    }
}
