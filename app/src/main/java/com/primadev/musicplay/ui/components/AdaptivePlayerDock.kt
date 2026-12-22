package com.primadev.musicplay.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.primadev.musicplay.data.LibraryTab
import com.primadev.musicplay.data.Track
import kotlin.math.roundToInt

private fun lerpF(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun smoothStepDock(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
fun AdaptivePlayerDock(
    selectedTab: LibraryTab,
    pagePositionProvider: () -> Float,
    track: Track?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    isMiniPlayerExpanded: Boolean,
    sheetProgressProvider: () -> Float,
    onSelectTab: (LibraryTab) -> Unit,
    onCollapseMiniPlayer: () -> Unit,
    onExpandMiniPlayer: () -> Unit,
    onOpenPlayer: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastTrack by remember { mutableStateOf<Track?>(null) }
    if (track != null) lastTrack = track
    val displayTrack = track ?: lastTrack
    val hasTrack = track != null

    val hasTrackState = animateFloatAsState(
        targetValue = if (hasTrack) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dockHasTrack"
    )
    val manualExpandState = animateFloatAsState(
        targetValue = if (isMiniPlayerExpanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "dockExpandMorph"
    )

    // Dock kanan selesai menyusut jadi "<" dan ruang kiri siap penuh di p = 0.75f
    val dockRevealProvider: () -> Float = remember(sheetProgressProvider) {
        {
            val p = sheetProgressProvider().coerceIn(0f, 1f)
            smoothStepDock(0.10f, 0.75f, p)
        }
    }

    val effectiveExpandProvider: () -> Float = remember(manualExpandState, dockRevealProvider) {
        {
            manualExpandState.value * dockRevealProvider()
        }
    }

    // WAJIB dikali hasTrackState.value agar saat belum ada lagu nav tidak pernah berubah jadi "<"
    val effectiveCollapseProvider: () -> Float = remember(
        hasTrackState,
        manualExpandState,
        dockRevealProvider
    ) {
        {
            hasTrackState.value * manualExpandState.value * dockRevealProvider()
        }
    }

    val showChevronHitTarget = hasTrack && isMiniPlayerExpanded

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val circleSizeDp = 64.dp
        val gapDp = 10.dp
        val expandedSlotWidthDp = (maxWidth - circleSizeDp - gapDp).coerceAtLeast(circleSizeDp)

        val totalWidthPx = with(density) { maxWidth.toPx() }
        val circleSizePx = with(density) { circleSizeDp.toPx() }
        val dockHeightPx = with(density) { circleSizeDp.roundToPx() }
        val expandedSlotWidthPx = with(density) { expandedSlotWidthDp.toPx() }

        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .height(circleSizeDp),
            content = {
                // Anak 0: MiniPlayerBar (ditempatkan di KIRI: x = 0)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (displayTrack != null) {
                        MiniPlayerBar(
                            track = displayTrack,
                            isPlaying = isPlaying,
                            positionMs = positionMs,
                            durationMs = durationMs,
                            expandedContentWidth = expandedSlotWidthDp,
                            expandProgressProvider = effectiveExpandProvider,
                            isExpandedHitTarget = isMiniPlayerExpanded,
                            onOpenPlayer = onOpenPlayer,
                            onExpandFromCircle = onExpandMiniPlayer,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious
                        )
                    }
                }

                // Anak 1: GlassBottomBar (ditempatkan di KANAN: x = maxWidth - navW)
                GlassBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = onSelectTab,
                    pagePositionProvider = pagePositionProvider,
                    tabsContentWidth = if (hasTrack) expandedSlotWidthDp else maxWidth,
                    hasTrackFractionProvider = { hasTrackState.value },
                    collapseProgressProvider = effectiveCollapseProvider,
                    showChevronHitTarget = showChevronHitTarget,
                    onCollapseMiniPlayer = onCollapseMiniPlayer
                )
            }
        ) { measurables, constraints ->
            val hasT = hasTrackState.value.coerceIn(0f, 1f)
            val effExpand = effectiveExpandProvider().coerceIn(0f, 1f)
            val sheetP = sheetProgressProvider().coerceIn(0f, 1f)

            val splitMiniPx = lerpF(circleSizePx, expandedSlotWidthPx, effExpand)
            val splitNavPx = lerpF(expandedSlotWidthPx, circleSizePx, effExpand)

            // Saat lagu pertama mulai diputar, nav menyusut ke kanan dulu baru mini player muncul di kiri
            val navEnterT = (hasT * 1.6f).coerceIn(0f, 1f)
            val miniEnterT = ((hasT - 0.35f) / 0.65f).coerceIn(0f, 1f)

            val miniW = splitMiniPx
                .roundToInt()
                .coerceIn(circleSizePx.roundToInt(), constraints.maxWidth)
            val navW = lerpF(totalWidthPx, splitNavPx, navEnterT)
                .roundToInt()
                .coerceIn(circleSizePx.roundToInt(), constraints.maxWidth)

            val miniPlaceable = measurables[0].measure(
                Constraints.fixed(miniW, dockHeightPx)
            )
            val navPlaceable = measurables[1].measure(
                Constraints.fixed(navW, dockHeightPx)
            )

            layout(constraints.maxWidth, dockHeightPx) {
                // Mini player di KIRI; saat NowPlayingSheet turun, memudar masuk tepat saat pill mendarat
                if (miniEnterT > 0.005f && displayTrack != null) {
                    val morphLandingAlpha = smoothStepDock(0.62f, 0.88f, sheetP)
                    miniPlaceable.placeRelativeWithLayer(
                        x = 0,
                        y = 0
                    ) {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        val s = 0.80f + 0.20f * miniEnterT
                        scaleX = s
                        scaleY = s
                        alpha = miniEnterT * morphLandingAlpha
                    }
                }

                // Nav menu di KANAN; saat tidak ada lagu, navW = maxWidth sehingga x = 0 (penuh!)
                val navX = (constraints.maxWidth - navW).coerceAtLeast(0)
                navPlaceable.placeRelativeWithLayer(
                    x = navX,
                    y = 0
                ) {
                    if (hasT > 0.01f) {
                        val lift = smoothStepDock(0.08f, 0.85f, sheetP)
                        translationY = (1f - lift) * 18.dp.toPx()
                        val s = 0.92f + 0.08f * lift
                        scaleX = s
                        scaleY = s
                        alpha = 0.45f + 0.55f * lift
                    } else {
                        translationY = 0f
                        scaleX = 1f
                        scaleY = 1f
                        alpha = 1f
                    }
                }
            }
        }
    }
}
