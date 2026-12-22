package com.primadev.musicplay.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ArtworkCache {
    private const val MAX_ENTRIES = 60
    private val cache = LruCache<String, ImageBitmap>(MAX_ENTRIES)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    /** Ambil bitmap yang sudah ada di RAM untuk trackId mana pun (hindari I/O ganda). */
    fun findByTrackId(trackId: String): ImageBitmap? {
        val prefix = "${trackId}_"
        return cache.snapshot().entries.firstOrNull { it.key.startsWith(prefix) }?.value
    }
}

@Composable
fun rememberAlbumArtwork(
    track: Track?,
    targetSizePx: Int = 360
): ImageBitmap? {
    val context = LocalContext.current
    val key = track?.let { "${it.id}_$targetSizePx" }
    val artwork by produceState<ImageBitmap?>(
        initialValue = key?.let { ArtworkCache.get(it) },
        key1 = key
    ) {
        if (track == null || key == null) {
            value = null
            return@produceState
        }
        ArtworkCache.get(key)?.let {
            value = it
            return@produceState
        }
        val loaded = loadArtworkBitmap(context, track, targetSizePx)
        if (loaded != null) {
            ArtworkCache.put(key, loaded)
        }
        value = loaded
    }
    return artwork
}

internal suspend fun loadArtworkBitmap(
    context: Context,
    track: Track,
    maxPx: Int
): ImageBitmap? = withContext(Dispatchers.IO) {
    // 1. Prioritas: embedded cover langsung dari file audio
    val retriever = MediaMetadataRetriever()
    val embedded = try {
        retriever.setDataSource(context, track.contentUri)
        retriever.embeddedPicture
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }

    if (embedded != null && embedded.isNotEmpty()) {
        decodeSampledBitmap(embedded, maxPx)?.let { return@withContext it.asImageBitmap() }
    }

    // 2. Fallback: MediaStore thumbnail (API 29+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            context.contentResolver.loadThumbnail(
                track.contentUri,
                Size(maxPx, maxPx),
                null
            ).asImageBitmap()
        }.getOrNull()
    } else {
        null
    }
}

private fun decodeSampledBitmap(bytes: ByteArray, reqSize: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > reqSize * 2 || bounds.outHeight / sample > reqSize * 2) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}
