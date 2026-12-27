package com.nexusmusic.player.data.playback

import android.app.PendingIntent
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionError
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.nexusmusic.player.data.storage.SettingsStore
import com.nexusmusic.player.feature.settings.audio.AudioProcessingController
import com.nexusmusic.player.feature.settings.audio.AudioStudioConfig

/** Background playback, system media controls and audio effects. */
@UnstableApi
class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_SET_AUDIO_CONFIG = "com.nexusmusic.player.action.SET_AUDIO_CONFIG"
    }

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val effects = AudioProcessingController()
    private var audioConfig = AudioStudioConfig()
    private var sessionId = 0

    override fun onCreate() {
        super.onCreate()
        val exo = ExoPlayer.Builder(this).build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        exo.setHandleAudioBecomingNoisy(SettingsStore(this).pauseOnHeadphoneDisconnect)
        exo.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                attachEffects(audioSessionId)
            }
        })
        // The first session ID may already exist, with no change event to follow
        attachEffects(exo.audioSessionId)
        player = exo

        val builder = MediaSession.Builder(this, exo).setCallback(SessionCallback())
        // Tapping the notification opens the app
        packageManager.getLaunchIntentForPackage(packageName)?.let {
            builder.setSessionActivity(
                PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
            )
        }
        mediaSession = builder.build()
    }

    private fun attachEffects(id: Int) {
        if (id <= 0) {
            sessionId = 0
            effects.detach()
        } else if (id != sessionId) {
            sessionId = id
            effects.attachToAudioSession(id, audioConfig)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    private inner class SessionCallback : MediaSession.Callback {

        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.ConnectionResult> {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
            if (controller.isTrusted) {
                commands.add(SessionCommand(ACTION_SET_AUDIO_CONFIG, Bundle.EMPTY))
            }
            return Futures.immediateFuture(
                MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    .setAvailableSessionCommands(commands.build())
                    .build()
            )
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != ACTION_SET_AUDIO_CONFIG) {
                return super.onCustomCommand(session, controller, customCommand, args)
            }
            if (!controller.isTrusted) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
            }
            parse(args)?.let {
                audioConfig = it
                effects.update(it)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun parse(b: Bundle): AudioStudioConfig? {
        val gains = b.getFloatArray("bandGainsDb")?.toList()
        if (gains == null || gains.size != 10) return null
        fun value(key: String, default: Float, min: Float, max: Float) =
            b.getFloat(key, default).let { if (it.isNaN()) default else it.coerceIn(min, max) }
        return AudioStudioConfig(
            equalizerEnabled = b.getBoolean("equalizerEnabled", true),
            bandGainsDb = gains.map { if (it.isNaN()) 0f else it.coerceIn(-12f, 12f) },
            preampDb = value("preampDb", 0f, -12f, 12f),
            bassEnhancement = value("bassEnhancement", 0f, 0f, 100f),
            bassReduction = value("bassReduction", 0f, 0f, 100f),
            treble = value("treble", 0f, -100f, 100f),
            stereoWidth = value("stereoWidth", 50f, 0f, 100f),
            virtualizer = value("virtualizer", 0f, 0f, 100f),
            limiterEnabled = b.getBoolean("limiterEnabled", true),
            replayGainMode = b.getString("replayGainMode")?.uppercase()
                ?.takeIf { it in setOf("OFF", "TRACK", "ALBUM") } ?: "OFF"
        )
    }

    override fun onDestroy() {
        effects.detach()
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }
}