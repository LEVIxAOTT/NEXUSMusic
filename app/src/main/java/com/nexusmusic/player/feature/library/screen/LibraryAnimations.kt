package com.nexusmusic.player.feature.library.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal object LibColors {
    val Night = Color(0xFF08090F)
    val Card = Color(0xFF151723)
    val Ivory = Color(0xFFF7F4EF)
    val Grey = Color(0xFF9497AB)
    val Peach = Color(0xFFFFB58F)
    val Iris = Color(0xFF8D7BFF)
    val Glow = Brush.linearGradient(listOf(Peach, Iris))
}

@Composable
internal fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) 0.96f else 1f, spring(0.45f, 500f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** The first rows cascade in once. */
@Composable
internal fun Modifier.riseIn(index: Int): Modifier {
    var done by rememberSaveable { mutableStateOf(index > 9) }
    val progress = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!done) {
            progress.animateTo(1f, tween(380, delayMillis = index * 45, easing = FastOutSlowInEasing))
            done = true
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 36.dp.toPx()
    }
}

@Composable
internal fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val position by animateFloatAsState(selected.toFloat(), spring(0.7f, 350f), label = "tab")
    Box(Modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(LibColors.Card)) {
        Box(
            Modifier.fillMaxWidth(1f / labels.size).fillMaxHeight()
                .graphicsLayer { translationX = position * size.width }
                .clip(CircleShape).background(LibColors.Glow)
        )
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { index, label ->
                Box(Modifier.weight(1f).fillMaxHeight().pressable { onSelect(index) }, contentAlignment = Alignment.Center) {
                    Text(
                        label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        color = if (index == selected) LibColors.Night else LibColors.Grey
                    )
                }
            }
        }
    }
}

@Composable
internal fun SearchBar(query: String, onQuery: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val edge by animateColorAsState(if (focused) LibColors.Peach else LibColors.Card, label = "edge")
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(LibColors.Card)
            .border(1.5.dp, edge, CircleShape).padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = TextStyle(color = LibColors.Ivory, fontSize = 15.sp),
            cursorBrush = SolidColor(LibColors.Peach),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) Text("Search songs, artists, albums", color = LibColors.Grey, fontSize = 15.sp)
                    field()
                }
            }
        )
        AnimatedVisibility(visible = query.isNotEmpty(), enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Text("Clear", color = LibColors.Peach, fontSize = 13.sp, modifier = Modifier.pressable { onQuery("") })
        }
    }
}

@Composable
internal fun SpinningRefresh(loading: Boolean, onClick: () -> Unit) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(loading) {
        if (loading) turn.animateTo(turn.value + 360f, infiniteRepeatable(tween(900, easing = LinearEasing)))
        else turn.snapTo(0f)
    }
    Box(
        Modifier.pressable(onClick).size(46.dp).clip(CircleShape).background(LibColors.Card),
        contentAlignment = Alignment.Center
    ) {
        Text("↻", color = LibColors.Peach, fontSize = 24.sp, modifier = Modifier.graphicsLayer { rotationZ = turn.value })
    }
}

@Composable
internal fun Equalizer(playing: Boolean) {
    var phase by remember { mutableFloatStateOf(0.7f) }
    LaunchedEffect(playing) {
        while (playing) withFrameMillis { phase = it % 900L / 900f * 2f * PI.toFloat() }
    }
    Canvas(Modifier.size(20.dp, 18.dp)) {
        val w = size.width / 7
        repeat(4) { i ->
            val h = size.height * (0.25f + 0.75f * abs(sin(phase + i * 1.4f)))
            drawRoundRect(LibColors.Peach, Offset(i * 2 * w, size.height - h), Size(w, h), CornerRadius(w))
        }
    }
}

@Composable
internal fun ShimmerList() {
    val shift by rememberInfiniteTransition(label = "shimmer").animateFloat(
        0f, 1600f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "shift"
    )
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(7) {
            Box(
                Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(18.dp)).drawBehind {
                    drawRect(Brush.linearGradient(
                        listOf(LibColors.Card, Color(0xFF2B2E43), LibColors.Card),
                        start = Offset(shift - 500f, 0f), end = Offset(shift, 0f)
                    ))
                }
            )
        }
    }
}

/** Drag or tap the letters to jump through a long list. */
@Composable
internal fun AlphabetRail(letters: List<Char>, modifier: Modifier, onJump: suspend (Char) -> Unit) {
    var letter by remember { mutableStateOf<Char?>(null) }
    var height by remember { mutableIntStateOf(1) }
    val jump by rememberUpdatedState(onJump)
    LaunchedEffect(letter) { letter?.let { jump(it) } }
    fun pick(y: Float) {
        letter = letters.getOrNull((y / height * letters.size).toInt().coerceIn(0, letters.lastIndex.coerceAtLeast(0)))
    }
    Box(modifier) {
        Column(
            Modifier.align(Alignment.CenterEnd).width(22.dp).fillMaxHeight(0.92f)
                .onSizeChanged { height = it.height }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { pick(it.y) },
                        onDragEnd = { letter = null },
                        onDragCancel = { letter = null }
                    ) { change, _ -> pick(change.position.y) }
                }
                .pointerInput(letters) {
                    detectTapGestures(onPress = { pick(it.y); tryAwaitRelease(); letter = null })
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEach {
                Text(
                    "$it", fontSize = 10.sp, modifier = Modifier.weight(1f),
                    color = if (it == letter) LibColors.Peach else LibColors.Grey
                )
            }
        }
        letter?.let {
            Box(
                Modifier.align(Alignment.Center).size(92.dp).clip(CircleShape).background(LibColors.Glow),
                contentAlignment = Alignment.Center
            ) {
                Text("$it", color = LibColors.Night, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun PopButton(visible: Boolean, label: String, modifier: Modifier, onClick: () -> Unit) {
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = scaleIn(spring(0.5f, 400f)) + fadeIn(), exit = scaleOut() + fadeOut()
    ) {
        Box(
            Modifier.pressable(onClick).size(52.dp).clip(CircleShape).background(LibColors.Glow),
            contentAlignment = Alignment.Center
        ) {
            Text(label, color = LibColors.Night, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SlideInPanel(visible: Boolean, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(enabled = visible, onBack = onBack)
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(spring(0.85f, 260f)) { it } + fadeIn(),
        exit = slideOutHorizontally { it } + fadeOut()
    ) { content() }
}