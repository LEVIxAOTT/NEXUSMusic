package com.nexusmusic.player.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.data.media.MediaStoreMusicRepository
import com.nexusmusic.player.data.media.artwork.EmbeddedArtworkRepository
import com.nexusmusic.player.feature.library.components.TrackArtwork
import com.nexusmusic.player.feature.library.permission.AudioPermissionHandler
import com.nexusmusic.player.feature.library.permission.rememberAudioPermissionRequester
import com.nexusmusic.player.feature.playback.LocalPlaybackViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.math.abs

private val placeholders = setOf("", "<unknown>", "unknown", "unknown artist", "unknown album")
private fun String.isKnown() = trim().lowercase() !in placeholders
private fun String.orLabel(fallback: String) = if (isKnown()) trim() else fallback

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(showBottomNavigation: Boolean = true) {
    val context = LocalContext.current
    val player = LocalPlaybackViewModel.current
    val state by player.uiState.collectAsState()
    val repository = remember(context) { MediaStoreMusicRepository(context.contentResolver) }
    val art = remember(context) { EmbeddedArtworkRepository(context.applicationContext) }
    val permission = remember(context) { AudioPermissionHandler(context) }
    val scope = rememberCoroutineScope()

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var allowed by remember { mutableStateOf(permission.hasAudioPermission()) }
    var loading by remember { mutableStateOf(allowed) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var peek by remember { mutableStateOf<Track?>(null) }
    var immersive by rememberSaveable { mutableStateOf(false) }
    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }

    suspend fun load() {
        loading = true
        error = null
        try {
            tracks = withContext(Dispatchers.IO) { repository.getTracks().distinctBy { it.id } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.localizedMessage ?: "Could not read your music."
        } finally {
            loading = false
        }
    }

    val ask = rememberAudioPermissionRequester { allowed = it }
    rememberResumed {
        allowed = permission.hasAudioPermission()
        hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    }
    LaunchedEffect(allowed) {
        if (allowed) load() else {
            tracks = emptyList()
            loading = false
        }
    }
    val refresh: () -> Unit = {
        if (!allowed) ask() else if (!loading) scope.launch { load() }
    }

    // Rescans by itself when songs are added or removed.
    OnAudioLibraryChanged(enabled = allowed, onChanged = refresh)

    // Statistics and previews are computed from the whole library.
    val artists = remember(tracks) {
        tracks.filter { it.artist.isKnown() }
            .groupBy { it.artist.trim().lowercase() }
            .values.sortedByDescending { it.size }
    }
    val albums = remember(tracks) {
        tracks.filter { it.album.isKnown() }.groupBy { it.albumId }.values.toList()
    }

    val matches = remember(tracks, query, sort) {
        val found = tracks.filter {
            it.title.contains(query.trim(), ignoreCase = true) || it.artist.contains(query.trim(), ignoreCase = true)
        }
        when (sort) {
            1 -> found.sortedBy { it.title.lowercase() }
            2 -> found.sortedBy { it.artist.lowercase() }
            3 -> found.sortedBy { it.durationMs }
            else -> found
        }
    }
    val queueIndex = state.currentQueueIndex
    val from = (queueIndex + 1).coerceIn(0, state.queue.size)
    val upNext = state.queue.drop(from).take(5)
    val list = rememberLazyListState()
    val pager = rememberPagerState(pageCount = { tracks.size })

    // Keep Cover Flow centered on the current song.
    LaunchedEffect(state.currentTrack?.id, tracks) {
        val page = tracks.indexOfFirst { it.id == state.currentTrack?.id }
        if (page >= 0 && page != pager.currentPage) {
            if (abs(page - pager.currentPage) <= 4) pager.animateScrollToPage(page)
            else pager.scrollToPage(page)
        }
    }

    Box(Modifier.fillMaxSize().background(Noir.Night)) {
        AmbientArtwork(state.currentTrack, art)

        LazyColumn(state = list, contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)) {
            item(key = "header") {
                Reveal {
                    Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label("NEXUS", Noir.Peach, 13)
                            Text(
                                when (hour) {
                                    in 5..11 -> "Good morning"
                                    in 12..16 -> "Good afternoon"
                                    else -> "Good evening"
                                },
                                color = Noir.Ivory, fontSize = 29.sp, fontWeight = FontWeight.Bold
                            )
                        }
                        RefreshButton(loading, refresh)
                    }
                }
            }

            item(key = "stats") {
                AnimatedVisibility(visible = tracks.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 14.dp)) {
                        listOf("Songs" to tracks.size, "Artists" to artists.size, "Albums" to albums.size)
                            .forEach { (name, count) ->
                                Column(Modifier.weight(1f)) {
                                    RollingNumber(count)
                                    Label(name, Noir.Grey, 12)
                                }
                            }
                    }
                }
            }

            item(key = "hero") {
                Reveal(1) {
                    Box(Modifier.heroParallax(list, heroIndex = 2).padding(22.dp)) {
                        val current = state.currentTrack
                        if (current != null) {
                            HeroStage(
                                track = current,
                                art = art,
                                playing = state.isPlaying,
                                canPrevious = queueIndex - 1 in state.queue.indices,
                                onPrevious = { player.playQueueItem(queueIndex - 1) },
                                onNext = { player.next() },
                                onOpen = { immersive = true },
                                overlay = { shown ->
                                    Column(Modifier.align(Alignment.BottomStart).padding(start = 22.dp, bottom = 26.dp, end = 104.dp)) {
                                        Label(
                                            if (state.isBuffering) "Buffering" else if (state.isPlaying) "Now playing" else "Paused",
                                            Noir.Peach, 12
                                        )
                                        Label(shown.title.orLabel("Unknown track"), Noir.Ivory, 25)
                                        Label(shown.artist.orLabel("Unknown artist"), Noir.Grey, 14)
                                    }
                                },
                                controls = {
                                    PlayPauseButton(
                                        state.isPlaying, state.isBuffering,
                                        Modifier.align(Alignment.BottomEnd).padding(20.dp)
                                    ) { player.togglePlayback() }
                                }
                            )
                        } else {
                            Notice(
                                title = when {
                                    loading -> "Finding your music"
                                    !allowed -> "Let your music in"
                                    tracks.isEmpty() -> "No songs found"
                                    else -> "Ready when you are"
                                },
                                message = when {
                                    loading -> "Reading the audio on this device."
                                    !allowed -> "Allow audio access to see your songs. If no prompt appears, enable it in Settings."
                                    tracks.isEmpty() -> "Add audio files to this device, then scan again."
                                    else -> "${tracks.size} songs are ready to play."
                                },
                                action = if (loading) null else if (!allowed) "Allow access" else if (tracks.isEmpty()) "Scan again" else "Start listening",
                                onClick = {
                                    if (allowed && tracks.isNotEmpty()) player.playQueue(tracks, 0) else refresh()
                                }
                            )
                        }
                    }
                }
            }

            if (state.currentTrack != null) item(key = "wave") { WaveVisualizer(state.isPlaying) }

            if (loading && tracks.isEmpty()) item(key = "loading") { SkeletonRows() }

            error?.let { message ->
                item(key = "error") {
                    Box(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
                        Notice("Library not updated", message, "Try again", refresh)
                    }
                }
            }

            if (tracks.isNotEmpty()) {
                item(key = "actions") {
                    Reveal(2) {
                        Row(Modifier.padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Pill("Play all", filled = true, Modifier.weight(1f)) { player.playQueue(tracks, 0) }
                            Pill("Play shuffled", filled = false, Modifier.weight(1f)) { player.playQueue(tracks.shuffled(), 0) }
                        }
                    }
                }

                item(key = "covers") {
                    Reveal(3) {
                        CoverFlow(tracks, art, pager) { player.playQueue(tracks, it) }
                    }
                }

                if (artists.isNotEmpty()) item(key = "artists") {
                    Reveal {
                        Column {
                            Heading("Your artists")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 22.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(artists.take(12), key = { it.first().id }) { songs ->
                                    Column(
                                        Modifier.width(86.dp).press { player.playQueue(songs, 0) },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(Modifier.border(2.dp, Noir.Glow, CircleShape).padding(5.dp)) {
                                            Art(songs.first(), art, Modifier.size(76.dp).clip(CircleShape), 38.dp)
                                        }
                                        Label(songs.first().artist.trim(), Noir.Ivory, 12, Modifier.padding(top = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (albums.isNotEmpty()) item(key = "albums") {
                    Reveal {
                        Column {
                            Heading("Albums")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 22.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(albums.take(12), key = { it.first().id }) { songs ->
                                    val names = songs.map { it.artist.orLabel("Unknown artist") }.distinct()
                                    Column(Modifier.width(148.dp).press { player.playQueue(songs, 0) }) {
                                        Art(songs.first(), art, Modifier.size(148.dp), 22.dp)
                                        Label(songs.first().album.trim(), Noir.Ivory, 15, Modifier.padding(top = 10.dp))
                                        Label(names.singleOrNull() ?: "Various artists", Noir.Grey, 12)
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "songs-heading") {
                    Heading(
                        "Songs",
                        if (matches.size <= 6 || query.isNotBlank()) null else if (showAll) "Show less" else "Show all"
                    ) { showAll = !showAll }
                }
                item(key = "song-tools") {
                    Column {
                        SearchField(query) { query = it }
                        SortBar(sort) { sort = it }
                        if (matches.isEmpty()) Label("No songs match your search", Noir.Grey, 14, Modifier.padding(22.dp))
                    }
                }
                itemsIndexed(if (showAll || query.isNotBlank()) matches else matches.take(6), key = { _, t -> "song-${t.id}" }) { i, track ->
                    Reveal(if (i < 6) i else 0) {
                        SongRow(track, art, state.currentTrack?.id == track.id, state.isPlaying, null, onHold = { peek = track }) {
                            player.playQueue(matches, i)
                        }
                    }
                }
            }

            if (upNext.isNotEmpty()) {
                item(key = "next-heading") { Heading("Up next") }
                itemsIndexed(upNext, key = { i, t -> "next-${from + i}-${t.id}" }) { i, track ->
                    SongRow(track, art, current = false, playing = false, from + i + 1, onHold = { peek = track }) {
                        player.playQueueItem(from + i)
                    }
                }
            }
        }

        val pastHero by remember { derivedStateOf { list.firstVisibleItemIndex > 2 } }
        FloatingNowPlaying(
            visible = pastHero, track = state.currentTrack, art = art, playing = state.isPlaying,
            modifier = Modifier.align(Alignment.TopCenter),
            onToggle = { player.togglePlayback() },
            onOpen = { immersive = true }
        )
        ImmersivePlayer(
            visible = immersive, track = state.currentTrack, art = art,
            playing = state.isPlaying, buffering = state.isBuffering,
            canPrevious = queueIndex - 1 in state.queue.indices,
            onPrevious = { player.playQueueItem(queueIndex - 1) },
            onToggle = { player.togglePlayback() },
            onNext = { player.next() },
            onClose = { immersive = false }
        )
        QuickLook(peek, art, onDismiss = { peek = null }) { chosen ->
            val index = tracks.indexOfFirst { it.id == chosen.id }
            if (index >= 0) player.playQueue(tracks, index)
        }
    }
}

@Composable
private fun CoverFlow(tracks: List<Track>, art: EmbeddedArtworkRepository, pager: PagerState, onPlay: (Int) -> Unit) {
    Column {
        Heading("Cover flow")
        BoxWithConstraints {
            val side = ((maxWidth - 210.dp) / 2).coerceAtLeast(0.dp)
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = side),
                key = { tracks.getOrNull(it)?.id ?: it }
            ) { page ->
                val track = tracks.getOrNull(page) ?: return@HorizontalPager
                Column(
                    Modifier.coverFlow(pager, page).press { onPlay(page) }.padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Art(
                        track, art,
                        Modifier.fillMaxWidth().aspectRatio(1f).shadow(16.dp, RoundedCornerShape(24.dp)),
                        24.dp, 512
                    )
                    Label(track.title.orLabel("Unknown track"), Noir.Ivory, 15, Modifier.padding(top = 12.dp))
                    Label(track.artist.orLabel("Unknown artist"), Noir.Grey, 12)
                }
            }
        }
        PageIndicator(pager)
    }
}

@Composable
private fun Art(track: Track, art: EmbeddedArtworkRepository, modifier: Modifier, corner: Dp, pixels: Int = 256) {
    TrackArtwork(
        track = track, repository = art, modifier = modifier,
        contentDescription = "Artwork for ${track.title}", cornerRadius = corner,
        maxDimensionPx = pixels, animatedFallback = false
    )
}

@Composable
private fun SongRow(
    track: Track, art: EmbeddedArtworkRepository, current: Boolean,
    playing: Boolean, position: Int?, onHold: () -> Unit = {}, onClick: () -> Unit
) {
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().tapAndHold(onClick, onHold)
            .selectionGlow(current).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (position != null) Text("$position", color = Noir.Grey, fontSize = 12.sp, modifier = Modifier.width(32.dp))
        Art(track, art, Modifier.size(54.dp), 15.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Label(track.title.orLabel("Unknown track"), if (current) Noir.Peach else Noir.Ivory, 15)
            Label(track.artist.orLabel("Unknown artist"), Noir.Grey, 12)
        }
        if (current) PlayingBars(playing) else {
            val seconds = track.durationMs.coerceAtLeast(0L) / 1000
            Text("%d:%02d".format(seconds / 60, seconds % 60), color = Noir.Grey, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Notice(title: String, message: String, action: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Noir.Card).padding(26.dp)) {
        Text(title, color = Noir.Ivory, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(message, color = Noir.Grey, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
        if (action != null) Pill(action, filled = true, Modifier.fillMaxWidth(), onClick)
    }
}

@Composable
private fun Pill(label: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.press(onClick).clip(CircleShape)
            .background(if (filled) Noir.Glow else SolidColor(Noir.Card)).padding(vertical = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (filled) Noir.Night else Noir.Ivory, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Heading(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 34.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Noir.Ivory, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null) Text(action, color = Noir.Peach, fontSize = 13.sp, modifier = Modifier.press(onAction).padding(8.dp))
    }
}

@Composable
private fun Label(text: String, color: Color, size: Int, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier, color = color, fontSize = size.sp,
        fontWeight = if (size >= 15) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun OnAudioLibraryChanged(enabled: Boolean, onChanged: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val callback by rememberUpdatedState(onChanged)
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(resolver, enabled) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                version++
            }
        }
        if (enabled) {
            resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        }
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    // Waits for a burst of changes to finish before scanning once.
    LaunchedEffect(version) {
        if (version > 0) {
            delay(1200.milliseconds)
            callback()
        }
    }
}