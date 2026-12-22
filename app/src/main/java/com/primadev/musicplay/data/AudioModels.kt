package com.primadev.musicplay.data

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val contentUri: Uri,
    val mimeType: String?,
    val extension: String,
    val isExternalImport: Boolean = false
) {
    val isLossless: Boolean
        get() = extension in LOSSLESS_EXTENSIONS

    companion object {
        val LOSSLESS_EXTENSIONS = setOf(
            "FLAC", "WAV", "ALAC", "AIFF", "AIF", "APE", "WV", "DSF", "DFF", "TTA", "TAK"
        )
    }
}

@Immutable
data class TrackDetails(
    val bitrateBps: Int = 0,
    val sampleRateHz: Int = 0,
    val mimeType: String? = null
)

@Immutable
data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList()
)

@Immutable
data class AlbumGroup(
    val name: String,
    val artist: String,
    val tracks: List<Track>
)

@Immutable
data class ArtistGroup(
    val name: String,
    val tracks: List<Track>
)

enum class LibraryTab(val label: String) {
    SONGS("Lagu"),
    ALBUMS("Album"),
    ARTISTS("Artis"),
    PLAYLISTS("Playlist")
}

enum class SortOrder(val label: String) {
    TITLE("Judul (A–Z)"),
    ARTIST("Artis"),
    ALBUM("Album"),
    DATE_ADDED("Terbaru Ditambahkan"),
    DURATION("Durasi Terpanjang")
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
