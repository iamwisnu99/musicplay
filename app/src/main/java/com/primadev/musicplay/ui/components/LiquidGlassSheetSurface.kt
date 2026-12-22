package com.primadev.musicplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.primadev.musicplay.ui.theme.LocalGlassPalette

/**
 * Container Bottom Sheet full-fill edge-to-edge (penuh kiri-kanan & memanjang
 * sampai balik navigation bar), bergaya Liquid Glass modern tanpa garis batas.
 */
@Composable
fun LiquidGlassSheetSurface(
    modifier: Modifier = Modifier,
    topCornerRadius: Dp = 30.dp,
    showHandle: Boolean = true,
    includeNavigationBarPadding: Boolean = false,
    content: @Composable ColumnScope.(bottomInset: Dp) -> Unit
) {
    val g = LocalGlassPalette.current
    val sheetShape = remember(topCornerRadius) {
        RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius)
    }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val topGlass = if (g.isDark) {
        Color(0xFF1A2236).copy(alpha = 0.88f)
    } else {
        Color(0xFFF7FAFF).copy(alpha = 0.90f)
    }
    val bottomGlass = if (g.isDark) {
        Color(0xFF0E1320).copy(alpha = 0.95f)
    } else {
        Color(0xFFEBF1FC).copy(alpha = 0.96f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 24.dp,
                shape = sheetShape,
                ambientColor = Color.Black.copy(alpha = if (g.isDark) 0.45f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (g.isDark) 0.45f else 0.16f)
            )
            .clip(sheetShape)
            .drawBehind {
                // 1. Lapisan air kaca translusen (tanpa outline/stroke sama sekali)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to topGlass,
                        0.55f to Color.Transparent.let {
                            if (g.isDark) Color(0xFF131929).copy(alpha = 0.92f)
                            else Color(0xFFF1F5FD).copy(alpha = 0.93f)
                        },
                        1.0f to bottomGlass
                    )
                )

                // 2. Bias warna aksen lembut di sudut kanan atas & bawah (efek refraksi air)
                if (size.width > 1f && size.height > 1f) {
                    val topOrbRadius = size.width * 0.72f
                    val topOrbCenter = Offset(size.width * 0.85f, size.height * 0.06f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                g.accent.copy(alpha = if (g.isDark) 0.16f else 0.10f),
                                Color.Transparent
                            ),
                            center = topOrbCenter,
                            radius = topOrbRadius
                        ),
                        radius = topOrbRadius,
                        center = topOrbCenter
                    )

                    val lowOrbRadius = size.width * 0.65f
                    val lowOrbCenter = Offset(size.width * 0.14f, size.height * 0.88f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                g.accent.copy(alpha = if (g.isDark) 0.10f else 0.07f),
                                Color.Transparent
                            ),
                            center = lowOrbCenter,
                            radius = lowOrbRadius
                        ),
                        radius = lowOrbRadius,
                        center = lowOrbCenter
                    )
                }

                // 3. Pantulan spekular halus di bagian atas seperti permukaan air cembung (bukan garis border)
                val sheenHeight = 56.dp.toPx().coerceAtMost(size.height * 0.3f)
                if (sheenHeight > 1f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color.White.copy(alpha = if (g.isDark) 0.11f else 0.72f),
                            0.55f to Color.White.copy(alpha = if (g.isDark) 0.02f else 0.14f),
                            1.00f to Color.Transparent
                        ),
                        size = Size(size.width, sheenHeight)
                    )
                }
            }
            // Penangkap sentuhan agar tap di area kosong tidak tembus ke Now Playing di belakang
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(bottom = if (includeNavigationBarPadding) bottomInset else 0.dp)
    ) {
        if (showHandle) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(g.textMuted.copy(alpha = if (g.isDark) 0.34f else 0.28f))
            )
            Spacer(Modifier.height(12.dp))
        }

        content(bottomInset)
    }
}

/**
 * Grup opsi bergaya Liquid Glass tanpa garis pemisah (mengandalkan perbedaan
 * tone kaca & jarak antar elemen agar tampilan bersih dan modern).
 */
@Composable
fun LiquidGlassOptionGroup(
    modifier: Modifier = Modifier,
    spacing: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val groupShape = RoundedCornerShape(22.dp)
    val groupTint = if (g.isDark) {
        Color.White.copy(alpha = 0.065f)
    } else {
        Color.White.copy(alpha = 0.62f)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        modifier = modifier
            .fillMaxWidth()
            .clip(groupShape)
            .background(groupTint)
            .padding(vertical = 6.dp, horizontal = 6.dp),
        content = content
    )
}

/**
 * Item baris tunggal di dalam LiquidGlassOptionGroup (tanpa border & ripple rapi).
 */
@Composable
fun LiquidGlassOptionItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    val g = LocalGlassPalette.current
    val rowShape = RoundedCornerShape(16.dp)
    val rowBg = if (highlighted) {
        g.accent.copy(alpha = if (g.isDark) 0.20f else 0.12f)
    } else {
        Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        content()
    }
}
