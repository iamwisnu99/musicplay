package com.primadev.musicplay.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.TransformOrigin


private const val DISMISS_PROGRESS_THRESHOLD = 0.25f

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

    val dismissVelocityPx = with(density) { 460.dp.toPx() }
    val cancelVelocityPx = with(density) { 320.dp.toPx() }
    var sheetHeightPx by remember { mutableFloatStateOf(1f) }
    var crossedDismissThreshold by remember { mutableStateOf(false) }

    val sheetCornerShapes = remember {
        Array(35) { RoundedCornerShape(it.dp) }
    }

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
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    var showOptionsSheet by remember { mutableStateOf(false) }
    var optionsInitialPage by remember { mutableStateOf(OptionsPage.MAIN) }

    BackHandler(enabled = showLyrics && !showOptionsSheet) {
        showLyrics = false
    }

    fun safeHeight(): Float = sheetHeightPx.coerceAtLeast(1f)

    fun applyDragDelta(deltaPx: Float): Float {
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

    fun settleSheet(velocityPxPerSec: Float) {
        val progress = sheetProgress.value
        val shouldDismiss = when {
            velocityPxPerSec < -cancelVelocityPx -> false
            velocityPxPerSec > dismissVelocityPx && progress > 0.02f -> true
            else -> progress >= DISMISS_PROGRESS_THRESHOLD
        }
        crossedDismissThreshold = false
        if (shouldDismiss) {
            val normalizedVelocity = (velocityPxPerSec / safeHeight()).coerceIn(0f, 8f)
            onDismissWithVelocity(normalizedVelocity)
        } else if (progress > 0.001f) {
            scope.launch {
                sheetProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = 0.001f
                    ),
                    initialVelocity = (velocityPxPerSec / safeHeight()).coerceIn(-6f, 6f)
                )
            }
        }
    }

    val currentApplyDrag by rememberUpdatedState(::applyDragDelta)
    val currentSettle by rememberUpdatedState(::settleSheet)

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f && sheetProgress.value > 0f) {
                    return Offset(0f, currentApplyDrag(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    return Offset(0f, currentApplyDrag(available.y))
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (sheetProgress.value > 0.001f) {
                    currentSettle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val draggableState = rememberDraggableState { delta ->
        currentApplyDrag(delta)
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

    val artScale by animateFloatAsState(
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

    val canDragSheet = !isSeeking && !showOptionsSheet

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.height > 0) sheetHeightPx = size.height.toFloat()
            }
            .graphicsLayer {
                val p = sheetProgress.value.coerceIn(0f, 1f)
                val shrinkScale = 1f - 0.08f * p
                transformOrigin = TransformOrigin(0.5f, 0.92f)
                scaleX = shrinkScale
                scaleY = shrinkScale
                translationY = size.height * p * 0.96f
                val cornerIdx = ((p * 4.2f).coerceIn(0f, 1f) * 34f).toInt()
                shape = sheetCornerShapes[cornerIdx]
                clip = cornerIdx > 0
                // Handoff transparansi lembut di 22% terakhir sebelum menyatu ke mini player
                alpha = 1f - ((p - 0.78f) / 0.22f).coerceIn(0f, 1f) * 0.85f
            }
            .nestedScroll(nestedScrollConnection)
            .draggable(
                state = draggableState,
                orientation = Orientation.Vertical,
                enabled = canDragSheet,
                onDragStarted = {
                    crossedDismissThreshold = sheetProgress.value >= DISMISS_PROGRESS_THRESHOLD
                },
                onDragStopped = { velocity ->
                    currentSettle(velocity)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .background(g.canvas)
    ) {
        // Aura GPU multi-stop adaptif lembut
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val primary = auraState?.primary?.value ?: g.auraA
                    val secondary = auraState?.secondary?.value ?: g.auraB
                    val tertiary = auraState?.tertiary?.value ?: g.auraA

                    val c1 = Offset(size.width * 0.24f, size.height * 0.22f)
                    val r1 = size.width * 1.15f
                    drawCircle(
                        brush = smoothAuraBrush(primary.copy(alpha = 0.96f), c1, r1),
                        radius = r1,
                        center = c1
                    )

                    val c2 = Offset(size.width * 0.84f, size.height * 0.44f)
                    val r2 = size.width * 1.05f
                    drawCircle(
                        brush = smoothAuraBrush(secondary.copy(alpha = 0.88f), c2, r2),
                        radius = r2,
                        center = c2
                    )

                    val c3 = Offset(size.width * 0.36f, size.height * 0.88f)
                    val r3 = size.width * 1.10f
                    drawCircle(
                        brush = smoothAuraBrush(tertiary.copy(alpha = 0.72f), c3, r3),
                        radius = r3,
                        center = c3
                    )
                }
        )

        // Vignette halus bagian bawah agar progress bar & tombol transport tetap kontras
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to g.canvas.copy(alpha = if (g.isDark) 0.58f else 0.42f)
                    )
                )
        )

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
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(g.textMuted.copy(alpha = 0.36f))
            )

            Spacer(Modifier.height(8.dp))

            // Top bar minimalis: Tutup (kiri) | label tenang (tengah) | Titik tiga vertikal (kanan)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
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
                    text = if (showLyrics) "LIRIK" else "SEDANG DIPUTAR",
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

            Spacer(Modifier.height(14.dp))

            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)))
                        .togetherWith(
                            fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180))
                        )
                },
                label = "artworkLyricsSwitch",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { lyricsMode ->
                if (lyricsMode) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            ArtworkThumb(track = track, sizeDp = 46, cornerRadiusDp = 12)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = g.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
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
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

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
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Spacer(Modifier.weight(0.8f))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .aspectRatio(1f)
                                .scale(artScale)
                                .drawBehind {
                                    val haloColor = auraState?.primary?.value ?: g.accent
                                    val haloCenter = Offset(size.width * 0.5f, size.height * 0.62f)
                                    val haloRadius = size.width * 0.68f
                                    drawCircle(
                                        brush = smoothAuraBrush(
                                            color = haloColor.copy(alpha = if (g.isDark) 0.55f else 0.42f),
                                            center = haloCenter,
                                            radius = haloRadius
                                        ),
                                        radius = haloRadius,
                                        center = haloCenter
                                    )
                                }
                                .shadow(
                                    elevation = 22.dp,
                                    shape = RoundedCornerShape(30.dp),
                                    ambientColor = Color.Black.copy(alpha = 0.24f),
                                    spotColor = Color.Black.copy(alpha = 0.22f)
                                )
                                .clip(RoundedCornerShape(30.dp))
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
                                    modifier = Modifier.size(92.dp)
                                )
                            }
                        }

                        Spacer(Modifier.weight(0.95f))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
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

                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            // Progress bar kapsul modern tanpa garis "|"
            LiquidProgressBar(
                progressProvider = { progressValue },
                isDragging = isSeeking,
                enabled = state.durationMs > 0L,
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
                }
            )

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

            // Dua aksi tenang tanpa kotak dock berat agar layar tetap lapang
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuietBottomAction(
                    icon = Icons.Rounded.Lyrics,
                    label = "Lirik",
                    active = showLyrics,
                    onClick = { showLyrics = !showLyrics }
                )

                QuietBottomAction(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Antrean",
                    active = false,
                    onClick = {
                        optionsInitialPage = OptionsPage.QUEUE
                        showOptionsSheet = true
                    }
                )
            }

            Spacer(Modifier.height(14.dp))
        }

        // Grouped Bottom Sheet halus untuk menu titik tiga & antrean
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
