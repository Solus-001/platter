package dev.platter.vinyl.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.platter.vinyl.model.EqState
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.RepeatMode
import dev.platter.vinyl.model.RpmSpeed
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.TurntableSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * High-level turntable playback engine connecting to [PlatterPlaybackService] via Media3
 * [MediaController], integrating:
 * - Queue, shuffle (preserving original unshuffled order), and repeat modes (`OFF` / `ALL` / `ONE`)
 * - Analog `33⅓` / `45` RPM and `-8%..+8%` fine pitch control via [PlaybackParameters]
 * - Tactile platter scratch-scrub delta and smooth timeline scrubbing
 * - Smooth volume crossfade fade-out/fade-in when `crossfadeSeconds > 0`
 * - Sleep timer countdown with gentle 5-second fade-out before pausing
 * - Procedural [VinylCrackleEngine] strictly gated by `isPlaying && vinylCrackleEnabled`
 * - Safe hardware [AudioLabDsp] attached to ExoPlayer's `audioSessionId`
 */
class TurntablePlayerController(
    context: Context,
    private val onTrackChanged: (Track) -> Unit,
    private val onTrackStartedPlaying: (Track) -> Unit,
    private val onListenTick: (track: Track, deltaMs: Long, isNewStart: Boolean) -> Unit = { _, _, _ -> }
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val crackleEngine = VinylCrackleEngine()
    private val audioLabDsp = AudioLabDsp()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingCommand: (() -> Unit)? = null

    private var currentSettings = TurntableSettings()
    @Volatile
    private var unshuffledQueue: List<Track> = emptyList()
    private var isScratching = false
    private var wasPlayingBeforeScratch = false
    private var lastRecordedPlayTrackId: Long? = null
    private var crossfadeOutActive = false

    // Real elapsed listening tracker (flushed every 15s + on pause/track change/stop).
    private var listenAnchorTrack: Track? = null
    private var listenLastRealtimeMs: Long = 0L
    private var listenAccumulatedMs: Long = 0L
    private var listenNeedsNewEvent: Boolean = true

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var fadeInJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    /**
     * Decoupled high-frequency playhead flow (ticks every 250ms while playing) so non-scrubber
     * screens (`Crates`, `Stats`, `Audio Lab`, `Studio`, `PlatterTheme`) never recompose on ticks.
     */
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val pos = mediaController?.currentPosition?.coerceAtLeast(0L)
                ?: _playbackPositionMs.value
            _playbackPositionMs.value = pos
            _playbackState.update { it.copy(isPlaying = isPlaying, positionMs = pos) }
            syncCrackleEngine()
            if (isPlaying) {
                val current = _playbackState.value.currentTrack
                if (current != null) {
                    beginListenTracking(current)
                    if (lastRecordedPlayTrackId != current.id) {
                        lastRecordedPlayTrackId = current.id
                        onTrackStartedPlaying(current)
                    }
                }
                startPositionTicker()
            } else {
                flushListenTracking(force = true)
                listenLastRealtimeMs = 0L
                stopPositionTicker()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = mediaController ?: return
            // Flush elapsed listening time for the previous track before switching anchors.
            flushListenTracking(force = true)
            listenAnchorTrack = null
            listenNeedsNewEvent = true
            listenLastRealtimeMs = 0L

            val idx = ctrl.currentMediaItemIndex
            val queue = _playbackState.value.queue
            val track = queue.getOrNull(idx)
            val duration = ctrl.duration.takeIf { it > 0L } ?: track?.durationMs ?: 0L
            val pos = ctrl.currentPosition.coerceAtLeast(0L)

            _playbackPositionMs.value = pos
            _playbackState.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = if (track != null) idx else -1,
                    positionMs = pos,
                    durationMs = duration,
                    lyrics = if (track?.id == it.currentTrack?.id) it.lyrics else emptyList(),
                    lyricsSource = if (track?.id == it.currentTrack?.id) it.lyricsSource else "",
                    isFetchingLyrics = false
                )
            }

            if (track != null) {
                lastRecordedPlayTrackId = null
                onTrackChanged(track)
                if (ctrl.isPlaying) {
                    beginListenTracking(track)
                    lastRecordedPlayTrackId = track.id
                    onTrackStartedPlaying(track)
                }
            }

            if (crossfadeOutActive && currentSettings.crossfadeSeconds > 0 && ctrl.isPlaying) {
                crossfadeOutActive = false
                fadeVolumeIn(durationMs = 700L)
            } else if (crossfadeOutActive) {
                crossfadeOutActive = false
                ctrl.volume = 1f
            }
        }

        override fun onPlaybackStateChanged(playbackStateInt: Int) {
            val ctrl = mediaController ?: return
            if (playbackStateInt == Player.STATE_READY && ctrl.duration > 0L) {
                _playbackState.update { it.copy(durationMs = ctrl.duration) }
            }
            if (playbackStateInt == Player.STATE_ENDED) {
                flushListenTracking(force = true)
                listenLastRealtimeMs = 0L
                ctrl.volume = 1f
                crossfadeOutActive = false
                stopPositionTicker()
                syncCrackleEngine()
            }
        }
    }

    init {
        connectController()
        scope.launch {
            PlatterPlaybackService.activeAudioSessionId.collectLatest { sessionId ->
                audioLabDsp.attachToSession(sessionId)
            }
        }
    }

    private fun connectController() {
        val token = SessionToken(
            appContext,
            ComponentName(appContext, PlatterPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    applySpeedAndPitch()
                    applyRepeatMode(_playbackState.value.repeatMode)
                    pendingCommand?.invoke()
                    pendingCommand = null
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    fun updateSettings(settings: TurntableSettings) {
        currentSettings = settings
        syncCrackleEngine()
    }

    fun applyEqState(eqState: EqState) {
        audioLabDsp.apply(eqState)
    }

    fun updateCurrentTrackMetadata(track: Track) {
        _playbackState.update { state ->
            val updatedQueue = state.queue.map { if (it.id == track.id) track else it }
            val updatedCurrent = if (state.currentTrack?.id == track.id) track else state.currentTrack
            state.copy(currentTrack = updatedCurrent, queue = updatedQueue)
        }
        unshuffledQueue = unshuffledQueue.map { if (it.id == track.id) track else it }
    }

    fun replaceQueueItemMediaUri(track: Track) {
        scope.launch {
            val state = _playbackState.value
            val idx = state.queue.indexOfFirst { it.id == track.id }
            if (idx >= 0) {
                updateCurrentTrackMetadata(track)
                mediaController?.let { ctrl ->
                    if (idx in 0 until ctrl.mediaItemCount && idx != ctrl.currentMediaItemIndex) {
                        ctrl.replaceMediaItem(idx, toMediaItem(track))
                    }
                }
            }
        }
    }

    fun refreshTrackFavoritesAndArt(trackMap: Map<Long, Track>) {
        _playbackState.update { state ->
            val updatedQueue = state.queue.map { trackMap[it.id] ?: it }
            val updatedCurrent = state.currentTrack?.let { trackMap[it.id] ?: it }
            state.copy(currentTrack = updatedCurrent, queue = updatedQueue)
        }
        unshuffledQueue = unshuffledQueue.map { trackMap[it.id] ?: it }
    }

    fun setLyrics(
        lyrics: List<dev.platter.vinyl.model.LyricLine>,
        forTrackId: Long,
        source: String = ""
    ) {
        _playbackState.update { state ->
            if (state.currentTrack?.id == forTrackId) {
                state.copy(lyrics = lyrics, lyricsSource = source, isFetchingLyrics = false)
            } else state
        }
    }

    fun setLyricsFetching(isFetching: Boolean, forTrackId: Long) {
        _playbackState.update { state ->
            if (state.currentTrack?.id == forTrackId) {
                state.copy(isFetchingLyrics = isFetching)
            } else state
        }
    }

    fun setArtworkSeedColor(colorArgb: Int?, forTrackId: Long? = null) {
        _playbackState.update { state ->
            if (forTrackId == null || state.currentTrack?.id == forTrackId) {
                state.copy(activeArtworkSeedColorArgb = colorArgb)
            } else state
        }
    }

    fun seedInitialPreviewState(track: Track, queue: List<Track>, seedColorArgb: Int?) {
        if (_playbackState.value.currentTrack != null) return
        unshuffledQueue = queue
        _playbackState.update {
            it.copy(
                currentTrack = track,
                queue = queue,
                currentIndex = queue.indexOfFirst { item -> item.id == track.id }.coerceAtLeast(0),
                durationMs = track.durationMs,
                activeArtworkSeedColorArgb = seedColorArgb
            )
        }
        onTrackChanged(track)
    }

    fun playQueue(queue: List<Track>, startIndex: Int) {
        if (queue.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, queue.lastIndex)
        unshuffledQueue = queue

        val activeQueue = if (_playbackState.value.shuffleEnabled && queue.size > 1) {
            val anchor = queue[safeIndex]
            val rest = queue.filterIndexed { i, _ -> i != safeIndex }.shuffled()
            listOf(anchor) + rest
        } else {
            queue
        }
        val activeStartIndex = if (_playbackState.value.shuffleEnabled) 0 else safeIndex
        startQueueInternal(activeQueue, activeStartIndex, _playbackState.value.shuffleEnabled)
    }

    fun playQueueOrdered(queue: List<Track>, startIndex: Int) {
        if (queue.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, queue.lastIndex)
        unshuffledQueue = queue
        startQueueInternal(queue, safeIndex, shuffleEnabled = false)
    }

    fun playQueueShuffled(
        queue: List<Track>,
        alreadyShuffled: Boolean = false,
        originalQueue: List<Track> = queue
    ) {
        if (queue.isEmpty()) return
        unshuffledQueue = originalQueue
        val active = if (!alreadyShuffled && queue.size > 1) queue.shuffled() else queue
        startQueueInternal(active, activeStartIndex = 0, shuffleEnabled = true)
    }

    private fun startQueueInternal(
        activeQueue: List<Track>,
        activeStartIndex: Int,
        shuffleEnabled: Boolean
    ) {
        val startTrack = activeQueue[activeStartIndex]

        flushListenTracking(force = true)
        listenAnchorTrack = null
        listenNeedsNewEvent = true
        listenLastRealtimeMs = 0L

        _playbackPositionMs.value = 0L
        _playbackState.update {
            it.copy(
                currentTrack = startTrack,
                queue = activeQueue,
                currentIndex = activeStartIndex,
                positionMs = 0L,
                durationMs = startTrack.durationMs,
                shuffleEnabled = shuffleEnabled
            )
        }
        onTrackChanged(startTrack)

        withController { ctrl ->
            ctrl.volume = 1f
            crossfadeOutActive = false
            ctrl.setMediaItems(activeQueue.map(::toMediaItem), activeStartIndex, 0L)
            ctrl.prepare()
            applySpeedAndPitch()
            ctrl.play()
        }
    }

    fun togglePlayPause() {
        val currentState = _playbackState.value
        val currentTrack = currentState.currentTrack ?: return

        withController { ctrl ->
            if (ctrl.mediaItemCount == 0 && currentState.queue.isNotEmpty()) {
                val startIdx = currentState.currentIndex.coerceIn(0, currentState.queue.lastIndex)
                ctrl.setMediaItems(
                    currentState.queue.map(::toMediaItem),
                    startIdx,
                    currentState.positionMs
                )
                ctrl.prepare()
                applySpeedAndPitch()
                ctrl.play()
                return@withController
            }

            if (ctrl.isPlaying) {
                ctrl.pause()
            } else {
                if (ctrl.playbackState == Player.STATE_ENDED) {
                    ctrl.seekTo(0L)
                }
                ctrl.volume = 1f
                applySpeedAndPitch()
                ctrl.play()
                if (lastRecordedPlayTrackId != currentTrack.id) {
                    lastRecordedPlayTrackId = currentTrack.id
                    onTrackStartedPlaying(currentTrack)
                }
            }
        }
    }

    fun playNext() {
        withController { ctrl ->
            ctrl.volume = 1f
            crossfadeOutActive = false
            if (ctrl.hasNextMediaItem()) {
                ctrl.seekToNextMediaItem()
                ctrl.play()
            } else if (_playbackState.value.queue.isNotEmpty()) {
                ctrl.seekToDefaultPosition(0)
                ctrl.play()
            }
        }
    }

    fun playPrevious() {
        withController { ctrl ->
            ctrl.volume = 1f
            crossfadeOutActive = false
            if (ctrl.currentPosition > 3_500L) {
                ctrl.seekTo(0L)
                _playbackPositionMs.value = 0L
                _playbackState.update { it.copy(positionMs = 0L) }
            } else if (ctrl.hasPreviousMediaItem()) {
                ctrl.seekToPreviousMediaItem()
                ctrl.play()
            } else {
                ctrl.seekTo(0L)
                _playbackPositionMs.value = 0L
                _playbackState.update { it.copy(positionMs = 0L) }
            }
        }
    }

    fun scrubPreview(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _playbackState.value.durationMs.coerceAtLeast(0L))
        _playbackPositionMs.value = clamped
    }

    fun seekTo(positionMs: Long) {
        val duration = _playbackState.value.durationMs.coerceAtLeast(0L)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        _playbackPositionMs.value = clamped
        _playbackState.update { it.copy(positionMs = clamped) }
        withController { ctrl ->
            ctrl.volume = 1f
            crossfadeOutActive = false
            ctrl.seekTo(clamped)
        }
    }

    fun onScratchStart() {
        isScratching = true
        wasPlayingBeforeScratch = _playbackState.value.isPlaying
        flushListenTracking(force = true)
        listenLastRealtimeMs = 0L
        withController { ctrl ->
            if (ctrl.isPlaying) {
                ctrl.pause()
            }
        }
        syncCrackleEngine()
    }

    fun onScratchDelta(deltaMs: Long) {
        val state = _playbackState.value
        val maxMs = state.durationMs.coerceAtLeast(0L)
        val nextPos = (_playbackPositionMs.value + deltaMs).coerceIn(0L, maxMs)
        _playbackPositionMs.value = nextPos
        mediaController?.seekTo(nextPos)
    }

    fun onScratchEnd(resumePlayback: Boolean) {
        val targetPos = _playbackPositionMs.value
        isScratching = false
        _playbackState.update { it.copy(positionMs = targetPos) }
        withController { ctrl ->
            ctrl.seekTo(targetPos)
            if (resumePlayback && wasPlayingBeforeScratch) {
                ctrl.play()
            }
        }
        wasPlayingBeforeScratch = false
        syncCrackleEngine()
    }

    fun toggleShuffle() {
        val enable = !_playbackState.value.shuffleEnabled
        val state = _playbackState.value
        val currentTrack = state.currentTrack
        if (state.queue.size <= 1 || currentTrack == null) {
            _playbackState.update { it.copy(shuffleEnabled = enable) }
            return
        }

        val newQueue = if (enable) {
            if (unshuffledQueue.isEmpty()) unshuffledQueue = state.queue
            val rest = state.queue.filter { it.id != currentTrack.id }.shuffled()
            listOf(currentTrack) + rest
        } else {
            val base = unshuffledQueue.takeIf { it.isNotEmpty() } ?: state.queue
            base
        }
        val newIndex = newQueue.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0)
        val position = mediaController?.currentPosition ?: state.positionMs

        _playbackState.update {
            it.copy(
                shuffleEnabled = enable,
                queue = newQueue,
                currentIndex = newIndex
            )
        }

        withController { ctrl ->
            // Rebuild Media3 queue preserving uninterrupted playback of the current track.
            val currentIdx = ctrl.currentMediaItemIndex
            if (currentIdx >= 0) {
                if (currentIdx + 1 < ctrl.mediaItemCount) {
                    ctrl.removeMediaItems(currentIdx + 1, ctrl.mediaItemCount)
                }
                if (currentIdx > 0) {
                    ctrl.removeMediaItems(0, currentIdx)
                }
                val beforeItems = newQueue.subList(0, newIndex).map(::toMediaItem)
                val afterItems = newQueue.subList(newIndex + 1, newQueue.size).map(::toMediaItem)
                if (beforeItems.isNotEmpty()) ctrl.addMediaItems(0, beforeItems)
                if (afterItems.isNotEmpty()) ctrl.addMediaItems(newIndex + 1, afterItems)
            } else {
                val keepPlaying = ctrl.isPlaying
                ctrl.setMediaItems(newQueue.map(::toMediaItem), newIndex, position)
                ctrl.prepare()
                if (keepPlaying) ctrl.play()
            }
        }
    }

    fun cycleRepeatMode() {
        val next = when (_playbackState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _playbackState.update { it.copy(repeatMode = next) }
        applyRepeatMode(next)
    }

    fun setRpmSpeed(rpmSpeed: RpmSpeed) {
        _playbackState.update { it.copy(rpmSpeed = rpmSpeed) }
        applySpeedAndPitch()
    }

    fun setPitchPercent(pitchPercent: Float) {
        val clamped = pitchPercent.coerceIn(-8f, 8f)
        _playbackState.update { it.copy(pitchPercent = clamped) }
        applySpeedAndPitch()
    }

    fun resetPitch() {
        setPitchPercent(0f)
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        mediaController?.volume = 1f

        if (minutes == null || minutes <= 0) {
            _playbackState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }

        val endAtMs = System.currentTimeMillis() + minutes * 60_000L
        _playbackState.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L) }

        sleepTimerJob = scope.launch {
            while (isActive) {
                val remaining = (endAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _playbackState.update { it.copy(sleepTimerRemainingMs = remaining) }

                if (remaining in 1L..5_000L) {
                    val vol = (remaining / 5_000f).coerceIn(0f, 1f)
                    mediaController?.volume = vol
                }
                if (remaining == 0L) {
                    mediaController?.pause()
                    mediaController?.volume = 1f
                    _playbackState.update { it.copy(sleepTimerRemainingMs = null) }
                    break
                }
                delay(if (remaining <= 6_000L) 200L else 1_000L)
            }
        }
    }

    fun addToQueue(track: Track) {
        val currentQueue = _playbackState.value.queue
        if (currentQueue.isEmpty()) {
            playQueue(listOf(track), 0)
            return
        }
        val updated = currentQueue + track
        unshuffledQueue = unshuffledQueue + track
        _playbackState.update { it.copy(queue = updated) }
        withController { ctrl ->
            ctrl.addMediaItem(toMediaItem(track))
        }
    }

    fun playTrackNext(track: Track) {
        val state = _playbackState.value
        if (state.queue.isEmpty() || state.currentIndex < 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIdx = (state.currentIndex + 1).coerceAtMost(state.queue.size)
        val updated = state.queue.toMutableList().apply { add(insertIdx, track) }
        unshuffledQueue = unshuffledQueue.toMutableList().apply {
            add(insertIdx.coerceAtMost(size), track)
        }
        _playbackState.update { it.copy(queue = updated) }
        withController { ctrl ->
            ctrl.addMediaItem(insertIdx, toMediaItem(track))
        }
    }

    fun removeFromQueue(index: Int) {
        val state = _playbackState.value
        if (index !in state.queue.indices) return
        val updated = state.queue.toMutableList().apply { removeAt(index) }
        val newCurrentIdx = when {
            updated.isEmpty() -> -1
            index < state.currentIndex -> state.currentIndex - 1
            index == state.currentIndex -> state.currentIndex.coerceAtMost(updated.lastIndex)
            else -> state.currentIndex
        }
        val newTrack = updated.getOrNull(newCurrentIdx)
        _playbackState.update {
            it.copy(
                queue = updated,
                currentIndex = newCurrentIdx,
                currentTrack = newTrack,
                durationMs = newTrack?.durationMs ?: 0L
            )
        }
        withController { ctrl ->
            if (index in 0 until ctrl.mediaItemCount) {
                ctrl.removeMediaItem(index)
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val state = _playbackState.value
        if (fromIndex !in state.queue.indices || toIndex !in state.queue.indices || fromIndex == toIndex) {
            return
        }
        val updated = state.queue.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        val newCurrentIdx = state.currentTrack?.let { current ->
            updated.indexOfFirst { it.id == current.id }
        } ?: state.currentIndex

        _playbackState.update { it.copy(queue = updated, currentIndex = newCurrentIdx) }
        withController { ctrl ->
            if (fromIndex in 0 until ctrl.mediaItemCount && toIndex in 0 until ctrl.mediaItemCount) {
                ctrl.moveMediaItem(fromIndex, toIndex)
            }
        }
    }

    fun clearQueue() {
        flushListenTracking(force = true)
        listenAnchorTrack = null
        listenNeedsNewEvent = true
        listenLastRealtimeMs = 0L
        unshuffledQueue = emptyList()
        _playbackPositionMs.value = 0L
        _playbackState.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                lyrics = emptyList(),
                lyricsSource = "",
                isFetchingLyrics = false
            )
        }
        stopPositionTicker()
        syncCrackleEngine()
        withController { ctrl ->
            ctrl.stop()
            ctrl.clearMediaItems()
            ctrl.volume = 1f
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val queue = _playbackState.value.queue
        if (index !in queue.indices) return
        val track = queue[index]
        flushListenTracking(force = true)
        listenAnchorTrack = null
        listenNeedsNewEvent = true
        listenLastRealtimeMs = 0L
        _playbackPositionMs.value = 0L
        _playbackState.update {
            it.copy(
                currentTrack = track,
                currentIndex = index,
                positionMs = 0L,
                durationMs = track.durationMs
            )
        }
        onTrackChanged(track)
        withController { ctrl ->
            ctrl.volume = 1f
            crossfadeOutActive = false
            ctrl.seekToDefaultPosition(index)
            ctrl.prepare()
            ctrl.play()
        }
    }

    fun release() {
        flushListenTracking(force = true)
        stopPositionTicker()
        sleepTimerJob?.cancel()
        fadeInJob?.cancel()
        crackleEngine.release()
        audioLabDsp.release()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        scope.cancel()
    }

    private fun applySpeedAndPitch() {
        val speed = _playbackState.value.effectivePlaybackSpeed
        mediaController?.playbackParameters = PlaybackParameters(speed, speed)
    }

    private fun applyRepeatMode(mode: RepeatMode) {
        mediaController?.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    private fun syncCrackleEngine() {
        val shouldPlayCrackle = _playbackState.value.isPlaying && !isScratching
        crackleEngine.updateState(
            isPlaying = shouldPlayCrackle,
            crackleEnabled = currentSettings.vinylCrackleEnabled,
            level = currentSettings.vinylCrackleLevel
        )
    }

    private fun beginListenTracking(track: Track) {
        if (listenAnchorTrack?.id != track.id) {
            flushListenTracking(force = true)
            listenAnchorTrack = track
            listenNeedsNewEvent = true
        }
        listenLastRealtimeMs = SystemClock.elapsedRealtime()
    }

    private fun flushListenTracking(force: Boolean) {
        val anchor = listenAnchorTrack ?: return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (listenLastRealtimeMs > 0L) {
            val delta = (nowElapsed - listenLastRealtimeMs).coerceIn(0L, 60_000L)
            listenAccumulatedMs += delta
            listenLastRealtimeMs = nowElapsed
        }

        val thresholdMs = 15_000L
        if (listenAccumulatedMs <= 0L) return
        if (!force && listenAccumulatedMs < thresholdMs) return

        val flushDelta = listenAccumulatedMs
        val isNewStart = listenNeedsNewEvent
        listenAccumulatedMs = 0L
        listenNeedsNewEvent = false
        onListenTick(anchor, flushDelta, isNewStart)
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null && !isScratching) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _playbackState.value.durationMs
                    _playbackPositionMs.value = pos
                    if (dur != _playbackState.value.durationMs) {
                        _playbackState.update { it.copy(durationMs = dur) }
                    }
                    if (ctrl.isPlaying) {
                        flushListenTracking(force = false)
                    }
                    handleCrossfadeEnvelope(ctrl, pos, dur)
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun handleCrossfadeEnvelope(ctrl: MediaController, positionMs: Long, durationMs: Long) {
        val crossfadeMs = currentSettings.crossfadeSeconds * 1000L
        if (crossfadeMs <= 0L || durationMs <= crossfadeMs + 1000L || !ctrl.isPlaying) {
            return
        }
        val remaining = durationMs - positionMs
        if (remaining in 1L..crossfadeMs && ctrl.hasNextMediaItem()) {
            crossfadeOutActive = true
            val factor = (remaining.toFloat() / crossfadeMs.toFloat()).coerceIn(0.08f, 1f)
            ctrl.volume = factor
        } else if (crossfadeOutActive && remaining > crossfadeMs) {
            crossfadeOutActive = false
            ctrl.volume = 1f
        }
    }

    private fun fadeVolumeIn(durationMs: Long) {
        fadeInJob?.cancel()
        fadeInJob = scope.launch {
            val ctrl = mediaController ?: return@launch
            val steps = 14
            val stepDelay = (durationMs / steps).coerceAtLeast(20L)
            for (step in 1..steps) {
                ctrl.volume = (step.toFloat() / steps.toFloat()).coerceIn(0.08f, 1f)
                delay(stepDelay)
            }
            ctrl.volume = 1f
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        val ctrl = mediaController
        if (ctrl != null) {
            block(ctrl)
        } else {
            pendingCommand = { mediaController?.let(block) }
        }
    }

    private fun toMediaItem(track: Track): MediaItem {
        val artUri = track.displayArtUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(artUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.parse(track.contentUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
