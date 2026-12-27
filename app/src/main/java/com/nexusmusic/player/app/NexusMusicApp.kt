package com.nexusmusic.player.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.ui.motion.NexusMotionProvider
import com.nexusmusic.player.ui.motion.NexusMotionSettings
import com.nexusmusic.player.data.media.artwork.EmbeddedArtworkRepository
import com.nexusmusic.player.feature.library.components.TrackArtwork
import com.nexusmusic.player.feature.library.screen.LibraryScreen
import com.nexusmusic.player.feature.playback.LocalPlaybackViewModel
import com.nexusmusic.player.feature.playback.NowPlayingScreen
import com.nexusmusic.player.feature.playback.PlaybackUiState
import com.nexusmusic.player.feature.settings.SettingsScreen
import com.nexusmusic.player.ui.home.HomeScreen
import com.nexusmusic.player.ui.theme.NexusColors

private enum class NexusDestination(val title: String) { HOME("Home"), LIBRARY("Library"), SETTINGS("Settings") }

private enum class Glyph { HOME, LIBRARY, SETTINGS, PLAY, PAUSE, NEXT }

@Composable
fun NexusMusicApp() {
    val viewModel = LocalPlaybackViewModel.current
    val state by viewModel.uiState.collectAsState()
    var destination by rememberSaveable { mutableStateOf(NexusDestination.HOME) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

    // Held here so tab scroll positions survive opening Now Playing
    val tabStates = rememberSaveableStateHolder()
    val context = LocalContext.current
    val artwork = remember(context) { EmbeddedArtworkRepository(context.applicationContext) }

    BackHandler(showNowPlaying || destination != NexusDestination.HOME) {
        if (showNowPlaying) showNowPlaying = false else destination = NexusDestination.HOME
    }

    NexusMotionProvider(
        settings = NexusMotionSettings(
            enabled = true,
            intensity = 1.0f
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = NexusColors.background
        ) {
            AnimatedContent(
                targetState = showNowPlaying,
                transitionSpec = {
                    val slide = spring(
                        dampingRatio = 0.9f,
                        stiffness = 380f,
                        visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1)
                    )

                    if (targetState) {
                        (slideInVertically(slide) { it } + fadeIn()) togetherWith
                                (scaleOut(targetScale = 0.94f) + fadeOut(tween(220)))
                    } else {
                        (scaleIn(initialScale = 0.94f) + fadeIn(tween(220))) togetherWith
                                (slideOutVertically(slide) { it } + fadeOut(tween(260)))
                    }
                },
                label = "now playing"
            ) { nowPlaying ->

                if (nowPlaying) {
                    NowPlayingScreen(
                        state = state,
                        onBack = { showNowPlaying = false },
                        onPlayPause = { viewModel.togglePlayback() },
                        onNext = { viewModel.next() },
                        onPrevious = { viewModel.previous() },
                        onSeek = { viewModel.seekTo(it) },
                        isShuffleEnabled = state.isShuffleEnabled,
                        repeatMode = state.repeatMode,
                        isFavorite = state.isFavorite,
                        onToggleShuffle = { viewModel.toggleShuffle() },
                        onCycleRepeat = { viewModel.cycleRepeatMode() },
                        onToggleFavorite = { viewModel.toggleFavorite() },
                        onPlayQueueItem = { viewModel.playQueueItem(it) },
                        onRemoveQueueItem = { viewModel.removeQueueItem(it) },
                        onClearQueue = { viewModel.clearQueue() }
                    )
                } else {
                    Column(Modifier.fillMaxSize()) {

                        AnimatedContent(
                            targetState = destination,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            transitionSpec = {
                                val dir =
                                    if (targetState.ordinal > initialState.ordinal) 1 else -1

                                (fadeIn(tween(220, delayMillis = 60)) +
                                        slideInHorizontally { dir * it / 16 }) togetherWith
                                        fadeOut(tween(90))
                            },
                            label = "destination"
                        ) { tab ->

                            tabStates.SaveableStateProvider(tab.name) {
                                when (tab) {
                                    NexusDestination.HOME ->
                                        HomeScreen(showBottomNavigation = false)

                                    NexusDestination.LIBRARY ->
                                        LibraryScreen(
                                            onTrackSelected = { tracks, index ->
                                                viewModel.playQueue(
                                                    tracks = tracks,
                                                    index = index
                                                )
                                                showNowPlaying = true
                                            }
                                        )

                                    NexusDestination.SETTINGS ->
                                        SettingsScreen(
                                            modifier = Modifier.fillMaxSize()
                                        )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = state.currentTrack != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            MiniPlayer(
                                state = state,
                                artwork = artwork,
                                onOpen = { showNowPlaying = true },
                                onPlayPause = { viewModel.togglePlayback() },
                                onNext = { viewModel.next() },
                                onPrevious = { viewModel.previous() }
                            )
                        }

                        BottomBar(destination) {
                            destination = it
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    state: PlaybackUiState,
    artwork: EmbeddedArtworkRepository,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val track = state.currentTrack ?: return
    val haptics = LocalHapticFeedback.current
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    var drag by remember { mutableFloatStateOf(0f) }
    val offset by animateFloatAsState(drag, spring(stiffness = 600f), label = "swipe")
    val target = if (state.durationMs > 0) (state.currentPositionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    val progress by animateFloatAsState(target, tween(250, easing = LinearEasing), label = "progress")
    val shape = RoundedCornerShape(22.dp)

    Box(
        Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .graphicsLayer { translationX = offset }
            .clip(shape)
            .background(Brush.linearGradient(listOf(NexusColors.surfaceRaised, NexusColors.surface)))
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val limit = 72.dp.toPx()
                        if (drag < -limit || drag > limit) {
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
            }
            .clickable(onClickLabel = "Open now playing", onClick = onOpen)
            .drawBehind {
                val y = size.height - 1.5.dp.toPx()
                drawLine(
                    Brush.horizontalGradient(listOf(NexusColors.violetDeep, NexusColors.champagne)),
                    Offset(0f, y), Offset(size.width * progress, y), 3.dp.toPx()
                )
            }
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = track,
                modifier = Modifier.weight(1f),
                transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith fadeOut(tween(100)) },
                label = "track"
            ) { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(
                        track = item,
                        repository = artwork,
                        modifier = Modifier.size(50.dp),
                        contentDescription = "Album artwork",
                        cornerRadius = 14.dp,
                        maxDimensionPx = 256,
                        animatedFallback = false
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            item.title.ifBlank { "Unknown track" }, color = NexusColors.textPrimary,
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (state.isBuffering) "Buffering…" else item.artist.ifBlank { "Unknown artist" },
                            color = NexusColors.textSecondary, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Control(if (state.isPlaying) Glyph.PAUSE else Glyph.PLAY, if (state.isPlaying) "Pause" else "Play", onPlayPause)
            Control(Glyph.NEXT, "Next track", onNext)
        }
    }
}

@Composable
private fun Control(glyph: Glyph, label: String, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }
    ) { Icon(glyph, NexusColors.champagne) }
}

@Composable
private fun BottomBar(selected: NexusDestination, onSelect: (NexusDestination) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(NexusColors.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .selectableGroup()
    ) {
        NexusDestination.entries.forEach { item ->
            val active = item == selected
            val tint by animateColorAsState(if (active) NexusColors.champagne else NexusColors.textMuted, label = "tint")
            val pill by animateDpAsState(if (active) 64.dp else 32.dp, spring(dampingRatio = 0.65f), label = "pill")
            val glow by animateFloatAsState(if (active) 0.24f else 0f, label = "glow")
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(item) })
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(pill, 32.dp).clip(CircleShape).background(NexusColors.violet.copy(alpha = glow)),
                    contentAlignment = Alignment.Center
                ) { Icon(Glyph.valueOf(item.name), tint) }
                Spacer(Modifier.height(4.dp))
                Text(item.title, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Vector icons drawn in code, so they look the same on every device. */
@Composable
private fun Icon(glyph: Glyph, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 22f
        val line = Stroke(2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun shape(vararg p: Float) = Path().apply {
            moveTo(p[0] * u, p[1] * u)
            for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u)
            close()
        }
        fun bar(x: Float) = drawRoundRect(color, Offset(x * u, 4 * u), Size(4 * u, 14 * u), CornerRadius(u))
        fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 2 * u, StrokeCap.Round)
        fun dot(x: Float, y: Float) = drawCircle(color, 3 * u, Offset(x * u, y * u))

        when (glyph) {
            Glyph.HOME -> drawPath(shape(3f, 10f, 11f, 3f, 19f, 10f, 19f, 19f, 3f, 19f), color, style = line)
            Glyph.LIBRARY -> {
                stroke(10f, 16f, 10f, 4f); stroke(10f, 4f, 17f, 6f); dot(7f, 16f)
            }
            Glyph.SETTINGS -> {
                stroke(3f, 7f, 19f, 7f); stroke(3f, 15f, 19f, 15f); dot(14f, 7f); dot(8f, 15f)
            }
            Glyph.PLAY -> drawPath(shape(6f, 3f, 19f, 11f, 6f, 19f), color)
            Glyph.PAUSE -> { bar(5f); bar(13f) }
            Glyph.NEXT -> { drawPath(shape(3f, 4f, 15f, 11f, 3f, 18f), color); bar(15f) }
        }
    }
}