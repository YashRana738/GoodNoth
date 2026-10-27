package dev.ntweaks.ui

import android.content.SharedPreferences
import androidx.preference.PreferenceDataStore

/** Backs preference screens with Vector's remote preferences, so hooks see changes live. */
class RemotePrefsStore(private val prefs: SharedPreferences) : PreferenceDataStore() {
    override fun getString(key: String, defValue: String?) = prefs.getString(key, defValue)
    override fun putString(key: String, value: String?) = prefs.edit().putString(key, value).apply()
    override fun getInt(key: String, defValue: Int) = prefs.getInt(key, defValue)
    override fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    override fun getBoolean(key: String, defValue: Boolean) = prefs.getBoolean(key, defValue)
    override fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
}
