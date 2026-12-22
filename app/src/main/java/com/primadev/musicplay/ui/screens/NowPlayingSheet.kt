package com.primadev.musicplay.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primadev.musicplay.data.LoadedLyrics
import com.primadev.musicplay.data.LrcRepository
import com.primadev.musicplay.data.MediaStoreScanner
import com.primadev.musicplay.data.Track
import com.primadev.musicplay.data.TrackDetails
import com.primadev.musicplay.data.formatDuration
import com.primadev.musicplay.data.rememberAlbumArtwork
import com.primadev.musicplay.playback.PlayerUiState
import com.primadev.musicplay.playback.RepeatModeUi
import com.primadev.musicplay.ui.components.ArtworkThumb
import com.primadev.musicplay.ui.components.LiquidProgressBar
import com.primadev.musicplay.ui.components.NowPlayingOptionsSheet
import com.primadev.musicplay.ui.components.OptionsPage
import com.primadev.musicplay.ui.components.SyncedLyricsView
import com.primadev.musicplay.ui.theme.DynamicAuraState
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import com.primadev.musicplay.ui.theme.liquidGlass
import com.primadev.musicplay.ui.theme.smoothAuraBrush
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DISMISS_PROGRESS_THRESHOLD = 0.22f
private const val ISLAND_SPLIT = 0.42f
private const val QUEUE_HALF_DETENT = 0.56f

private class AuraBrushCache {
    var width: Float = -1f
    var height: Float = -1f
    var primary: Color = Color.Unspecified
    var secondary: Color = Color.Unspecified
    var tertiary: Color = Color.Unspecified
    var canvas: Color = Color.Unspecified
    var isDark: Boolean = false
    var b1: Brush? = null
    var b2: Brush? = null
    var b3: Brush? = null
    var vignette: Brush? = null
    var halo: Brush? = null
    var haloRadius: Float = -1f
    var haloCenter: Offset = Offset.Zero
}

private fun lerpNP(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun smoothStepNP(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
fun NowPlayingSheet(
    state: PlayerUiState,
    isFavorite: Boolean,
    sheetProgress: Animatable<Float, AnimationVector1D>,
    onDismiss: () -> Unit,
    onDismissWithVelocity: (Float) -> Unit = { onDismiss() },
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onShowToast: (String) -> Unit = {},
    auraState: DynamicAuraState? = null,
    modifier: Modifier = Modifier
) {
    val track = state.currentTrack ?: return
    val g = LocalGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    // Sesuaikan nama properti jika di PlayerUiState.kt berbeda (misalnya queueTracks / currentQueueIndex)
    val queueTracks = state.queue
    val currentQueueIndex = state.currentIndex

    val dismissVelocityPx = with(density) { 420.dp.toPx() }
    val cancelVelocityPx = with(density) { 300.dp.toPx() }
    val queueVelocityPx = with(density) { 380.dp.toPx() }
    val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    // Parameter morphing ke MiniPlayerBar kiri bawah
    val dockPadHorizontalPx = with(density) { 16.dp.toPx() }
    val dockPadBottomPx = with(density) { 10.dp.toPx() }
    val dockHeightPx = with(density) { 64.dp.toPx() }
    val dockGapPx = with(density) { 10.dp.toPx() }
    val coverInsetPx = with(density) { 10.dp.toPx() }
    val coverSizePx = with(density) { 44.dp.toPx() }
    val pillRadiusMaxPx = with(density) { 32.dp.toPx() }
    val fallbackHorizontalPadPx = with(density) { 48.dp.toPx() }

    // Parameter geometris untuk cover saat Bottom Sheet Antrean terbuka (Half -> Expanded)
    val compactTopOffsetPx = with(density) { 10.dp.toPx() }
    val compactHeaderHeightPx = with(density) { 74.dp.toPx() }
    val compactCoverSizePx = with(density) { 50.dp.toPx() }
    val compactCoverLeftPx = with(density) { 20.dp.toPx() }
    val halfCoverTopOffsetPx = with(density) { 16.dp.toPx() }
    val halfCoverReservedBottomPx = with(density) { 96.dp.toPx() }
    val halfCoverMinPx = with(density) { 78.dp.toPx() }
    val halfCoverMaxPx = with(density) { 156.dp.toPx() }
    val minQueueSpanPx = with(density) { 120.dp.toPx() }
    val sheetCornerRadiusPx = with(density) { 28.dp.toPx() }

    var sheetWidthPx by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(1f) }
    var rootOffsetInWindow by remember { mutableStateOf(Offset.Zero) }
    var artWindowRect by remember { mutableStateOf(Rect.Zero) }
    var crossedDismissThreshold by remember { mutableStateOf(false) }
    var bottomControlsHeightPx by remember { mutableFloatStateOf(with(density) { 164.dp.toPx() }) }

    val morphPath = remember { Path() }
    val auraCache = remember { AuraBrushCache() }
    val heroCornerShapes = remember { Array(51) { RoundedCornerShape(percent = it) } }

    val artwork = rememberAlbumArtwork(track, targetSizePx = 720)
    var details by remember(track.id) { mutableStateOf(TrackDetails()) }
    var loadedLyrics by remember(track.id) { mutableStateOf<LoadedLyrics?>(null) }
    var isLyricsLoading by remember(track.id) { mutableStateOf(true) }

    LaunchedEffect(track.id) {
        details = MediaStoreScanner.extractTrackDetails(context, track.contentUri)
        isLyricsLoading = true
        loadedLyrics = LrcRepository.loadLyricsForTrack(context, track)
        isLyricsLoading = false
    }

    var showLyrics by remember { mutableStateOf(false) }
    var showLrcTools by remember { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    var showOptionsSheet by remember { mutableStateOf(false) }
    var optionsInitialPage by remember { mutableStateOf(OptionsPage.MAIN) }

    // State animasi Dynamic Island lirik (0f -> 0.42f -> 1f)
    val islandProgress = remember { Animatable(0f) }

    // State animasi Bottom Sheet Antrean (0f = tutup, 0.56f = setengah, 1f = penuh di bawah status bar)
    val queueProgress = remember { Animatable(0f) }
    val queueListState = rememberLazyListState()

    LaunchedEffect(showLyrics) {
        if (showLyrics) {
            if (islandProgress.value < ISLAND_SPLIT) {
                val remainDrop = ((ISLAND_SPLIT - islandProgress.value) / ISLAND_SPLIT).coerceIn(0f, 1f)
                islandProgress.animateTo(
                    targetValue = ISLAND_SPLIT,
                    animationSpec = tween(
                        durationMillis = (380 * remainDrop).roundToInt().coerceAtLeast(120),
                        easing = CubicBezierEasing(0.20f, 0.95f, 0.30f, 1f)
                    )
                )
                delay(45L)
            }
            val remainExpand = ((1f - islandProgress.value) / (1f - ISLAND_SPLIT)).coerceIn(0f, 1f)
            islandProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (560 * remainExpand).roundToInt().coerceAtLeast(140),
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
            )
        } else {
            showLrcTools = false
            if (islandProgress.value > ISLAND_SPLIT) {
                val remainCollapse = ((islandProgress.value - ISLAND_SPLIT) / (1f - ISLAND_SPLIT)).coerceIn(0f, 1f)
                islandProgress.animateTo(
                    targetValue = ISLAND_SPLIT,
                    animationSpec = tween(
                        durationMillis = (430 * remainCollapse).roundToInt().coerceAtLeast(120),
                        easing = CubicBezierEasing(0.42f, 0f, 0.22f, 1f)
                    )
                )
                delay(35L)
            }
            if (islandProgress.value > 0.001f) {
                val remainHide = (islandProgress.value / ISLAND_SPLIT).coerceIn(0f, 1f)
                islandProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = (360 * remainHide).roundToInt().coerceAtLeast(120),
                        easing = CubicBezierEasing(0.45f, 0f, 0.85f, 0.55f)
                    )
                )
            }
        }
    }

    val isLyricsMounted by remember {
        derivedStateOf { showLyrics || islandProgress.value > 0.001f }
    }
    val isQueueMounted by remember {
        derivedStateOf { queueProgress.value > 0.001f }
    }
    val isQueueOpen by remember {
        derivedStateOf { queueProgress.value > 0.04f }
    }
    val showNormalControls by remember {
        derivedStateOf { islandProgress.value < 0.30f && queueProgress.value < 0.26f }
    }
    val isHeroArtworkVisible by remember {
        derivedStateOf { islandProgress.value < 0.29f }
    }

    fun openQueueSheet() {
        if (showLyrics) showLyrics = false
        scope.launch {
            queueProgress.animateTo(
                targetValue = QUEUE_HALF_DETENT,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 140f,
                    visibilityThreshold = 0.0005f
                )
            )
        }
    }

    fun closeQueueSheet() {
        scope.launch {
            queueProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 140f,
                    visibilityThreshold = 0.0005f
                )
            )
        }
    }

    LaunchedEffect(isQueueOpen, currentQueueIndex) {
        if (isQueueOpen && currentQueueIndex in queueTracks.indices) {
            val targetIdx = (currentQueueIndex - 1).coerceAtLeast(0)
            queueListState.animateScrollToItem(targetIdx)
        }
    }

    BackHandler(enabled = showLyrics && !showOptionsSheet) {
        showLyrics = false
    }
    BackHandler(enabled = isQueueOpen && !showOptionsSheet) {
        closeQueueSheet()
    }

    fun safeHeight(): Float = sheetHeightPx.coerceAtLeast(1f)

    fun queueSheetTopExpandedPx(): Float = statusTopPx + compactHeaderHeightPx

    fun queueSheetTopHalfPx(fullH: Float): Float =
        (fullH * 0.40f).coerceAtLeast(queueSheetTopExpandedPx() + minQueueSpanPx)

    fun computeQueueSheetTop(fullH: Float, q: Float): Float {
        val topHalf = queueSheetTopHalfPx(fullH)
        val topExp = queueSheetTopExpandedPx()
        return if (q <= QUEUE_HALF_DETENT) {
            val t = (q / QUEUE_HALF_DETENT).coerceIn(0f, 1f)
            lerpNP(fullH, topHalf, t)
        } else {
            val t = ((q - QUEUE_HALF_DETENT) / (1f - QUEUE_HALF_DETENT)).coerceIn(0f, 1f)
            lerpNP(topHalf, topExp, t)
        }
    }

    fun applyDismissDrag(deltaPx: Float): Float {
        val h = safeHeight()
        val currentPx = sheetProgress.value * h
        val nextPx = (currentPx + deltaPx).coerceIn(0f, h)
        val consumedPx = nextPx - currentPx
        if (consumedPx != 0f) {
            val nextProgress = nextPx / h
            val isPast = nextProgress >= DISMISS_PROGRESS_THRESHOLD
            if (isPast != crossedDismissThreshold) {
                crossedDismissThreshold = isPast
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                sheetProgress.snapTo(nextProgress)
            }
        }
        return consumedPx
    }

    fun applyQueueDrag(deltaPx: Float): Float {
        val h = safeHeight()
        val topHalf = queueSheetTopHalfPx(h)
        val topExp = queueSheetTopExpandedPx()
        val curTop = computeQueueSheetTop(h, queueProgress.value)
        val targetTop = (curTop + deltaPx).coerceIn(topExp, h)
        val consumed = targetTop - curTop
        if (consumed != 0f) {
            val nextQ = if (targetTop >= topHalf) {
                val span = (h - topHalf).coerceAtLeast(1f)
                ((h - targetTop) / span) * QUEUE_HALF_DETENT
            } else {
                val span = (topHalf - topExp).coerceAtLeast(1f)
                QUEUE_HALF_DETENT + ((topHalf - targetTop) / span) * (1f - QUEUE_HALF_DETENT)
            }.coerceIn(0f, 1f)
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                queueProgress.snapTo(nextQ)
            }
        }
        return consumed
    }

    fun applyVerticalDrag(deltaPx: Float): Float {
        if (sheetProgress.value > 0.001f) {
            return applyDismissDrag(deltaPx)
        }
        if (queueProgress.value > 0.001f) {
            return applyQueueDrag(deltaPx)
        }
        return if (deltaPx > 0f) {
            applyDismissDrag(deltaPx)
        } else if (!showLyrics && !isLyricsMounted) {
            applyQueueDrag(deltaPx)
        } else {
            0f
        }
    }

    fun settleSheet(velocityPxPerSec: Float) {
        val progress = sheetProgress.value
        val shouldDismiss = when {
            velocityPxPerSec < -cancelVelocityPx -> false
            velocityPxPerSec > dismissVelocityPx && progress > 0.02f -> true
            else -> progress >= DISMISS_PROGRESS_THRESHOLD
        }
        crossedDismissThreshold = false
        if (shouldDismiss) {
            val normalizedVelocity = (velocityPxPerSec / safeHeight()).coerceIn(0f, 5.5f)
            onDismissWithVelocity(normalizedVelocity)
        } else if (progress > 0.001f) {
            scope.launch {
                sheetProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = 115f,
                        visibilityThreshold = 0.0005f
                    ),
                    initialVelocity = (velocityPxPerSec / safeHeight()).coerceIn(-4.5f, 4.5f)
                )
            }
        }
    }

    fun settleQueue(velocityPxPerSec: Float) {
        val q = queueProgress.value
        val targetQ = when {
            velocityPxPerSec < -queueVelocityPx * 1.9f -> 1f
            velocityPxPerSec < -queueVelocityPx -> if (q < QUEUE_HALF_DETENT - 0.04f) QUEUE_HALF_DETENT else 1f
            velocityPxPerSec > queueVelocityPx * 1.9f -> 0f
            velocityPxPerSec > queueVelocityPx -> if (q > QUEUE_HALF_DETENT + 0.08f) QUEUE_HALF_DETENT else 0f
            q < QUEUE_HALF_DETENT * 0.44f -> 0f
            q < (QUEUE_HALF_DETENT + 1f) * 0.5f -> QUEUE_HALF_DETENT
            else -> 1f
        }
        scope.launch {
            queueProgress.animateTo(
                targetValue = targetQ,
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = 140f,
                    visibilityThreshold = 0.0005f
                ),
                initialVelocity = (-velocityPxPerSec / safeHeight()).coerceIn(-4.5f, 4.5f)
            )
        }
    }

    fun settleVerticalDrag(velocityPxPerSec: Float) {
        if (sheetProgress.value > 0.001f) {
            settleSheet(velocityPxPerSec)
        } else if (queueProgress.value > 0.001f) {
            settleQueue(velocityPxPerSec)
        }
    }

    val currentApplyVertical by rememberUpdatedState(::applyVerticalDrag)
    val currentSettleVertical by rememberUpdatedState(::settleVerticalDrag)
    val currentApplyQueueDrag by rememberUpdatedState(::applyQueueDrag)
    val currentSettleQueue by rememberUpdatedState(::settleQueue)

    val queueNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f && queueProgress.value < 0.999f) {
                    return Offset(0f, currentApplyQueueDrag(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f && queueProgress.value > 0f) {
                    return Offset(0f, currentApplyQueueDrag(available.y))
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (queueProgress.value in 0.001f..0.999f) {
                    currentSettleQueue(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val rootDraggableState = rememberDraggableState { delta ->
        currentApplyVertical(delta)
    }

    val queueHandleDraggableState = rememberDraggableState { delta ->
        currentApplyQueueDrag(delta)
    }

    val singleLrcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = LrcRepository.importCustomLrcForTrack(context, track, uri)
            if (imported != null) {
                loadedLyrics = imported
                onShowToast(
                    if (imported.parsed.isSynced) "Lirik sinkron tersimpan"
                    else "Lirik teks polos dimuat"
                )
            } else {
                onShowToast("File tidak valid atau terlalu besar")
            }
        }
    }

    val bulkLrcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val count = LrcRepository.importBulkLrcToPool(context, uris)
            if (count > 0) {
                loadedLyrics = LrcRepository.loadLyricsForTrack(context, track)
                onShowToast("$count file .lrc diimpor ke pustaka")
            } else {
                onShowToast("Tidak ada file .lrc valid yang ditemukan")
            }
        }
    }

    val artScaleState = animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.90f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artScale"
    )

    val displayPositionMs = if (isSeeking) {
        (seekFraction * state.durationMs).toLong()
    } else {
        state.positionMs
    }
    val progressValue = if (isSeeking) {
        seekFraction
    } else if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val canDragRoot = !isSeeking && !showOptionsSheet

    // Kontrol normal memudar dengan kurva S-curve halus tanpa terasa hilang mendadak
    val controlFadeModifier = Modifier.graphicsLayer {
        val p = sheetProgress.value.coerceIn(0f, 1f)
        val lp = islandProgress.value.coerceIn(0f, 1f)
        val q = queueProgress.value.coerceIn(0f, 1f)
        val lyricsFade = 1f - smoothStepNP(0f, 0.30f, lp)
        val queueFade = 1f - smoothStepNP(0f, 0.28f, q)
        val sheetFade = 1f - smoothStepNP(0.02f, 0.48f, p)
        alpha = sheetFade * lyricsFade * queueFade
        val s = 1f - 0.06f * p - 0.04f * (1f - lyricsFade) - 0.04f * (1f - queueFade)
        scaleX = s
        scaleY = s
        translationY = p * 38.dp.toPx() - q * 18.dp.toPx()
    }

    // Interpolasi linear terhadap nilai spring `p` (menghindari double-easing yang bikin terlalu cepat)
    fun computePillRect(w: Float, h: Float, p: Float): Rect {
        val tLeft = dockPadHorizontalPx
        val tBottom = h - navBottomPx - dockPadBottomPx
        val tTop = tBottom - dockHeightPx
        val tRight = (w - dockPadHorizontalPx - dockHeightPx - dockGapPx).coerceAtLeast(tLeft + dockHeightPx)
        return Rect(
            left = lerpNP(0f, tLeft, p),
            top = lerpNP(0f, tTop, p),
            right = lerpNP(w, tRight, p),
            bottom = lerpNP(h, tBottom, p)
        )
    }

    fun computeHalfCoverRect(fullW: Float, fullH: Float): Rect {
        val topHalf = queueSheetTopHalfPx(fullH)
        val available = (topHalf - statusTopPx - halfCoverReservedBottomPx).coerceAtLeast(halfCoverMinPx)
        val halfSide = available.coerceIn(halfCoverMinPx, halfCoverMaxPx)
        val left = (fullW - halfSide) / 2f
        val top = statusTopPx + halfCoverTopOffsetPx
        return Rect(left, top, left + halfSide, top + halfSide)
    }

    fun computeCompactCoverRect(): Rect {
        val top = statusTopPx + compactTopOffsetPx
        return Rect(compactCoverLeftPx, top, compactCoverLeftPx + compactCoverSizePx, top + compactCoverSizePx)
    }

    fun computeHeroRect(fullW: Float, fullH: Float, p: Float, q: Float): Rect {
        val localOrigin = if (artWindowRect.width > 10f) {
            artWindowRect.translate(-rootOffsetInWindow.x, -rootOffsetInWindow.y)
        } else {
            val fallbackSide = (fullW - fallbackHorizontalPadPx) * 0.92f
            val fLeft = (fullW - fallbackSide) / 2f
            val fTop = fullH * 0.16f
            Rect(fLeft, fTop, fLeft + fallbackSide, fTop + fallbackSide)
        }

        val qSmooth = smoothStepNP(0f, 0.35f, q)
        val restScale = lerpNP(artScaleState.value, 1f, qSmooth)
        val startW = localOrigin.width * restScale
        val startH = localOrigin.height * restScale
        val startLeft = localOrigin.center.x - startW / 2f
        val startTop = localOrigin.center.y - startH / 2f
        val startRect = Rect(startLeft, startTop, startLeft + startW, startTop + startH)

        // Cabang 1: Bottom Sheet Antrean terbuka (besar tengah -> sedang tengah -> kecil kiri atas)
        if (q > 0.001f && p <= 0.001f) {
            val halfRect = computeHalfCoverRect(fullW, fullH)
            return if (q <= QUEUE_HALF_DETENT) {
                val t = (q / QUEUE_HALF_DETENT).coerceIn(0f, 1f)
                Rect(
                    left = lerpNP(startRect.left, halfRect.left, t),
                    top = lerpNP(startRect.top, halfRect.top, t),
                    right = lerpNP(startRect.right, halfRect.right, t),
                    bottom = lerpNP(startRect.bottom, halfRect.bottom, t)
                )
            } else {
                val compactRect = computeCompactCoverRect()
                val t = ((q - QUEUE_HALF_DETENT) / (1f - QUEUE_HALF_DETENT)).coerceIn(0f, 1f)
                Rect(
                    left = lerpNP(halfRect.left, compactRect.left, t),
                    top = lerpNP(halfRect.top, compactRect.top, t),
                    right = lerpNP(halfRect.right, compactRect.right, t),
                    bottom = lerpNP(halfRect.bottom, compactRect.bottom, t)
                )
            }
        }

        // Cabang 2: Dismiss / Expand Now Playing <-> MiniPlayerBar kiri bawah (murni mengikuti kurva spring)
        val endLeft = dockPadHorizontalPx + coverInsetPx
        val endBottom = fullH - navBottomPx - dockPadBottomPx
        val endTop = endBottom - dockHeightPx + coverInsetPx

        val curW = lerpNP(startW, coverSizePx, p)
        val curH = lerpNP(startH, coverSizePx, p)
        val curLeft = lerpNP(startLeft, endLeft, p)
        val curTop = lerpNP(startTop, endTop, p)

        return Rect(curLeft, curTop, curLeft + curW, curTop + curH)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.width > 0) sheetWidthPx = size.width.toFloat()
                if (size.height > 0) sheetHeightPx = size.height.toFloat()
            }
            .onGloballyPositioned { coords ->
                rootOffsetInWindow = coords.positionInRoot()
            }
            .draggable(
                state = rootDraggableState,
                orientation = Orientation.Vertical,
                enabled = canDragRoot,
                onDragStarted = {
                    crossedDismissThreshold = sheetProgress.value >= DISMISS_PROGRESS_THRESHOLD
                },
                onDragStopped = { velocity ->
                    currentSettleVertical(velocity)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Lapisan 1: Shell morphing dengan Brush ter-cache (0 alokasi gradient selama 60fps morph)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = sheetProgress.value.coerceIn(0f, 1f)
                    val lp = islandProgress.value.coerceIn(0f, 1f)
                    val q = queueProgress.value.coerceIn(0f, 1f)
                    val shellAlpha = 1f - smoothStepNP(0.72f, 0.98f, p)
                    if (shellAlpha <= 0.004f) return@drawBehind

                    val rect = computePillRect(size.width, size.height, p)
                    val radius = lerpNP(0f, pillRadiusMaxPx, smoothStepNP(0f, 0.48f, p))

                    val primary = auraState?.primary?.value ?: g.auraA
                    val secondary = auraState?.secondary?.value ?: g.auraB
                    val tertiary = auraState?.tertiary?.value ?: g.auraA

                    val c1 = Offset(size.width * 0.24f, size.height * 0.22f)
                    val r1 = size.width * 1.15f
                    val c2 = Offset(size.width * 0.84f, size.height * 0.44f)
                    val r2 = size.width * 1.05f
                    val c3 = Offset(size.width * 0.36f, size.height * 0.88f)
                    val r3 = size.width * 1.10f

                    val needsRebuild = auraCache.width != size.width ||
                            auraCache.height != size.height ||
                            auraCache.primary != primary ||
                            auraCache.secondary != secondary ||
                            auraCache.tertiary != tertiary ||
                            auraCache.canvas != g.canvas ||
                            auraCache.isDark != g.isDark

                    if (needsRebuild && size.width > 1f && size.height > 1f) {
                        auraCache.width = size.width
                        auraCache.height = size.height
                        auraCache.primary = primary
                        auraCache.secondary = secondary
                        auraCache.tertiary = tertiary
                        auraCache.canvas = g.canvas
                        auraCache.isDark = g.isDark
                        auraCache.b1 = smoothAuraBrush(primary, c1, r1)
                        auraCache.b2 = smoothAuraBrush(secondary, c2, r2)
                        auraCache.b3 = smoothAuraBrush(tertiary, c3, r3)
                        auraCache.vignette = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1.0f to g.canvas
                        )
                    }

                    val auraFade = shellAlpha * (1f - 0.62f * p)

                    fun drawShellContents() {
                        val baseColor = if (p > 0.3f && !g.isDark) Color(0xFFF6F8FC) else g.canvas
                        drawRect(
                            color = baseColor,
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                            alpha = shellAlpha
                        )

                        if (auraFade > 0.01f && size.width > 1f && size.height > 1f) {
                            auraCache.b1?.let {
                                drawCircle(brush = it, radius = r1, center = c1, alpha = 0.96f * auraFade)
                            }
                            auraCache.b2?.let {
                                drawCircle(brush = it, radius = r2, center = c2, alpha = 0.88f * auraFade)
                            }
                            auraCache.b3?.let {
                                drawCircle(brush = it, radius = r3, center = c3, alpha = 0.72f * auraFade)
                            }
                        }

                        val vigAlpha = (if (g.isDark) 0.58f else 0.42f) * shellAlpha * (1f - p * 0.8f)
                        if (vigAlpha > 0.01f) {
                            auraCache.vignette?.let {
                                drawRect(
                                    brush = it,
                                    topLeft = Offset(rect.left, rect.top),
                                    size = Size(rect.width, rect.height),
                                    alpha = vigAlpha
                                )
                            }
                        }

                        val haloFade = (1f - p * 2.1f).coerceIn(0f, 1f) *
                                (1f - smoothStepNP(0f, 0.28f, lp)) *
                                (1f - smoothStepNP(0f, 0.50f, q)) *
                                shellAlpha
                        if (haloFade > 0.01f && size.width > 1f && size.height > 1f) {
                            if (p <= 0.01f) {
                                val heroRect = computeHeroRect(size.width, size.height, 0f, q)
                                val hc = Offset(heroRect.center.x, heroRect.top + heroRect.height * 0.62f)
                                val hr = (heroRect.width * 0.68f).coerceAtLeast(1f)
                                if (
                                    needsRebuild ||
                                    abs(hc.x - auraCache.haloCenter.x) > 2f ||
                                    abs(hc.y - auraCache.haloCenter.y) > 2f ||
                                    abs(hr - auraCache.haloRadius) > 2f
                                ) {
                                    auraCache.haloCenter = hc
                                    auraCache.haloRadius = hr
                                    auraCache.halo = smoothAuraBrush(primary, hc, hr)
                                }
                            }
                            auraCache.halo?.let {
                                drawCircle(
                                    brush = it,
                                    radius = auraCache.haloRadius.coerceAtLeast(1f),
                                    center = auraCache.haloCenter,
                                    alpha = (if (g.isDark) 0.55f else 0.42f) * haloFade
                                )
                            }
                        }
                    }

                    // Hindari overhead clipPath ketika sheet masih full screen murni
                    if (p <= 0.002f) {
                        drawShellContents()
                    } else {
                        morphPath.reset()
                        morphPath.addRoundRect(
                            RoundRect(
                                left = rect.left,
                                top = rect.top,
                                right = rect.right,
                                bottom = rect.bottom,
                                cornerRadius = CornerRadius(radius, radius)
                            )
                        )
                        clipPath(morphPath) {
                            drawShellContents()
                        }
                    }

                    val strokePx = 1.dp.toPx()
                    val rimAlpha = smoothStepNP(0.08f, 0.42f, p) * shellAlpha * 0.85f
                    if (rimAlpha > 0.01f && rect.width > strokePx && rect.height > strokePx) {
                        drawRoundRect(
                            color = g.rimTop.copy(alpha = rimAlpha),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                            cornerRadius = CornerRadius(radius, radius),
                            style = Stroke(width = strokePx)
                        )
                    }
                }
        )

        // Lapisan 2: Lirik Full-Screen
        if (isLyricsMounted) {
            SyncedLyricsView(
                trackKey = track.id,
                loadedLyrics = loadedLyrics,
                isLoading = isLyricsLoading,
                positionMs = displayPositionMs,
                onSeekTo = onSeekTo,
                onAdjustOffset = { deltaMs ->
                    val current = loadedLyrics ?: return@SyncedLyricsView
                    val nextOffset = (current.manualOffsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
                    loadedLyrics = current.copy(manualOffsetMs = nextOffset)
                    scope.launch {
                        LrcRepository.saveOffsetMs(context, track.id, nextOffset)
                    }
                },
                onResetOffset = {
                    val current = loadedLyrics ?: return@SyncedLyricsView
                    loadedLyrics = current.copy(manualOffsetMs = 0L)
                    scope.launch {
                        LrcRepository.saveOffsetMs(context, track.id, 0L)
                    }
                    onShowToast("Offset sinkronisasi direset ke 0.0s")
                },
                onImportSingleLrc = { singleLrcPicker.launch(arrayOf("*/*")) },
                onImportBulkLrc = { bulkLrcPicker.launch(arrayOf("*/*")) },
                onRemoveCustomLrc = {
                    scope.launch {
                        LrcRepository.removeCustomLrc(context, track.id)
                        loadedLyrics = LrcRepository.loadLyricsForTrack(context, track)
                        onShowToast("Lirik khusus dihapus")
                    }
                },
                showUtilityBar = showLrcTools,
                topContentPadding = 114.dp,
                bottomContentPadding = 96.dp,
                followButtonBottomPadding = 68.dp,
                utilityBarBottomPadding = 64.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        val lp = islandProgress.value.coerceIn(0f, 1f)
                        val p = sheetProgress.value.coerceIn(0f, 1f)
                        alpha = smoothStepNP(0.28f, 0.78f, lp) * (1f - smoothStepNP(0.02f, 0.45f, p))
                        translationY = (1f - smoothStepNP(0.28f, 0.85f, lp)) * 18.dp.toPx()
                    }
            )
        }

        // Lapisan 3: Kontrol Now Playing normal + LiquidProgressBar
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .then(controlFadeModifier)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(g.textMuted.copy(alpha = 0.36f))
            )

            Spacer(Modifier.height(8.dp))

            if (showNormalControls) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .then(controlFadeModifier)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlass(CircleShape, strong = false, elevation = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Tutup pemutar",
                            tint = g.textPrimary
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "SEDANG DIPUTAR",
                        style = MaterialTheme.typography.labelMedium,
                        color = g.textMuted,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            optionsInitialPage = OptionsPage.MAIN
                            showOptionsSheet = true
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlass(CircleShape, strong = false, elevation = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opsi lainnya",
                            tint = g.textPrimary
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(40.dp))
            }

            Spacer(Modifier.height(14.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Spacer(Modifier.weight(0.8f))

                // Jangkar koordinat presisi untuk Hero Artwork (tanpa transform)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(1f)
                        .onGloballyPositioned { coords ->
                            val w = coords.size.width.toFloat()
                            val h = coords.size.height.toFloat()
                            if (w > 10f && h > 10f) {
                                val pos = coords.positionInRoot()
                                val next = Rect(pos.x, pos.y, pos.x + w, pos.y + h)
                                if (
                                    artWindowRect == Rect.Zero ||
                                    abs(next.left - artWindowRect.left) > 1.5f ||
                                    abs(next.top - artWindowRect.top) > 1.5f ||
                                    abs(next.width - artWindowRect.width) > 1.5f
                                ) {
                                    artWindowRect = next
                                }
                            }
                        }
                )

                Spacer(Modifier.weight(0.95f))

                if (showNormalControls) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(controlFadeModifier)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Bold,
                                color = g.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${track.artist} — ${track.album}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(track) }) {
                            Icon(
                                imageVector = if (isFavorite) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                contentDescription = "Favorit",
                                tint = if (isFavorite) g.accent else g.textMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(52.dp))
                }

                Spacer(Modifier.height(10.dp))
            }

            LiquidProgressBar(
                progressProvider = { progressValue },
                isDragging = isSeeking,
                enabled = state.durationMs > 0L && queueProgress.value < 0.1f,
                onDragStart = { frac ->
                    isSeeking = true
                    seekFraction = frac
                },
                onDragUpdate = { frac ->
                    seekFraction = frac
                },
                onDragEnd = { frac ->
                    val target = (frac * state.durationMs).toLong()
                    isSeeking = false
                    onSeekTo(target)
                },
                onDragCancel = {
                    isSeeking = false
                },
                onAccessibilitySeek = { frac ->
                    onSeekTo((frac * state.durationMs).toLong())
                },
                modifier = Modifier.graphicsLayer {
                    val p = sheetProgress.value.coerceIn(0f, 1f)
                    val lp = islandProgress.value.coerceIn(0f, 1f)
                    val q = queueProgress.value.coerceIn(0f, 1f)
                    val shiftDown = smoothStepNP(0.05f, 0.72f, lp)
                    val queueFade = 1f - smoothStepNP(0f, 0.24f, q)
                    alpha = (1f - smoothStepNP(0.02f, 0.48f, p)) * queueFade
                    translationY = shiftDown * (bottomControlsHeightPx - 8.dp.toPx()) + p * 38.dp.toPx()
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { if (it.height > 0) bottomControlsHeightPx = it.height.toFloat() }
                    .then(controlFadeModifier)
            ) {
                if (showNormalControls) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDuration(displayPositionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSeeking) g.textPrimary else g.textMuted
                            )
                            Text(
                                text = formatDuration(state.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSeeking) g.textPrimary else g.textMuted
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ToggleTransportIcon(
                                icon = Icons.Rounded.Shuffle,
                                contentDescription = "Acak",
                                active = state.shuffleEnabled,
                                onClick = onToggleShuffle
                            )

                            IconButton(
                                onClick = onSkipPrevious,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Sebelumnya",
                                    tint = g.textPrimary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .shadow(16.dp, CircleShape, spotColor = g.accent.copy(alpha = 0.45f))
                                    .clip(CircleShape)
                                    .background(g.accent)
                                    .clickable(onClick = onTogglePlayPause),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            IconButton(
                                onClick = onSkipNext,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Berikutnya",
                                    tint = g.textPrimary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }

                            ToggleTransportIcon(
                                icon = if (state.repeatMode == RepeatModeUi.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Ulang",
                                active = state.repeatMode != RepeatModeUi.OFF,
                                onClick = onCycleRepeat
                            )
                        }

                        Spacer(Modifier.height(22.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuietBottomAction(
                                icon = Icons.Rounded.Lyrics,
                                label = "Lirik",
                                active = showLyrics,
                                onClick = { showLyrics = true }
                            )

                            QuietBottomAction(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                label = "Antrean",
                                active = isQueueOpen,
                                onClick = { openQueueSheet() }
                            )
                        }
                    }
                } else {
                    Spacer(
                        modifier = Modifier.height(with(density) { bottomControlsHeightPx.toDp() })
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
        }

        // Lapisan 4: Header Lagu Adaptif di atas Bottom Sheet Antrean
        if (isQueueMounted && sheetWidthPx > 10f && sheetHeightPx > 10f) {
            val halfRect = computeHalfCoverRect(sheetWidthPx, sheetHeightPx)
            val halfTextTopDp = with(density) { (halfRect.bottom + 10.dp.toPx()).toDp() }
            val compactHeaderTopDp = with(density) { (statusTopPx + compactTopOffsetPx).toDp() }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .padding(top = halfTextTopDp)
                    .graphicsLayer {
                        val q = queueProgress.value.coerceIn(0f, 1f)
                        val fadeInT = smoothStepNP(0.24f, 0.54f, q)
                        val fadeOutT = 1f - smoothStepNP(0.58f, 0.78f, q)
                        alpha = fadeInT * fadeOutT
                        translationY = (1f - fadeInT) * 14.dp.toPx() - (1f - fadeOutT) * 18.dp.toPx()
                    }
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = g.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp,
                    color = g.textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = compactHeaderTopDp, start = 82.dp, end = 14.dp)
                    .height(50.dp)
                    .graphicsLayer {
                        val q = queueProgress.value.coerceIn(0f, 1f)
                        val t = smoothStepNP(0.72f, 0.96f, q)
                        alpha = t
                        translationY = (1f - t) * 10.dp.toPx()
                    }
                    .clickable(
                        enabled = queueProgress.value > 0.85f,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { closeQueueSheet() }
                    )
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = g.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        color = g.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    enabled = queueProgress.value > 0.82f,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Jeda" else "Putar",
                        tint = g.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = { closeQueueSheet() },
                    enabled = queueProgress.value > 0.82f,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tutup antrean",
                        tint = g.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Lapisan 5: Bottom Sheet Daftar Antrean Full-Fill (tanpa garis border)
        if (isQueueMounted && sheetHeightPx > 10f) {
            val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            val sheetBaseColor = if (g.isDark) {
                Color(0xFF131826).copy(alpha = 0.92f)
            } else {
                Color(0xFFF6F9FF).copy(alpha = 0.94f)
            }
            val listBottomPadDp = with(density) { navBottomPx.toDp() } + 24.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val q = queueProgress.value.coerceIn(0f, 1f)
                        val fullH = sheetHeightPx.coerceAtLeast(1f)
                        val topPx = computeQueueSheetTop(fullH, q).roundToInt().coerceIn(0, fullH.roundToInt())
                        val heightPx = (fullH.roundToInt() - topPx).coerceAtLeast(1)
                        val placeable = measurable.measure(
                            constraints.copy(
                                minWidth = constraints.maxWidth,
                                maxWidth = constraints.maxWidth,
                                minHeight = heightPx,
                                maxHeight = heightPx
                            )
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(0, topPx)
                        }
                    }
                    .shadow(
                        elevation = 22.dp,
                        shape = sheetShape,
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                        spotColor = Color.Black.copy(alpha = 0.28f)
                    )
                    .clip(sheetShape)
                    .drawBehind {
                        drawRect(color = sheetBaseColor)
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = if (g.isDark) 0.09f else 0.68f),
                                0.22f to Color.Transparent
                            ),
                            size = Size(size.width, 46.dp.toPx().coerceAtMost(size.height))
                        )
                    }
                    .nestedScroll(queueNestedScroll)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            state = queueHandleDraggableState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity -> currentSettleQueue(velocity) }
                        )
                        .padding(top = 10.dp, bottom = 8.dp, start = 20.dp, end = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(g.textMuted.copy(alpha = 0.36f))
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Antrean Putar",
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = g.textPrimary
                            )
                            val countText = if (queueTracks.isEmpty()) {
                                "Tidak ada lagu dalam antrean"
                            } else {
                                "${(currentQueueIndex + 1).coerceIn(1, queueTracks.size)} dari ${queueTracks.size} lagu"
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.5.sp,
                                color = g.textMuted
                            )
                        }

                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Acak antrean",
                                tint = if (state.shuffleEnabled) g.accent else g.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = if (state.repeatMode == RepeatModeUi.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Mode ulang",
                                tint = if (state.repeatMode != RepeatModeUi.OFF) g.accent else g.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (queueTracks.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = listBottomPadDp)
                    ) {
                        Text(
                            text = "Antrean masih kosong",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textMuted
                        )
                    }
                } else {
                    LazyColumn(
                        state = queueListState,
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 6.dp,
                            bottom = listBottomPadDp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        itemsIndexed(
                            items = queueTracks,
                            key = { idx, item -> "${item.id}_q_$idx" }
                        ) { index, item ->
                            val isActive = index == currentQueueIndex
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isActive) g.accent.copy(alpha = if (g.isDark) 0.18f else 0.12f)
                                        else Color.Transparent
                                    )
                                    .clickable { onJumpToQueueIndex(index) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                ArtworkThumb(
                                    track = item,
                                    sizeDp = 46,
                                    cornerRadiusDp = 11
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontSize = 14.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActive) g.accent else g.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 12.sp,
                                        color = g.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatDuration(item.durationMs),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontSize = 11.5.sp,
                                    color = if (isActive) g.accent else g.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lapisan 6: Hero Artwork 100% GPU Transform (0 measure/layout pass per frame)
        if (isHeroArtworkVisible && sheetWidthPx > 10f && sheetHeightPx > 10f) {
            val baseArtSidePx = if (artWindowRect.width > 10f) {
                artWindowRect.width
            } else {
                ((sheetWidthPx - fallbackHorizontalPadPx) * 0.92f).coerceAtLeast(1f)
            }
            val baseArtSideDp = with(density) { baseArtSidePx.toDp() }
            val invBase = 1f / baseArtSidePx.coerceAtLeast(1f)

            Box(
                modifier = Modifier
                    .size(baseArtSideDp)
                    .graphicsLayer {
                        val p = sheetProgress.value.coerceIn(0f, 1f)
                        val lp = islandProgress.value.coerceIn(0f, 1f)
                        val q = queueProgress.value.coerceIn(0f, 1f)
                        val r = computeHeroRect(sheetWidthPx, sheetHeightPx, p, q)

                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = r.left
                        translationY = r.top
                        scaleX = (r.width * invBase).coerceAtLeast(0.01f)
                        scaleY = (r.height * invBase).coerceAtLeast(0.01f)

                        val handoffAlpha = 1f - smoothStepNP(0.74f, 0.96f, p)
                        val lyricsFade = 1f - smoothStepNP(0f, 0.28f, lp)
                        alpha = handoffAlpha * lyricsFade

                        val cornerPct = if (q > 0.001f && p <= 0.001f) {
                            if (q <= QUEUE_HALF_DETENT) {
                                lerpNP(9.5f, 14f, q / QUEUE_HALF_DETENT)
                            } else {
                                lerpNP(14f, 24f, (q - QUEUE_HALF_DETENT) / (1f - QUEUE_HALF_DETENT))
                            }
                        } else {
                            lerpNP(9.5f, 50f, smoothStepNP(0.04f, 0.88f, p))
                        }.roundToInt().coerceIn(0, 50)

                        shape = heroCornerShapes[cornerPct]
                        clip = true
                        shadowElevation = if (q > 0.001f && p <= 0.001f) {
                            lerpNP(20.dp.toPx(), 6.dp.toPx(), q)
                        } else {
                            lerpNP(20.dp.toPx(), 0f, smoothStepNP(0f, 0.55f, p))
                        }
                        ambientShadowColor = Color.Black.copy(alpha = 0.24f)
                        spotShadowColor = Color.Black.copy(alpha = 0.22f)
                    }
                    .background(
                        Brush.linearGradient(
                            listOf(g.accent.copy(alpha = 0.35f), g.auraA)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (artwork != null) {
                    Image(
                        bitmap = artwork,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (g.isDark) Color.White.copy(alpha = 0.85f) else g.accent,
                        modifier = Modifier.fillMaxSize(0.36f)
                    )
                }
            }

            // Area sentuh transparan terpisah saat Antrean terbuka (tidak memicu relayout Hero Artwork)
            if (isQueueOpen) {
                val isCompactHit by remember { derivedStateOf { queueProgress.value > 0.78f } }
                val hitRect = if (isCompactHit) {
                    computeCompactCoverRect()
                } else {
                    computeHalfCoverRect(sheetWidthPx, sheetHeightPx)
                }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(hitRect.left.roundToInt(), hitRect.top.roundToInt()) }
                        .size(
                            width = with(density) { hitRect.width.toDp() },
                            height = with(density) { hitRect.height.toDp() }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { closeQueueSheet() }
                        )
                )
            }
        }

        // Lapisan 7: Dynamic Island Hitam Tanpa Border (cover berputar searah jarum jam)
        if (isLyricsMounted) {
            LyricsDynamicIsland(
                track = track,
                artwork = artwork,
                positionMs = displayPositionMs,
                durationMs = state.durationMs,
                isPlaying = state.isPlaying,
                progressProvider = { islandProgress.value },
                sheetProgressProvider = { sheetProgress.value },
                onCloseLyrics = { showLyrics = false },
                onToggleLrcTools = {
                    if (loadedLyrics != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showLrcTools = !showLrcTools
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            )
        }

        // Lapisan 8: Bottom Sheet menu titik tiga (Liquid Glass full-fill tanpa border)
        NowPlayingOptionsSheet(
            visible = showOptionsSheet,
            initialPage = optionsInitialPage,
            state = state,
            track = track,
            details = details,
            isFavorite = isFavorite,
            isLyricsOpen = showLyrics,
            onDismiss = { showOptionsSheet = false },
            onToggleLyrics = { showLyrics = !showLyrics },
            onToggleFavorite = { onToggleFavorite(track) },
            onAddToPlaylist = { onAddToPlaylist(track) },
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onJumpToQueueIndex = onJumpToQueueIndex,
            onSetSpeed = onSetSpeed,
            onSetSleepTimer = onSetSleepTimer
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricsDynamicIsland(
    track: Track,
    artwork: ImageBitmap?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    progressProvider: () -> Float,
    sheetProgressProvider: () -> Float,
    onCloseLyrics: () -> Unit,
    onToggleLrcTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassPalette.current
    val density = LocalDensity.current
    val islandShape = RoundedCornerShape(percent = 50)

    val latestProgress by rememberUpdatedState(progressProvider)
    val isIslandExpanded by remember {
        derivedStateOf { latestProgress() >= 0.86f }
    }
    val isIslandHidden by remember {
        derivedStateOf { latestProgress() <= 0.005f }
    }
    val coverRotation = remember(track.id) { Animatable(0f) }

    LaunchedEffect(isIslandExpanded, isPlaying, track.id) {
        if (isIslandExpanded && isPlaying) {
            while (isActive) {
                val startAngle = coverRotation.value % 360f
                coverRotation.snapTo(startAngle)
                coverRotation.animateTo(
                    targetValue = startAngle + 360f,
                    animationSpec = tween(
                        durationMillis = 12_000,
                        easing = LinearEasing
                    )
                )
            }
        }
    }
    LaunchedEffect(isIslandHidden) {
        if (isIslandHidden) {
            coverRotation.snapTo(0f)
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxWidth()
    ) {
        val circleSizeDp = 62.dp
        val coverSizeDp = 46.dp
        val expandedWidthDp = (maxWidth - 76.dp).coerceIn(228.dp, 286.dp)
        val textSlotWidthDp = (expandedWidthDp - circleSizeDp).coerceAtLeast(1.dp)

        val circleSizePx = with(density) { circleSizeDp.toPx() }
        val expandedWidthPx = with(density) { expandedWidthDp.toPx() }
        val textSlotWidthPx = with(density) { textSlotWidthDp.roundToPx() }.coerceAtLeast(1)

        Box(
            modifier = Modifier
                .graphicsLayer {
                    val p = progressProvider().coerceIn(0f, 1f)
                    val dropT = (p / ISLAND_SPLIT).coerceIn(0f, 1f)
                    val sheetFade = (1f - sheetProgressProvider().coerceIn(0f, 1f) * 2.5f).coerceIn(0f, 1f)
                    translationY = lerpNP(-104.dp.toPx(), 0f, dropT)
                    alpha = smoothStepNP(0f, 0.35f, dropT) * sheetFade
                    val s = 0.86f + 0.14f * smoothStepNP(0f, 0.85f, dropT)
                    scaleX = s
                    scaleY = s
                }
                .layout { measurable, _ ->
                    val p = progressProvider().coerceIn(0f, 1f)
                    val expandT = ((p - ISLAND_SPLIT) / (1f - ISLAND_SPLIT)).coerceIn(0f, 1f)
                    val widthPx = lerpNP(circleSizePx, expandedWidthPx, expandT)
                        .roundToInt()
                        .coerceIn(circleSizePx.roundToInt(), expandedWidthPx.roundToInt())
                    val heightPx = circleSizePx.roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
                    layout(widthPx, heightPx) {
                        placeable.place(0, 0)
                    }
                }
                .shadow(
                    elevation = 16.dp,
                    shape = islandShape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(islandShape)
                .background(Color.Black)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCloseLyrics,
                    onLongClick = onToggleLrcTools
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(circleSizeDp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(coverSizeDp)
                        .graphicsLayer {
                            rotationZ = coverRotation.value
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(g.accent.copy(alpha = 0.55f), Color(0xFF1F2430))
                            )
                        )
                ) {
                    if (artwork != null) {
                        Image(
                            bitmap = artwork,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = circleSizeDp)
                    .fillMaxHeight()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = textSlotWidthPx, maxWidth = textSlotWidthPx)
                        )
                        layout(constraints.maxWidth, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .graphicsLayer {
                        val p = progressProvider().coerceIn(0f, 1f)
                        val expandT = ((p - ISLAND_SPLIT) / (1f - ISLAND_SPLIT)).coerceIn(0f, 1f)
                        val reveal = smoothStepNP(0.30f, 0.88f, expandT)
                        alpha = reveal
                        translationX = (1f - reveal) * -10.dp.toPx()
                    }
                    .padding(start = 2.dp, end = 18.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatDuration(positionMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPlaying) Color.White else Color.White.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                    Text(
                        text = formatDuration(durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.56f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleTransportIcon(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val g = LocalGlassPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) g.accent else g.textMuted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) g.accent else Color.Transparent)
        )
    }
}

@Composable
private fun QuietBottomAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val g = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) g.accent else g.textMuted,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) g.accent else g.textMuted
        )
    }
}
