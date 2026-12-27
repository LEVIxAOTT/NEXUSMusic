package com.nexusmusic.player.data.playback

import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.os.Bundle
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.feature.settings.audio.AudioStudioConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Talks to PlaybackService. Call from the main thread only. */
@UnstableApi
class PlaybackController(context: Context) {

    private val appContext = context.applicationContext
    private var future: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var released = false
    private var queue: List<Track> = emptyList()
    // Actions requested before the connection is ready
    private val pending = mutableListOf<(MediaController) -> Unit>()

    private val mutableState = MutableStateFlow(PlaybackControllerState())
    val state: StateFlow<PlaybackControllerState> = mutableState.asStateFlow()

    val isConnected: Boolean get() = mediaController != null
    val isConnecting: Boolean get() = future != null

    fun connect() {
        if (released || mediaController != null || future != null) return
        mutableState.value = mutableState.value.copy(isConnecting = true, connectionError = null)
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val request = MediaController.Builder(appContext, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    mediaController = null
                    mutableState.value = PlaybackControllerState()
                }
            })
            .buildAsync()
        future = request
        request.addListener({
            future = null
            if (released) return@addListener
            try {
                val controller = request.get()
                mediaController = controller
                controller.addListener(listener)
                readQueue(controller)
                pending.toList().also { pending.clear() }.forEach { it(controller) }
                sync(controller)
            } catch (e: Exception) {
                pending.clear()
                mutableState.value = mutableState.value.copy(
                    isConnecting = false,
                    connectionError = e.cause?.message ?: e.message ?: "Playback connection failed."
                )
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    private val listener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                mediaController?.let(::readQueue)
            }
        }

        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    // The service's playlist is the single source of truth for the queue
    private fun readQueue(player: Player) {
        queue = List(player.mediaItemCount) { player.getMediaItemAt(it).toTrack() }
    }

    private fun sync(player: Player) {
        if (released) return
        val index = player.currentMediaItemIndex
        mutableState.value = PlaybackControllerState(
            isConnected = true,
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            playbackState = player.playbackState,
            currentTrack = queue.getOrNull(index),
            queue = queue,
            currentPositionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET && it >= 0L } ?: 0L,
            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
            currentQueueIndex = if (queue.isEmpty()) -1 else index,
            queueSize = player.mediaItemCount,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            playbackSpeed = player.playbackParameters.speed,
            volume = player.volume,
            errorMessage = player.playerError?.message
        )
    }

    /** Re-reads the position. The player sends no events while time passes. */
    fun refresh() {
        mediaController?.let(::sync)
    }

    private fun withController(action: (MediaController) -> Unit) {
        if (released) return
        val controller = mediaController
        if (controller != null) {
            action(controller)
        } else {
            pending.add(action)
            connect()
        }
    }

    private fun MediaController.start() {
        if (playbackState == Player.STATE_IDLE) prepare()
        if (playbackState == Player.STATE_ENDED) seekToDefaultPosition()
        play()
    }

    fun play(track: Track) = playQueue(listOf(track))

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        if (tracks.isEmpty()) return
        val items = tracks.map { it.toMediaItem() }
        withController {
            it.setMediaItems(items, startIndex.coerceIn(0, items.lastIndex), startPositionMs.coerceAtLeast(0L))
            it.prepare()
            it.play()
        }
    }

    fun addToQueue(track: Track) = addAllToQueue(listOf(track))

    fun addAllToQueue(tracks: List<Track>) {
        if (tracks.isNotEmpty()) withController { c -> c.addMediaItems(tracks.map { it.toMediaItem() }) }
    }

    fun playQueueItem(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) {
            it.seekToDefaultPosition(index)
            it.start()
        }
    }

    fun removeQueueItem(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }

    // Moves in place, so the music doesn't restart
    fun moveQueueItem(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to)
    }

    fun clearQueue() = withController { it.clearMediaItems() }
    fun play() = withController { it.start() }
    fun resume() = play()
    fun pause() = withController { it.pause() }
    fun stop() = withController { it.stop() }
    fun togglePlayPause() = withController { if (it.isPlaying) it.pause() else it.start() }
    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    // Restarts the song if it's a few seconds in, otherwise goes back one
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs.coerceAtLeast(0L)) }

    fun seekForward(seconds: Long = 10L) = withController {
        val target = it.currentPosition + seconds * 1000L
        it.seekTo(if (it.duration > 0L) target.coerceAtMost(it.duration) else target)
    }

    fun seekBackward(seconds: Long = 10L) = withController {
        it.seekTo((it.currentPosition - seconds * 1000L).coerceAtLeast(0L))
    }

    fun setShuffleEnabled(enabled: Boolean) = withController { it.shuffleModeEnabled = enabled }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeatMode() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setRepeatMode(mode: Int) {
        if (mode in Player.REPEAT_MODE_OFF..Player.REPEAT_MODE_ALL) withController { it.repeatMode = mode }
    }

    fun setPlaybackSpeed(speed: Float) =
        withController { it.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 3f)) }

    fun setVolume(volume: Float) = withController { it.volume = volume.coerceIn(0f, 1f) }

    fun getQueueSize(): Int = mediaController?.mediaItemCount ?: 0
    fun getCurrentQueueIndex(): Int = mediaController?.currentMediaItemIndex ?: -1

    /** Returns null if not connected yet. The config is then sent on connection. */
    fun setAudioConfig(config: AudioStudioConfig): ListenableFuture<SessionResult>? {
        val args = Bundle().apply {
            putBoolean("equalizerEnabled", config.equalizerEnabled)
            putFloatArray("bandGainsDb", FloatArray(10) { config.bandGainsDb.getOrElse(it) { 0f } })
            putFloat("preampDb", config.preampDb)
            putFloat("bassEnhancement", config.bassEnhancement)
            putFloat("bassReduction", config.bassReduction)
            putFloat("treble", config.treble)
            putFloat("stereoWidth", config.stereoWidth)
            putFloat("virtualizer", config.virtualizer)
            putBoolean("limiterEnabled", config.limiterEnabled)
            putString("replayGainMode", config.replayGainMode)
        }
        val command = SessionCommand(PlaybackService.ACTION_SET_AUDIO_CONFIG, Bundle.EMPTY)
        val controller = mediaController
        if (controller != null) return controller.sendCustomCommand(command, args)
        withController { it.sendCustomCommand(command, args) }
        return null
    }

    // Extra fields travel with each item, so the queue survives an app restart
    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("albumId", albumId)
            putLong("durationMs", durationMs)
            putLong("sizeBytes", sizeBytes)
        }
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title).setArtist(artist).setAlbumTitle(album).setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun MediaItem.toTrack(): Track {
        val id = mediaId.toLongOrNull() ?: 0L
        val extras = mediaMetadata.extras
        return Track(
            id = id,
            uri = requestMetadata.mediaUri
                ?: ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
            title = mediaMetadata.title?.toString().orEmpty(),
            artist = mediaMetadata.artist?.toString().orEmpty(),
            album = mediaMetadata.albumTitle?.toString().orEmpty(),
            albumId = extras?.getLong("albumId") ?: 0L,
            durationMs = extras?.getLong("durationMs") ?: 0L,
            sizeBytes = extras?.getLong("sizeBytes") ?: 0L
        )
    }

    fun release() {
        if (released) return
        released = true
        pending.clear()
        mediaController?.removeListener(listener)
        mediaController?.release()
        mediaController = null
        future?.let { MediaController.releaseFuture(it) }
        future = null
        mutableState.value = PlaybackControllerState(isReleased = true)
    }
}

data class PlaybackControllerState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isReleased: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val currentQueueIndex: Int = -1,
    val queueSize: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1f,
    val volume: Float = 1f,
    val connectionError: String? = null,
    val errorMessage: String? = null
)