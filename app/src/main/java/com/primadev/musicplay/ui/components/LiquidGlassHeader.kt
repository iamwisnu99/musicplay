package com.primadev.musicplay.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primadev.musicplay.data.SortOrder
import com.primadev.musicplay.ui.theme.liquidGlass
import com.primadev.musicplay.ui.theme.LocalGlassPalette

private fun lerpLH(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

@Composable
fun LiquidGlassHeader(
    title: String,
    subtitle: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortOrder: SortOrder,
    onSortOrderChange: (SortOrder) -> Unit,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onImportAudioFiles: () -> Unit,
    modifier: Modifier = Modifier,
    sortOptions: List<SortOrder> = SortOrder.entries,
    sortLabel: (SortOrder) -> String = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
    showBackButton: Boolean = false,
    onBack: (() -> Unit)? = null,
    onCreatePlaylist: (() -> Unit)? = null,
    scrollProgressProvider: () -> Float = { 0f }
) {
    val g = LocalGlassPalette.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val capsuleShape = RoundedCornerShape(27.dp)

    var isSearchExpanded by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = isSearchExpanded) {
        onSearchQueryChange("")
        isSearchExpanded = false
        keyboardController?.hide()
    }

    val waterScrimBase = if (g.isDark) g.canvas else Color(0xFFF4F7FC)
    val menuBgColor = if (g.isDark) Color(0xFF1A2030) else Color(0xFFF8FAFE)

    // Lapisan penuh di belakang status bar & kapsul header: melarutkan teks daftar lagu saat di-scroll
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val s = scrollProgressProvider().coerceIn(0f, 1f)
                val topAlpha = lerpLH(0.56f, 0.96f, s)
                val midAlpha = lerpLH(0.32f, 0.86f, s)
                val lowAlpha = lerpLH(0.08f, 0.44f, s)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to waterScrimBase.copy(alpha = topAlpha),
                        0.54f to waterScrimBase.copy(alpha = midAlpha),
                        0.82f to waterScrimBase.copy(alpha = lowAlpha),
                        1.00f to Color.Transparent
                    )
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .liquidGlass(capsuleShape, strong = true, elevation = 8.dp)
        ) {
        // Efek permukaan air kaca berlapis di dalam kapsul (0 recomposition saat scroll)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(capsuleShape)
                    .drawBehind {
                        val s = scrollProgressProvider().coerceIn(0f, 1f)

                        // 1. Tint kaca susu adaptif (lebih pekat saat scroll agar teks di bawah tidak tembus kasar)
                        val topFill = if (g.isDark) {
                            Color(0xFF1C2438).copy(alpha = lerpLH(0.42f, 0.80f, s))
                        } else {
                            Color.White.copy(alpha = lerpLH(0.54f, 0.86f, s))
                        }
                        val bottomFill = if (g.isDark) {
                            Color(0xFF111622).copy(alpha = lerpLH(0.30f, 0.70f, s))
                        } else {
                            Color(0xFFEEF3FC).copy(alpha = lerpLH(0.34f, 0.74f, s))
                        }
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to topFill,
                                1.0f to bottomFill
                            )
                        )

                        // 2. Pantulan spekular air cembung di setengah atas kapsul
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.00f to Color.White.copy(alpha = if (g.isDark) 0.16f else 0.78f),
                                0.48f to Color.White.copy(alpha = if (g.isDark) 0.03f else 0.18f),
                                0.60f to Color.Transparent
                            ),
                            size = Size(size.width, size.height * 0.58f)
                        )

                        // 3. Caustic bounce tipis di lengkungan bawah
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                1.0f to g.accent.copy(alpha = if (g.isDark) 0.14f else 0.06f)
                            ),
                            topLeft = Offset(0f, size.height * 0.62f),
                            size = Size(size.width, size.height * 0.38f)
                        )

                        // 4. Rim meniscus diagonal seperti tepi tetesan air kaca
                        val strokePx = 1.1.dp.toPx()
                        val inset = strokePx / 2f
                        if (size.width > strokePx && size.height > strokePx) {
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (g.isDark) 0.36f else 0.96f),
                                        g.accent.copy(alpha = if (g.isDark) 0.24f else 0.15f),
                                        Color.White.copy(alpha = if (g.isDark) 0.14f else 0.62f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                ),
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - strokePx, size.height - strokePx),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                style = Stroke(width = strokePx)
                            )
                        }
                    }
            ) {
                AnimatedContent(
                    targetState = isSearchExpanded,
                    transitionSpec = {
                        val enteringSearch = targetState
                        (slideInHorizontally(tween(220)) { if (enteringSearch) it / 8 else -it / 8 } +
                                fadeIn(tween(200))).togetherWith(
                            slideOutHorizontally(tween(160)) { if (enteringSearch) -it / 10 else it / 10 } +
                                    fadeOut(tween(140))
                        )
                    },
                    label = "headerSearchSwitch",
                    modifier = Modifier.fillMaxSize()
                ) { searchMode ->
                    if (searchMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    onSearchQueryChange("")
                                    isSearchExpanded = false
                                    keyboardController?.hide()
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Tutup pencarian",
                                    tint = g.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Cari lagu, artis, atau album...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = g.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = g.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(g.accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { keyboardController?.hide() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                )
                            }

                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus teks pencarian",
                                        tint = g.textMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = if (showBackButton && onBack != null) 6.dp else 18.dp,
                                    end = 6.dp
                                )
                        ) {
                            if (showBackButton && onBack != null) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Kembali",
                                        tint = g.textPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = g.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 11.sp,
                                        color = g.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isScanning) {
                                CircularProgressIndicator(
                                    color = g.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(16.dp)
                                )
                            }

                            // 1. Cari (mengembang mulus di dalam kapsul yang sama)
                            HeaderIconAction(
                                onClick = { isSearchExpanded = true },
                                contentDescription = "Cari audio"
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = g.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            // 2. Urutkan
                            Box {
                                HeaderIconAction(
                                    onClick = { showSortMenu = true },
                                    contentDescription = "Urutkan"
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = null,
                                        tint = g.textPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    modifier = Modifier.background(menuBgColor)
                                ) {
                                    sortOptions.forEach { option ->
                                        val active = option == sortOrder
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = sortLabel(option),
                                                    color = if (active) g.accent else g.textPrimary,
                                                    fontWeight = if (active) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                )
                                            },
                                            trailingIcon = if (active) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = g.accent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                onSortOrderChange(option)
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // 3. Menu Opsi (Pindai Ulang, Impor, Playlist Baru)
                            Box {
                                HeaderIconAction(
                                    onClick = { showMoreMenu = true },
                                    contentDescription = "Opsi pustaka"
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = null,
                                        tint = g.textPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                    modifier = Modifier.background(menuBgColor)
                                ) {
                                    if (onCreatePlaylist != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text("Playlist Baru", color = g.textPrimary)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    tint = g.accent,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            },
                                            onClick = {
                                                showMoreMenu = false
                                                onCreatePlaylist()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = {
                                            Text("Impor File Audio", color = g.textPrimary)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.FolderOpen,
                                                contentDescription = null,
                                                tint = g.textPrimary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onImportAudioFiles()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text("Pindai Ulang Audio", color = g.textPrimary)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = g.textPrimary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onRescan()
                                        }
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

@Composable
private fun HeaderIconAction(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        content()
    }
}
