package com.alphabot.app.presentation

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.alphabot.app.ai_engine.Persona
import com.alphabot.app.core.WatchdogService
import com.alphabot.app.overlay.OverlayService

@Composable
fun SettingsScreen(state: MainState, vm: MainViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val store = vm.store

    var secure by remember { mutableStateOf(store.getBool("secure")) }
    var bubble by remember { mutableStateOf(store.getBool("bubble_on")) }
    var watchdog by remember { mutableStateOf(store.getBool("watchdog_on")) }
    var rate by remember { mutableStateOf(store.getFloat("tts_rate", 0.95f)) }
    var pitch by remember { mutableStateOf(store.getFloat("tts_pitch", 0.9f)) }

    val pickModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importModel(uri)
            onClose()
        }
    }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun open(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            vm.showNotice("معرفتش أفتح الإعدادات دي")
        }
    }

    fun setService(cls: Class<*>, on: Boolean) {
        val i = Intent(context, cls)
        if (on) ContextCompat.startForegroundService(context, i) else context.stopService(i)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("الإعدادات", color = Color(0xFF7CF7FF), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = onClose) { Text("رجوع") }
        }

        Title("الشخصية")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Persona.entries.forEach { p ->
                if (state.personaKey == p.key) {
                    Button(onClick = { vm.setPersona(p) }) { Text(p.label) }
                } else {
                    OutlinedButton(onClick = { vm.setPersona(p) }) { Text(p.label) }
                }
            }
        }

        Title("الصوت")
        SwitchRow("رد بالصوت", state.speak) { vm.setSpeak(it) }
        Text("سرعة الكلام", color = Color.LightGray, fontSize = 13.sp)
        Slider(value = rate, onValueChange = { rate = it; store.putFloat("tts_rate", it) }, valueRange = 0.5f..1.5f)
        Text("نبرة الصوت (أقل = أهدى)", color = Color.LightGray, fontSize = 13.sp)
        Slider(value = pitch, onValueChange = { pitch = it; store.putFloat("tts_pitch", it) }, valueRange = 0.5f..1.5f)

        Title("التشغيل")
        SwitchRow("الفقاعة العايمة", bubble) { on ->
            if (on && !Settings.canDrawOverlays(context)) {
                open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                vm.showNotice("اسمح بالظهور فوق التطبيقات وبعدين فعّلها تاني")
            } else {
                bubble = on
                store.putBool("bubble_on", on)
                setService(OverlayService::class.java, on)
            }
        }
        SwitchRow("خلّي التطبيق شغال في الخلفية", watchdog) { on ->
            watchdog = on
            store.putBool("watchdog_on", on)
            setService(WatchdogService::class.java, on)
        }
        SwitchRow("منع لقطات الشاشة", secure) { on ->
            secure = on
            store.putBool("secure", on)
            (context as? Activity)?.window?.let {
                if (on) it.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else it.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        Title("الأذونات")
        OutlinedButton(onClick = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) {
            Text("تفعيل الأكسسبيلتي")
        }
        OutlinedButton(onClick = { contactsPermission.launch(Manifest.permission.READ_CONTACTS) }, modifier = Modifier.fillMaxWidth()) {
            Text("السماح بجهات الاتصال")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            OutlinedButton(onClick = { notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) {
                Text("السماح بالإشعارات")
            }
        }
        OutlinedButton(onClick = { open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) {
            Text("اختيار ألفا كمساعد افتراضي")
        }
        OutlinedButton(onClick = { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) {
            Text("استثناء من توفير البطارية")
        }

        Title("الموديل")
        Button(onClick = { pickModel.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text("استيراد موديل GGUF من الموبايل")
        }
        OutlinedButton(onClick = { vm.useBuiltInModel() }, modifier = Modifier.fillMaxWidth()) {
            Text("الرجوع للموديل الأصلي")
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        color = Color(0xFF7CF7FF),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF12131C))
            .padding(8.dp)
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 16.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
