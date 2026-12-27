package com.nexusmusic.player.feature.settings.audio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// ================================================================
// AUDIO CONFIGURATION
// ================================================================

data class AudioStudioConfig(
    val equalizerEnabled: Boolean = true,
    val bandGainsDb: List<Float> = List(10) { 0f },
    val preampDb: Float = 0f,
    val bassEnhancement: Float = 0f,
    val bassReduction: Float = 0f,
    val treble: Float = 0f,
    val stereoWidth: Float = 50f,
    val virtualizer: Float = 0f,
    val limiterEnabled: Boolean = true,
    val replayGainMode: String = "OFF"
)

private data class AudioPreset(
    val name: String,
    val description: String,
    val gains: List<Float>,
    val bass: Float = 0f,
    val treble: Float = 0f
)

private val audioPresets = listOf(
    AudioPreset(
        "Flat",
        "Original frequency response",
        listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    ),
    AudioPreset(
        "Deep Bass",
        "Powerful low-end extension",
        listOf(7f, 6f, 5f, 3f, 1f, 0f, 0f, 1f, 2f, 2f),
        bass = 65f
    ),
    AudioPreset(
        "Punchy Bass",
        "Tight and energetic bass",
        listOf(5f, 6f, 4f, 1f, 0f, 0f, 1f, 2f, 2f, 1f),
        bass = 40f
    ),
    AudioPreset(
        "Bass Reducer",
        "Controlled low frequencies",
        listOf(-7f, -6f, -5f, -3f, 0f, 1f, 1f, 0f, 0f, 0f)
    ),
    AudioPreset(
        "Vocal",
        "Clear and forward vocals",
        listOf(-2f, -1f, 0f, 2f, 4f, 5f, 4f, 2f, 1f, 0f)
    ),
    AudioPreset(
        "Rock",
        "Energetic and dynamic sound",
        listOf(5f, 4f, 2f, 0f, -2f, -1f, 2f, 4f, 5f, 5f)
    ),
    AudioPreset(
        "Pop",
        "Balanced modern presentation",
        listOf(-1f, 1f, 3f, 4f, 2f, 0f, 1f, 2f, 3f, 3f)
    ),
    AudioPreset(
        "Classical",
        "Natural orchestral detail",
        listOf(4f, 3f, 2f, 1f, -1f, -1f, 0f, 2f, 3f, 4f)
    ),
    AudioPreset(
        "Jazz",
        "Warm instruments and smooth highs",
        listOf(3f, 2f, 1f, 2f, -1f, -1f, 0f, 1f, 2f, 3f)
    ),
    AudioPreset(
        "Electronic",
        "Electronic music emphasis",
        listOf(5f, 4f, 1f, 0f, -2f, 1f, 0f, 2f, 4f, 5f)
    ),
    AudioPreset(
        "Acoustic",
        "Natural strings and detail",
        listOf(2f, 2f, 1f, 0f, 1f, 2f, 3f, 3f, 2f, 1f)
    ),
    AudioPreset(
        "Night",
        "Softer listening balance",
        listOf(3f, 2f, 0f, -1f, 1f, 2f, 1f, 0f, -1f, -2f)
    )
)

// ================================================================
// SONIC NOIR DESIGN SYSTEM
// ================================================================

private object AudioPalette {
    val Background = Color(0xFF09090F)
    val Surface = Color(0xFF14141D)
    val SurfaceRaised = Color(0xFF1C1A28)
    val SurfaceHighlight = Color(0xFF242033)

    val Violet = Color(0xFF9875FF)
    val VioletLight = Color(0xFFC5B2FF)
    val VioletDark = Color(0xFF59418F)

    val Champagne = Color(0xFFE8D3A8)

    val Text = Color(0xFFF5F1FA)
    val Secondary = Color(0xFFA09BAD)
    val Muted = Color(0xFF686475)

    val Border = Color(0xFF302C40)
    val Green = Color(0xFF85D6B0)
    val Red = Color(0xFFFF7884)
}

// ================================================================
// MAIN SCREEN
// ================================================================

@Composable
fun AudioStudioScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onConfigChanged: (AudioStudioConfig) -> Unit = {}
) {
    var config by remember {
        mutableStateOf(AudioStudioConfig())
    }

    var selectedPreset by remember {
        mutableStateOf("Flat")
    }

    var showResetDialog by remember {
        mutableStateOf(false)
    }

    fun updateConfig(newConfig: AudioStudioConfig) {
        config = newConfig
        selectedPreset = "Custom"
        onConfigChanged(newConfig)
    }

    fun applyPreset(preset: AudioPreset) {
        val updated = config.copy(
            bandGainsDb = preset.gains,
            bassEnhancement = preset.bass,
            bassReduction = 0f,
            treble = preset.treble
        )

        config = updated
        selectedPreset = preset.name
        onConfigChanged(updated)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF171326),
                        AudioPalette.Background,
                        Color(0xFF09090F)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 19.dp)
                .padding(top = 24.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(23.dp)
        ) {

            // HEADER

            AudioHeader(onBack)

            // HERO STATUS

            AudioHeroCard(
                enabled = config.equalizerEnabled,
                selectedPreset = selectedPreset,
                onToggle = {
                    updateConfig(
                        config.copy(equalizerEnabled = it)
                    )
                }
            )

            // PRESETS

            AudioSectionHeader(
                title = "SOUND PROFILES",
                subtitle = "Choose your listening signature"
            )

            PresetGrid(
                selected = selectedPreset,
                onSelect = { preset ->
                    applyPreset(preset)
                }
            )

            // EQUALIZER

            AudioSectionHeader(
                title = "GRAPHIC EQUALIZER",
                subtitle = "10 precision frequency bands"
            )

            EqualizerPanel(
                enabled = config.equalizerEnabled,
                gains = config.bandGainsDb,
                onGainChanged = { index, gain ->
                    val updated = config.bandGainsDb.toMutableList()
                    updated[index] = gain

                    updateConfig(
                        config.copy(bandGainsDb = updated)
                    )
                },
                onReset = {
                    updateConfig(
                        config.copy(
                            bandGainsDb = List(10) { 0f }
                        )
                    )
                }
            )

            // BASS CONTROL

            AudioSectionHeader(
                title = "LOW FREQUENCY CONTROL",
                subtitle = "Shape the weight and impact of your sound"
            )

            AudioPanel {
                AudioValueSlider(
                    title = "Bass enhancement",
                    description = "Add weight and depth to low frequencies.",
                    value = config.bassEnhancement,
                    valueLabel = "${config.bassEnhancement.roundToInt()}%",
                    enabled = config.equalizerEnabled,
                    onValueChange = {
                        updateConfig(
                            config.copy(
                                bassEnhancement = it,
                                bassReduction = if (it > 0f) 0f
                                else config.bassReduction
                            )
                        )
                    }
                )

                AudioDivider()

                AudioValueSlider(
                    title = "Bass reduction",
                    description = "Reduce excessive low-end energy.",
                    value = config.bassReduction,
                    valueLabel = "${config.bassReduction.roundToInt()}%",
                    enabled = config.equalizerEnabled,
                    onValueChange = {
                        updateConfig(
                            config.copy(
                                bassReduction = it,
                                bassEnhancement = if (it > 0f) 0f
                                else config.bassEnhancement
                            )
                        )
                    }
                )
            }

            // TREBLE

            AudioSectionHeader(
                title = "HIGH FREQUENCY CONTROL",
                subtitle = "Adjust clarity, presence and brightness"
            )

            AudioPanel {
                AudioValueSlider(
                    title = "Treble",
                    description = "Positive values brighten the sound; negative values soften it.",
                    value = config.treble,
                    valueLabel = "${config.treble.roundToInt()}%",
                    valueRange = -100f..100f,
                    enabled = config.equalizerEnabled,
                    onValueChange = {
                        updateConfig(config.copy(treble = it))
                    }
                )
            }

            // SPATIAL AUDIO

            AudioSectionHeader(
                title = "SPATIAL EXPERIENCE",
                subtitle = "Control stereo presentation"
            )

            AudioPanel {
                AudioValueSlider(
                    title = "Stereo width",
                    description = "Adjust the perceived stereo width.",
                    value = config.stereoWidth,
                    valueLabel = "${config.stereoWidth.roundToInt()}%",
                    enabled = config.equalizerEnabled,
                    onValueChange = {
                        updateConfig(config.copy(stereoWidth = it))
                    }
                )

                AudioDivider()

                AudioValueSlider(
                    title = "Virtualizer",
                    description = "Adjust the intensity of spatial enhancement.",
                    value = config.virtualizer,
                    valueLabel = "${config.virtualizer.roundToInt()}%",
                    enabled = config.equalizerEnabled,
                    onValueChange = {
                        updateConfig(config.copy(virtualizer = it))
                    }
                )
            }

            // ADVANCED PROCESSING

            AudioSectionHeader(
                title = "ADVANCED PROCESSING",
                subtitle = "Fine-tune the output signal"
            )

            AudioPanel {
                AudioValueSlider(
                    title = "Preamp",
                    description = "Adjust overall equalizer input gain.",
                    value = config.preampDb,
                    valueLabel = "${"%.1f".format(config.preampDb)} dB",
                    valueRange = -12f..12f,
                    enabled = config.equalizerEnabled,
                    onValueChange = {
                        updateConfig(config.copy(preampDb = it))
                    }
                )

                AudioDivider()

                AudioSwitchRow(
                    title = "Clipping protection",
                    description = "Request output limiting to reduce digital clipping.",
                    checked = config.limiterEnabled,
                    onCheckedChange = {
                        updateConfig(config.copy(limiterEnabled = it))
                    }
                )

                AudioDivider()

                Column(
                    modifier = Modifier.padding(vertical = 13.dp)
                ) {
                    Text(
                        "ReplayGain",
                        color = AudioPalette.Text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        "Choose your preferred loudness normalization mode.",
                        color = AudioPalette.Secondary,
                        fontSize = 11.sp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("OFF", "TRACK", "ALBUM").forEach { mode ->
                            FilterChip(
                                selected = config.replayGainMode == mode,
                                onClick = {
                                    updateConfig(
                                        config.copy(replayGainMode = mode)
                                    )
                                },
                                label = {
                                    Text(mode, fontSize = 10.sp)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor =
                                        AudioPalette.Violet.copy(alpha = 0.22f),
                                    selectedLabelColor =
                                        AudioPalette.VioletLight,
                                    labelColor = AudioPalette.Secondary
                                )
                            )
                        }
                    }
                }
            }

            // RESET

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        showResetDialog = true
                    },
                color = AudioPalette.Surface,
                shape = RoundedCornerShape(17.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    AudioPalette.Border
                )
            ) {
                Row(
                    modifier = Modifier.padding(17.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "↺",
                        color = AudioPalette.Red,
                        fontSize = 19.sp
                    )

                    Spacer(Modifier.width(9.dp))

                    Text(
                        "RESET AUDIO PROFILE",
                        color = AudioPalette.Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                }
            }

            // FOOTER

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "N E X U S",
                    color = AudioPalette.Champagne,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 5.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "AUDIO ENGINE  •  SONIC NOIR",
                    color = AudioPalette.Muted,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = {
                showResetDialog = false
            },
            containerColor = AudioPalette.SurfaceRaised,
            title = {
                Text(
                    "Reset audio profile?",
                    color = AudioPalette.Text,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "All equalizer bands and audio adjustments will return to their default values.",
                    color = AudioPalette.Secondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val defaults = AudioStudioConfig()
                        config = defaults
                        selectedPreset = "Flat"
                        onConfigChanged(defaults)
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = AudioPalette.Red)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                    }
                ) {
                    Text("Cancel", color = AudioPalette.VioletLight)
                }
            }
        )
    }
}

// ================================================================
// HEADER
// ================================================================

@Composable
private fun AudioHeader(
    onBack: () -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(43.dp)
                    .clickable(onClick = onBack),
                shape = RoundedCornerShape(14.dp),
                color = AudioPalette.SurfaceRaised
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "‹",
                        color = AudioPalette.Text,
                        fontSize = 29.sp
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column {
                Text(
                    "NEXUS AUDIO",
                    color = AudioPalette.VioletLight,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )

                Text(
                    "Audio Studio",
                    color = AudioPalette.Text,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "Shape every frequency. Define your sound.",
            color = AudioPalette.Secondary,
            fontSize = 13.sp
        )
    }
}

// ================================================================
// HERO
// ================================================================

@Composable
private fun AudioHeroCard(
    enabled: Boolean,
    selectedPreset: String,
    onToggle: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(25.dp),
        colors = CardDefaults.cardColors(
            containerColor = AudioPalette.Surface
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF30234C),
                            Color(0xFF1B1829),
                            Color(0xFF17151F)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "AUDIO PROCESSING",
                            color = AudioPalette.VioletLight,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )

                        Spacer(Modifier.height(8.dp))

                        AnimatedContent(
                            targetState = if (enabled) "ENABLED" else "DISABLED",
                            label = "audio-status"
                        ) { status ->
                            Text(
                                status,
                                color = if (enabled) AudioPalette.Green
                                else AudioPalette.Red,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Text(
                            "Profile: $selectedPreset",
                            color = AudioPalette.Secondary,
                            fontSize = 11.sp
                        )
                    }

                    Surface(
                        modifier = Modifier.size(62.dp),
                        shape = CircleShape,
                        color = AudioPalette.Violet.copy(alpha = 0.16f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "♫",
                                color = AudioPalette.VioletLight,
                                fontSize = 31.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.09f)
                )

                Spacer(Modifier.height(13.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "Master equalizer",
                            color = AudioPalette.Text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            "Enable or bypass equalizer adjustments",
                            color = AudioPalette.Secondary,
                            fontSize = 10.sp
                        )
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AudioPalette.Violet,
                            uncheckedThumbColor = AudioPalette.Secondary,
                            uncheckedTrackColor = AudioPalette.SurfaceHighlight
                        )
                    )
                }
            }
        }
    }
}

// ================================================================
// PRESET GRID
// ================================================================

@Composable
private fun PresetGrid(
    selected: String,
    onSelect: (AudioPreset) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        audioPresets.chunked(3).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowPresets.forEach { preset ->
                    val active = selected == preset.name

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 91.dp)
                            .clickable {
                                onSelect(preset)
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) {
                            AudioPalette.Violet.copy(alpha = 0.17f)
                        } else {
                            AudioPalette.Surface
                        },
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (active) AudioPalette.Violet
                            else AudioPalette.Border
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(11.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                if (active) "✦" else "◈",
                                color = if (active) AudioPalette.Champagne
                                else AudioPalette.Violet,
                                fontSize = 15.sp
                            )

                            Spacer(Modifier.height(6.dp))

                            Text(
                                preset.name,
                                color = AudioPalette.Text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(3.dp))

                            Text(
                                preset.description,
                                color = AudioPalette.Secondary,
                                fontSize = 8.sp,
                                lineHeight = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                repeat(3 - rowPresets.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

// ================================================================
// EQUALIZER PANEL
// ================================================================

private val frequencies = listOf(
    "31",
    "62",
    "125",
    "250",
    "500",
    "1K",
    "2K",
    "4K",
    "8K",
    "16K"
)

@Composable
private fun EqualizerPanel(
    enabled: Boolean,
    gains: List<Float>,
    onGainChanged: (Int, Float) -> Unit,
    onReset: () -> Unit
) {
    AudioPanel {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "10-BAND GRAPHIC EQ",
                    color = AudioPalette.Text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )

                Text(
                    "Gain range: −12 dB to +12 dB",
                    color = AudioPalette.Secondary,
                    fontSize = 10.sp
                )
            }

            Text(
                "RESET",
                modifier = Modifier.clickable(onClick = onReset),
                color = AudioPalette.VioletLight,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            frequencies.forEachIndexed { index, frequency ->
                BandFader(
                    frequency = frequency,
                    gain = gains.getOrElse(index) { 0f },
                    enabled = enabled,
                    onGainChanged = {
                        onGainChanged(index, it)
                    }
                )
            }
        }

        HorizontalDivider(
            color = AudioPalette.Border
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "−12 dB",
                color = AudioPalette.Secondary,
                fontSize = 9.sp
            )

            Text(
                "0 dB",
                color = AudioPalette.VioletLight,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "+12 dB",
                color = AudioPalette.Secondary,
                fontSize = 9.sp
            )
        }
    }
}

// ================================================================
// CUSTOM VERTICAL EQ FADER
// ================================================================

@Composable
private fun BandFader(
    frequency: String,
    gain: Float,
    enabled: Boolean,
    onGainChanged: (Float) -> Unit
) {
    val animatedGain by animateFloatAsState(
        targetValue = gain,
        animationSpec = tween(
            durationMillis = 170,
            easing = FastOutSlowInEasing
        ),
        label = "eq-band"
    )

    Column(
        modifier = Modifier
            .width(43.dp)
            .semantics {
                contentDescription =
                    "$frequency hertz band, ${gain.roundToInt()} decibels"
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "${gain.roundToInt()}",
            color = if (enabled) AudioPalette.VioletLight
            else AudioPalette.Muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .width(35.dp)
                .height(154.dp)
                .pointerInput(enabled) {
                    if (enabled) {
                        detectTapGestures { offset ->
                            val normalized =
                                (1f - offset.y / size.height)
                                    .coerceIn(0f, 1f)

                            onGainChanged(
                                normalized * 24f - 12f
                            )
                        }
                    }
                }
                .pointerInput(enabled) {
                    if (enabled) {
                        detectDragGestures { change, _ ->
                            change.consume()

                            val normalized =
                                (1f - change.position.y / size.height)
                                    .coerceIn(0f, 1f)

                            onGainChanged(
                                normalized * 24f - 12f
                            )
                        }
                    }
                }
        ) {
            val centerX = size.width / 2f
            val top = 5.dp.toPx()
            val bottom = size.height - 5.dp.toPx()
            val middle = (top + bottom) / 2f

            val normalized = (animatedGain + 12f) / 24f
            val thumbY = bottom - normalized * (bottom - top)

            drawLine(
                color = AudioPalette.Border,
                start = Offset(centerX, top),
                end = Offset(centerX, bottom),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawLine(
                color = if (enabled) AudioPalette.Violet
                else AudioPalette.Muted,
                start = Offset(centerX, middle),
                end = Offset(centerX, thumbY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawCircle(
                color = if (enabled) AudioPalette.Champagne
                else AudioPalette.Muted,
                radius = 7.dp.toPx(),
                center = Offset(centerX, thumbY)
            )

            drawCircle(
                color = AudioPalette.Violet,
                radius = 3.dp.toPx(),
                center = Offset(centerX, thumbY)
            )

            drawCircle(
                color = AudioPalette.Secondary.copy(alpha = 0.65f),
                radius = 2.dp.toPx(),
                center = Offset(centerX, middle)
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            frequency,
            color = AudioPalette.Secondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// ================================================================
// SECTION HEADER
// ================================================================

@Composable
private fun AudioSectionHeader(
    title: String,
    subtitle: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            title,
            color = AudioPalette.Champagne,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Text(
            subtitle,
            color = AudioPalette.Secondary,
            fontSize = 11.sp
        )
    }
}

// ================================================================
// PREMIUM PANEL
// ================================================================

@Composable
private fun AudioPanel(
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(21.dp),
        colors = CardDefaults.cardColors(
            containerColor = AudioPalette.Surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            content()
        }
    }
}

// ================================================================
// VALUE SLIDER
// ================================================================

@Composable
private fun AudioValueSlider(
    title: String,
    description: String,
    value: Float,
    valueLabel: String,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = if (enabled) AudioPalette.Text
                else AudioPalette.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = AudioPalette.Violet.copy(alpha = 0.13f)
            ) {
                Text(
                    valueLabel,
                    modifier = Modifier.padding(
                        horizontal = 9.dp,
                        vertical = 5.dp
                    ),
                    color = AudioPalette.VioletLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(5.dp))

        Text(
            description,
            color = AudioPalette.Secondary,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )

        Slider(
            value = value.coerceIn(valueRange),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = AudioPalette.VioletLight,
                activeTrackColor = AudioPalette.Violet,
                inactiveTrackColor = AudioPalette.Border,
                disabledThumbColor = AudioPalette.Muted,
                disabledActiveTrackColor = AudioPalette.Muted
            )
        )
    }
}

// ================================================================
// SWITCH ROW
// ================================================================

@Composable
private fun AudioSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                title,
                color = AudioPalette.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                description,
                color = AudioPalette.Secondary,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(Modifier.width(12.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AudioPalette.Violet,
                uncheckedThumbColor = AudioPalette.Secondary,
                uncheckedTrackColor = AudioPalette.SurfaceHighlight
            )
        )
    }
}

// ================================================================
// DIVIDER
// ================================================================

@Composable
private fun AudioDivider() {
    HorizontalDivider(
        color = AudioPalette.Border.copy(alpha = 0.75f),
        thickness = 0.7.dp
    )
}