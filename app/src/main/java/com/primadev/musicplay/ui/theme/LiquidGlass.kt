package com.primadev.musicplay.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * State warna aura bersama (dibaca khusus di fase Draw agar 0 recomposition saat animasi).
 */
@Immutable
class DynamicAuraState(
    val primary: State<Color>,
    val secondary: State<Color>,
    val tertiary: State<Color>
)

/**
 * Brush radial multi-stop sebagai pengganti .blur(80.dp) — bebas banding & jauh lebih ringan.
 */
fun smoothAuraBrush(color: Color, center: Offset, radius: Float): Brush =
    Brush.radialGradient(
        0.00f to color,
        0.38f to color.copy(alpha = color.alpha * 0.68f),
        0.72f to color.copy(alpha = color.alpha * 0.22f),
        1.00f to Color.Transparent,
        center = center,
        radius = radius
    )

@Stable
class GlassBackdropState(
    val layer: GraphicsLayer
) {
    var rootOffset by mutableStateOf(Offset.Zero)
    var readScrollSignal by mutableStateOf<() -> Int>({ 0 })
    var animTick by mutableIntStateOf(0)
}

val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdropState?> { null }

fun Modifier.recordLiquidBackdrop(state: GlassBackdropState): Modifier = this
    .onGloballyPositioned { coords ->
        state.rootOffset = coords.positionInRoot()
    }
    .drawWithContent {
        @Suppress("UNUSED_EXPRESSION")
        state.animTick
        state.readScrollSignal()
        state.layer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(state.layer)
    }


@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    blurRadius: Dp = 22.dp,
    elevation: Dp = 14.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current
    val blurPx = with(density) { blurRadius.toPx() }
    var surfaceOffset by remember { mutableStateOf(Offset.Zero) }

    val baseFill = if (strong) g.glassStrong else g.glassFill
    val shadowColor = if (g.isDark) Color.Black.copy(alpha = 0.50f) else Color(0x2119243A)
    val specularTop = if (g.isDark) DarkGlassSpecular else LightGlassSpecular
    val chromaticTint = if (g.isDark) DarkGlassChromatic else LightGlassChromatic

    val bodyTintBrush = Brush.verticalGradient(
        colors = listOf(
            baseFill.copy(alpha = (baseFill.alpha + 0.14f).coerceAtMost(0.92f)),
            baseFill.copy(alpha = (baseFill.alpha - 0.04f).coerceAtLeast(0.10f)),
            baseFill.copy(alpha = (baseFill.alpha + 0.06f).coerceAtMost(0.88f))
        )
    )

    val diagonalSheen = Brush.linearGradient(
        colors = listOf(
            specularTop.copy(alpha = specularTop.alpha * 0.65f),
            Color.Transparent,
            chromaticTint
        ),
        start = Offset.Zero,
        end = Offset(520f, 320f)
    )

    val rimBrush = Brush.linearGradient(
        colors = listOf(
            g.rimTop,
            g.rimBottom.copy(alpha = g.rimBottom.alpha * 0.55f),
            g.rimTop.copy(alpha = g.rimTop.alpha * 0.65f)
        ),
        start = Offset.Zero,
        end = Offset(220f, 260f)
    )

    val fallbackExtraAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0f else 0.18f

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
                clip = false
            )
            .clip(shape)
            .onGloballyPositioned { coords ->
                surfaceOffset = coords.positionInRoot()
            },
        contentAlignment = contentAlignment
    ) {
        if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        renderEffect = BlurEffect(
                            radiusX = blurPx,
                            radiusY = blurPx,
                            edgeTreatment = TileMode.Clamp
                        )
                    }
                    .drawBehind {
                        backdrop.readScrollSignal()
                        @Suppress("UNUSED_EXPRESSION")
                        backdrop.animTick

                        val dx = -(surfaceOffset.x - backdrop.rootOffset.x)
                        val dy = -(surfaceOffset.y - backdrop.rootOffset.y)
                        translate(left = dx, top = dy) {
                            drawLayer(backdrop.layer)
                        }
                    }
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(bodyTintBrush)
                .background(
                    if (fallbackExtraAlpha > 0f) {
                        baseFill.copy(alpha = fallbackExtraAlpha)
                    } else {
                        Color.Transparent
                    }
                )
                .background(diagonalSheen)
                .border(width = 0.9.dp, brush = rimBrush, shape = shape)
        )

        content()
    }
}

@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    strong: Boolean = false,
    elevation: Dp = 8.dp
): Modifier {
    val g = LocalGlassPalette.current
    val baseFill = if (strong) g.glassStrong else g.glassFill
    val shadowColor = if (g.isDark) Color.Black.copy(alpha = 0.45f) else Color(0x1C1E293B)

    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            baseFill.copy(alpha = (baseFill.alpha + 0.14f).coerceAtMost(0.94f)),
            baseFill
        )
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            g.rimTop,
            g.rimBottom.copy(alpha = g.rimBottom.alpha * 0.5f),
            g.rimTop.copy(alpha = g.rimTop.alpha * 0.55f)
        ),
        start = Offset.Zero,
        end = Offset(140f, 240f)
    )

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor,
            clip = false
        )
        .clip(shape)
        .background(fillBrush)
        .border(width = 0.85.dp, brush = rimBrush, shape = shape)
}

/**
 * Kanvas latar 60% adaptif mengikuti artwork lagu tanpa blur pass penuh layar.
 */
@Composable
fun AmbientLiquidBackdrop(
    modifier: Modifier = Modifier,
    auraState: DynamicAuraState? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalGlassPalette.current
    val orbAlpha = if (g.isDark) 0.90f else 0.86f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(g.canvas)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // Dibaca hanya di Draw phase -> nol recomposition saat warna morphing!
                    val cA = (auraState?.primary?.value ?: g.auraA).copy(alpha = orbAlpha)
                    val cB = (auraState?.secondary?.value ?: g.auraB).copy(alpha = orbAlpha * 0.92f)
                    val cC = (auraState?.tertiary?.value ?: g.auraA).copy(alpha = orbAlpha * 0.72f)

                    val centerA = Offset(size.width * 0.14f, size.height * 0.10f)
                    val radiusA = size.width * 0.98f
                    drawCircle(
                        brush = smoothAuraBrush(cA, centerA, radiusA),
                        radius = radiusA,
                        center = centerA
                    )

                    val centerB = Offset(size.width * 0.88f, size.height * 0.36f)
                    val radiusB = size.width * 0.92f
                    drawCircle(
                        brush = smoothAuraBrush(cB, centerB, radiusB),
                        radius = radiusB,
                        center = centerB
                    )

                    val centerC = Offset(size.width * 0.28f, size.height * 0.92f)
                    val radiusC = size.width * 1.02f
                    drawCircle(
                        brush = smoothAuraBrush(cC, centerC, radiusC),
                        radius = radiusC,
                        center = centerC
                    )
                }
        )

        content()
    }
}
