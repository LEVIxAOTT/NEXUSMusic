@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.nexusmusic.player.feature.playback

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.data.playback.PlaybackController
import com.nexusmusic.player.data.playback.PlaybackControllerState
import com.nexusmusic.player.feature.settings.audio.AudioStudioConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = PlaybackController(application.applicationContext)
    private val preferences =
        application.getSharedPreferences("nexus_playback_preferences", Context.MODE_PRIVATE)

    private val mutableUiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = mutableUiState.asStateFlow()
    val state: StateFlow<PlaybackUiState> get() = uiState

    private val favoriteIds = mutableSetOf<Long>()
    private val recent = mutableListOf<Track>()
    private var audioConfig = AudioStudioConfig()

    val isPlaybackConnected: Boolean get() = controller.isConnected
    val isPlaybackConnecting: Boolean get() = controller.isConnecting

    init {
        loadFavorites()
        loadRecent()
        viewModelScope.launch { controller.state.collect { show(it) } }
        // Moves the seek bar while music plays
        viewModelScope.launch {
            while (true) {
                delay(500)
                if (uiState.value.isPlaying) controller.refresh()
            }
        }
        controller.connect()
    }

    private fun show(s: PlaybackControllerState) {
        s.currentTrack?.let(::record)
        mutableUiState.value = PlaybackUiState(
            isConnected = s.isConnected,
            isConnecting = s.isConnecting,
            isPlaying = s.isPlaying,
            isBuffering = s.isBuffering,
            currentTrack = s.currentTrack,
            currentPositionMs = s.currentPositionMs,
            durationMs = s.durationMs,
            bufferedPositionMs = s.bufferedPositionMs,
            queue = s.queue,
            currentQueueIndex = s.currentQueueIndex,
            queueSize = s.queueSize,
            isShuffleEnabled = s.shuffleEnabled,
            repeatMode = when (s.repeatMode) {
                Player.REPEAT_MODE_ALL -> NexusRepeatMode.ALL
                Player.REPEAT_MODE_ONE -> NexusRepeatMode.ONE
                else -> NexusRepeatMode.OFF
            },
            playbackSpeed = s.playbackSpeed,
            volume = s.volume,
            isFavorite = s.currentTrack?.let { it.id in favoriteIds } == true,
            errorMessage = s.errorMessage ?: s.connectionError
        )
    }

    fun reconnectPlaybackService() = controller.connect()

    fun play(track: Track) = controller.play(track)
    fun playQueue(tracks: List<Track>, index: Int = 0) = controller.playQueue(tracks, index)
    fun togglePlayback() = controller.togglePlayPause()
    fun togglePlayPause() = controller.togglePlayPause()
    fun play() = controller.play()
    fun resume() = controller.resume()
    fun pause() = controller.pause()
    fun stop() = controller.stop()
    fun next() = controller.next()
    fun previous() = controller.previous()
    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)
    fun seekForward(seconds: Long = 10L) = controller.seekForward(seconds.coerceAtLeast(0L))
    fun seekBackward(seconds: Long = 10L) = controller.seekBackward(seconds.coerceAtLeast(0L))
    fun toggleShuffle() = controller.toggleShuffle()
    fun setShuffleEnabled(enabled: Boolean) = controller.setShuffleEnabled(enabled)
    fun cycleRepeatMode() = controller.cycleRepeatMode()
    fun setRepeatMode(mode: Int) = controller.setRepeatMode(mode)
    fun setRepeatMode(mode: NexusRepeatMode) = controller.setRepeatMode(
        when (mode) {
            NexusRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            NexusRepeatMode.ALL -> Player.REPEAT_MODE_ALL
            NexusRepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    )
    fun setPlaybackSpeed(speed: Float) = controller.setPlaybackSpeed(speed)
    fun setVolume(volume: Float) = controller.setVolume(volume)
    fun addToQueue(track: Track) = controller.addToQueue(track)
    fun addAllToQueue(tracks: List<Track>) = controller.addAllToQueue(tracks)
    fun playQueueItem(index: Int) = controller.playQueueItem(index)
    fun removeQueueItem(index: Int) = controller.removeQueueItem(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = controller.moveQueueItem(fromIndex, toIndex)
    fun clearQueue() = controller.clearQueue()
    fun getQueueSize(): Int = controller.getQueueSize()
    fun getCurrentQueueIndex(): Int = controller.getCurrentQueueIndex()

    fun setAudioConfig(config: AudioStudioConfig) {
        audioConfig = config
        controller.setAudioConfig(config)
    }

    fun getAudioConfig(): AudioStudioConfig = audioConfig

    // Favorites

    fun toggleFavorite() {
        uiState.value.currentTrack?.let(::toggleFavorite)
    }

    fun toggleFavorite(track: Track) {
        if (!favoriteIds.remove(track.id)) favoriteIds.add(track.id)
        saveFavorites()
    }

    fun removeFavorite(track: Track) {
        favoriteIds.remove(track.id)
        saveFavorites()
    }

    fun isFavorite(track: Track): Boolean = track.id in favoriteIds
    fun getFavorites(): List<Long> = favoriteIds.toList()

    private fun loadFavorites() {
        val array = readArray("favorite_track_ids")
        for (i in 0 until array.length()) favoriteIds.add(array.optLong(i))
    }

    private fun saveFavorites() {
        preferences.edit().putString("favorite_track_ids", JSONArray(favoriteIds.toList()).toString()).apply()
        mutableUiState.update { it.copy(isFavorite = it.currentTrack?.let { t -> t.id in favoriteIds } == true) }
    }

    // Recently played

    private fun record(track: Track) {
        if (recent.firstOrNull()?.id == track.id) return
        recent.removeAll { it.id == track.id }
        recent.add(0, track)
        if (recent.size > 100) recent.removeAt(recent.lastIndex)
        val array = JSONArray()
        recent.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id).put("uri", it.uri.toString())
                    .put("title", it.title).put("artist", it.artist).put("album", it.album)
                    .put("albumId", it.albumId).put("durationMs", it.durationMs)
                    .put("sizeBytes", it.sizeBytes)
            )
        }
        preferences.edit().putString("recently_played_tracks", array.toString()).apply()
    }

    fun getRecentlyPlayed(): List<Track> = recent.toList()

    fun clearRecentlyPlayed() {
        recent.clear()
        preferences.edit().remove("recently_played_tracks").apply()
    }

    private fun loadRecent() {
        val array = readArray("recently_played_tracks")
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val uri = o.optString("uri")
            if (uri.isBlank()) continue
            recent.add(
                Track(
                    o.optLong("id"), Uri.parse(uri), o.optString("title"), o.optString("artist"),
                    o.optString("album"), o.optLong("albumId"), o.optLong("durationMs"),
                    o.optLong("sizeBytes")
                )
            )
        }
    }

    private fun readArray(key: String): JSONArray =
        runCatching { JSONArray(preferences.getString(key, "[]")) }.getOrDefault(JSONArray())

    override fun onCleared() {
        controller.release()
        super.onCleared()
    }
}

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentTrack: Track? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val queue: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val queueSize: Int = 0,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: NexusRepeatMode = NexusRepeatMode.OFF,
    val playbackSpeed: Float = 1f,
    val volume: Float = 1f,
    val isFavorite: Boolean = false,
    val errorMessage: String? = null
)