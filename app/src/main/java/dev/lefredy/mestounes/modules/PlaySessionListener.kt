package dev.lefredy.mestounes.modules

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.lefredy.mestounes.core.PlaySession
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.storage.Stockage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.coroutines.CoroutineContext

private const val TAG = "PlaySessionListener"

enum class Action {
    START, STOP, FOLLOW, END, SKIP, PREV, SEEKFORWARD, SEEKBACKWARD
}

interface PlayTracker {
    var currentItem: MediaItem?
    var isPlaying: Boolean
    var startAction: Action?
    var startMs: Long
}

interface PlayerEvent {
    fun apply(currentlyPlaying: PlayTracker): PlaySession?
    val timestamp: Long
}

class PlayerEventStart(
    val mediaItem: MediaItem,
    val ms: Long,
    override val timestamp: Long = System.currentTimeMillis(),
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        currentlyPlaying.isPlaying = true
        currentlyPlaying.currentItem = mediaItem
        currentlyPlaying.startAction = Action.START
        currentlyPlaying.startMs = ms
        return null
    }
}

class PlayerEventStop(
    val ms: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = false
            currentlyPlaying.currentItem = null
            currentlyPlaying.startAction = null
            currentlyPlaying.startMs = ms

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, ms,
                    startAction ?: Action.START, Action.STOP,
                    timestamp
                )
            }
        }
        return null
    }
}

class PlayerEventEnd(
    val ms: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = false
            currentlyPlaying.currentItem = null
            currentlyPlaying.startAction = null
            currentlyPlaying.startMs = ms

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, ms,
                    startAction ?: Action.START, Action.END,
                    timestamp
                )
            }
        }
        return null
    }
}

class PlayerEventFollow(
    val mediaItem: MediaItem,
    val fromMs: Long,
    val toMs: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = true
            currentlyPlaying.currentItem = mediaItem
            currentlyPlaying.startAction = Action.FOLLOW
            currentlyPlaying.startMs = toMs

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, fromMs,
                    startAction ?: Action.START, Action.END,
                    timestamp
                )
            }
        }
        return null
    }
}

class PlayerEventSkip(
    val mediaItem: MediaItem,
    val fromMs: Long,
    val toMs: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = true
            currentlyPlaying.currentItem = mediaItem
            currentlyPlaying.startAction = Action.SKIP
            currentlyPlaying.startMs = toMs

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, fromMs,
                    startAction ?: Action.START, Action.SKIP,
                    timestamp
                )
            }
        }
        return null
    }
}

class PlayerEventPrev(
    val mediaItem: MediaItem,
    val fromMs: Long,
    val toMs: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = true
            currentlyPlaying.currentItem = mediaItem
            currentlyPlaying.startAction = Action.PREV
            currentlyPlaying.startMs = toMs

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, fromMs,
                    startAction ?: Action.START, Action.PREV,
                    timestamp
                )
            }
        }
        return null
    }
}

class PlayerEventSeekForward(
    val mediaItem: MediaItem,
    val fromMs: Long,
    val toMs: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = true
            currentlyPlaying.currentItem = mediaItem
            currentlyPlaying.startAction = Action.SEEKFORWARD
            currentlyPlaying.startMs = toMs

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, fromMs,
                    startAction ?: Action.START, Action.SEEKFORWARD,
                    timestamp
                )
            }
        }
        return null
    }
}

class PlayerEventSeekBackward(
    val mediaItem: MediaItem,
    val fromMs: Long,
    val toMs: Long,
    override val timestamp: Long = System.currentTimeMillis()
) : PlayerEvent {
    override fun apply(currentlyPlaying: PlayTracker): PlaySession? {
        if (currentlyPlaying.isPlaying) {
            val startAction = currentlyPlaying.startAction
            val currentItem = currentlyPlaying.currentItem
            val startMs = currentlyPlaying.startMs
            val track = currentItem?.localConfiguration?.tag as? Track
            val trackId = track?.trackId

            currentlyPlaying.isPlaying = true
            currentlyPlaying.currentItem = mediaItem
            currentlyPlaying.startAction = Action.SEEKBACKWARD
            currentlyPlaying.startMs = toMs

            if (track != null) {
                return PlaySession(
                    trackId?.toString(), track.path, startMs, fromMs,
                    startAction ?: Action.START, Action.SEEKBACKWARD,
                    timestamp
                )
            }
        }
        return null
    }
}

/**
 * This function Module is only called from the MediaService and nowhere else.
 * It's lifecycle correspond to MediaService
 */
fun playSessionListener(context: Context, player: Player): () -> Unit {
    val scope = CoroutineScope(Dispatchers.IO)
    val settings = SettingsPreferences(context)
    val localLibrary = LocalLibrary.require(context)
    val stockage = Stockage(context)
    val eventQueue: MutableList<PlayerEvent> = mutableListOf()
    val currentlyPlaying = object : PlayTracker {
        override var currentItem: MediaItem? = null
        override var isPlaying: Boolean = false
        override var startAction: Action? = null
        override var startMs: Long = 0L
    }

    val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            super.onPlayWhenReadyChanged(playWhenReady, reason)
            if (playWhenReady) {
//                Log.d(TAG, "pwrSTART")
                val mi = player.currentMediaItem
                if (mi != null) eventQueue.add(PlayerEventStart(mi, player.currentPosition))
                // Playback requested / resumed
            } else {
//                Log.d(TAG, "pwrSTOP")
                eventQueue.add(PlayerEventStop(player.currentPosition))
                // Paused (check reason: e.g., PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            }
        }

        @OptIn(UnstableApi::class)
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            super.onPositionDiscontinuity(oldPosition, newPosition, reason)
            when (reason) {
                Player.DISCONTINUITY_REASON_SEEK -> {
                    when {
                        newPosition.mediaItemIndex > oldPosition.mediaItemIndex -> {
//                            Log.d(TAG, "pdcSKIP")
                            val mi = newPosition.mediaItem
                            if (mi != null) eventQueue.add(PlayerEventSkip(mi, oldPosition.positionMs, newPosition.positionMs))
                        }
                        newPosition.mediaItemIndex < oldPosition.mediaItemIndex -> {
//                            Log.d(TAG, "pdcPREV")
                            val mi = newPosition.mediaItem
                            if (mi != null) eventQueue.add(PlayerEventPrev(mi, oldPosition.positionMs, newPosition.positionMs))
                        }
                        else -> {
                            if (oldPosition.positionMs < newPosition.positionMs) {
//                                Log.d(TAG, "pdcSEEKFORARD")
                                val mi = newPosition.mediaItem
                                if (mi != null) eventQueue.add(PlayerEventSeekForward(mi, oldPosition.positionMs, newPosition.positionMs))
                            } else {
//                                Log.d(TAG, "pdcSEEKBACWARD")
                                val mi = newPosition.mediaItem
                                if (mi != null) eventQueue.add(PlayerEventSeekBackward(mi, oldPosition.positionMs, newPosition.positionMs))
                            }
                        }
                    }
//                    Log.d(TAG, "pdcSEEK")
                }
                Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> {
//                    Log.d(TAG, "pdcFOLLOW")
                    val mi = newPosition.mediaItem
                    if (mi != null) eventQueue.add(PlayerEventFollow(mi, oldPosition.positionMs, newPosition.positionMs))
                    // Track ended naturally and moved to next item
                }
                Player.DISCONTINUITY_REASON_REMOVE -> {
//                    Log.d(TAG, "pdcREMOVED") // == STOP
                    eventQueue.add(PlayerEventStop(player.currentPosition))
                }
            }
        }
        override fun onPlaybackStateChanged(playbackState: Int) {
            super.onPlaybackStateChanged(playbackState)
            if (playbackState == Player.STATE_ENDED) {
//                Log.d(TAG, "pwrEND")
                eventQueue.add(PlayerEventEnd(player.currentPosition))
                // The entire queue has finished playing
                player.pause()
                if (player.mediaItemCount != 0) {
                    player.seekTo(0, 0L)
                }
            }
        }
        override fun onEvents(player: Player, events: Player.Events) {
            // Triggered once after a batch of state changes (ideal for updating UI)
            if (events.containsAny(
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY,
                )
            ) {
                val playSessions: MutableList<PlaySession> = mutableListOf()
//                Log.d(TAG, "Event received!")
                for (e in eventQueue) {
                    val playSession = e.apply(currentlyPlaying)
                    Log.d(TAG, playSession.toString())
                    if (playSession != null) {
                        playSessions.add(playSession)
                    }
                }
                eventQueue.clear()

                scope.launch {
                    val httpClient = HttpUrlConnectionAuthClient()
                    val baseUrl = settings.getServerAddress()
//                    val res = httpClient.request("GET", "$baseUrl/api/v1/users/me", jsonBody = null, bearerToken = stockage.charger("auth_token", ""))
                    for (p in playSessions) {
                        val res = httpClient.request(
                            "POST", "$baseUrl/api/v1/metrics/PlaySession",
                            jsonBody = Json.encodeToString(p),
                            bearerToken = stockage.charger("auth_token", "")
                        )
                        Log.d(TAG, res.toString())
                    }
                }
            }
        }
    }
    player.addListener(listener)
    return {
        player.removeListener(listener)
    }
}