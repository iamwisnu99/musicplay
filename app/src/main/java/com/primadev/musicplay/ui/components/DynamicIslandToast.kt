package com.primadev.musicplay.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val TOAST_SPLIT = 0.42f
private const val DEFAULT_TOAST_DURATION_MS = 3_000L

enum class IslandToastTone {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class IslandToastItem(
    val id: Long,
    val message: String,
    val tone: IslandToastTone = IslandToastTone.INFO,
    val icon: ImageVector? = null,
    val durationMs: Long = DEFAULT_TOAST_DURATION_MS
)

internal enum class ToastCommand {
    NONE,
    SHOW,
    DISMISS
}

@Stable
class DynamicIslandToastHostState {
    private var nextId by mutableLongStateOf(1L)

    var pendingToast by mutableStateOf<IslandToastItem?>(null)
        private set

    internal var commandSeq by mutableIntStateOf(0)
        private set

    internal var lastCommand by mutableStateOf(ToastCommand.NONE)
        private set

    fun show(
        message: String,
        tone: IslandToastTone = IslandToastTone.INFO,
        icon: ImageVector? = null,
        durationMs: Long = DEFAULT_TOAST_DURATION_MS
    ) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        pendingToast = IslandToastItem(
            id = nextId++,
            message = clean,
            tone = tone,
            icon = icon,
            durationMs = durationMs.coerceAtLeast(1_500L)
        )
        lastCommand = ToastCommand.SHOW
        commandSeq++
    }

    fun dismiss() {
        if (pendingToast == null && lastCommand != ToastCommand.SHOW) return
        lastCommand = ToastCommand.DISMISS
        commandSeq++
    }
}

val LocalIslandToast = compositionLocalOf<DynamicIslandToastHostState?> { null }

@Composable
fun rememberDynamicIslandToastHostState(): DynamicIslandToastHostState =
    remember { DynamicIslandToastHostState() }

private fun lerpIT(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun smoothStepIT(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun toastTint(tone: IslandToastTone): Color = when (tone) {
    IslandToastTone.INFO -> Color(0xFFFFFFFF)
    IslandToastTone.SUCCESS -> Color(0xFF34D399)
    IslandToastTone.WARNING -> Color(0xFFFBBF24)
    IslandToastTone.ERROR -> Color(0xFFF87171)
}

private fun toastIcon(item: IslandToastItem): ImageVector = item.icon ?: when (item.tone) {
    IslandToastTone.INFO -> Icons.Rounded.Info
    IslandToastTone.SUCCESS -> Icons.Rounded.CheckCircle
    IslandToastTone.WARNING -> Icons.Rounded.Warning
    IslandToastTone.ERROR -> Icons.Rounded.ErrorOutline
}

@Composable
fun DynamicIslandToastHost(
    hostState: DynamicIslandToastHostState,
    modifier: Modifier = Modifier,
    topPadding: Dp = 10.dp
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    var activeToast by remember { mutableStateOf<IslandToastItem?>(null) }
    var bounceSeq by remember { mutableIntStateOf(0) }

    // 0f = tersembunyi di atas, 0.42f = lingkaran ikon saja, 1f = kapsul melebar penuh
    val islandProgress = remember { Animatable(0f) }
    val pulseScale = remember { Animatable(1f) }
    val expandedWidthAnim = remember { Animatable(with(density) { 180.dp.toPx() }) }
    val expandedHeightAnim = remember { Animatable(with(density) { 52.dp.toPx() }) }

    // Efek detak jantung 2 ketukan halus (selalu mulai dari nilai scale terakhir tanpa teleport)
    LaunchedEffect(bounceSeq) {
        if (bounceSeq == 0) return@LaunchedEffect
        pulseScale.animateTo(1.075f, tween(95, easing = FastOutSlowInEasing))
        pulseScale.animateTo(0.985f, tween(85, easing = FastOutSlowInEasing))
        pulseScale.animateTo(1.032f, tween(95, easing = FastOutSlowInEasing))
        pulseScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.58f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    // State machine tunggal: aman dari race condition antara animasi menutup & toast baru yang menyerobot
    LaunchedEffect(hostState.commandSeq) {
        if (hostState.commandSeq == 0) return@LaunchedEffect

        when (hostState.lastCommand) {
            ToastCommand.NONE -> Unit

            ToastCommand.DISMISS -> {
                if (activeToast == null && islandProgress.value <= 0.001f) return@LaunchedEffect
                if (islandProgress.value > TOAST_SPLIT) {
                    val remain = ((islandProgress.value - TOAST_SPLIT) / (1f - TOAST_SPLIT)).coerceIn(0f, 1f)
                    islandProgress.animateTo(
                        targetValue = TOAST_SPLIT,
                        animationSpec = tween(
                            durationMillis = (340 * remain).roundToInt().coerceAtLeast(110),
                            easing = CubicBezierEasing(0.42f, 0f, 0.22f, 1f)
                        )
                    )
                    delay(25L)
                }
                if (islandProgress.value > 0.001f) {
                    val remain = (islandProgress.value / TOAST_SPLIT).coerceIn(0f, 1f)
                    islandProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = (280 * remain).roundToInt().coerceAtLeast(100),
                            easing = CubicBezierEasing(0.45f, 0f, 0.85f, 0.55f)
                        )
                    )
                }
                pulseScale.snapTo(1f)
                activeToast = null
            }

            ToastCommand.SHOW -> {
                val incoming = hostState.pendingToast ?: return@LaunchedEffect
                val cur = islandProgress.value
                val wasOnScreenOrClosing = activeToast != null && cur > 0.08f
                activeToast = incoming

                if (cur >= 0.72f) {
                    // Toast baru menyerobot saat sudah tampil -> langsung denyut detak jantung
                    bounceSeq++
                }

                // Jika sedang di bawah titik lingkaran (termasuk saat di-intercept ketika hampir hilang di atas)
                if (islandProgress.value < TOAST_SPLIT) {
                    val remainDrop = ((TOAST_SPLIT - islandProgress.value) / TOAST_SPLIT).coerceIn(0f, 1f)
                    islandProgress.animateTo(
                        targetValue = TOAST_SPLIT,
                        animationSpec = tween(
                            durationMillis = (320 * remainDrop).roundToInt().coerceAtLeast(110),
                            easing = CubicBezierEasing(0.20f, 0.95f, 0.30f, 1f)
                        )
                    )
                    if (!wasOnScreenOrClosing) {
                        delay(35L)
                    }
                }

                // Lanjut mengembang mulus dari posisi saat ini (tidak pernah reset ke 0f!)
                if (islandProgress.value < 0.999f) {
                    val remainExpand = ((1f - islandProgress.value) / (1f - TOAST_SPLIT)).coerceIn(0f, 1f)
                    islandProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = (460 * remainExpand).roundToInt().coerceAtLeast(140),
                            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                        )
                    )
                    // Jika baru diselamatkan dari animasi menutup, beri denyut lembut saat kembali terbuka
                    if (wasOnScreenOrClosing && cur < 0.72f) {
                        bounceSeq++
                    }
                }

                // Tunggu 3 detik tanpa toast baru sebelum mulai menutup
                delay(incoming.durationMs)

                // Fase tutup 1: kapsul menyusut kembali ke lingkaran ikon
                islandProgress.animateTo(
                    targetValue = TOAST_SPLIT,
                    animationSpec = tween(
                        durationMillis = 380,
                        easing = CubicBezierEasing(0.42f, 0f, 0.22f, 1f)
                    )
                )
                delay(30L)

                // Fase tutup 2: lingkaran meluncur naik menghilang
                islandProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 320,
                        easing = CubicBezierEasing(0.45f, 0f, 0.85f, 0.55f)
                    )
                )
                pulseScale.snapTo(1f)
                activeToast = null
            }
        }
    }

    val currentItem = activeToast ?: return
    if (islandProgress.value <= 0.001f && hostState.lastCommand != ToastCommand.SHOW) return

    val circleSizeDp = 52.dp
    val islandShape = RoundedCornerShape(percent = 50)
    val messageStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 17.sp
    )

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .zIndex(99f)
            .statusBarsPadding()
            .padding(top = topPadding)
    ) {
        val circleSizePx = with(density) { circleSizeDp.toPx() }
        val maxExpandedWidthPx = with(density) { (maxWidth - 68.dp).coerceIn(200.dp, 312.dp).toPx() }
        val minExpandedWidthPx = with(density) { 154.dp.toPx() }
        val endPaddingPx = with(density) { 20.dp.toPx() }
        val twoLineHeightPx = with(density) { 64.dp.toPx() }
        val maxTextWidthPx = (maxExpandedWidthPx - circleSizePx - endPaddingPx).roundToInt().coerceAtLeast(1)

        val measuredMetrics = remember(currentItem.id, maxTextWidthPx, circleSizePx) {
            val measured = textMeasurer.measure(
                text = currentItem.message,
                style = messageStyle,
                maxLines = 2,
                constraints = Constraints(maxWidth = maxTextWidthPx)
            )
            val widthTarget = (circleSizePx + measured.size.width + endPaddingPx)
                .coerceIn(minExpandedWidthPx, maxExpandedWidthPx)
            val heightTarget = if (measured.lineCount > 1) twoLineHeightPx else circleSizePx
            widthTarget to heightTarget
        }

        // Cold open langsung snap ke ukuran pas; toast bertubi-tubi melakukan morph ukuran dengan spring
        LaunchedEffect(currentItem.id, measuredMetrics.first, measuredMetrics.second) {
            if (islandProgress.value < TOAST_SPLIT + 0.05f) {
                expandedWidthAnim.snapTo(measuredMetrics.first)
                expandedHeightAnim.snapTo(measuredMetrics.second)
            } else {
                expandedWidthAnim.animateTo(
                    targetValue = measuredMetrics.first,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
        LaunchedEffect(currentItem.id, measuredMetrics.second) {
            if (islandProgress.value >= TOAST_SPLIT + 0.05f) {
                expandedHeightAnim.animateTo(
                    targetValue = measuredMetrics.second,
                    animationSpec = spring(
                        dampingRatio = 0.76f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }

        val textSlotWidthPx = (expandedWidthAnim.value - circleSizePx).roundToInt().coerceAtLeast(1)

        Box(
            modifier = Modifier
                .graphicsLayer {
                    val p = islandProgress.value.coerceIn(0f, 1f)
                    val dropT = (p / TOAST_SPLIT).coerceIn(0f, 1f)
                    translationY = lerpIT(-96.dp.toPx(), 0f, dropT)
                    alpha = smoothStepIT(0f, 0.35f, dropT)
                    val baseScale = 0.86f + 0.14f * smoothStepIT(0f, 0.85f, dropT)
                    val finalScale = baseScale * pulseScale.value
                    scaleX = finalScale
                    scaleY = finalScale
                }
                .layout { measurable, _ ->
                    val p = islandProgress.value.coerceIn(0f, 1f)
                    val expandT = ((p - TOAST_SPLIT) / (1f - TOAST_SPLIT)).coerceIn(0f, 1f)
                    val wPx = lerpIT(circleSizePx, expandedWidthAnim.value, expandT)
                        .roundToInt()
                        .coerceAtLeast(circleSizePx.roundToInt())
                    val hPx = lerpIT(circleSizePx, expandedHeightAnim.value, expandT)
                        .roundToInt()
                        .coerceAtLeast(circleSizePx.roundToInt())
                    val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
                    layout(wPx, hPx) {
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { hostState.dismiss() }
                )
        ) {
            // Ikon bulat di sisi kiri (berada tepat di tengah ketika masih berbentuk lingkaran 52dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(circleSizeDp)
            ) {
                AnimatedContent(
                    targetState = currentItem,
                    contentKey = { it.tone to (it.icon?.name ?: "") },
                    transitionSpec = {
                        fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                    },
                    label = "islandToastIcon"
                ) { item ->
                    val tint = toastTint(item.tone)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tint.copy(alpha = if (item.tone == IslandToastTone.INFO) 0.14f else 0.18f))
                    ) {
                        Icon(
                            imageVector = toastIcon(item),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Teks notifikasi (transisi mulus tanpa wrap patah saat kapsul sedang melebar)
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
                        val p = islandProgress.value.coerceIn(0f, 1f)
                        val expandT = ((p - TOAST_SPLIT) / (1f - TOAST_SPLIT)).coerceIn(0f, 1f)
                        val reveal = smoothStepIT(0.28f, 0.86f, expandT)
                        alpha = reveal
                        translationX = (1f - reveal) * -8.dp.toPx()
                    }
                    .padding(end = 18.dp)
            ) {
                AnimatedContent(
                    targetState = currentItem,
                    contentKey = { it.id },
                    transitionSpec = {
                        (slideInVertically(tween(190)) { it / 3 } + fadeIn(tween(190))).togetherWith(
                            slideOutVertically(tween(140)) { -it / 3 } + fadeOut(tween(130))
                        )
                    },
                    label = "islandToastText",
                    modifier = Modifier.fillMaxWidth()
                ) { item ->
                    Text(
                        text = item.message,
                        style = messageStyle,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
