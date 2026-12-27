package com.nexusmusic.player.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexusmusic.player.feature.playback.PlaybackViewModel
import com.nexusmusic.player.feature.settings.audio.AudioStudioScreen
import com.nexusmusic.player.feature.settings.components.AppUpdateCard
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ================================================================
// SONIC NOIR PALETTE (follows the Theme and Accent settings)
// ================================================================

private data class NoirPalette(
    val background: Color = Color(0xFF09090E),
    val backgroundTop: Color = Color(0xFF11101B),
    val surface: Color = Color(0xFF14141D),
    val surfaceElevated: Color = Color(0xFF1C1B27),
    val border: Color = Color(0xFF302C40),
    val accent: Color = Color(0xFF9B7BFF),
    val accentLight: Color = Color(0xFFC3AEFF),
    val accentDeep: Color = Color(0xFF514080)
) {
    val champagne = Color(0xFFE7D2A5)
    val primaryText = Color(0xFFF4F0FA)
    val secondaryText = Color(0xFFA5A1B4)
    val muted = Color(0xFF7D798C)
    val danger = Color(0xFFFF777F)
}

private val LocalPalette = compositionLocalOf { NoirPalette() }

/** 0 means motion is off; 1 is normal; 1.5 is the strongest. */
private val LocalMotion = compositionLocalOf { 1f }

@Composable
private fun rememberPalette(
    theme: String,
    accent: String,
    animate: Boolean
): NoirPalette {
    val tones = if (theme == "MIDNIGHT") {
        NoirPalette(
            background = Color(0xFF060B17),
            backgroundTop = Color(0xFF0D1730),
            surface = Color(0xFF0F1729),
            surfaceElevated = Color(0xFF172239),
            border = Color(0xFF283757)
        )
    } else {
        NoirPalette()
    }

    val (main, light, deep) = when (accent) {
        "CHAMPAGNE" -> Triple(
            Color(0xFFD9B873), Color(0xFFF2DFB2), Color(0xFF6E5A30)
        )
        "BLUE" -> Triple(
            Color(0xFF5B9DFF), Color(0xFFABCBFF), Color(0xFF284B82)
        )
        else -> Triple(
            Color(0xFF9B7BFF), Color(0xFFC3AEFF), Color(0xFF514080)
        )
    }

    val spec: AnimationSpec<Color> = if (animate) tween(500) else snap()

    val background by animateColorAsState(tones.background, spec, label = "bg")
    val backgroundTop by animateColorAsState(tones.backgroundTop, spec, label = "bgTop")
    val surface by animateColorAsState(tones.surface, spec, label = "surface")
    val elevated by animateColorAsState(tones.surfaceElevated, spec, label = "elevated")
    val border by animateColorAsState(tones.border, spec, label = "border")
    val accentColor by animateColorAsState(main, spec, label = "accent")
    val accentLight by animateColorAsState(light, spec, label = "accentLight")
    val accentDeep by animateColorAsState(deep, spec, label = "accentDeep")

    return NoirPalette(
        background = background,
        backgroundTop = backgroundTop,
        surface = surface,
        surfaceElevated = elevated,
        border = border,
        accent = accentColor,
        accentLight = accentLight,
        accentDeep = accentDeep
    )
}

// ================================================================
// SECTION IDENTIFIERS
// ================================================================

private enum class Section(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val icon: String,
    val listIndex: Int
) {
    PLAYBACK("PLAYBACK", "Playback", "Control how your music behaves", "♫", 3),
    APPEARANCE("APPEARANCE", "Look", "Shape your listening environment", "◈", 4),
    LIBRARY("MUSIC LIBRARY", "Library", "Manage your local collection", "▤", 5),
    AUDIO("AUDIO", "Audio", "Fine-tune your listening preferences", "≋", 6),
    ABOUT("ABOUT", "About", "The details behind your player", "✦", 7),
    UPDATES("ABOUT & UPDATES", "Updates", "Keep NEXUS Music current", "↻", 8)
}

private const val TWO_PI = (2 * PI).toFloat()

// ================================================================
// SETTINGS SCREEN
// ================================================================

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    settingsViewModel: SettingsViewModel = viewModel(),
    playbackViewModel: PlaybackViewModel = viewModel()
) {
    val state by settingsViewModel.uiState.collectAsState()

    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioStudio by rememberSaveable { mutableStateOf(false) }

    // Held above the Audio Studio switch so they survive the round trip.
    var collapsed by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val listState = rememberLazyListState()
    val intro = remember { Animatable(0f) }

    val motion =
        if (state.animationsEnabled) state.animationIntensity else 0f
    val animate = motion > 0.01f

    val palette = rememberPalette(state.theme, state.accent, animate)

    LaunchedEffect(Unit) {
        if (animate) {
            intro.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        } else {
            intro.snapTo(1f)
        }
    }

    // Sends the latest saved audio settings to PlaybackService.
    val pushAudio: () -> Unit = {
        playbackViewModel.setAudioConfig(
            settingsViewModel.audioConfig.value
        )
    }

    BackHandler(enabled = showAudioStudio) {
        showAudioStudio = false
    }

    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalMotion provides motion
    ) {
        AnimatedContent(
            targetState = showAudioStudio,
            modifier = modifier
                .fillMaxSize()
                .background(palette.background),
            transitionSpec = {
                val duration = if (animate) 320 else 0
                val direction = if (targetState) 1 else -1

                (slideInHorizontally(tween(duration)) { direction * it / 5 } +
                        fadeIn(tween(duration))) togetherWith
                        (slideOutHorizontally(tween(duration)) { -direction * it / 5 } +
                                fadeOut(tween(duration)))
            },
            label = "settingsDestination"
        ) { studioOpen ->

            if (studioOpen) {
                AudioStudioScreen(
                    modifier = Modifier.fillMaxSize(),
                    onBack = { showAudioStudio = false },
                    onConfigChanged = { updated ->
                        settingsViewModel.applyStudioConfig(updated)
                        playbackViewModel.setAudioConfig(updated)
                    }
                )
            } else {
                SettingsContent(
                    state = state,
                    viewModel = settingsViewModel,
                    listState = listState,
                    intro = { intro.value },
                    collapsed = collapsed,
                    onToggleSection = { section ->
                        collapsed = ArrayList(collapsed).apply {
                            if (!remove(section.name)) add(section.name)
                        }
                    },
                    onExpandSection = { section ->
                        collapsed = ArrayList(collapsed).apply {
                            remove(section.name)
                        }
                    },
                    onAudioChanged = pushAudio,
                    onOpenStudio = {
                        pushAudio()
                        showAudioStudio = true
                    },
                    onResetRequest = { showResetDialog = true }
                )
            }
        }

        if (showResetDialog) {
            ResetDialog(
                onConfirm = {
                    settingsViewModel.resetAllSettings()
                    pushAudio()
                    showResetDialog = false
                },
                onDismiss = { showResetDialog = false }
            )
        }
    }
}

// ================================================================
// MAIN CONTENT
// ================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    listState: LazyListState,
    intro: () -> Float,
    collapsed: List<String>,
    onToggleSection: (Section) -> Unit,
    onExpandSection: (Section) -> Unit,
    onAudioChanged: () -> Unit,
    onOpenStudio: () -> Unit,
    onResetRequest: () -> Unit
) {
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    var jumpBarHeight by remember { mutableIntStateOf(0) }

    val activeSection by remember(listState) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0 && !listState.canScrollForward) {
                Section.UPDATES
            } else {
                val index = listState.layoutInfo.visibleItemsInfo
                    .lastOrNull { it.offset <= jumpBarHeight + 48 }
                    ?.index ?: 0

                Section.values().lastOrNull { it.listIndex <= index }
                    ?: Section.PLAYBACK
            }
        }
    }

    // Staggered entrance, read in the draw phase to avoid recomposition.
    fun Modifier.reveal(order: Int) = graphicsLayer {
        val progress = (intro() * 1.6f - order * 0.1f).coerceIn(0f, 1f)
        alpha = progress
        translationY = (1f - progress) * 36.dp.toPx()
    }

    val bottomInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {

        AmbientBackground()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomInset + 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            item(key = "header") {
                SettingsHeader(
                    Modifier
                        .reveal(0)
                        .padding(start = 20.dp, end = 20.dp, top = 26.dp)
                )
            }

            item(key = "hero") {
                HeroCard(
                    state = state,
                    modifier = Modifier
                        .reveal(1)
                        .padding(horizontal = 20.dp)
                )
            }

            stickyHeader(key = "jump") {
                JumpBar(
                    active = activeSection,
                    modifier = Modifier
                        .onSizeChanged { jumpBarHeight = it.height }
                        .reveal(2),
                    onSelected = { section ->
                        onExpandSection(section)
                        scope.launch {
                            if (motion > 0.01f) {
                                listState.animateScrollToItem(
                                    section.listIndex, -jumpBarHeight
                                )
                            } else {
                                listState.scrollToItem(
                                    section.listIndex, -jumpBarHeight
                                )
                            }
                        }
                    }
                )
            }

            // ---------------- PLAYBACK ----------------

            item(key = Section.PLAYBACK.name) {
                SettingsSection(
                    section = Section.PLAYBACK,
                    expanded = Section.PLAYBACK.name !in collapsed,
                    onToggle = { onToggleSection(Section.PLAYBACK) },
                    modifier = Modifier.reveal(3)
                ) {
                    SettingsSwitch(
                        title = "Gapless playback",
                        description = "Play consecutive tracks without silence.",
                        checked = state.gaplessPlayback,
                        onCheckedChange = viewModel::setGaplessPlayback
                    )
                    SettingsDivider()
                    SettingsSwitch(
                        title = "Autoplay",
                        description = "Continue with similar music when the queue ends.",
                        checked = state.autoplay,
                        onCheckedChange = viewModel::setAutoplay
                    )
                    SettingsDivider()
                    SettingsSwitch(
                        title = "Resume playback",
                        description = "Remember your last listening position.",
                        checked = state.resumePlayback,
                        onCheckedChange = viewModel::setResumePlayback
                    )
                    SettingsDivider()
                    SettingsSwitch(
                        title = "Headphone disconnect",
                        description = "Pause playback when headphones disconnect.",
                        checked = state.pauseOnHeadphoneDisconnect,
                        onCheckedChange = viewModel::setPauseOnHeadphoneDisconnect
                    )
                    SettingsDivider()
                    SettingsSlider(
                        title = "Crossfade",
                        description = "Transition duration between tracks.",
                        value = state.crossfadeSeconds.toFloat(),
                        valueRange = 0f..10f,
                        step = 1f,
                        valueLabel = {
                            if (it == 0f) "Off" else "${it.roundToInt()} sec"
                        },
                        onCommit = {
                            viewModel.setCrossfadeSeconds(it.roundToInt())
                        }
                    )
                }
            }

            // ---------------- APPEARANCE ----------------

            item(key = Section.APPEARANCE.name) {
                SettingsSection(
                    section = Section.APPEARANCE,
                    expanded = Section.APPEARANCE.name !in collapsed,
                    onToggle = { onToggleSection(Section.APPEARANCE) },
                    modifier = Modifier.reveal(4)
                ) {
                    SettingsText("Visual theme")
                    SegmentedChoice(
                        options = SettingsOptions.themes,
                        selected = state.theme,
                        onSelected = viewModel::setTheme
                    )
                    SettingsDivider()
                    SettingsText("Accent color")
                    SegmentedChoice(
                        options = SettingsOptions.accents,
                        selected = state.accent,
                        onSelected = viewModel::setAccent
                    )
                    SettingsDivider()
                    SettingsSwitch(
                        title = "Interface animations",
                        description = "Enable fluid transitions and motion effects.",
                        checked = state.animationsEnabled,
                        onCheckedChange = viewModel::setAnimationsEnabled
                    )
                    AnimatedVisibility(visible = state.animationsEnabled) {
                        SettingsSlider(
                            title = "Animation intensity",
                            description = "Adjust the visual motion strength.",
                            value = state.animationIntensity,
                            valueRange = 0f..1.5f,
                            step = 0.05f,
                            valueLabel = { "${(it * 100).roundToInt()}%" },
                            onCommit = viewModel::setAnimationIntensity
                        )
                    }
                    SettingsDivider()
                    SettingsSwitch(
                        title = "Audio visualizer",
                        description = "Show animated audio visual effects.",
                        checked = state.visualizerEnabled,
                        onCheckedChange = viewModel::setVisualizerEnabled
                    )
                }
            }

            // ---------------- LIBRARY ----------------

            item(key = Section.LIBRARY.name) {
                SettingsSection(
                    section = Section.LIBRARY,
                    expanded = Section.LIBRARY.name !in collapsed,
                    onToggle = { onToggleSection(Section.LIBRARY) },
                    modifier = Modifier.reveal(5)
                ) {
                    SettingsSwitch(
                        title = "Automatic library scan",
                        description = "Automatically scan for newly added music.",
                        checked = state.automaticLibraryScan,
                        onCheckedChange = viewModel::setAutomaticLibraryScan
                    )
                    SettingsDivider()
                    SettingsSlider(
                        title = "Minimum track duration",
                        description = "Ignore shorter audio files.",
                        value = state.minimumTrackDurationSeconds.toFloat(),
                        valueRange = 0f..600f,
                        step = 5f,
                        valueLabel = {
                            if (it == 0f) "No minimum" else "${it.roundToInt()} sec"
                        },
                        onCommit = {
                            viewModel.setMinimumTrackDurationSeconds(it.roundToInt())
                        }
                    )
                }
            }

            // ---------------- AUDIO ----------------

            item(key = Section.AUDIO.name) {
                SettingsSection(
                    section = Section.AUDIO,
                    expanded = Section.AUDIO.name !in collapsed,
                    onToggle = { onToggleSection(Section.AUDIO) },
                    modifier = Modifier.reveal(5)
                ) {
                    AudioStudioEntry(onClick = onOpenStudio)
                    SettingsDivider()
                    SoundProfiles(
                        selected = state.soundProfile,
                        onSelected = {
                            viewModel.applySoundProfile(it)
                            onAudioChanged()
                        }
                    )
                    SettingsDivider()
                    SettingsText("ReplayGain")
                    SegmentedChoice(
                        options = SettingsOptions.replayGainModes,
                        selected = state.replayGain,
                        onSelected = {
                            viewModel.setReplayGain(it)
                            onAudioChanged()
                        }
                    )
                    SettingsDivider()
                    SettingsSlider(
                        title = "Bass boost",
                        description = "Preferred bass enhancement level.",
                        value = state.bassBoost.toFloat(),
                        valueRange = 0f..100f,
                        step = 1f,
                        valueLabel = { "${it.roundToInt()}%" },
                        onCommit = {
                            viewModel.setBassBoost(it.roundToInt())
                            onAudioChanged()
                        }
                    )
                    SettingsDivider()
                    SettingsSlider(
                        title = "Virtualizer",
                        description = "Preferred spatial audio enhancement.",
                        value = state.virtualizer.toFloat(),
                        valueRange = 0f..100f,
                        step = 1f,
                        valueLabel = { "${it.roundToInt()}%" },
                        onCommit = {
                            viewModel.setVirtualizer(it.roundToInt())
                            onAudioChanged()
                        }
                    )
                    SettingsDivider()
                    SettingsSlider(
                        title = "Preamp",
                        description = "Preferred output gain adjustment.",
                        value = state.preamp,
                        valueRange = -12f..12f,
                        step = 0.5f,
                        valueLabel = { "${"%.1f".format(it)} dB" },
                        onCommit = {
                            viewModel.setPreamp(it)
                            onAudioChanged()
                        }
                    )
                }
            }

            // ---------------- ABOUT ----------------

            item(key = Section.ABOUT.name) {
                SettingsSection(
                    section = Section.ABOUT,
                    expanded = Section.ABOUT.name !in collapsed,
                    onToggle = { onToggleSection(Section.ABOUT) },
                    modifier = Modifier.reveal(5)
                ) {
                    AboutRow("Application", "NEXUS Music")
                    SettingsDivider()
                    AboutRow("Design language", "SONIC NOIR")
                    SettingsDivider()
                    AboutRow("Platform", "Android")
                    SettingsDivider()
                    AboutRow("Experience", "Premium local music")
                }
            }

            // ---------------- ABOUT & UPDATES ----------------

            item(key = Section.UPDATES.name) {
                SettingsSection(
                    section = Section.UPDATES,
                    expanded = Section.UPDATES.name !in collapsed,
                    onToggle = { onToggleSection(Section.UPDATES) },
                    modifier = Modifier.reveal(5),
                    framed = false
                ) {
                    val palette = LocalPalette.current
                    AppUpdateCard(
                        modifier = Modifier.padding(top = 10.dp),
                        surface = palette.surface,
                        border = palette.border,
                        highlight = palette.accent
                    )
                }
            }

            item(key = "footer") {
                SettingsFooter(onReset = onResetRequest)
            }
        }
    }
}

// ================================================================
// MOTION HELPERS
// ================================================================

/** Endless 0..2π phase. Stays still when disabled. */
@Composable
private fun rememberPhase(
    enabled: Boolean,
    durationMillis: Int
): State<Float> {
    if (!enabled) {
        return remember { mutableFloatStateOf(0f) }
    }

    val transition = rememberInfiniteTransition(label = "phase")

    return transition.animateFloat(
        initialValue = 0f,
        targetValue = TWO_PI,
        animationSpec = infiniteRepeatable(
            tween(durationMillis, easing = LinearEasing)
        ),
        label = "phaseValue"
    )
}

@Composable
private fun rememberPressScale(
    interactionSource: MutableInteractionSource
): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    val motion = LocalMotion.current

    return animateFloatAsState(
        targetValue = if (pressed && motion > 0.01f) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pressScale"
    )
}

// ================================================================
// AMBIENT BACKGROUND
// ================================================================

@Composable
private fun AmbientBackground() {
    val palette = LocalPalette.current
    val motion = LocalMotion.current
    val phase = rememberPhase(
        enabled = motion > 0.01f,
        durationMillis = (24_000 / motion.coerceAtLeast(0.1f)).toInt()
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(palette.backgroundTop, palette.background)
            )
        )

        val t = phase.value
        val drift = size.width * 0.12f * motion

        fun glow(center: Offset, radius: Float, color: Color) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color, Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        glow(
            Offset(
                size.width * 0.85f + cos(t) * drift,
                size.height * 0.10f + sin(t) * drift
            ),
            size.width * 0.75f,
            palette.accent.copy(alpha = 0.17f)
        )

        glow(
            Offset(
                size.width * 0.05f + sin(t) * drift,
                size.height * 0.55f + cos(t) * drift
            ),
            size.width * 0.65f,
            palette.accentDeep.copy(alpha = 0.20f)
        )

        glow(
            Offset(
                size.width * 0.80f - sin(t) * drift,
                size.height * 0.92f - cos(t) * drift
            ),
            size.width * 0.55f,
            palette.champagne.copy(alpha = 0.06f)
        )
    }
}

// ================================================================
// HEADER
// ================================================================

@Composable
private fun SettingsHeader(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "PERSONALIZE",
            color = palette.accentLight,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.5.sp
        )
        Text(
            text = "Settings",
            color = palette.primaryText,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.2).sp
        )
        Text(
            text = "Make every listening session yours.",
            color = palette.secondaryText,
            fontSize = 13.sp
        )
    }
}

// ================================================================
// HERO CARD
// ================================================================

@Composable
private fun HeroCard(
    state: SettingsUiState,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    val motion = LocalMotion.current
    val shape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.accentDeep.copy(alpha = 0.55f),
                        palette.surface,
                        palette.surface
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        palette.accentLight.copy(alpha = 0.55f),
                        palette.border.copy(alpha = 0.3f),
                        palette.champagne.copy(alpha = 0.3f)
                    )
                ),
                shape = shape
            )
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {

            OrbitMark()

            Spacer(Modifier.width(15.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Your sound. Your world.",
                    color = palette.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "A listening experience designed around you.",
                    color = palette.secondaryText,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        AnimatedVisibility(visible = state.visualizerEnabled) {
            // Decorative animation; it does not read the audio signal.
            val phase = rememberPhase(
                enabled = motion > 0.01f,
                durationMillis = (4_200 / motion.coerceAtLeast(0.1f)).toInt()
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
                    .height(34.dp)
            ) {
                val bars = 36
                val slot = size.width / bars
                val barWidth = slot * 0.48f
                val brush = Brush.verticalGradient(
                    listOf(palette.accentLight, palette.accentDeep)
                )

                repeat(bars) { i ->
                    val wave =
                        abs(sin(phase.value * 3 + i * 0.55f)) * 0.6f +
                                abs(sin(phase.value * 5 + i * 1.3f)) * 0.4f
                    val barHeight = size.height * (0.14f + 0.86f * wave)

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(
                            i * slot + (slot - barWidth) / 2,
                            size.height - barHeight
                        ),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = "PROFILE",
                value = state.soundProfile?.label ?: "Custom",
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "REPLAYGAIN",
                value = state.replayGain.lowercase()
                    .replaceFirstChar { it.uppercase() },
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "CROSSFADE",
                value = if (state.crossfadeSeconds == 0) {
                    "Off"
                } else {
                    "${state.crossfadeSeconds} sec"
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** App mark with a slowly rotating light ring. */
@Composable
private fun OrbitMark() {
    val palette = LocalPalette.current
    val motion = LocalMotion.current
    val phase = rememberPhase(
        enabled = motion > 0.01f,
        durationMillis = (7_000 / motion.coerceAtLeast(0.1f)).toInt()
    )

    Box(
        modifier = Modifier.size(62.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            rotate(degrees = phase.value / TWO_PI * 360f) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            palette.accent,
                            palette.champagne,
                            Color.Transparent
                        )
                    ),
                    radius = size.minDimension / 2 - 1.5.dp.toPx(),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(palette.accent, palette.accentDeep)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "N",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.background.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            color = palette.muted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = palette.primaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

// ================================================================
// STICKY JUMP BAR
// ================================================================

@Composable
private fun JumpBar(
    active: Section,
    onSelected: (Section) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background.copy(alpha = 0.96f))
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Section.values().forEach { section ->
            val selected = section == active

            val container by animateColorAsState(
                if (selected) palette.accent.copy(alpha = 0.24f) else palette.surface,
                label = "jumpContainer"
            )

            Text(
                text = section.shortTitle,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(container)
                    .border(
                        1.dp,
                        if (selected) palette.accent else palette.border,
                        CircleShape
                    )
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelected(section) }
                    )
                    .padding(horizontal = 15.dp, vertical = 9.dp),
                color = if (selected) palette.accentLight else palette.secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ================================================================
// COLLAPSIBLE SECTION
// ================================================================

@Composable
private fun SettingsSection(
    section: Section,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalPalette.current
    val duration = if (LocalMotion.current > 0.01f) 320 else 0

    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(duration),
        label = "chevron"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .toggleable(
                    value = expanded,
                    role = Role.Button,
                    onValueChange = { onToggle() }
                )
                .semantics {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                palette.accent.copy(alpha = 0.28f),
                                palette.accent.copy(alpha = 0.07f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = section.icon,
                    color = palette.accentLight,
                    fontSize = 19.sp
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    color = palette.champagne,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = section.subtitle,
                    color = palette.secondaryText,
                    fontSize = 11.sp
                )
            }

            Canvas(
                modifier = Modifier
                    .size(30.dp)
                    .graphicsLayer { rotationZ = chevron }
            ) {
                drawCircle(palette.surfaceElevated)

                val stroke = 1.8.dp.toPx()
                val tip = Offset(size.width * 0.5f, size.height * 0.60f)

                drawLine(
                    palette.accentLight,
                    Offset(size.width * 0.34f, size.height * 0.43f),
                    tip,
                    stroke,
                    StrokeCap.Round
                )
                drawLine(
                    palette.accentLight,
                    tip,
                    Offset(size.width * 0.66f, size.height * 0.43f),
                    stroke,
                    StrokeCap.Round
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(duration)) + fadeIn(tween(duration)),
            exit = shrinkVertically(tween(duration)) + fadeOut(tween(duration))
        ) {
            if (!framed) {
                Column(Modifier.fillMaxWidth(), content = content)
                return@AnimatedVisibility
            }

            val shape = RoundedCornerShape(24.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(shape)
                    .background(palette.surface.copy(alpha = 0.92f))
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(
                                palette.border,
                                palette.border.copy(alpha = 0.25f)
                            )
                        ),
                        shape
                    )
                    .padding(horizontal = 17.dp, vertical = 8.dp),
                content = content
            )
        }
    }
}

// ================================================================
// SWITCH ROW (the whole row is tappable)
// ================================================================

@Composable
private fun SettingsSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(it)
                }
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                color = palette.secondaryText,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(Modifier.width(12.dp))

        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.accent,
                checkedBorderColor = palette.accent,
                uncheckedThumbColor = palette.secondaryText,
                uncheckedTrackColor = palette.surfaceElevated,
                uncheckedBorderColor = palette.border
            )
        )
    }
}

// ================================================================
// SLIDER (saves once, when the finger lifts)
// ================================================================

@Composable
private fun SettingsSlider(
    title: String,
    description: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    valueLabel: (Float) -> String,
    onCommit: (Float) -> Unit
) {
    val palette = LocalPalette.current
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val shown = (dragValue ?: value).coerceIn(valueRange)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueLabel(shown),
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = palette.accentLight,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = description,
            color = palette.secondaryText,
            fontSize = 11.sp
        )

        Slider(
            value = shown,
            onValueChange = {
                dragValue = ((it / step).roundToInt() * step).coerceIn(valueRange)
            },
            onValueChangeFinished = {
                dragValue?.let(onCommit)
                dragValue = null
            },
            valueRange = valueRange,
            modifier = Modifier.semantics { contentDescription = title },
            colors = SliderDefaults.colors(
                thumbColor = palette.accentLight,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.border
            )
        )
    }
}

// ================================================================
// SEGMENTED CHOICE WITH SLIDING HIGHLIGHT
// ================================================================

@Composable
private fun SegmentedChoice(
    options: List<String>,
    selected: String,
    onSelected: (String) -> Unit
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val animate = LocalMotion.current > 0.01f
    val selectedIndex = options
        .indexOfFirst { it.equals(selected, ignoreCase = true) }
        .coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .height(46.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(palette.background)
            .padding(4.dp)
    ) {
        val segment = maxWidth / options.size

        val highlight by animateDpAsState(
            targetValue = segment * selectedIndex,
            animationSpec = if (animate) {
                spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
            } else {
                snap()
            },
            label = "segmentHighlight"
        )

        Box(
            modifier = Modifier
                .offset(x = highlight)
                .width(segment)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.accent.copy(alpha = 0.24f))
                .border(1.dp, palette.accent, RoundedCornerShape(12.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
        ) {
            options.forEachIndexed { index, option ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(
                            selected = index == selectedIndex,
                            role = Role.RadioButton,
                            onClick = {
                                haptics.performHapticFeedback(
                                    HapticFeedbackType.TextHandleMove
                                )
                                onSelected(option)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        color = if (index == selectedIndex) {
                            palette.accentLight
                        } else {
                            palette.secondaryText
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ================================================================
// SOUND PROFILES
// ================================================================

@Composable
private fun SoundProfiles(
    selected: SoundProfile?,
    onSelected: (SoundProfile) -> Unit
) {
    val palette = LocalPalette.current

    Column(
        modifier = Modifier.padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Sound profiles",
                modifier = Modifier.weight(1f),
                color = palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            if (selected == null) {
                Text(
                    text = "CUSTOM MIX",
                    color = palette.champagne,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }

        SoundProfile.values().toList().chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEach { profile ->
                    ProfileTile(
                        profile = profile,
                        selected = profile == selected,
                        onClick = { onSelected(profile) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileTile(
    profile: SoundProfile,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interaction)

    val container by animateColorAsState(
        if (selected) palette.accent.copy(alpha = 0.22f) else palette.surfaceElevated,
        label = "profileContainer"
    )

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                stateDescription = if (selected) "Selected" else "Not selected"
            },
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = BorderStroke(
            1.dp,
            if (selected) palette.accent else palette.border
        ),
        interactionSource = interaction
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Text(
                text = profile.label,
                color = if (selected) palette.accentLight else palette.primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = profile.caption,
                color = palette.secondaryText,
                fontSize = 10.sp
            )
        }
    }
}

// ================================================================
// AUDIO STUDIO ENTRY
// ================================================================

@Composable
private fun AudioStudioEntry(onClick: () -> Unit) {
    val palette = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interaction)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(20.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
        interactionSource = interaction
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Static EQ glyph.
            Canvas(modifier = Modifier.size(42.dp)) {
                val levels = floatArrayOf(0.45f, 0.8f, 0.6f, 1f, 0.55f)
                val slot = size.width / levels.size

                levels.forEachIndexed { i, level ->
                    val h = size.height * level * 0.8f
                    drawRoundRect(
                        color = palette.accentLight,
                        topLeft = Offset(i * slot + slot * 0.25f, (size.height - h) / 2),
                        size = Size(slot * 0.5f, h),
                        cornerRadius = CornerRadius(slot * 0.25f)
                    )
                }
            }

            Spacer(Modifier.width(13.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Advanced Audio Studio",
                    color = palette.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "10-band EQ • Bass • Treble • Virtualizer",
                    color = palette.secondaryText,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }

            Text(
                text = "→",
                color = palette.accentLight,
                fontSize = 22.sp
            )
        }
    }
}

// ================================================================
// SMALL PIECES
// ================================================================

@Composable
private fun SettingsText(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 12.dp),
        color = LocalPalette.current.primaryText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = LocalPalette.current.border.copy(alpha = 0.6f),
        thickness = 0.7.dp
    )
}

@Composable
private fun AboutRow(title: String, value: String) {
    val palette = LocalPalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = palette.secondaryText,
            fontSize = 12.sp
        )
        Text(
            text = value,
            color = palette.primaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// ================================================================
// FOOTER
// ================================================================

@Composable
private fun SettingsFooter(onReset: () -> Unit) {
    val palette = LocalPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            onClick = onReset,
            color = palette.danger.copy(alpha = 0.10f),
            shape = CircleShape,
            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.35f))
        ) {
            Text(
                text = "↺   Reset all settings",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                color = palette.danger,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(26.dp))

        Text(
            text = "N E X U S",
            color = palette.champagne,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 5.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "ENGINEERED FOR THE EXPERIENCE",
            color = palette.muted,
            fontSize = 9.sp,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "SONIC NOIR  •  MADE TO LISTEN",
            color = palette.muted,
            fontSize = 9.sp,
            letterSpacing = 1.sp
        )
    }
}

// ================================================================
// RESET DIALOG
// ================================================================

@Composable
private fun ResetDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                text = "Reset settings?",
                color = palette.primaryText,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "All preferences will return to their default values. Your music library and playlists will not be deleted.",
                color = palette.secondaryText
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Reset", color = palette.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.accentLight)
            }
        }
    )
}