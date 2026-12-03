package dev.lefredy.mestounes.modules

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import dev.lefredy.mestounes.core.MediaEndAction
import dev.lefredy.mestounes.core.MediaStartAction
import dev.lefredy.mestounes.core.PlaySession
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.utils.Event0
import dev.lefredy.mestounes.utils.Event1
import dev.lefredy.mestounes.utils.Event2
import dev.lefredy.mestounes.utils.Event3
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MediaPlayer private constructor() {

    var player: Player? = null
        private set
    private var listener: Player.Listener? = null

    // fingerprint of the origin of the current queue
    // avoid reloading all media items when the queue has the same fingerprint
    // if the queue gets modified by any mean, switch back to "custom"
    // fingerprints format: mode@item:sort#count (i.e. TrackList@all:AlphaAsc#5281)
    // can create errors, but we overlook cuz it's fast af
    private var queueOrigin: String = "custom"

    // Informations de la session d'écoute en cours
    private var activeSessionTrack: String? = null
    private var activeSessionStartMS: Long = 0L
    private var activeSessionStartAction: MediaStartAction = MediaStartAction.PLAY
    private var pendingStartAction: MediaStartAction = MediaStartAction.PLAY
    private var pendingEndAction: MediaEndAction = MediaEndAction.PAUSE

    private fun startPlaySession(trackPath: String, startMS: Long, action: MediaStartAction) {
        activeSessionTrack = trackPath
        activeSessionStartMS = startMS.coerceAtLeast(0L)
        activeSessionStartAction = action
    }

    // Termine la session en cours et l'enregistre dans la base de données locale
    private fun endPlaySession(stopMS: Long, action: MediaEndAction) {
        val trackPath = activeSessionTrack ?: return
        activeSessionTrack = null
        val endMS = stopMS.coerceAtLeast(activeSessionStartMS)
        val session = PlaySession(
            track = trackPath,
            startMS = activeSessionStartMS,
            stopMS = endMS,
            timestamp = System.currentTimeMillis(),
            startAction = activeSessionStartAction,
            stopAction = action,
        )
        CoroutineScope(Dispatchers.IO).launch {
            try {
                LocalLibrary.require().savePlaySession(session)
            } catch (_: Exception) {}
        }
    }

    val onPlayerReady = Event0()
    val onIsPlayingChanged = Event1<Boolean>()
    val onPlayWhenReadyChanged = Event2<Boolean, Int>()
    val onPositionDiscontinuity = Event3<Player.PositionInfo, Player.PositionInfo, Int>()
    val onMediaMetadataChanged = Event1<MediaMetadata>()
    val onMediaItemTransition = Event1<Track?>()

    fun purgeListeners() {
        onPlayerReady.clear()
        onIsPlayingChanged.clear()
        onMediaMetadataChanged.clear()
        onPlayWhenReadyChanged.clear()
        onPositionDiscontinuity.clear()
        onMediaItemTransition.clear()
    }

    companion object {

        const val OK = 0
        const val NOT_INITIALIZED = 1
        const val EMPTY_QUEUE = 2
        const val OUT_OF_BOUNDS = 2

        private var instance: MediaPlayer? = null

        fun require(): MediaPlayer {
            if (instance == null) instance = MediaPlayer()
            return instance!!
        }
    }

    init {
        // immediately execute function if the exoplayer is already loaded
        onPlayerReady.filter = fun (function: () -> Unit): Boolean {
            if (player == null) {
                return true
            } else {
                function()
                return false
            }
        }
    }

    fun init(_player: Player): () -> Unit {
        player = _player
        val _listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                super.onPlayWhenReadyChanged(playWhenReady, reason)
                willPlay = playWhenReady
                onPlayWhenReadyChanged.call(playWhenReady, reason)
            }
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                super.onPositionDiscontinuity(oldPosition, newPosition, reason)
                if (reason == Player.DISCONTINUITY_REASON_SEEK && activeSessionTrack != null) {
                    endPlaySession(oldPosition.positionMs, MediaEndAction.SEEK)
                    if (isPlaying()) {
                        getCurrentTrack()?.path?.let { startPlaySession(it, newPosition.positionMs, MediaStartAction.SEEK) }
                    }
                }
                onPositionDiscontinuity.call(oldPosition, newPosition, reason)
            }
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                super.onMediaMetadataChanged(mediaMetadata)
                onMediaMetadataChanged.call(mediaMetadata)
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                super.onMediaItemTransition(mediaItem, reason)
                val endAction = when (reason) {
                    Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> MediaEndAction.COMPLETE
                    Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> MediaEndAction.QUEUE_CHANGE
                    else -> pendingEndAction
                }
                val startAction = when (reason) {
                    Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> MediaStartAction.AUTO
                    Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> MediaStartAction.QUEUE_CHANGE
                    else -> pendingStartAction
                }
                if (activeSessionTrack != null) {
                    val stopPosition = if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                        getCurrentDuration().coerceAtLeast(0L)
                    } else {
                        getCurrentPosition()
                    }
                    endPlaySession(stopPosition, endAction)
                }
                val nextTrack = mediaItem?.localConfiguration?.tag as? Track
                if (isPlaying() && nextTrack != null) {
                    startPlaySession(nextTrack.path, 0L, startAction)
                }
                currentTrack = mediaItem?.localConfiguration?.tag as? Track
                onMediaItemTransition.call(mediaItem?.localConfiguration?.tag as? Track)
            }
            override fun onIsPlayingChanged(_isPlaying: Boolean) {
                super.onIsPlayingChanged(_isPlaying)
                isPlaying = _isPlaying
                if (_isPlaying) {
                    if (activeSessionTrack == null) {
                        (player?.currentMediaItem?.localConfiguration?.tag as? Track)?.path?.let { startPlaySession(it, getCurrentPosition(), pendingStartAction) }
                    }
                } else {
                    if (activeSessionTrack != null) {
                        endPlaySession(getCurrentPosition(), pendingEndAction)
                        pendingEndAction = MediaEndAction.PAUSE
                    }
                }
                onIsPlayingChanged.call(_isPlaying)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                super.onPlaybackStateChanged(playbackState)
                if (playbackState == Player.STATE_ENDED && activeSessionTrack != null) {
                    endPlaySession(getCurrentDuration().coerceAtLeast(getCurrentPosition()), MediaEndAction.COMPLETE)
                }
            }
        }
        _player.addListener(_listener)
        listener = _listener
        onPlayerReady.call()
        return {
            endPlaySession(getCurrentPosition(), MediaEndAction.APP_CLOSE)
            purgeListeners()
            player?.removeListener(_listener)
            queueOrigin = "custom"
            player = null
        }
    }

    suspend fun loadQueue(tracklist: List<Track>, at: Int, ms: Long, origin: String? = null): Int {
        if (tracklist.isEmpty()) return EMPTY_QUEUE
        val _player = player ?: return NOT_INITIALIZED
        val sameOrigin = "$origin#${tracklist.size}" == queueOrigin
        if (sameOrigin) {
            if (at >= _player.mediaItemCount) return OUT_OF_BOUNDS
            _player.seekTo(at, ms)
            return OK
        } else {
            var playAt = at
            val fileProvider = FileProvider.require()
            val mediaItemList: List<MediaItem> = withContext(Dispatchers.IO) {
                tracklist.map {
                    async { it.toMediaItem(fileProvider) }
                }.awaitAll().mapIndexed { index, item ->
                    if (item == null && index < at) { playAt-- }
                    item
                }.filterNotNull()
            }
            return withContext(Dispatchers.Main) {
                if (mediaItemList.isEmpty()) return@withContext EMPTY_QUEUE
                if (playAt >= mediaItemList.size) return@withContext OUT_OF_BOUNDS
                _player.setMediaItems(mediaItemList, playAt, ms)
                _player.prepare()
                queueOrigin = if (origin == null) "custom" else "$origin#${mediaItemList.size}"
                return@withContext OK
            }
        }
    }

    fun executePlay(): Int {
        Log.d("MediaPlayer", "executePlay - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        pendingStartAction = if (getCurrentPosition() > 0L) MediaStartAction.RESUME else MediaStartAction.PLAY
        _player.play()
        return OK
    }
    fun executePause(): Int {
        Log.d("MediaPlayer", "executePause - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        pendingEndAction = MediaEndAction.PAUSE
        _player.pause()
        return OK
    }
    fun executeNext(): Int {
        Log.d("MediaPlayer", "executeNext - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        pendingEndAction = MediaEndAction.NEXT
        pendingStartAction = MediaStartAction.NEXT
        _player.seekToNext()
        return OK
    }
    fun executePrev(): Int {
        Log.d("MediaPlayer", "executePrev - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        pendingEndAction = MediaEndAction.PREVIOUS
        pendingStartAction = MediaStartAction.PREVIOUS
        _player.seekToPrevious()
        return OK
    }
    fun executeSeek(position: Long): Int {
        Log.d("MediaPlayer", "executeSeek - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        _player.seekTo(position)
        return OK
    }
    fun executeTogglePlay(): Int {
        Log.d("MediaPlayer", "executeTogglePlay - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        _player.playWhenReady = !_player.playWhenReady
        return OK
    }

    fun getCurrentDuration() = player?.duration ?: 0L // on demand

    fun getCurrentPosition() = player?.currentPosition ?: 0L // on demand

    // @Deprecated("Use built-in mutable state 'currentTrack' instead") fun getCurrentTrack(): Track? = player?.currentMediaItem?.localConfiguration?.tag as? Track

    var currentTrack by mutableStateOf<Track?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var willPlay by mutableStateOf(false)
        private set


    // @Deprecated("Use built-in mutable state 'willPlay' instead") fun isPlayWhenReady() = player?.playWhenReady ?: false

    // @Deprecated("Use built-in mutable state 'isPlaying' instead") fun isMediaPlaying() = player?.isPlaying ?: false
}