@file:Suppress("DEPRECATION") // LocalLifecycleOwner: avoids adding a dependency

package com.nexusmusic.player.feature.library.screen

import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nexusmusic.player.core.model.Track
import com.nexusmusic.player.data.media.MediaStoreMusicRepository
import com.nexusmusic.player.data.media.artwork.EmbeddedArtworkRepository
import com.nexusmusic.player.feature.library.components.TrackArtwork
import com.nexusmusic.player.feature.library.permission.AudioPermissionHandler
import com.nexusmusic.player.feature.library.permission.rememberAudioPermissionRequester
import com.nexusmusic.player.feature.playback.LocalPlaybackViewModel
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Keeps the last scan so returning to this tab shows songs immediately
private var cachedTracks: List<Track> = emptyList()

private enum class SortBy(val label: String) { TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), LONGEST("Longest") }

private data class Group(val key: String, val title: String, val subtitle: String, val songs: List<Track>)

private fun albumGroups(tracks: List<Track>) = tracks.groupBy { it.albumId }.map { (id, songs) ->
    val artists = songs.map { it.artist }.distinct()
    Group("album:$id", songs.first().album.ifBlank { "Unknown album" }, artists.singleOrNull() ?: "Various artists", songs)
}.sortedBy { it.title.lowercase() }

private fun artistGroups(tracks: List<Track>) = tracks.groupBy { it.artist.trim().lowercase() }.map { (name, songs) ->
    Group("artist:$name", songs.first().artist.ifBlank { "Unknown artist" }, "${songs.size} songs", songs)
}.sortedBy { it.title.lowercase() }

private fun SortBy.field(track: Track) = when (this) {
    SortBy.ARTIST -> track.artist
    SortBy.ALBUM -> track.album
    else -> track.title
}

private fun initial(text: String): Char = text.trim().firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'

@Composable
fun LibraryScreen(
    onTrackSelected: (List<Track>, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val repository = remember(context) { MediaStoreMusicRepository(context.contentResolver) }
    val artwork = remember(context) { EmbeddedArtworkRepository(context.applicationContext) }
    val permissions = remember(context) { AudioPermissionHandler(context) }
    val playback by LocalPlaybackViewModel.current.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var tracks by remember { mutableStateOf(cachedTracks) }
    var allowed by remember { mutableStateOf(permissions.hasAudioPermission()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SortBy.TITLE) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    var changes by remember { mutableIntStateOf(0) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            tracks = withContext(Dispatchers.IO) { repository.getTracks().distinctBy { it.id } }
            cachedTracks = tracks
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.localizedMessage ?: "Couldn’t scan your music."
        } finally {
            loading = false
        }
    }

    val requestPermission = rememberAudioPermissionRequester { granted ->
        allowed = granted
        denied = !granted
    }

    // Notices permission changes, and songs added or removed while you browse.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allowed = permissions.hasAudioPermission()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                changes++
            }
        }
        context.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    LaunchedEffect(allowed, changes) {
        if (allowed) {
            if (changes > 0) delay(1200.milliseconds)
            refresh()
        }
    }

    val visible = remember(tracks, query, sort) {
        val q = query.trim()
        val found = tracks.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
        }
        if (sort == SortBy.LONGEST) found.sortedByDescending { it.durationMs }
        else found.sortedBy { sort.field(it).trim().lowercase() }
    }
    val albums = remember(visible) { albumGroups(visible) }
    val artists = remember(visible) { artistGroups(visible) }
    val opened = remember(tracks, openKey) {
        openKey?.let { key -> (albumGroups(tracks) + artistGroups(tracks)).firstOrNull { it.key == key } }
    }
    var lastOpened by remember { mutableStateOf<Group?>(null) }
    if (opened != null) lastOpened = opened

    val play: (List<Track>, Int) -> Unit = { list, index ->
        focus.clearFocus()
        onTrackSelected(list, index)
    }
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

    Box(Modifier.fillMaxSize().background(LibColors.Night)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your Library", color = LibColors.Ivory, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    if (allowed) {
                        val minutes = tracks.sumOf { it.durationMs } / 60_000
                        Label("${tracks.size} songs, ${minutes / 60} h ${minutes % 60} min", LibColors.Grey, 13)
                    }
                }
                if (allowed) SpinningRefresh(loading) { if (!loading) scope.launch { refresh() } }
            }

            when {
                !allowed -> Message(
                    title = "Your music belongs here",
                    body = if (denied) "Access is off. Turn it on in app settings."
                    else "Allow access to find the songs on your device.",
                    action = if (denied) "Open app settings" else "Allow music access"
                ) {
                    if (denied) context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    ) else requestPermission()
                }

                tracks.isEmpty() && loading -> ShimmerList()

                tracks.isEmpty() -> Message(
                    title = if (error != null) "Scan failed" else "No music found",
                    body = error ?: "Add audio files to your device, then scan again.",
                    action = "Scan again"
                ) { scope.launch { refresh() } }

                else -> {
                    SearchBar(query) { query = it }
                    Spacer(Modifier.height(12.dp))
                    SegmentedTabs(listOf("Songs", "Albums", "Artists"), tab) { tab = it }
                    error?.let { Label(it, LibColors.Peach, 12) }

                    AnimatedContent(
                        targetState = tab,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            val side = if (targetState > initialState) 1 else -1
                            (slideInHorizontally { side * it / 4 } + fadeIn()) togetherWith
                                    (slideOutHorizontally { -side * it / 4 } + fadeOut())
                        },
                        label = "tabs"
                    ) { page ->
                        if (visible.isEmpty()) {
                            Message("No matches", "Nothing matches “${query.trim()}”.", "Clear search") { query = "" }
                        } else if (page == 0) {
                            Column {
                                AnimatedVisibility(visible = !scrolled) {
                                    PlayButtons(Modifier.padding(top = 12.dp), visible, play)
                                }
                                Row(
                                    Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SortBy.entries.forEach { option ->
                                        Chip(option.label, sort == option) {
                                            sort = option
                                            scope.launch { listState.scrollToItem(0) }
                                        }
                                    }
                                }
                                val index = remember(visible) {
                                    val map = LinkedHashMap<Char, Int>()
                                    visible.forEachIndexed { i, t -> map.getOrPut(initial(sort.field(t))) { i } }
                                    map
                                }
                                val rail = sort != SortBy.LONGEST && visible.size > 30
                                Box(Modifier.weight(1f)) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize().padding(end = if (rail) 22.dp else 0.dp),
                                        contentPadding = PaddingValues(bottom = 80.dp)
                                    ) {
                                        itemsIndexed(visible, key = { _, t -> t.id }) { i, track ->
                                            SongRow(
                                                track, artwork, playback.currentTrack?.id == track.id, playback.isPlaying,
                                                Modifier.animateItem().riseIn(i)
                                            ) { play(visible, i) }
                                        }
                                    }
                                    if (rail) AlphabetRail(index.keys.toList(), Modifier.fillMaxSize()) { letter ->
                                        index[letter]?.let { listState.scrollToItem(it) }
                                    }
                                    PopButton(scrolled, "↑", Modifier.align(Alignment.BottomEnd).padding(end = 30.dp, bottom = 16.dp)) {
                                        scope.launch { listState.animateScrollToItem(0) }
                                    }
                                }
                            }
                        } else {
                            val groups = if (page == 1) albums else artists
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(150.dp),
                                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(groups, key = { it.key }) { group ->
                                    Column(Modifier.pressable { focus.clearFocus(); openKey = group.key }) {
                                        val corner = if (page == 1) 22.dp else 100.dp
                                        Art(
                                            group.songs.first(), artwork,
                                            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(corner)), corner, 384
                                        )
                                        Label(group.title, LibColors.Ivory, 15, Modifier.padding(top = 10.dp))
                                        Label(group.subtitle, LibColors.Grey, 12)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SlideInPanel(visible = opened != null, onBack = { openKey = null }) {
            val group = lastOpened ?: return@SlideInPanel
            val state = rememberLazyListState()
            LazyColumn(
                state = state,
                modifier = Modifier.fillMaxSize().background(LibColors.Night).statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)
            ) {
                item(key = "back") {
                    Text(
                        "‹ Back", color = LibColors.Peach, fontSize = 16.sp,
                        modifier = Modifier.pressable { openKey = null }.padding(vertical = 16.dp)
                    )
                }
                item(key = "cover") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Art(
                            group.songs.first(), artwork,
                            Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f).graphicsLayerFade { state },
                            28.dp, 768
                        )
                        Text(
                            group.title, color = LibColors.Ivory, fontSize = 25.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 18.dp)
                        )
                        Label(group.subtitle, LibColors.Grey, 14)
                        PlayButtons(Modifier.padding(vertical = 18.dp), group.songs, play)
                    }
                }
                itemsIndexed(group.songs, key = { _, t -> t.id }) { i, track ->
                    SongRow(
                        track, artwork, playback.currentTrack?.id == track.id, playback.isPlaying,
                        Modifier.riseIn(i)
                    ) { play(group.songs, i) }
                }
            }
        }
    }
}

// The large cover shrinks and fades as the list scrolls.
private fun Modifier.graphicsLayerFade(state: () -> LazyListState): Modifier =
    graphicsLayer {
        val list = state()
        val y = if (list.firstVisibleItemIndex == 1) list.firstVisibleItemScrollOffset.toFloat() else 0f
        val amount = (y / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        alpha = 1f - amount * 0.7f
        scaleX = 1f - amount * 0.2f
        scaleY = scaleX
    }

@Composable
private fun PlayButtons(modifier: Modifier, songs: List<Track>, play: (List<Track>, Int) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("Play all", "Shuffle").forEachIndexed { i, label ->
            Box(
                Modifier.weight(1f).pressable { play(if (i == 0) songs else songs.shuffled(), 0) }
                    .clip(CircleShape).background(if (i == 0) LibColors.Peach else LibColors.Card)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Label(label, if (i == 0) LibColors.Night else LibColors.Ivory, 15)
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.pressable(onClick).clip(CircleShape)
            .background(if (selected) LibColors.Iris.copy(alpha = 0.35f) else LibColors.Card)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Label(label, if (selected) LibColors.Ivory else LibColors.Grey, 13)
    }
}

@Composable
private fun SongRow(
    track: Track, artwork: EmbeddedArtworkRepository, current: Boolean, playing: Boolean,
    modifier: Modifier, onClick: () -> Unit
) {
    Row(
        modifier.fillMaxWidth().pressable(onClick).clip(RoundedCornerShape(18.dp))
            .background(if (current) LibColors.Iris.copy(alpha = 0.18f) else LibColors.Night)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(track, artwork, Modifier.size(52.dp), 14.dp, 256)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Label(track.title.ifBlank { "Unknown track" }, if (current) LibColors.Peach else LibColors.Ivory, 15)
            Label(track.artist.ifBlank { "Unknown artist" }, LibColors.Grey, 12)
        }
        if (current) Equalizer(playing) else {
            val seconds = track.durationMs / 1000
            Label("%d:%02d".format(seconds / 60, seconds % 60), LibColors.Grey, 12)
        }
    }
}

@Composable
private fun Art(track: Track, artwork: EmbeddedArtworkRepository, modifier: Modifier, corner: Dp, pixels: Int) {
    TrackArtwork(
        track = track, repository = artwork, modifier = modifier,
        contentDescription = "Artwork for ${track.title}", cornerRadius = corner,
        maxDimensionPx = pixels, animatedFallback = false
    )
}

@Composable
private fun Message(title: String, body: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = LibColors.Ivory, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(body, color = LibColors.Grey, fontSize = 14.sp, modifier = Modifier.padding(vertical = 14.dp))
        Box(
            Modifier.pressable(onAction).clip(CircleShape).background(LibColors.Glow)
                .padding(horizontal = 28.dp, vertical = 13.dp)
        ) {
            Label(action, LibColors.Night, 15)
        }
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