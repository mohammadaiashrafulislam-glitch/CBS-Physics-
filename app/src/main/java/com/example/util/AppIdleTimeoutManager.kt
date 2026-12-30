package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppTimeoutConfig(
    val enabled: Boolean = true,
    val timeoutMinutes: Int = 10
)

/**
 * Keeps the screen awake and the session active while the user is actively
 * interacting with the app, and automatically logs out after a period of
 * inactivity (default: 10 minutes) both while foregrounded and on resume.
 */
object AppIdleTimeoutManager {
    private const val PREFS_NAME = "cbs_physics_timeout_prefs"
    private const val KEY_ENABLED = "idle_timeout_enabled"
    private const val KEY_MINUTES = "idle_timeout_minutes"
    private const val KEY_LAST_ACTIVITY_EPOCH = "last_activity_epoch_ms"
    private const val KEY_DEFAULT_MIGRATED_10 = "migrated_default_10_min"

    val AVAILABLE_MINUTES = listOf(2, 5, 10, 15, 30)

    private val _configFlow = MutableStateFlow(AppTimeoutConfig())
    val configFlow: StateFlow<AppTimeoutConfig> = _configFlow.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): AppTimeoutConfig {
        val p = prefs(context)
        val migrated = p.getBoolean(KEY_DEFAULT_MIGRATED_10, false)
        val defaultMinutes = if (!migrated) {
            p.edit()
                .putInt(KEY_MINUTES, 10)
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_DEFAULT_MIGRATED_10, true)
                .apply()
            10
        } else {
            p.getInt(KEY_MINUTES, 10).takeIf { it in AVAILABLE_MINUTES } ?: 10
        }
        val cfg = AppTimeoutConfig(
            enabled = p.getBoolean(KEY_ENABLED, true),
            timeoutMinutes = defaultMinutes
        )
        _configFlow.value = cfg
        loaded = true
        return cfg
    }

    fun getConfig(context: Context): AppTimeoutConfig {
        return if (loaded) _configFlow.value else load(context)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val current = getConfig(context)
        val updated = current.copy(enabled = enabled)
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        _configFlow.value = updated
        if (enabled) {
            recordActivity(context)
        }
    }

    fun setTimeoutMinutes(context: Context, minutes: Int) {
        val safe = minutes.takeIf { it in AVAILABLE_MINUTES } ?: 10
        val current = getConfig(context)
        val updated = current.copy(timeoutMinutes = safe)
        prefs(context).edit()
            .putInt(KEY_MINUTES, safe)
            .putBoolean(KEY_DEFAULT_MIGRATED_10, true)
            .apply()
        _configFlow.value = updated
        recordActivity(context)
    }

    fun recordActivity(context: Context, epochMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_ACTIVITY_EPOCH, epochMs).apply()
    }

    fun getLastActivityEpoch(context: Context): Long =
        prefs(context).getLong(KEY_LAST_ACTIVITY_EPOCH, 0L)

    fun isSessionExpired(context: Context, nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        val cfg = getConfig(context)
        if (!cfg.enabled) return false
        val last = getLastActivityEpoch(context)
        if (last <= 0L) return false
        val timeoutMs = cfg.timeoutMinutes * 60_000L
        return (nowEpochMs - last) >= timeoutMs
    }

    fun clearActivity(context: Context) {
        prefs(context).edit().remove(KEY_LAST_ACTIVITY_EPOCH).apply()
    }
}
