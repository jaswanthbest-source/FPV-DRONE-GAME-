package com.example.data

import android.content.Context
import com.example.game.FlightMode
import com.example.game.LightingMood

/**
 * Local preference store for personal best time, flight mode, hover assist, lighting mood & toggles.
 */
class BestTimeStore(context: Context) {

    private val prefs = context.getSharedPreferences("jungle_fpv_prefs", Context.MODE_PRIVATE)

    fun getBestTimeMs(): Long? {
        val v = prefs.getLong(KEY_BEST_TIME_MS, -1L)
        return if (v > 0L) v else null
    }

    fun submitCourseTime(timeMs: Long): Boolean {
        val current = getBestTimeMs()
        if (current == null || timeMs < current) {
            prefs.edit().putLong(KEY_BEST_TIME_MS, timeMs).apply()
            return true
        }
        return false
    }

    fun isMuted(): Boolean = prefs.getBoolean(KEY_MUTED, false)
    fun setMuted(muted: Boolean) { prefs.edit().putBoolean(KEY_MUTED, muted).apply() }

    fun showTouchSticks(): Boolean = prefs.getBoolean(KEY_SHOW_STICKS, true)
    fun setShowTouchSticks(show: Boolean) { prefs.edit().putBoolean(KEY_SHOW_STICKS, show).apply() }

    fun getFlightMode(): FlightMode = when (prefs.getString(KEY_FLIGHT_MODE, FlightMode.EASY_AUTO.name)) {
        FlightMode.HARD_ACRO.name -> FlightMode.HARD_ACRO
        else -> FlightMode.EASY_AUTO
    }
    fun setFlightMode(mode: FlightMode) { prefs.edit().putString(KEY_FLIGHT_MODE, mode.name).apply() }

    fun isHoverAssist(): Boolean = prefs.getBoolean(KEY_HOVER_ASSIST, true)
    fun setHoverAssist(enabled: Boolean) { prefs.edit().putBoolean(KEY_HOVER_ASSIST, enabled).apply() }

    fun getLightingMood(): LightingMood = when (prefs.getString(KEY_MOOD, LightingMood.MIST.name)) {
        LightingMood.MORNING.name -> LightingMood.MORNING
        LightingMood.STORM.name -> LightingMood.STORM
        else -> LightingMood.MIST
    }
    fun setLightingMood(mood: LightingMood) { prefs.edit().putString(KEY_MOOD, mood.name).apply() }

    companion object {
        private const val KEY_BEST_TIME_MS = "best_time_ms"
        private const val KEY_MUTED = "muted"
        private const val KEY_SHOW_STICKS = "show_sticks"
        private const val KEY_FLIGHT_MODE = "flight_mode"
        private const val KEY_HOVER_ASSIST = "hover_assist"
        private const val KEY_MOOD = "lighting_mood"
    }
}
