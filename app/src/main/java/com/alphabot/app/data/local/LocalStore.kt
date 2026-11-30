package com.alphabot.app.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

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

    fun clear(key: String) = remove(key)

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun getString(key: String): String? = prefs.getString(key, null)
    fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()

    fun getBool(key: String, def: Boolean = false): Boolean = prefs.getBoolean(key, def)
    fun putBool(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()

    fun getFloat(key: String, def: Float): Float = prefs.getFloat(key, def)
    fun putFloat(key: String, value: Float) = prefs.edit().putFloat(key, value).apply()
}
