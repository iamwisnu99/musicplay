package com.primadev.musicplay.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.primadev.musicplay.ui.theme.LocalGlassPalette

@Composable
fun LiquidProgressBar(
    progressProvider: () -> Float,
    isDragging: Boolean,
    onDragStart: (Float) -> Unit,
    onDragUpdate: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onAccessibilitySeek: ((Float) -> Unit)? = null
) {
    val g = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragUpdate by rememberUpdatedState(onDragUpdate)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentOnAccessibilitySeek by rememberUpdatedState(onAccessibilitySeek ?: onDragEnd)

    // Lintasan ramping saat diam, membesar kenyal saat ditekan atau digeser
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 11.dp else 6.dp,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquidTrackHeight"
    )
    val dragHighlight by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquidDragHighlight"
    )

    val inactiveColor = if (g.isDark) {
        Color.White.copy(alpha = 0.20f)
    } else {
        g.textPrimary.copy(alpha = 0.14f)
    }
    val activeColor = g.accent
    val trackPath = remember { Path() }

    val gestureModifier = if (enabled) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val trackWidth = size.width.toFloat().coerceAtLeast(1f)
                val startFrac = (down.position.x / trackWidth).coerceIn(0f, 1f)
                down.consume()

                var latestFrac = startFrac
                var finished = false
                var lastEdge = if (startFrac == 0f || startFrac == 1f) startFrac else -1f

                try {
                    currentOnDragStart(startFrac)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        val nextFrac = (change.position.x / trackWidth).coerceIn(0f, 1f)
                        if (nextFrac != latestFrac) {
                            latestFrac = nextFrac
                            val atEdge = nextFrac == 0f || nextFrac == 1f
                            if (atEdge && nextFrac != lastEdge) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                lastEdge = nextFrac
                            } else if (!atEdge) {
                                lastEdge = -1f
                            }
                            currentOnDragUpdate(nextFrac)
                        }
                    }
                    finished = true
                    currentOnDragEnd(latestFrac)
                } finally {
                    if (!finished) currentOnDragCancel()
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .semantics {
                val current = progressProvider().coerceIn(0f, 1f)
                progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        currentOnAccessibilitySeek(target.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .then(gestureModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fraction = progressProvider().coerceIn(0f, 1f)
            val trackH = trackHeight.toPx()
            val corner = trackH / 2f
            val topY = (size.height - trackH) / 2f
            val fillW = size.width * fraction

            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(corner, corner)
            )

            if (fillW > 0.5f) {
                trackPath.reset()
                trackPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = topY,
                        right = size.width,
                        bottom = topY + trackH,
                        cornerRadius = CornerRadius(corner, corner)
                    )
                )
                clipPath(trackPath) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                activeColor.copy(alpha = 0.86f),
                                activeColor
                            ),
                            startX = 0f,
                            endX = fillW.coerceAtLeast(1f)
                        ),
                        topLeft = Offset(0f, topY),
                        size = Size(fillW, trackH)
                    )

                    if (dragHighlight > 0.01f) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.28f * dragHighlight),
                            topLeft = Offset(0f, topY),
                            size = Size(fillW, trackH * 0.42f)
                        )
                    }
                }

                // Pendaran radial halus di ujung progres hanya muncul ketika digeser
                if (dragHighlight > 0.01f && size.width > trackH) {
                    val edgeX = fillW.coerceIn(corner, size.width - corner)
                    val glowRadius = trackH * 1.45f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                activeColor.copy(alpha = 0.38f * dragHighlight),
                                Color.Transparent
                            ),
                            center = Offset(edgeX, size.height / 2f),
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = Offset(edgeX, size.height / 2f)
                    )
                }
            }
        }
    }
}
