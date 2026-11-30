package com.alphabot.app.skills

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx

// أمثلة: "افتح واتساب" / "كلم أحمد" / "واتساب أحمد: مساء الخير"
class PhoneSkill(private val context: Context) : Skill {

    private class Contact(val name: String, val number: String)

    private val openRe = rx("^(?:افتح|شغل)\\s+(.+)$")
    private val dialRe = rx("^(?:كلم|اتصل ب|اتصل بـ|رن علي)\\s*(.+)$")
    private val waRe = Regex(
        "^\\s*(?:ابعت|ارسل)?\\s*واتس(?:\\s?اب)?\\s+([^:：]+?)\\s*[:：]\\s*(.+)$",
        RegexOption.DOT_MATCHES_ALL
    )

    private val aliases = mapOf(
        "واتساب" to "whatsapp", "يوتيوب" to "youtube", "فيسبوك" to "facebook",
        "انستجرام" to "instagram", "انستا" to "instagram", "تيك توك" to "tiktok",
        "تليجرام" to "telegram", "كروم" to "chrome", "الكاميرا" to "camera",
        "الاعدادات" to "settings", "الساعه" to "clock", "الحاسبه" to "calculator",
        "جيميل" to "gmail", "ماسنجر" to "messenger", "سناب" to "snapchat",
        "الخرائط" to "maps", "الصور" to "photos", "الملفات" to "files"
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)

        // واتساب: بنفتح الرسالة جاهزة وإنت بتدوس إرسال
        waRe.find(text.trim())?.let { m ->
            val (contact, error) = lookup(m.groupValues[1].trim())
            if (contact == null) return SkillResult.Direct(error ?: "مفيش حد بالاسم ده")
            val url = "https://wa.me/${toIntl(contact.number)}?text=${Uri.encode(m.groupValues[2].trim())}"
            return open(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "فتحت واتساب لـ ${contact.name} والرسالة جاهزة، دوس إرسال 💬")
        }

        dialRe.find(t)?.let { m ->
            val (contact, error) = lookup(m.groupValues[1].trim())
            if (contact == null) return SkillResult.Direct(error ?: "مفيش حد بالاسم ده")
            return open(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(contact.number))),
                "فتحت الاتصال بـ ${contact.name} 📞 دوس اتصال"
            )
        }

        openRe.find(t)?.let { m ->
            val name = m.groupValues[1].removePrefix("تطبيق").trim()
            if (openApp(name) || openApp(name.removePrefix("ال"))) {
                return SkillResult.Direct("فتحت $name ✅")
            }
        }
        return null
    }

    private fun open(intent: Intent, okMsg: String): SkillResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        SkillResult.Direct(okMsg)
    } catch (e: Exception) {
        SkillResult.Direct("معرفتش أفتح الأمر ده")
    }

    private fun openApp(name: String): Boolean {
        if (name.isBlank()) return false
        val key = (aliases[name] ?: name).lowercase()
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(main, 0).firstOrNull { ri ->
            val label = ri.loadLabel(pm).toString()
            label.lowercase().contains(key) || ArabicText.normalize(label).lowercase().contains(key)
        } ?: return false
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    // ميزة 115 و 120: بيدوّر على الاسم، ولو فيه أكتر من واحد بيسألك تقصد مين
    private fun lookup(raw: String): Pair<Contact?, String?> {
        var list = findContacts(raw)
            ?: return null to "محتاج إذن جهات الاتصال: افتح ⚙️ الإعدادات واضغط \"جهات الاتصال\"."
        if (list.isEmpty() && raw.startsWith("ل")) list = findContacts(raw.drop(1)) ?: emptyList()
        val names = list.map { it.name }.distinct()
        return when {
            list.isEmpty() -> null to "مفيش حد بالاسم ده في جهات الاتصال."
            names.size > 1 -> null to "تقصد مين فيهم؟\n" +
                names.take(5).joinToString("\n") { "• $it" } + "\nقول الاسم كامل."
            else -> list.first() to null
        }
    }

    private fun findContacts(query: String): List<Contact>? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        val q = ArabicText.normalize(query).lowercase()
        val out = mutableListOf<Contact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver
            .query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, projection, null, null, null)
            ?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0) ?: continue
                    if (ArabicText.normalize(name).lowercase().contains(q)) {
                        out += Contact(name, c.getString(1) ?: "")
                    }
                }
            }
        return out.distinctBy { it.name to it.number.filter(Char::isDigit) }
    }

    // الرقم المصري لصيغة دولية (01xxxxxxxxx ← 201xxxxxxxxx)
    private fun toIntl(raw: String): String {
        var d = raw.filter { it.isDigit() }
        if (d.startsWith("00")) d = d.drop(2) else if (d.startsWith("0")) d = "20" + d.drop(1)
        return d
    }
}
