package com.relaxify.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.relaxify.app.data.AppVersionInfo
import com.relaxify.app.data.RelaxifyApi
import com.relaxify.app.data.User
import com.relaxify.app.ui.components.GlassPillButton
import com.relaxify.app.ui.components.RelaxifyColors
import com.relaxify.app.ui.components.RelaxifyLogoBadge
import com.relaxify.app.ui.components.liquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

@Composable
fun LandingScreen(
    onEnter: () -> Unit,
    onSignIn: () -> Unit
) {
    val bgHaze = remember { HazeState() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RelaxifyColors.Background)
    ) {
        // Rich Music-Themed Ambient Aura (HazeSource for real-time frosted glass)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(bgHaze)
        ) {
            AmbientAuraOrb(
                color = RelaxifyColors.BrandGreen.copy(alpha = 0.24f),
                modifier = Modifier.offset(x = (-120).dp, y = (-100).dp).size(440.dp)
            )
            AmbientAuraOrb(
                color = Color(0xFF3B82F6).copy(alpha = 0.22f),
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 110.dp, y = 90.dp).size(420.dp)
            )
            AmbientAuraOrb(
                color = Color(0xFFA855F7).copy(alpha = 0.14f),
                modifier = Modifier.align(Alignment.Center).size(360.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Row + iOS Music Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    RelaxifyLogoBadge(modifier = Modifier.size(38.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Relaxify",
                        color = RelaxifyColors.BrandGreen,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp
                    )
                }
                Row(
                    modifier = Modifier
                        .liquidGlass(hazeState = bgHaze, shape = CircleShape, blurRadius = 14.dp, tintAlpha = 0.28f, elevation = 4.dp)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AnimatedEqualizerBars(barCount = 3, maxHeight = 11.dp, color = RelaxifyColors.BrandGreen)
                    Text(
                        text = "YOUTUBE MUSIC • LIQUID GLASS",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            // Hero Centerpiece
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 20.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AmbientAuraOrb(
                        color = RelaxifyColors.BrandGreen.copy(alpha = 0.36f),
                        modifier = Modifier.size(164.dp)
                    )
                    AnimatedAudioWaveOrb(hazeState = bgHaze)
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "Pure Music.\nZero Noise.",
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 39.sp,
                    letterSpacing = (-0.9).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Stream millions of tracks with iOS Liquid Glass, real-time synced lyrics, and smart Up Next radio.",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(22.dp))

                // Frosted Feature Cards with Music Accents
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp)
                ) {
                    LandingFeatureRow(
                        hazeState = bgHaze,
                        icon = Icons.Outlined.GraphicEq,
                        accent = RelaxifyColors.BrandGreen,
                        title = "YouTube Music Audio",
                        subtitle = "Studio tracks & Up Next radio with zero ad clutter"
                    )
                    LandingFeatureRow(
                        hazeState = bgHaze,
                        icon = Icons.Outlined.Lyrics,
                        accent = Color(0xFF60A5FA),
                        title = "Live Synced Lyrics",
                        subtitle = "Follow every beat in real time on Now Playing"
                    )
                    LandingFeatureRow(
                        hazeState = bgHaze,
                        icon = Icons.Outlined.Radio,
                        accent = Color(0xFFC084FC),
                        title = "Personal Library & Radio",
                        subtitle = "Sync liked songs and custom playlists anywhere"
                    )
                }
            }

            // Bottom iOS Actions
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .liquidGlass(
                            hazeState = bgHaze,
                            shape = CircleShape,
                            blurRadius = 18.dp,
                            tintAlpha = 0.22f,
                            borderAlphaTop = 0.42f,
                            elevation = 12.dp
                        )
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    RelaxifyColors.BrandGreen.copy(alpha = 0.26f),
                                    Color(0xFF10B981).copy(alpha = 0.16f)
                                )
                            )
                        )
                        .clickable(onClick = onEnter),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Text("Start Listening", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                GlassPillButton(
                    hazeState = bgHaze,
                    onClick = onSignIn,
                    tintAlpha = 0.42f,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Sign In / Create Account", color = Color.White.copy(alpha = 0.92f), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AmbientAuraOrb(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to color,
                0.42f to color.copy(alpha = color.alpha * 0.45f),
                0.75f to color.copy(alpha = color.alpha * 0.12f),
                1.0f to Color.Transparent
            )
        )
    }
}

@Composable
private fun AnimatedAudioWaveOrb(hazeState: HazeState) {
    val transition = rememberInfiniteTransition(label = "waveOrb")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbPulse"
    )

    Box(
        modifier = Modifier
            .size(116.dp)
            .graphicsLayer { scaleX = pulse; scaleY = pulse }
            .liquidGlass(
                hazeState = hazeState,
                shape = CircleShape,
                blurRadius = 22.dp,
                tintAlpha = 0.24f,
                borderAlphaTop = 0.40f,
                elevation = 16.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val w = size.width
            val h = size.height
            val cy = h / 2f

            // Outer subtle glass vinyl ring
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = size.minDimension / 2f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )

            // Smooth flowing dual harmonic sine waves (no boxy bars)
            val path1 = androidx.compose.ui.graphics.Path()
            val path2 = androidx.compose.ui.graphics.Path()
            val steps = 48
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = t * w
                val env = kotlin.math.sin(t * Math.PI).toFloat()
                val y1 = cy + kotlin.math.sin(t * 4.2f * Math.PI + phase).toFloat() * (h * 0.22f) * env
                val y2 = cy + kotlin.math.sin(t * 3.4f * Math.PI - phase * 1.2f).toFloat() * (h * 0.15f) * env
                if (i == 0) {
                    path1.moveTo(x, y1)
                    path2.moveTo(x, y2)
                } else {
                    path1.lineTo(x, y1)
                    path2.lineTo(x, y2)
                }
            }
            drawPath(
                path = path2,
                color = Color(0xFF1ED760).copy(alpha = 0.65f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.2.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
            drawPath(
                path = path1,
                color = Color.White.copy(alpha = 0.95f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
        }
    }
}

@Composable
private fun AnimatedEqualizerBars(
    barCount: Int = 4,
    maxHeight: androidx.compose.ui.unit.Dp = 24.dp,
    color: Color = Color.White
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val phases = List(barCount) { i ->
        transition.animateFloat(
            initialValue = 0.28f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 460 + i * 110, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eqBar$i"
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.height(maxHeight)
    ) {
        phases.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(maxHeight * frac.value)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun LandingFeatureRow(
    hazeState: HazeState,
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(20.dp), blurRadius = 18.dp, tintAlpha = 0.34f, elevation = 6.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(0.65.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.White.copy(alpha = 0.64f), fontSize = 11.5.sp)
        }
    }
}

@Composable
fun AuthScreen(
    api: RelaxifyApi,
    onAuthSuccess: (User) -> Unit,
    onBack: () -> Unit
) {
    val bgHaze = remember { HazeState() }
    var isSignUp by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (loading) return
        if (isSignUp && name.trim().isEmpty()) {
            error = "Please enter your name"
            return
        }
        if (email.trim().isEmpty() || !email.contains("@")) {
            error = "Please enter a valid email address"
            return
        }
        if (password.length < 6) {
            error = "Password must be at least 6 characters"
            return
        }
        loading = true
        error = null
        scope.launch {
            val mode = if (isSignUp) "signup" else "login"
            val res = api.auth(mode, name.trim(), email.trim(), password)
            loading = false
            res.onSuccess { onAuthSuccess(it) }
                .onFailure { error = it.message ?: "Authentication failed" }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RelaxifyColors.Background)
    ) {
        // Music-Themed Ambient Aura
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(bgHaze)
        ) {
            AmbientAuraOrb(
                color = RelaxifyColors.BrandGreen.copy(alpha = 0.26f),
                modifier = Modifier.offset(x = (-100).dp, y = (-30).dp).size(420.dp)
            )
            AmbientAuraOrb(
                color = Color(0xFF6366F1).copy(alpha = 0.24f),
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 100.dp, y = 50.dp).size(420.dp)
            )
            AmbientAuraOrb(
                color = Color(0xFF06B6D4).copy(alpha = 0.12f),
                modifier = Modifier.align(Alignment.CenterStart).offset(x = (-60).dp).size(300.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // Top Row: Frosted Back Button + Live Music Vibe Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassPillButton(
                    hazeState = bgHaze,
                    onClick = onBack,
                    modifier = Modifier.size(42.dp),
                    contentPadding = PaddingValues(0.dp),
                    tintAlpha = 0.34f
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Row(
                    modifier = Modifier
                        .liquidGlass(hazeState = bgHaze, shape = CircleShape, blurRadius = 14.dp, tintAlpha = 0.30f, elevation = 4.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AnimatedEqualizerBars(barCount = 3, maxHeight = 11.dp, color = RelaxifyColors.BrandGreen)
                    Text(
                        text = "RELAXIFY • HI-RES AUDIO",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .liquidGlass(hazeState = bgHaze, shape = RoundedCornerShape(30.dp), blurRadius = 22.dp, tintAlpha = 0.36f, borderAlphaTop = 0.32f, elevation = 18.dp)
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AmbientAuraOrb(
                        color = RelaxifyColors.BrandGreen.copy(alpha = 0.30f),
                        modifier = Modifier.size(86.dp)
                    )
                    RelaxifyLogoBadge(modifier = Modifier.size(50.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isSignUp) "Create Your Sound" else "Welcome Back",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isSignUp) "Sync your liked songs, playlists & Up Next vibe" else "Sign in to pick up right where the beat left off",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))

                // iOS Water-Droplet Sliding Toggle (GPU-accelerated, zero layout pass)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.65.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(4.dp)
                ) {
                    val tabWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { (maxWidth / 2).toPx() }
                    val targetPos = if (isSignUp) 1f else 0f
                    val animPos by animateFloatAsState(
                        targetValue = targetPos,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
                        label = "authTogglePos"
                    )
                    val velocityStretch = kotlin.math.abs(animPos - targetPos).coerceIn(0f, 1f)
                    val scaleX by animateFloatAsState(
                        targetValue = 1f + velocityStretch * 0.22f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 480f),
                        label = "authDropX"
                    )
                    val scaleY by animateFloatAsState(
                        targetValue = 1f - velocityStretch * 0.10f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 480f),
                        label = "authDropY"
                    )
                    Box(
                        modifier = Modifier
                            .width(maxWidth / 2)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = tabWidthPx * animPos
                                this.scaleX = scaleX
                                this.scaleY = scaleY
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.10f))
                                )
                            )
                            .border(0.65.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                    )
                    Row(modifier = Modifier.fillMaxSize()) {
                        listOf("Sign In" to false, "Sign Up" to true).forEach { (lbl, signUpVal) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) { isSignUp = signUpVal; error = null },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (isSignUp == signUpVal) Color.White else Color.White.copy(alpha = 0.6f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                AnimatedVisibility(
                    visible = isSignUp,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 440f)) + fadeIn(androidx.compose.animation.core.tween(180)),
                    exit = shrinkVertically(spring(dampingRatio = 0.85f, stiffness = 440f)) + fadeOut(androidx.compose.animation.core.tween(140))
                ) {
                    Column {
                        GlassInputField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "Full Name",
                            leadingIcon = Icons.Rounded.Person,
                            imeAction = ImeAction.Next
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }

                GlassInputField(
                    value = email,
                    onValueChange = { email = it },
                    placeholder = "Email address",
                    leadingIcon = Icons.Rounded.Email,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
                Spacer(Modifier.height(10.dp))
                GlassInputField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Password",
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = !showPassword,
                    imeAction = ImeAction.Done,
                    onDone = { submit() },
                    trailingIcon = {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(19.dp)
                                .clickable { showPassword = !showPassword }
                        )
                    }
                )

                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error!!, color = RelaxifyColors.Danger, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                }

                Spacer(Modifier.height(18.dp))
                GlassPillButton(
                    hazeState = bgHaze,
                    onClick = { submit() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    tintAlpha = 0.24f
                ) {
                    if (loading) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Text(
                            if (isSignUp) "Create Account" else "Sign In",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
    leadingIcon: ImageVector? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    onDone: (() -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.65.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(18.dp))
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, color = Color.White.copy(alpha = 0.4f), fontSize = 13.5.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (trailingIcon != null) {
            trailingIcon()
        }
    }
}

@Composable
fun UpdateRequiredScreen(
    info: AppVersionInfo,
    checking: Boolean,
    onRecheck: () -> Unit,
    hazeState: HazeState? = null,
    onDismiss: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (hazeState != null) 0.34f else 0.78f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { onDismiss?.invoke() }
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 330.dp)
                .liquidGlass(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(26.dp),
                    blurRadius = 28.dp,
                    tintAlpha = 0.28f,
                    borderAlphaTop = 0.34f,
                    elevation = 24.dp
                )
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {},
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Software Update",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Relaxify ${info.latestApkVersion} is available to download.",
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "What's new",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = info.message,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.align(Alignment.Start)
                )
            }

            // Full-width iOS Alert Action Stack
            androidx.compose.material3.HorizontalDivider(
                thickness = 0.5.dp,
                color = Color.White.copy(alpha = 0.16f)
            )
            if (info.apkUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Download Now",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                androidx.compose.material3.HorizontalDivider(
                    thickness = 0.5.dp,
                    color = Color.White.copy(alpha = 0.16f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable {
                        if (onDismiss != null) onDismiss() else onRecheck()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (onDismiss != null) "Remind Me Later" else if (checking) "Checking..." else "Check Again",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
