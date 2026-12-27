package com.nexusmusic.player.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.provider.MediaStore
import com.nexusmusic.player.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreMusicRepository(
    private val contentResolver: ContentResolver
) {

    suspend fun getTracks(): List<Track> =
        withContext(Dispatchers.IO) {

            val collection =
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE
            )

            val selection =
                "${MediaStore.Audio.Media.IS_MUSIC} != 0"

            val sortOrder =
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

            val tracks = mutableListOf<Track>()

            contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media._ID
                )

                val titleColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.TITLE
                )

                val artistColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ARTIST
                )

                val albumColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ALBUM
                )

                val albumIdColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.ALBUM_ID
                )

                val durationColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.DURATION
                )

                val sizeColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.Audio.Media.SIZE
                )

                while (cursor.moveToNext()) {

                    val id = cursor.getLong(idColumn)

                    val title = cursor.getString(titleColumn)
                        ?.takeIf { it.isNotBlank() }
                        ?: "Unknown title"

                    val artist = cursor.getString(artistColumn)
                        ?.takeIf {
                            it.isNotBlank() && it != "<unknown>"
                        }
                        ?: "Unknown artist"

                    val album = cursor.getString(albumColumn)
                        ?.takeIf {
                            it.isNotBlank() && it != "<unknown>"
                        }
                        ?: "Unknown album"

                    val albumId = cursor.getLong(albumIdColumn)

                    val duration = cursor.getLong(durationColumn)

                    val size = cursor.getLong(sizeColumn)

                    // Ignore empty or invalid audio entries.
                    if (duration <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(
                        collection,
                        id
                    )

                    tracks.add(
                        Track(
                            id = id,
                            uri = contentUri,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = duration,
                            sizeBytes = size
                        )
                    )
                }
            }

            tracks
        }
}