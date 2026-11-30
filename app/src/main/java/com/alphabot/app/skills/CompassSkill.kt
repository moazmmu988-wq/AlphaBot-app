package com.alphabot.app.skills

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.alphabot.app.domain.util.ArabicText
import com.alphabot.app.domain.util.ArabicText.rx
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

// ميزة 169 (جزئي): بوصلة وضغط جوي من حساسات الموبايل من غير نت. القبلة لسه
// أمثلة: "البوصلة" / "الضغط الجوي"
class CompassSkill(private val context: Context) : Skill {

    private val trigger = rx("(?:بوصله|الاتجاه|اتجاه|الضغط الجوي|ضغط الهوا|ارتفاع|قبله)")
    private val names = listOf(
        "شمال", "شمال شرق", "شرق", "جنوب شرق", "جنوب", "جنوب غرب", "غرب", "شمال غرب"
    )

    override suspend fun handle(text: String): SkillResult? {
        val t = ArabicText.clean(text)
        if (!trigger.containsMatchIn(t)) return null

        if (t.contains("قبله")) {
            return SkillResult.Direct("القبلة محتاجة موقعك (GPS)، هنضيفها في مرحلة جاية.")
        }
        if (t.contains("ضغط") || t.contains("ارتفاع")) {
            val v = readOnce(Sensor.TYPE_PRESSURE)
                ?: return SkillResult.Direct("الموبايل ده مفيهوش حساس ضغط.")
            val altitude = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, v[0])
            return SkillResult.Direct(
                "الضغط الجوي ${fmtNum(v[0].toDouble())} هيكتوباسكال، " +
                    "والارتفاع التقريبي ${fmtNum(altitude.toDouble())} متر فوق سطح البحر (تقدير)."
            )
        }

        val v = readOnce(Sensor.TYPE_ROTATION_VECTOR)
            ?: return SkillResult.Direct("الموبايل ده مفيهوش حساس اتجاه.")
        val matrix = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(matrix, v)
        val orientation = FloatArray(3)
        SensorManager.getOrientation(matrix, orientation)
        var deg = Math.toDegrees(orientation[0].toDouble())
        if (deg < 0) deg += 360.0
        val name = names[((deg + 22.5) / 45).toInt() % 8]
        return SkillResult.Direct(
            "إنت ناحية الـ$name (${fmtNum(deg)}°).\nسيب الموبايل مفرود عشان القراءة تبقى دقيقة."
        )
    }

    // بيقرا قراءة واحدة من الحساس، وبيستنى ثانيتين بالكتير
    private suspend fun readOnce(type: Int): FloatArray? = withTimeoutOrNull(2000) {
        suspendCancellableCoroutine<FloatArray?> { cont ->
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = sm.getDefaultSensor(type)
            if (sensor == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    sm.unregisterListener(this)
                    if (cont.isActive) cont.resume(event.values.clone())
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            cont.invokeOnCancellation { sm.unregisterListener(listener) }
        }
    }
}
