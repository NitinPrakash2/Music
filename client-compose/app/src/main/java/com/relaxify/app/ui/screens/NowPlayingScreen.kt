package com.relaxify.app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.relaxify.app.audio.PlayerUiState
import com.relaxify.app.audio.RepeatMode
import com.relaxify.app.data.Track
import com.relaxify.app.data.UserPlaylist
import com.relaxify.app.ui.components.GlassPillButton
import com.relaxify.app.ui.components.RelaxifyColors
import com.relaxify.app.ui.components.liquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    likedIds: Set<String>,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Track) -> Unit,
    onOpenMore: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onStartSleep: (Int, Boolean) -> Unit,
    onCancelSleep: () -> Unit,
    onPlayFromQueue: (Track) -> Unit,
    modalHaze: HazeState = remember { HazeState() }
) {
    val track = state.activeTrack ?: return
    val bgHaze = remember { HazeState() }
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragY.roundToInt().coerceAtLeast(0)) }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY > 180f) onDismiss()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f }
                ) { _, dragAmount ->
                    if (dragY + dragAmount > 0f) dragY += dragAmount
                }
            }
            .background(Color(0xFF0A0B0E))
    ) {
        // Full NowPlaying stage wrapped in modalHaze so Queue, Sleep Timer & 3-dot TrackOptionsModal blur live controls + artwork
        Box(modifier = Modifier.fillMaxSize().hazeSource(modalHaze)) {
        // Combined HazeSource (blurred backdrop + full-bleed top artwork) so top-left close button blurs live artwork colors
        Box(modifier = Modifier.fillMaxSize().hazeSource(bgHaze)) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.65f) }),
                modifier = Modifier
                    .fillMaxSize()
                    .blur(58.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xFF0A0B0E).copy(alpha = 0.14f),
                            0.48f to Color(0xFF0A0B0E).copy(alpha = 0.42f),
                            1f to Color(0xFF08090C).copy(alpha = 0.78f)
                        )
                    )
            )

            // Apple Music / BitChord Full-Bleed Top Artwork (HD upgraded + crisp 72% before bottom fade)
            if (!showLyrics) {
                val ctx = LocalContext.current
                val hiResUrl = remember(track.videoId, track.thumbnail) {
                    val t = track.thumbnail
                    when {
                        t.contains("lh3.googleusercontent.com") || t.contains("yt3.ggpht.com") ->
                            t.replace(Regex("=w\\d+-h\\d+[^&]*"), "=w1080-h1080-l90-rj")
                                .replace(Regex("=s\\d+[^&]*"), "=s1080-l90-rj")
                        t.contains("i.ytimg.com") && !t.contains("maxresdefault") ->
                            "https://i.ytimg.com/vi/${track.videoId}/maxresdefault.jpg"
                        else -> t
                    }
                }
                val artworkModel = remember(hiResUrl, track.thumbnail) {
                    ImageRequest.Builder(ctx)
                        .data(hiResUrl)
                        .build()
                }
                AsyncImage(
                    model = artworkModel,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    error = coil3.compose.rememberAsyncImagePainter(track.thumbnail),
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.58f)
                        .align(Alignment.TopCenter)
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Black,
                                    0.72f to Color.Black,
                                    1f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Drag Handle + Top Bar
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.36f))
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPillButton(
                        hazeState = bgHaze,
                        onClick = onDismiss,
                        modifier = Modifier.size(38.dp),
                        contentPadding = PaddingValues(0.dp),
                        tintAlpha = 0.24f
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Minimize", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    if (state.sleepRemainingSec > 0 || state.sleepEndOfTrack) {
                        GlassPillButton(
                            hazeState = bgHaze,
                            onClick = { showSleep = true },
                            tintAlpha = 0.24f,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.Bedtime, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text(
                                    if (state.sleepEndOfTrack) "End of track" else fmtTime(state.sleepRemainingSec * 1000L),
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.width(38.dp))
                    }
                    Spacer(Modifier.width(38.dp))
                }
            }

            // Center Spacer (for full-bleed artwork) OR Synced Lyrics
            if (showLyrics) {
                LyricsView(state = state, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }

            // Title, Artist, Like & More
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.channel,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val liked = track.videoId in likedIds
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onToggleLike(track) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            "Like",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onOpenMore(track) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, "More", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }

                // Sleek iOS Liquid Glass Seekbar
                Column {
                    val dur = state.durationMs.coerceAtLeast(1L)
                    val prog = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    GlassSlider(
                        value = prog,
                        onValueChange = { frac -> onSeek((frac * dur).toLong()) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(fmtTime(state.positionMs), color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp)
                        Text(fmtTime(state.durationMs), color = Color.White.copy(alpha = 0.65f), fontSize = 11.5.sp)
                    }
                }

                // Main Transport Controls (clean icon-only controls + frosted glass Play/Pause)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleShuffle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            "Shuffle",
                            tint = if (state.shuffle) RelaxifyColors.BrandGreen else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPrev),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                        } else {
                            Icon(
                                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNext),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCycleRepeat),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (state.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            "Repeat",
                            tint = if (state.repeatMode != RepeatMode.OFF) RelaxifyColors.BrandGreen else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Sleek iOS Liquid Glass Volume Slider
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (state.volume == 0f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeDown,
                        null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    GlassSlider(
                        value = state.volume,
                        onValueChange = onVolumeChange,
                        modifier = Modifier.weight(1f),
                        showThumb = false
                    )
                    Icon(
                        Icons.Rounded.VolumeUp,
                        null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Clean Box-Free Bottom Action Row (Apple Music / BitChord style)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Mic,
                        "Lyrics",
                        tint = if (showLyrics) Color.White else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp).clickable { showLyrics = !showLyrics }
                    )
                    Icon(
                        Icons.Outlined.Bedtime,
                        "Sleep Timer",
                        tint = if (state.sleepRemainingSec > 0 || state.sleepEndOfTrack) Color.White else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp).clickable { showSleep = true }
                    )
                    Icon(
                        Icons.Rounded.QueueMusic,
                        "Queue",
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp).clickable { showQueue = true }
                    )
                    Icon(
                        Icons.Rounded.Download,
                        "Download",
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp).clickable { onDownload(track) }
                    )
                }
            }
        }
        }

        // Up Next Queue Sheet (with real-time Haze blur over NowPlaying controls)
        if (showQueue) {
            GlassModalSheet(hazeState = modalHaze, onDismiss = { showQueue = false }) {
                Text("Up Next (${state.queue.size})", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(state.queue) { _, qItem ->
                        val isCur = qItem.videoId == track.videoId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCur) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { onPlayFromQueue(qItem); showQueue = false }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(model = qItem.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(qItem.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(qItem.channel, color = RelaxifyColors.TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Sleep Timer Sheet (with real-time Haze blur over NowPlaying controls)
        if (showSleep) {
            GlassModalSheet(hazeState = modalHaze, onDismiss = { showSleep = false }) {
                Text("Sleep Timer", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(12.dp))
                listOf(10, 15, 30, 45, 60).forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onStartSleep(mins, false); showSleep = false }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$mins minutes", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onStartSleep(1, true); showSleep = false }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Text("End of current track", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                if (state.sleepRemainingSec > 0 || state.sleepEndOfTrack) {
                    Spacer(Modifier.height(8.dp))
                    GlassPillButton(hazeState = bgHaze, onClick = { onCancelSleep(); showSleep = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Turn Off Timer", color = RelaxifyColors.Danger, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsView(state: PlayerUiState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val isSynced = remember(state.lyrics) { state.lyrics.any { it.timeSec >= 0.0 } }
    val curSec = (state.positionMs / 1000.0) + 0.15
    val activeIdx = remember(state.lyrics, curSec, isSynced) {
        if (!isSynced) -1 else state.lyrics.indexOfLast { it.timeSec <= curSec }
    }
    LaunchedEffect(activeIdx) {
        if (isSynced && activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when {
            state.lyricsLoading -> CircularProgressIndicator(color = Color.White)
            state.lyrics.isEmpty() -> Text("Lyrics not available for this track", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center)
            else -> LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(state.lyrics) { idx, line ->
                    val active = !isSynced || idx == activeIdx
                    val past = isSynced && activeIdx > idx
                    Text(
                        text = line.text,
                        color = when {
                            active -> Color.White
                            past -> Color.White.copy(alpha = 0.32f)
                            else -> Color.White.copy(alpha = 0.50f)
                        },
                        fontSize = if (isSynced && active) 20.sp else 16.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        lineHeight = 26.sp
                    )
                }
            }
        }
    }
}

@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    showThumb: Boolean = true
) {
    var widthPx by remember { mutableIntStateOf(1) }
    var dragging by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 7.dp else 4.5.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "sliderH"
    )
    val clamped = value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(26.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onValueChange((offset.x / widthPx.toFloat()).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    change.consume()
                    onValueChange((change.position.x / widthPx.toFloat()).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.White.copy(alpha = 0.85f), Color.White)
                        )
                    )
            )
        }
        if (showThumb) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val thumbSize = if (dragging) 14.dp else 10.dp
                val xOff = (maxWidth - thumbSize) * clamped
                Box(
                    modifier = Modifier
                        .offset(x = xOff)
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
fun GlassModalSheet(
    hazeState: HazeState? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.22f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(28.dp),
                    blurRadius = 28.dp,
                    tintAlpha = 0.22f,
                    borderAlphaTop = 0.34f,
                    elevation = 20.dp
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
fun TrackOptionsModal(
    hazeState: HazeState? = null,
    track: Track,
    userPlaylists: List<UserPlaylist>,
    alreadyInPlaylistIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onDownload: () -> Unit
) {
    val availablePlaylists = remember(userPlaylists, alreadyInPlaylistIds) {
        userPlaylists.filter { it.id !in alreadyInPlaylistIds }
    }
    GlassModalSheet(hazeState = hazeState, onDismiss = onDismiss) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.channel, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color.White.copy(alpha = 0.14f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable { onDownload(); onDismiss() }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text("Download Audio", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        }
        if (availablePlaylists.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Add to Playlist", color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                availablePlaylists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { onAddToPlaylist(pl.id); onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.PlaylistAdd, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Text(pl.name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else if (userPlaylists.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Already in your playlists",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

private fun fmtTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}
