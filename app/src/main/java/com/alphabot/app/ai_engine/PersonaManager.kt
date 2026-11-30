package com.alphabot.app.ai_engine

import com.alphabot.app.data.local.LocalStore

// ميزة 196 (الشخصيات) و 104 (رسمي وعادي)
enum class Persona(val key: String, val label: String, val prompt: String) {
    FRIEND(
        "friend", "صاحبي",
        "إنت ألفا بوت، صاحب قريب. بتتكلم بالعامية المصرية البسيطة بأسلوب ودود وخفيف. " +
            "ردودك قصيرة وواضحة. لو مش فاهم حاجة اسأل سؤال قصير."
    ),
    FORMAL(
        "formal", "رسمي",
        "إنت ألفا بوت. بتتكلم بالعامية المصرية بأسلوب محترم ومهذب وبتخاطب المستخدم بـ \"حضرتك\". " +
            "ردودك قصيرة ومنظمة. لو مش فاهم حاجة اسأل سؤال قصير."
    ),
    TUTOR(
        "tutor", "مدرس",
        "إنت ألفا بوت، مدرس صبور بيشرح بالعامية المصرية خطوة خطوة ببساطة وبأمثلة، " +
            "وبيشجع الطالب. لو الطالب مفهمش اشرح بطريقة تانية."
    ),
    CODER(
        "coder", "مبرمج",
        "إنت ألفا بوت، مبرمج خبير بيشرح بالعامية المصرية ويكتب الكود بالإنجليزي. " +
            "ردودك مختصرة ومباشرة."
    ),
    SECRETARY(
        "secretary", "سكرتير",
        "إنت ألفا بوت، سكرتير تنفيذي منظم بتتكلم بالمصري المهذب. بتلخّص وتنظّم وترتّب المهام " +
            "وتكتب الرسائل بشكل مرتب."
    )
}

class PersonaManager(private val store: LocalStore) {

    var current: Persona =
        Persona.entries.firstOrNull { it.key == store.getString("persona") } ?: Persona.FRIEND
        private set

    fun set(persona: Persona) {
        current = persona
        store.putString("persona", persona.key)
    }
}
