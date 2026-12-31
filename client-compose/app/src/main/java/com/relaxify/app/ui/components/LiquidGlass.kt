package com.relaxify.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relaxify.app.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

object RelaxifyColors {
    val Background = Color(0xFF0A0B0E)
    val Surface = Color(0xFF14161D)
    val BrandGreen = Color(0xFF1ED760)
    val TextPrimary = Color.White
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)
    val Danger = Color(0xFFF87171)
}

fun Modifier.liquidGlass(
    hazeState: HazeState?,
    shape: Shape = RoundedCornerShape(24.dp),
    blurRadius: Dp = 18.dp,
    tintAlpha: Float = 0.36f,
    borderAlphaTop: Float = 0.24f,
    borderAlphaBottom: Float = 0.06f,
    elevation: Dp = 10.dp
): Modifier {
    val base = this
        .shadow(elevation, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
        .clip(shape)

    val withBlur = if (hazeState != null) {
        base.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = Color(0xFF0E1016),
                tint = HazeTint(Color(0xFF101218).copy(alpha = tintAlpha)),
                blurRadius = blurRadius,
                noiseFactor = 0f
            )
        )
    } else {
        base.background(
            Brush.verticalGradient(
                listOf(
                    Color(0xFF1C2029).copy(alpha = (tintAlpha + 0.42f).coerceAtMost(0.90f)),
                    Color(0xFF101218).copy(alpha = (tintAlpha + 0.50f).coerceAtMost(0.94f))
                )
            )
        )
    }

    return withBlur.border(
        width = 0.65.dp,
        brush = Brush.verticalGradient(
            0f to Color.White.copy(alpha = borderAlphaTop),
            0.5f to Color.White.copy(alpha = 0.05f),
            1f to Color.White.copy(alpha = borderAlphaBottom)
        ),
        shape = shape
    )
}

@Composable
fun GlassPillButton(
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    tintAlpha: Float = 0.38f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .liquidGlass(hazeState = hazeState, shape = shape, tintAlpha = tintAlpha, elevation = 6.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun RelaxifyLogoBadge(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Image(
        painter = painterResource(id = R.drawable.relaxify_logo),
        contentDescription = "Relaxify",
        contentScale = ContentScale.Fit,
        modifier = modifier.clip(RoundedCornerShape(9.dp))
    )
}

@Composable
fun ObserveScrollCollapse(
    listState: LazyListState,
    onCollapseChanged: (Boolean) -> Unit
) {
    var prevIdx by remember { mutableIntStateOf(0) }
    var prevOffset by remember { mutableIntStateOf(0) }
    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        val idx = listState.firstVisibleItemIndex
        val off = listState.firstVisibleItemScrollOffset
        if (idx == 0 && off < 36) {
            onCollapseChanged(false)
        } else if (idx > prevIdx || (idx == prevIdx && off - prevOffset > 16)) {
            onCollapseChanged(true)
        } else if (idx < prevIdx || (idx == prevIdx && prevOffset - off > 16)) {
            onCollapseChanged(false)
        }
        prevIdx = idx
        prevOffset = off
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            if (isRefreshing || state.distanceFraction > 0.05f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                        .size(40.dp)
                        .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.30f, elevation = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        PullToRefreshDefaults.Indicator(
                            state = state,
                            isRefreshing = false,
                            containerColor = Color.Transparent,
                            color = Color.White
                        )
                    }
                }
            }
        },
        content = content
    )
}

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -300f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )
    return Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.05f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.05f)
        ),
        start = Offset(x, 0f),
        end = Offset(x + 320f, 180f)
    )
}

@Composable
fun ShimmerBox(
    brush: Brush,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun HomeSkeletonPlaceholder() {
    val brush = rememberShimmerBrush()
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Hero Spotlight Skeleton
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(0.65.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShimmerBox(brush, Modifier.width(140.dp).height(12.dp), CircleShape)
            ShimmerBox(brush, Modifier.fillMaxWidth(0.85f).height(20.dp))
            ShimmerBox(brush, Modifier.width(110.dp).height(12.dp), CircleShape)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShimmerBox(brush, Modifier.width(110.dp).height(38.dp), CircleShape)
                ShimmerBox(brush, Modifier.size(38.dp), CircleShape)
            }
            ShimmerBox(brush, Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(16.dp))
        }

        // Recently Played Skeleton
        SongRowsSkeleton(count = 4, brush = brush)

        // 2-Column Track Cards Skeleton
        GridSkeleton(rows = 2, brush = brush)
    }
}

@Composable
fun GridSkeleton(rows: Int = 3, brush: Brush = rememberShimmerBrush()) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(0.65.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                    ) {
                        ShimmerBox(brush, Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShimmerBox(brush, Modifier.fillMaxWidth(0.85f).height(13.dp))
                            ShimmerBox(brush, Modifier.fillMaxWidth(0.55f).height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResultsSkeleton(brush: Brush = rememberShimmerBrush()) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ShimmerBox(brush, Modifier.width(80.dp).height(14.dp), CircleShape)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ShimmerBox(brush, Modifier.size(72.dp), RoundedCornerShape(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(brush, Modifier.fillMaxWidth(0.75f).height(16.dp))
                ShimmerBox(brush, Modifier.fillMaxWidth(0.45f).height(12.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShimmerBox(brush, Modifier.weight(1f).height(44.dp), CircleShape)
            ShimmerBox(brush, Modifier.weight(1f).height(44.dp), CircleShape)
        }
        SongRowsSkeleton(count = 5, brush = brush)
    }
}

@Composable
fun SongRowsSkeleton(count: Int = 5, brush: Brush = rememberShimmerBrush()) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShimmerBox(brush, Modifier.size(48.dp), RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShimmerBox(brush, Modifier.fillMaxWidth(0.72f).height(13.dp))
                    ShimmerBox(brush, Modifier.fillMaxWidth(0.42f).height(10.dp))
                }
                ShimmerBox(brush, Modifier.width(32.dp).height(10.dp), CircleShape)
            }
        }
    }
}

@Composable
fun GlassConfirmDialog(
    hazeState: HazeState?,
    title: String,
    message: String,
    confirmText: String = "Delete",
    cancelText: String = "Cancel",
    confirmDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (hazeState != null) 0.34f else 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 310.dp)
                .liquidGlass(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 28.dp,
                    tintAlpha = 0.28f,
                    borderAlphaTop = 0.34f,
                    elevation = 24.dp
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.16f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = confirmText,
                    color = if (confirmDestructive) RelaxifyColors.Danger else Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.16f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = cancelText,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
