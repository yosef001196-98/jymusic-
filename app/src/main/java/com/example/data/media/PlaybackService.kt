package com.example.data.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.data.model.EqualizerSettings
import com.example.data.model.PlaybackSpeedSettings
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {

    // A handler so a failing coroutine is written down instead of vanishing: a silently dead
    // coroutine is one of the ways playback can stop with nothing on screen to show for it.
    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
            PlaybackLog.log(
                this@PlaybackService, "coroutine",
                "uncaught ${e.javaClass.simpleName}: ${e.message}"
            )
        }
    )
    private var mediaSession: MediaSession? = null
    lateinit var player: ExoPlayer
        private set

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>()
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private var originalQueue: List<Song> = emptyList()
    private var activeQueue: List<Song> = emptyList()
    private var consecutiveErrors = 0

    // Crossfade: the last seconds of a track fade down, and the next one fades back up from the
    // same low volume, so the change is heard as one track turning into the next.
    private var crossfadeEnabled = false
    private var crossfadeMs = 2500L
    private var crossfadeFadingOut = false
    private var crossfadeJob: Job? = null

    /** Fired for every track that starts, including automatic advance. */
    var onSongStarted: ((Song) -> Unit)? = null

    private val binder = LocalBinder()

    inner class LocalBinder : Binder() {
        fun getService(): PlaybackService = this@PlaybackService
    }

    companion object {
        const val CHANNEL_ID = "jy_music_playback_channel"
        const val NOTIFICATION_ID = 1001

        @Volatile
        var instance: PlaybackService? = null
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
        PlaybackLog.installCrashHandler(applicationContext)
        PlaybackLog.logEnvironment(applicationContext)
        PlaybackLog.log(this, "service", "onCreate")

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setPauseAtEndOfMediaItems(false)
            .build()

        // Hold the CPU while playing. Without this a device that dozes can simply stop feeding
        // the audio thread, which the listener hears as the song cutting out.
        player.setWakeMode(C.WAKE_MODE_LOCAL)

        val sessionActivityIntent = android.app.PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()

        setupPlayerListeners()
        initAudioEffects(player.audioSessionId)
        startProgressTracker()
    }

    // No onStartCommand override: MediaSessionService starts the foreground service and posts the
    // media notification itself. Overriding it with NOTIFICATION_ID 1001 (the same id media3 uses)
    // replaced the real media notification with a static one that had no controls.

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onBind(intent: Intent?): IBinder? {
        val superBinder = super.onBind(intent)
        return superBinder ?: binder
    }

    private fun setupPlayerListeners() {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                PlaybackLog.log(
                    this@PlaybackService, "player",
                    "isPlaying=$isPlaying playWhenReady=${player.playWhenReady} " +
                        "state=${player.playbackState} suppression=${player.playbackSuppressionReason} " +
                        "error=${player.playerError?.errorCodeName}"
                )
                if (!isPlaying && player.playWhenReady) {
                    // Stopped while we still wanted sound: this is the case he reports.
                    PlaybackLog.recordStopReason(
                        this@PlaybackService,
                        "stopped while playWhenReady: state=${player.playbackState} " +
                            "suppression=${player.playbackSuppressionReason} " +
                            "error=${player.playerError?.errorCodeName}"
                    )
                }
                _playerState.value = _playerState.value.copy(isPlaying = isPlaying)
                updateWidget()
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                PlaybackLog.log(
                    this@PlaybackService, "focus",
                    "suppression=$playbackSuppressionReason playWhenReady=${player.playWhenReady} " +
                        "isPlaying=${player.isPlaying}"
                )
            }

            // ExoPlayer owns the queue now, so this is what keeps the UI in sync when a track
            // ends by itself or the user presses next on a headset or the lock screen.
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val index = player.currentMediaItemIndex
                val song = activeQueue.getOrNull(index) ?: return
                _playerState.value = _playerState.value.copy(
                    currentSong = song,
                    queueIndex = index,
                    currentPositionMs = 0L,
                    durationMs = song.durationMs,
                    isBuffering = true
                )
                // Start the new track quiet and bring it up, so a crossfade lands on it softly
                // instead of jumping to full volume on the first beat.
                crossfadeFadingOut = false
                if (crossfadeEnabled) startFadeIn()
                onSongStarted?.invoke(song)
                updateWidget()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        _playerState.value = _playerState.value.copy(isBuffering = true)
                    }
                    Player.STATE_READY -> {
                        consecutiveErrors = 0
                        val dur = player.duration.coerceAtLeast(0L)
                        _playerState.value = _playerState.value.copy(
                            isBuffering = false,
                            durationMs = if (dur > 0) dur else _playerState.value.durationMs
                        )
                    }
                    Player.STATE_ENDED -> {
                        _playerState.value = _playerState.value.copy(
                            isBuffering = false,
                            isPlaying = false
                        )
                        updateWidget()
                    }
                    Player.STATE_IDLE -> {
                        _playerState.value = _playerState.value.copy(isBuffering = false)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("PlaybackService", "ExoPlayer error: ${error.message}", error)
                PlaybackLog.recordStopReason(
                    this@PlaybackService,
                    "player error ${error.errorCodeName}: ${error.message}"
                )
                val badTitle = _playerState.value.currentSong?.title ?: "track"
                serviceScope.launch {
                    _errorEvents.emit("Cannot play \"$badTitle\" - skipping")
                }
                Toast.makeText(
                    applicationContext,
                    "Cannot play \"$badTitle\" (corrupt or unsupported)",
                    Toast.LENGTH_SHORT
                ).show()

                consecutiveErrors++
                // Stop instead of hopping through the whole library forever when every file fails.
                if (consecutiveErrors >= activeQueue.size.coerceAtLeast(1)) {
                    player.pause()
                    _playerState.value = _playerState.value.copy(isPlaying = false, isBuffering = false)
                    return
                }
                playNext()
            }
        })
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setUri(uriString)
        .setMediaId(id)
        .setMediaMetadata(
            androidx.media3.common.MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(albumArtUri?.let { android.net.Uri.parse(it) })
                .build()
        )
        .build()

    fun playSong(song: Song, playlist: List<Song>? = null) {
        if (playlist != null && playlist.isNotEmpty()) {
            originalQueue = playlist
            activeQueue = if (_playerState.value.isShuffle) {
                listOf(song) + playlist.filter { it.id != song.id }.shuffled()
            } else {
                playlist
            }
        } else if (activeQueue.none { it.id == song.id }) {
            originalQueue = listOf(song)
            activeQueue = listOf(song)
        }

        val index = activeQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        loadQueue(activeQueue, index)
    }

    private fun loadQueue(
        queue: List<Song>,
        startIndex: Int,
        play: Boolean = true,
        startPositionMs: Long = 0L
    ) {
        if (queue.isEmpty()) return
        activeQueue = queue
        val safeIndex = startIndex.coerceIn(0, queue.size - 1)
        consecutiveErrors = 0

        _playerState.value = _playerState.value.copy(
            currentSong = queue[safeIndex],
            queue = queue,
            queueIndex = safeIndex,
            isBuffering = true,
            currentPositionMs = 0L,
            durationMs = queue[safeIndex].durationMs
        )

        try {
            player.setMediaItems(queue.map { it.toMediaItem() }, safeIndex, startPositionMs.coerceAtLeast(0L))
            player.prepare()
            applyRepeatMode(_playerState.value.repeatMode)
            applyPlaybackSpeedSettings(_playerState.value.speedSettings)
            if (play) player.play() else player.pause()
            updateWidget()
        } catch (e: Exception) {
            Log.e("PlaybackService", "Error loading queue", e)
            _playerState.value = _playerState.value.copy(isBuffering = false, isPlaying = false)
        }
    }

    /**
     * Loads a track at a position without starting it, so reopening the app puts the last
     * song back on the bar exactly where it stopped, paused.
     */
    fun prepareSong(song: Song, playlist: List<Song>? = null, startPositionMs: Long = 0L) {
        if (playlist != null && playlist.isNotEmpty()) {
            originalQueue = playlist
            activeQueue = playlist
        } else if (activeQueue.none { it.id == song.id }) {
            originalQueue = listOf(song)
            activeQueue = listOf(song)
        }
        val index = activeQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        loadQueue(activeQueue, index, play = false, startPositionMs = startPositionMs)
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    /** Puts a whole saved queue back, paused, at the track and position it stopped at. */
    fun prepareQueue(queue: List<Song>, index: Int, startPositionMs: Long = 0L) {
        if (queue.isEmpty()) return
        originalQueue = queue
        activeQueue = queue
        loadQueue(queue, index.coerceIn(0, queue.lastIndex), play = false, startPositionMs = startPositionMs)
    }

    fun seekTo(positionMs: Long) {
        val safePos = positionMs.coerceIn(0L, player.duration.coerceAtLeast(1L))
        player.seekTo(safePos)
        _playerState.value = _playerState.value.copy(currentPositionMs = safePos)
    }

    fun playNext() {
        if (activeQueue.isEmpty()) return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else if (_playerState.value.repeatMode == RepeatMode.ALL) {
            player.seekToDefaultPosition(0)
            player.play()
        }
    }

    fun playPrevious() {
        if (activeQueue.isEmpty()) return
        if (player.currentPosition > 3000) {
            seekTo(0)
            return
        }
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else {
            player.seekToDefaultPosition((activeQueue.size - 1).coerceAtLeast(0))
        }
        player.play()
    }

    fun toggleShuffle() {
        val newShuffle = !_playerState.value.isShuffle
        val current = _playerState.value.currentSong
        val source = if (originalQueue.isNotEmpty()) originalQueue else activeQueue
        val newQueue = if (newShuffle) {
            if (current != null) listOf(current) + source.filter { it.id != current.id }.shuffled()
            else source.shuffled()
        } else {
            source
        }
        if (newQueue.isEmpty()) {
            _playerState.value = _playerState.value.copy(isShuffle = newShuffle)
            return
        }
        // Match by id, not by whole-object equality (a lyrics edit changes equals()).
        val newIndex = current?.let { c -> newQueue.indexOfFirst { it.id == c.id } } ?: 0
        val safeIndex = newIndex.coerceAtLeast(0)
        val position = player.currentPosition
        val wasPlaying = player.playWhenReady

        activeQueue = newQueue
        _playerState.value = _playerState.value.copy(
            isShuffle = newShuffle,
            queue = newQueue,
            queueIndex = safeIndex
        )
        try {
            player.setMediaItems(newQueue.map { it.toMediaItem() }, safeIndex, position)
            player.prepare()
            player.playWhenReady = wasPlaying
        } catch (e: Exception) {
            Log.w("PlaybackService", "Error re-ordering queue", e)
        }
    }

    fun cycleRepeatMode() {
        val nextMode = when (_playerState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _playerState.value = _playerState.value.copy(repeatMode = nextMode)
        applyRepeatMode(nextMode)
    }

    private fun applyRepeatMode(mode: RepeatMode) {
        player.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    /** Applied once when the app starts, so equalizer/speed/shuffle/repeat survive a restart. */
    fun restoreSettings(
        shuffle: Boolean,
        repeat: RepeatMode,
        speed: Float,
        preservePitch: Boolean,
        equalizer: EqualizerSettings
    ) {
        _playerState.value = _playerState.value.copy(
            isShuffle = shuffle,
            repeatMode = repeat,
            speedSettings = PlaybackSpeedSettings(speed = speed, preservePitch = preservePitch),
            equalizerSettings = equalizer
        )
        applyRepeatMode(repeat)
        applyPlaybackSpeedSettings(_playerState.value.speedSettings)
        applyEqualizerSettings(equalizer)
    }

    fun setSpeedSettings(speed: Float, preservePitch: Boolean) {
        val settings = PlaybackSpeedSettings(speed = speed, preservePitch = preservePitch)
        _playerState.value = _playerState.value.copy(speedSettings = settings)
        applyPlaybackSpeedSettings(settings)
    }

    /**
     * Turns the crossfade on or off. Off restores full volume immediately: a cancelled fade must
     * never leave the music quiet.
     */
    fun setCrossfade(enabled: Boolean, seconds: Float) {
        crossfadeEnabled = enabled
        crossfadeMs = (seconds * 1000f).toLong().coerceIn(800L, 6000L)
        if (!enabled) {
            crossfadeJob?.cancel()
            crossfadeFadingOut = false
            runCatching { player.volume = 1f }
        }
    }

    /** Fades the outgoing track down over the crossfade length. */
    private fun startFadeOut(remainingMs: Long) {
        if (crossfadeFadingOut) return
        crossfadeFadingOut = true
        crossfadeJob?.cancel()
        crossfadeJob = serviceScope.launch(Dispatchers.Main) {
            val steps = 12
            val stepDelay = (remainingMs / steps).coerceAtLeast(40L)
            val from = runCatching { player.volume }.getOrDefault(1f)
            for (i in 1..steps) {
                if (!isActive) break
                // Stops at about half volume, never near silence: the next track is already
                // there, so the join is heard as a blend rather than a gap.
                val target = (from * (1f - i / steps.toFloat() * 0.55f)).coerceAtLeast(0.45f)
                runCatching { player.volume = target.coerceIn(0f, 1f) }
                delay(stepDelay)
            }
        }
    }

    /** Fades the incoming track back up to full volume. */
    private fun startFadeIn() {
        crossfadeJob?.cancel()
        crossfadeJob = serviceScope.launch(Dispatchers.Main) {
            val steps = 8
            val stepDelay = 140L
            runCatching { player.volume = 0.45f }
            for (i in 1..steps) {
                if (!isActive) break
                runCatching { player.volume = (0.45f + 0.55f * i / steps.toFloat()).coerceIn(0f, 1f) }
                delay(stepDelay)
            }
            runCatching { player.volume = 1f }
        }
    }

    private fun applyPlaybackSpeedSettings(settings: PlaybackSpeedSettings) {
        try {
            val pitch = if (settings.preservePitch) 1.0f else settings.speed
            player.playbackParameters = PlaybackParameters(settings.speed, pitch)
        } catch (e: Exception) {
            Log.w("PlaybackService", "Error applying speed", e)
        }
    }

    private fun initAudioEffects(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        try {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
        } catch (e: Throwable) {
            Log.w("PlaybackService", "Equalizer not supported on this device", e)
        }
        try {
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
        } catch (e: Throwable) {
            Log.w("PlaybackService", "BassBoost not supported on this device", e)
        }
        try {
            virtualizer = Virtualizer(0, audioSessionId).apply { enabled = true }
        } catch (e: Throwable) {
            Log.w("PlaybackService", "Virtualizer not supported on this device", e)
        }
        try {
            applyEqualizerSettings(_playerState.value.equalizerSettings)
        } catch (e: Throwable) {
            Log.w("PlaybackService", "applyEqualizerSettings failed", e)
        }
    }

    fun updateEqualizer(settings: EqualizerSettings) {
        _playerState.value = _playerState.value.copy(equalizerSettings = settings)
        applyEqualizerSettings(settings)
    }

    private fun applyEqualizerSettings(settings: EqualizerSettings) {
        try {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    val strength = ((settings.bass + 15).toFloat() / 30f * 1000f)
                        .toInt().coerceIn(0, 1000).toShort()
                    bb.setStrength(strength)
                }
            }

            virtualizer?.let { v ->
                if (v.strengthSupported) v.setStrength(500.toShort())
            }

            equalizer?.let { eq ->
                val numBands = eq.numberOfBands
                val minLevel = eq.bandLevelRange[0]
                val maxLevel = eq.bandLevelRange[1]
                val range = (maxLevel - minLevel).toFloat()

                fun toBandLevel(db: Int): Short {
                    val norm = (db + 15f) / 30f
                    return (minLevel + (norm * range)).toInt().toShort()
                }

                if (numBands > 0) eq.setBandLevel(0.toShort(), toBandLevel(settings.bass))
                if (numBands > 2) eq.setBandLevel((numBands / 2).toShort(), toBandLevel(settings.mid))
                if (numBands > 1) eq.setBandLevel((numBands - 1).toShort(), toBandLevel(settings.treble))
            }
        } catch (e: Exception) {
            Log.w("PlaybackService", "Error adjusting EQ", e)
        }
    }

    fun addToQueue(song: Song) {
        originalQueue = originalQueue + song
        activeQueue = activeQueue + song
        if (player.mediaItemCount == 0) {
            loadQueue(activeQueue, 0)
        } else {
            player.addMediaItem(song.toMediaItem())
            _playerState.value = _playerState.value.copy(queue = activeQueue)
        }
    }

    fun playNextInQueue(song: Song) {
        val currentIdx = player.currentMediaItemIndex.coerceAtLeast(0)
        val insertIdx = (currentIdx + 1).coerceAtMost(activeQueue.size)
        val updated = activeQueue.toMutableList().apply { add(insertIdx, song) }
        activeQueue = updated
        if (player.mediaItemCount == 0) {
            loadQueue(activeQueue, 0)
        } else {
            player.addMediaItem(insertIdx, song.toMediaItem())
            _playerState.value = _playerState.value.copy(queue = updated)
        }
    }

    /** Removes an upcoming song. The song that is playing now cannot be removed here. */
    fun removeFromQueue(index: Int) {
        if (index !in activeQueue.indices) return
        if (index <= player.currentMediaItemIndex) return
        val updated = activeQueue.toMutableList().apply { removeAt(index) }
        activeQueue = updated
        if (!_playerState.value.isShuffle) originalQueue = updated
        try {
            player.removeMediaItem(index)
        } catch (e: Exception) {
            Log.w("PlaybackService", "Error removing queue item", e)
        }
        _playerState.value = _playerState.value.copy(queue = updated, queueIndex = player.currentMediaItemIndex)
    }

    /** Moves an upcoming song to another upcoming position. */
    fun moveInQueue(from: Int, to: Int) {
        val current = player.currentMediaItemIndex
        if (from !in activeQueue.indices || to !in activeQueue.indices || from == to) return
        if (from <= current || to <= current) return
        val updated = activeQueue.toMutableList()
        val item = updated.removeAt(from)
        updated.add(to, item)
        activeQueue = updated
        if (!_playerState.value.isShuffle) originalQueue = updated
        try {
            player.moveMediaItem(from, to)
        } catch (e: Exception) {
            Log.w("PlaybackService", "Error moving queue item", e)
        }
        _playerState.value = _playerState.value.copy(queue = updated, queueIndex = player.currentMediaItemIndex)
    }

    /** Drops a song (for example a deleted file) from the upcoming part of the queue. */
    fun removeSongFromQueue(songId: String) {
        val idx = activeQueue.indexOfFirst { it.id == songId }
        if (idx >= 0) removeFromQueue(idx)
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        // A cancelled fade must not leave the music quiet.
        try { player.volume = 1f } catch (e: Exception) { }
        if (minutes <= 0) {
            _playerState.value = _playerState.value.copy(sleepTimerMinutesRemaining = null)
            return
        }

        _playerState.value = _playerState.value.copy(sleepTimerMinutesRemaining = minutes)
        // Must stay on Main: ExoPlayer throws "Player is accessed on the wrong thread" otherwise.
        sleepTimerJob = serviceScope.launch(Dispatchers.Main) {
            var remaining = minutes
            while (remaining > 0 && isActive) {
                delay(60000L)
                remaining--
                _playerState.value = _playerState.value.copy(
                    sleepTimerMinutesRemaining = if (remaining > 0) remaining else null
                )
            }
            if (isActive) {
                // Fade the volume out over ten seconds instead of cutting the music off.
                val steps = 20
                for (i in 1..steps) {
                    if (!isActive) break
                    player.volume = 1f - i / steps.toFloat()
                    delay(500L)
                }
                if (isActive) {
                    player.pause()
                    player.volume = 1f
                }
            }
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = serviceScope.launch(Dispatchers.Main) {
            while (isActive) {
                try {
                    if (player.isPlaying) {
                        val pos = player.currentPosition.coerceAtLeast(0L)
                        val dur = player.duration.coerceAtLeast(0L)
                        _playerState.value = _playerState.value.copy(
                            currentPositionMs = pos,
                            durationMs = if (dur > 0) dur else _playerState.value.durationMs
                        )
                        // The crossfade starts when the track has this much left, so the fade
                        // ends exactly as the next track begins.
                        if (crossfadeEnabled && dur > 0 && !crossfadeFadingOut) {
                            val remaining = dur - pos
                            if (remaining in 1L..crossfadeMs && player.hasNextMediaItem()) {
                                startFadeOut(remaining)
                            }
                        }
                    }
                } catch (e: Throwable) {
                    // A released player must not take the whole tracker down with it.
                    PlaybackLog.log(this@PlaybackService, "progress", "skipped: ${e.javaClass.simpleName}")
                }
                delay(300L)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JY Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Foreground playback notification channel" }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        PlaybackLog.log(
            this, "service",
            "onTaskRemoved isPlaying=${player.isPlaying} playWhenReady=${player.playWhenReady}"
        )
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        PlaybackLog.log(
            this, "service",
            "onDestroy isPlaying=${player.isPlaying} playWhenReady=${player.playWhenReady}"
        )
        if (player.isPlaying) {
            PlaybackLog.recordStopReason(this, "service destroyed while playing")
        }
        instance = null
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        equalizer?.release()
        bassBoost?.release()
        virtualizer?.release()
        // Release the player even if the session was never built, otherwise the audio session leaks.
        try {
            player.release()
        } catch (e: Exception) {
            Log.w("PlaybackService", "Error releasing player", e)
        }
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private fun updateWidget() {
        try {
            com.example.ui.widget.JYMusicAppWidgetProvider.updateAllWidgets(this)
        } catch (e: Exception) {
            // Ignore widget update errors if the receiver is not initialised
        }
    }
}
