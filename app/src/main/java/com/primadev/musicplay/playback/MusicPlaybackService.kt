package com.primadev.musicplay.playback

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Size
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.primadev.musicplay.MainActivity
import com.primadev.musicplay.R
import com.primadev.musicplay.data.FavoriteStateBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class MusicPlaybackService : MediaSessionService() {

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "com.primadev.musicplay.OPEN_NOW_PLAYING"
        const val ACTION_TOGGLE_FAVORITE = "com.primadev.musicplay.ACTION_TOGGLE_FAVORITE"
        const val ACTION_REFRESH_FAVORITE = "com.primadev.musicplay.ACTION_REFRESH_FAVORITE"

        private const val MAX_ARTWORK_PX = 384
        private const val MAX_ARTWORK_BYTES = 120_000
    }

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var artworkJob: Job? = null
    private var currentArtworkTrackId: String? = null

    @Volatile
    private var currentArtworkColor: Int? = null

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updateFavoriteCustomLayout()
            loadArtworkForCurrentTrack(mediaItem)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                updateFavoriteCustomLayout()
                loadArtworkForCurrentTrack(mediaSession?.player?.currentMediaItem)
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_REFRESH_FAVORITE, Bundle.EMPTY))
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onPostConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ) {
            updateFavoriteCustomLayout()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                ACTION_TOGGLE_FAVORITE -> {
                    val trackId = session.player.currentMediaItem?.mediaId
                    if (!trackId.isNullOrBlank()) {
                        FavoriteStateBridge.toggle(this@MusicPlaybackService, trackId)
                    }
                    updateFavoriteCustomLayout()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_REFRESH_FAVORITE -> {
                    updateFavoriteCustomLayout()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                else -> super.onCustomCommand(session, controller, customCommand, args)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        FavoriteStateBridge.ensureLoaded(this)

        val defaultProvider = DefaultMediaNotificationProvider.Builder(this).build()
        setMediaNotificationProvider(DynamicColorMediaNotificationProvider(defaultProvider))

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(playerListener)

        val openPlayerIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            openPlayerIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(sessionCallback)
            .build()

        updateFavoriteCustomLayout()
    }

    private fun updateFavoriteCustomLayout() {
        val session = mediaSession ?: return
        val trackId = session.player.currentMediaItem?.mediaId
        val isFav = !trackId.isNullOrBlank() && FavoriteStateBridge.isFavorite(this, trackId)

        @Suppress("DEPRECATION")
        val favButton = CommandButton.Builder()
            .setDisplayName(if (isFav) "Hapus dari Favorit" else "Tambah ke Favorit")
            .setIconResId(
                if (isFav) R.drawable.ic_notif_favorite_filled
                else R.drawable.ic_notif_favorite_border
            )
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
            .setEnabled(!trackId.isNullOrBlank())
            .build()

        session.setCustomLayout(ImmutableList.of(favButton))
    }

    private fun loadArtworkForCurrentTrack(mediaItem: MediaItem?) {
        if (mediaItem == null) {
            artworkJob?.cancel()
            currentArtworkTrackId = null
            currentArtworkColor = null
            return
        }

        val targetId = mediaItem.mediaId
        if (targetId.isBlank()) return
        if (targetId == currentArtworkTrackId && mediaItem.mediaMetadata.artworkData != null) {
            return
        }

        val rawUri = mediaItem.mediaMetadata.extras?.getString("contentUri")
            ?: mediaItem.requestMetadata.mediaUri?.toString()
            ?: mediaItem.localConfiguration?.uri?.toString()
            ?: run {
                currentArtworkTrackId = targetId
                currentArtworkColor = null
                return
            }

        artworkJob?.cancel()
        currentArtworkTrackId = targetId
        val contentUri = Uri.parse(rawUri)

        artworkJob = serviceScope.launch {
            val payload = withContext(Dispatchers.IO) {
                extractArtworkPayload(contentUri)
            }
            if (!isActive || currentArtworkTrackId != targetId) return@launch

            currentArtworkColor = payload?.dominantColor

            val player = mediaSession?.player ?: return@launch
            val idx = player.currentMediaItemIndex
            val current = player.currentMediaItem ?: return@launch
            if (current.mediaId != targetId || idx !in 0 until player.mediaItemCount) return@launch

            val updatedMeta = current.mediaMetadata.buildUpon()
                .setArtworkData(
                    payload?.jpegBytes,
                    if (payload != null) MediaMetadata.PICTURE_TYPE_FRONT_COVER else null
                )
                .build()

            val updatedItem = current.buildUpon()
                .setMediaMetadata(updatedMeta)
                .build()

            // URI & localConfiguration identik -> ExoPlayer update metadata tanpa memutus audio
            player.replaceMediaItem(idx, updatedItem)
            updateFavoriteCustomLayout()
        }
    }

    private data class ArtworkPayload(
        val jpegBytes: ByteArray,
        val dominantColor: Int
    )

    private fun extractArtworkPayload(uri: Uri): ArtworkPayload? {
        val rawBitmap = decodeEmbeddedBitmap(uri) ?: decodeThumbnailBitmap(uri) ?: return null
        val scaled = scaleDownIfNeeded(rawBitmap, MAX_ARTWORK_PX)
        val dominant = extractDominantNotificationColor(scaled)
        val jpegBytes = compressWithinLimit(scaled, MAX_ARTWORK_BYTES)

        if (scaled !== rawBitmap) rawBitmap.recycle()
        scaled.recycle()

        return jpegBytes?.let { ArtworkPayload(it, dominant) }
    }

    private fun decodeEmbeddedBitmap(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            val embedded = retriever.embeddedPicture ?: return null
            decodeSampledBytes(embedded, MAX_ARTWORK_PX)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeThumbnailBitmap(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            contentResolver.loadThumbnail(uri, Size(MAX_ARTWORK_PX, MAX_ARTWORK_PX), null)
        }.getOrNull()
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 ||
            bounds.outHeight / sampleSize > maxDim * 2
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim || largest <= 0) return source
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun compressWithinLimit(bitmap: Bitmap, maxBytes: Int): ByteArray? {
        val qualities = intArrayOf(86, 72, 58)
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            if (!ok) return null
            val bytes = out.toByteArray()
            if (bytes.size <= maxBytes) return bytes
        }
        return null
    }

    /**
     * Sampling cepat 24x24 untuk warna dominan yang dalam & enak dibaca (tanpa library tambahan).
     * Di Android 13+, System UI akan mengabaikan setColor dan memakai palet otomatis dari largeIcon.
     */
    private fun extractDominantNotificationColor(bitmap: Bitmap): Int {
        val sample = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val pixels = IntArray(24 * 24)
        sample.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        if (sample !== bitmap) sample.recycle()

        var weightedR = 0f
        var weightedG = 0f
        var weightedB = 0f
        var totalWeight = 0f
        val hsv = FloatArray(3)

        for (px in pixels) {
            Color.colorToHSV(px, hsv)
            val sat = hsv[1]
            val value = hsv[2]
            if (value < 0.12f || value > 0.94f) continue
            val weight = 0.2f + sat * sat * 2.2f
            weightedR += Color.red(px) * weight
            weightedG += Color.green(px) * weight
            weightedB += Color.blue(px) * weight
            totalWeight += weight
        }

        if (totalWeight <= 0.01f) return Color.parseColor("#1E293B")

        val avgColor = Color.rgb(
            (weightedR / totalWeight).roundToInt().coerceIn(0, 255),
            (weightedG / totalWeight).roundToInt().coerceIn(0, 255),
            (weightedB / totalWeight).roundToInt().coerceIn(0, 255)
        )
        Color.colorToHSV(avgColor, hsv)
        hsv[1] = hsv[1].coerceIn(0.32f, 0.78f)
        hsv[2] = hsv[2].coerceIn(0.24f, 0.46f)
        return Color.HSVToColor(hsv)
    }

    private inner class DynamicColorMediaNotificationProvider(
        private val delegate: DefaultMediaNotificationProvider
    ) : MediaNotification.Provider {

        override fun createNotification(
            mediaSession: MediaSession,
            customLayout: ImmutableList<CommandButton>,
            actionFactory: MediaNotification.ActionFactory,
            onNotificationChangedCallback: MediaNotification.Provider.Callback
        ): MediaNotification {
            val base = delegate.createNotification(
                mediaSession,
                customLayout,
                actionFactory,
                onNotificationChangedCallback
            )

            // Android 13+ otomatis mewarnai media card langsung dari Bitmap largeIcon/artworkData
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return base
            }

            val dynamicColor = currentArtworkColor ?: return base
            return runCatching {
                val updated = Notification.Builder.recoverBuilder(
                    this@MusicPlaybackService,
                    base.notification
                )
                    .setColor(dynamicColor)
                    .setColorized(true)
                    .build()
                MediaNotification(base.notificationId, updated)
            }.getOrDefault(base)
        }

        override fun handleCustomCommand(
            session: MediaSession,
            action: String,
            extras: Bundle
        ): Boolean {
            return delegate.handleCustomCommand(session, action, extras)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        artworkJob?.cancel()
        serviceScope.cancel()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
