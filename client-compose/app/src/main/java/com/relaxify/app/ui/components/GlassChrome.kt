package com.relaxify.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import coil3.compose.AsyncImage
import com.relaxify.app.data.Track
import com.relaxify.app.data.User
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector
)

val RELAXIFY_TABS = listOf(
    NavTab("/", "Home", Icons.Outlined.Home, Icons.Rounded.Home),
    NavTab("/radio", "Radio", Icons.Rounded.Sensors, Icons.Rounded.Sensors),
    NavTab("/artists", "Artists", Icons.Outlined.Mic, Icons.Rounded.Mic),
    NavTab("/trends", "Trends", Icons.Outlined.LocalFireDepartment, Icons.Rounded.LocalFireDepartment),
    NavTab("/liked", "Library", Icons.Outlined.FavoriteBorder, Icons.Rounded.Favorite)
)

@Composable
fun GlassTopBar(
    hazeState: HazeState,
    user: User?,
    accountMenuOpen: Boolean,
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onCloseSearch: () -> Unit,
    onToggleAccountMenu: () -> Unit,
    onLogoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            delay(60)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        } else {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = Color(0xFF0A0B0E),
                    tint = HazeTint(Color(0xFF0E1016).copy(alpha = 0.48f)),
                    blurRadius = 22.dp
                )
            ) {
                progressive = HazeProgressive.verticalGradient(
                    startIntensity = 1f,
                    endIntensity = 0f
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AnimatedContent(
            targetState = searchOpen,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f))) togetherWith
                    (fadeOut(tween(150)) + scaleOut(targetScale = 0.94f))
            },
            label = "topbarSearch"
        ) { isSearch ->
            if (isSearch) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 20.dp, tintAlpha = 0.42f, elevation = 8.dp)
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
                            Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 14.sp, lineHeight = 18.sp),
                                cursorBrush = SolidColor(Color.White),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    focusManager.clearFocus(force = true)
                                    keyboard?.hide()
                                    onSearchSubmit()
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
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                "Songs, artists, albums...",
                                                color = Color.White.copy(alpha = 0.42f),
                                                fontSize = 14.sp,
                                                maxLines = 1
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    "Clear",
                                    tint = Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(18.dp).clickable {
                                        onSearchQueryChange("")
                                        runCatching { focusRequester.requestFocus() }
                                        keyboard?.show()
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = "Cancel",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                                onCloseSearch()
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onLogoClick
                        )
                    ) {
                        RelaxifyLogoBadge(modifier = Modifier.size(32.dp))
                        Text(
                            text = "Relaxify",
                            color = RelaxifyColors.BrandGreen,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        )
                    }

                    if (user != null) {
                        Row(
                            modifier = Modifier
                                .liquidGlass(hazeState = hazeState, shape = CircleShape, tintAlpha = 0.4f, elevation = 6.dp)
                                .clickable(onClick = onToggleAccountMenu)
                                .padding(start = 5.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = user.name.firstOrNull()?.uppercase() ?: "U",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(
                                imageVector = if (accountMenuOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Account",
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassAccountPopup(
    visible: Boolean,
    hazeState: HazeState,
    user: User,
    onDismiss: () -> Unit,
    onManageAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    if (!visible) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .padding(top = 58.dp, end = 14.dp),
        contentAlignment = Alignment.TopEnd
    ) {
        Column(
            modifier = Modifier
                .width(248.dp)
                .liquidGlass(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(20.dp),
                    blurRadius = 24.dp,
                    tintAlpha = 0.44f,
                    elevation = 16.dp
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user.name.firstOrNull()?.uppercase() ?: "U",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.name,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.email,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = Color.White.copy(alpha = 0.1f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onManageAccount)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.ManageAccounts, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                Text("Manage Account", color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onSignOut)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Logout, null, tint = RelaxifyColors.Danger, modifier = Modifier.size(18.dp))
                Text("Sign Out", color = RelaxifyColors.Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun GlassBottomDock(
    hazeState: HazeState,
    activeIndex: Int,
    collapsed: Boolean,
    activeTrack: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onSelectTab: (Int) -> Unit,
    onExpandNav: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isInlineCollapsed = collapsed && activeTrack != null

    AnimatedContent(
        targetState = isInlineCollapsed,
        contentAlignment = Alignment.BottomCenter,
        transitionSpec = {
            val enter = if (!targetState) {
                fadeIn(tween(180)) +
                    slideInVertically(spring(dampingRatio = 0.80f, stiffness = 420f)) { it / 4 } +
                    scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f))
            } else {
                fadeIn(tween(170)) +
                    slideInVertically(spring(dampingRatio = 0.82f, stiffness = 440f)) { -it / 5 } +
                    scaleIn(initialScale = 0.95f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f))
            }
            // Fast 85ms exit avoids overlapping double Haze blurs during morph
            val exit = fadeOut(tween(85))
            (enter togetherWith exit).using(
                SizeTransform(clip = false) { _, _ ->
                    spring(dampingRatio = 0.82f, stiffness = 440f)
                }
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        label = "bottomDockMorph"
    ) { inlineMode ->
        if (inlineMode && activeTrack != null) {
            // BitChord Scroll-Aligned Single Row: [54dp Active Tab Circle] + [Dynamic Compact Mini-Player] + [54dp Search Circle]
            val tab = RELAXIFY_TABS[activeIndex.coerceIn(0, RELAXIFY_TABS.lastIndex)]
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.24f, elevation = 10.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onExpandNav
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(tab.activeIcon, tab.label, tint = Color.White, modifier = Modifier.size(22.dp))
                }

                // Compact inline Mini-Player Pill
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.22f, elevation = 12.dp)
                        .clickable(onClick = onOpenFullPlayer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(start = 7.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AsyncImage(
                            model = activeTrack.thumbnail,
                            contentDescription = activeTrack.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTrack.title,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeTrack.channel,
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .background(Color.White.copy(alpha = 0.9f))
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.24f, elevation = 10.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenSearch
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        } else {
            // Expanded Stacked Layout: [Mini-Player Pill] above [5-Tab Nav Pill] + [Search Circle]
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeTrack != null) {
                    GlassMiniPlayer(
                        hazeState = hazeState,
                        track = activeTrack,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        progress = progress,
                        onOpenFullPlayer = onOpenFullPlayer,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        modifier = Modifier.padding(horizontal = 0.dp)
                    )
                }
                GlassBottomNavBar(
                    hazeState = hazeState,
                    activeIndex = activeIndex,
                    collapsed = collapsed,
                    onSelectTab = onSelectTab,
                    onExpandNav = onExpandNav,
                    onOpenSearch = onOpenSearch,
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
            }
        }
    }
}

@Composable
fun GlassBottomNavBar(
    hazeState: HazeState,
    activeIndex: Int,
    collapsed: Boolean,
    onSelectTab: (Int) -> Unit,
    onExpandNav: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pillWidthPx by remember { mutableIntStateOf(0) }
    var dragIndex by remember { mutableStateOf<Float?>(null) }

    val targetIdx = dragIndex ?: activeIndex.toFloat()
    val animatedIdx by animateFloatAsState(
        targetValue = targetIdx,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 440f),
        label = "droplet"
    )
    val velocityStretch = kotlin.math.abs(animatedIdx - targetIdx).coerceIn(0f, 1f)
    val dropletScaleX by animateFloatAsState(
        targetValue = if (dragIndex != null) 1.24f else (1f + velocityStretch * 0.38f),
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f),
        label = "dropletStretchX"
    )
    val dropletScaleY by animateFloatAsState(
        targetValue = if (dragIndex != null) 0.86f else (1f - velocityStretch * 0.16f),
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f),
        label = "dropletStretchY"
    )
    val collapseFraction by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 360f),
        label = "pillCollapseFraction"
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val searchSlotWidth = 64.dp
        val expandedPillWidth = (maxWidth - searchSlotWidth).coerceAtLeast(140.dp)
        val collapsedPillWidth = 54.dp
        val currentPillWidth = expandedPillWidth + (collapsedPillWidth - expandedPillWidth) * collapseFraction
        val currentPillHeight = 56.dp - (2.dp * collapseFraction)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(currentPillWidth)
                    .height(currentPillHeight)
                    .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.36f, elevation = 10.dp)
                    .onSizeChanged { pillWidthPx = it.width }
                    .pointerInput(collapsed) {
                        if (collapsed) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val idx = (dragIndex ?: activeIndex.toFloat()).roundToInt().coerceIn(0, RELAXIFY_TABS.lastIndex)
                                dragIndex = null
                                onSelectTab(idx)
                            },
                            onDragCancel = { dragIndex = null }
                        ) { change, _ ->
                            change.consume()
                            if (pillWidthPx > 0) {
                                val pct = ((change.position.x / pillWidthPx) * RELAXIFY_TABS.size - 0.5f)
                                    .coerceIn(0f, (RELAXIFY_TABS.size - 1).toFloat())
                                dragIndex = pct
                            }
                        }
                    }
                    .padding(4.dp)
            ) {
                AnimatedContent(
                    targetState = collapsed,
                    transitionSpec = {
                        (fadeIn(tween(200)) + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f))) togetherWith
                            (fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)))
                    },
                    label = "navPillInnerMorph"
                ) { isCollapsed ->
                    if (isCollapsed) {
                        val tab = RELAXIFY_TABS[activeIndex.coerceIn(0, RELAXIFY_TABS.lastIndex)]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onExpandNav
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tab.activeIcon, tab.label, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val tabWidth = maxWidth / RELAXIFY_TABS.size
                    val tabWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { tabWidth.toPx() }

                    // iOS / WhatsApp Liquid Water-Droplet Bubble (GPU-only translationX + scale, zero layout passes)
                    Box(
                        modifier = Modifier
                            .width(tabWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = tabWidthPx * animatedIdx
                                scaleX = dropletScaleX
                                scaleY = dropletScaleY
                            }
                            .clip(CircleShape)
                            .hazeEffect(
                                state = hazeState,
                                style = HazeStyle(
                                    backgroundColor = Color(0xFF141822),
                                    tint = HazeTint(Color.White.copy(alpha = 0.12f)),
                                    blurRadius = 6.dp
                                )
                            )
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = 0.26f),
                                    0.45f to Color.White.copy(alpha = 0.06f),
                                    1f to Color.White.copy(alpha = 0.12f)
                                )
                            )
                            .border(
                                0.75.dp,
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = 0.48f),
                                    0.5f to Color.White.copy(alpha = 0.10f),
                                    1f to Color.White.copy(alpha = 0.26f)
                                ),
                                CircleShape
                            )
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        RELAXIFY_TABS.forEachIndexed { idx, tab ->
                            val selected = idx == activeIndex
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectTab(idx) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.activeIcon else tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) Color.White else Color.White.copy(alpha = 0.58f),
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = tab.label,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.58f),
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                        }
                    }
                }
            }
        }

        // Floating Search Circle (symmetrical 54dp)
        Box(
            modifier = Modifier
                .size(54.dp)
                .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.36f, elevation = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenSearch
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(22.dp))
        }
        }
    }
}

@Composable
fun GlassMiniPlayer(
    hazeState: HazeState,
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onOpenFullPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .liquidGlass(hazeState = hazeState, shape = CircleShape, blurRadius = 18.dp, tintAlpha = 0.36f, elevation = 12.dp)
            .clickable(onClick = onOpenFullPlayer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 8.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.channel,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onNext)
                    .padding(2.dp)
            )
        }

        // Bottom progress indicator
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(Color.White.copy(alpha = 0.86f))
            )
        }
    }
}

@Composable
fun GlassTrackCard(
    track: Track,
    isActive: Boolean,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.05f), Color(0xFF14161D).copy(alpha = 0.88f))
                )
            )
            .border(
                width = 0.65.dp,
                color = if (isActive) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onPlay)
    ) {
        val thumbHaze = remember { HazeState() }
        val thumbGlassStyle = remember {
            HazeStyle(
                backgroundColor = Color.Black,
                tint = HazeTint(Color.Black.copy(alpha = 0.24f)),
                blurRadius = 12.dp,
                noiseFactor = 0f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
        ) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().hazeSource(thumbHaze)
            )

            // Real-time frosted glass 3-dot button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .hazeEffect(state = thumbHaze, style = thumbGlassStyle)
                    .border(0.65.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable(onClick = onMoreClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MoreVert, "More", tint = Color.White, modifier = Modifier.size(16.dp))
            }

            // Real-time frosted glass Play button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .hazeEffect(state = thumbHaze, style = thumbGlassStyle)
                    .border(0.65.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(18.dp))
            }

            // Real-time frosted glass Like button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .hazeEffect(state = thumbHaze, style = thumbGlassStyle)
                    .border(0.65.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable(onClick = onToggleLike),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = track.title,
                color = if (isActive) RelaxifyColors.BrandGreen else Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = track.channel,
                    color = RelaxifyColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (track.duration.isNotBlank()) {
                    Text(
                        text = track.duration,
                        color = RelaxifyColors.TextMuted,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }
    }
}
