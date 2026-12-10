package dev.lefredy.mestounes

import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.entity.ArtistItem
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.registry.entity.TrackWithArtist
import dev.lefredy.mestounes.ui.formatAlbumCount
import dev.lefredy.mestounes.ui.groupArtistTracks
import dev.lefredy.mestounes.ui.shouldShowTrackArtists
import dev.lefredy.mestounes.ui.sortArtistDiscography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistViewLogicTest {

    private fun fakeTrack(
        title: String,
        album: String = "Discovery",
        albumArtist: String = "Daft Punk",
        date: Int? = 2001,
        discNumber: Int = 1,
        trackNumber: Int = 1,
        artists: List<String> = listOf("Daft Punk"),
    ): Track = Track(
        TrackWithArtist(
            track = TrackEntity(
                path = "Music/$albumArtist/$album/d${discNumber}_t${trackNumber}_$title.mp3",
                trackId = null,
                title = title,
                mediaLength = 200_000L,
                album = album,
                albumArtist = albumArtist,
                composer = null,
                date = date,
                trackNumber = trackNumber,
                discNumber = discNumber,
                comment = "",
            ),
            artists = artists.mapIndexed { index, name -> ArtistItem(name = name, index = index.toByte()) },
        )
    )

    @Test
    fun sortArtistDiscography_ordersNewerToOlderWithUndatedLast() {
        val artist = Artist("Daft Punk")
        val albums = listOf(
            Album("Homework", artist, trackCount = 16, date = 1997),
            Album("Unreleased Demos", artist, trackCount = 4, date = null),
            Album("Random Access Memories", artist, trackCount = 13, date = 2013),
            Album("Discovery", artist, trackCount = 14, date = 2001),
        )

        val sorted = sortArtistDiscography(albums)

        assertEquals(
            listOf("Random Access Memories", "Discovery", "Homework", "Unreleased Demos"),
            sorted.map { it.name },
        )
    }

    @Test
    fun groupArtistTracks_preservesAlbumOrderAndSortsByDiscThenTrackNumber() {
        val tracks = listOf(
            fakeTrack("Harder Better", album = "Discovery", discNumber = 2, trackNumber = 1),
            fakeTrack("Aerodynamic", album = "Discovery", discNumber = 1, trackNumber = 2),
            fakeTrack("One More Time", album = "Discovery", discNumber = 1, trackNumber = 1),
            fakeTrack("Contact", album = "RAM", date = 2013, discNumber = 1, trackNumber = 2),
            fakeTrack("Give Life Back to Music", album = "RAM", date = 2013, discNumber = 1, trackNumber = 1),
        )

        val sections = groupArtistTracks(tracks)

        assertEquals(listOf("Discovery", "RAM"), sections.map { it.albumName })
        assertEquals(2, sections[0].discSections.size)
        assertTrue(sections[0].showDiscHeaders)
        assertEquals(
            listOf("One More Time", "Aerodynamic", "Harder Better"),
            sections[0].tracks.map { it.title },
        )
        assertEquals(
            listOf("Give Life Back to Music", "Contact"),
            sections[1].tracks.map { it.title },
        )
    }

    @Test
    fun shouldShowTrackArtists_onlyWhenConcernedArtistIsNotAlone() {
        val soloTrack = fakeTrack("Aerodynamic", artists = listOf("Daft Punk"))
        val soloCaseInsensitive = fakeTrack("Voyager", artists = listOf("daft punk"))
        val collabTrack = fakeTrack("Get Lucky", artists = listOf("Daft Punk", "Pharrell Williams"))
        val differentArtistTrack = fakeTrack("Track", artists = listOf("Justice"))
        val emptyArtistsTrack = fakeTrack("Unknown", artists = emptyList())

        assertFalse(shouldShowTrackArtists(soloTrack, "Daft Punk"))
        assertFalse(shouldShowTrackArtists(soloCaseInsensitive, "Daft Punk"))
        assertTrue(shouldShowTrackArtists(collabTrack, "Daft Punk"))
        assertTrue(shouldShowTrackArtists(differentArtistTrack, "Daft Punk"))
        assertFalse(shouldShowTrackArtists(emptyArtistsTrack, "Daft Punk"))
    }

    @Test
    fun formatAlbumCount_handlesSingularPluralAndZero() {
        assertEquals("0 albums", formatAlbumCount(0))
        assertEquals("1 album", formatAlbumCount(1))
        assertEquals("4 albums", formatAlbumCount(4))
        assertEquals("0 albums", formatAlbumCount(-2))
    }
}
