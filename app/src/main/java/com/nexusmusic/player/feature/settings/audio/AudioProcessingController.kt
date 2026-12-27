package com.nexusmusic.player.feature.settings.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.ln

/**
 * SONIC NOIR Audio Processing Controller
 *
 * Manages Android audio effects for one Media3 audio session.
 *
 * Supported:
 * - Hardware/device Equalizer
 * - BassBoost
 * - Virtualizer
 * - Ten-band EQ configuration mapped to device-supported bands
 * - Bass reduction fallback through EQ
 * - Treble adjustment through EQ
 * - Preamp approximation through EQ
 *
 * Not implemented by Android's basic audio effects:
 * - True stereo width processing
 * - ReplayGain Track / Album analysis
 * - Guaranteed peak limiting
 *
 * Lifecycle:
 * attachToAudioSession() -> update() -> detach()
 */
class AudioProcessingController {

    companion object {
        private const val BAND_COUNT = 10

        private val TARGET_FREQUENCIES = floatArrayOf(
            31f,
            62f,
            125f,
            250f,
            500f,
            1000f,
            2000f,
            4000f,
            8000f,
            16000f
        )

        private const val MAX_EFFECT_STRENGTH = 1000
    }

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private var currentSessionId: Int = 0
    private var released = false

    private var currentConfig = AudioStudioConfig()

    private var equalizerBandCount = 0
    private var equalizerBandRange = ShortArray(0)
    private var equalizerAvailable = false
    private var bassAvailable = false
    private var virtualizerAvailable = false

    private val mutableStatus = MutableStateFlow(AudioProcessingStatus())

    val status: StateFlow<AudioProcessingStatus> =
        mutableStatus.asStateFlow()

    /**
     * Attach audio effects to a Media3 audio session.
     *
     * Call this when the player's audio session becomes available
     * or changes.
     */
    @Synchronized
    fun attachToAudioSession(
        audioSessionId: Int,
        initialConfig: AudioStudioConfig = currentConfig
    ) {
        if (audioSessionId <= 0) {
            updateStatus(
                attached = false,
                sessionId = audioSessionId,
                messages = listOf("Waiting for a valid audio session.")
            )
            return
        }

        if (
            currentSessionId == audioSessionId &&
            !released &&
            isAttached()
        ) {
            update(initialConfig)
            return
        }

        releaseEffects()

        currentSessionId = audioSessionId
        released = false
        currentConfig = initialConfig

        val messages = mutableListOf<String>()

        createEqualizer(audioSessionId, messages)
        createBassBoost(audioSessionId, messages)
        createVirtualizer(audioSessionId, messages)

        updateStatus(
            attached = isAttached(),
            sessionId = audioSessionId,
            messages = messages
        )

        applyInternal(initialConfig)
    }

    /**
     * Apply an updated Audio Studio configuration.
     */
    @Synchronized
    fun update(config: AudioStudioConfig) {
        currentConfig = config

        if (!isAttached()) {
            return
        }

        applyInternal(config)
    }

    /**
     * Detach and release every effect.
     *
     * Call this when the player is released or its audio session
     * is no longer valid.
     */
    @Synchronized
    fun detach() {
        releaseEffects()

        currentSessionId = 0
        released = true

        updateStatus(
            attached = false,
            sessionId = 0,
            messages = listOf("Audio processing released.")
        )
    }

    /**
     * Release all native Android audio effects safely.
     */
    @Synchronized
    private fun releaseEffects() {
        runCatching { equalizer?.enabled = false }
        runCatching { bassBoost?.enabled = false }
        runCatching { virtualizer?.enabled = false }

        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }

        equalizer = null
        bassBoost = null
        virtualizer = null

        equalizerBandCount = 0
        equalizerBandRange = ShortArray(0)

        equalizerAvailable = false
        bassAvailable = false
        virtualizerAvailable = false
    }

    /**
     * Create the device Equalizer.
     */
    private fun createEqualizer(
        sessionId: Int,
        messages: MutableList<String>
    ) {
        try {
            val effect = Equalizer(0, sessionId)

            val bands = effect.numberOfBands.toInt()
            val range = effect.bandLevelRange

            if (bands <= 0 || range.size < 2) {
                effect.release()
                messages += "Device Equalizer has no usable bands."
                return
            }

            equalizer = effect
            equalizerBandCount = bands
            equalizerBandRange = range
            equalizerAvailable = true

            messages += "Equalizer connected: $bands device bands."

        } catch (exception: Exception) {
            equalizer = null
            equalizerAvailable = false

            messages += "Equalizer unavailable: ${exception.message.orUnknown()}"
        }
    }

    /**
     * Create the native BassBoost effect.
     */
    private fun createBassBoost(
        sessionId: Int,
        messages: MutableList<String>
    ) {
        try {
            val effect = BassBoost(0, sessionId)

            if (!effect.strengthSupported) {
                messages += "BassBoost does not support adjustable strength."
            }

            bassBoost = effect
            bassAvailable = true

            messages += "Bass enhancement connected."

        } catch (exception: Exception) {
            bassBoost = null
            bassAvailable = false

            messages += "BassBoost unavailable: ${exception.message.orUnknown()}"
        }
    }

    /**
     * Create the native Virtualizer effect.
     */
    private fun createVirtualizer(
        sessionId: Int,
        messages: MutableList<String>
    ) {
        try {
            val effect = Virtualizer(0, sessionId)

            if (!effect.strengthSupported) {
                messages += "Virtualizer does not support adjustable strength."
            }

            virtualizer = effect
            virtualizerAvailable = true

            messages += "Virtualizer connected."

        } catch (exception: Exception) {
            virtualizer = null
            virtualizerAvailable = false

            messages += "Virtualizer unavailable: ${exception.message.orUnknown()}"
        }
    }

    /**
     * Apply the configuration to the active audio session.
     */
    private fun applyInternal(config: AudioStudioConfig) {
        val messages = mutableListOf<String>()

        val equalizerEnabled = config.equalizerEnabled

        applyEqualizer(config, messages)
        applyBassBoost(config)
        applyVirtualizer(config)

        messages += if (equalizerEnabled) {
            "Equalizer configuration applied."
        } else {
            "Equalizer disabled."
        }

        if (config.limiterEnabled) {
            messages += "Limiter is not provided by this controller."
        }

        if (config.stereoWidth != 50f) {
            messages += "Stereo width requires a separate DSP implementation."
        }

        if (config.replayGainMode != "OFF") {
            messages += "ReplayGain requires track or album gain metadata."
        }

        updateStatus(
            attached = isAttached(),
            sessionId = currentSessionId,
            messages = messages
        )
    }

    /**
     * Map the ten NEXUS EQ bands to the device's actual EQ bands.
     *
     * Device equalizers have different frequency layouts, so this
     * uses logarithmic frequency interpolation.
     */
    private fun applyEqualizer(
        config: AudioStudioConfig,
        messages: MutableList<String>
    ) {
        val effect = equalizer ?: return

        try {
            val enabled = config.equalizerEnabled

            if (!enabled) {
                effect.enabled = false
                return
            }

            val range = equalizerBandRange

            if (range.size < 2) {
                messages += "Equalizer band range is invalid."
                return
            }

            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()

            val gains = config.effectiveGains()

            for (bandIndex in 0 until equalizerBandCount) {
                val band = bandIndex.toShort()

                val centerFrequencyHz =
                    effect.getCenterFreq(band).toFloat() / 1000f

                if (centerFrequencyHz <= 0f) continue

                val eqGain = interpolateGain(
                    frequencyHz = centerFrequencyHz,
                    gains = gains
                )

                /*
                 * Android Equalizer exposes band levels in millibels.
                 * Convert dB to millibels.
                 */
                val requestedGainDb = eqGain + config.preampDb

                val millibels = (requestedGainDb * 100f)
                    .toInt()
                    .coerceIn(minLevel, maxLevel)

                effect.setBandLevel(
                    band,
                    millibels.toShort()
                )
            }

            effect.enabled = true

        } catch (exception: Exception) {
            messages += "Equalizer update failed: ${exception.message.orUnknown()}"
        }
    }

    /**
     * Apply native bass enhancement.
     *
     * If BassBoost is unavailable, low-frequency EQ adjustment
     * remains available through effectiveGains().
     */
    private fun applyBassBoost(config: AudioStudioConfig) {
        val effect = bassBoost ?: return

        runCatching {
            val strength = (
                    config.bassEnhancement
                        .coerceIn(0f, 100f) * 10f
                    ).toInt()
                .coerceIn(0, MAX_EFFECT_STRENGTH)
                .toShort()

            effect.setStrength(strength)

            effect.enabled =
                config.equalizerEnabled &&
                        config.bassEnhancement > 0f
        }
    }

    /**
     * Apply native Virtualizer.
     */
    private fun applyVirtualizer(config: AudioStudioConfig) {
        val effect = virtualizer ?: return

        runCatching {
            val strength = (
                    config.virtualizer
                        .coerceIn(0f, 100f) * 10f
                    ).toInt()
                .coerceIn(0, MAX_EFFECT_STRENGTH)
                .toShort()

            effect.setStrength(strength)

            effect.enabled =
                config.equalizerEnabled &&
                        config.virtualizer > 0f
        }
    }

    /**
     * Interpolate gain between the ten NEXUS EQ frequencies.
     */
    private fun interpolateGain(
        frequencyHz: Float,
        gains: List<Float>
    ): Float {
        if (gains.isEmpty()) return 0f

        if (frequencyHz <= TARGET_FREQUENCIES.first()) {
            return gains.first()
        }

        if (frequencyHz >= TARGET_FREQUENCIES.last()) {
            return gains.last()
        }

        for (index in 0 until TARGET_FREQUENCIES.lastIndex) {
            val lowerFrequency = TARGET_FREQUENCIES[index]
            val upperFrequency = TARGET_FREQUENCIES[index + 1]

            if (
                frequencyHz >= lowerFrequency &&
                frequencyHz <= upperFrequency
            ) {
                val position = (
                        ln(frequencyHz / lowerFrequency) /
                                ln(upperFrequency / lowerFrequency)
                        ).coerceIn(0f, 1f)

                val lowerGain = gains.getOrElse(index) { 0f }
                val upperGain = gains.getOrElse(index + 1) { 0f }

                return lowerGain +
                        (upperGain - lowerGain) * position
            }
        }

        return 0f
    }

    /**
     * Check whether at least one effect is attached.
     */
    private fun isAttached(): Boolean {
        return !released &&
                currentSessionId > 0 &&
                (
                        equalizer != null ||
                                bassBoost != null ||
                                virtualizer != null
                        )
    }

    /**
     * Publish processing availability to the UI.
     */
    private fun updateStatus(
        attached: Boolean,
        sessionId: Int,
        messages: List<String>
    ) {
        mutableStatus.value = AudioProcessingStatus(
            attached = attached,
            sessionId = sessionId,
            equalizerAvailable = equalizerAvailable,
            bassBoostAvailable = bassAvailable,
            virtualizerAvailable = virtualizerAvailable,
            bandCount = equalizerBandCount,
            unsupportedFeatures = buildList {
                add("Stereo width DSP")
                add("ReplayGain processing")
                add("True peak limiter")
            },
            messages = messages.distinct()
        )
    }

    private fun String?.orUnknown(): String {
        return this?.takeIf { it.isNotBlank() } ?: "Unknown error"
    }
}

/**
 * Shared EQ calculation.
 *
 * Used by both the response graph and the audio controller.
 */
fun AudioStudioConfig.effectiveGains(): List<Float> {
    if (!equalizerEnabled) {
        return List(10) { 0f }
    }

    return List(10) { index ->
        var gain = bandGainsDb.getOrElse(index) { 0f }

        if (index < 3) {
            gain -= bassReduction.coerceIn(0f, 100f) / 100f * 8f
        }

        if (index >= 7) {
            gain += treble.coerceIn(-100f, 100f) / 100f * 6f
        }

        gain.coerceIn(-12f, 12f)
    }
}

/**
 * Audio processing availability information.
 */
data class AudioProcessingStatus(
    val attached: Boolean = false,
    val sessionId: Int = 0,
    val equalizerAvailable: Boolean = false,
    val bassBoostAvailable: Boolean = false,
    val virtualizerAvailable: Boolean = false,
    val bandCount: Int = 0,
    val unsupportedFeatures: List<String> = emptyList(),
    val messages: List<String> = emptyList()
)