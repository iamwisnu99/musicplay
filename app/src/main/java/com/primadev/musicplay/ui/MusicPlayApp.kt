package com.primadev.musicplay.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.primadev.musicplay.data.AuraColors
import com.primadev.musicplay.data.FavoriteStateBridge
import com.primadev.musicplay.data.LibraryPrefsStore
import com.primadev.musicplay.data.LibraryTab
import com.primadev.musicplay.data.MediaStoreScanner
import com.primadev.musicplay.data.Playlist
import com.primadev.musicplay.data.SortOrder
import com.primadev.musicplay.data.StoredLibraryData
import com.primadev.musicplay.data.Track
import com.primadev.musicplay.data.rememberArtworkColorSeed
import com.primadev.musicplay.data.toAuraColors
import com.primadev.musicplay.playback.PlayerController
import com.primadev.musicplay.ui.components.AdaptivePlayerDock
import com.primadev.musicplay.ui.components.DynamicIslandToastHost
import com.primadev.musicplay.ui.components.IslandToastTone
import com.primadev.musicplay.ui.components.LocalIslandToast
import com.primadev.musicplay.ui.components.rememberDynamicIslandToastHostState
import com.primadev.musicplay.ui.screens.DrillCollection
import com.primadev.musicplay.ui.screens.LibraryScreen
import com.primadev.musicplay.ui.screens.NowPlayingSheet
import com.primadev.musicplay.ui.screens.OnboardingFlow
import com.primadev.musicplay.ui.screens.OnboardingPrefs
import com.primadev.musicplay.ui.theme.AmbientLiquidBackdrop
import com.primadev.musicplay.ui.theme.DynamicAuraState
import com.primadev.musicplay.ui.theme.GlassBackdropState
import com.primadev.musicplay.ui.theme.LocalGlassBackdrop
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import com.primadev.musicplay.ui.theme.recordLiquidBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun MusicPlayApp(
    openNowPlayingSignal: Int = 0
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val g = LocalGlassPalette.current

    val store = remember(appContext) { LibraryPrefsStore(appContext) }
    val playerController = remember(appContext) { PlayerController(appContext, scope) }
    val playerState by playerController.uiState.collectAsState()
    val bridgedFavorites by FavoriteStateBridge.favorites.collectAsState()

    val backdropLayer = rememberGraphicsLayer()
    val backdropState = remember { GlassBackdropState(backdropLayer) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val islandToastState = rememberDynamicIslandToastHostState()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    val onboardingCompletedAtLaunch = remember { OnboardingPrefs.isCompleted(appContext) }
    var showOnboardingOverlay by remember { mutableStateOf(openNowPlayingSignal <= 0) }
    var revealLibraryUnderlay by remember { mutableStateOf(openNowPlayingSignal > 0) }

    var isScanning by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var storedData by remember { mutableStateOf(StoredLibraryData()) }
    var favoritesSyncedFromLoad by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = LibraryTab.SONGS.ordinal,
        pageCount = { LibraryTab.entries.size }
    )
    val selectedTab by remember {
        derivedStateOf { LibraryTab.entries[pagerState.currentPage] }
    }

    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(SortOrder.TITLE) }
    var drillCollection by remember { mutableStateOf<DrillCollection?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }

    var isMiniPlayerExpanded by remember { mutableStateOf(true) }

    val hasActiveTrack = playerState.currentTrack != null
    LaunchedEffect(hasActiveTrack) {
        if (hasActiveTrack) {
            isMiniPlayerExpanded = true
        }
    }

    val sheetProgress = remember { Animatable(1f) }
    var sheetVelocity by remember { mutableFloatStateOf(0f) }
    val bgCornerShapes = remember { Array(57) { RoundedCornerShape((it * 0.5f).dp) } }
    val isSheetOpenOrClosing by remember {
        derivedStateOf { showNowPlaying || sheetProgress.value < 0.999f }
    }

    // Jika dibuka dari klik notifikasi -> langsung lewati splash & buka Now Playing
    var pendingOpenNowPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(openNowPlayingSignal) {
        if (openNowPlayingSignal > 0) {
            showOnboardingOverlay = false
            revealLibraryUnderlay = true
            pendingOpenNowPlaying = true
        }
    }

    LaunchedEffect(pendingOpenNowPlaying, hasActiveTrack) {
        if (!pendingOpenNowPlaying) return@LaunchedEffect
        if (hasActiveTrack) {
            isMiniPlayerExpanded = true
            sheetVelocity = 0f
            showNowPlaying = true
            pendingOpenNowPlaying = false
        } else {
            delay(2_000L)
            pendingOpenNowPlaying = false
        }
    }

    var createPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var pendingTrackForPlaylist by remember { mutableStateOf<Track?>(null) }

    LaunchedEffect(showNowPlaying, hasActiveTrack) {
        val canShow = showNowPlaying && hasActiveTrack
        val initVel = sheetVelocity.coerceIn(-4.5f, 4.5f)
        sheetVelocity = 0f
        if (canShow) {
            if (sheetProgress.value >= 0.995f) {
                withFrameNanos { }
            }
            sheetProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = 92f,
                    visibilityThreshold = 0.0005f
                ),
                initialVelocity = initVel
            )
        } else if (!hasActiveTrack) {
            sheetProgress.snapTo(1f)
        } else if (sheetProgress.value < 0.999f) {
            val closeStiffness = if (initVel > 1.2f) 118f else 90f
            sheetProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.94f,
                    stiffness = closeStiffness,
                    visibilityThreshold = 0.0005f
                ),
                initialVelocity = initVel.coerceAtLeast(0f)
            )
        }
    }

    // --- Mesin Warna Aura Dinamis ---
    val activeArtworkSeed by rememberArtworkColorSeed(playerState.currentTrack)
    val defaultAura = remember(g.auraA, g.auraB) {
        AuraColors(
            primary = g.auraA,
            secondary = g.auraB,
            tertiary = g.auraA.copy(alpha = 0.65f)
        )
    }
    val targetAura = remember(activeArtworkSeed, g.isDark, defaultAura) {
        activeArtworkSeed?.toAuraColors(g.isDark) ?: defaultAura
    }

    val auraPrimaryState = animateColorAsState(
        targetValue = targetAura.primary,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "auraPrimary"
    )
    val auraSecondaryState = animateColorAsState(
        targetValue = targetAura.secondary,
        animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
        label = "auraSecondary"
    )
    val auraTertiaryState = animateColorAsState(
        targetValue = targetAura.tertiary,
        animationSpec = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
        label = "auraTertiary"
    )
    val dynamicAuraState = remember(auraPrimaryState, auraSecondaryState, auraTertiaryState) {
        DynamicAuraState(
            primary = auraPrimaryState,
            secondary = auraSecondaryState,
            tertiary = auraTertiaryState
        )
    }

    LaunchedEffect(drillCollection, searchQuery, tracks.size) {
        val start = System.nanoTime()
        while (System.nanoTime() - start < 420_000_000L) {
            withFrameNanos {
                backdropState.animTick++
            }
        }
    }

    var isFirstAuraFrame by remember { mutableStateOf(true) }
    var lastBackdropAura by remember { mutableStateOf(targetAura) }
    LaunchedEffect(targetAura, isSheetOpenOrClosing) {
        if (isFirstAuraFrame) {
            isFirstAuraFrame = false
            lastBackdropAura = targetAura
            return@LaunchedEffect
        }
        if (isSheetOpenOrClosing || targetAura == lastBackdropAura) return@LaunchedEffect
        val start = System.nanoTime()
        while (System.nanoTime() - start < 1_220_000_000L) {
            withFrameNanos {
                backdropState.animTick++
            }
        }
        lastBackdropAura = targetAura
    }

    fun persist(next: StoredLibraryData) {
        storedData = next
        scope.launch { store.save(next) }
    }

    fun scanAllAudio() {
        if (!hasPermission) return
        scope.launch {
            isScanning = true
            val mediaTracks = MediaStoreScanner.scanDeviceAudio(context)
            val importedTracks = storedData.importedUris.mapNotNull { raw ->
                runCatching {
                    MediaStoreScanner.buildTrackFromSafUri(context, Uri.parse(raw))
                }.getOrNull()
            }
            tracks = (mediaTracks + importedTracks).distinctBy { it.id }
            isScanning = false
        }
    }

    DisposableEffect(playerController) {
        playerController.connect()
        onDispose { playerController.release() }
    }

    LaunchedEffect(playerController) {
        playerController.toasts.collect { msg ->
            islandToastState.show(msg, tone = resolveToastTone(msg))
        }
    }

    // Muat data pustaka & sinkronkan dengan FavoriteStateBridge (menangkap toggle dari notifikasi)
    LaunchedEffect(hasPermission) {
        val loaded = store.load()
        val resolvedFavs = FavoriteStateBridge.resolveOnAppLoad(appContext, loaded.favorites)
        if (resolvedFavs != loaded.favorites) {
            persist(loaded.copy(favorites = resolvedFavs))
        } else {
            storedData = loaded
        }
        favoritesSyncedFromLoad = true
        playerController.refreshNotificationFavorite()
        if (hasPermission && revealLibraryUnderlay) scanAllAudio()
    }

    LaunchedEffect(revealLibraryUnderlay, hasPermission) {
        if (revealLibraryUnderlay && hasPermission && tracks.isEmpty() && !isScanning) {
            scanAllAudio()
        }
    }

    // Jika user mengetuk ikon Favorit di notifikasi saat aplikasi sedang terbuka -> update UI instan
    LaunchedEffect(bridgedFavorites, favoritesSyncedFromLoad) {
        if (!favoritesSyncedFromLoad) return@LaunchedEffect
        if (bridgedFavorites != storedData.favorites) {
            persist(storedData.copy(favorites = bridgedFavorites))
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results[audioPermission] == true
        if (hasPermission) {
            scanAllAudio()
            playerController.emitToast("Akses audio diizinkan")
        }
    }

    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val newUriStrings = storedData.importedUris.toMutableList()
            val addedTracks = mutableListOf<Track>()
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val track = MediaStoreScanner.buildTrackFromSafUri(context, uri)
                if (track != null) {
                    addedTracks += track
                    if (track.id !in newUriStrings) newUriStrings += track.id
                }
            }
            if (addedTracks.isNotEmpty()) {
                persist(storedData.copy(importedUris = newUriStrings))
                tracks = (tracks + addedTracks).distinctBy { it.id }
                playerController.emitToast("${addedTracks.size} file audio ditambahkan")
            } else {
                playerController.emitToast("Format file belum didukung")
            }
        }
    }

    BackHandler(enabled = !showOnboardingOverlay && (showNowPlaying || drillCollection != null)) {
        if (showNowPlaying) {
            sheetVelocity = 0f
            showNowPlaying = false
        } else {
            drillCollection = null
        }
    }

    fun toggleFavorite(track: Track) {
        val nextFavs = storedData.favorites.toMutableSet()
        val added = if (track.id in nextFavs) {
            nextFavs.remove(track.id)
            false
        } else {
            nextFavs.add(track.id)
            true
        }
        val frozen = nextFavs.toSet()
        FavoriteStateBridge.replaceAll(appContext, frozen)
        persist(storedData.copy(favorites = frozen))
        playerController.refreshNotificationFavorite()
        playerController.emitToast(if (added) "Ditambahkan ke Favorit" else "Dihapus dari Favorit")
    }

    CompositionLocalProvider(
        LocalGlassBackdrop provides backdropState,
        LocalIslandToast provides islandToastState
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (revealLibraryUnderlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val openFactor = 1f - sheetProgress.value.coerceIn(0f, 1f)
                            val s = 1f - 0.065f * openFactor
                            scaleX = s
                            scaleY = s
                            val cornerIdx = (openFactor * 56f).roundToInt().coerceIn(0, 56)
                            shape = bgCornerShapes[cornerIdx]
                            clip = cornerIdx > 0
                        }
                ) {
                    AmbientLiquidBackdrop(
                        auraState = dynamicAuraState,
                        modifier = Modifier.recordLiquidBackdrop(backdropState)
                    ) {
                        LibraryScreen(
                            pagerState = pagerState,
                            hasPermission = hasPermission,
                            isScanning = isScanning,
                            tracks = tracks,
                            favorites = storedData.favorites,
                            playlists = storedData.playlists,
                            selectedTab = selectedTab,
                            searchQuery = searchQuery,
                            sortOrder = sortOrder,
                            activeTrackId = playerState.currentTrack?.id,
                            isPlaying = playerState.isPlaying,
                            hasMiniPlayer = hasActiveTrack,
                            drillCollection = drillCollection,
                            onRequestPermission = {
                                val perms = buildList {
                                    add(audioPermission)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                permissionLauncher.launch(perms)
                            },
                            onSearchQueryChange = { searchQuery = it },
                            onSortOrderChange = { sortOrder = it },
                            onRescan = {
                                scanAllAudio()
                                playerController.emitToast("Memindai ulang audio...")
                            },
                            onImportAudioFiles = {
                                importFilesLauncher.launch(arrayOf("*/*"))
                            },
                            onPlayQueue = { list, idx ->
                                isMiniPlayerExpanded = true
                                playerController.playQueue(list, idx)
                            },
                            onToggleFavorite = ::toggleFavorite,
                            onPlayNext = { playerController.playNext(it) },
                            onOpenAddToPlaylist = { pendingTrackForPlaylist = it },
                            onOpenCreatePlaylist = {
                                newPlaylistName = ""
                                createPlaylistDialog = true
                            },
                            onDeletePlaylist = { playlist ->
                                persist(
                                    storedData.copy(
                                        playlists = storedData.playlists.filterNot { it.id == playlist.id }
                                    )
                                )
                                playerController.emitToast("Playlist dihapus")
                            },
                            onOpenDrill = { drillCollection = it }
                        )
                    }

                    if (isSheetOpenOrClosing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val dimAlpha = 0.28f * (1f - sheetProgress.value.coerceIn(0f, 1f))
                                    if (dimAlpha > 0.003f) {
                                        drawRect(Color.Black.copy(alpha = dimAlpha))
                                    }
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    sheetVelocity = 0f
                                    showNowPlaying = false
                                }
                        )
                    }
                }

                AdaptivePlayerDock(
                    selectedTab = selectedTab,
                    pagePositionProvider = {
                        pagerState.currentPage + pagerState.currentPageOffsetFraction
                    },
                    track = playerState.currentTrack,
                    isPlaying = playerState.isPlaying,
                    positionMs = playerState.positionMs,
                    durationMs = playerState.durationMs,
                    isMiniPlayerExpanded = isMiniPlayerExpanded,
                    sheetProgressProvider = { sheetProgress.value },
                    onSelectTab = { tab ->
                        drillCollection = null
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = tab.ordinal,
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    onCollapseMiniPlayer = { isMiniPlayerExpanded = false },
                    onExpandMiniPlayer = { isMiniPlayerExpanded = true },
                    onOpenPlayer = {
                        isMiniPlayerExpanded = true
                        sheetVelocity = 0f
                        showNowPlaying = true
                    },
                    onSkipNext = { playerController.skipNext() },
                    onSkipPrevious = { playerController.skipPrevious() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                )

                if (isSheetOpenOrClosing && playerState.currentTrack != null) {
                    NowPlayingSheet(
                        state = playerState,
                        isFavorite = playerState.currentTrack?.id in storedData.favorites,
                        sheetProgress = sheetProgress,
                        auraState = dynamicAuraState,
                        onDismiss = {
                            sheetVelocity = 0f
                            showNowPlaying = false
                        },
                        onDismissWithVelocity = { normalizedVelocity ->
                            sheetVelocity = normalizedVelocity
                            showNowPlaying = false
                        },
                        onTogglePlayPause = { playerController.togglePlayPause() },
                        onSkipNext = { playerController.skipNext() },
                        onSkipPrevious = { playerController.skipPrevious() },
                        onSeekTo = { playerController.seekTo(it) },
                        onToggleShuffle = { playerController.toggleShuffle() },
                        onCycleRepeat = { playerController.cycleRepeatMode() },
                        onToggleFavorite = ::toggleFavorite,
                        onJumpToQueueIndex = { playerController.jumpToQueueIndex(it) },
                        onSetSpeed = { playerController.setPlaybackSpeed(it) },
                        onSetSleepTimer = { playerController.setSleepTimer(it) },
                        onAddToPlaylist = { pendingTrackForPlaylist = it },
                        onShowToast = { msg ->
                            islandToastState.show(msg, tone = resolveToastTone(msg))
                        }
                    )
                }
            }

            if (showOnboardingOverlay) {
                OnboardingFlow(
                    audioPermission = audioPermission,
                    alreadyCompleted = onboardingCompletedAtLaunch,
                    hasAudioPermissionInitial = hasPermission,
                    onRequestLibraryReveal = {
                        hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            audioPermission
                        ) == PackageManager.PERMISSION_GRANTED
                        revealLibraryUnderlay = true
                    },
                    onFinish = { audioGranted ->
                        hasPermission = audioGranted || ContextCompat.checkSelfPermission(
                            context,
                            audioPermission
                        ) == PackageManager.PERMISSION_GRANTED
                        showOnboardingOverlay = false
                        playerController.refreshNotificationFavorite()
                    }
                )
            }

            DynamicIslandToastHost(
                hostState = islandToastState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    if (createPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { createPlaylistDialog = false },
            title = { Text("Playlist Baru") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Nama playlist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newPlaylistName.trim()
                    if (name.isNotEmpty()) {
                        val added = Playlist(id = UUID.randomUUID().toString(), name = name)
                        persist(storedData.copy(playlists = storedData.playlists + added))
                        playerController.emitToast("Playlist \"$name\" dibuat")
                    }
                    createPlaylistDialog = false
                }) {
                    Text("Simpan", color = g.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { createPlaylistDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingTrackForPlaylist?.let { targetTrack ->
        AlertDialog(
            onDismissRequest = { pendingTrackForPlaylist = null },
            title = { Text("Tambah ke Playlist") },
            text = {
                Column {
                    if (storedData.playlists.isEmpty()) {
                        Text("Belum ada playlist. Buat dulu di tab Playlist.")
                    } else {
                        storedData.playlists.forEach { playlist ->
                            Text(
                                text = playlist.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val updated = storedData.playlists.map {
                                            if (it.id == playlist.id && targetTrack.id !in it.trackIds) {
                                                it.copy(trackIds = it.trackIds + targetTrack.id)
                                            } else {
                                                it
                                            }
                                        }
                                        persist(storedData.copy(playlists = updated))
                                        playerController.emitToast("Masuk ke ${playlist.name}")
                                        pendingTrackForPlaylist = null
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingTrackForPlaylist = null
                    newPlaylistName = ""
                    createPlaylistDialog = true
                }) {
                    Text("Playlist Baru", color = g.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTrackForPlaylist = null }) {
                    Text("Tutup")
                }
            }
        )
    }
}

private fun resolveToastTone(message: String): IslandToastTone {
    val lower = message.lowercase()
    return when {
        lower.contains("tidak valid") ||
                lower.contains("terlalu besar") ||
                lower.contains("gagal") ||
                lower.contains("error") -> IslandToastTone.ERROR

        lower.contains("belum didukung") ||
                lower.contains("tidak ada") ||
                lower.contains("peringatan") -> IslandToastTone.WARNING

        lower.contains("ditambahkan") ||
                lower.contains("diizinkan") ||
                lower.contains("tersimpan") ||
                lower.contains("diimpor") ||
                lower.contains("dibuat") ||
                lower.contains("masuk ke") -> IslandToastTone.SUCCESS

        else -> IslandToastTone.INFO
    }
}
