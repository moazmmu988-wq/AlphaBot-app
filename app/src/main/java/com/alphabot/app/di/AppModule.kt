package com.alphabot.app.di

import com.alphabot.app.ai_engine.ChatEngine
import com.alphabot.app.ai_engine.LlamaBridge
import com.alphabot.app.ai_engine.ModelInstaller
import com.alphabot.app.ai_engine.PersonaManager
import com.alphabot.app.data.dictionary.EgyptianDictionary
import com.alphabot.app.data.local.LocalStore
import com.alphabot.app.presentation.MainViewModel
import com.alphabot.app.skills.AccessibilitySkill
import com.alphabot.app.skills.AlarmSkill
import com.alphabot.app.skills.BatterySkill
import com.alphabot.app.skills.CalendarSkill
import com.alphabot.app.skills.CompassSkill
import com.alphabot.app.skills.ExpenseSkill
import com.alphabot.app.skills.FlashlightSkill
import com.alphabot.app.skills.MathSkill
import com.alphabot.app.skills.NotesSkill
import com.alphabot.app.skills.PersonaSkill
import com.alphabot.app.skills.PhoneSkill
import com.alphabot.app.skills.PrayerSkill
import com.alphabot.app.skills.PromptSkill
import com.alphabot.app.skills.SkillRouter
import com.alphabot.app.skills.TimerSkill
import com.alphabot.app.voice.VoiceManager
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { LlamaBridge() }
    single { EgyptianDictionary(androidContext()) }
    single { ModelInstaller(androidContext()) }
    single { LocalStore(androidContext()) }
    single { PersonaManager(get()) }
    single { VoiceManager(androidContext(), get()) }
    single { ChatEngine(get(), get(), get()) }

    // الترتيب مهم: الأول اللي بيرد فوراً، وآخر واحدة بتستعين بالموديل
    single {
        SkillRouter(
            listOf(
                PersonaSkill(get()),
                TimerSkill(androidContext()),
                AlarmSkill(androidContext()),
                MathSkill(),
                ExpenseSkill(get()),
                NotesSkill(get()),
                CalendarSkill(),
                PrayerSkill(),
                BatterySkill(androidContext()),
                CompassSkill(androidContext()),
                FlashlightSkill(androidContext()),
                AccessibilitySkill(),
                PhoneSkill(androidContext()),
                PromptSkill()
            )
        )
    }

    viewModel {
        MainViewModel(androidContext(), get(), get(), get(), get(), get(), get(), get())
    }
}
