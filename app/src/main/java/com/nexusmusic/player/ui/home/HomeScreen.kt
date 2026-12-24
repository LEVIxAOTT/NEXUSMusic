package com.nexusmusic.player.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexusmusic.player.ui.theme.NexusColors

// ============================================================
// NEXUS MUSIC — HOME SCREEN
// Design identity: SONIC NOIR
// ============================================================

private data class MusicMix(
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val variant: Int
)

private data class RecentTrack(
    val title: String,
    val artist: String,
    val duration: String,
    val colors: List<Color>,
    val variant: Int
)

private data class NavigationItem(
    val icon: String,
    val label: String
)

// ============================================================
// SAMPLE CONTENT
// This will eventually come from the real music library.
// ============================================================

private val musicMixes = listOf(
    MusicMix(
        title = "After Hours",
        subtitle = "Late night atmosphere",
        colors = listOf(
            Color(0xFF654B91),
            Color(0xFF211A35)
        ),
        variant = 0
    ),
    MusicMix(
        title = "Deep Focus",
        subtitle = "Stay in your zone",
        colors = listOf(
            Color(0xFF347C78),
            Color(0xFF142B30)
        ),
        variant = 1
    ),
    MusicMix(
        title = "Golden Hour",
        subtitle = "A softer kind of sound",
        colors = listOf(
            Color(0xFFB08350),
            Color(0xFF382439)
        ),
        variant = 2
    ),
    MusicMix(
        title = "Noir Sessions",
        subtitle = "Modern electronic",
        colors = listOf(
            Color(0xFF76528D),
            Color(0xFF20172C)
        ),
        variant = 3
    )
)

private val recentTracks = listOf(
    RecentTrack(
        title = "Midnight Echoes",
        artist = "NEXUS Sessions",
        duration = "3:42",
        colors = listOf(
            Color(0xFF65468A),
            Color(0xFF201A35)
        ),
        variant = 0
    ),
    RecentTrack(
        title = "Slow Motion",
        artist = "Night Collective",
        duration = "4:18",
        colors = listOf(
            Color(0xFF316D70),
            Color(0xFF172A31)
        ),
        variant = 1
    ),
    RecentTrack(
        title = "Beyond the Lights",
        artist = "Atmosphere",
        duration = "3:56",
        colors = listOf(
            Color(0xFF9A6740),
            Color(0xFF39243A)
        ),
        variant = 2
    ),
    RecentTrack(
        title = "Silent Horizon",
        artist = "Noir Collective",
        duration = "4:12",
        colors = listOf(
            Color(0xFF43547D),
            Color(0xFF171D32)
        ),
        variant = 3
    )
)

private val navigationItems = listOf(
    NavigationItem("⌂", "Home"),
    NavigationItem("⌕", "Explore"),
    NavigationItem("▤", "Library"),
    NavigationItem("♡", "Collection")
)

// ============================================================
// HOME SCREEN
// ============================================================

@Composable
fun HomeScreen() {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexusColors.background)
    ) {

        // Top system inset
        Spacer(
            modifier = Modifier.height(
                WindowInsets.statusBars
                    .asPaddingValues()
                    .calculateTopPadding()
            )
        )

        // Ambient background is intentionally subtle.
        // It does not intercept user interaction.
        Box(
            modifier = Modifier.weight(1f)
        ) {

            AmbientBackground()

            Column(
                modifier = Modifier.fillMaxSize()
            ) {

                TopBar()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {

                    HomeIntroduction()

                    Spacer(Modifier.height(30.dp))

                    FeaturedSection()

                    Spacer(Modifier.height(32.dp))

                    QuickPicksSection()

                    Spacer(Modifier.height(32.dp))

                    RecentlyPlayedSection()

                    Spacer(Modifier.height(28.dp))
                }
            }
        }

        // Compact player
        NowPlayingDock()

        // App navigation
        BottomNavigation()

        // Bottom system inset
        Spacer(
            modifier = Modifier.height(
                WindowInsets.navigationBars
                    .asPaddingValues()
                    .calculateBottomPadding()
            )
        )
    }
}

// ============================================================
// AMBIENT BACKGROUND
// ============================================================

@Composable
private fun AmbientBackground() {

    Canvas(
        modifier = Modifier.fillMaxSize()
    ) {

        val center = Offset(
            x = size.width * 0.88f,
            y = size.height * 0.12f
        )

        val radius = size.minDimension * 0.72f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NexusColors.violet.copy(alpha = 0.15f),
                    Color.Transparent
                ),
                center = center,
                radius = radius
            ),
            center = center,
            radius = radius
        )

        drawCircle(
            color = NexusColors.champagne.copy(alpha = 0.025f),
            radius = size.width * 0.38f,
            center = Offset(
                x = size.width * 0.02f,
                y = size.height * 0.52f
            )
        )
    }
}

// ============================================================
// TOP BAR
// ============================================================

@Composable
private fun TopBar() {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 22.dp,
                vertical = 15.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // NEXUS logo
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            NexusColors.violetBright,
                            NexusColors.violetDeep
                        )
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

        Spacer(Modifier.width(12.dp))

        Column {

            Text(
                text = "NEXUS",
                color = NexusColors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.5.sp
            )

            Text(
                text = "M U S I C",
                color = NexusColors.champagne,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp
            )
        }

        Spacer(Modifier.weight(1f))

        // Search
        RoundIconButton(
            icon = "⌕"
        )

        Spacer(Modifier.width(10.dp))

        // Profile
        RoundIconButton(
            icon = "N",
            highlighted = true
        )
    }
}

@Composable
private fun RoundIconButton(
    icon: String,
    highlighted: Boolean = false
) {

    Surface(
        shape = CircleShape,
        color = if (highlighted) {
            NexusColors.violet.copy(alpha = 0.16f)
        } else {
            NexusColors.surfaceRaised
        },
        border = BorderStroke(
            1.dp,
            if (highlighted) {
                NexusColors.violet.copy(alpha = 0.35f)
            } else {
                NexusColors.border
            }
        )
    ) {

        Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center
        ) {

            Text(
                text = icon,
                color = if (highlighted) {
                    NexusColors.violetBright
                } else {
                    NexusColors.textPrimary
                },
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// ============================================================
// HOME INTRODUCTION
// ============================================================

@Composable
private fun HomeIntroduction() {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 22.dp,
                end = 22.dp,
                top = 23.dp
            )
    ) {

        Text(
            text = "YOUR MUSIC, YOUR MOMENT",
            color = NexusColors.champagne,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Find your\nnext feeling.",
            color = NexusColors.textPrimary,
            fontSize = 39.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.5).sp
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "A space for everything you love to hear.",
            color = NexusColors.textSecondary,
            fontSize = 14.sp,
            lineHeight = 21.sp
        )
    }
}

// ============================================================
// FEATURED SECTION
// ============================================================

@Composable
private fun FeaturedSection() {

    Column {

        SectionHeader(
            title = "FEATURED",
            subtitle = "Selected for your listening"
        )

        Spacer(Modifier.height(15.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .height(225.dp)
                .clip(RoundedCornerShape(25.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF373052),
                            Color(0xFF222231),
                            Color(0xFF151620)
                        )
                    )
                )
        ) {

            // Decorative artwork graphics
            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {

                val center = Offset(
                    x = size.width * 0.82f,
                    y = size.height * 0.31f
                )

                drawCircle(
                    color = NexusColors.violet.copy(alpha = 0.18f),
                    radius = size.width * 0.31f,
                    center = center
                )

                drawCircle(
                    color = Color.White.copy(alpha = 0.17f),
                    radius = size.width * 0.25f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                drawCircle(
                    color = NexusColors.champagne.copy(alpha = 0.30f),
                    radius = size.width * 0.18f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = size.width * 0.11f,
                    center = center
                )

                drawLine(
                    color = Color.White.copy(alpha = 0.09f),
                    start = Offset(
                        x = size.width * 0.50f,
                        y = 0f
                    ),
                    end = Offset(
                        x = size.width,
                        y = size.height
                    ),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Bottom gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.54f)
                            )
                        )
                    )
            )

            // Featured information
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(21.dp)
            ) {

                Text(
                    text = "NEXUS  /  SELECTION 01",
                    color = NexusColors.champagne,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                )

                Spacer(Modifier.height(9.dp))

                Text(
                    text = "After Hours",
                    color = Color.White,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = "A different side of the night.",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp
                )
            }

            // Featured badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.18f),
                        CircleShape
                    )
                    .size(42.dp),
                contentAlignment = Alignment.Center
            ) {

                Text(
                    text = "✦",
                    color = NexusColors.champagne,
                    fontSize = 19.sp
                )
            }
        }
    }
}

// ============================================================
// QUICK PICKS
// ============================================================

@Composable
private fun QuickPicksSection() {

    Column {

        SectionHeader(
            title = "MADE FOR YOU",
            subtitle = "Find the right atmosphere"
        )

        Spacer(Modifier.height(16.dp))

        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 22.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            items(
                items = musicMixes,
                key = { it.title }
            ) { mix ->

                MusicMixCard(mix)
            }
        }
    }
}

@Composable
private fun MusicMixCard(
    mix: MusicMix
) {

    Column(
        modifier = Modifier.width(154.dp)
    ) {

        CoverArtwork(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp),
            colors = mix.colors,
            variant = mix.variant
        )

        Spacer(Modifier.height(11.dp))

        Text(
            text = mix.title,
            color = NexusColors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = mix.subtitle,
            color = NexusColors.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================
// RECENTLY PLAYED
// ============================================================

@Composable
private fun RecentlyPlayedSection() {

    Column {

        SectionHeader(
            title = "RECENTLY PLAYED",
            subtitle = "Your listening history"
        )

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            recentTracks.forEach { track ->

                RecentTrackRow(track)
            }
        }
    }
}

@Composable
private fun RecentTrackRow(
    track: RecentTrack
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(NexusColors.surface)
            .border(
                width = 1.dp,
                color = NexusColors.border,
                shape = RoundedCornerShape(17.dp)
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        CoverArtwork(
            modifier = Modifier.size(52.dp),
            colors = track.colors,
            variant = track.variant
        )

        Spacer(Modifier.width(13.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = track.title,
                color = NexusColors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = track.artist,
                color = NexusColors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = track.duration,
            color = NexusColors.textMuted,
            fontSize = 11.sp
        )

        Spacer(Modifier.width(13.dp))

        Text(
            text = "•••",
            color = NexusColors.textSecondary,
            fontSize = 17.sp
        )
    }
}

// ============================================================
// SECTION HEADER
// ============================================================

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String
) {

    Column(
        modifier = Modifier.padding(horizontal = 22.dp)
    ) {

        Text(
            text = title,
            color = NexusColors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = subtitle,
            color = NexusColors.textSecondary,
            fontSize = 11.sp
        )
    }
}

// ============================================================
// ARTWORK COMPONENT
// ============================================================

@Composable
private fun CoverArtwork(
    modifier: Modifier = Modifier,
    colors: List<Color>,
    variant: Int
) {

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(17.dp))
            .background(
                Brush.linearGradient(colors)
            )
    ) {

        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {

            val center = Offset(
                x = size.width * if (variant % 2 == 0) 0.70f else 0.30f,
                y = size.height * 0.35f
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.17f),
                radius = size.minDimension * 0.28f,
                center = center
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.minDimension * 0.39f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            drawCircle(
                color = NexusColors.champagne.copy(alpha = 0.42f),
                radius = size.minDimension * 0.15f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            drawLine(
                color = Color.White.copy(alpha = 0.12f),
                start = Offset(
                    x = 0f,
                    y = size.height * 0.80f
                ),
                end = Offset(
                    x = size.width,
                    y = size.height * 0.20f
                ),
                strokeWidth = 1.dp.toPx()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.16f)
                        )
                    )
                )
        )
    }
}

// ============================================================
// COMPACT NOW PLAYING DOCK
// ============================================================

@Composable
private fun NowPlayingDock() {

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 14.dp,
                vertical = 6.dp
            ),
        shape = RoundedCornerShape(19.dp),
        color = NexusColors.surfaceRaised,
        border = BorderStroke(
            1.dp,
            NexusColors.border
        )
    ) {

        Column {

            Row(
                modifier = Modifier.padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                CoverArtwork(
                    modifier = Modifier.size(44.dp),
                    colors = listOf(
                        Color(0xFF60477B),
                        Color(0xFF211C35)
                    ),
                    variant = 0
                )

                Spacer(Modifier.width(11.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = "Nothing playing",
                        color = NexusColors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(3.dp))

                    Text(
                        text = "Choose music from your library",
                        color = NexusColors.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "♡",
                    color = NexusColors.champagne,
                    fontSize = 23.sp
                )

                Spacer(Modifier.width(20.dp))

                Text(
                    text = "▶",
                    color = NexusColors.textPrimary,
                    fontSize = 17.sp
                )
            }

            // Decorative timeline placeholder.
            // Real playback progress will be connected to Media3.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(NexusColors.surfaceHighlight)
            ) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.02f)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(NexusColors.violet)
                )
            }
        }
    }
}

// ============================================================
// BOTTOM NAVIGATION
// ============================================================

@Composable
private fun BottomNavigation() {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(65.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {

        navigationItems.forEachIndexed { index, item ->

            val selected = index == 0

            NavigationDestination(
                item = item,
                selected = selected
            )
        }
    }
}

@Composable
private fun NavigationDestination(
    item: NavigationItem,
    selected: Boolean
) {

    val color = if (selected) {
        NexusColors.violetBright
    } else {
        NexusColors.textMuted
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            text = item.icon,
            color = color,
            fontSize = 21.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(Modifier.height(3.dp))

        Text(
            text = item.label,
            color = color,
            fontSize = 9.sp,
            fontWeight = if (selected) {
                FontWeight.SemiBold
            } else {
                FontWeight.Normal
            }
        )
    }
}