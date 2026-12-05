package com.skillerai.soccerlab.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Saved settings and data, as UserDefaults in the iOS app. Same key names as iOS ("sm.answers.v1"...), values as
 * strings, numbers or JSON (kotlinx.serialization) for the data models.
 */
object Prefs {
    private lateinit var p: SharedPreferences
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false; coerceInputValues = true }

    fun start(context: Context) {
        p = context.getSharedPreferences("soccerlab", Context.MODE_PRIVATE)
    }

    fun string(key: String): String? = p.getString(key, null)
    fun bool(key: String, default: Boolean = false) = p.getBoolean(key, default)
    fun int(key: String, default: Int = 0) = p.getInt(key, default)
    fun long(key: String, default: Long = 0) = p.getLong(key, default)
    fun double(key: String, default: Double = 0.0) = p.getString(key, null)?.toDoubleOrNull() ?: default
    fun has(key: String) = p.contains(key)

    fun set(key: String, v: String?) = p.edit().apply { if (v == null) remove(key) else putString(key, v) }.apply()
    fun set(key: String, v: Boolean) = p.edit().putBoolean(key, v).apply()
    fun set(key: String, v: Int) = p.edit().putInt(key, v).apply()
    fun set(key: String, v: Long) = p.edit().putLong(key, v).apply()
    fun set(key: String, v: Double) = p.edit().putString(key, v.toString()).apply()
    fun remove(key: String) = p.edit().remove(key).apply()

    fun <T> load(key: String, s: KSerializer<T>): T? = string(key)?.let { runCatching { json.decodeFromString(s, it) }.getOrNull() }
    fun <T> save(key: String, s: KSerializer<T>, v: T) = set(key, json.encodeToString(s, v))
}
