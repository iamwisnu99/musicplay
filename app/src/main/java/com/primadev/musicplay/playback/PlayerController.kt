package com.primadev.musicplay.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.primadev.musicplay.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepeatModeUi { OFF, ALL, ONE }

@Immutable
data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeUi = RepeatModeUi.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int? = null
)

class PlayerController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionJob: Job? = null
    private var sleepJob: Job? = null

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncCurrentTrackFromPlayer()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncCurrentTrackFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeUi.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeUi.ONE
                else -> RepeatModeUi.OFF
            }
            _uiState.update { it.copy(repeatMode = mapped) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val format = _uiState.value.currentTrack?.extension ?: "audio"
            emitToast("Gagal memutar $format — butuh decoder tambahan atau file rusak")
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.getOrNull()?.let { mediaController ->
                controller = mediaController
                mediaController.addListener(listener)
                syncCurrentTrackFromPlayer()
                if (mediaController.isPlaying) startPositionPolling()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playQueue(tracks: List<Track>, startIndex: Int) {
        val c = controller ?: run {
            emitToast("Pemutar sedang disiapkan...")
            return
        }
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _uiState.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = tracks[safeIndex],
                durationMs = tracks[safeIndex].durationMs,
                positionMs = 0L
            )
        }
        c.setMediaItems(tracks.map { it.toMediaItem() }, safeIndex, 0L)
        c.prepare()
        c.play()
    }

    fun playNext(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIndex = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
        val updatedQueue = _uiState.value.queue.toMutableList()
        updatedQueue.add(insertIndex.coerceAtMost(updatedQueue.size), track)
        _uiState.update { it.copy(queue = updatedQueue) }
        c.addMediaItem(insertIndex, track.toMediaItem())
        emitToast("Berikutnya: ${track.title}")
    }

    fun jumpToQueueIndex(index: Int) {
        val c = controller ?: return
        val queue = _uiState.value.queue
        if (index !in queue.indices) return
        c.seekToDefaultPosition(index)
        c.prepare()
        c.play()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun skipNext() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val c = controller ?: return
        if (c.currentPosition > 3_500L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        val target = positionMs.coerceAtLeast(0L)
        c.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        val next = !c.shuffleModeEnabled
        c.shuffleModeEnabled = next
        emitToast(if (next) "Acak aktif" else "Acak nonaktif")
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        val next = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        c.repeatMode = next
        val label = when (next) {
            Player.REPEAT_MODE_ALL -> "Ulang semua lagu"
            Player.REPEAT_MODE_ONE -> "Ulang satu lagu"
            else -> "Ulang nonaktif"
        }
        emitToast(label)
    }

    fun setPlaybackSpeed(speed: Float) {
        val c = controller ?: return
        c.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
        emitToast("Kecepatan ${speed}x")
    }

    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        _uiState.update { it.copy(sleepTimerMinutes = minutes) }
        if (minutes == null) {
            emitToast("Timer tidur dibatalkan")
            return
        }
        emitToast("Berhenti otomatis dalam $minutes menit")
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            controller?.pause()
            _uiState.update { it.copy(sleepTimerMinutes = null) }
            emitToast("Timer tidur selesai — musik dijeda")
        }
    }

    fun emitToast(message: String) {
        _toasts.tryEmit(message)
    }

    private fun syncCurrentTrackFromPlayer() {
        val c = controller ?: return
        val idx = c.currentMediaItemIndex
        val queue = _uiState.value.queue
        val track = queue.getOrNull(idx)
        val duration = c.duration.takeIf { it > 0L } ?: track?.durationMs ?: 0L
        _uiState.update {
            it.copy(
                currentIndex = if (idx in queue.indices) idx else -1,
                currentTrack = track ?: it.currentTrack,
                durationMs = duration,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                isPlaying = c.isPlaying
            )
        }
    }

    private fun startPositionPolling() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (true) {
                val c = controller ?: break
                val duration = c.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                _uiState.update {
                    it.copy(
                        positionMs = c.currentPosition.coerceAtLeast(0L),
                        durationMs = duration
                    )
                }
                // 120ms agar transisi lirik .lrc terasa rapat & sinkron real-time
                delay(120L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    fun release() {
        stopPositionPolling()
        sleepJob?.cancel()
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(id)
            .setUri(contentUri)
            .setMediaMetadata(metadata)

        // Hindari MIME type ngawur dari MediaStore; biarkan ExoPlayer membaca header file
        if (mimeType != null &&
            mimeType.startsWith("audio/") &&
            !mimeType.contains("unknown", ignoreCase = true)
        ) {
            builder.setMimeType(mimeType)
        }
        return builder.build()
    }
}
