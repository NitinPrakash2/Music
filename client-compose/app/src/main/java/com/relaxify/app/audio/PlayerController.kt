package com.relaxify.app.audio

import android.app.DownloadManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.relaxify.app.data.LyricLine
import com.relaxify.app.data.RelaxifyApi
import com.relaxify.app.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class RepeatMode { OFF, ALL, ONE }

data class PlayerUiState(
    val activeTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffle: Boolean = false,
    val volume: Float = 1f,
    val error: String? = null,
    val lyrics: List<LyricLine> = emptyList(),
    val lyricsLoading: Boolean = false,
    val sleepRemainingSec: Int = 0,
    val sleepEndOfTrack: Boolean = false
)

class PlayerController(
    private val context: Context,
    private val api: RelaxifyApi
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var sleepTargetMs: Long? = null
    private var sleepFinishAfterTrack = false
    private var sleepJob: Job? = null
    private var playJob: Job? = null
    private var consecutiveErrors = 0

    init {
        PlaybackService.onNextRequested = { playNext(manual = true) }
        PlaybackService.onPrevRequested = { playPrev() }

        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, token).buildAsync()
        controllerFuture?.addListener({
            runCatching {
                val ctrl = controllerFuture?.get() ?: return@runCatching
                mediaController = ctrl
                ctrl.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.value = _state.value.copy(isPlaying = isPlaying)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val buffering = playbackState == Player.STATE_BUFFERING
                        _state.value = _state.value.copy(
                            isBuffering = buffering,
                            durationMs = ctrl.duration.coerceAtLeast(0L)
                        )
                        if (playbackState == Player.STATE_READY) {
                            consecutiveErrors = 0
                        } else if (playbackState == Player.STATE_ENDED) {
                            onTrackEnded()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val cur = _state.value.activeTrack
                        if (cur == null) return
                        NewPipeAudioExtractor.invalidate(cur.videoId)
                        when (consecutiveErrors) {
                            0 -> {
                                consecutiveErrors = 1
                                // Retry with alternate client resolver (NewPipe / iOS)
                                playInternal(cur, forceRefresh = true, useProxyFallback = false, preferAlternate = true)
                            }
                            1 -> {
                                consecutiveErrors = 2
                                // Retry via Render server /api/stream proxy
                                playInternal(cur, forceRefresh = true, useProxyFallback = true, preferAlternate = false)
                            }
                            2 -> {
                                consecutiveErrors = 3
                                playNext(manual = false)
                            }
                            else -> {
                                _state.value = _state.value.copy(
                                    isBuffering = false,
                                    isPlaying = false,
                                    error = "Unable to play this track"
                                )
                            }
                        }
                    }
                })
            }
        }, { it.run() })

        // Position ticker
        scope.launch {
            while (true) {
                mediaController?.let { ctrl ->
                    if (ctrl.isPlaying || ctrl.playbackState == Player.STATE_BUFFERING) {
                        _state.value = _state.value.copy(
                            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                            durationMs = ctrl.duration.coerceAtLeast(0L)
                        )
                    }
                }
                delay(120L)
            }
        }
    }

    fun playTrack(track: Track, newQueue: List<Track>? = null) {
        val updatedQueue = when {
            newQueue != null && newQueue.isNotEmpty() -> newQueue
            _state.value.queue.any { it.videoId == track.videoId } -> _state.value.queue
            else -> listOf(track) + _state.value.queue.filter { it.videoId != track.videoId }
        }
        consecutiveErrors = 0
        _state.value = _state.value.copy(
            activeTrack = track,
            queue = updatedQueue,
            isBuffering = true,
            error = null,
            positionMs = 0L,
            durationMs = 0L,
            lyrics = emptyList(),
            lyricsLoading = true
        )
        playInternal(track, forceRefresh = false, useProxyFallback = false)
        fetchRelatedAndLyrics(track)
    }

    private fun playInternal(
        track: Track,
        forceRefresh: Boolean,
        useProxyFallback: Boolean,
        preferAlternate: Boolean = false
    ) {
        playJob?.cancel()
        playJob = scope.launch {
            val streamUrl = if (useProxyFallback) {
                api.streamFallbackUrl(track.videoId)
            } else {
                NewPipeAudioExtractor.resolveAudioUrl(track.videoId, forceRefresh, preferAlternate)
                    .getOrElse { api.streamFallbackUrl(track.videoId) }
            }

            val ctrl = mediaController ?: return@launch
            val meta = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.channel)
                .setArtworkUri(track.thumbnail.toUri())
                .build()
            val item = MediaItem.Builder()
                .setMediaId(track.videoId)
                .setUri(streamUrl)
                .setMediaMetadata(meta)
                .build()
            ctrl.setMediaItem(item)
            ctrl.prepare()
            ctrl.play()
        }
    }

    private fun fetchRelatedAndLyrics(track: Track) {
        scope.launch {
            val lines = api.fetchLyrics(track.videoId, track.title, track.channel, track.duration)
            if (_state.value.activeTrack?.videoId == track.videoId) {
                _state.value = _state.value.copy(lyrics = lines, lyricsLoading = false)
            }
        }
        scope.launch {
            val curQ = _state.value.queue
            val curIdx = curQ.indexOfFirst { it.videoId == track.videoId }
            val remaining = if (curIdx >= 0) curQ.size - 1 - curIdx else 0
            // Prewarm immediate next track if already in queue
            if (curIdx >= 0) {
                curQ.getOrNull(curIdx + 1)?.let { next ->
                    launch { NewPipeAudioExtractor.resolveAudioUrl(next.videoId) }
                }
            }
            // Fetch YouTube Music-style Up Next radio when playing a single/search track or nearing end of queue
            if (remaining < 3) {
                val related = api.fetchRelated(track.videoId, track.title, track.channel)
                if (related.isNotEmpty() && _state.value.activeTrack?.videoId == track.videoId) {
                    val latestQ = _state.value.queue
                    val existingIds = latestQ.map { it.videoId }.toSet()
                    val merged = latestQ + related.filter { it.videoId !in existingIds }
                    _state.value = _state.value.copy(queue = merged)
                    val idx = merged.indexOfFirst { it.videoId == track.videoId }
                    merged.getOrNull(idx + 1)?.let { next ->
                        launch { NewPipeAudioExtractor.resolveAudioUrl(next.videoId) }
                    }
                }
            }
        }
    }

    fun setQueue(tracks: List<Track>) {
        _state.value = _state.value.copy(queue = tracks)
    }

    fun togglePlay() {
        val ctrl = mediaController ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun setVolume(v: Float) {
        val clamped = v.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _state.value = _state.value.copy(volume = clamped)
    }

    fun seekTo(ms: Long) {
        mediaController?.seekTo(ms.coerceAtLeast(0L))
        _state.value = _state.value.copy(positionMs = ms.coerceAtLeast(0L))
    }

    fun playNext(manual: Boolean = true) {
        val q = _state.value.queue
        val cur = _state.value.activeTrack
        if (q.isEmpty()) return
        if (!manual && _state.value.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            mediaController?.play()
            return
        }
        val idx = q.indexOfFirst { it.videoId == cur?.videoId }
        val next = if (_state.value.shuffle && q.size > 1) {
            val candidates = q.filter { it.videoId != cur?.videoId }
            candidates.random()
        } else {
            q[(idx + 1).coerceAtLeast(0) % q.size]
        }
        playTrack(next, q)
    }

    fun playPrev() {
        val ctrl = mediaController
        if (ctrl != null && ctrl.currentPosition > 3000L) {
            seekTo(0L)
            return
        }
        val q = _state.value.queue
        val cur = _state.value.activeTrack
        if (q.isEmpty()) return
        val idx = q.indexOfFirst { it.videoId == cur?.videoId }
        val prevIdx = if (idx <= 0) q.lastIndex else idx - 1
        playTrack(q[prevIdx], q)
    }

    private fun onTrackEnded() {
        if (sleepFinishAfterTrack) {
            sleepFinishAfterTrack = false
            _state.value = _state.value.copy(sleepEndOfTrack = false, sleepRemainingSec = 0)
            mediaController?.pause()
            return
        }
        if (_state.value.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            mediaController?.play()
            return
        }
        playNext(manual = false)
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(shuffle = !_state.value.shuffle)
    }

    fun startSleepTimer(minutes: Int, finishCurrentTrack: Boolean) {
        sleepJob?.cancel()
        sleepFinishAfterTrack = finishCurrentTrack
        sleepTargetMs = System.currentTimeMillis() + minutes * 60_000L
        _state.value = _state.value.copy(
            sleepRemainingSec = minutes * 60,
            sleepEndOfTrack = false
        )
        sleepJob = scope.launch {
            while (true) {
                val target = sleepTargetMs ?: break
                val remSec = ((target - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                if (remSec <= 0) {
                    sleepTargetMs = null
                    if (sleepFinishAfterTrack && mediaController?.isPlaying == true) {
                        _state.value = _state.value.copy(sleepRemainingSec = 0, sleepEndOfTrack = true)
                    } else {
                        _state.value = _state.value.copy(sleepRemainingSec = 0, sleepEndOfTrack = false)
                        mediaController?.pause()
                    }
                    break
                }
                _state.value = _state.value.copy(sleepRemainingSec = remSec)
                delay(1000L)
            }
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepTargetMs = null
        sleepFinishAfterTrack = false
        _state.value = _state.value.copy(sleepRemainingSec = 0, sleepEndOfTrack = false)
    }

    fun downloadTrack(track: Track) {
        scope.launch {
            val url = NewPipeAudioExtractor.resolveAudioUrl(track.videoId)
                .getOrElse { api.streamFallbackUrl(track.videoId) }
            val safeName = track.title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").take(60)
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(track.title)
                .setDescription("Downloading audio via Relaxify")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "$safeName.m4a")
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            dm?.enqueue(req)
        }
    }

    fun release() {
        PlaybackService.onNextRequested = null
        PlaybackService.onPrevRequested = null
        sleepJob?.cancel()
        playJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }
}
