package dev.lefredy.mestounes

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.entity.ArtistItem
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.registry.entity.TrackWithArtist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class MediaPlayerQueueTest {

    private class FakePlayerController {
        val items = mutableListOf<MediaItem>()
        var currentIndex = 0
        var prepareCalls = 0
        var pauseCalls = 0
        var setMediaItemsCalls = 0
        var seekCalls = 0
        private val listeners = mutableListOf<Player.Listener>()

        val player: Player = Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "addListener" -> {
                    listeners.add(args[0] as Player.Listener)
                    null
                }
                "removeListener" -> {
                    listeners.remove(args[0] as Player.Listener)
                    null
                }
                "getMediaItemCount" -> items.size
                "getCurrentMediaItemIndex" -> if (items.isEmpty()) 0 else currentIndex
                "getMediaItemAt" -> items[args[0] as Int]
                "setMediaItems" -> {
                    @Suppress("UNCHECKED_CAST")
                    val list = args[0] as List<MediaItem>
                    items.clear()
                    items.addAll(list)
                    currentIndex = if (args.size >= 2) args[1] as Int else 0
                    setMediaItemsCalls++
                    null
                }
                "addMediaItems" -> {
                    if (args.size == 1) {
                        @Suppress("UNCHECKED_CAST")
                        items.addAll(args[0] as List<MediaItem>)
                    } else {
                        val index = args[0] as Int
                        @Suppress("UNCHECKED_CAST")
                        items.addAll(index, args[1] as List<MediaItem>)
                        if (items.size > 0 && index <= currentIndex) {
                            currentIndex += (args[1] as List<*>).size
                        }
                    }
                    null
                }
                "removeMediaItem" -> {
                    val index = args[0] as Int
                    items.removeAt(index)
                    if (items.isEmpty()) {
                        currentIndex = 0
                    } else if (currentIndex >= items.size) {
                        currentIndex = items.lastIndex
                    } else if (index < currentIndex) {
                        currentIndex--
                    }
                    null
                }
                "moveMediaItem" -> {
                    val from = args[0] as Int
                    val to = args[1] as Int
                    val moved = items.removeAt(from)
                    items.add(to, moved)
                    currentIndex = when {
                        currentIndex == from -> to
                        from < currentIndex && to >= currentIndex -> currentIndex - 1
                        from > currentIndex && to <= currentIndex -> currentIndex + 1
                        else -> currentIndex
                    }
                    null
                }
                "clearMediaItems" -> {
                    items.clear()
                    currentIndex = 0
                    null
                }
                "seekTo" -> {
                    if (args.size == 2) {
                        currentIndex = args[0] as Int
                    }
                    seekCalls++
                    null
                }
                "prepare" -> {
                    prepareCalls++
                    null
                }
                "pause" -> {
                    pauseCalls++
                    null
                }
                "play" -> null
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    else -> null
                }
            }
        } as Player
    }

    private fun fakeTrack(name: String): Track = Track(
        TrackWithArtist(
            track = TrackEntity(
                path = "Music/$name.mp3",
                trackId = null,
                title = name,
                mediaLength = 200_000L,
                album = "Album",
                albumArtist = "Artist",
                composer = null,
                date = 2024,
                trackNumber = 1,
                discNumber = 1,
                comment = "",
            ),
            artists = listOf(ArtistItem("Artist", 0)),
        )
    )

    private fun createTestPlayer(
        tracks: List<Track>,
        droppedPaths: Set<String> = emptySet(),
    ): Pair<MediaPlayer, FakePlayerController> {
        val controller = FakePlayerController()
        val tracksByPath = tracks.associateBy { it.path }.toMutableMap()
        val mediaPlayer = MediaPlayer().apply {
            mainDispatcher = Dispatchers.Unconfined
            ioDispatcher = Dispatchers.Unconfined
            mediaItemBuilder = { track ->
                tracksByPath[track.path] = track
                if (track.path in droppedPaths) null
                else MediaItem.Builder().setMediaId(track.path).build()
            }
            trackExtractor = { item -> tracksByPath[item.mediaId] }
        }
        mediaPlayer.init(controller.player)
        return mediaPlayer to controller
    }

    @Test
    fun addToQueue_appendsToEndAndInvalidatesOrigin() = runBlocking {
        val a = fakeTrack("A")
        val b = fakeTrack("B")
        val c = fakeTrack("C")
        val (mediaPlayer, controller) = createTestPlayer(listOf(a, b, c))

        assertEquals(MediaPlayer.OK, mediaPlayer.loadQueue(listOf(a, b), at = 0, ms = 0L, origin = "TrackList@all"))
        assertEquals(listOf("A", "B"), mediaPlayer.queue.map { it.title })
        assertEquals("TrackList@all#2", mediaPlayer.queueOrigin)

        assertEquals(MediaPlayer.OK, mediaPlayer.addToQueue(c))
        assertEquals(listOf("A", "B", "C"), mediaPlayer.queue.map { it.title })
        assertEquals(0, mediaPlayer.currentIndex)
        assertEquals("custom", mediaPlayer.queueOrigin)
        assertEquals(1, controller.prepareCalls) // did not interrupt current playback
    }

    @Test
    fun addToQueue_onEmptyQueueInitializesAndPrepares() = runBlocking {
        val a = fakeTrack("A")
        val (mediaPlayer, controller) = createTestPlayer(listOf(a))

        assertEquals(MediaPlayer.OK, mediaPlayer.addToQueue(a))
        assertEquals(listOf("A"), mediaPlayer.queue.map { it.title })
        assertEquals(0, mediaPlayer.currentIndex)
        assertEquals(1, controller.prepareCalls)
    }

    @Test
    fun playNext_insertsRightAfterCurrentTrack() = runBlocking {
        val a = fakeTrack("A")
        val b = fakeTrack("B")
        val c = fakeTrack("C")
        val d = fakeTrack("D")
        val (mediaPlayer, _) = createTestPlayer(listOf(a, b, c, d))

        mediaPlayer.loadQueue(listOf(a, b, c), at = 1, ms = 0L, origin = "Album@X")
        assertEquals(1, mediaPlayer.currentIndex)

        assertEquals(MediaPlayer.OK, mediaPlayer.playNext(d))
        assertEquals(listOf("A", "B", "D", "C"), mediaPlayer.queue.map { it.title })
        assertEquals(1, mediaPlayer.currentIndex)
        assertEquals("custom", mediaPlayer.queueOrigin)
    }

    @Test
    fun playNext_multipleTracksPreservesBatchOrder() = runBlocking {
        val a = fakeTrack("A")
        val b = fakeTrack("B")
        val x = fakeTrack("X")
        val y = fakeTrack("Y")
        val (mediaPlayer, _) = createTestPlayer(listOf(a, b, x, y))

        mediaPlayer.loadQueue(listOf(a, b), at = 0, ms = 0L, origin = "Album@X")
        assertEquals(MediaPlayer.OK, mediaPlayer.playNext(listOf(x, y)))

        assertEquals(listOf("A", "X", "Y", "B"), mediaPlayer.queue.map { it.title })
    }

    @Test
    fun queueEditing_removeMoveJumpAndClearWorkWithBoundsChecks() = runBlocking {
        val a = fakeTrack("A")
        val b = fakeTrack("B")
        val c = fakeTrack("C")
        val (mediaPlayer, _) = createTestPlayer(listOf(a, b, c))

        mediaPlayer.loadQueue(listOf(a, b, c), at = 0, ms = 0L, origin = "Album@X")

        // Move C (index 2) to index 1 -> A, C, B
        assertEquals(MediaPlayer.OK, mediaPlayer.moveQueueItem(2, 1))
        assertEquals(listOf("A", "C", "B"), mediaPlayer.queue.map { it.title })
        assertEquals(MediaPlayer.OUT_OF_BOUNDS, mediaPlayer.moveQueueItem(-1, 1))

        // Jump to index 2 (B)
        assertEquals(MediaPlayer.OK, mediaPlayer.jumpToQueueIndex(2))
        assertEquals(2, mediaPlayer.currentIndex)
        assertEquals(MediaPlayer.OUT_OF_BOUNDS, mediaPlayer.jumpToQueueIndex(99))

        // Remove C (index 1) -> A, B (currentIndex shifts 2 -> 1)
        assertEquals(MediaPlayer.OK, mediaPlayer.removeFromQueue(1))
        assertEquals(listOf("A", "B"), mediaPlayer.queue.map { it.title })
        assertEquals(1, mediaPlayer.currentIndex)
        assertEquals(MediaPlayer.OUT_OF_BOUNDS, mediaPlayer.removeFromQueue(5))

        // Clear
        assertEquals(MediaPlayer.OK, mediaPlayer.clearQueue())
        assertTrue(mediaPlayer.queue.isEmpty())
        assertEquals(-1, mediaPlayer.currentIndex)
    }

    @Test
    fun queueOperations_handleUninitializedAndEmptyInputs() = runBlocking {
        val a = fakeTrack("A")
        val uninitialized = MediaPlayer().apply {
            mainDispatcher = Dispatchers.Unconfined
            ioDispatcher = Dispatchers.Unconfined
        }

        assertEquals(MediaPlayer.NOT_INITIALIZED, uninitialized.addToQueue(a))
        assertEquals(MediaPlayer.NOT_INITIALIZED, uninitialized.playNext(a))
        assertEquals(MediaPlayer.NOT_INITIALIZED, uninitialized.removeFromQueue(0))
        assertEquals(MediaPlayer.NOT_INITIALIZED, uninitialized.moveQueueItem(0, 1))
        assertEquals(MediaPlayer.NOT_INITIALIZED, uninitialized.jumpToQueueIndex(0))
        assertEquals(MediaPlayer.NOT_INITIALIZED, uninitialized.clearQueue())

        val (mediaPlayer, _) = createTestPlayer(listOf(a), droppedPaths = setOf(a.path))
        assertEquals(MediaPlayer.EMPTY_QUEUE, mediaPlayer.addToQueue(emptyList()))
        assertEquals(MediaPlayer.EMPTY_QUEUE, mediaPlayer.playNext(emptyList()))
        assertEquals(MediaPlayer.EMPTY_QUEUE, mediaPlayer.addToQueue(a))
    }

    @Test
    fun loadQueue_fastPathSkippedAfterQueueMutation() = runBlocking {
        val a = fakeTrack("A")
        val b = fakeTrack("B")
        val c = fakeTrack("C")
        val (mediaPlayer, controller) = createTestPlayer(listOf(a, b, c))

        mediaPlayer.loadQueue(listOf(a, b), at = 0, ms = 0L, origin = "TrackList@all")
        assertEquals(1, controller.setMediaItemsCalls)

        // Same origin hits fast path (seek only, no setMediaItems)
        mediaPlayer.loadQueue(listOf(a, b), at = 1, ms = 0L, origin = "TrackList@all")
        assertEquals(1, controller.setMediaItemsCalls)
        assertEquals(1, controller.seekCalls)

        // Mutating queue resets origin -> next loadQueue rebuilds queue
        mediaPlayer.addToQueue(c)
        mediaPlayer.loadQueue(listOf(a, b), at = 0, ms = 0L, origin = "TrackList@all")
        assertEquals(2, controller.setMediaItemsCalls)
    }
}
