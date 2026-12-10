package dev.lefredy.mestounes.modules

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.utils.Event0
import dev.lefredy.mestounes.utils.Event1
import dev.lefredy.mestounes.utils.Event2
import dev.lefredy.mestounes.utils.Event3
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

class MediaPlayer internal constructor() {

    var player: Player? = null
        private set
    private var listener: Player.Listener? = null

    internal var mainDispatcher: CoroutineDispatcher = Dispatchers.Main
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    internal var mediaItemBuilder: suspend (Track) -> MediaItem? = { track ->
        track.toMediaItem(FileProvider.require())
    }
    internal var trackExtractor: (MediaItem) -> Track? = { item ->
        item.localConfiguration?.tag as? Track
    }

    // fingerprint of the origin of the current queue
    // avoid reloading all media items when the queue has the same fingerprint
    // if the queue gets modified by any mean, switch back to "custom"
    // fingerprints format: mode@item:sort#count (i.e. TrackList@all:AlphaAsc#5281)
    // can create errors, but we overlook cuz it's fast af
    internal var queueOrigin: String = "custom"
        private set

    val onPlayerReady = Event0()
    val onIsPlayingChanged = Event1<Boolean>()
    val onPlayWhenReadyChanged = Event2<Boolean, Int>()
    val onPositionDiscontinuity = Event3<Player.PositionInfo, Player.PositionInfo, Int>()
    val onMediaMetadataChanged = Event1<MediaMetadata>()
    val onMediaItemTransition = Event1<Track?>()
    val onQueueChanged = Event1<List<Track>>()

    fun purgeListeners() {
        onPlayerReady.clear()
        onIsPlayingChanged.clear()
        onMediaMetadataChanged.clear()
        onPlayWhenReadyChanged.clear()
        onPositionDiscontinuity.clear()
        onMediaItemTransition.clear()
        onQueueChanged.clear()
    }

    companion object {

        const val OK = 0
        const val NOT_INITIALIZED = 1
        const val EMPTY_QUEUE = 2
        const val OUT_OF_BOUNDS = 3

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

    private fun syncQueue(_player: Player) {
        val count = _player.mediaItemCount
        val items = List(count) { index ->
            trackExtractor(_player.getMediaItemAt(index))
        }.filterNotNull()
        queue = items
        currentIndex = if (count > 0) _player.currentMediaItemIndex else -1
        onQueueChanged.call(items)
    }

    private suspend fun buildMediaItems(tracks: List<Track>): List<MediaItem> =
        withContext(ioDispatcher) {
            tracks.map { track ->
                async { mediaItemBuilder(track) }
            }.awaitAll().filterNotNull()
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
                onPositionDiscontinuity.call(oldPosition, newPosition, reason)
            }
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                super.onMediaMetadataChanged(mediaMetadata)
                currentMediaMetadata = mediaMetadata
                onMediaMetadataChanged.call(mediaMetadata)
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                super.onMediaItemTransition(mediaItem, reason)
                val track = mediaItem?.let(trackExtractor)
                currentTrack = track
                currentMediaMetadata = mediaItem?.mediaMetadata
                currentIndex = if (_player.mediaItemCount > 0) _player.currentMediaItemIndex else -1
                onMediaItemTransition.call(track)
            }
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                super.onTimelineChanged(timeline, reason)
                syncQueue(_player)
            }
            override fun onIsPlayingChanged(_isPlaying: Boolean) {
                super.onIsPlayingChanged(_isPlaying)
                isPlaying = _isPlaying
                onIsPlayingChanged.call(_isPlaying)
            }
        }
        _player.addListener(_listener)
        listener = _listener
        syncQueue(_player)
        onPlayerReady.call()
        return {
            purgeListeners()
            player?.removeListener(_listener)
            queueOrigin = "custom"
            queue = emptyList()
            currentIndex = -1
            currentTrack = null
            currentMediaMetadata = null
            player = null
        }
    }

    suspend fun loadQueue(tracklist: List<Track>, at: Int, ms: Long, origin: String? = null): Int {
        if (tracklist.isEmpty()) return EMPTY_QUEUE
        val _player = player ?: return NOT_INITIALIZED
        val fastPathResult = withContext(mainDispatcher) {
            _player.pause() // VERY IMPORTANT, enable PlaySessionListener to detect that this is not a simple skip
            val sameOrigin = "$origin#${tracklist.size}" == queueOrigin
            if (sameOrigin) {
                if (at !in 0 until _player.mediaItemCount) return@withContext OUT_OF_BOUNDS
                _player.seekTo(at, ms)
                return@withContext OK
            }
            null
        }
        if (fastPathResult != null) return fastPathResult

        var playAt = at
        val mediaItemList: List<MediaItem> = withContext(ioDispatcher) {
            tracklist.map {
                async { mediaItemBuilder(it) }
            }.awaitAll().mapIndexed { index, item ->
                if (item == null && index < at) { playAt-- }
                item
            }.filterNotNull()
        }
        return withContext(mainDispatcher) {
            if (mediaItemList.isEmpty()) return@withContext EMPTY_QUEUE
            if (playAt !in mediaItemList.indices) return@withContext OUT_OF_BOUNDS
            _player.setMediaItems(mediaItemList, playAt, ms)
            _player.prepare()
            queueOrigin = if (origin == null) "custom" else "$origin#${mediaItemList.size}"
            syncQueue(_player)
            return@withContext OK
        }
    }

    /**
     * Appends one or more tracks to the end of the current queue without interrupting playback.
     */
    suspend fun addToQueue(tracks: List<Track>): Int {
        if (tracks.isEmpty()) return EMPTY_QUEUE
        val _player = player ?: return NOT_INITIALIZED
        val items = buildMediaItems(tracks)
        if (items.isEmpty()) return EMPTY_QUEUE

        return withContext(mainDispatcher) {
            if (_player.mediaItemCount == 0) {
                _player.setMediaItems(items, 0, 0L)
                _player.prepare()
            } else {
                _player.addMediaItems(items)
            }
            queueOrigin = "custom"
            syncQueue(_player)
            OK
        }
    }

    suspend fun addToQueue(track: Track): Int = addToQueue(listOf(track))

    /**
     * Inserts one or more tracks immediately after the currently playing track.
     */
    suspend fun playNext(tracks: List<Track>): Int {
        if (tracks.isEmpty()) return EMPTY_QUEUE
        val _player = player ?: return NOT_INITIALIZED
        val items = buildMediaItems(tracks)
        if (items.isEmpty()) return EMPTY_QUEUE

        return withContext(mainDispatcher) {
            if (_player.mediaItemCount == 0) {
                _player.setMediaItems(items, 0, 0L)
                _player.prepare()
            } else {
                val insertIndex = (_player.currentMediaItemIndex + 1)
                    .coerceIn(0, _player.mediaItemCount)
                _player.addMediaItems(insertIndex, items)
            }
            queueOrigin = "custom"
            syncQueue(_player)
            OK
        }
    }

    suspend fun playNext(track: Track): Int = playNext(listOf(track))

    fun removeFromQueue(index: Int): Int {
        val _player = player ?: return NOT_INITIALIZED
        if (index !in 0 until _player.mediaItemCount) return OUT_OF_BOUNDS
        _player.removeMediaItem(index)
        queueOrigin = "custom"
        syncQueue(_player)
        return OK
    }

    fun moveQueueItem(from: Int, to: Int): Int {
        val _player = player ?: return NOT_INITIALIZED
        val count = _player.mediaItemCount
        if (from !in 0 until count || to !in 0 until count) return OUT_OF_BOUNDS
        if (from == to) return OK
        _player.moveMediaItem(from, to)
        queueOrigin = "custom"
        syncQueue(_player)
        return OK
    }

    fun jumpToQueueIndex(index: Int, ms: Long = 0L): Int {
        val _player = player ?: return NOT_INITIALIZED
        if (index !in 0 until _player.mediaItemCount) return OUT_OF_BOUNDS
        _player.seekTo(index, ms)
        currentIndex = index
        return OK
    }

    fun clearQueue(): Int {
        val _player = player ?: return NOT_INITIALIZED
        _player.clearMediaItems()
        queueOrigin = "custom"
        syncQueue(_player)
        return OK
    }

    fun executePlay(): Int {
        Log.d("MediaPlayer", "executePlay - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        _player.play()
        return OK
    }
    fun executePause(): Int {
        Log.d("MediaPlayer", "executePause - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        _player.pause()
        return OK
    }
    fun executeNext(): Int {
        Log.d("MediaPlayer", "executeNext - player: $player")
        val _player = player ?: return NOT_INITIALIZED
        _player.seekToNext()
        return OK
    }
    fun executePrev(): Int {
        Log.d("MediaPlayer", "executePrev - player: $player")
        val _player = player ?: return NOT_INITIALIZED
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
    var currentMediaMetadata by mutableStateOf<MediaMetadata?>(null)
        private set
    var queue by mutableStateOf<List<Track>>(emptyList())
        private set
    var currentIndex by mutableIntStateOf(-1)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var willPlay by mutableStateOf(false)
        private set


    // @Deprecated("Use built-in mutable state 'willPlay' instead") fun isPlayWhenReady() = player?.playWhenReady ?: false

    // @Deprecated("Use built-in mutable state 'isPlaying' instead") fun isMediaPlaying() = player?.isPlaying ?: false
}