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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.primadev.musicplay.data.LibraryTab
import com.primadev.musicplay.data.Track
import kotlin.math.roundToInt

private fun lerpF(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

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
    // Simpan lagu terakhir agar animasi keluar tidak berkedip kosong
    var lastTrack by remember { mutableStateOf<Track?>(null) }
    if (track != null) lastTrack = track
    val displayTrack = track ?: lastTrack
    val hasTrack = track != null

    // Disimpan sebagai State<Float> (tanpa `by`) supaya tidak memicu recomposition tiap frame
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

    val dockRevealProvider: () -> Float = remember(sheetProgressProvider) {
        {
            val p = sheetProgressProvider().coerceIn(0f, 1f)
            val raw = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
            raw * raw * (3f - 2f * raw) // smoothstep: lembut & selaras di sepanjang drag
        }
    }

    val effectiveExpandProvider: () -> Float = remember(manualExpandState, dockRevealProvider) {
        {
            manualExpandState.value * dockRevealProvider()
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
        val gapPx = with(density) { gapDp.toPx() }
        val dockHeightPx = with(density) { circleSizeDp.roundToPx() }
        val expandedSlotWidthPx = with(density) { expandedSlotWidthDp.toPx() }

        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .height(circleSizeDp)
                .graphicsLayer {
                    if (hasTrackState.value > 0.01f) {
                        val reveal = dockRevealProvider()
                        translationY = (1f - reveal) * 28.dp.toPx()
                        val s = 0.90f + 0.10f * reveal
                        scaleX = s
                        scaleY = s
                        alpha = 0.55f + 0.45f * reveal
                    } else {
                        translationY = 0f
                        scaleX = 1f
                        scaleY = 1f
                        alpha = 1f
                    }
                },
            content = {
                GlassBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = onSelectTab,
                    pagePositionProvider = pagePositionProvider,
                    tabsContentWidth = if (hasTrack) expandedSlotWidthDp else maxWidth,
                    hasTrackFractionProvider = { hasTrackState.value },
                    collapseProgressProvider = effectiveExpandProvider,
                    showChevronHitTarget = showChevronHitTarget,
                    onCollapseMiniPlayer = onCollapseMiniPlayer
                )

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
            }
        ) { measurables, constraints ->
            val hasT = hasTrackState.value.coerceIn(0f, 1f)
            val effExpand = effectiveExpandProvider().coerceIn(0f, 1f)

            val splitLeftPx = lerpF(expandedSlotWidthPx, circleSizePx, effExpand)
            val splitRightPx = lerpF(circleSizePx, expandedSlotWidthPx, effExpand)

            // Saat lagu pertama mulai, nav geser membuka ruang dulu baru mini player muncul (nol tumpang tindih)
            val leftEnterT = (hasT * 1.6f).coerceIn(0f, 1f)
            val rightEnterT = ((hasT - 0.35f) / 0.65f).coerceIn(0f, 1f)

            val leftW = lerpF(totalWidthPx, splitLeftPx, leftEnterT)
                .roundToInt()
                .coerceIn(circleSizePx.roundToInt(), constraints.maxWidth)
            val rightW = splitRightPx
                .roundToInt()
                .coerceIn(circleSizePx.roundToInt(), constraints.maxWidth)

            val leftPlaceable = measurables[0].measure(
                Constraints.fixed(leftW, dockHeightPx)
            )
            val rightPlaceable = measurables[1].measure(
                Constraints.fixed(rightW, dockHeightPx)
            )

            layout(constraints.maxWidth, dockHeightPx) {
                leftPlaceable.placeRelative(0, 0)

                if (rightEnterT > 0.005f && displayTrack != null) {
                    val rightX = (constraints.maxWidth - rightW).coerceAtLeast(0)
                    rightPlaceable.placeRelativeWithLayer(
                        x = rightX,
                        y = 0
                    ) {
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        val s = 0.80f + 0.20f * rightEnterT
                        scaleX = s
                        scaleY = s
                        alpha = rightEnterT
                    }
                }
            }
        }
    }
}
