package com.relaxify.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.relaxify.app.data.RelaxifyApi
import com.relaxify.app.data.Track
import com.relaxify.app.data.User
import com.relaxify.app.data.UserPlaylist
import com.relaxify.app.ui.components.GlassConfirmDialog
import com.relaxify.app.ui.components.GlassPillButton
import com.relaxify.app.ui.components.GlassPullToRefreshBox
import com.relaxify.app.ui.components.GlassTrackCard
import com.relaxify.app.ui.components.GridSkeleton
import com.relaxify.app.ui.components.ObserveScrollCollapse
import com.relaxify.app.ui.components.RelaxifyColors
import com.relaxify.app.ui.components.SearchResultsSkeleton
import com.relaxify.app.ui.components.SongRowsSkeleton
import com.relaxify.app.ui.components.liquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class DiscoverFeedState(
    initialLabel: String,
    initialQuery: String
) {
    var selectedLabel by mutableStateOf(initialLabel)
    var customQuery by mutableStateOf("")
    var activeQuery by mutableStateOf(initialQuery)
    var loadedQuery by mutableStateOf<String?>(null)
    var tracks by mutableStateOf<List<Track>>(emptyList())
    var loading by mutableStateOf(true)
}

@Stable
class TrendsFeedState(
    initialTab: String = "trending"
) {
    var activeTab by mutableStateOf(initialTab)
    var loadedTab by mutableStateOf<String?>(null)
    var tracks by mutableStateOf<List<Track>>(emptyList())
    var loading by mutableStateOf(true)
}

@Composable
fun RadioScreen(
    hazeState: HazeState,
    api: RelaxifyApi,
    activeTrack: Track?,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onScrollCollapseChanged: (Boolean) -> Unit = {},
    state: DiscoverFeedState = remember { DiscoverFeedState("Bollywood Romance", "Hindi romantic love songs") },
    listState: LazyListState = rememberLazyListState()
) {
    val stations = remember {
        listOf(
            "Bollywood Romance" to "Hindi romantic love songs",
            "90s Nostalgia" to "90s hindi bollywood evergreen hits",
            "Lofi Chill" to "Hindi lofi chill songs",
            "Punjabi Party" to "Latest punjabi hits 2026",
            "Sufi & Acoustic" to "Sufi acoustic hindi songs",
            "English Pop" to "Top english pop hits 2026"
        )
    }
    var refreshing by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    ObserveScrollCollapse(listState, onScrollCollapseChanged)

    LaunchedEffect(state.activeQuery, refreshKey) {
        if (refreshKey == 0 && state.loadedQuery == state.activeQuery && state.tracks.isNotEmpty()) {
            state.loading = false
            return@LaunchedEffect
        }
        if (refreshKey == 0) state.loading = true else refreshing = true
        state.tracks = api.search(state.activeQuery).getOrDefault(emptyList())
        state.loadedQuery = state.activeQuery
        state.loading = false
        refreshing = false
    }

    GlassPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshKey++ },
        hazeState = hazeState
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Text("Radio Stations", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            InlineGlassSearchWithSuggestions(
                hazeState = hazeState,
                api = api,
                value = state.customQuery,
                onValueChange = { state.customQuery = it },
                placeholder = "Search any mood, station, or vibe...",
                localPresets = stations.map { it.first },
                onSubmit = { q ->
                    val clean = q.trim()
                    if (clean.isNotEmpty()) {
                        state.selectedLabel = clean
                        state.activeQuery = if (clean.contains("radio", ignoreCase = true)) clean else "$clean radio songs"
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stations.forEach { st ->
                    val active = st.first == state.selectedLabel && state.activeQuery == st.second
                    GlassPillButton(
                        hazeState = hazeState,
                        onClick = { state.selectedLabel = st.first; state.activeQuery = st.second },
                        tintAlpha = if (active) 0.28f else 0.48f,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(st.first, color = if (active) Color.White else RelaxifyColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (state.loading) {
            item { GridSkeleton() }
        } else {
            items(state.tracks.chunked(2), key = { it.first().videoId }, contentType = { "track_pair" }) { pair ->
                TrackGridRow(pair, state.tracks, activeTrack, likedIds, onPlayTrack, onToggleLike, onMoreTrack)
            }
        }
        }
    }
}

@Composable
fun ArtistsScreen(
    hazeState: HazeState,
    api: RelaxifyApi,
    activeTrack: Track?,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onScrollCollapseChanged: (Boolean) -> Unit = {},
    state: DiscoverFeedState = remember { DiscoverFeedState("Arijit Singh", "Arijit Singh") },
    listState: LazyListState = rememberLazyListState()
) {
    val artists = remember {
        listOf("Arijit Singh", "Pritam", "Shreya Ghoshal", "Diljit Dosanjh", "AP Dhillon", "Atif Aslam", "Anuv Jain", "KK")
    }
    var refreshing by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    ObserveScrollCollapse(listState, onScrollCollapseChanged)

    LaunchedEffect(state.activeQuery, refreshKey) {
        if (refreshKey == 0 && state.loadedQuery == state.activeQuery && state.tracks.isNotEmpty()) {
            state.loading = false
            return@LaunchedEffect
        }
        if (refreshKey == 0) state.loading = true else refreshing = true
        state.tracks = api.search("${state.activeQuery} best songs").getOrDefault(emptyList())
        state.loadedQuery = state.activeQuery
        state.loading = false
        refreshing = false
    }

    GlassPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshKey++ },
        hazeState = hazeState
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Text("Artists", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            InlineGlassSearchWithSuggestions(
                hazeState = hazeState,
                api = api,
                value = state.customQuery,
                onValueChange = { state.customQuery = it },
                placeholder = "Search any artist...",
                localPresets = artists,
                onSubmit = { q ->
                    val clean = q.trim()
                    if (clean.isNotEmpty()) {
                        state.selectedLabel = clean
                        state.activeQuery = clean
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                artists.forEach { art ->
                    val active = art == state.selectedLabel && state.activeQuery == art
                    GlassPillButton(
                        hazeState = hazeState,
                        onClick = { state.selectedLabel = art; state.activeQuery = art },
                        tintAlpha = if (active) 0.28f else 0.48f,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(art, color = if (active) Color.White else RelaxifyColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (state.loading) {
            item { GridSkeleton() }
        } else {
            items(state.tracks.chunked(2), key = { it.first().videoId }, contentType = { "track_pair" }) { pair ->
                TrackGridRow(pair, state.tracks, activeTrack, likedIds, onPlayTrack, onToggleLike, onMoreTrack)
            }
        }
        }
    }
}

@Composable
fun TrendsScreen(
    hazeState: HazeState,
    api: RelaxifyApi,
    activeTrack: Track?,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onScrollCollapseChanged: (Boolean) -> Unit = {},
    state: TrendsFeedState = remember { TrendsFeedState() },
    listState: LazyListState = rememberLazyListState()
) {
    val tabs = remember {
        listOf("trending" to "Trending", "hindiTop" to "Hindi", "englishTop" to "English", "punjabi" to "Punjabi", "romantic" to "Romantic", "party" to "Party")
    }
    var refreshing by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    ObserveScrollCollapse(listState, onScrollCollapseChanged)

    LaunchedEffect(state.activeTab, refreshKey) {
        if (refreshKey == 0 && state.loadedTab == state.activeTab && state.tracks.isNotEmpty()) {
            state.loading = false
            return@LaunchedEffect
        }
        if (refreshKey == 0) state.loading = true else refreshing = true
        state.tracks = api.fetchPlaylist(state.activeTab).getOrDefault(emptyList())
        state.loadedTab = state.activeTab
        state.loading = false
        refreshing = false
    }

    GlassPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshKey++ },
        hazeState = hazeState
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Text("Trends", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { (key, label) ->
                    val active = key == state.activeTab
                    GlassPillButton(
                        hazeState = hazeState,
                        onClick = { state.activeTab = key },
                        tintAlpha = if (active) 0.22f else 0.55f,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(label, color = if (active) Color.White else RelaxifyColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (state.loading) {
            item { GridSkeleton() }
        } else {
            items(state.tracks.chunked(2), key = { it.first().videoId }, contentType = { "track_pair" }) { pair ->
                TrackGridRow(pair, state.tracks, activeTrack, likedIds, onPlayTrack, onToggleLike, onMoreTrack)
            }
        }
        }
    }
}

@Composable
fun LibraryScreen(
    hazeState: HazeState,
    userPlaylists: List<UserPlaylist>,
    likedSongs: List<Track>,
    activeTrack: Track?,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onScrollCollapseChanged: (Boolean) -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    ObserveScrollCollapse(listState, onScrollCollapseChanged)

    GlassPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        hazeState = hazeState
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
        // My Playlists Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My Playlists", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                GlassPillButton(
                    hazeState = hazeState,
                    onClick = { creating = !creating },
                    tintAlpha = 0.28f,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("New", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (creating) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        GlassInputField(value = newName, onValueChange = { newName = it }, placeholder = "Playlist name")
                    }
                    GlassPillButton(
                        hazeState = hazeState,
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreatePlaylist(newName.trim())
                                newName = ""
                                creating = false
                            }
                        },
                        tintAlpha = 0.24f,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text("Create", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (userPlaylists.isEmpty()) {
                Text("No playlists yet. Tap + New to create one.", color = RelaxifyColors.TextSecondary, fontSize = 13.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    userPlaylists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF14161D).copy(alpha = 0.8f))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                                .clickable { onOpenPlaylist(pl) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.QueueMusic, null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("${pl.songCount} songs", color = RelaxifyColors.TextSecondary, fontSize = 12.sp)
                            }
                            Icon(
                                Icons.Outlined.Delete,
                                "Delete",
                                tint = RelaxifyColors.TextMuted,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeletePlaylist(pl.id) }
                                    .padding(4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Liked Songs Expandable Container (collapsed by default like My Playlists)
        item {
            var likedExpanded by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF14161D).copy(alpha = 0.82f))
                    .border(0.65.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { likedExpanded = !likedExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.65.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.FavoriteBorder, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Liked Songs", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${likedSongs.size} songs", color = RelaxifyColors.TextSecondary, fontSize = 12.sp)
                    }
                    Icon(
                        imageVector = if (likedExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (likedExpanded) "Collapse" else "Expand",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (likedExpanded) {
                    if (likedSongs.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                hazeState = hazeState,
                                onClick = { onPlayTrack(likedSongs.first(), likedSongs) },
                                tintAlpha = 0.34f,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Play All", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            GlassPillButton(
                                hazeState = hazeState,
                                onClick = { onPlayTrack(likedSongs.random(), likedSongs.shuffled()) },
                                tintAlpha = 0.45f,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Shuffle, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text("Shuffle", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    likedSongs.forEachIndexed { idx, t ->
                        val isCur = t.videoId == activeTrack?.videoId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCur) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                                .clickable { onPlayTrack(t, likedSongs) }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("${idx + 1}", color = RelaxifyColors.TextMuted, fontSize = 12.sp, modifier = Modifier.width(20.dp))
                            AsyncImage(
                                model = t.thumbnail,
                                contentDescription = t.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.title, color = if (isCur) RelaxifyColors.BrandGreen else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.channel, color = RelaxifyColors.TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(
                                Icons.Rounded.Favorite,
                                "Unlike",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { onToggleLike(t) }.padding(3.dp)
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun UserPlaylistDetailScreen(
    hazeState: HazeState,
    api: RelaxifyApi,
    playlist: UserPlaylist,
    activeTrack: Track?,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onRemoveSong: (String) -> Unit,
    onScrollCollapseChanged: (Boolean) -> Unit = {}
) {
    var songs by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reorderMode by remember { mutableStateOf(false) }
    var pendingRemoveSong by remember { mutableStateOf<Track?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    ObserveScrollCollapse(listState, onScrollCollapseChanged)

    LaunchedEffect(playlist.id) {
        loading = true
        songs = api.fetchUserPlaylistSongs(playlist.id).second
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 14.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassPillButton(
                        hazeState = hazeState,
                        onClick = onBack,
                        modifier = Modifier.size(38.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(playlist.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${songs.size} songs", color = RelaxifyColors.TextSecondary, fontSize = 12.5.sp)
                    }
                }
                if (songs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPillButton(hazeState = hazeState, onClick = { onPlayTrack(songs.first(), songs) }, tintAlpha = 0.24f) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.PlayCircle, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text("Play All", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        GlassPillButton(hazeState = hazeState, onClick = {
                            val shuffled = songs.shuffled()
                            onPlayTrack(shuffled.first(), shuffled)
                        }, tintAlpha = 0.42f) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Shuffle, null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Text("Shuffle", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (songs.size > 1) {
                            GlassPillButton(
                                hazeState = hazeState,
                                onClick = { reorderMode = !reorderMode },
                                tintAlpha = if (reorderMode) 0.22f else 0.42f
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(
                                        if (reorderMode) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                                        null,
                                        tint = if (reorderMode) RelaxifyColors.BrandGreen else Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        if (reorderMode) "Done" else "Reorder",
                                        color = if (reorderMode) RelaxifyColors.BrandGreen else Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (loading) {
                item(key = "playlist_skeleton") { SongRowsSkeleton(count = 6) }
            } else {
                itemsIndexed(songs, key = { _, it -> it.videoId }, contentType = { _, _ -> "song_row" }) { idx, t ->
                    val isCur = t.videoId == activeTrack?.videoId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCur) Color.White.copy(alpha = 0.1f) else Color(0xFF14161D).copy(alpha = 0.8f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .clickable { if (!reorderMode) onPlayTrack(t, songs) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = t.thumbnail,
                            contentDescription = t.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, color = if (isCur) RelaxifyColors.BrandGreen else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.channel, color = RelaxifyColors.TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (reorderMode) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowUp,
                                    "Move up",
                                    tint = if (idx > 0) Color.White else Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable(enabled = idx > 0) {
                                            val mutable = songs.toMutableList()
                                            val tmp = mutable[idx - 1]
                                            mutable[idx - 1] = mutable[idx]
                                            mutable[idx] = tmp
                                            songs = mutable
                                            api.savePlaylistOrder(playlist.id, mutable.map { it.videoId })
                                        }
                                        .padding(4.dp)
                                )
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    "Move down",
                                    tint = if (idx < songs.lastIndex) Color.White else Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable(enabled = idx < songs.lastIndex) {
                                            val mutable = songs.toMutableList()
                                            val tmp = mutable[idx + 1]
                                            mutable[idx + 1] = mutable[idx]
                                            mutable[idx] = tmp
                                            songs = mutable
                                            api.savePlaylistOrder(playlist.id, mutable.map { it.videoId })
                                        }
                                        .padding(4.dp)
                                )
                            }
                        } else {
                            Icon(
                                Icons.Rounded.RemoveCircleOutline,
                                "Remove",
                                tint = RelaxifyColors.TextMuted,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable { pendingRemoveSong = t }
                                    .padding(2.dp)
                            )
                        }
                    }
                }
            }
        }

        pendingRemoveSong?.let { song ->
            GlassConfirmDialog(
                hazeState = hazeState,
                title = "Remove Song?",
                message = "Remove \"${song.title}\" from \"${playlist.name}\"?",
                confirmText = "Remove",
                cancelText = "Cancel",
                confirmDestructive = true,
                onConfirm = {
                    pendingRemoveSong = null
                    songs = songs.filterNot { it.videoId == song.videoId }
                    api.savePlaylistOrder(playlist.id, songs.map { it.videoId })
                    scope.launch {
                        api.removeSongFromPlaylist(playlist.id, song.videoId)
                        onRemoveSong(song.videoId)
                    }
                },
                onDismiss = { pendingRemoveSong = null }
            )
        }
    }
}

@Composable
fun SearchScreen(
    hazeState: HazeState,
    api: RelaxifyApi,
    query: String,
    submittedQuery: String,
    recentSearches: List<String>,
    activeTrack: Track?,
    likedIds: Set<String>,
    onSelectQuery: (String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onDeleteRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onScrollCollapseChanged: (Boolean) -> Unit = {}
) {
    var remoteSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    ObserveScrollCollapse(listState, onScrollCollapseChanged)

    val cleanQuery = query.trim()
    val localMatches = remember(cleanQuery, recentSearches) {
        if (cleanQuery.isEmpty()) emptyList()
        else recentSearches.filter { it.contains(cleanQuery, ignoreCase = true) }.take(3)
    }

    LaunchedEffect(cleanQuery, submittedQuery) {
        if (cleanQuery.length >= 2 && cleanQuery != submittedQuery) {
            api.getCachedSuggestions(cleanQuery)?.let {
                remoteSuggestions = it
                return@LaunchedEffect
            }
            delay(140)
            remoteSuggestions = api.searchSuggestions(cleanQuery)
        } else {
            remoteSuggestions = emptyList()
        }
    }

    val displaySuggestions = remember(localMatches, remoteSuggestions, cleanQuery, submittedQuery) {
        if (cleanQuery.isEmpty() || cleanQuery == submittedQuery) emptyList()
        else (localMatches + remoteSuggestions).distinctBy { it.lowercase() }.take(8)
    }

    LaunchedEffect(submittedQuery) {
        val clean = submittedQuery.trim()
        if (clean.isEmpty()) {
            results = emptyList()
            return@LaunchedEffect
        }
        remoteSuggestions = emptyList()
        loading = true
        results = api.search(clean).getOrDefault(emptyList())
        loading = false
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().hazeSource(hazeState),
        contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 14.dp, end = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (displaySuggestions.isNotEmpty()) {
            items(displaySuggestions, key = { it }) { sug ->
                val isRecent = localMatches.any { it.equals(sug, ignoreCase = true) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectQuery(sug) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (isRecent) Icons.Rounded.History else Icons.Rounded.Search,
                        null,
                        tint = RelaxifyColors.TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(sug, color = Color.White, fontSize = 13.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else if (submittedQuery.isEmpty() && recentSearches.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Recent", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Clear all", color = RelaxifyColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.clickable(onClick = onClearRecent))
                }
            }
            items(recentSearches) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectQuery(item) }
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.History, null, tint = RelaxifyColors.TextMuted, modifier = Modifier.size(17.dp))
                    Text(item, color = Color.White, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.Close, "Remove", tint = RelaxifyColors.TextMuted, modifier = Modifier.size(16.dp).clickable { onDeleteRecent(item) })
                }
            }
        }

        if (loading) {
            item { SearchResultsSkeleton() }
        } else if (results.isNotEmpty()) {
            val topResult = results.first()
            val restSongs = results.drop(1)

            // Top Result Spotlight (BitChord / YT Music style)
            item(key = "top_result_${topResult.videoId}") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Top result",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onPlayTrack(topResult, listOf(topResult)) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AsyncImage(
                            model = topResult.thumbnail,
                            contentDescription = topResult.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topResult.title,
                                color = if (topResult.videoId == activeTrack?.videoId) RelaxifyColors.BrandGreen else Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = topResult.channel,
                                color = RelaxifyColors.TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Rounded.MoreVert,
                            "More",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { onMoreTrack(topResult) }
                                .padding(4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassPillButton(
                            hazeState = hazeState,
                            onClick = { onPlayTrack(topResult, listOf(topResult)) },
                            tintAlpha = 0.24f,
                            modifier = Modifier.weight(1f).height(44.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(19.dp))
                                Text("Play", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        GlassPillButton(
                            hazeState = hazeState,
                            onClick = { onMoreTrack(topResult) },
                            tintAlpha = 0.24f,
                            modifier = Modifier.weight(1f).height(44.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.PlaylistAdd, null, tint = Color.White, modifier = Modifier.size(19.dp))
                                Text("Playlist", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (restSongs.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Songs",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(restSongs, key = { it.videoId }) { t ->
                    val isCur = t.videoId == activeTrack?.videoId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCur) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { onPlayTrack(t, listOf(t)) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = t.thumbnail,
                            contentDescription = t.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t.title,
                                color = if (isCur) RelaxifyColors.BrandGreen else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = t.channel,
                                color = RelaxifyColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (t.duration.isNotBlank()) {
                            Text(t.duration, color = RelaxifyColors.TextMuted, fontSize = 11.5.sp)
                        }
                        Icon(
                            Icons.Rounded.MoreVert,
                            "More",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onMoreTrack(t) }
                                .padding(4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccountScreen(
    hazeState: HazeState,
    api: RelaxifyApi,
    user: User,
    onBack: () -> Unit,
    onUserUpdated: (User) -> Unit,
    onLogout: () -> Unit
) {
    var name by remember { mutableStateOf(user.name) }
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var isErr by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize().hazeSource(hazeState),
        contentPadding = PaddingValues(top = 92.dp, bottom = 160.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPillButton(hazeState = hazeState, onClick = onBack, modifier = Modifier.size(38.dp), contentPadding = PaddingValues(0.dp)) {
                    Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Text("Manage Account", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(22.dp), tintAlpha = 0.45f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Profile", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                GlassInputField(value = name, onValueChange = { name = it }, placeholder = "Display Name")
                Text("Change Password (optional)", color = RelaxifyColors.TextSecondary, fontSize = 12.5.sp)
                GlassInputField(value = currentPw, onValueChange = { currentPw = it }, placeholder = "Current Password", isPassword = true)
                GlassInputField(value = newPw, onValueChange = { newPw = it }, placeholder = "New Password", isPassword = true)

                if (status != null) {
                    Text(status!!, color = if (isErr) RelaxifyColors.Danger else RelaxifyColors.BrandGreen, fontSize = 12.5.sp)
                }

                GlassPillButton(
                    hazeState = hazeState,
                    onClick = {
                        scope.launch {
                            val res = api.updateAccount(name.trim(), currentPw.ifBlank { null }, newPw.ifBlank { null })
                            res.onSuccess {
                                onUserUpdated(it)
                                currentPw = ""
                                newPw = ""
                                isErr = false
                                status = "Account updated"
                            }.onFailure {
                                isErr = true
                                status = it.message ?: "Update failed"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    tintAlpha = 0.24f
                ) {
                    Text("Save Changes", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(16.dp))
            GlassPillButton(
                hazeState = hazeState,
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                tintAlpha = 0.5f
            ) {
                Text("Sign Out", color = RelaxifyColors.Danger, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TrackGridRow(
    pair: List<Track>,
    allTracks: List<Track>,
    activeTrack: Track?,
    likedIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        pair.forEach { t ->
            GlassTrackCard(
                track = t,
                isActive = t.videoId == activeTrack?.videoId,
                isLiked = t.videoId in likedIds,
                onPlay = { onPlayTrack(t, allTracks) },
                onToggleLike = { onToggleLike(t) },
                onMoreClick = { onMoreTrack(t) },
                modifier = Modifier.weight(1f)
            )
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun InlineGlassSearchWithSuggestions(
    hazeState: HazeState,
    api: RelaxifyApi,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    localPresets: List<String>,
    onSubmit: (String) -> Unit
) {
    var suggestionsOpen by remember { mutableStateOf(false) }
    var remoteSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    val clean = value.trim()

    val localMatches = remember(clean, localPresets) {
        if (clean.isEmpty()) emptyList()
        else localPresets.filter { it.contains(clean, ignoreCase = true) }.take(3)
    }

    LaunchedEffect(clean, suggestionsOpen) {
        if (suggestionsOpen && clean.length >= 2) {
            api.getCachedSuggestions(clean)?.let {
                remoteSuggestions = it
                return@LaunchedEffect
            }
            delay(140)
            remoteSuggestions = api.searchSuggestions(clean)
        } else {
            remoteSuggestions = emptyList()
        }
    }

    val merged = remember(localMatches, remoteSuggestions, clean, suggestionsOpen) {
        if (!suggestionsOpen || clean.isEmpty()) emptyList()
        else (localMatches + remoteSuggestions).distinctBy { it.lowercase() }.take(6)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InlineGlassSearchBar(
            hazeState = hazeState,
            value = value,
            onValueChange = {
                onValueChange(it)
                suggestionsOpen = it.trim().isNotEmpty()
            },
            placeholder = placeholder,
            onSubmit = {
                suggestionsOpen = false
                onSubmit(value)
            }
        )
        if (merged.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(18.dp), blurRadius = 20.dp, tintAlpha = 0.42f, elevation = 10.dp)
                    .padding(vertical = 6.dp)
            ) {
                merged.forEach { sug ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onValueChange(sug)
                                suggestionsOpen = false
                                onSubmit(sug)
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = RelaxifyColors.TextMuted, modifier = Modifier.size(16.dp))
                        Text(sug, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineGlassSearchBar(
    hazeState: HazeState,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 16.dp, tintAlpha = 0.36f, elevation = 6.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                runCatching { focusRequester.requestFocus() }
                keyboard?.show()
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp, lineHeight = 18.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                    onSubmit()
                }),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .focusRequester(focusRequester),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty()) {
                            Text(placeholder, color = Color.White.copy(alpha = 0.42f), fontSize = 13.5.sp, maxLines = 1)
                        }
                        innerTextField()
                    }
                }
            )
            if (value.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    "Clear",
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(17.dp).clickable {
                        onValueChange("")
                        runCatching { focusRequester.requestFocus() }
                        keyboard?.show()
                    }
                )
            }
        }
    }
}
