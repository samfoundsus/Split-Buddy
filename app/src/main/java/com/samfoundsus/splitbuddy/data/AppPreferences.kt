package com.samfoundsus.splitbuddy.data

import android.content.Context
import android.content.SharedPreferences
import com.samfoundsus.splitbuddy.ui.theme.ContrastLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight local preference store for appearance and update settings.
 */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _contrastLevel = MutableStateFlow(
        ContrastLevel.fromKey(prefs.getString(KEY_CONTRAST_LEVEL, ContrastLevel.DEFAULT.key))
    )
    val contrastLevel: StateFlow<ContrastLevel> = _contrastLevel.asStateFlow()

    private val _autoCheckUpdates = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true)
    )
    val autoCheckUpdates: StateFlow<Boolean> = _autoCheckUpdates.asStateFlow()

    fun setContrastLevel(level: ContrastLevel) {
        if (_contrastLevel.value == level) return
        _contrastLevel.value = level
        prefs.edit().putString(KEY_CONTRAST_LEVEL, level.key).apply()
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        if (_autoCheckUpdates.value == enabled) return
        _autoCheckUpdates.value = enabled
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).apply()
    }

    fun getLastUpdateCheckMillis(): Long =
        prefs.getLong(KEY_LAST_UPDATE_CHECK_MILLIS, 0L)

    fun setLastUpdateCheckMillis(timestampMillis: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MILLIS, timestampMillis).apply()
    }

    companion object {
        private const val PREFS_NAME = "split_buddy_prefs"
        private const val KEY_CONTRAST_LEVEL = "contrast_level"
        private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        private const val KEY_LAST_UPDATE_CHECK_MILLIS = "last_update_check_millis"
    }
}
