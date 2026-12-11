package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.example.model.AudioQuality
import com.example.model.RepeatMode
import com.example.model.Track
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val error: PlayerError? = null
)

sealed interface PlayerError {
    data class OfflineUnavailable(val trackTitle: String) : PlayerError
    data class PlaybackFailed(val reason: String) : PlayerError
}

/**
 * Lifecycle-safe full-length MediaPlayer controller with audio focus handling,
 * queue navigation, shuffle/repeat, and smooth position updates.
 */
class KovaraAudioPlayer(
    private val context: Context,
    private val downloadEngine: DownloadEngine,
    private val onTrackCompletedAdFree: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var positionTickerJob: Job? = null
    private var loadJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentQuality: AudioQuality = AudioQuality.HIGH
    private var offlineModeEnabled: Boolean = false
    private var playGeneration: Long = 0L

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mediaPlayer?.setVolume(0.35f, 0.35f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
            }
        }
    }

    fun syncPlaybackConfig(quality: AudioQuality, offlineMode: Boolean) {
        currentQuality = quality
        offlineModeEnabled = offlineMode
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val normalizedQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val idx = normalizedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _state.update {
            it.copy(
                queue = normalizedQueue,
                currentIndex = idx,
                currentTrack = track,
                isLoading = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = track.durationMs,
                error = null
            )
        }
        prepareAndStart(track)
    }

    fun togglePlayPause() {
        val current = _state.value
        val player = mediaPlayer
        if (current.currentTrack == null) return
        if (current.isLoading) return

        if (player == null) {
            prepareAndStart(current.currentTrack)
            return
        }

        if (current.isPlaying) {
            pause()
        } else {
            if (requestAudioFocus()) {
                runCatching {
                    player.start()
                    _state.update { it.copy(isPlaying = true, error = null) }
                    startTicker()
                }.onFailure {
                    prepareAndStart(current.currentTrack)
                }
            }
        }
    }

    fun pause() {
        positionTickerJob?.cancel()
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
        _state.update { it.copy(isPlaying = false) }
    }

    fun seekTo(targetMs: Long) {
        val duration = _state.value.durationMs.coerceAtLeast(1L)
        val clamped = targetMs.coerceIn(0L, duration)
        _state.update { it.copy(positionMs = clamped) }
        runCatching {
            mediaPlayer?.seekTo(clamped.toInt())
        }
    }

    fun skipNext(fromCompletion: Boolean = false) {
        val current = _state.value
        val queue = current.queue
        if (queue.isEmpty()) return

        if (fromCompletion && current.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            runCatching {
                mediaPlayer?.start()
                _state.update { it.copy(isPlaying = true) }
                startTicker()
            }
            return
        }

        val nextIdx = when {
            current.shuffleEnabled && queue.size > 1 -> {
                val candidates = queue.indices.filter { it != current.currentIndex }
                candidates.random()
            }
            current.currentIndex + 1 < queue.size -> current.currentIndex + 1
            current.repeatMode == RepeatMode.ALL -> 0
            else -> {
                if (fromCompletion) {
                    pause()
                    seekTo(0L)
                    return
                }
                0
            }
        }

        val nextTrack = queue[nextIdx]
        _state.update {
            it.copy(
                currentIndex = nextIdx,
                currentTrack = nextTrack,
                isLoading = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = nextTrack.durationMs,
                error = null
            )
        }
        prepareAndStart(nextTrack)
    }

    fun skipPrevious() {
        val current = _state.value
        if (current.positionMs > 4_000L) {
            seekTo(0L)
            return
        }
        val queue = current.queue
        if (queue.isEmpty()) return

        val prevIdx = if (current.currentIndex > 0) {
            current.currentIndex - 1
        } else {
            queue.lastIndex
        }
        val prevTrack = queue[prevIdx]
        _state.update {
            it.copy(
                currentIndex = prevIdx,
                currentTrack = prevTrack,
                isLoading = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = prevTrack.durationMs,
                error = null
            )
        }
        prepareAndStart(prevTrack)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun prepareAndStart(track: Track) {
        loadJob?.cancel()
        positionTickerJob?.cancel()
        val generation = ++playGeneration

        releasePlayerInstance()

        loadJob = scope.launch {
            val fileResult = downloadEngine.resolvePlayableFile(
                track = track,
                quality = currentQuality,
                offlineModeEnabled = offlineModeEnabled
            )
            if (generation != playGeneration) return@launch

            fileResult.fold(
                onSuccess = { file ->
                    startMediaPlayerFromFile(track, file, generation)
                },
                onFailure = { throwable ->
                    val err = if (throwable is OfflineNotDownloadedException) {
                        PlayerError.OfflineUnavailable(throwable.trackTitle)
                    } else {
                        PlayerError.PlaybackFailed(throwable.message ?: "Playback error")
                    }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            error = err
                        )
                    }
                }
            )
        }
    }

    private suspend fun startMediaPlayerFromFile(
        track: Track,
        file: File,
        generation: Long
    ) {
        val prepared = withContext(Dispatchers.IO) {
            runCatching {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                mp.setDataSource(file.absolutePath)
                mp.prepare()
                mp
            }
        }

        if (generation != playGeneration) {
            prepared.getOrNull()?.let { runCatching { it.release() } }
            return
        }

        prepared.fold(
            onSuccess = { mp ->
                mediaPlayer = mp
                mp.setOnCompletionListener {
                    onTrackCompletedAdFree()
                    skipNext(fromCompletion = true)
                }
                mp.setOnErrorListener { _, what, extra ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            error = PlayerError.PlaybackFailed("Audio error ($what/$extra)")
                        )
                    }
                    true
                }

                val realDuration = runCatching { mp.duration.toLong() }
                    .getOrDefault(track.durationMs)
                    .coerceAtLeast(1_000L)

                if (requestAudioFocus()) {
                    runCatching { mp.start() }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = true,
                            durationMs = realDuration,
                            positionMs = 0L,
                            error = null
                        )
                    }
                    startTicker()
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isPlaying = false,
                            durationMs = realDuration,
                            positionMs = 0L
                        )
                    }
                }
            },
            onFailure = { throwable ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        isPlaying = false,
                        error = PlayerError.PlaybackFailed(throwable.message ?: "Unable to decode audio")
                    )
                }
            }
        )
    }

    private fun startTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                    val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(_state.value.positionMs)
                    val dur = runCatching { mp.duration.toLong() }.getOrDefault(_state.value.durationMs)
                    _state.update {
                        it.copy(
                            isPlaying = playing,
                            positionMs = pos.coerceAtLeast(0L),
                            durationMs = dur.coerceAtLeast(it.durationMs)
                        )
                    }
                    if (!playing) break
                }
                delay(200L)
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
                .also { focusRequest = it }
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
    }

    private fun releasePlayerInstance() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.reset() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    fun release() {
        loadJob?.cancel()
        positionTickerJob?.cancel()
        releasePlayerInstance()
        abandonAudioFocus()
        scope.cancel()
    }
}
