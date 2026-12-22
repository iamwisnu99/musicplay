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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.primadev.musicplay.data.AlbumGroup
import com.primadev.musicplay.data.ArtistGroup
import com.primadev.musicplay.data.LibraryTab
import com.primadev.musicplay.data.Playlist
import com.primadev.musicplay.data.SortOrder
import com.primadev.musicplay.data.Track
import com.primadev.musicplay.ui.components.ArtworkThumb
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

    var showSortMenu by remember { mutableStateOf(false) }
    var baseHeaderHeightDp by remember { mutableStateOf(96.dp) }

    val songsListState = rememberLazyListState()
    val albumsListState = rememberLazyListState()
    val artistsListState = rememberLazyListState()
    val playlistsListState = rememberLazyListState()
    val detailListState = rememberLazyListState()

    LaunchedEffect(drillCollection) {
        if (drillCollection != null) detailListState.scrollToItem(0)
    }

    val activeScrollState = when {
        drillCollection != null -> detailListState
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

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = navBottomInset + 104.dp
    val listTopPadding = baseHeaderHeightDp + 10.dp
    val songsListTopPadding = baseHeaderHeightDp + 62.dp

    val isDetailOpen = drillCollection != null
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

    // Filter & grouping di-memoize di luar pager lambda agar swipe super enteng
    val filteredSongs = remember(tracks, searchQuery, sortOrder) {
        val q = searchQuery.trim()
        val base = if (q.isEmpty()) tracks else tracks.filter {
            it.title.contains(q, true) ||
                    it.artist.contains(q, true) ||
                    it.album.contains(q, true) ||
                    it.extension.contains(q, true)
        }
        when (sortOrder) {
            SortOrder.TITLE -> base.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> base.sortedBy { it.artist.lowercase() }
            SortOrder.ALBUM -> base.sortedBy { it.album.lowercase() }
            SortOrder.DATE_ADDED -> base.sortedByDescending { it.dateAddedSec }
            SortOrder.DURATION -> base.sortedByDescending { it.durationMs }
        }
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
                // 1) HorizontalPager tetap hidup di belakang agar posisi scroll tiap tab tidak hilang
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
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (filteredSongs.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(
                                                start = 18.dp,
                                                end = 18.dp,
                                                top = songsListTopPadding
                                            ),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        EmptyLibraryCard(
                                            title = if (tracks.isEmpty()) "Belum ada file audio" else "Tidak ditemukan",
                                            subtitle = if (tracks.isEmpty()) {
                                                "Masukkan musik ke perangkat atau klik ikon file di kanan atas untuk impor manual."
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
                                            top = songsListTopPadding,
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

                                // Bilah pencarian menempel di halaman Lagu agar ikut terseret mulus saat swipe
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 18.dp,
                                            end = 18.dp,
                                            top = baseHeaderHeightDp + 6.dp
                                        )
                                        .liquidGlass(RoundedCornerShape(22.dp), strong = true, elevation = 6.dp)
                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = g.textMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Cari judul, artis, album, atau format...",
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
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = g.textPrimary),
                                            cursorBrush = SolidColor(g.accent),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus pencarian",
                                            tint = g.textMuted,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { onSearchQueryChange("") }
                                        )
                                    }
                                }
                            }
                        }

                        LibraryTab.ALBUMS -> {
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
                                itemsIndexed(albums, key = { _, a -> a.name }) { _, album ->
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

                        LibraryTab.ARTISTS -> {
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
                                itemsIndexed(artists, key = { _, a -> a.name }) { _, artist ->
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

                        LibraryTab.PLAYLISTS -> {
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
                                itemsIndexed(playlists, key = { _, p -> p.id }) { _, playlist ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlass(RoundedCornerShape(20.dp), strong = false, elevation = 3.dp)
                                            .clickable { onOpenDrill(DrillCollection.SavedPlaylist(playlist)) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlaylistPlay,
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
                        val detailTracks = remember(currentDrill, tracks, favorites) {
                            when (currentDrill) {
                                is DrillCollection.Album -> currentDrill.group.tracks
                                is DrillCollection.Artist -> currentDrill.group.tracks
                                is DrillCollection.SavedPlaylist -> {
                                    val map = tracks.associateBy { it.id }
                                    currentDrill.playlist.trackIds.mapNotNull { map[it] }
                                }
                                DrillCollection.Favorites -> tracks.filter { it.id in favorites }
                            }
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

        // 3) Header mengambang tanpa latar padat (status bar tetap 100% transparan)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    baseHeaderHeightDp = with(density) { coords.size.height.toDp() }
                }
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 6.dp)
        ) {
            if (drillCollection != null) {
                IconButton(
                    onClick = { onOpenDrill(null) },
                    modifier = Modifier
                        .size(40.dp)
                        .liquidGlass(CircleShape, strong = true, elevation = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = g.textPrimary
                    )
                }
                Spacer(Modifier.width(12.dp))
            }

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

            AnimatedContent(
                targetState = headerTitle,
                transitionSpec = {
                    (slideInVertically(tween(200)) { it / 3 } + fadeIn(tween(200))).togetherWith(
                        slideOutVertically(tween(160)) { -it / 3 } + fadeOut(tween(140))
                    )
                },
                label = "headerTitleTransition",
                modifier = Modifier.weight(1f)
            ) { titleText ->
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.displaySmall,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasPermission && drillCollection == null) {
                Row(
                    modifier = Modifier
                        .liquidGlass(RoundedCornerShape(50), strong = true, elevation = 6.dp)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onImportAudioFiles, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = "Impor file audio",
                            tint = g.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onRescan, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Pindai ulang",
                            tint = g.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (selectedTab == LibraryTab.SONGS) {
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sort,
                                    contentDescription = "Urutkan",
                                    tint = g.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                SortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = order.label,
                                                fontWeight = if (order == sortOrder) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                color = if (order == sortOrder) g.accent else g.textPrimary
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSortOrderChange(order)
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
