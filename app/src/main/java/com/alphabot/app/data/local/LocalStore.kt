package com.alphabot.app.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// تخزين محلي بسيط (خاص بالتطبيق). التشفير بـ SQLCipher هييجي في مرحلة الذاكرة
class LocalStore(context: Context) {

    private val prefs = context.getSharedPreferences("alpha_store", Context.MODE_PRIVATE)

    fun readList(key: String): List<JSONObject> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val arr = JSONArray(raw)
        return List(arr.length()) { i -> arr.getJSONObject(i) }
    }

    fun append(key: String, item: JSONObject) {
        val arr = JSONArray(prefs.getString(key, "[]"))
        arr.put(item)
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun clear(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun getString(key: String): String? = prefs.getString(key, null)

    fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
