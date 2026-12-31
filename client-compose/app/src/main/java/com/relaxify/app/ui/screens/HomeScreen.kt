package com.relaxify.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.relaxify.app.data.Track
import com.relaxify.app.ui.components.GlassPillButton
import com.relaxify.app.ui.components.GlassPullToRefreshBox
import com.relaxify.app.ui.components.GlassTrackCard
import com.relaxify.app.ui.components.HomeSkeletonPlaceholder
import com.relaxify.app.ui.components.ObserveScrollCollapse
import com.relaxify.app.ui.components.RelaxifyColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    hazeState: HazeState,
    sections: Map<String, List<Track>>,
    recommendations: List<Track>,
    recentlyPlayed: List<Track>,
    activeTrack: Track?,
    likedIds: Set<String>,
    loading: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onScrollCollapseChanged: (Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val heroSlides = remember(sections) {
        sections["trending"]?.take(6) ?: sections.values.firstOrNull()?.take(6) ?: emptyList()
    }
    var heroIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(heroSlides.size) {
        if (heroSlides.size > 1) {
            while (true) {
                delay(5000L)
                heroIdx = (heroIdx + 1) % heroSlides.size
            }
        }
    }
    val currentSlide = heroSlides.getOrNull(heroIdx)

    ObserveScrollCollapse(listState = listState, onCollapseChanged = onScrollCollapseChanged)

    GlassPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        hazeState = hazeState,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                top = 92.dp,
                bottom = 160.dp,
                start = 14.dp,
                end = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            if (loading && sections.isEmpty()) {
                item {
                    HomeSkeletonPlaceholder()
                }
            } else {
                // Hero Card
                if (currentSlide != null) {
                    item {
                        HeroSpotlightCard(
                            slide = currentSlide,
                            index = heroIdx,
                            total = heroSlides.size,
                            isLiked = currentSlide.videoId in likedIds,
                            onSelectDot = { heroIdx = it },
                            onListen = { onPlayTrack(currentSlide, heroSlides) },
                            onToggleLike = { onToggleLike(currentSlide) }
                        )
                    }
                }

                // Recently Played
                if (recentlyPlayed.isNotEmpty()) {
                    item {
                        CompactTrackSection(
                            title = "Recently played",
                            tracks = recentlyPlayed.take(6),
                            activeTrack = activeTrack,
                            likedIds = likedIds,
                            onPlay = { t -> onPlayTrack(t, recentlyPlayed) },
                            onToggleLike = onToggleLike
                        )
                    }
                }

                // Recommended for You
                if (recommendations.isNotEmpty()) {
                    item {
                        CompactTrackSection(
                            title = "Recommended for You",
                            tracks = recommendations.take(6),
                            activeTrack = activeTrack,
                            likedIds = likedIds,
                            onPlay = { t -> onPlayTrack(t, recommendations) },
                            onToggleLike = onToggleLike
                        )
                    }
                }

                // Dynamic Playlist Sections (2-column GlassTrackCard grids)
                val labels = mapOf(
                    "trending" to "Today's biggest hits",
                    "hindi" to "Top Hindi Songs",
                    "english" to "Top English Songs",
                    "punjabi" to "Punjabi Hits",
                    "romantic" to "Romantic"
                )
                sections.forEach { (key, list) ->
                    if (list.isNotEmpty()) {
                        val heading = labels[key] ?: key.replaceFirstChar { it.uppercase() }
                        item(key = "header_$key") {
                            Text(
                                text = heading,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        val rows = list.take(8).chunked(2)
                        items(rows, key = { pair -> "row_${key}_${pair.first().videoId}" }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { track ->
                                    GlassTrackCard(
                                        track = track,
                                        isActive = track.videoId == activeTrack?.videoId,
                                        isLiked = track.videoId in likedIds,
                                        onPlay = { onPlayTrack(track, list) },
                                        onToggleLike = { onToggleLike(track) },
                                        onMoreClick = { onMoreTrack(track) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSpotlightCard(
    slide: Track,
    index: Int,
    total: Int,
    isLiked: Boolean,
    onSelectDot: (Int) -> Unit,
    onListen: () -> Unit,
    onToggleLike: () -> Unit
) {
    val thumbHaze = remember { HazeState() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = slide.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.45f) }),
            modifier = Modifier
                .matchParentSize()
                .blur(48.dp)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF101218).copy(alpha = 0.45f), Color(0xFF0E1016).copy(alpha = 0.82f))
                    )
                )
        )
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Trending New Hits · #${index + 1}",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = slide.title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 23.sp
            )
            Text(
                text = slide.channel,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                GlassPillButton(
                    hazeState = thumbHaze,
                    onClick = onListen,
                    tintAlpha = 0.3f,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text("Listen now", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                GlassPillButton(
                    hazeState = thumbHaze,
                    onClick = onToggleLike,
                    modifier = Modifier.size(40.dp),
                    contentPadding = PaddingValues(0.dp),
                    tintAlpha = 0.3f
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AsyncImage(
                model = slide.thumbnail,
                contentDescription = slide.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .hazeSource(thumbHaze)
                    .clickable(onClick = onListen)
            )

            if (total > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(total) { i ->
                        val active = i == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (active) 20.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) RelaxifyColors.BrandGreen else Color.White.copy(alpha = 0.25f))
                                .clickable { onSelectDot(i) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTrackSection(
    title: String,
    tracks: List<Track>,
    activeTrack: Track?,
    likedIds: Set<String>,
    onPlay: (Track) -> Unit,
    onToggleLike: (Track) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF14161D).copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tracks.forEach { t ->
                val isCur = t.videoId == activeTrack?.videoId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCur) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { onPlay(t) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        AsyncImage(
                            model = t.thumbnail,
                            contentDescription = t.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.28f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = t.title,
                            color = if (isCur) RelaxifyColors.BrandGreen else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = t.channel,
                            color = RelaxifyColors.TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (t.duration.isNotBlank()) {
                        Text(t.duration, color = RelaxifyColors.TextMuted, fontSize = 11.5.sp)
                    }
                    Icon(
                        imageVector = if (t.videoId in likedIds) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = Color.White.copy(alpha = if (t.videoId in likedIds) 1f else 0.6f),
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onToggleLike(t) }
                            .padding(4.dp)
                    )
                }
            }
        }
    }
}
