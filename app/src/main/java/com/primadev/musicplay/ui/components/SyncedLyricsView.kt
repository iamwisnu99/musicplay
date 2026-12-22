package com.primadev.musicplay.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primadev.musicplay.data.LoadedLyrics
import com.primadev.musicplay.data.LrcParser
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import com.primadev.musicplay.ui.theme.liquidGlass
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SyncedLyricsView(
    trackKey: String,
    loadedLyrics: LoadedLyrics?,
    isLoading: Boolean,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onImportSingleLrc: () -> Unit,
    onImportBulkLrc: () -> Unit,
    onRemoveCustomLrc: () -> Unit,
    modifier: Modifier = Modifier,
    showUtilityBar: Boolean = true,
    topContentPadding: Dp = 56.dp,
    bottomContentPadding: Dp = 140.dp,
    followButtonBottomPadding: Dp = 12.dp,
    utilityBarBottomPadding: Dp = 6.dp
) {
    val g = LocalGlassPalette.current
    val haptic = LocalHapticFeedback.current

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = g.accent, modifier = Modifier.size(30.dp))
                    }
                }

                loadedLyrics == null -> {
                    EmptyLyricsCard(
                        onImportSingleLrc = onImportSingleLrc,
                        onImportBulkLrc = onImportBulkLrc,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 24.dp, bottom = 24.dp)
                    )
                }

                else -> {
                    val parsed = loadedLyrics.parsed
                    val totalOffsetMs = parsed.fileOffsetMs + loadedLyrics.manualOffsetMs
                    val effectivePositionMs = (positionMs + totalOffsetMs).coerceAtLeast(0L)

                    val activeIndex = remember(parsed.lines, parsed.isSynced, effectivePositionMs) {
                        if (parsed.isSynced) {
                            LrcParser.findActiveLineIndex(parsed.lines, effectivePositionMs)
                        } else {
                            -1
                        }
                    }

                    val listState = rememberLazyListState()
                    val isDragged by listState.interactionSource.collectIsDraggedAsState()
                    var isAutoScrollPaused by remember(trackKey) { mutableStateOf(false) }
                    var viewportHeightPx by remember { mutableIntStateOf(0) }

                    LaunchedEffect(trackKey) {
                        isAutoScrollPaused = false
                        listState.scrollToItem(0)
                    }

                    LaunchedEffect(isDragged) {
                        if (isDragged) {
                            isAutoScrollPaused = true
                        } else if (isAutoScrollPaused) {
                            delay(3_200L)
                            isAutoScrollPaused = false
                        }
                    }

                    LaunchedEffect(activeIndex, isAutoScrollPaused, viewportHeightPx) {
                        if (!parsed.isSynced || isAutoScrollPaused || activeIndex < 0) return@LaunchedEffect
                        val targetOffset = if (viewportHeightPx > 0) {
                            -(viewportHeightPx * 0.34f).toInt()
                        } else {
                            0
                        }
                        listState.animateScrollToItem(
                            index = activeIndex,
                            scrollOffset = targetOffset
                        )
                    }

                    val edgeFadeBrush = remember {
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.14f to Color.Black,
                            0.84f to Color.Black,
                            1.0f to Color.Transparent
                        )
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            top = topContentPadding,
                            bottom = bottomContentPadding,
                            start = 4.dp,
                            end = 4.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { viewportHeightPx = it.size.height }
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(brush = edgeFadeBrush, blendMode = BlendMode.DstIn)
                            }
                    ) {
                        itemsIndexed(
                            items = parsed.lines,
                            key = { idx, item -> "${trackKey}_${idx}_${item.timeMs}" }
                        ) { index, line ->
                            val isActive = parsed.isSynced && index == activeIndex
                            val isPast = parsed.isSynced && activeIndex >= 0 && index < activeIndex
                            val isInstrumental = line.text.isBlank()

                            val targetColor = when {
                                !parsed.isSynced -> g.textPrimary.copy(alpha = 0.88f)
                                isActive -> g.textPrimary
                                isPast -> g.textPrimary.copy(alpha = 0.32f)
                                else -> g.textPrimary.copy(alpha = 0.42f)
                            }
                            val textColor by animateColorAsState(
                                targetValue = targetColor,
                                animationSpec = tween(durationMillis = 220),
                                label = "lyricLineColor"
                            )
                            val lineScale by animateFloatAsState(
                                targetValue = if (isActive || !parsed.isSynced) 1f else 0.94f,
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "lyricLineScale"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = parsed.isSynced) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isAutoScrollPaused = false
                                        val seekTarget = (line.timeMs - totalOffsetMs).coerceAtLeast(0L)
                                        onSeekTo(seekTarget)
                                    }
                                    .padding(horizontal = 8.dp, vertical = if (isInstrumental) 2.dp else 4.dp)
                            ) {
                                Text(
                                    text = if (isInstrumental) "•  •  •" else line.text,
                                    color = if (isInstrumental && isActive) g.accent else textColor,
                                    fontSize = if (isInstrumental) 18.sp else if (parsed.isSynced) 23.sp else 18.sp,
                                    lineHeight = if (parsed.isSynced) 32.sp else 27.sp,
                                    fontWeight = when {
                                        isActive -> FontWeight.Bold
                                        !parsed.isSynced -> FontWeight.Medium
                                        else -> FontWeight.SemiBold
                                    },
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = lineScale
                                        scaleY = lineScale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = parsed.isSynced && isAutoScrollPaused && activeIndex >= 0,
                        enter = fadeIn() + scaleIn(initialScale = 0.9f),
                        exit = fadeOut() + scaleOut(targetScale = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = followButtonBottomPadding)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .liquidGlass(RoundedCornerShape(50), strong = true, elevation = 8.dp)
                                .clickable { isAutoScrollPaused = false }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = g.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Ikuti Lirik",
                                style = MaterialTheme.typography.labelMedium,
                                color = g.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Disembunyikan saat mode full-screen lirik agar layar benar-benar bersih (long-press Dynamic Island untuk memunculkannya)
        if (loadedLyrics != null && showUtilityBar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = utilityBarBottomPadding)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .liquidGlass(RoundedCornerShape(50), strong = false, elevation = 0.dp)
                            .clickable(onClick = onImportSingleLrc)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = "Ganti .lrc",
                            tint = g.textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (loadedLyrics.parsed.isSynced) "Ganti .lrc" else "Teks Polos",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 11.sp,
                            color = g.textPrimary
                        )
                    }

                    if (loadedLyrics.canDeleteCustom) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .liquidGlass(RoundedCornerShape(50), strong = false, elevation = 0.dp)
                                .clickable(onClick = onRemoveCustomLrc),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus lirik khusus",
                                tint = g.textMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                if (loadedLyrics.parsed.isSynced) {
                    val secText = remember(loadedLyrics.manualOffsetMs) {
                        val s = loadedLyrics.manualOffsetMs / 1000f
                        when {
                            loadedLyrics.manualOffsetMs == 0L -> "0.0s"
                            s > 0f -> String.format(Locale.US, "+%.1fs", s)
                            else -> String.format(Locale.US, "%.1fs", s)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .liquidGlass(RoundedCornerShape(50), strong = false, elevation = 0.dp)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onAdjustOffset(-500L) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Lirik lebih lambat 0,5 detik",
                                tint = g.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = secText,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 11.sp,
                            color = if (loadedLyrics.manualOffsetMs != 0L) g.accent else g.textMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onResetOffset)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onAdjustOffset(500L) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Lirik lebih cepat 0,5 detik",
                                tint = g.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLyricsCard(
    onImportSingleLrc: () -> Unit,
    onImportBulkLrc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(26.dp), strong = true, elevation = 8.dp)
            .padding(24.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = g.accent,
            modifier = Modifier.size(38.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Belum Ada Lirik .lrc",
            style = MaterialTheme.typography.titleLarge,
            color = g.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Pilih file .lrc untuk lagu ini, atau impor banyak file .lrc sekaligus agar otomatis cocok dengan nama lagu.",
            style = MaterialTheme.typography.bodyMedium,
            color = g.textMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onImportSingleLrc,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = g.accent),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pilih .lrc", maxLines = 1, fontSize = 13.sp)
            }
            Button(
                onClick = onImportBulkLrc,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = g.glassStrong,
                    contentColor = g.textPrimary
                ),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Banyak", maxLines = 1, fontSize = 13.sp)
            }
        }
    }
}
