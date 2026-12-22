package com.primadev.musicplay.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object MediaStoreScanner {

    val SUPPORTED_EXTENSIONS = setOf(
        "MP3", "M4A", "AAC", "FLAC", "WAV", "OGG", "OGA", "OPUS",
        "WMA", "ALAC", "AIFF", "AIF", "AMR", "AWB", "AC3", "EAC3",
        "DTS", "APE", "WV", "MPC", "MID", "MIDI", "WEBM", "MKA",
        "CAF", "DSF", "DFF", "TTA", "TAK"
    )

    suspend fun scanDeviceAudio(
        context: Context,
        minDurationMs: Long = 3_000L
    ): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.IS_MUSIC
        )

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol).orEmpty()
                val mimeType = cursor.getString(mimeCol)
                val isMusic = cursor.getInt(isMusicCol) != 0
                val durationMs = cursor.getLong(durationCol)

                val ext = displayName.substringAfterLast('.', "").uppercase(Locale.ROOT)
                val supportedFormat = ext in SUPPORTED_EXTENSIONS ||
                        (mimeType?.startsWith("audio/") == true)

                if (!supportedFormat) continue
                if (!isMusic && durationMs < minDurationMs) continue
                if (durationMs < minDurationMs && ext != "MID" && ext != "MIDI") continue

                val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.')
                        .ifBlank { "Track Tanpa Judul" }

                val artist = sanitizeTag(cursor.getString(artistCol), "Artis Tidak Dikenal")
                val album = sanitizeTag(cursor.getString(albumCol), "Album Tidak Dikenal")
                val contentUri = ContentUris.withAppendedId(collection, id)

                tracks += Track(
                    id = contentUri.toString(),
                    title = rawTitle,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                    dateAddedSec = cursor.getLong(dateCol),
                    contentUri = contentUri,
                    mimeType = mimeType,
                    extension = ext.ifBlank { guessExtFromMime(mimeType) }
                )
            }
        }
        tracks
    }

    suspend fun buildTrackFromSafUri(
        context: Context,
        uri: Uri
    ): Track? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = ""
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) displayName = c.getString(idx).orEmpty()
            }
        }
        val ext = displayName.substringAfterLast('.', "").uppercase(Locale.ROOT)
        val mime = resolver.getType(uri)

        if (ext !in SUPPORTED_EXTENSIONS && mime?.startsWith("audio/") != true) {
            return@withContext null
        }

        val retriever = MediaMetadataRetriever()
        var title = displayName.substringBeforeLast('.').ifBlank { "File Audio" }
        var artist = "Artis Tidak Dikenal"
        var album = "File Impor"
        var duration = 0L

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.let { artist = sanitizeTag(it, "Artis Tidak Dikenal") }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.let { album = sanitizeTag(it, "File Impor") }
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            // Biarkan fallback nama file dipakai jika metadata gagal terbaca
        } finally {
            runCatching { retriever.release() }
        }

        Track(
            id = uri.toString(),
            title = title,
            artist = artist,
            album = album,
            durationMs = duration,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            contentUri = uri,
            mimeType = mime,
            extension = ext.ifBlank { guessExtFromMime(mime) },
            isExternalImport = true
        )
    }

    suspend fun extractTrackDetails(
        context: Context,
        uri: Uri
    ): TrackDetails = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 0
            } else {
                0
            }
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            TrackDetails(bitrateBps = bitrate, sampleRateHz = sampleRate, mimeType = mime)
        } catch (_: Exception) {
            TrackDetails()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sanitizeTag(raw: String?, fallback: String): String {
        val cleaned = raw?.trim().orEmpty()
        return if (cleaned.isEmpty() || cleaned.equals("<unknown>", ignoreCase = true)) {
            fallback
        } else {
            cleaned
        }
    }

    private fun guessExtFromMime(mime: String?): String = when {
        mime == null -> "AUDIO"
        mime.contains("flac", true) -> "FLAC"
        mime.contains("mpeg", true) || mime.contains("mp3", true) -> "MP3"
        mime.contains("mp4", true) || mime.contains("m4a", true) -> "M4A"
        mime.contains("aac", true) -> "AAC"
        mime.contains("opus", true) -> "OPUS"
        mime.contains("ogg", true) || mime.contains("vorbis", true) -> "OGG"
        mime.contains("wav", true) -> "WAV"
        mime.contains("amr", true) -> "AMR"
        mime.contains("webm", true) -> "WEBM"
        mime.contains("midi", true) -> "MID"
        else -> "AUDIO"
    }
}
