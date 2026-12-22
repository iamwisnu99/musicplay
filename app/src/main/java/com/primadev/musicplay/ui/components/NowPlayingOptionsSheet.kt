package com.primadev.musicplay.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primadev.musicplay.data.Track
import com.primadev.musicplay.data.TrackDetails
import com.primadev.musicplay.data.formatDuration
import com.primadev.musicplay.playback.PlayerUiState
import com.primadev.musicplay.playback.RepeatModeUi
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.util.Locale

enum class OptionsPage {
    MAIN,
    SPEED,
    SLEEP_TIMER,
    QUEUE,
    AUDIO_INFO
}

private const val OPTIONS_DISMISS_THRESHOLD = 0.28f

@Composable
fun NowPlayingOptionsSheet(
    visible: Boolean,
    initialPage: OptionsPage,
    state: PlayerUiState,
    track: Track,
    details: TrackDetails,
    isFavorite: Boolean,
    isLyricsOpen: Boolean,
    onDismiss: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassPalette.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val sheetProgress = remember { Animatable(1f) }
    var pendingVelocity by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(1f) }
    var currentPage by remember { mutableStateOf(OptionsPage.MAIN) }
    var crossedThreshold by remember { mutableStateOf(false) }

    val dismissVelocityPx = with(density) { 460.dp.toPx() }
    val cancelVelocityPx = with(density) { 300.dp.toPx() }

    val shouldRender by remember {
        derivedStateOf { visible || sheetProgress.value < 0.999f }
    }

    LaunchedEffect(visible, initialPage) {
        if (visible) {
            currentPage = initialPage
        }
    }

    LaunchedEffect(visible) {
        val initVel = pendingVelocity
        pendingVelocity = 0f
        if (visible) {
            sheetProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = 0.001f
                ),
                initialVelocity = initVel
            )
        } else if (sheetProgress.value < 0.999f) {
            sheetProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = Spring.StiffnessMedium,
                    visibilityThreshold = 0.001f
                ),
                initialVelocity = initVel.coerceAtLeast(0f)
            )
        }
    }

    BackHandler(enabled = visible) {
        if (currentPage != OptionsPage.MAIN && initialPage == OptionsPage.MAIN) {
            currentPage = OptionsPage.MAIN
        } else {
            pendingVelocity = 0f
            onDismiss()
        }
    }

    if (!shouldRender) return

    fun safeHeight(): Float = sheetHeightPx.coerceAtLeast(1f)

    fun applyDrag(deltaPx: Float): Float {
        val h = safeHeight()
        val currentPx = sheetProgress.value * h
        val nextPx = (currentPx + deltaPx).coerceIn(0f, h)
        val consumedPx = nextPx - currentPx
        if (consumedPx != 0f) {
            val nextProg = nextPx / h
            val past = nextProg >= OPTIONS_DISMISS_THRESHOLD
            if (past != crossedThreshold) {
                crossedThreshold = past
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                sheetProgress.snapTo(nextProg)
            }
        }
        return consumedPx
    }

    fun settle(velocityPxPerSec: Float) {
        val p = sheetProgress.value
        val shouldClose = when {
            velocityPxPerSec < -cancelVelocityPx -> false
            velocityPxPerSec > dismissVelocityPx && p > 0.02f -> true
            else -> p >= OPTIONS_DISMISS_THRESHOLD
        }
        crossedThreshold = false
        if (shouldClose) {
            pendingVelocity = (velocityPxPerSec / safeHeight()).coerceIn(0f, 8f)
            onDismiss()
        } else if (p > 0.001f) {
            scope.launch {
                sheetProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow,
                        visibilityThreshold = 0.001f
                    ),
                    initialVelocity = (velocityPxPerSec / safeHeight()).coerceIn(-6f, 6f)
                )
            }
        }
    }

    val currentApplyDrag by rememberUpdatedState(::applyDrag)
    val currentSettle by rememberUpdatedState(::settle)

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

    val sheetBgColor = if (g.isDark) {
        Color(0xFF171C28).copy(alpha = 0.94f)
    } else {
        Color(0xFFF6F8FC).copy(alpha = 0.95f)
    }
    val sheetBorderBrush = Brush.linearGradient(
        colors = listOf(g.rimTop, g.rimBottom.copy(alpha = 0.55f), g.rimTop.copy(alpha = 0.5f)),
        start = Offset.Zero,
        end = Offset(280f, 320f)
    )
    val groupBgColor = if (g.isDark) {
        Color.White.copy(alpha = 0.07f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }
    val groupBorderColor = if (g.isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color(0x140F172A)
    }

    val qualitySummary = remember(track, details) {
        buildList {
            add(track.extension)
            if (track.isLossless) add("Lossless")
            if (details.sampleRateHz > 0) {
                val khz = details.sampleRateHz / 1000f
                val fmt = if (khz % 1f == 0f) {
                    "${khz.toInt()} kHz"
                } else {
                    String.format(Locale.US, "%.1f kHz", khz)
                }
                add(fmt)
            }
            if (details.bitrateBps > 0) {
                add("${details.bitrateBps / 1000} kbps")
            }
        }.joinToString(" • ")
    }

    val repeatLabel = when (state.repeatMode) {
        RepeatModeUi.OFF -> "Mati"
        RepeatModeUi.ONE -> "1 Lagu"
        else -> "Semua"
    }
    val repeatIcon = if (state.repeatMode == RepeatModeUi.ONE) {
        Icons.Rounded.RepeatOne
    } else {
        Icons.Rounded.Repeat
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim redup halus di belakang sheet (dibaca khusus di Draw phase -> 0 recomposition)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = 0.45f * (1f - sheetProgress.value.coerceIn(0f, 1f))
                    if (alpha > 0.002f) {
                        drawRect(Color.Black.copy(alpha = alpha))
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    pendingVelocity = 0f
                    onDismiss()
                }
        )

        // Kartu bottom sheet melayang bergaya iOS grouped inset
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    if (size.height > 0) sheetHeightPx = size.height.toFloat()
                }
                .graphicsLayer {
                    val p = sheetProgress.value.coerceIn(0f, 1f)
                    translationY = size.height * p
                    val scale = 0.96f + 0.04f * (1f - p)
                    scaleX = scale
                    scaleY = scale
                }
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(sheetBgColor)
                .border(0.9.dp, sheetBorderBrush, RoundedCornerShape(30.dp))
                .nestedScroll(nestedScrollConnection)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Vertical,
                    onDragStarted = {
                        crossedThreshold = sheetProgress.value >= OPTIONS_DISMISS_THRESHOLD
                    },
                    onDragStopped = { velocity -> currentSettle(velocity) }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.84f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(g.textMuted.copy(alpha = 0.34f))
                )

                Spacer(Modifier.height(12.dp))

                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        val movingForward = targetState != OptionsPage.MAIN
                        (slideInHorizontally(
                            animationSpec = tween(220),
                            initialOffsetX = { if (movingForward) it / 4 else -it / 4 }
                        ) + fadeIn(tween(200))).togetherWith(
                            slideOutHorizontally(
                                animationSpec = tween(160),
                                targetOffsetX = { if (movingForward) -it / 5 else it / 5 }
                            ) + fadeOut(tween(140))
                        )
                    },
                    label = "optionsSheetPageTransition",
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    when (page) {
                        OptionsPage.MAIN -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // Header ringkas lagu + spesifikasi audio
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(groupBgColor)
                                        .border(0.7.dp, groupBorderColor, RoundedCornerShape(18.dp))
                                        .padding(12.dp)
                                ) {
                                    ArtworkThumb(track = track, sizeDp = 48, cornerRadiusDp = 12)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = g.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.artist} — ${track.album}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = g.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = qualitySummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (track.isLossless) g.accent else g.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Grup 1: Pustaka & Tampilan
                                OptionsGroupCard(groupBgColor, groupBorderColor) {
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.PlaylistAdd,
                                        title = "Tambah ke Playlist",
                                        onClick = {
                                            onDismiss()
                                            onAddToPlaylist()
                                        }
                                    )
                                    OptionsHairlineDivider()
                                    OptionsMenuRow(
                                        icon = if (isFavorite) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Rounded.FavoriteBorder
                                        },
                                        title = if (isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit",
                                        active = isFavorite,
                                        onClick = {
                                            onToggleFavorite()
                                            onDismiss()
                                        }
                                    )
                                    OptionsHairlineDivider()
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.Lyrics,
                                        title = if (isLyricsOpen) "Kembali ke Artwork" else "Tampilkan Lirik",
                                        active = isLyricsOpen,
                                        onClick = {
                                            onToggleLyrics()
                                            onDismiss()
                                        }
                                    )
                                    OptionsHairlineDivider()
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.QueueMusic,
                                        title = "Antrean Putar",
                                        trailingText = "${state.queue.size} lagu",
                                        showChevron = true,
                                        onClick = { currentPage = OptionsPage.QUEUE }
                                    )
                                }

                                // Grup 2: Kontrol Pemutaran
                                OptionsGroupCard(groupBgColor, groupBorderColor) {
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.Speed,
                                        title = "Kecepatan Putar",
                                        trailingText = if (state.playbackSpeed == 1.0f) {
                                            "Normal"
                                        } else {
                                            "${state.playbackSpeed}x"
                                        },
                                        active = state.playbackSpeed != 1.0f,
                                        showChevron = true,
                                        onClick = { currentPage = OptionsPage.SPEED }
                                    )
                                    OptionsHairlineDivider()
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.Timer,
                                        title = "Timer Tidur",
                                        trailingText = state.sleepTimerMinutes?.let { "$it menit" } ?: "Nonaktif",
                                        active = state.sleepTimerMinutes != null,
                                        showChevron = true,
                                        onClick = { currentPage = OptionsPage.SLEEP_TIMER }
                                    )
                                    OptionsHairlineDivider()
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.Shuffle,
                                        title = "Mode Acak",
                                        trailingText = if (state.shuffleEnabled) "Aktif" else "Mati",
                                        active = state.shuffleEnabled,
                                        onClick = onToggleShuffle
                                    )
                                    OptionsHairlineDivider()
                                    OptionsMenuRow(
                                        icon = repeatIcon,
                                        title = "Mode Ulang",
                                        trailingText = repeatLabel,
                                        active = state.repeatMode != RepeatModeUi.OFF,
                                        onClick = onCycleRepeat
                                    )
                                }

                                // Grup 3: Informasi File
                                OptionsGroupCard(groupBgColor, groupBorderColor) {
                                    OptionsMenuRow(
                                        icon = Icons.Rounded.GraphicEq,
                                        title = "Detail Audio & Kualitas",
                                        trailingText = track.extension,
                                        showChevron = true,
                                        onClick = { currentPage = OptionsPage.AUDIO_INFO }
                                    )
                                }
                            }
                        }

                        OptionsPage.SPEED -> {
                            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SubPageHeader(
                                    title = "Kecepatan Putar",
                                    onBack = { currentPage = OptionsPage.MAIN }
                                )
                                Spacer(Modifier.height(8.dp))
                                OptionsGroupCard(groupBgColor, groupBorderColor) {
                                    speeds.forEachIndexed { idx, spd ->
                                        if (idx > 0) OptionsHairlineDivider()
                                        val selected = spd == state.playbackSpeed
                                        OptionsCheckRow(
                                            label = if (spd == 1.0f) "1.0x (Normal)" else "${spd}x",
                                            selected = selected,
                                            onClick = {
                                                onSetSpeed(spd)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        OptionsPage.SLEEP_TIMER -> {
                            val options = listOf<Int?>(null, 15, 30, 45, 60)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SubPageHeader(
                                    title = "Timer Tidur",
                                    onBack = { currentPage = OptionsPage.MAIN }
                                )
                                Spacer(Modifier.height(8.dp))
                                OptionsGroupCard(groupBgColor, groupBorderColor) {
                                    options.forEachIndexed { idx, mins ->
                                        if (idx > 0) OptionsHairlineDivider()
                                        OptionsCheckRow(
                                            label = mins?.let { "$it menit" } ?: "Nonaktif",
                                            selected = mins == state.sleepTimerMinutes,
                                            onClick = {
                                                onSetSleepTimer(mins)
                                                onDismiss()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        OptionsPage.QUEUE -> {
                            val queueListState = rememberLazyListState()
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SubPageHeader(
                                    title = "Antrean Putar (${state.queue.size})",
                                    onBack = if (initialPage == OptionsPage.MAIN) {
                                        { currentPage = OptionsPage.MAIN }
                                    } else {
                                        null
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                                LazyColumn(
                                    state = queueListState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    itemsIndexed(
                                        items = state.queue,
                                        key = { i, t -> "${t.id}_$i" }
                                    ) { index, item ->
                                        val active = index == state.currentIndex
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (active) g.accentSoft else Color.Transparent)
                                                .clickable {
                                                    onJumpToQueueIndex(index)
                                                    onDismiss()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            ArtworkThumb(
                                                track = item,
                                                sizeDp = 42,
                                                cornerRadiusDp = 10
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    color = if (active) g.accent else g.textPrimary,
                                                    fontWeight = if (active) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.artist,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = g.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OptionsPage.AUDIO_INFO -> {
                            val rows = buildList {
                                add("Judul" to track.title)
                                add("Artis" to track.artist)
                                add("Album" to track.album)
                                add("Format" to if (track.isLossless) "${track.extension} (Lossless)" else track.extension)
                                if (details.sampleRateHz > 0) {
                                    val khz = details.sampleRateHz / 1000f
                                    val fmt = if (khz % 1f == 0f) {
                                        "${khz.toInt()} kHz"
                                    } else {
                                        String.format(Locale.US, "%.1f kHz", khz)
                                    }
                                    add("Sample Rate" to fmt)
                                }
                                if (details.bitrateBps > 0) {
                                    add("Bitrate" to "${details.bitrateBps / 1000} kbps")
                                }
                                add("Durasi" to formatDuration(state.durationMs))
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SubPageHeader(
                                    title = "Detail Audio",
                                    onBack = { currentPage = OptionsPage.MAIN }
                                )
                                Spacer(Modifier.height(8.dp))
                                OptionsGroupCard(groupBgColor, groupBorderColor) {
                                    rows.forEachIndexed { idx, (label, value) ->
                                        if (idx > 0) OptionsHairlineDivider()
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = g.textMuted,
                                                modifier = Modifier.width(102.dp)
                                            )
                                            Text(
                                                text = value,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = g.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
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
private fun OptionsGroupCard(
    backgroundColor: Color,
    borderColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(backgroundColor)
            .border(0.7.dp, borderColor, RoundedCornerShape(18.dp)),
        content = content
    )
}

@Composable
private fun OptionsMenuRow(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    active: Boolean = false,
    showChevron: Boolean = false,
    onClick: () -> Unit
) {
    val g = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) g.accent else g.textPrimary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (active) g.accent else g.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) g.accent else g.textMuted
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = g.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun OptionsCheckRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val g = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) g.accent else g.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Aktif",
                tint = g.accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SubPageHeader(
    title: String,
    onBack: (() -> Unit)?
) {
    val g = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = g.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = g.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OptionsHairlineDivider() {
    val g = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 49.dp, end = 14.dp)
            .height(0.6.dp)
            .background(g.divider.copy(alpha = if (g.isDark) 0.55f else 0.7f))
    )
}
