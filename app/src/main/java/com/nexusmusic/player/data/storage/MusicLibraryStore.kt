package com.nexusmusic.player.data.storage

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.nexusmusic.player.core.model.Track
import org.json.JSONArray
import org.json.JSONObject

/**
 * NEXUS Music — Persistent Music Library Store
 *
 * Responsibilities:
 * - Favorite tracks
 * - Recently played history
 * - Playback queue persistence
 * - Current queue index
 * - Playback position restoration
 *
 * Storage:
 * - Private SharedPreferences
 * - JSON serialization
 * - Synchronized operations
 *
 * Designed for local music playback.
 */
class MusicLibraryStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )

    companion object {

        private const val PREFERENCES_NAME =
            "nexus_music_storage"

        private const val KEY_FAVORITES =
            "favorites"

        private const val KEY_RECENTLY_PLAYED =
            "recently_played"

        private const val KEY_PLAYBACK_QUEUE =
            "playback_queue"

        private const val KEY_CURRENT_INDEX =
            "current_index"

        private const val KEY_CURRENT_POSITION =
            "current_position"

        private const val MAX_RECENT_TRACKS = 100

        private const val MAX_FAVORITES = 10_000

        private const val MAX_QUEUE_TRACKS = 5_000

        private const val DEFAULT_TITLE = "Unknown Title"

        private const val DEFAULT_ARTIST = "Unknown Artist"

        private const val DEFAULT_ALBUM = "Unknown Album"
    }

    // ============================================================
    // TRACK SERIALIZATION
    // ============================================================

    private fun encodeTrack(track: Track): JSONObject {

        return JSONObject().apply {

            put("id", track.id)
            put("uri", track.uri.toString())

            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)

            put("albumId", track.albumId)
            put("durationMs", track.durationMs)
            put("sizeBytes", track.sizeBytes)
        }
    }

    private fun decodeTrack(json: JSONObject): Track? {

        return try {

            val uriString = json.optString("uri", "")

            if (uriString.isBlank()) {
                return null
            }

            val id = json.optLong("id", -1L)

            if (id < 0L) {
                return null
            }

            Track(
                id = id,
                uri = Uri.parse(uriString),

                title = json.optString(
                    "title",
                    DEFAULT_TITLE
                ),

                artist = json.optString(
                    "artist",
                    DEFAULT_ARTIST
                ),

                album = json.optString(
                    "album",
                    DEFAULT_ALBUM
                ),

                albumId = json.optLong(
                    "albumId",
                    0L
                ),

                durationMs = json.optLong(
                    "durationMs",
                    0L
                ).coerceAtLeast(0L),

                sizeBytes = json.optLong(
                    "sizeBytes",
                    0L
                ).coerceAtLeast(0L)
            )

        } catch (_: Exception) {
            null
        }
    }

    private fun encodeTracks(
        tracks: List<Track>
    ): JSONArray {

        return JSONArray().apply {

            tracks.forEach { track ->
                put(encodeTrack(track))
            }
        }
    }

    private fun decodeTracks(
        array: JSONArray
    ): List<Track> {

        val result = mutableListOf<Track>()

        val existingIds = mutableSetOf<Long>()

        for (index in 0 until array.length()) {

            val json = array.optJSONObject(index)
                ?: continue

            val track = decodeTrack(json)
                ?: continue

            // Prevent duplicate entries.
            if (existingIds.add(track.id)) {
                result.add(track)
            }
        }

        return result
    }

    // ============================================================
    // GENERIC STORAGE
    // ============================================================

    @Synchronized
    private fun saveTracks(
        key: String,
        tracks: List<Track>
    ) {

        try {

            val json = encodeTracks(tracks)

            preferences.edit {
                putString(
                    key,
                    json.toString()
                )
            }

        } catch (_: Exception) {
            // Preserve the last valid stored value.
        }
    }

    @Synchronized
    private fun loadTracks(
        key: String
    ): List<Track> {

        return try {

            val raw = preferences.getString(
                key,
                null
            ) ?: return emptyList()

            decodeTracks(
                JSONArray(raw)
            )

        } catch (_: Exception) {

            emptyList()
        }
    }

    // ============================================================
    // FAVORITES
    // ============================================================

    /**
     * Returns all favorite tracks.
     */
    @Synchronized
    fun getFavorites(): List<Track> {

        return loadTracks(KEY_FAVORITES)
    }

    /**
     * Checks whether a track is a favorite.
     */
    @Synchronized
    fun isFavorite(trackId: Long): Boolean {

        return getFavorites().any { track ->
            track.id == trackId
        }
    }

    /**
     * Adds or removes a favorite.
     *
     * Returns:
     * true  = added
     * false = removed
     */
    @Synchronized
    fun toggleFavorite(track: Track): Boolean {

        val favorites = getFavorites().toMutableList()

        val existingIndex = favorites.indexOfFirst {
            it.id == track.id
        }

        val added = existingIndex == -1

        if (added) {

            if (favorites.size >= MAX_FAVORITES) {
                return false
            }

            favorites.add(0, track)

        } else {

            favorites.removeAt(existingIndex)
        }

        saveTracks(
            KEY_FAVORITES,
            favorites
        )

        return added
    }

    /**
     * Explicitly adds a favorite.
     */
    @Synchronized
    fun addFavorite(track: Track): Boolean {

        if (isFavorite(track.id)) {
            return false
        }

        val favorites = getFavorites().toMutableList()

        if (favorites.size >= MAX_FAVORITES) {
            return false
        }

        favorites.add(0, track)

        saveTracks(
            KEY_FAVORITES,
            favorites
        )

        return true
    }

    /**
     * Removes a favorite by track ID.
     */
    @Synchronized
    fun removeFavorite(trackId: Long) {

        val favorites = getFavorites()
            .filterNot { it.id == trackId }

        saveTracks(
            KEY_FAVORITES,
            favorites
        )
    }

    /**
     * Removes all favorites.
     */
    @Synchronized
    fun clearFavorites() {

        preferences.edit {
            remove(KEY_FAVORITES)
        }
    }

    // ============================================================
    // RECENTLY PLAYED
    // ============================================================

    /**
     * Returns recently played tracks.
     *
     * Newest first.
     */
    @Synchronized
    fun getRecentlyPlayed(): List<Track> {

        return loadTracks(KEY_RECENTLY_PLAYED)
    }

    /**
     * Adds a track to playback history.
     *
     * Duplicate IDs are removed.
     * Newest track is placed first.
     */
    @Synchronized
    fun addRecentlyPlayed(track: Track) {

        val recent = getRecentlyPlayed()
            .filterNot { it.id == track.id }
            .toMutableList()

        recent.add(0, track)

        saveTracks(
            KEY_RECENTLY_PLAYED,
            recent.take(MAX_RECENT_TRACKS)
        )
    }

    /**
     * Removes one recently played track.
     */
    @Synchronized
    fun removeRecentlyPlayed(trackId: Long) {

        val recent = getRecentlyPlayed()
            .filterNot { it.id == trackId }

        saveTracks(
            KEY_RECENTLY_PLAYED,
            recent
        )
    }

    /**
     * Clears playback history.
     */
    @Synchronized
    fun clearRecentlyPlayed() {

        preferences.edit {
            remove(KEY_RECENTLY_PLAYED)
        }
    }

    // ============================================================
    // PLAYBACK QUEUE PERSISTENCE
    // ============================================================

    /**
     * Saves queue, index and playback position.
     */
    @Synchronized
    fun savePlaybackQueue(
        queue: List<Track>,
        currentIndex: Int,
        positionMs: Long
    ) {

        val safeQueue = queue.take(MAX_QUEUE_TRACKS)

        val safeIndex = when {

            safeQueue.isEmpty() -> -1

            else -> currentIndex.coerceIn(
                safeQueue.indices
            )
        }

        val safePosition = positionMs.coerceAtLeast(0L)

        try {

            val queueJson = encodeTracks(safeQueue)

            preferences.edit {

                putString(
                    KEY_PLAYBACK_QUEUE,
                    queueJson.toString()
                )

                putInt(
                    KEY_CURRENT_INDEX,
                    safeIndex
                )

                putLong(
                    KEY_CURRENT_POSITION,
                    safePosition
                )
            }

        } catch (_: Exception) {
            // Keep the last valid playback restoration data.
        }
    }

    /**
     * Returns the previously saved queue.
     */
    @Synchronized
    fun getPlaybackQueue(): List<Track> {

        return loadTracks(KEY_PLAYBACK_QUEUE)
    }

    /**
     * Returns the saved queue index.
     */
    @Synchronized
    fun getCurrentIndex(): Int {

        val queueSize = getPlaybackQueue().size

        if (queueSize == 0) {
            return -1
        }

        return preferences.getInt(
            KEY_CURRENT_INDEX,
            -1
        ).coerceIn(0, queueSize - 1)
    }

    /**
     * Returns the saved playback position.
     */
    @Synchronized
    fun getCurrentPosition(): Long {

        return preferences.getLong(
            KEY_CURRENT_POSITION,
            0L
        ).coerceAtLeast(0L)
    }

    /**
     * Clears the saved queue and restoration state.
     */
    @Synchronized
    fun clearPlaybackQueue() {

        preferences.edit {

            remove(KEY_PLAYBACK_QUEUE)
            remove(KEY_CURRENT_INDEX)
            remove(KEY_CURRENT_POSITION)
        }
    }

    /**
     * Resets playback position without deleting the queue.
     */
    @Synchronized
    fun resetPlaybackPosition() {

        preferences.edit {
            putLong(
                KEY_CURRENT_POSITION,
                0L
            )
        }
    }

    /**
     * Updates only the saved playback position.
     */
    @Synchronized
    fun updatePlaybackPosition(positionMs: Long) {

        preferences.edit {
            putLong(
                KEY_CURRENT_POSITION,
                positionMs.coerceAtLeast(0L)
            )
        }
    }

    // ============================================================
    // STORAGE MANAGEMENT
    // ============================================================

    /**
     * Clears all NEXUS Music library persistence data.
     *
     * This does not delete music files from the device.
     */
    @Synchronized
    fun clearAll() {

        preferences.edit {
            clear()
        }
    }
}