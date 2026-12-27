package com.nexusmusic.player.feature.playback

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.data.media.artwork.EmbeddedArtworkRepository
import com.nexusmusic.player.feature.library.components.TrackArtwork
import com.nexusmusic.player.ui.theme.NexusColors
import kotlinx.coroutines.delay

enum class NexusRepeatMode { OFF, ALL, ONE }

private enum class Icn { DOWN, QUEUE, PLAY, PAUSE, NEXT, PREVIOUS, SHUFFLE, REPEAT, HEART, CLOSE }

// A control whose callback is null is hidden, so there are no dead buttons
@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    isShuffleEnabled: Boolean = false,
    repeatMode: NexusRepeatMode = NexusRepeatMode.OFF,
    isFavorite: Boolean = false,
    onToggleShuffle: (() -> Unit)? = null,
    onCycleRepeat: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onPlayQueueItem: ((Int) -> Unit)? = null,
    onRemoveQueueItem: ((Int) -> Unit)? = null,
    onClearQueue: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val artwork = remember(context) { EmbeddedArtworkRepository(context.applicationContext) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    val track = state.currentTrack

    if (track == null) {
        Column(
            Modifier.fillMaxSize().background(NexusColors.background),
            Arrangement.Center, Alignment.CenterHorizontally
        ) {
            Text("Nothing playing", color = NexusColors.textPrimary, fontSize = 21.sp)
            TextButton(onClick = onBack) { Text("Go back", color = NexusColors.champagne) }
        }
        return
    }

    val duration = state.durationMs.coerceAtLeast(0L)
    var scrub by remember(track.id) { mutableStateOf<Float?>(null) }
    var released by remember(track.id) { mutableStateOf(false) }
    // Hold the thumb briefly so it doesn't jump back before the player catches up
    LaunchedEffect(released) {
        if (released) {
            delay(500)
            scrub = null
            released = false
        }
    }
    val position = (scrub ?: state.currentPositionMs.toFloat()).coerceIn(0f, duration.toFloat())
    val hasNext = state.queue.size > 1
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    val canSkip by rememberUpdatedState(hasNext)
    val haptics = LocalHapticFeedback.current
    val artScale by animateFloatAsState(if (state.isPlaying) 1f else 0.9f, spring(0.7f, 200f), label = "art")

    Surface(Modifier.fillMaxSize(), color = NexusColors.background) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(NexusColors.violetDeep.copy(alpha = 0.35f), Color.Transparent)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Control(Icn.DOWN, "Close player", onClick = onBack)
                Spacer(Modifier.weight(1f))
                Text("Now playing", color = NexusColors.textSecondary, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Control(Icn.QUEUE, "Open queue") { showQueue = true }
            }

            var drag by remember { mutableFloatStateOf(0f) }
            AnimatedContent(
                targetState = track,
                contentKey = { it.id },
                transitionSpec = { (fadeIn(tween(350)) + scaleIn(initialScale = 0.92f)) togetherWith fadeOut(tween(180)) },
                modifier = Modifier
                    .padding(vertical = 16.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                        translationX = drag * 0.5f
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (kotlin.math.abs(drag) > 80.dp.toPx() && (drag > 0 || canSkip)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (drag < 0) next() else previous()
                                }
                                drag = 0f
                            },
                            onDragCancel = { drag = 0f }
                        ) { change, amount ->
                            change.consume()
                            drag += amount
                        }
                    },
                label = "cover"
            ) { item ->
                TrackArtwork(
                    track = item,
                    repository = artwork,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = "Album artwork",
                    cornerRadius = 28.dp,
                    maxDimensionPx = 720,
                    animatedFallback = true
                )
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title.ifBlank { "Unknown track" }, color = NexusColors.textPrimary,
                        fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track.artist.ifBlank { "Unknown artist" }, color = NexusColors.textSecondary,
                        fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                onToggleFavorite?.let {
                    Control(
                        Icn.HEART, if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) NexusColors.champagne else NexusColors.textSecondary,
                        filled = isFavorite, onClick = it
                    )
                }
            }

            Slider(
                value = position,
                onValueChange = {
                    released = false
                    scrub = it
                },
                onValueChangeFinished = {
                    scrub?.let { onSeek(it.toLong()) }
                    released = true
                },
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                enabled = duration > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = NexusColors.champagne,
                    activeTrackColor = NexusColors.violetBright,
                    inactiveTrackColor = NexusColors.surfaceRaised
                ),
                modifier = Modifier.padding(top = 12.dp).semantics { contentDescription = "Playback position" }
            )
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(formatTime(position.toLong()), color = NexusColors.textSecondary, fontSize = 12.sp)
                Text("-" + formatTime(duration - position.toLong()), color = NexusColors.textSecondary, fontSize = 12.sp)
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                Arrangement.SpaceEvenly, Alignment.CenterVertically
            ) {
                onToggleShuffle?.let {
                    Control(
                        Icn.SHUFFLE, if (isShuffleEnabled) "Shuffle on" else "Shuffle off",
                        tint = if (isShuffleEnabled) NexusColors.champagne else NexusColors.textMuted, onClick = it
                    )
                }
                Control(Icn.PREVIOUS, "Previous track", size = 60.dp, onClick = onPrevious)
                Box(contentAlignment = Alignment.Center) {
                    Control(
                        if (state.isPlaying) Icn.PAUSE else Icn.PLAY,
                        if (state.isPlaying) "Pause" else "Play",
                        size = 76.dp, tint = Color.White,
                        modifier = Modifier.background(NexusColors.violet, CircleShape),
                        onClick = onPlayPause
                    )
                    if (state.isBuffering) {
                        CircularProgressIndicator(Modifier.size(76.dp), NexusColors.champagne, 2.dp)
                    }
                }
                Control(Icn.NEXT, "Next track", size = 60.dp, enabled = hasNext, onClick = onNext)
                onCycleRepeat?.let {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        Control(
                            Icn.REPEAT, "Repeat ${repeatMode.name.lowercase()}",
                            tint = if (repeatMode != NexusRepeatMode.OFF) NexusColors.champagne else NexusColors.textMuted,
                            onClick = it
                        )
                        if (repeatMode == NexusRepeatMode.ONE) Text("1", color = NexusColors.champagne, fontSize = 10.sp)
                    }
                }
            }

            state.errorMessage?.let {
                Text(it, color = Color(0xFFFFA0A0), fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
            }

            val upcoming = state.queue.getOrNull(state.currentQueueIndex + 1)
                ?: state.queue.firstOrNull().takeIf { repeatMode == NexusRepeatMode.ALL }
            upcoming?.let {
                Surface(
                    onClick = { showQueue = true },
                    color = NexusColors.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Up next", color = NexusColors.champagne, fontSize = 12.sp)
                        Text(
                            "${it.title} • ${it.artist}", color = NexusColors.textPrimary,
                            fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showQueue) QueueSheet(state, onPlayQueueItem, onRemoveQueueItem, onClearQueue) { showQueue = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    state: PlaybackUiState,
    onPlay: ((Int) -> Unit)?,
    onRemove: ((Int) -> Unit)?,
    onClear: (() -> Unit)?,
    onClose: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NexusColors.surface
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Queue (${state.queue.size})", color = NexusColors.textPrimary,
                fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
            )
            onClear?.let { TextButton(onClick = it) { Text("Clear queue", color = Color(0xFFFF8585)) } }
        }
        // Lazy list: only visible rows are built, and it opens at the current song
        val list = rememberLazyListState(state.currentQueueIndex.coerceAtLeast(0))
        LazyColumn(state = list, modifier = Modifier.fillMaxWidth().fillMaxHeight(0.75f)) {
            itemsIndexed(state.queue) { index, item: Track ->
                val current = index == state.currentQueueIndex
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (current) NexusColors.violet.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable(enabled = onPlay != null) { onPlay?.invoke(index) }
                        .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title.ifBlank { "Unknown track" },
                            color = if (current) NexusColors.champagne else NexusColors.textPrimary,
                            fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            item.artist.ifBlank { "Unknown artist" }, color = NexusColors.textSecondary,
                            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(formatTime(item.durationMs), color = NexusColors.textMuted, fontSize = 12.sp)
                    onRemove?.let {
                        Control(Icn.CLOSE, "Remove from queue", tint = NexusColors.textMuted) { it(index) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Control(
    icon: Icn,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = NexusColors.textPrimary,
    filled: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(onClick, modifier.size(size).semantics { contentDescription = label }, enabled) {
        val color = if (enabled) tint else tint.copy(alpha = 0.3f)
        Canvas(Modifier.size(size * 0.44f)) {
            val u = this.size.width / 24f
            val line = Stroke(2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun path(vararg p: Float) = Path().apply {
                moveTo(p[0] * u, p[1] * u)
                for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
            }
            fun stroke(vararg p: Float) = drawPath(path(*p), color, style = line)
            fun fill(vararg p: Float) = drawPath(path(*p).apply { close() }, color)

            when (icon) {
                Icn.DOWN -> stroke(5f, 9f, 12f, 16f, 19f, 9f)
                Icn.QUEUE -> listOf(6f, 12f, 18f).forEach { stroke(4f, it, 20f, it) }
                Icn.PLAY -> fill(7f, 4f, 21f, 12f, 7f, 20f)
                Icn.PAUSE -> { fill(6f, 4f, 10f, 4f, 10f, 20f, 6f, 20f); fill(14f, 4f, 18f, 4f, 18f, 20f, 14f, 20f) }
                Icn.NEXT -> { fill(4f, 5f, 16f, 12f, 4f, 19f); stroke(19f, 5f, 19f, 19f) }
                Icn.PREVIOUS -> { fill(20f, 5f, 8f, 12f, 20f, 19f); stroke(5f, 5f, 5f, 19f) }
                Icn.SHUFFLE -> {
                    stroke(3f, 7f, 7f, 7f, 16f, 17f, 21f, 17f); stroke(3f, 17f, 7f, 17f, 16f, 7f, 21f, 7f)
                    stroke(18f, 4f, 21f, 7f, 18f, 10f); stroke(18f, 14f, 21f, 17f, 18f, 20f)
                }
                Icn.REPEAT -> {
                    stroke(4f, 12f, 4f, 7f, 20f, 7f); stroke(20f, 12f, 20f, 17f, 4f, 17f)
                    stroke(17f, 4f, 20f, 7f, 17f, 10f); stroke(7f, 14f, 4f, 17f, 7f, 20f)
                }
                Icn.HEART -> {
                    val heart = Path().apply {
                        moveTo(12 * u, 20 * u)
                        cubicTo(-4 * u, 10 * u, 6 * u, -1 * u, 12 * u, 7 * u)
                        cubicTo(18 * u, -1 * u, 28 * u, 10 * u, 12 * u, 20 * u)
                    }
                    if (filled) drawPath(heart, color) else drawPath(heart, color, style = line)
                }
                Icn.CLOSE -> {
                    drawLine(color, Offset(7 * u, 7 * u), Offset(17 * u, 17 * u), 2 * u)
                    drawLine(color, Offset(17 * u, 7 * u), Offset(7 * u, 17 * u), 2 * u)
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}
