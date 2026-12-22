package com.primadev.musicplay.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primadev.musicplay.data.Track
import com.primadev.musicplay.data.formatDuration
import com.primadev.musicplay.data.rememberAlbumArtwork
import com.primadev.musicplay.ui.theme.LiquidGlassSurface
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    expandedContentWidth: Dp,
    expandProgressProvider: () -> Float,
    isExpandedHitTarget: Boolean,
    onOpenPlayer: () -> Unit,
    onExpandFromCircle: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val artwork = rememberAlbumArtwork(track, targetSizePx = 160)
    val pillShape = RoundedCornerShape(32.dp)

    val currentOnSkipNext by rememberUpdatedState(onSkipNext)
    val currentOnSkipPrevious by rememberUpdatedState(onSkipPrevious)

    val dragOffsetX = remember { Animatable(0f) }
    val transitionFade = remember { Animatable(1f) }

    val triggerPx = with(density) { 54.dp.toPx() }
    val visualTriggerPx = with(density) { 42.dp.toPx() }
    val visualMaxPx = with(density) { 54.dp.toPx() }
    val minFlickDistancePx = with(density) { 18.dp.toPx() }
    val flickVelocityPx = with(density) { 420.dp.toPx() }
    val slideExitPx = with(density) { 48.dp.toPx() }
    val slideEnterPx = with(density) { 28.dp.toPx() }

    fun toVisualOffset(rawPx: Float): Float {
        val sign = if (rawPx < 0f) -1f else 1f
        val absRaw = abs(rawPx)
        val damped = if (absRaw <= triggerPx) {
            absRaw * 0.78f
        } else {
            visualTriggerPx + (absRaw - triggerPx) * 0.24f
        }
        return (sign * damped).coerceIn(-visualMaxPx, visualMaxPx)
    }

    fun settleBack() {
        scope.launch {
            launch {
                transitionFade.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 160)
                )
            }
            dragOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    fun triggerSkipTransition(direction: Float) {
        scope.launch {
            launch {
                transitionFade.animateTo(
                    targetValue = 0.12f,
                    animationSpec = tween(durationMillis = 105, easing = FastOutLinearInEasing)
                )
            }
            dragOffsetX.animateTo(
                targetValue = direction * slideExitPx,
                animationSpec = tween(durationMillis = 105, easing = FastOutLinearInEasing)
            )

            if (direction < 0f) {
                currentOnSkipNext()
            } else {
                currentOnSkipPrevious()
            }

            dragOffsetX.snapTo(-direction * slideEnterPx)
            launch {
                transitionFade.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 200)
                )
            }
            dragOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val swipeModifier = if (isExpandedHitTarget) {
        Modifier.pointerInput(isExpandedHitTarget) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                var totalDragPx = 0f
                var crossedThreshold = false

                val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    totalDragPx = overSlop
                } ?: return@awaitEachGesture

                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    dragOffsetX.stop()
                    transitionFade.snapTo(1f)
                    dragOffsetX.snapTo(toVisualOffset(totalDragPx))
                }

                var dragCompleted = false
                try {
                    dragCompleted = horizontalDrag(dragStart.id) { change ->
                        val deltaX = change.positionChange().x
                        if (deltaX != 0f) {
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            totalDragPx += deltaX

                            val nowCrossed = abs(totalDragPx) >= triggerPx
                            if (nowCrossed != crossedThreshold) {
                                crossedThreshold = nowCrossed
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }

                            val visual = toVisualOffset(totalDragPx)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                dragOffsetX.snapTo(visual)
                            }
                        }
                    }
                } finally {
                    if (!dragCompleted) {
                        settleBack()
                    }
                }

                if (dragCompleted) {
                    val velocityX = velocityTracker.calculateVelocity().x
                    val absDrag = abs(totalDragPx)
                    val skipByDistance = absDrag >= triggerPx
                    val skipByFlick = absDrag >= minFlickDistancePx &&
                            abs(velocityX) >= flickVelocityPx &&
                            velocityX * totalDragPx > 0f

                    if (skipByDistance || skipByFlick) {
                        if (!crossedThreshold) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        val dir = if (totalDragPx < 0f) -1f else 1f
                        triggerSkipTransition(dir)
                    } else {
                        settleBack()
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val ringTrackColor = if (g.isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        g.textPrimary.copy(alpha = 0.12f)
    }
    val ringActiveColor = if (isPlaying) g.accent else g.accent.copy(alpha = 0.58f)
    val textSlotWidth = (expandedContentWidth - 64.dp).coerceAtLeast(1.dp)

    LiquidGlassSurface(
        shape = pillShape,
        strong = true,
        blurRadius = 24.dp,
        elevation = 16.dp,
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxSize()
            .semantics {
                if (isExpandedHitTarget) {
                    customActions = listOf(
                        CustomAccessibilityAction("Lagu berikutnya") {
                            currentOnSkipNext()
                            true
                        },
                        CustomAccessibilityAction("Lagu sebelumnya") {
                            currentOnSkipPrevious()
                            true
                        }
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (isExpandedHitTarget) {
                    onOpenPlayer()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExpandFromCircle()
                }
            }
            .then(swipeModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(pillShape)
        ) {
            // Ikon petunjuk "Sebelumnya" di kiri (hanya tampil saat swipe ke kanan)
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = null,
                tint = g.accent,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp)
                    .size(22.dp)
                    .graphicsLayer {
                        val raw = (dragOffsetX.value / visualTriggerPx).coerceIn(0f, 1.2f)
                        val armed = raw >= 0.98f
                        alpha = if (raw <= 0.08f) {
                            0f
                        } else if (armed) {
                            1f
                        } else {
                            (raw * 0.55f).coerceIn(0f, 0.55f)
                        } * transitionFade.value
                        val s = if (armed) 1.08f else 0.72f + 0.24f * raw.coerceAtMost(1f)
                        scaleX = s
                        scaleY = s
                    }
            )

            // Ikon petunjuk "Berikutnya" di kanan (hanya tampil saat swipe ke kiri)
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = null,
                tint = g.accent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .size(22.dp)
                    .graphicsLayer {
                        val raw = (-dragOffsetX.value / visualTriggerPx).coerceIn(0f, 1.2f)
                        val armed = raw >= 0.98f
                        alpha = if (raw <= 0.08f) {
                            0f
                        } else if (armed) {
                            1f
                        } else {
                            (raw * 0.55f).coerceIn(0f, 0.55f)
                        } * transitionFade.value
                        val s = if (armed) 1.08f else 0.72f + 0.24f * raw.coerceAtMost(1f)
                        scaleX = s
                        scaleY = s
                    }
            )

            // Konten utama yang ikut meluncur elastis saat swipe
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val dx = dragOffsetX.value
                        translationX = dx
                        val dragDim = (abs(dx) / visualTriggerPx).coerceIn(0f, 1f) * 0.24f
                        alpha = (1f - dragDim) * transitionFade.value
                    }
            ) {
                // Slot cover bulat 64x64: selalu tepat di x = 0, dead-center saat menyusut jadi lingkaran!
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.size(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 2.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            drawArc(
                                color = ringTrackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx)
                            )
                            if (progress > 0.002f) {
                                drawArc(
                                    color = ringActiveColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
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
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Judul, artis, & waktu mulai/total: dikunci di x = 64.dp (tanpa requiredWidth!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 64.dp)
                        .fillMaxHeight()
                        .layout { measurable, constraints ->
                            val targetPx = textSlotWidth.roundToPx().coerceAtLeast(1)
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = targetPx, maxWidth = targetPx)
                            )
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .graphicsLayer {
                            val e = expandProgressProvider().coerceIn(0f, 1f)
                            val reveal = ((e - 0.25f) / 0.55f).coerceIn(0f, 1f)
                            alpha = reveal
                            translationX = (1f - reveal) * -10.dp.toPx()
                        }
                        .padding(end = 14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = g.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.5.sp,
                            color = g.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatDuration(positionMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPlaying) g.accent else g.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontSize = 10.sp,
                            color = g.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
