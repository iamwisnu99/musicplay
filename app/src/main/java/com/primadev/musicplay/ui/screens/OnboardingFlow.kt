package com.primadev.musicplay.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.primadev.musicplay.R
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

object OnboardingPrefs {
    private const val PREFS_NAME = "musicplay_onboarding_prefs"
    private const val KEY_COMPLETED = "onboarding_completed"

    fun isCompleted(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_COMPLETED, false)

    fun setCompleted(context: Context, completed: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_COMPLETED, completed)
            .apply()
    }
}

private enum class OnboardingMode {
    SPLASH,
    WELCOME,
    PERMISSIONS
}

@Composable
fun OnboardingFlow(
    audioPermission: String,
    alreadyCompleted: Boolean,
    hasAudioPermissionInitial: Boolean,
    onRequestLibraryReveal: () -> Unit,
    onFinish: (audioGranted: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val g = LocalGlassPalette.current

    val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var audioGranted by remember { mutableStateOf(hasAudioPermissionInitial) }
    var notifGranted by remember {
        mutableStateOf(
            if (needsNotificationPermission) isGranted(Manifest.permission.POST_NOTIFICATIONS)
            else true
        )
    }

    var audioAttempted by remember { mutableStateOf(false) }
    var notifAttempted by remember { mutableStateOf(false) }

    val audioPermanentlyDenied = !audioGranted && audioAttempted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, audioPermission)
    val notifPermanentlyDenied = needsNotificationPermission && !notifGranted && notifAttempted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            )

    val totalRequired = if (needsNotificationPermission) 2 else 1
    val grantedCount = (if (audioGranted) 1 else 0) +
            (if (needsNotificationPermission && notifGranted) 1 else 0)
    val allPermissionsGranted = grantedCount == totalRequired

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioAttempted = true
        audioGranted = granted
        if (granted) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifAttempted = true
        notifGranted = granted
        if (granted) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // Segarkan status izin saat user kembali dari halaman Pengaturan Aplikasi
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                audioGranted = isGranted(audioPermission)
                if (needsNotificationPermission) {
                    notifGranted = isGranted(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var mode by remember { mutableStateOf(OnboardingMode.SPLASH) }
    var isExiting by remember { mutableStateOf(false) }

    // Satu sumber gerak kontinu untuk seluruh koreografi Splash -> Welcome -> Perizinan -> Library
    val splashAppear = remember { Animatable(0f) }
    val splashMorph = remember { Animatable(0f) }
    val pageProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }
    val bridgePulse = remember { Animatable(0f) }

    fun finishToLibrary() {
        if (isExiting) return
        isExiting = true
        OnboardingPrefs.setCompleted(context, true)
        onRequestLibraryReveal()
        scope.launch {
            exitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 480,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
            )
            onFinish(audioGranted)
        }
    }

    fun navigateToPermissions() {
        if (mode == OnboardingMode.PERMISSIONS || isExiting) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        mode = OnboardingMode.PERMISSIONS
        scope.launch {
            launch {
                bridgePulse.snapTo(0f)
                bridgePulse.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 720,
                        easing = CubicBezierEasing(0.2f, 0.85f, 0.25f, 1f)
                    )
                )
            }
            pageProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 160f,
                    visibilityThreshold = 0.001f
                )
            )
        }
    }

    fun navigateBackToWelcome() {
        if (mode != OnboardingMode.PERMISSIONS || alreadyCompleted || isExiting) return
        mode = OnboardingMode.WELCOME
        scope.launch {
            pageProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 175f,
                    visibilityThreshold = 0.001f
                )
            )
        }
    }

    BackHandler(enabled = mode == OnboardingMode.PERMISSIONS && !alreadyCompleted && !isExiting) {
        navigateBackToWelcome()
    }

    LaunchedEffect(Unit) {
        splashAppear.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = 150f,
                visibilityThreshold = 0.001f
            )
        )
        delay(820L)

        when {
            alreadyCompleted && allPermissionsGranted -> {
                finishToLibrary()
            }

            alreadyCompleted && !allPermissionsGranted -> {
                // Izin sempat dicabut -> langsung morph dari splash ke halaman Perizinan
                mode = OnboardingMode.PERMISSIONS
                launch {
                    splashMorph.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 155f)
                    )
                }
                pageProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 155f)
                )
            }

            else -> {
                // Instalasi pertama -> morph mulus ke halaman tombol "Mulai"
                mode = OnboardingMode.WELCOME
                splashMorph.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 145f,
                        visibilityThreshold = 0.001f
                    )
                )
            }
        }
    }

    // Muat & jalankan animasi Lottie dari app/src/main/res/raw/musicplay_onboarding.json
    val lottieComposition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.musicplay_onboarding)
    )
    val lottieProgress by animateLottieCompositionAsState(
        composition = lottieComposition,
        iterations = LottieConstants.IterateForever,
        isPlaying = mode != OnboardingMode.PERMISSIONS
    )

    val infinite = rememberInfiniteTransition(label = "onboardingAmbient")
    val driftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "driftPhase"
    )
    val ripplePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_800, easing = CubicBezierEasing(0.25f, 0.8f, 0.35f, 1f)),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripplePhase"
    )
    val shimmerSweep by infinite.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerSweep"
    )

    val bgBase = if (g.isDark) Color(0xFF0A0F1A) else Color(0xFFF3F6FC)
    val glassSurface = if (g.isDark) {
        Color.White.copy(alpha = 0.075f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }
    val heroRimBrush = Brush.linearGradient(
        colors = listOf(g.rimTop, g.rimBottom.copy(alpha = 0.45f), g.rimTop.copy(alpha = 0.65f)),
        start = Offset.Zero,
        end = Offset(220f, 220f)
    )
    val heroFillBrush = Brush.linearGradient(
        colors = if (g.isDark) {
            listOf(
                Color.White.copy(alpha = 0.18f),
                g.accent.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.07f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.96f),
                g.accent.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.76f)
            )
        }
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val e = exitProgress.value
                alpha = 1f - e
                val s = 1f + 0.045f * e
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                drawRect(bgBase)
                val p = pageProgress.value
                val driftX = sin(driftPhase) * size.width * 0.05f
                val driftY = cos(driftPhase * 0.8f) * size.height * 0.035f

                // Aura kaca mengambang & bergeser halus mengikuti transisi halaman
                val orb1Center = Offset(
                    x = size.width * (0.28f + 0.44f * p) + driftX,
                    y = size.height * (0.26f - 0.06f * p) + driftY
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            g.auraA.copy(alpha = if (g.isDark) 0.55f else 0.45f),
                            Color.Transparent
                        ),
                        center = orb1Center,
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = orb1Center
                )

                val orb2Center = Offset(
                    x = size.width * (0.80f - 0.56f * p) - driftX,
                    y = size.height * (0.72f - 0.12f * p) - driftY
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            g.auraB.copy(alpha = if (g.isDark) 0.50f else 0.38f),
                            Color.Transparent
                        ),
                        center = orb2Center,
                        radius = size.width * 0.90f
                    ),
                    radius = size.width * 0.90f,
                    center = orb2Center
                )

                val orb3Center = Offset(
                    x = size.width * 0.5f,
                    y = size.height * (0.88f - 0.25f * p)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            g.accent.copy(alpha = if (g.isDark) 0.16f else 0.13f),
                            Color.Transparent
                        ),
                        center = orb3Center,
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = orb3Center
                )

                // Gelombang jembatan energi dari tombol "Mulai" menuju halaman Perizinan
                val bp = bridgePulse.value
                if (bp > 0.001f && bp < 0.999f) {
                    val pulseAlpha = sin(bp * Math.PI).toFloat() * 0.32f
                    val pulseOrigin = Offset(
                        x = size.width * 0.5f,
                        y = size.height * (0.88f - 0.42f * bp)
                    )
                    val pulseRadius = size.maxDimension * (0.08f + 0.72f * bp)
                    drawCircle(
                        color = g.accent.copy(alpha = pulseAlpha),
                        radius = pulseRadius,
                        center = pulseOrigin,
                        style = Stroke(width = (3.dp.toPx() * (1f - bp)).coerceAtLeast(1f))
                    )
                }
            }
    ) {
        val hPx = with(density) { maxHeight.toPx() }
        val baseOrbDp = 88.dp
        val baseOrbPx = with(density) { baseOrbDp.toPx() }
        val topSafeMarginPx = with(density) { 104.dp.toPx() }
        val heroTargetY = (hPx * 0.145f).coerceAtLeast(topSafeMarginPx)

        // Bar atas: tombol kembali (muncul halus di halaman Perizinan) + indikator 2 langkah morphing
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .graphicsLayer {
                    alpha = splashMorph.value.coerceIn(0f, 1f)
                }
        ) {
            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                if (!alreadyCompleted) {
                    IconButton(
                        onClick = ::navigateBackToWelcome,
                        enabled = mode == OnboardingMode.PERMISSIONS,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                val p = pageProgress.value.coerceIn(0f, 1f)
                                alpha = p
                                translationX = (-14f * (1f - p)).dp.toPx()
                            }
                            .clip(CircleShape)
                            .background(glassSurface)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = g.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (!alreadyCompleted) {
                // Indikator dua kapsul yang saling terhubung dan memanjang-menyusut sesuai pageProgress
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glassSurface.copy(alpha = if (g.isDark) 0.55f else 0.72f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    val p = pageProgress.value.coerceIn(0f, 1f)
                    val dot1Width = 22.dp - 14.dp * p
                    val dot2Width = 8.dp + 14.dp * p
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dot1Width)
                            .clip(CircleShape)
                            .background(g.accent.copy(alpha = 0.40f + 0.60f * (1f - p)))
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dot2Width)
                            .clip(CircleShape)
                            .background(g.accent.copy(alpha = 0.40f + 0.60f * p))
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Spacer(Modifier.size(40.dp))
        }

        // HERO EMBLEM TERHUBUNG (Splash -> Welcome -> Perizinan)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(baseOrbDp)
                .graphicsLayer {
                    val appear = splashAppear.value
                    val m = splashMorph.value
                    val p = pageProgress.value

                    val splashCenterY = hPx * 0.43f
                    val welcomeCenterY = hPx * 0.245f
                    val currentCenterY = lerp(
                        start = lerp(splashCenterY, welcomeCenterY, m),
                        stop = heroTargetY,
                        fraction = p
                    )

                    translationY = currentCenterY - baseOrbPx * 0.5f +
                            (1f - appear) * 28.dp.toPx()

                    val targetScale = lerp(
                        start = lerp(1.26f, 1.0f, m),
                        stop = 0.78f,
                        fraction = p
                    )
                    val entryPop = 0.80f + 0.20f * appear
                    scaleX = targetScale * entryPop
                    scaleY = targetScale * entryPop
                    alpha = appear.coerceIn(0f, 1f)
                }
        ) {
            // Riak air kaca konsentris lembut di sekeliling emblem
            Canvas(modifier = Modifier.size(164.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.28f
                val maxR = size.minDimension * 0.54f
                for (i in 0..1) {
                    val localPhase = (ripplePhase + i * 0.5f) % 1f
                    val r = baseR + (maxR - baseR) * localPhase
                    val a = (1f - localPhase) * (if (g.isDark) 0.28f else 0.22f)
                    drawCircle(
                        color = g.accent.copy(alpha = a),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }

            // Badan kaca Liquid Glass (muncul halus saat masuk Perizinan agar logo Lottie mengambang bersih)
            // Hapus baris graphicsLayer { alpha = ... } di bawah jika ingin bingkai kaca tetap tampil di belakang Lottie.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = pageProgress.value.coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(30.dp))
                    .background(heroFillBrush)
                    .border(1.dp, heroRimBrush, RoundedCornerShape(30.dp))
                    .drawBehind {
                        val offsetX = size.width * shimmerSweep
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (g.isDark) 0.18f else 0.36f),
                                    Color.Transparent
                                ),
                                start = Offset(offsetX - size.width * 0.35f, 0f),
                                end = Offset(offsetX + size.width * 0.35f, size.height)
                            )
                        )
                    }
            )

            val iconState = when {
                mode == OnboardingMode.PERMISSIONS && allPermissionsGranted -> 2
                mode == OnboardingMode.PERMISSIONS -> 1
                else -> 0
            }
            AnimatedContent(
                targetState = iconState,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.72f))
                        .togetherWith(
                            fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.72f)
                        )
                },
                label = "heroEmblemIcon"
            ) { state ->
                when (state) {
                    2 -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(42.dp)
                    )

                    1 -> Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = g.accent,
                        modifier = Modifier.size(42.dp)
                    )

                    else -> LottieAnimation(
                        composition = lottieComposition,
                        progress = { lottieProgress },
                        modifier = Modifier.size(88.dp)
                    )
                }
            }
        }

        // WORDMARK SPLASH MURNI (tampil sebentar saat aplikasi dibuka)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    val appear = splashAppear.value
                    val m = splashMorph.value
                    translationY = hPx * 0.56f + (1f - appear) * 16.dp.toPx() - m * 24.dp.toPx()
                    alpha = (appear * (1f - m * 1.4f)).coerceIn(0f, 1f)
                }
        ) {
            Text(
                text = "MusicPlay",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = g.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Suara bersih, tanpa batas.",
                style = MaterialTheme.typography.bodyMedium,
                color = g.textMuted
            )
        }

        // HALAMAN 1: WELCOME ("Mulai") — bergeser keluar ke kiri saat menuju Perizinan
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    val m = splashMorph.value
                    val p = pageProgress.value
                    translationY = hPx * 0.34f + (1f - m) * 28.dp.toPx()
                    translationX = -76.dp.toPx() * p
                    alpha = (m * (1f - p * 1.45f)).coerceIn(0f, 1f)
                }
        ) {
            Text(
                text = "MusicPlay",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                color = g.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Pemutar musik lokal bergaya kaca lembut yang ringan, jernih, dan siap menemani tiap lagu.",
                style = MaterialTheme.typography.bodyMedium,
                color = g.textMuted,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(28.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                WelcomeHighlightRow(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "Kualitas Hi-Res & Lossless",
                    subtitle = "Putar FLAC, WAV, MP3, hingga file audio hasil impor.",
                    surfaceColor = glassSurface
                )
                WelcomeHighlightRow(
                    icon = Icons.Rounded.Lyrics,
                    title = "Lirik Tersinkronisasi",
                    subtitle = "Sorotan real-time yang halus mengikuti ritme lagu.",
                    surfaceColor = glassSurface
                )
                WelcomeHighlightRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Aura Dinamis Liquid Glass",
                    subtitle = "Warna aplikasi dan notifikasi menyesuaikan sampul lagu.",
                    surfaceColor = glassSurface
                )
            }
        }

        // HALAMAN 2: PERIZINAN — masuk mulus dari kanan terhubung langsung dengan tombol "Mulai"
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    val p = pageProgress.value
                    translationY = heroTargetY + baseOrbPx * 0.62f + 16.dp.toPx()
                    translationX = 76.dp.toPx() * (1f - p)
                    alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                }
        ) {
            Text(
                text = "Aktifkan Izin",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = g.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ketuk setiap kartu di bawah untuk membuka dialog izin bawaan Android.",
                style = MaterialTheme.typography.bodyMedium,
                color = g.textMuted,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            Spacer(Modifier.height(22.dp))

            // Kartu 1: Izin Audio
            PermissionGlassCard(
                icon = Icons.Rounded.AudioFile,
                title = "Akses Musik & Audio",
                subtitle = if (audioPermanentlyDenied) {
                    "Izin ditolak permanen. Ketuk untuk membuka Pengaturan."
                } else {
                    "Memindai dan memutar seluruh file lagu di perangkatmu."
                },
                granted = audioGranted,
                permanentlyDenied = audioPermanentlyDenied,
                surfaceColor = glassSurface,
                modifier = Modifier.graphicsLayer {
                    val p = pageProgress.value
                    val stagger = ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)
                    translationY = (1f - stagger) * 18.dp.toPx()
                    alpha = stagger
                },
                onClick = {
                    if (audioGranted) return@PermissionGlassCard
                    if (audioPermanentlyDenied) {
                        context.openAppSettings()
                    } else {
                        audioLauncher.launch(audioPermission)
                    }
                }
            )

            if (needsNotificationPermission) {
                Spacer(Modifier.height(12.dp))

                // Kartu 2: Izin Notifikasi (Android 13+)
                PermissionGlassCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notifikasi Pemutaran",
                    subtitle = if (notifPermanentlyDenied) {
                        "Izin ditolak permanen. Ketuk untuk membuka Pengaturan."
                    } else {
                        "Menampilkan kontrol lagu, favorit, dan warna sampul di Notification Center."
                    },
                    granted = notifGranted,
                    permanentlyDenied = notifPermanentlyDenied,
                    surfaceColor = glassSurface,
                    modifier = Modifier.graphicsLayer {
                        val p = pageProgress.value
                        val stagger = ((p - 0.30f) / 0.70f).coerceIn(0f, 1f)
                        translationY = (1f - stagger) * 22.dp.toPx()
                        alpha = stagger
                    },
                    onClick = {
                        if (notifGranted) return@PermissionGlassCard
                        if (notifPermanentlyDenied) {
                            context.openAppSettings()
                        } else {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = if (allPermissionsGranted) {
                    "Semua izin sudah siap — selamat mendengarkan!"
                } else {
                    "Status izin: $grantedCount dari $totalRequired aktif"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (allPermissionsGranted) Color(0xFF10B981) else g.textMuted
            )
        }

        // TOMBOL KAPSUL BAWAH YANG TERUS TERTAMBAT & BERTRANSFORMASI ("Mulai" -> "Lanjutkan")
        val showBottomPill = mode != OnboardingMode.SPLASH
        val pillReady = mode == OnboardingMode.WELCOME || allPermissionsGranted
        val pillBg by animateColorAsState(
            targetValue = when {
                mode == OnboardingMode.PERMISSIONS && allPermissionsGranted -> Color(0xFF10B981)
                pillReady -> g.accent
                g.isDark -> Color.White.copy(alpha = 0.12f)
                else -> Color(0xFF0F172A).copy(alpha = 0.08f)
            },
            animationSpec = tween(durationMillis = 300),
            label = "onboardingPillBg"
        )
        val pillTextColor by animateColorAsState(
            targetValue = if (pillReady) Color.White else g.textMuted,
            animationSpec = tween(durationMillis = 250),
            label = "onboardingPillText"
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .graphicsLayer {
                    val m = splashMorph.value
                    alpha = m.coerceIn(0f, 1f)
                    translationY = (1f - m) * 44.dp.toPx()
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(pillBg)
                    .clickable(
                        enabled = showBottomPill && pillReady && !isExiting,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (mode == OnboardingMode.WELCOME) {
                            navigateToPermissions()
                        } else if (allPermissionsGranted) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            finishToLibrary()
                        }
                    }
            ) {
                val labelKey = when {
                    mode == OnboardingMode.WELCOME -> "MULAI"
                    allPermissionsGranted -> "LANJUT"
                    else -> "LOCKED_$grantedCount"
                }
                AnimatedContent(
                    targetState = labelKey,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.94f))
                            .togetherWith(fadeOut(tween(150)))
                    },
                    label = "pillLabelMorph"
                ) { key ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val text = when {
                            key == "MULAI" -> "Mulai"
                            key == "LANJUT" -> "Lanjutkan ke Musik"
                            else -> "Selesaikan Izin ($grantedCount/$totalRequired)"
                        }
                        Text(
                            text = text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillTextColor
                        )
                        if (key == "MULAI" || key == "LANJUT") {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = pillTextColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    surfaceColor: Color
) {
    val g = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(surfaceColor)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(g.accent.copy(alpha = if (g.isDark) 0.18f else 0.12f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = g.accent,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = g.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = g.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionGlassCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    permanentlyDenied: Boolean,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val g = LocalGlassPalette.current
    val successColor = Color(0xFF10B981)
    val cardBg by animateColorAsState(
        targetValue = if (granted) {
            successColor.copy(alpha = if (g.isDark) 0.16f else 0.12f)
        } else {
            surfaceColor
        },
        animationSpec = tween(260),
        label = "permCardBg"
    )
    val badgeBg by animateColorAsState(
        targetValue = when {
            granted -> successColor
            permanentlyDenied -> Color(0xFFF59E0B).copy(alpha = 0.18f)
            else -> g.accent.copy(alpha = if (g.isDark) 0.20f else 0.13f)
        },
        animationSpec = tween(240),
        label = "permBadgeBg"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .clickable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (granted) successColor.copy(alpha = 0.18f)
                    else g.accent.copy(alpha = if (g.isDark) 0.18f else 0.12f)
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) successColor else g.accent,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = g.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = g.textMuted,
                lineHeight = 18.sp
            )
        }

        Spacer(Modifier.width(10.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(badgeBg)
        ) {
            AnimatedContent(
                targetState = when {
                    granted -> 2
                    permanentlyDenied -> 1
                    else -> 0
                },
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.65f))
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "permStatusIcon"
            ) { state ->
                when (state) {
                    2 -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Diizinkan",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )

                    1 -> Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Buka Pengaturan",
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(17.dp)
                    )

                    else -> Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Minta Izin",
                        tint = g.accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun Context.openAppSettings() {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}
