package com.nexusmusic.player.data.media.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.nexusmusic.player.core.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

/**
 * NEXUS Music embedded artwork repository.
 *
 * Extracts album artwork embedded in local audio files.
 *
 * Features:
 * - Background artwork extraction.
 * - Memory-efficient bitmap decoding.
 * - Configurable image resolution.
 * - LRU memory caching.
 * - Safe MediaMetadataRetriever cleanup.
 */
class EmbeddedArtworkRepository(
    context: Context,
    cacheSizeKb: Int = 12 * 1024
) {

    private val applicationContext = context.applicationContext

    /**
     * Memory cache.
     *
     * Cache size is measured in KB.
     * Each bitmap reports its actual allocation size.
     */
    private val artworkCache = object : LruCache<String, Bitmap>(
        cacheSizeKb.also {
            require(it > 0) {
                "Artwork cache size must be positive."
            }
        }
    ) {

        override fun sizeOf(
            key: String,
            bitmap: Bitmap
        ): Int {
            return (bitmap.allocationByteCount / 1024)
                .coerceAtLeast(1)
        }
    }

    /**
     * Extract embedded artwork from a music track.
     *
     * Returns null when artwork is unavailable.
     *
     * @param track Music track.
     * @param maxDimensionPx Maximum image dimension.
     */
    suspend fun getArtwork(
        track: Track,
        maxDimensionPx: Int = 512
    ): Bitmap? = withContext(Dispatchers.IO) {

        val targetSize = maxDimensionPx.coerceIn(64, 2048)

        val cacheKey = "${track.uri}@$targetSize"

        // Return cached artwork when available.
        artworkCache.get(cacheKey)?.let {
            return@withContext it
        }

        var retriever: MediaMetadataRetriever? = null

        try {

            retriever = MediaMetadataRetriever()

            retriever.setDataSource(
                applicationContext,
                track.uri
            )

            val artworkBytes = retriever.embeddedPicture
                ?: return@withContext null

            val bitmap = decodeArtwork(
                artworkBytes = artworkBytes,
                maxDimensionPx = targetSize
            ) ?: return@withContext null

            artworkCache.put(
                cacheKey,
                bitmap
            )

            bitmap

        } catch (_: Exception) {

            null

        } finally {

            try {
                retriever?.release()
            } catch (_: Exception) {
                // Ignore cleanup failures.
            }
        }
    }

    /**
     * Decode artwork without unnecessarily loading
     * the full-resolution image into memory.
     */
    private fun decodeArtwork(
        artworkBytes: ByteArray,
        maxDimensionPx: Int
    ): Bitmap? {

        // First pass: inspect image dimensions.
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        ByteArrayInputStream(artworkBytes).use { stream ->

            BitmapFactory.decodeStream(
                stream,
                null,
                bounds
            )
        }

        if (
            bounds.outWidth <= 0 ||
            bounds.outHeight <= 0
        ) {
            return null
        }

        // Second pass: decode at a suitable sample size.
        val options = BitmapFactory.Options().apply {

            inSampleSize = calculateSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                maxDimensionPx
            )

            inPreferredConfig = Bitmap.Config.ARGB_8888
            inJustDecodeBounds = false
        }

        val decodedBitmap = ByteArrayInputStream(artworkBytes).use {

            BitmapFactory.decodeStream(
                it,
                null,
                options
            )
        } ?: return null

        val largestDimension = maxOf(
            decodedBitmap.width,
            decodedBitmap.height
        )

        // No additional scaling required.
        if (largestDimension <= maxDimensionPx) {
            return decodedBitmap
        }

        // Scale oversized images.
        val scale = maxDimensionPx.toFloat() / largestDimension

        val targetWidth = (
                decodedBitmap.width * scale
                ).toInt().coerceAtLeast(1)

        val targetHeight = (
                decodedBitmap.height * scale
                ).toInt().coerceAtLeast(1)

        return try {

            val scaledBitmap = Bitmap.createScaledBitmap(
                decodedBitmap,
                targetWidth,
                targetHeight,
                true
            )

            if (scaledBitmap !== decodedBitmap) {
                decodedBitmap.recycle()
            }

            scaledBitmap

        } catch (_: Exception) {

            decodedBitmap.recycle()
            null
        }
    }

    /**
     * Calculates an appropriate power-of-two sample size.
     */
    private fun calculateSampleSize(
        width: Int,
        height: Int,
        targetSize: Int
    ): Int {

        var sampleSize = 1

        val largestDimension = maxOf(width, height)

        while (
            largestDimension / sampleSize > targetSize &&
            sampleSize <= Int.MAX_VALUE / 2
        ) {
            sampleSize *= 2
        }

        return sampleSize
    }

    /**
     * Clear cached artwork.
     */
    fun clearCache() {
        artworkCache.evictAll()
    }

    /**
     * Current cache usage in KB.
     */
    fun getCacheSizeKb(): Int {
        return artworkCache.size()
    }

    /**
     * Maximum cache capacity in KB.
     */
    fun getMaximumCacheSizeKb(): Int {
        return artworkCache.maxSize()
    }
}