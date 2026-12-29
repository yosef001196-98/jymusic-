package com.example.data.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.EqualizerSettings
import com.example.data.model.PlaybackSpeedSettings
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val speedSettings: PlaybackSpeedSettings = PlaybackSpeedSettings(),
    val sleepTimerMinutesRemaining: Int? = null,
    val equalizerSettings: EqualizerSettings = EqualizerSettings(),
    val queue: List<Song> = emptyList(),
    /** Identity of each queue entry, parallel to [queue]; a song can appear twice. */
    val queueItemIds: List<Long> = emptyList(),
    val queueIndex: Int = -1
)

class AudioPlayerManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var playbackService: PlaybackService? = null
    private var isBound = false

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    var onSongCompletedListener: ((Song) -> Unit)? = null
    var onSongStartedListener: ((Song) -> Unit)? = null

    // Play requests that arrive before the service is bound. Without this the first tap after a
    // cold start was silently dropped.
    private var pendingPlay: Pair<Song, List<Song>?>? = null

    // A restore request that arrives before the service is bound.
    private var pendingPrepare: Triple<Song, List<Song>?, Long>? = null

    // A whole saved queue that arrives before the service is bound.
    private var pendingQueue: Triple<List<Song>, Int, Long>? = null

    // Settings restored from DataStore, applied as soon as the service is connected.
    private var pendingRestore: (PlaybackService) -> Unit = {}

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is PlaybackService.LocalBinder) {
                val s = service.getService()
                playbackService = s
                isBound = true
                s.onSongStarted = { song -> onSongStartedListener?.invoke(song) }
                scope.launch {
                    s.playerState.collect { state ->
                        _playerState.value = state
                    }
                }
                pendingRestore(s)
                pendingRestore = {}
                pendingQueue?.let { (queue, index, position) ->
                    pendingQueue = null
                    s.prepareQueue(queue, index, position)
                }
                pendingPrepare?.let { (song, playlist, position) ->
                    pendingPrepare = null
                    s.prepareSong(song, playlist, position)
                }
                pendingPlay?.let { (song, playlist) ->
                    pendingPlay = null
                    s.playSong(song, playlist)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playbackService = null
            isBound = false
        }
    }

    init {
        startAndBindService()
        // Fallback polling for service state synchronization
        scope.launch(Dispatchers.Main) {
            while (isActive) {
                val s = getService()
                if (s != null && !isBound) {
                    _playerState.value = s.playerState.value
                }
                delay(1000L)
            }
        }
    }

    private fun startAndBindService() {
        val intent = Intent(context, PlaybackService::class.java)
        try {
            // Bind service with BIND_AUTO_CREATE without calling startForegroundService prematurely.
            // This prevents Android's ForegroundServiceDidNotStartInTimeException / ANR crash after 60 seconds.
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            isBound = true
        } catch (e: Exception) {
            Log.w("AudioPlayerManager", "Failed to bind PlaybackService", e)
        }
    }

    private fun getService(): PlaybackService? {
        return playbackService ?: PlaybackService.instance
    }

    fun restoreSettings(
        shuffle: Boolean,
        repeat: RepeatMode,
        speed: Float,
        preservePitch: Boolean,
        equalizer: EqualizerSettings,
        crossfade: Boolean = false,
        crossfadeSeconds: Float = 2.5f
    ) {
        val action: (PlaybackService) -> Unit = { s ->
            s.restoreSettings(shuffle, repeat, speed, preservePitch, equalizer)
            s.setCrossfade(crossfade, crossfadeSeconds)
        }
        val s = getService()
        if (s != null) action(s) else pendingRestore = action
    }

    fun playSong(song: Song, playlist: List<Song>? = null) {
        val s = getService()
        if (s != null) {
            s.playSong(song, playlist)
        } else {
            pendingPlay = song to playlist
            startAndBindService()
        }
    }

    fun prepareSong(song: Song, playlist: List<Song>? = null, positionMs: Long = 0L) {
        val service = playbackService
        if (service != null) {
            service.prepareSong(song, playlist, positionMs)
        } else {
            pendingPrepare = Triple(song, playlist, positionMs)
        }
    }

    /** Puts a saved queue back, paused, at the track and position it stopped at. */
    fun prepareQueue(queue: List<Song>, index: Int, positionMs: Long) {
        val service = playbackService
        if (service != null) {
            service.prepareQueue(queue, index, positionMs)
        } else {
            pendingQueue = Triple(queue, index, positionMs)
        }
    }

    fun togglePlayPause() {
        getService()?.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        getService()?.seekTo(positionMs)
    }

    fun playNext() {
        getService()?.playNext()
    }

    fun playPrevious() {
        getService()?.playPrevious()
    }

    fun toggleShuffle() {
        getService()?.toggleShuffle()
    }

    fun cycleRepeatMode() {
        getService()?.cycleRepeatMode()
    }

    fun setSpeedSettings(speed: Float, preservePitch: Boolean) {
        getService()?.setSpeedSettings(speed, preservePitch)
    }

    /** Fades the end of a track into the start of the next one. */
    fun setCrossfade(enabled: Boolean, seconds: Float) {
        getService()?.setCrossfade(enabled, seconds)
    }

    fun updateEqualizer(settings: EqualizerSettings) {
        getService()?.updateEqualizer(settings)
    }

    fun addToQueue(song: Song) {
        getService()?.addToQueue(song)
    }

    fun playNextInQueue(song: Song) {
        getService()?.playNextInQueue(song)
    }

    fun removeFromQueue(index: Int) {
        getService()?.removeFromQueue(index)
    }

    fun moveInQueue(from: Int, to: Int) {
        getService()?.moveInQueue(from, to)
    }

    fun removeSongFromQueue(songId: String) {
        getService()?.removeSongFromQueue(songId)
    }

    fun setSleepTimer(minutes: Int) {
        getService()?.setSleepTimer(minutes)
    }

    fun release() {
        if (isBound) {
            try {
                context.unbindService(serviceConnection)
            } catch (e: Exception) {
                Log.w("AudioPlayerManager", "Error unbinding service", e)
            }
            isBound = false
        }
        playbackService = null
    }
}
