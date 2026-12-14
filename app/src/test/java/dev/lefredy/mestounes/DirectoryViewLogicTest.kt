package dev.lefredy.mestounes

import dev.lefredy.mestounes.core.Directory
import dev.lefredy.mestounes.core.FavoriteType
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.ui.formatDirectoryDisplayPath
import dev.lefredy.mestounes.ui.sortDirectoryTracks
import dev.lefredy.mestounes.ui.trackFilename
import org.junit.Assert.assertEquals
import org.junit.Test

class DirectoryViewLogicTest {

    private fun fakeTrack(path: String, title: String = "Ignored Title"): Track = Track(
        TrackEntity(
            path = path,
            trackId = null,
            title = title,
            mediaLength = 180_000L,
            album = "Album",
            albumArtist = "Artist",
            composer = null,
            date = 2024,
            trackNumber = 1,
            discNumber = 1,
            comment = "",
        )
    )

    @Test
    fun sortDirectoryTracks_sortsAlphabeticallyByFilenameCaseInsensitively() {
        val tracks = listOf(
            fakeTrack("Rock/b_track.mp3", title = "AAA"),
            fakeTrack("Rock/A_track.mp3", title = "ZZZ"),
            fakeTrack("Rock/01 - intro.mp3", title = "Middle"),
        )

        val sorted = sortDirectoryTracks(tracks)
        assertEquals(
            listOf("01 - intro.mp3", "A_track.mp3", "b_track.mp3"),
            sorted.map(::trackFilename),
        )
    }

    @Test
    fun formatDirectoryDisplayPath_handlesNestedAndRootPaths() {
        assertEquals("/", formatDirectoryDisplayPath(""))
        assertEquals("/", formatDirectoryDisplayPath("   "))
        assertEquals("/", formatDirectoryDisplayPath("/"))
        assertEquals("Music/Daft Punk/Discovery", formatDirectoryDisplayPath("Music/Daft Punk/Discovery/"))
        assertEquals("Rock", formatDirectoryDisplayPath("Rock"))
    }

    @Test
    fun directoryFavoriteRef_mapsRootAndNestedDirectoriesCleanly() {
        val root = Directory("")
        val blank = Directory("   ")
        val nested = Directory("Music/Daft Punk/")

        assertEquals(FavoriteType.DIRECTORY, root.favoriteType)
        assertEquals("/", root.favoriteRef)
        assertEquals("/", blank.favoriteRef)
        assertEquals("Music/Daft Punk/", nested.favoriteRef)

        assertEquals("", Directory.decodeFavoriteRef(root.favoriteRef))
        assertEquals("Music/Daft Punk/", Directory.decodeFavoriteRef(nested.favoriteRef))
    }
}
