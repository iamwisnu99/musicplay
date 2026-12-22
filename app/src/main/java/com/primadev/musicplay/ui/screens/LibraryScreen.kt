package com.primadev.musicplay.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.primadev.musicplay.data.AlbumGroup
import com.primadev.musicplay.data.ArtistGroup
import com.primadev.musicplay.data.LibraryTab
import com.primadev.musicplay.data.Playlist
import com.primadev.musicplay.data.SortOrder
import com.primadev.musicplay.data.Track
import com.primadev.musicplay.ui.components.ArtworkThumb
import com.primadev.musicplay.ui.components.LiquidGlassHeader
import com.primadev.musicplay.ui.components.TrackRow
import com.primadev.musicplay.ui.theme.LocalGlassBackdrop
import com.primadev.musicplay.ui.theme.LocalGlassPalette
import com.primadev.musicplay.ui.theme.liquidGlass

sealed interface DrillCollection {
    data class Album(val group: AlbumGroup) : DrillCollection
    data class Artist(val group: ArtistGroup) : DrillCollection
    data class SavedPlaylist(val playlist: Playlist) : DrillCollection
    data object Favorites : DrillCollection
}

@Composable
fun LibraryScreen(
    pagerState: PagerState,
    hasPermission: Boolean,
    isScanning: Boolean,
    tracks: List<Track>,
    favorites: Set<String>,
    playlists: List<Playlist>,
    selectedTab: LibraryTab,
    searchQuery: String,
    sortOrder: SortOrder,
    activeTrackId: String?,
    isPlaying: Boolean,
    hasMiniPlayer: Boolean,
    drillCollection: DrillCollection?,
    onRequestPermission: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onRescan: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onOpenAddToPlaylist: (Track) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onOpenDrill: (DrillCollection?) -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassPalette.current
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current

    val songsListState = rememberLazyListState()
    val albumsListState = rememberLazyListState()
    val artistsListState = rememberLazyListState()
    val playlistsListState = rememberLazyListState()
    val detailListState = rememberLazyListState()

    LaunchedEffect(drillCollection) {
        if (drillCollection != null) detailListState.scrollToItem(0)
    }

    val isDetailOpen = drillCollection != null

    val activeScrollState = when {
        isDetailOpen -> detailListState
        selectedTab == LibraryTab.SONGS -> songsListState
        selectedTab == LibraryTab.ALBUMS -> albumsListState
        selectedTab == LibraryTab.ARTISTS -> artistsListState
        else -> playlistsListState
    }

    // Gabungkan sinyal scroll vertikal & swipe horizontal agar blur kaca selalu sinkron
    SideEffect {
        backdrop?.readScrollSignal = {
            val pageSignal = ((pagerState.currentPage + pagerState.currentPageOffsetFraction) * 1000f).toInt()
            val listSignal = activeScrollState.firstVisibleItemIndex * 10_000 +
                    activeScrollState.firstVisibleItemScrollOffset
            listSignal xor (pageSignal * 37)
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Tinggi kapsul LiquidGlassHeader (54dp) + padding atas (6dp) + margin napas bawah (14dp) + ruang ekstra (4dp)
    val listTopPadding = statusBarTop + 78.dp
    val listBottomPadding = navBottomInset + 104.dp

    // Disimpan sebagai State<Float> (tanpa `by`) agar hanya dibaca pada Draw phase di LiquidGlassHeader (0 recomposition)
    val scrollFadeRangePx = with(density) { 64.dp.toPx() }.coerceAtLeast(1f)
    val headerScrollProgressState = remember(activeScrollState, scrollFadeRangePx, hasPermission, isScanning) {
        derivedStateOf {
            if (!hasPermission || isScanning) {
                0f
            } else if (activeScrollState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (activeScrollState.firstVisibleItemScrollOffset / scrollFadeRangePx).coerceIn(0f, 1f)
            }
        }
    }

    val pagerShiftFraction by animateFloatAsState(
        targetValue = if (isDetailOpen) -0.18f else 0f,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pagerParallax"
    )
    val pagerAlpha by animateFloatAsState(
        targetValue = if (isDetailOpen) 0f else 1f,
        animationSpec = tween(durationMillis = if (isDetailOpen) 170 else 240),
        label = "pagerAlpha"
    )

    // Filter & grouping di-memoize di luar pager lambda agar swipe antar tab tetap ringan
    val filteredSongs = remember(tracks, searchQuery, sortOrder) {
        filterAndSortTracks(tracks, searchQuery, sortOrder)
    }
    val albums = remember(tracks) {
        tracks.groupBy { it.album }
            .map { (name, list) ->
                AlbumGroup(name = name, artist = list.first().artist, tracks = list)
            }
            .sortedBy { it.name.lowercase() }
    }
    val artists = remember(tracks) {
        tracks.groupBy { it.artist }
            .map { (name, list) -> ArtistGroup(name = name, tracks = list) }
            .sortedBy { it.name.lowercase() }
    }
    val filteredAlbums = remember(albums, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) albums
        else albums.filter { it.name.contains(q, true) || it.artist.contains(q, true) }
    }
    val filteredArtists = remember(artists, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) artists
        else artists.filter { it.name.contains(q, true) }
    }
    val filteredPlaylists = remember(playlists, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) playlists
        else playlists.filter { it.name.contains(q, true) }
    }
    val trackIdSet = remember(tracks) { tracks.mapTo(HashSet()) { it.id } }

    val headerTitle = when (drillCollection) {
        is DrillCollection.Album -> drillCollection.group.name
        is DrillCollection.Artist -> drillCollection.group.name
        is DrillCollection.SavedPlaylist -> drillCollection.playlist.name
        DrillCollection.Favorites -> "Favorit"
        null -> when (selectedTab) {
            LibraryTab.SONGS -> "MusicPlay"
            LibraryTab.ALBUMS -> "Album"
            LibraryTab.ARTISTS -> "Artis"
            LibraryTab.PLAYLISTS -> "Playlist"
        }
    }

    val headerSubtitle = if (isScanning) {
        "Memindai koleksi..."
    } else {
        when (drillCollection) {
            is DrillCollection.Album -> "${drillCollection.group.artist} • ${drillCollection.group.tracks.size} lagu"
            is DrillCollection.Artist -> "${drillCollection.group.tracks.size} lagu"
            is DrillCollection.SavedPlaylist -> {
                val count = drillCollection.playlist.trackIds.count { it in trackIdSet }
                "$count lagu"
            }
            DrillCollection.Favorites -> "${tracks.count { it.id in favorites }} lagu"
            null -> when (selectedTab) {
                LibraryTab.SONGS -> "${filteredSongs.size} lagu"
                LibraryTab.ALBUMS -> "${filteredAlbums.size} album"
                LibraryTab.ARTISTS -> "${filteredArtists.size} artis"
                LibraryTab.PLAYLISTS -> "${filteredPlaylists.size} playlist"
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            !hasPermission -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionEmptyState(onRequestPermission = onRequestPermission)
                }
            }

            isScanning -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = g.accent)
                        Spacer(Modifier.height(12.dp))
                        Text("Memindai koleksi audio...", color = g.textMuted)
                    }
                }
            }

            else -> {
                // 1) HorizontalPager mulai dari y = 0 agar daftar mengalir di belakang LiquidGlassHeader
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isDetailOpen,
                    beyondViewportPageCount = 1,
                    key = { LibraryTab.entries[it].name },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = size.width * pagerShiftFraction
                            alpha = pagerAlpha
                        }
                ) { pageIndex ->
                    when (LibraryTab.entries[pageIndex]) {
                        LibraryTab.SONGS -> {
                            if (filteredSongs.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            start = 18.dp,
                                            end = 18.dp,
                                            top = listTopPadding
                                        ),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    EmptyLibraryCard(
                                        title = if (tracks.isEmpty()) "Belum ada file audio" else "Tidak ditemukan",
                                        subtitle = if (tracks.isEmpty()) {
                                            "Masukkan musik ke perangkat atau tekan menu titik tiga di kanan atas untuk impor manual."
                                        } else {
                                            "Coba kata kunci atau format audio lain."
                                        },
                                        actionLabel = if (tracks.isEmpty()) "Pilih File Audio" else "Reset Cari",
                                        onAction = {
                                            if (tracks.isEmpty()) onImportAudioFiles() else onSearchQueryChange("")
                                        }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = songsListState,
                                    contentPadding = PaddingValues(
                                        start = 18.dp,
                                        end = 18.dp,
                                        top = listTopPadding,
                                        bottom = listBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(filteredSongs, key = { _, t -> t.id }) { index, track ->
                                        TrackRow(
                                            track = track,
                                            isActive = track.id == activeTrackId,
                                            isPlaying = isPlaying,
                                            isFavorite = track.id in favorites,
                                            onClick = { onPlayQueue(filteredSongs, index) },
                                            onToggleFavorite = { onToggleFavorite(track) },
                                            onPlayNext = { onPlayNext(track) },
                                            onAddToPlaylist = { onOpenAddToPlaylist(track) }
                                        )
                                    }
                                }
                            }
                        }

                        LibraryTab.ALBUMS -> {
                            if (filteredAlbums.isEmpty() && searchQuery.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 18.dp, end = 18.dp, top = listTopPadding),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    EmptyLibraryCard(
                                        title = "Album tidak ditemukan",
                                        subtitle = "Coba kata kunci nama album atau artis lain.",
                                        actionLabel = "Reset Cari",
                                        onAction = { onSearchQueryChange("") }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = albumsListState,
                                    contentPadding = PaddingValues(
                                        start = 18.dp,
                                        end = 18.dp,
                                        top = listTopPadding,
                                        bottom = listBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(filteredAlbums, key = { _, a -> a.name }) { _, album ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(RoundedCornerShape(18.dp), strong = false, elevation = 3.dp)
                                                .clickable { onOpenDrill(DrillCollection.Album(album)) }
                                                .padding(10.dp)
                                        ) {
                                            ArtworkThumb(track = album.tracks.first(), sizeDp = 56, cornerRadiusDp = 14)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = album.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = g.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${album.artist} • ${album.tracks.size} lagu",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = g.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        LibraryTab.ARTISTS -> {
                            if (filteredArtists.isEmpty() && searchQuery.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 18.dp, end = 18.dp, top = listTopPadding),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    EmptyLibraryCard(
                                        title = "Artis tidak ditemukan",
                                        subtitle = "Coba kata kunci nama artis lain.",
                                        actionLabel = "Reset Cari",
                                        onAction = { onSearchQueryChange("") }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = artistsListState,
                                    contentPadding = PaddingValues(
                                        start = 18.dp,
                                        end = 18.dp,
                                        top = listTopPadding,
                                        bottom = listBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(filteredArtists, key = { _, a -> a.name }) { _, artist ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(RoundedCornerShape(18.dp), strong = false, elevation = 3.dp)
                                                .clickable { onOpenDrill(DrillCollection.Artist(artist)) }
                                                .padding(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(g.accentSoft),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = artist.name.take(1).uppercase(),
                                                    color = g.accent,
                                                    style = MaterialTheme.typography.titleLarge
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = artist.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = g.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${artist.tracks.size} lagu",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = g.textMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        LibraryTab.PLAYLISTS -> {
                            val trimmedQuery = searchQuery.trim()
                            val showFavoritesCard = trimmedQuery.isEmpty() || "favorit".contains(trimmedQuery, true)
                            val showCreateCard = trimmedQuery.isEmpty()

                            LazyColumn(
                                state = playlistsListState,
                                contentPadding = PaddingValues(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = listTopPadding,
                                    bottom = listBottomPadding
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (showFavoritesCard) {
                                    item(key = "fav_card") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(RoundedCornerShape(20.dp), strong = true, elevation = 5.dp)
                                                .clickable { onOpenDrill(DrillCollection.Favorites) }
                                                .padding(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(g.accentSoft),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Favorite,
                                                    contentDescription = null,
                                                    tint = g.accent
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Lagu Favorit",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = g.textPrimary
                                                )
                                                Text(
                                                    "${favorites.size} lagu tersimpan",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = g.textMuted
                                                )
                                            }
                                        }
                                    }
                                }
                                if (showCreateCard) {
                                    item(key = "new_playlist") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(RoundedCornerShape(20.dp), strong = false, elevation = 3.dp)
                                                .clickable(onClick = onOpenCreatePlaylist)
                                                .padding(14.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = g.accent)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                "Buat Playlist Baru",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = g.accent
                                            )
                                        }
                                    }
                                }
                                if (filteredPlaylists.isEmpty() && !showFavoritesCard && trimmedQuery.isNotEmpty()) {
                                    item(key = "empty_playlist_search") {
                                        EmptyLibraryCard(
                                            title = "Playlist tidak ditemukan",
                                            subtitle = "Coba kata kunci nama playlist lain.",
                                            actionLabel = "Reset Cari",
                                            onAction = { onSearchQueryChange("") }
                                        )
                                    }
                                } else {
                                    itemsIndexed(filteredPlaylists, key = { _, p -> p.id }) { _, playlist ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(RoundedCornerShape(20.dp), strong = false, elevation = 3.dp)
                                                .clickable { onOpenDrill(DrillCollection.SavedPlaylist(playlist)) }
                                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                                contentDescription = null,
                                                tint = g.textPrimary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = playlist.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = g.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${playlist.trackIds.size} lagu",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = g.textMuted
                                                )
                                            }
                                            IconButton(onClick = { onDeletePlaylist(playlist) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = "Hapus playlist",
                                                    tint = g.textMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2) Lapisan Detail Album / Artis / Playlist / Favorit (slide push ala iOS)
                AnimatedContent(
                    targetState = drillCollection,
                    transitionSpec = {
                        if (targetState != null) {
                            (slideInHorizontally(
                                animationSpec = spring(
                                    dampingRatio = 0.86f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                initialOffsetX = { (it * 0.28f).toInt() }
                            ) + fadeIn(tween(220))).togetherWith(fadeOut(tween(140)))
                        } else {
                            fadeIn(tween(140)).togetherWith(
                                slideOutHorizontally(
                                    animationSpec = tween(240),
                                    targetOffsetX = { (it * 0.28f).toInt() }
                                ) + fadeOut(tween(170))
                            )
                        }.using(SizeTransform(clip = false))
                    },
                    label = "drillDetailTransition",
                    modifier = Modifier.fillMaxSize()
                ) { currentDrill ->
                    if (currentDrill != null) {
                        val detailTracks = remember(currentDrill, tracks, favorites, searchQuery, sortOrder) {
                            val base = when (currentDrill) {
                                is DrillCollection.Album -> currentDrill.group.tracks
                                is DrillCollection.Artist -> currentDrill.group.tracks
                                is DrillCollection.SavedPlaylist -> {
                                    val map = tracks.associateBy { it.id }
                                    currentDrill.playlist.trackIds.mapNotNull { map[it] }
                                }
                                DrillCollection.Favorites -> tracks.filter { it.id in favorites }
                            }
                            filterAndSortTracks(base, searchQuery, sortOrder)
                        }

                        // Penangkap sentuhan agar klik kosong tidak tembus ke pager di belakang
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            if (detailTracks.isEmpty() && searchQuery.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 18.dp, end = 18.dp, top = listTopPadding),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    EmptyLibraryCard(
                                        title = "Tidak ditemukan",
                                        subtitle = "Tidak ada lagu yang cocok di dalam koleksi ini.",
                                        actionLabel = "Reset Cari",
                                        onAction = { onSearchQueryChange("") }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = detailListState,
                                    contentPadding = PaddingValues(
                                        start = 18.dp,
                                        end = 18.dp,
                                        top = listTopPadding,
                                        bottom = listBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (detailTracks.isNotEmpty()) {
                                        item(key = "detail_actions") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Button(
                                                    onClick = { onPlayQueue(detailTracks, 0) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = g.accent),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Putar Semua")
                                                }
                                                Button(
                                                    onClick = { onPlayQueue(detailTracks.shuffled(), 0) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = g.glassStrong,
                                                        contentColor = g.textPrimary
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Shuffle,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Acak")
                                                }
                                            }
                                        }
                                    }
                                    itemsIndexed(
                                        items = detailTracks,
                                        key = { idx, t -> "${t.id}_$idx" }
                                    ) { index, track ->
                                        TrackRow(
                                            track = track,
                                            isActive = track.id == activeTrackId,
                                            isPlaying = isPlaying,
                                            isFavorite = track.id in favorites,
                                            onClick = { onPlayQueue(detailTracks, index) },
                                            onToggleFavorite = { onToggleFavorite(track) },
                                            onPlayNext = { onPlayNext(track) },
                                            onAddToPlaylist = { onOpenAddToPlaylist(track) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) Header mengambang bergaya air kaca (saat izin belum diberikan, cukup tampilkan judul bersih)
        if (hasPermission) {
            LiquidGlassHeader(
                title = headerTitle,
                subtitle = headerSubtitle,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                sortOrder = sortOrder,
                onSortOrderChange = onSortOrderChange,
                sortLabel = { it.label },
                isScanning = isScanning,
                onRescan = onRescan,
                onImportAudioFiles = onImportAudioFiles,
                showBackButton = isDetailOpen,
                onBack = if (isDetailOpen) {
                    { onOpenDrill(null) }
                } else {
                    null
                },
                onCreatePlaylist = if (selectedTab == LibraryTab.PLAYLISTS && !isDetailOpen) {
                    onOpenCreatePlaylist
                } else {
                    null
                },
                scrollProgressProvider = { headerScrollProgressState.value },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .align(Alignment.TopStart)
            ) {
                Text(
                    text = "MusicPlay",
                    style = MaterialTheme.typography.displaySmall,
                    color = g.textPrimary
                )
            }
        }
    }
}

private fun filterAndSortTracks(
    tracks: List<Track>,
    searchQuery: String,
    sortOrder: SortOrder
): List<Track> {
    val q = searchQuery.trim()
    val base = if (q.isEmpty()) tracks else tracks.filter {
        it.title.contains(q, true) ||
                it.artist.contains(q, true) ||
                it.album.contains(q, true) ||
                it.extension.contains(q, true)
    }
    return when (sortOrder) {
        SortOrder.TITLE -> base.sortedBy { it.title.lowercase() }
        SortOrder.ARTIST -> base.sortedBy { it.artist.lowercase() }
        SortOrder.ALBUM -> base.sortedBy { it.album.lowercase() }
        SortOrder.DATE_ADDED -> base.sortedByDescending { it.dateAddedSec }
        SortOrder.DURATION -> base.sortedByDescending { it.durationMs }
    }
}

@Composable
private fun PermissionEmptyState(onRequestPermission: () -> Unit) {
    val g = LocalGlassPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(28.dp), strong = true, elevation = 10.dp)
            .padding(28.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = g.accent,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Izinkan Akses Audio",
            style = MaterialTheme.typography.titleLarge,
            color = g.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "MusicPlay perlu izin membaca penyimpanan lokal untuk menampilkan musik offline kamu.",
            style = MaterialTheme.typography.bodyMedium,
            color = g.textMuted
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = g.accent)
        ) {
            Text("Berikan Izin")
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val g = LocalGlassPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .liquidGlass(RoundedCornerShape(26.dp), strong = false, elevation = 6.dp)
            .padding(24.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = g.textMuted)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onAction,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = g.accent)
        ) {
            Text(actionLabel)
        }
    }
}
