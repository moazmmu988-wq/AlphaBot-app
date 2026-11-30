package com.alphabot.app.skills

import java.util.Locale
import kotlinx.coroutines.CancellationException

// الرد الجاهز (Direct) بيطلع فوراً من غير الموديل
// التعليمة (Instruction) بتتبعت للموديل عشان ينفّذها
sealed interface SkillResult {
    data class Direct(val text: String) : SkillResult
    data class Instruction(val text: String) : SkillResult
}

interface Skill {
    // بترجّع null لو الرسالة مش من اختصاصها
    suspend fun handle(text: String): SkillResult?
}

// الموزّع: بيجرّب المهارات واحدة واحدة
class SkillRouter(private val skills: List<Skill>) {
    suspend fun route(text: String): SkillResult? {
        for (skill in skills) {
            val result = try {
                skill.handle(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (result != null) return result
        }
        return null
    }
}

// بيكتب الرقم من غير كسور لو صحيح
internal fun fmtNum(d: Double): String =
    if (d % 1.0 == 0.0 && d < 1e15 && d > -1e15) d.toLong().toString()
    else String.format(Locale.US, "%.2f", d)
