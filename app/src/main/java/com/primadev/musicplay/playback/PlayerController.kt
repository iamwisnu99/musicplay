package com.primadev.musicplay.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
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
            val c = controller
            _uiState.update {
                it.copy(
                    isPlaying = isPlaying,
                    positionMs = c?.currentPosition?.coerceAtLeast(0L) ?: it.positionMs,
                    durationMs = c?.duration?.takeIf { d -> d > 0L } ?: it.durationMs
                )
            }
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncFromController()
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

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _uiState.update { it.copy(playbackSpeed = playbackParameters.speed) }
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
            if (controllerFuture !== future) return@addListener
            val mediaController = runCatching { future.get() }.getOrNull()
            if (mediaController == null) {
                controllerFuture = null
                return@addListener
            }
            controller = mediaController
            mediaController.addListener(listener)
            syncFromController(mediaController)
            refreshNotificationFavorite()
        }, ContextCompat.getMainExecutor(context))
    }

    fun refreshNotificationFavorite() {
        val c = controller ?: return
        if (!c.isConnected) return
        c.sendCustomCommand(
            SessionCommand(MusicPlaybackService.ACTION_REFRESH_FAVORITE, Bundle.EMPTY),
            Bundle.EMPTY
        )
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
        if (index !in 0 until c.mediaItemCount) return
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
        } else {
            c.seekTo(0L)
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

    private fun syncFromController(target: MediaController? = controller) {
        val c = target ?: return
        val existingById = _uiState.value.queue.associateBy { it.id }
        val count = c.mediaItemCount
        val restoredQueue = if (count > 0) {
            (0 until count).mapNotNull { i ->
                val item = c.getMediaItemAt(i)
                existingById[item.mediaId] ?: item.toTrackOrNull()
            }
        } else {
            emptyList()
        }

        val rawIdx = c.currentMediaItemIndex
        val currentItem = c.currentMediaItem
        val activeTrack = currentItem?.let { item ->
            existingById[item.mediaId]
                ?: restoredQueue.getOrNull(rawIdx)?.takeIf { it.id == item.mediaId }
                ?: item.toTrackOrNull()
        } ?: restoredQueue.getOrNull(rawIdx)

        val safeIndex = if (activeTrack != null) {
            rawIdx.takeIf { it in restoredQueue.indices && restoredQueue[it].id == activeTrack.id }
                ?: restoredQueue.indexOfFirst { it.id == activeTrack.id }
        } else {
            -1
        }

        val duration = c.duration.takeIf { it > 0L } ?: activeTrack?.durationMs ?: 0L
        val mappedRepeat = when (c.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeUi.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeUi.ONE
            else -> RepeatModeUi.OFF
        }

        _uiState.update { prev ->
            prev.copy(
                queue = restoredQueue,
                currentIndex = safeIndex,
                currentTrack = activeTrack,
                isPlaying = c.isPlaying,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = c.shuffleModeEnabled,
                repeatMode = mappedRepeat,
                playbackSpeed = c.playbackParameters.speed
            )
        }

        if (c.isPlaying) {
            startPositionPolling()
        } else {
            stopPositionPolling()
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
        val parsedUri = Uri.parse(contentUri.toString())
        val extras = Bundle().apply {
            putLong("durationMs", durationMs)
            putString("extension", extension)
            putString("mimeType", mimeType)
            putLong("dateAddedSec", dateAddedSec)
            putString("contentUri", parsedUri.toString())
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(parsedUri)
            .setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(parsedUri)
                    .build()
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun MediaItem.toTrackOrNull(): Track? {
        val meta = mediaMetadata
        val extras = meta.extras
        val rawUri = extras?.getString("contentUri")
            ?: requestMetadata.mediaUri?.toString()
            ?: localConfiguration?.uri?.toString()
            ?: return null

        return Track(
            id = mediaId.ifBlank { rawUri },
            title = meta.title?.toString().orEmpty().ifBlank { "Tanpa Judul" },
            artist = meta.artist?.toString().orEmpty().ifBlank { "Artis Tidak Dikenal" },
            album = meta.albumTitle?.toString().orEmpty(),
            durationMs = extras?.getLong("durationMs") ?: 0L,
            contentUri = Uri.parse(rawUri),
            extension = extras?.getString("extension").orEmpty(),
            mimeType = extras?.getString("mimeType").orEmpty(),
            dateAddedSec = extras?.getLong("dateAddedSec") ?: 0L
        )
    }
}
