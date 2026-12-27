package com.nexusmusic.player.feature.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.nexusmusic.player.data.storage.SettingsStore
import com.nexusmusic.player.feature.settings.audio.AudioStudioConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.roundToInt

// ================================================================
// OPTIONS
// ================================================================

/**
 * Allowed values for every multiple-choice setting.
 */
object SettingsOptions {
    val themes = listOf("OBSIDIAN", "MIDNIGHT")
    val accents = listOf("VIOLET", "CHAMPAGNE", "BLUE")
    val replayGainModes = listOf("OFF", "TRACK", "ALBUM")
}

/**
 * One-tap sound presets built on the existing audio settings.
 * Boosted profiles lower the preamp to leave some headroom.
 */
enum class SoundProfile(
    val label: String,
    val caption: String,
    val bassBoost: Int,
    val virtualizer: Int,
    val preamp: Float
) {
    PURE("Pure", "Untouched signal", 0, 0, 0f),
    WARM("Warm", "Gentle low end", 30, 10, -1f),
    DEEP("Deep", "Heavy bass", 65, 20, -3f),
    WIDE("Wide", "Open soundstage", 15, 60, -1.5f)
}

// ================================================================
// UI STATE
// ================================================================

/**
 * Immutable UI state for NEXUS Music settings.
 */
data class SettingsUiState(
    // Playback
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val autoplay: Boolean = false,
    val resumePlayback: Boolean = true,
    val pauseOnHeadphoneDisconnect: Boolean = true,

    // Appearance
    val theme: String = "OBSIDIAN",
    val accent: String = "VIOLET",
    val animationsEnabled: Boolean = true,
    val animationIntensity: Float = 1f,
    val visualizerEnabled: Boolean = true,

    // Library
    val automaticLibraryScan: Boolean = true,
    val minimumTrackDurationSeconds: Int = 30,

    // Audio
    val replayGain: String = "OFF",
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val preamp: Float = 0f
) {
    /** The preset matching the current values, or null for a custom mix. */
    val soundProfile: SoundProfile?
        get() = SoundProfile.values().firstOrNull {
            it.bassBoost == bassBoost &&
                    it.virtualizer == virtualizer &&
                    abs(it.preamp - preamp) < 0.05f
        }
}

// ================================================================
// VIEW MODEL
// ================================================================

/**
 * SettingsViewModel
 *
 * Responsibilities:
 * - Loads and validates persisted settings.
 * - Exposes observable settings and audio-engine configuration.
 * - Saves changes through SettingsStore.
 * - Keeps the Audio Studio configuration in step with the sliders.
 * - Supports resetting all settings.
 */
class SettingsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(
        application.applicationContext
    )

    private val _uiState = MutableStateFlow(loadSettings())

    val uiState: StateFlow<SettingsUiState> =
        _uiState.asStateFlow()

    // Lives here so EQ choices survive rotation and recomposition.
    private val _audioConfig = MutableStateFlow(
        AudioStudioConfig().withSettings(_uiState.value)
    )

    val audioConfig: StateFlow<AudioStudioConfig> =
        _audioConfig.asStateFlow()

    // ---------------------------------------------------------
    // LOAD SETTINGS
    // ---------------------------------------------------------

    private fun loadSettings(): SettingsUiState {
        return SettingsUiState(
            crossfadeSeconds =
                settingsStore.crossfadeSeconds.coerceIn(0, 10),
            gaplessPlayback = settingsStore.gaplessPlayback,
            autoplay = settingsStore.autoplay,
            resumePlayback = settingsStore.resumePlayback,
            pauseOnHeadphoneDisconnect =
                settingsStore.pauseOnHeadphoneDisconnect,

            theme = settingsStore.theme
                .asOption(SettingsOptions.themes),
            accent = settingsStore.accent
                .asOption(SettingsOptions.accents),
            animationsEnabled = settingsStore.animationsEnabled,
            animationIntensity =
                settingsStore.animationIntensity.coerceIn(0f, 1.5f),
            visualizerEnabled = settingsStore.visualizerEnabled,

            automaticLibraryScan =
                settingsStore.automaticLibraryScan,
            minimumTrackDurationSeconds =
                settingsStore.minimumTrackDurationSeconds.coerceIn(0, 600),

            replayGain = settingsStore.replayGain
                .asOption(SettingsOptions.replayGainModes),
            bassBoost = settingsStore.bassBoost.coerceIn(0, 100),
            virtualizer = settingsStore.virtualizer.coerceIn(0, 100),
            preamp = settingsStore.preamp.coerceIn(-12f, 12f)
        )
    }

    /**
     * Reload settings from persistent storage.
     */
    fun refreshSettings() {
        _uiState.value = loadSettings()
        syncAudioConfig()
    }

    // ---------------------------------------------------------
    // PLAYBACK SETTINGS
    // ---------------------------------------------------------

    fun setCrossfadeSeconds(value: Int) {
        val safeValue = value.coerceIn(0, 10)
        settingsStore.crossfadeSeconds = safeValue
        _uiState.update { it.copy(crossfadeSeconds = safeValue) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        settingsStore.gaplessPlayback = enabled
        _uiState.update { it.copy(gaplessPlayback = enabled) }
    }

    fun setAutoplay(enabled: Boolean) {
        settingsStore.autoplay = enabled
        _uiState.update { it.copy(autoplay = enabled) }
    }

    fun setResumePlayback(enabled: Boolean) {
        settingsStore.resumePlayback = enabled
        _uiState.update { it.copy(resumePlayback = enabled) }
    }

    fun setPauseOnHeadphoneDisconnect(enabled: Boolean) {
        settingsStore.pauseOnHeadphoneDisconnect = enabled
        _uiState.update { it.copy(pauseOnHeadphoneDisconnect = enabled) }
    }

    // ---------------------------------------------------------
    // APPEARANCE SETTINGS
    // ---------------------------------------------------------

    fun setTheme(value: String) {
        val safeValue = value.asOption(SettingsOptions.themes)
        settingsStore.theme = safeValue
        _uiState.update { it.copy(theme = safeValue) }
    }

    fun setAccent(value: String) {
        val safeValue = value.asOption(SettingsOptions.accents)
        settingsStore.accent = safeValue
        _uiState.update { it.copy(accent = safeValue) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        settingsStore.animationsEnabled = enabled
        _uiState.update { it.copy(animationsEnabled = enabled) }
    }

    fun setAnimationIntensity(value: Float) {
        val safeValue = value.coerceIn(0f, 1.5f)
        settingsStore.animationIntensity = safeValue
        _uiState.update { it.copy(animationIntensity = safeValue) }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        settingsStore.visualizerEnabled = enabled
        _uiState.update { it.copy(visualizerEnabled = enabled) }
    }

    // ---------------------------------------------------------
    // LIBRARY SETTINGS
    // ---------------------------------------------------------

    fun setAutomaticLibraryScan(enabled: Boolean) {
        settingsStore.automaticLibraryScan = enabled
        _uiState.update { it.copy(automaticLibraryScan = enabled) }
    }

    fun setMinimumTrackDurationSeconds(value: Int) {
        val safeValue = value.coerceIn(0, 600)
        settingsStore.minimumTrackDurationSeconds = safeValue
        _uiState.update { it.copy(minimumTrackDurationSeconds = safeValue) }
    }

    // ---------------------------------------------------------
    // AUDIO SETTINGS
    // ---------------------------------------------------------

    fun setReplayGain(value: String) {
        val safeValue = value.asOption(SettingsOptions.replayGainModes)
        settingsStore.replayGain = safeValue
        _uiState.update { it.copy(replayGain = safeValue) }
        syncAudioConfig()
    }

    fun setBassBoost(value: Int) {
        val safeValue = value.coerceIn(0, 100)
        settingsStore.bassBoost = safeValue
        _uiState.update { it.copy(bassBoost = safeValue) }
        syncAudioConfig()
    }

    fun setVirtualizer(value: Int) {
        val safeValue = value.coerceIn(0, 100)
        settingsStore.virtualizer = safeValue
        _uiState.update { it.copy(virtualizer = safeValue) }
        syncAudioConfig()
    }

    fun setPreamp(value: Float) {
        val safeValue = value.coerceIn(-12f, 12f)
        settingsStore.preamp = safeValue
        _uiState.update { it.copy(preamp = safeValue) }
        syncAudioConfig()
    }

    fun applySoundProfile(profile: SoundProfile) {
        setBassBoost(profile.bassBoost)
        setVirtualizer(profile.virtualizer)
        setPreamp(profile.preamp)
    }

    /**
     * Accepts the complete configuration from Audio Studio and
     * persists the values that SettingsStore supports.
     */
    fun applyStudioConfig(config: AudioStudioConfig) {
        setBassBoost(config.bassEnhancement.roundToInt())
        setVirtualizer(config.virtualizer.roundToInt())
        setPreamp(config.preampDb)
        setReplayGain(config.replayGainMode)

        // Assigned last so the studio's exact values are kept.
        _audioConfig.value = config
    }

    // ---------------------------------------------------------
    // RESET SETTINGS
    // ---------------------------------------------------------

    fun resetAllSettings() {
        settingsStore.resetAll()
        _uiState.value = loadSettings()
        _audioConfig.value =
            AudioStudioConfig().withSettings(_uiState.value)
    }

    // ---------------------------------------------------------
    // INTERNAL
    // ---------------------------------------------------------

    private fun syncAudioConfig() {
        _audioConfig.update { it.withSettings(_uiState.value) }
    }

    private fun AudioStudioConfig.withSettings(
        settings: SettingsUiState
    ): AudioStudioConfig = copy(
        bassEnhancement = settings.bassBoost.toFloat(),
        virtualizer = settings.virtualizer.toFloat(),
        preampDb = settings.preamp,
        replayGainMode = settings.replayGain
    )

    private fun String.asOption(options: List<String>): String =
        options.firstOrNull { it.equals(this, ignoreCase = true) }
            ?: options.first()
}