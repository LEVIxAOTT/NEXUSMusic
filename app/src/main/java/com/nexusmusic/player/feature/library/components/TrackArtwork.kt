package com.nexusmusic.player.feature.library.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.data.media.artwork.EmbeddedArtworkRepository
import kotlinx.coroutines.CancellationException

/**
 * NEXUS Music — Premium Track Artwork Component.
 *
 * Responsibilities:
 * - Load embedded artwork asynchronously.
 * - Reuse the artwork repository's memory cache.
 * - Display high-quality album images.
 * - Provide sophisticated artwork fallbacks.
 * - Support optional ambient orbital animation.
 * - Maintain consistent image geometry.
 *
 * Important:
 * Returned Bitmap instances belong to the artwork repository.
 * This component never recycles cached bitmaps.
 */
@Composable
fun TrackArtwork(
    track: Track,
    repository: EmbeddedArtworkRepository,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    cornerRadius: Dp = 16.dp,
    maxDimensionPx: Int = 512,
    animatedFallback: Boolean = false
) {

    val artworkState by produceState<ArtworkState>(
        initialValue = ArtworkState.Loading,
        key1 = track.uri,
        key2 = repository,
        key3 = maxDimensionPx
    ) {

        value = try {

            val bitmap = repository.getArtwork(
                track = track,
                maxDimensionPx = maxDimensionPx
            )

            if (bitmap != null) {
                ArtworkState.Available(bitmap)
            } else {
                ArtworkState.Unavailable
            }

        } catch (exception: CancellationException) {

            throw exception

        } catch (_: Exception) {

            ArtworkState.Failed
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF15131F))
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(cornerRadius)
            )
    ) {

        when (val state = artworkState) {

            is ArtworkState.Available -> {

                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = contentDescription
                        ?: "Album artwork for ${track.title}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            }

            ArtworkState.Loading -> {

                ArtworkFallback(
                    track = track,
                    animated = animatedFallback,
                    loading = true
                )
            }

            ArtworkState.Unavailable,
            ArtworkState.Failed -> {

                ArtworkFallback(
                    track = track,
                    animated = animatedFallback,
                    loading = false
                )
            }
        }
    }
}

/**
 * Artwork loading state.
 */
private sealed interface ArtworkState {

    data object Loading : ArtworkState

    data class Available(
        val bitmap: Bitmap
    ) : ArtworkState

    data object Unavailable : ArtworkState

    data object Failed : ArtworkState
}

/**
 * Premium fallback artwork palette.
 */
private data class ArtworkPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color
)

private val artworkPalettes = listOf(

    ArtworkPalette(
        primary = Color(0xFF644A94),
        secondary = Color(0xFF171329),
        accent = Color(0xFFD8BE8A)
    ),

    ArtworkPalette(
        primary = Color(0xFF347A78),
        secondary = Color(0xFF10242A),
        accent = Color(0xFF9AD6C9)
    ),

    ArtworkPalette(
        primary = Color(0xFF987047),
        secondary = Color(0xFF302037),
        accent = Color(0xFFE4C38F)
    ),

    ArtworkPalette(
        primary = Color(0xFF475F92),
        secondary = Color(0xFF171C33),
        accent = Color(0xFFA8C7F0)
    ),

    ArtworkPalette(
        primary = Color(0xFF8B477E),
        secondary = Color(0xFF25162B),
        accent = Color(0xFFE6A7D6)
    )
)

/**
 * SONIC NOIR fallback artwork.
 *
 * Features:
 * - Multi-layer gradients.
 * - Orbital geometric forms.
 * - Champagne highlights.
 * - Controlled ambient lighting.
 * - Optional rotating orbital ring.
 */
@Composable
private fun ArtworkFallback(
    track: Track,
    animated: Boolean,
    loading: Boolean
) {

    val palette = artworkPalettes[
        ((track.id % artworkPalettes.size).toInt() +
                artworkPalettes.size) % artworkPalettes.size
    ]

    val rotation = if (animated) {

        val transition = rememberInfiniteTransition(
            label = "ArtworkOrbitalMotion"
        )

        val animatedRotation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 24000,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "ArtworkRotation"
        )

        animatedRotation

    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.primary,
                        palette.secondary,
                        Color(0xFF090A12)
                    ),
                    start = Offset.Zero,
                    end = Offset(
                        x = 900f,
                        y = 1100f
                    )
                )
            )
    ) {

        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {

            val center = Offset(
                x = size.width * 0.72f,
                y = size.height * 0.34f
            )

            val radius = size.minDimension * 0.43f

            // Primary ambient illumination.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.25f),
                        palette.primary.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.8f
                ),
                radius = radius * 1.8f,
                center = center
            )

            // Outer orbital ring.
            rotate(
                degrees = rotation,
                pivot = center
            ) {

                drawCircle(
                    color = Color.White.copy(alpha = 0.20f),
                    radius = radius,
                    center = center,
                    style = Stroke(
                        width = 1.dp.toPx()
                    )
                )

                drawCircle(
                    color = palette.accent.copy(alpha = 0.48f),
                    radius = radius * 0.78f,
                    center = center,
                    style = Stroke(
                        width = 1.2.dp.toPx()
                    )
                )
            }

            // Inner luminous core.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.36f),
                        palette.primary.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 0.70f
                ),
                radius = radius * 0.70f,
                center = center
            )

            // Subtle diagonal light streak.
            drawLine(
                color = Color.White.copy(alpha = 0.13f),
                start = Offset(
                    size.width * 0.04f,
                    size.height * 0.87f
                ),
                end = Offset(
                    size.width * 0.96f,
                    size.height * 0.15f
                ),
                strokeWidth = 0.8.dp.toPx()
            )

            // Champagne focal point.
            drawCircle(
                color = palette.accent.copy(alpha = 0.80f),
                radius = size.minDimension * 0.025f,
                center = Offset(
                    size.width * 0.72f,
                    size.height * 0.34f
                )
            )

            // Fine decorative particles.
            val particles = listOf(
                Offset(0.20f, 0.19f),
                Offset(0.83f, 0.12f),
                Offset(0.89f, 0.62f),
                Offset(0.14f, 0.73f),
                Offset(0.48f, 0.86f)
            )

            particles.forEachIndexed { index, point ->

                drawCircle(
                    color = palette.accent.copy(
                        alpha = 0.30f + (index % 3) * 0.12f
                    ),
                    radius = size.minDimension * 0.009f,
                    center = Offset(
                        size.width * point.x,
                        size.height * point.y
                    )
                )
            }
        }

        // Bottom typography.
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.48f)
                        )
                    )
                )
        ) {

            Text(
                text = if (loading) {
                    "NEXUS"
                } else {
                    track.title.firstOrNull()
                        ?.uppercaseChar()
                        ?.toString()
                        ?: "N"
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Subtle loading indicator.
        if (loading) {

            Text(
                text = "N",
                modifier = Modifier.align(Alignment.Center),
                color = Color.White.copy(alpha = 0.48f),
                fontSize = 28.sp,
                fontWeight = FontWeight.Light
            )
        }
    }
}