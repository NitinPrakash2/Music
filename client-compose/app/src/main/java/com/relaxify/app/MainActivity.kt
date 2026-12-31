package com.relaxify.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.relaxify.app.audio.PlayerController
import com.relaxify.app.data.*
import com.relaxify.app.ui.components.*
import com.relaxify.app.ui.screens.*
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var api: RelaxifyApi
    private lateinit var player: PlayerController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        api = RelaxifyApi(applicationContext)
        player = PlayerController(applicationContext, api)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = RelaxifyColors.Background)) {
                RelaxifyApp(api = api, player = player, onMinimizeApp = { moveTaskToBack(true) })
            }
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
fun RelaxifyApp(
    api: RelaxifyApi,
    player: PlayerController,
    onMinimizeApp: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val playerState by player.state.collectAsState()
    val hazeState = remember { HazeState() }
    val nowPlayingHaze = remember { HazeState() }

    var user by remember { mutableStateOf(api.getCachedUser()) }
    var landed by remember { mutableStateOf(api.hasLanded() || api.getToken() != null) }
    var showAuth by remember { mutableStateOf(false) }

    var updateRequired by remember { mutableStateOf<AppVersionInfo?>(null) }
    var updateDismissed by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }

    var currentRoute by remember { mutableStateOf("/") }
    var selectedPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var submittedSearchQuery by remember { mutableStateOf("") }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var navCollapsed by remember { mutableStateOf(false) }
    var moreTrack by remember { mutableStateOf<Track?>(null) }
    var pendingDeletePlaylist by remember { mutableStateOf<UserPlaylist?>(null) }

    var homeSections by remember { mutableStateOf(api.getCachedHomeSections()) }
    var recommendations by remember { mutableStateOf(api.getCachedRecommendations()) }
    var recentlyPlayed by remember { mutableStateOf(api.getRecentPlayed()) }
    var homeLoading by remember { mutableStateOf(homeSections.isEmpty()) }
    var homeRefreshing by remember { mutableStateOf(false) }

    val homeListState = rememberLazyListState()
    val radioListState = rememberLazyListState()
    val artistsListState = rememberLazyListState()
    val trendsListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val radioState = remember { DiscoverFeedState("Bollywood Romance", "Hindi romantic love songs") }
    val artistsState = remember { DiscoverFeedState("Arijit Singh", "Arijit Singh") }
    val trendsState = remember { TrendsFeedState() }

    LaunchedEffect(currentRoute, searchOpen, selectedPlaylist) {
        navCollapsed = false
    }

    LaunchedEffect(playerState.activeTrack?.videoId) {
        val t = playerState.activeTrack ?: return@LaunchedEffect
        val updated = (listOf(t) + recentlyPlayed.filter { it.videoId != t.videoId }).take(20)
        if (updated != recentlyPlayed) {
            recentlyPlayed = updated
            api.saveRecentPlayed(updated)
        }
    }

    var likedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var likedSongs by remember { mutableStateOf<List<Track>>(emptyList()) }
    var userPlaylists by remember { mutableStateOf<List<UserPlaylist>>(emptyList()) }
    var playlistSongIds by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var recentSearches by remember { mutableStateOf<List<String>>(emptyList()) }
    var libraryRefreshing by remember { mutableStateOf(false) }

    fun checkVersion() {
        checkingUpdate = true
        scope.launch {
            val v = api.checkAppVersion()
            checkingUpdate = false
            if (v != null && v.minApkVersionCode > BuildConfig.APP_VERSION_CODE) {
                updateRequired = v
            } else {
                updateRequired = null
            }
        }
    }

    fun loadHomeData(fresh: Boolean = false) {
        scope.launch {
            if (!fresh && homeSections.isEmpty()) homeLoading = true else if (fresh) homeRefreshing = true
            api.fetchHomePlaylists(fresh).onSuccess { homeSections = it }
            api.fetchRecommendations().onSuccess { recommendations = it }
            homeLoading = false
            homeRefreshing = false
        }
    }

    fun loadUserData(isRefresh: Boolean = false) {
        scope.launch {
            if (isRefresh) libraryRefreshing = true
            val ids = api.fetchLikedIds()
            val songs = api.fetchLikedSongs().distinctBy { it.videoId }
            likedSongs = songs
            likedIds = ids + songs.map { it.videoId }
            val pls = api.fetchUserPlaylists()
            userPlaylists = pls
            // Preload playlist membership so "Add to Playlist" dynamically hides playlists that already have the song
            val membership = mutableMapOf<String, Set<String>>()
            pls.forEach { pl ->
                val songs = api.fetchUserPlaylistSongs(pl.id).second
                membership[pl.id] = songs.map { it.videoId }.toSet()
            }
            playlistSongIds = membership
            recentSearches = api.fetchSearchHistory()
            libraryRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        checkVersion()
        if (api.getToken() != null) {
            api.authMe().onSuccess {
                user = it
                landed = true
                loadUserData()
            }.onFailure {
                if (it is RelaxifyApi.ApiException && it.code == 401) {
                    api.saveToken(null)
                    api.saveCachedUser(null)
                    user = null
                }
            }
        }
        loadHomeData()
    }

    // Re-check app version whenever the app returns from background (ON_RESUME)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateDismissed = false
                checkVersion()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Also poll /api/app-version periodically while active so even long foreground sessions catch releases
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(3 * 60 * 1000L)
            checkVersion()
        }
    }

    LaunchedEffect(moreTrack) {
        if (moreTrack != null) {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }

    fun handlePlay(track: Track, queue: List<Track>) {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        player.playTrack(track, queue)
        val updated = (listOf(track) + recentlyPlayed.filter { it.videoId != track.videoId }).take(20)
        recentlyPlayed = updated
        api.saveRecentPlayed(updated)
    }

    fun handleToggleLike(track: Track) {
        val wasLiked = track.videoId in likedIds || likedSongs.any { it.videoId == track.videoId }
        likedIds = if (wasLiked) likedIds - track.videoId else likedIds + track.videoId
        likedSongs = if (wasLiked) {
            likedSongs.filterNot { it.videoId == track.videoId }
        } else {
            listOf(track) + likedSongs.filterNot { it.videoId == track.videoId }
        }
        scope.launch {
            api.toggleLike(track).onSuccess { serverLiked ->
                likedIds = if (serverLiked) likedIds + track.videoId else likedIds - track.videoId
                likedSongs = if (serverLiked) {
                    if (likedSongs.any { it.videoId == track.videoId }) likedSongs else listOf(track) + likedSongs
                } else {
                    likedSongs.filterNot { it.videoId == track.videoId }
                }
            }
        }
    }

    BackHandler {
        when {
            pendingDeletePlaylist != null -> pendingDeletePlaylist = null
            moreTrack != null -> moreTrack = null
            showNowPlaying -> showNowPlaying = false
            accountMenuOpen -> accountMenuOpen = false
            searchOpen -> searchOpen = false
            selectedPlaylist != null -> selectedPlaylist = null
            currentRoute == "/account" -> currentRoute = "/"
            currentRoute != "/" -> currentRoute = "/"
            else -> onMinimizeApp()
        }
    }

    if (user == null && (landed || showAuth)) {
        AuthScreen(
            api = api,
            onAuthSuccess = { u ->
                user = u
                landed = true
                api.setLanded(true)
                showAuth = false
                loadUserData()
                loadHomeData()
            },
            onBack = {
                landed = false
                showAuth = false
            }
        )
        return
    }

    if (!landed) {
        LandingScreen(
            onEnter = {
                landed = true
                api.setLanded(true)
            },
            onSignIn = {
                showAuth = true
                landed = true
            }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RelaxifyColors.Background)
    ) {
        // Main Content (marked as HazeSource inside each screen's LazyColumn)
        when {
            searchOpen -> SearchScreen(
                hazeState = hazeState,
                api = api,
                query = searchQuery,
                submittedQuery = submittedSearchQuery,
                recentSearches = recentSearches,
                activeTrack = playerState.activeTrack,
                likedIds = likedIds,
                onScrollCollapseChanged = { navCollapsed = it },
                onSelectQuery = { q ->
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                    searchQuery = q
                    submittedSearchQuery = q
                    recentSearches = (listOf(q) + recentSearches.filter { it != q }).take(10)
                    scope.launch { api.saveSearchHistory(q) }
                },
                onPlayTrack = ::handlePlay,
                onToggleLike = ::handleToggleLike,
                onMoreTrack = { moreTrack = it },
                onDeleteRecent = { q ->
                    recentSearches = recentSearches - q
                    scope.launch { api.deleteSearchHistoryItem(q) }
                },
                onClearRecent = {
                    recentSearches = emptyList()
                    scope.launch { api.clearSearchHistory() }
                }
            )
            currentRoute == "/account" && user != null -> AccountScreen(
                hazeState = hazeState,
                api = api,
                user = user!!,
                onBack = { currentRoute = "/" },
                onUserUpdated = { user = it },
                onLogout = {
                    api.saveToken(null)
                    api.saveCachedUser(null)
                    user = null
                    likedIds = emptySet()
                    likedSongs = emptyList()
                    userPlaylists = emptyList()
                    recentSearches = emptyList()
                    selectedPlaylist = null
                    landed = false
                    api.setLanded(false)
                }
            )
            selectedPlaylist != null -> UserPlaylistDetailScreen(
                hazeState = hazeState,
                api = api,
                playlist = selectedPlaylist!!,
                activeTrack = playerState.activeTrack,
                onScrollCollapseChanged = { navCollapsed = it },
                onBack = { selectedPlaylist = null },
                onPlayTrack = ::handlePlay,
                onRemoveSong = { loadUserData() }
            )
            currentRoute == "/radio" -> RadioScreen(
                hazeState = hazeState,
                api = api,
                activeTrack = playerState.activeTrack,
                likedIds = likedIds,
                onScrollCollapseChanged = { navCollapsed = it },
                onPlayTrack = ::handlePlay,
                onToggleLike = ::handleToggleLike,
                onMoreTrack = { moreTrack = it },
                state = radioState,
                listState = radioListState
            )
            currentRoute == "/artists" -> ArtistsScreen(
                hazeState = hazeState,
                api = api,
                activeTrack = playerState.activeTrack,
                likedIds = likedIds,
                onScrollCollapseChanged = { navCollapsed = it },
                onPlayTrack = ::handlePlay,
                onToggleLike = ::handleToggleLike,
                onMoreTrack = { moreTrack = it },
                state = artistsState,
                listState = artistsListState
            )
            currentRoute == "/trends" -> TrendsScreen(
                hazeState = hazeState,
                api = api,
                activeTrack = playerState.activeTrack,
                likedIds = likedIds,
                onScrollCollapseChanged = { navCollapsed = it },
                onPlayTrack = ::handlePlay,
                onToggleLike = ::handleToggleLike,
                onMoreTrack = { moreTrack = it },
                state = trendsState,
                listState = trendsListState
            )
            currentRoute == "/liked" -> LibraryScreen(
                hazeState = hazeState,
                userPlaylists = userPlaylists,
                likedSongs = likedSongs,
                activeTrack = playerState.activeTrack,
                refreshing = libraryRefreshing,
                onRefresh = { loadUserData(isRefresh = true) },
                onScrollCollapseChanged = { navCollapsed = it },
                listState = libraryListState,
                onCreatePlaylist = { name ->
                    scope.launch {
                        api.createUserPlaylist(name).onSuccess { loadUserData() }
                    }
                },
                onDeletePlaylist = { id ->
                    pendingDeletePlaylist = userPlaylists.find { it.id == id }
                },
                onOpenPlaylist = { selectedPlaylist = it },
                onPlayTrack = ::handlePlay,
                onToggleLike = ::handleToggleLike
            )
            else -> HomeScreen(
                hazeState = hazeState,
                sections = homeSections,
                recommendations = recommendations,
                recentlyPlayed = recentlyPlayed,
                activeTrack = playerState.activeTrack,
                likedIds = likedIds,
                loading = homeLoading,
                refreshing = homeRefreshing,
                onRefresh = { loadHomeData(fresh = true) },
                onScrollCollapseChanged = { navCollapsed = it },
                onPlayTrack = ::handlePlay,
                onToggleLike = ::handleToggleLike,
                onMoreTrack = { moreTrack = it },
                listState = homeListState
            )
        }

        // Floating Real-Time Liquid Glass Top Bar (with animated iOS Search expansion)
        GlassTopBar(
            hazeState = hazeState,
            user = user,
            accountMenuOpen = accountMenuOpen,
            searchOpen = searchOpen,
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            onSearchSubmit = {
                val clean = searchQuery.trim()
                if (clean.isNotEmpty()) {
                    submittedSearchQuery = clean
                    recentSearches = (listOf(clean) + recentSearches.filter { it != clean }).take(10)
                    scope.launch { api.saveSearchHistory(clean) }
                }
            },
            onCloseSearch = {
                searchOpen = false
                searchQuery = ""
                submittedSearchQuery = ""
            },
            onToggleAccountMenu = { accountMenuOpen = !accountMenuOpen },
            onLogoClick = {
                selectedPlaylist = null
                searchOpen = false
                currentRoute = "/"
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Real-Time Progressive Blur Scrim behind Android System Navigation Bar & Bottom Nav
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(110.dp)
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = RelaxifyColors.Background,
                        tint = HazeTint(RelaxifyColors.Background.copy(alpha = 0.42f)),
                        blurRadius = 20.dp
                    )
                ) {
                    progressive = HazeProgressive.verticalGradient(
                        startIntensity = 0f,
                        endIntensity = 1f
                    )
                }
        )

        // Floating Real-Time Liquid Glass Bottom Dock (Scroll-Aligned BitChord Morph)
        val dur = playerState.durationMs.coerceAtLeast(1L)
        val prog = (playerState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        val activeTabIdx = when {
            currentRoute == "/radio" -> 1
            currentRoute == "/artists" -> 2
            currentRoute == "/trends" -> 3
            currentRoute == "/liked" || selectedPlaylist != null -> 4
            else -> 0
        }
        GlassBottomDock(
            hazeState = hazeState,
            activeIndex = activeTabIdx,
            collapsed = navCollapsed,
            activeTrack = playerState.activeTrack,
            isPlaying = playerState.isPlaying,
            isBuffering = playerState.isBuffering,
            progress = prog,
            onSelectTab = { idx ->
                navCollapsed = false
                searchOpen = false
                selectedPlaylist = null
                currentRoute = RELAXIFY_TABS[idx].route
            },
            onExpandNav = { navCollapsed = false },
            onOpenSearch = {
                navCollapsed = false
                searchOpen = true
            },
            onOpenFullPlayer = { showNowPlaying = true },
            onTogglePlay = { player.togglePlay() },
            onNext = { player.playNext(manual = true) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // Real-Time Blurred Account Popup
        if (user != null) {
            GlassAccountPopup(
                visible = accountMenuOpen,
                hazeState = hazeState,
                user = user!!,
                onDismiss = { accountMenuOpen = false },
                onManageAccount = {
                    accountMenuOpen = false
                    currentRoute = "/account"
                },
                onSignOut = {
                    accountMenuOpen = false
                    api.saveToken(null)
                    api.saveCachedUser(null)
                    user = null
                    likedIds = emptySet()
                    likedSongs = emptyList()
                    userPlaylists = emptyList()
                    recentSearches = emptyList()
                    selectedPlaylist = null
                    landed = false
                    api.setLanded(false)
                }
            )
        }

        // Full-Screen Now Playing Sheet
        AnimatedVisibility(
            visible = showNowPlaying && playerState.activeTrack != null,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f)
            ) + fadeOut()
        ) {
            NowPlayingScreen(
                state = playerState,
                likedIds = likedIds,
                onDismiss = { showNowPlaying = false },
                onTogglePlay = { player.togglePlay() },
                onPrev = { player.playPrev() },
                onNext = { player.playNext(manual = true) },
                onSeek = { player.seekTo(it) },
                onVolumeChange = { player.setVolume(it) },
                onToggleShuffle = { player.toggleShuffle() },
                onCycleRepeat = { player.cycleRepeat() },
                onToggleLike = ::handleToggleLike,
                onOpenMore = { moreTrack = it },
                onDownload = { player.downloadTrack(it) },
                onStartSleep = { mins, fin -> player.startSleepTimer(mins, fin) },
                onCancelSleep = { player.cancelSleepTimer() },
                onPlayFromQueue = { player.playTrack(it) },
                modalHaze = nowPlayingHaze
            )
        }

        // Track Options Modal (blurs NowPlayingScreen if open, otherwise blurs active tab)
        moreTrack?.let { t ->
            val alreadyIn = remember(t.videoId, playlistSongIds, selectedPlaylist) {
                buildSet {
                    playlistSongIds.forEach { (pid, vids) -> if (t.videoId in vids) add(pid) }
                    selectedPlaylist?.let { if (t.videoId in (playlistSongIds[it.id] ?: emptySet())) add(it.id) }
                }
            }
            TrackOptionsModal(
                hazeState = if (showNowPlaying) nowPlayingHaze else hazeState,
                track = t,
                userPlaylists = userPlaylists,
                alreadyInPlaylistIds = alreadyIn,
                onDismiss = { moreTrack = null },
                onAddToPlaylist = { pid ->
                    val existing = playlistSongIds[pid] ?: emptySet()
                    playlistSongIds = playlistSongIds + (pid to (existing + t.videoId))
                    scope.launch {
                        api.addSongToPlaylist(pid, t)
                        loadUserData()
                    }
                },
                onDownload = { player.downloadTrack(t) }
            )
        }

        // iOS-Style Frosted Delete Playlist Confirmation Dialog
        pendingDeletePlaylist?.let { pl ->
            GlassConfirmDialog(
                hazeState = hazeState,
                title = "Delete Playlist?",
                message = "Are you sure you want to delete \"${pl.name}\"? This action cannot be undone.",
                confirmText = "Delete",
                cancelText = "Cancel",
                confirmDestructive = true,
                onConfirm = {
                    pendingDeletePlaylist = null
                    userPlaylists = userPlaylists.filterNot { it.id == pl.id }
                    playlistSongIds = playlistSongIds - pl.id
                    scope.launch { api.deleteUserPlaylist(pl.id) }
                },
                onDismiss = { pendingDeletePlaylist = null }
            )
        }

        // BitChord / iOS-Style Frosted Liquid Glass Software Update Popup
        if (updateRequired != null && !updateDismissed) {
            UpdateRequiredScreen(
                info = updateRequired!!,
                checking = checkingUpdate,
                hazeState = if (showNowPlaying) nowPlayingHaze else hazeState,
                onRecheck = { checkVersion() },
                onDismiss = { updateDismissed = true }
            )
        }
    }
}
