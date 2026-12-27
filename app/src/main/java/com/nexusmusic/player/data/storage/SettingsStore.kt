package com.nexusmusic.player.data.storage

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent settings storage for NEXUS Music.
 *
 * Stores user preferences locally on the device.
 * Settings survive app restarts and do not require an account.
 */
class SettingsStore(context: Context) {

    private val preferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )

    companion object {
        private const val PREFERENCES_NAME = "nexus_music_settings"

        private const val KEY_CROSSFADE = "crossfade_seconds"
        private const val KEY_GAPLESS = "gapless_playback"
        private const val KEY_AUTOPLAY = "autoplay"
        private const val KEY_RESUME = "resume_playback"
        private const val KEY_HEADPHONE_PAUSE = "pause_on_headphone_disconnect"

        private const val KEY_THEME = "theme"
        private const val KEY_ACCENT = "accent"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_ANIMATION_INTENSITY = "animation_intensity"
        private const val KEY_VISUALIZER = "visualizer_enabled"

        private const val KEY_AUTO_SCAN = "automatic_library_scan"
        private const val KEY_MIN_DURATION = "minimum_track_duration"

        private const val KEY_REPLAY_GAIN = "replay_gain"
        private const val KEY_BASS_BOOST = "bass_boost"
        private const val KEY_VIRTUALIZER = "virtualizer"
        private const val KEY_PREAMP = "preamp"
    }

    // ---------------- PLAYBACK ----------------

    var crossfadeSeconds: Int
        get() = preferences.getInt(KEY_CROSSFADE, 0).coerceIn(0, 10)
        set(value) {
            preferences.edit()
                .putInt(KEY_CROSSFADE, value.coerceIn(0, 10))
                .apply()
        }

    var gaplessPlayback: Boolean
        get() = preferences.getBoolean(KEY_GAPLESS, true)
        set(value) {
            preferences.edit().putBoolean(KEY_GAPLESS, value).apply()
        }

    var autoplay: Boolean
        get() = preferences.getBoolean(KEY_AUTOPLAY, false)
        set(value) {
            preferences.edit().putBoolean(KEY_AUTOPLAY, value).apply()
        }

    var resumePlayback: Boolean
        get() = preferences.getBoolean(KEY_RESUME, true)
        set(value) {
            preferences.edit().putBoolean(KEY_RESUME, value).apply()
        }

    var pauseOnHeadphoneDisconnect: Boolean
        get() = preferences.getBoolean(KEY_HEADPHONE_PAUSE, true)
        set(value) {
            preferences.edit().putBoolean(KEY_HEADPHONE_PAUSE, value).apply()
        }

    // ---------------- APPEARANCE ----------------

    var theme: String
        get() = preferences.getString(KEY_THEME, "OBSIDIAN") ?: "OBSIDIAN"
        set(value) {
            preferences.edit()
                .putString(KEY_THEME, value)
                .apply()
        }

    var accent: String
        get() = preferences.getString(KEY_ACCENT, "VIOLET") ?: "VIOLET"
        set(value) {
            preferences.edit()
                .putString(KEY_ACCENT, value)
                .apply()
        }

    var animationsEnabled: Boolean
        get() = preferences.getBoolean(KEY_ANIMATIONS, true)
        set(value) {
            preferences.edit()
                .putBoolean(KEY_ANIMATIONS, value)
                .apply()
        }

    var animationIntensity: Float
        get() = preferences.getFloat(KEY_ANIMATION_INTENSITY, 1f)
            .coerceIn(0f, 1.5f)
        set(value) {
            preferences.edit()
                .putFloat(KEY_ANIMATION_INTENSITY, value.coerceIn(0f, 1.5f))
                .apply()
        }

    var visualizerEnabled: Boolean
        get() = preferences.getBoolean(KEY_VISUALIZER, true)
        set(value) {
            preferences.edit()
                .putBoolean(KEY_VISUALIZER, value)
                .apply()
        }

    // ---------------- LIBRARY ----------------

    var automaticLibraryScan: Boolean
        get() = preferences.getBoolean(KEY_AUTO_SCAN, true)
        set(value) {
            preferences.edit()
                .putBoolean(KEY_AUTO_SCAN, value)
                .apply()
        }

    var minimumTrackDurationSeconds: Int
        get() = preferences.getInt(KEY_MIN_DURATION, 30)
            .coerceIn(0, 600)
        set(value) {
            preferences.edit()
                .putInt(KEY_MIN_DURATION, value.coerceIn(0, 600))
                .apply()
        }

    // ---------------- AUDIO ----------------

    var replayGain: String
        get() = preferences.getString(KEY_REPLAY_GAIN, "OFF") ?: "OFF"
        set(value) {
            preferences.edit()
                .putString(KEY_REPLAY_GAIN, value)
                .apply()
        }

    var bassBoost: Int
        get() = preferences.getInt(KEY_BASS_BOOST, 0).coerceIn(0, 100)
        set(value) {
            preferences.edit()
                .putInt(KEY_BASS_BOOST, value.coerceIn(0, 100))
                .apply()
        }

    var virtualizer: Int
        get() = preferences.getInt(KEY_VIRTUALIZER, 0).coerceIn(0, 100)
        set(value) {
            preferences.edit()
                .putInt(KEY_VIRTUALIZER, value.coerceIn(0, 100))
                .apply()
        }

    var preamp: Float
        get() = preferences.getFloat(KEY_PREAMP, 0f).coerceIn(-12f, 12f)
        set(value) {
            preferences.edit()
                .putFloat(KEY_PREAMP, value.coerceIn(-12f, 12f))
                .apply()
        }

    // ---------------- MANAGEMENT ----------------

    fun resetAll() {
        preferences.edit().clear().apply()
    }

    fun contains(key: String): Boolean {
        return preferences.contains(key)
    }
}