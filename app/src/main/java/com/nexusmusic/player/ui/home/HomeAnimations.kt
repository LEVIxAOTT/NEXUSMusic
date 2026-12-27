@file:Suppress("DEPRECATION") // LocalLifecycleOwner: avoids adding a dependency

package com.nexusmusic.player.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.data.media.artwork.EmbeddedArtworkRepository
import com.nexusmusic.player.feature.library.components.TrackArtwork
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.time.Duration.Companion.milliseconds

internal object Noir {
    val Night = Color(0xFF08090F)
    val Card = Color(0xFF151723)
    val Ivory = Color(0xFFF7F4EF)
    val Grey = Color(0xFF9497AB)
    val Peach = Color(0xFFFFB58F)
    val Iris = Color(0xFF8D7BFF)
    val Glow = Brush.linearGradient(listOf(Peach, Iris))
}

private object Motion {
    val Bounce = spring<Float>(dampingRatio = 0.5f, stiffness = 400f)
    val Settle = spring<Float>(dampingRatio = 0.72f, stiffness = 160f)
}

/** True while resumed; [onResume] runs on every return to the screen. */
@Composable
internal fun rememberResumed(onResume: () -> Unit = {}): State<Boolean> {
    val owner = LocalLifecycleOwner.current
    val callback by rememberUpdatedState(onResume)
    val resumed = remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            resumed.value = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (event == Lifecycle.Event.ON_RESUME) callback()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return resumed
}

/** False when the screen is inactive or system animations are off. */
@Composable
private fun rememberMotionAllowed(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val resumed by rememberResumed()
    return remember(resumed) {
        resumed && Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

@Composable
internal fun Modifier.press(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) 0.95f else 1f, Motion.Bounce, label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Staggered entrance that does not replay after scrolling away. */
@Composable
internal fun Reveal(order: Int = 0, content: @Composable () -> Unit) {
    var done by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!done) {
            delay((order * 70).milliseconds)
            progress.animateTo(1f, Motion.Settle)
            done = true
        }
    }
    Box(Modifier.graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 40.dp.toPx()
    }) { content() }
}

@Composable
internal fun AmbientArtwork(track: Track?, art: EmbeddedArtworkRepository) {
    Crossfade(track, animationSpec = tween(900), label = "ambient") { shown ->
        if (shown != null) {
            val blurred = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            TrackArtwork(
                track = shown, repository = art,
                modifier = Modifier.fillMaxWidth().height(480.dp)
                    .blur(48.dp).alpha(if (blurred) 0.35f else 0.1f),
                contentDescription = "", cornerRadius = 0.dp,
                maxDimensionPx = 256, animatedFallback = false
            )
        }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Noir.Night, Noir.Night))))
}

internal fun Modifier.heroParallax(list: LazyListState, heroIndex: Int): Modifier = graphicsLayer {
    val y = if (list.firstVisibleItemIndex == heroIndex) list.firstVisibleItemScrollOffset.toFloat() else 0f
    translationY = y * 0.3f
    alpha = 1f - (y / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.55f
}

/** Swipe left for next, right for previous. Breathes while playing. */
@Composable
internal fun HeroStage(
    track: Track,
    art: EmbeddedArtworkRepository,
    playing: Boolean,
    canPrevious: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    overlay: @Composable BoxScope.(Track) -> Unit,
    controls: @Composable BoxScope.() -> Unit
) {
    var drag by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(1) }
    val motion = rememberMotionAllowed()
    val haptics = LocalHapticFeedback.current
    val breath = remember { Animatable(1f) }
    val rest by animateFloatAsState(if (playing) 1f else 0.94f, Motion.Settle, label = "rest")
    LaunchedEffect(playing, motion) {
        if (playing && motion) {
            breath.animateTo(1.018f, infiniteRepeatable(tween(2600), RepeatMode.Reverse))
        } else breath.snapTo(1f)
    }
    val dragState = rememberDraggableState { delta ->
        val resistance = if (drag + delta > 0f && !canPrevious) 0.15f else 0.75f
        drag = (drag + delta * resistance).coerceIn(-width * 0.4f, width * 0.4f)
    }

    Box(
        Modifier.fillMaxWidth().aspectRatio(0.95f)
            .onSizeChanged { width = it.width }
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStopped = {
                    if (drag < -width * 0.22f || (drag > width * 0.22f && canPrevious)) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    if (drag < -width * 0.22f) onNext()
                    else if (drag > width * 0.22f && canPrevious) onPrevious()
                    animate(drag, 0f, animationSpec = Motion.Settle) { value, _ -> drag = value }
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null, onClickLabel = "Open player", onClick = onOpen
            )
            .graphicsLayer {
                translationX = drag
                rotationZ = drag / width * 5f
                rotationY = drag / width * 24f
                cameraDistance = 14f * density
                scaleX = rest * breath.value
                scaleY = scaleX
            }
            .shadow(24.dp, RoundedCornerShape(34.dp), spotColor = Noir.Iris)
            .background(Noir.Card)
    ) {
        AnimatedContent(
            targetState = track,
            contentKey = { it.id },
            transitionSpec = {
                (scaleIn(tween(500), initialScale = 1.08f) + fadeIn(tween(500))) togetherWith fadeOut(tween(300))
            },
            label = "hero"
        ) { shown ->
            Box(Modifier.fillMaxSize()) {
                TrackArtwork(
                    track = shown, repository = art, modifier = Modifier.fillMaxSize(),
                    contentDescription = "Artwork for ${shown.title}", cornerRadius = 34.dp,
                    maxDimensionPx = 768, animatedFallback = false
                )
                Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.4f to Color.Transparent, 1f to Noir.Night.copy(alpha = 0.96f))
                ))
                overlay(shown)
            }
        }
        controls()
    }
}

@Composable
internal fun PlayPauseButton(playing: Boolean, buffering: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val morph by animateFloatAsState(if (playing) 1f else 0f, tween(300), label = "morph")
    val turn = remember { Animatable(0f) }
    LaunchedEffect(buffering) {
        if (buffering) turn.animateTo(turn.value + 360f, infiniteRepeatable(tween(900, easing = LinearEasing)))
    }
    Box(
        modifier.press(onClick).size(66.dp).clip(CircleShape).background(Noir.Glow),
        contentAlignment = Alignment.Center
    ) {
        if (buffering) {
            Canvas(Modifier.size(56.dp).graphicsLayer { rotationZ = turn.value }) {
                drawArc(Noir.Night, 0f, 80f, useCenter = false, style = Stroke(3.dp.toPx()))
            }
        }
        Canvas(Modifier.size(22.dp)) {
            val s = size.width
            fun mix(a: Float, b: Float) = (a + (b - a) * morph) * s
            fun quad(p: List<Offset>) = Path().apply {
                moveTo(p[0].x, p[0].y)
                p.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(quad(listOf(
                Offset(mix(0.15f, 0.12f), 0f), Offset(mix(0.55f, 0.38f), mix(0.25f, 0f)),
                Offset(mix(0.55f, 0.38f), mix(0.75f, 1f)), Offset(mix(0.15f, 0.12f), s)
            )), Noir.Night)
            drawPath(quad(listOf(
                Offset(mix(0.54f, 0.62f), mix(0.245f, 0f)), Offset(mix(0.95f, 0.88f), mix(0.5f, 0f)),
                Offset(mix(0.95f, 0.88f), mix(0.5f, 1f)), Offset(mix(0.54f, 0.62f), mix(0.755f, 1f))
            )), Noir.Night)
        }
    }
}

internal fun Modifier.coverFlow(pager: PagerState, page: Int): Modifier = graphicsLayer {
    val o = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
    rotationY = o * 36f
    scaleX = 1f - abs(o) * 0.2f
    scaleY = scaleX
    alpha = 1f - abs(o) * 0.5f
    cameraDistance = 12f * density
}

@Composable
internal fun PageIndicator(pager: PagerState) {
    val count = pager.pageCount.coerceAtLeast(1)
    val progress by animateFloatAsState((pager.currentPage + 1f) / count, Motion.Settle, label = "page")
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(96.dp).height(3.dp).clip(CircleShape).background(Noir.Card)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(Noir.Glow))
        }
        Text("${pager.currentPage + 1} of $count", color = Noir.Grey, fontSize = 11.sp)
    }
}

/** Animated selection background for song rows. */
@Composable
internal fun Modifier.selectionGlow(selected: Boolean): Modifier {
    val transition = updateTransition(selected, label = "selection")
    val fill by transition.animateColor(label = "fill") {
        if (it) Noir.Iris.copy(alpha = 0.2f) else Color.Transparent
    }
    return clip(RoundedCornerShape(20.dp)).background(fill)
}

@Composable
internal fun PlayingBars(playing: Boolean) {
    val moving = playing && rememberMotionAllowed()
    var phase by remember { mutableFloatStateOf(0.7f) }
    LaunchedEffect(moving) {
        while (moving) withFrameMillis { phase = it % 900 / 900f * 2f * PI.toFloat() }
    }
    Canvas(Modifier.size(20.dp, 18.dp)) {
        val w = size.width / 7
        repeat(4) { i ->
            val h = size.height * (0.25f + 0.75f * abs(sin(phase + i * 1.4f)))
            drawRoundRect(Noir.Peach, Offset(i * 2 * w, size.height - h), Size(w, h), CornerRadius(w))
        }
    }
}

@Composable
internal fun RefreshButton(loading: Boolean, onClick: () -> Unit) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(loading) {
        if (loading) turn.animateTo(turn.value + 360f, infiniteRepeatable(tween(900, easing = LinearEasing)))
        else turn.snapTo(0f)
    }
    Box(
        Modifier.press(onClick).size(48.dp).clip(CircleShape).background(Noir.Card),
        contentAlignment = Alignment.Center
    ) {
        Text("↻", color = Noir.Peach, fontSize = 24.sp, modifier = Modifier.graphicsLayer { rotationZ = turn.value })
    }
}

// ---------- Touch and hold ----------

@Composable
internal fun Modifier.tapAndHold(onTap: () -> Unit, onHold: () -> Unit): Modifier {
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val haptics = LocalHapticFeedback.current
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (down) 0.95f else 1f, Motion.Bounce, label = "hold")
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .semantics {
            onClick { tap(); true }
            onLongClick { hold(); true }
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = { down = true; tryAwaitRelease(); down = false },
                onTap = { tap() },
                onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    hold()
                }
            )
        }
}

// ---------- Wave that rises with playback (decorative, not audio analysis) ----------

@Composable
internal fun WaveVisualizer(playing: Boolean) {
    val moving = playing && rememberMotionAllowed()
    var time by remember { mutableFloatStateOf(0f) }
    val level by animateFloatAsState(if (playing) 1f else 0.1f, Motion.Settle, label = "level")
    LaunchedEffect(moving) {
        while (moving) withFrameMillis { time = it % 4000L / 4000f * 2f * PI.toFloat() }
    }
    Canvas(Modifier.fillMaxWidth().padding(horizontal = 28.dp).height(42.dp)) {
        val step = size.width / 42
        repeat(42) { i ->
            val wave = abs(sin(time * 3 + i * 0.45f) * cos(time * 2 - i * 0.2f))
            val h = (size.height * (0.12f + 0.88f * wave) * level).coerceAtLeast(3.dp.toPx())
            drawRoundRect(Noir.Glow, Offset(i * step, (size.height - h) / 2), Size(step * 0.5f, h), CornerRadius(step))
        }
    }
}

// ---------- Search and sort ----------

@Composable
internal fun SearchField(query: String, onQuery: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val edge by animateColorAsState(if (focused) Noir.Peach else Noir.Card, label = "edge")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp).clip(CircleShape).background(Noir.Card)
            .border(1.5.dp, edge, CircleShape).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = TextStyle(color = Noir.Ivory, fontSize = 15.sp),
            cursorBrush = SolidColor(Noir.Peach),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) Text("Search songs or artists", color = Noir.Grey, fontSize = 15.sp)
                    field()
                }
            }
        )
        AnimatedVisibility(visible = query.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Text("Clear", color = Noir.Peach, fontSize = 13.sp, modifier = Modifier.press { onQuery("") })
        }
    }
}

@Composable
internal fun SortBar(selected: Int, onSelect: (Int) -> Unit) {
    val position by animateFloatAsState(selected.toFloat(), Motion.Bounce, label = "sort")
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp).height(40.dp)
            .clip(CircleShape).background(Noir.Card)
    ) {
        Box(
            Modifier.fillMaxWidth(0.25f).fillMaxHeight()
                .graphicsLayer { translationX = position * size.width }
                .clip(CircleShape).background(Noir.Glow)
        )
        Row(Modifier.fillMaxSize()) {
            listOf("Library", "Title", "Artist", "Length").forEachIndexed { i, label ->
                Box(Modifier.weight(1f).fillMaxHeight().press { onSelect(i) }, contentAlignment = Alignment.Center) {
                    Text(
                        label, color = if (i == selected) Noir.Night else Noir.Grey,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ---------- Numbers and loading ----------

@Composable
internal fun RollingNumber(value: Int) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
        },
        label = "number"
    ) { number ->
        Text("$number", color = Noir.Ivory, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun SkeletonRows() {
    val shift by rememberInfiniteTransition(label = "skeleton").animateFloat(
        0f, 1600f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "shift"
    )
    Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(4) {
            Box(
                Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(20.dp)).drawBehind {
                    drawRect(Brush.linearGradient(
                        listOf(Noir.Card, Color(0xFF2B2E43), Noir.Card),
                        start = Offset(shift - 500f, 0f), end = Offset(shift, 0f)
                    ))
                }
            )
        }
    }
}

// ---------- Floating player that drops in after the hero scrolls away ----------

@Composable
internal fun FloatingNowPlaying(
    visible: Boolean, track: Track?, art: EmbeddedArtworkRepository, playing: Boolean,
    modifier: Modifier, onToggle: () -> Unit, onOpen: () -> Unit
) {
    AnimatedVisibility(
        visible = visible && track != null,
        modifier = modifier,
        enter = slideInVertically(spring(0.7f, 300f)) { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut()
    ) {
        if (track != null) Row(
            Modifier.fillMaxWidth().padding(12.dp).shadow(18.dp, CircleShape)
                .clip(CircleShape).background(Noir.Card).press(onOpen).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                track = track, repository = art, modifier = Modifier.size(44.dp).clip(CircleShape),
                contentDescription = "Artwork for ${track.title}", cornerRadius = 22.dp,
                maxDimensionPx = 256, animatedFallback = false
            )
            Text(
                track.title.ifBlank { "Unknown track" }, color = Noir.Ivory, fontSize = 14.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            PlayingBars(playing)
            Text(
                if (playing) "Pause" else "Play", color = Noir.Peach, fontSize = 13.sp,
                modifier = Modifier.press(onToggle).padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

// ---------- Quick look: hold a song, then drag the cover to tilt it ----------

@Composable
internal fun QuickLook(
    track: Track?, art: EmbeddedArtworkRepository,
    onDismiss: () -> Unit, onPlay: (Track) -> Unit
) {
    var last by remember { mutableStateOf(track) }
    if (track != null) last = track
    BackHandler(enabled = track != null, onBack = onDismiss)
    AnimatedVisibility(
        visible = track != null,
        enter = fadeIn() + scaleIn(spring(0.6f, 260f), initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f)
    ) {
        val shown = last ?: return@AnimatedVisibility
        var tilt by remember { mutableStateOf(Offset.Zero) }
        val tiltX by animateFloatAsState(tilt.x, Motion.Settle, label = "tiltX")
        val tiltY by animateFloatAsState(tilt.y, Motion.Settle, label = "tiltY")
        Column(
            Modifier.fillMaxSize().background(Noir.Night.copy(alpha = 0.95f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null, onClick = onDismiss
                )
                .padding(36.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { tilt = Offset.Zero },
                            onDragCancel = { tilt = Offset.Zero }
                        ) { _, d ->
                            tilt = Offset(
                                (tilt.x + d.x / 12f).coerceIn(-20f, 20f),
                                (tilt.y - d.y / 12f).coerceIn(-20f, 20f)
                            )
                        }
                    }
                    .graphicsLayer {
                        rotationY = tiltX
                        rotationX = tiltY
                        cameraDistance = 16f * density
                    }
                    .shadow(30.dp, RoundedCornerShape(32.dp), spotColor = Noir.Iris)
            ) {
                TrackArtwork(
                    track = shown, repository = art, modifier = Modifier.fillMaxSize(),
                    contentDescription = "Artwork for ${shown.title}", cornerRadius = 32.dp,
                    maxDimensionPx = 768, animatedFallback = false
                )
            }
            Text(
                shown.title.ifBlank { "Unknown track" }, color = Noir.Ivory, fontSize = 24.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 26.dp)
            )
            Text(shown.artist.ifBlank { "Unknown artist" }, color = Noir.Grey, fontSize = 15.sp)
            Text(shown.album, color = Noir.Grey, fontSize = 13.sp)
            Text(
                "Play now", color = Noir.Night, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 24.dp).press { onPlay(shown); onDismiss() }
                    .clip(CircleShape).background(Noir.Glow).padding(horizontal = 40.dp, vertical = 15.dp)
            )
        }
    }
}

// ---------- Immersive player: spinning record, tonearm, swipe down to close ----------

@Composable
internal fun ImmersivePlayer(
    visible: Boolean, track: Track?, art: EmbeddedArtworkRepository,
    playing: Boolean, buffering: Boolean, canPrevious: Boolean,
    onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onClose: () -> Unit
) {
    val open = visible && track != null
    BackHandler(enabled = open, onBack = onClose)
    AnimatedVisibility(
        visible = open,
        enter = slideInVertically(spring(0.85f, 220f)) { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
    ) {
        if (track == null) return@AnimatedVisibility
        var pull by remember { mutableFloatStateOf(0f) }
        var height by remember { mutableIntStateOf(1) }
        val pullState = rememberDraggableState { pull = (pull + it).coerceAtLeast(0f) }
        val motion = rememberMotionAllowed()
        val spin = remember { Animatable(0f) }
        val arm by animateFloatAsState(if (playing) 10f else -8f, Motion.Settle, label = "arm")
        LaunchedEffect(playing, motion) {
            if (playing && motion) {
                spin.snapTo(spin.value % 360f)
                spin.animateTo(spin.value + 360f, infiniteRepeatable(tween(5000, easing = LinearEasing)))
            }
        }
        Box(
            Modifier.fillMaxSize()
                .onSizeChanged { height = it.height }
                .draggable(
                    state = pullState,
                    orientation = Orientation.Vertical,
                    onDragStopped = {
                        if (pull > height * 0.18f) onClose()
                        else animate(pull, 0f, animationSpec = Motion.Settle) { value, _ -> pull = value }
                    }
                )
                .graphicsLayer { translationY = pull }
                .background(Noir.Night)
        ) {
            AmbientArtwork(track, art)
            Column(
                Modifier.fillMaxSize().padding(26.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Close", color = Noir.Grey, fontSize = 14.sp, modifier = Modifier.press(onClose).padding(10.dp))
                Box(Modifier.weight(1f, fill = false).aspectRatio(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.value },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2
                            drawCircle(Color(0xFF05060A), r)
                            for (i in 0..8) {
                                drawCircle(Color.White.copy(alpha = 0.07f), r * (0.66f + i * 0.036f), style = Stroke(1.dp.toPx()))
                            }
                        }
                        TrackArtwork(
                            track = track, repository = art,
                            modifier = Modifier.fillMaxSize(0.62f).clip(CircleShape),
                            contentDescription = "Artwork for ${track.title}", cornerRadius = 200.dp,
                            maxDimensionPx = 768, animatedFallback = false
                        )
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val pivot = Offset(size.width * 0.94f, size.height * 0.06f)
                        val tip = Offset(pivot.x, size.height * 0.55f)
                        rotate(arm, pivot) {
                            drawLine(Noir.Ivory, pivot, tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                            drawCircle(Noir.Peach, 8.dp.toPx(), tip)
                        }
                        drawCircle(Noir.Grey, 13.dp.toPx(), pivot)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        track.title.ifBlank { "Unknown track" }, color = Noir.Ivory, fontSize = 25.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(track.artist.ifBlank { "Unknown artist" }, color = Noir.Grey, fontSize = 15.sp, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Text(
                        "Previous", color = if (canPrevious) Noir.Ivory else Noir.Grey.copy(alpha = 0.4f),
                        modifier = Modifier.press { if (canPrevious) onPrevious() }.padding(10.dp)
                    )
                    PlayPauseButton(playing, buffering, Modifier, onToggle)
                    Text("Next", color = Noir.Ivory, modifier = Modifier.press(onNext).padding(10.dp))
                }
            }
        }
    }
}