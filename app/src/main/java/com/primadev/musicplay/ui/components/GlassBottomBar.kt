package com.primadev.musicplay.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primadev.musicplay.data.LibraryTab
import com.primadev.musicplay.ui.theme.LiquidGlassSurface
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import kotlin.math.floor

@Composable
fun GlassBottomBar(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
    pagePositionProvider: () -> Float = { selectedTab.ordinal.toFloat() },
    tabsContentWidth: Dp? = null,
    hasTrackFractionProvider: () -> Float = { 0f },
    collapseProgressProvider: () -> Float = { 0f },
    showChevronHitTarget: Boolean = false,
    onCollapseMiniPlayer: () -> Unit = {}
) {
    val g = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dockShape = RoundedCornerShape(32.dp)
    val capsuleShape = RoundedCornerShape(27.dp)

    val tabs = LibraryTab.entries

    LiquidGlassSurface(
        shape = dockShape,
        strong = true,
        blurRadius = 24.dp,
        elevation = 16.dp,
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(dockShape)
        ) {
            // Lapisan 1: Bar 4 tab menempel di sisi kanan (nol centering offset saat menyusut)
            val tabsWidthModifier = if (tabsContentWidth != null) {
                Modifier.layout { measurable, constraints ->
                    val targetPx = tabsContentWidth.roundToPx().coerceAtLeast(1)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = targetPx, maxWidth = targetPx)
                    )
                    val layoutW = constraints.maxWidth
                    layout(layoutW, placeable.height) {
                        placeable.placeRelative(layoutW - placeable.width, 0)
                    }
                }
            } else {
                Modifier.fillMaxWidth()
            }

            BoxWithConstraints(
                modifier = tabsWidthModifier
                    .fillMaxHeight()
                    .graphicsLayer {
                        val c = collapseProgressProvider().coerceIn(0f, 1f)
                        alpha = (1f - c * 1.95f).coerceIn(0f, 1f)
                        val s = 1f - 0.14f * c
                        scaleX = s
                        scaleY = s
                        translationX = c * 8.dp.toPx()
                    }
                    .padding(horizontal = 5.dp, vertical = 5.dp)
            ) {
                val tabWidth = maxWidth / tabs.size
                val tabWidthPx = with(density) { tabWidth.toPx() }

                val capsuleFill = if (g.isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.20f),
                            g.accentSoft.copy(alpha = 0.30f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.90f),
                            g.accentSoft.copy(alpha = 0.22f)
                        )
                    )
                }
                val capsuleRim = Brush.linearGradient(
                    colors = listOf(
                        g.rimTop,
                        g.accent.copy(alpha = if (g.isDark) 0.35f else 0.16f),
                        g.rimBottom
                    ),
                    start = Offset.Zero,
                    end = Offset(120f, 120f)
                )

                // Kapsul aktif cair mengikuti jari di HorizontalPager
                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val raw = pagePositionProvider().coerceIn(0f, (tabs.size - 1).toFloat())
                            val frac = raw - floor(raw)
                            val stretchBell = 4f * frac * (1f - frac)
                            translationX = raw * tabWidthPx
                            scaleX = 1f + 0.12f * stretchBell
                            scaleY = 1f - 0.08f * stretchBell
                        }
                        .clip(capsuleShape)
                        .background(capsuleFill)
                        .border(width = 0.85.dp, brush = capsuleRim, shape = capsuleShape)
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == selectedTab
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()

                        val iconTint by animateColorAsState(
                            targetValue = if (selected) g.accent else g.textMuted,
                            animationSpec = tween(durationMillis = 200),
                            label = "tabIconTint"
                        )
                        val tapScale by animateFloatAsState(
                            targetValue = when {
                                pressed -> 0.88f
                                selected -> 1.08f
                                else -> 1f
                            },
                            animationSpec = spring(
                                dampingRatio = 0.62f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tabScale"
                        )

                        val icon = when (tab) {
                            LibraryTab.SONGS -> Icons.Rounded.LibraryMusic
                            LibraryTab.ALBUMS -> Icons.Rounded.Album
                            LibraryTab.ARTISTS -> Icons.Rounded.Person
                            LibraryTab.PLAYLISTS -> Icons.AutoMirrored.Rounded.PlaylistPlay
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(capsuleShape)
                                .clickable(
                                    enabled = !showChevronHitTarget,
                                    interactionSource = interactionSource,
                                    indication = null
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        val hasT = hasTrackFractionProvider().coerceIn(0f, 1f)
                                        translationY = -(1f - hasT) * 7.dp.toPx()
                                        scaleX = tapScale
                                        scaleY = tapScale
                                    }
                            )

                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = iconTint,
                                modifier = Modifier.graphicsLayer {
                                    val hasT = hasTrackFractionProvider().coerceIn(0f, 1f)
                                    translationY = 10.5.dp.toPx()
                                    alpha = (1f - hasT * 2.2f).coerceIn(0f, 1f)
                                }
                            )
                        }
                    }
                }
            }

            // Lapisan 2: Ikon "<" (hanya tampil saat ada musik & nav menyusut di sisi kanan)
            val chevronModifier = Modifier
                .fillMaxSize()
                .then(
                    if (showChevronHitTarget) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCollapseMiniPlayer()
                        }
                    } else {
                        Modifier
                    }
                )

            Box(
                modifier = chevronModifier,
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Kecilkan mini player",
                    tint = g.textPrimary,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer {
                            val c = collapseProgressProvider().coerceIn(0f, 1f)
                            val reveal = ((c - 0.36f) / 0.54f).coerceIn(0f, 1f)
                            alpha = reveal
                            val s = 0.72f + 0.28f * reveal
                            scaleX = s
                            scaleY = s
                            translationX = -(1f - reveal) * 5.dp.toPx()
                        }
                )
            }
        }
    }
}
