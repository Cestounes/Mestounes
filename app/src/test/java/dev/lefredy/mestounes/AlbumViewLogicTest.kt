package dev.lefredy.mestounes

import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.ui.AlbumSortOption
import dev.lefredy.mestounes.ui.SortDirection
import dev.lefredy.mestounes.ui.countAlbumDiscs
import dev.lefredy.mestounes.ui.formatDiscCount
import dev.lefredy.mestounes.ui.formatTrackCount
import dev.lefredy.mestounes.ui.groupAlbumTracksByDisc
import dev.lefredy.mestounes.ui.groupAlbumsByArtist
import dev.lefredy.mestounes.ui.sortAlbums
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumViewLogicTest {

    private fun fakeTrack(
        path: String,
        title: String,
        trackNumber: Int,
        discNumber: Int,
    ): Track = Track(
        TrackEntity(
            path = path,
            trackId = null,
            title = title,
            mediaLength = 200_000L,
            album = "Discovery",
            albumArtist = "Daft Punk",
            composer = null,
            date = 2001,
            trackNumber = trackNumber,
            discNumber = discNumber,
            comment = "",
        )
    )

    @Test
    fun sortAlbums_sortsByNameAndArtistAscAndDescAndDeduplicates() {
        val albums = listOf(
            Album("Random Access Memories", Artist("Daft Punk"), trackCount = 13, date = 2013),
            Album("Discovery", Artist("Daft Punk"), trackCount = 14, date = 2001),
            Album("Discovery", Artist("Daft Punk"), trackCount = 14, date = 2001),
            Album("Animals", Artist("Pink Floyd"), trackCount = 5, date = 1977),
        )

        val byNameAsc = sortAlbums(albums, AlbumSortOption.NAME, SortDirection.Ascending)
        assertEquals(listOf("Animals", "Discovery", "Random Access Memories"), byNameAsc.map { it.name })

        val byNameDesc = sortAlbums(albums, AlbumSortOption.NAME, SortDirection.Descending)
        assertEquals(listOf("Random Access Memories", "Discovery", "Animals"), byNameDesc.map { it.name })

        val byArtistAsc = sortAlbums(albums, AlbumSortOption.ARTIST, SortDirection.Ascending)
        assertEquals(listOf("Daft Punk", "Daft Punk", "Pink Floyd"), byArtistAsc.map { it.albumArtist.name })
        assertEquals(listOf("Discovery", "Random Access Memories", "Animals"), byArtistAsc.map { it.name })

        val byArtistDesc = sortAlbums(albums, AlbumSortOption.ARTIST, SortDirection.Descending)
        assertEquals(listOf("Pink Floyd", "Daft Punk", "Daft Punk"), byArtistDesc.map { it.albumArtist.name })
    }

    @Test
    fun sortAlbums_byReleaseDateKeepsUndatedLastInBothDirections() {
        val albums = listOf(
            Album("Untitled", Artist("Local"), trackCount = 0, date = null),
            Album("Discovery", Artist("Daft Punk"), trackCount = 0, date = 2001),
            Album("Kind of Blue", Artist("Miles Davis"), trackCount = 0, date = 1959),
            Album("Random Access Memories", Artist("Daft Punk"), trackCount = 0, date = 2013),
        )

        val asc = sortAlbums(albums, AlbumSortOption.RELEASE_DATE, SortDirection.Ascending)
        assertEquals(
            listOf("Kind of Blue", "Discovery", "Random Access Memories", "Untitled"),
            asc.map { it.name },
        )

        val desc = sortAlbums(albums, AlbumSortOption.RELEASE_DATE, SortDirection.Descending)
        assertEquals(
            listOf("Random Access Memories", "Discovery", "Kind of Blue", "Untitled"),
            desc.map { it.name },
        )
    }

    @Test
    fun groupAlbumsByArtist_groupsAndOrdersArtistsAndTheirAlbums() {
        val albums = listOf(
            Album("The Wall", Artist("Pink Floyd"), trackCount = 0, date = 1979),
            Album("Random Access Memories", Artist("Daft Punk"), trackCount = 0, date = 2013),
            Album("Discovery", Artist("Daft Punk"), trackCount = 0, date = 2001),
            Album("Dark Side", Artist("Pink Floyd"), trackCount = 0, date = 1973),
        )

        val carousels = groupAlbumsByArtist(albums)
        assertEquals(listOf("Daft Punk", "Pink Floyd"), carousels.map { it.artist.name })
        assertEquals(listOf("Discovery", "Random Access Memories"), carousels[0].albums.map { it.name })
        assertEquals(listOf("Dark Side", "The Wall"), carousels[1].albums.map { it.name })
    }

    @Test
    fun groupAlbumTracksByDisc_ordersByDiscThenTrackNumber() {
        val tracks = listOf(
            fakeTrack("d2t1.mp3", "Disc 2 Track 1", trackNumber = 1, discNumber = 2),
            fakeTrack("d1t2.mp3", "Disc 1 Track 2", trackNumber = 2, discNumber = 1),
            fakeTrack("d2t2.mp3", "Disc 2 Track 2", trackNumber = 2, discNumber = 2),
            fakeTrack("d1t1.mp3", "Disc 1 Track 1", trackNumber = 1, discNumber = 1),
        )

        val sections = groupAlbumTracksByDisc(tracks)
        assertEquals(listOf(1, 2), sections.map { it.discNumber })
        assertEquals(listOf("Disc 1 Track 1", "Disc 1 Track 2"), sections[0].tracks.map { it.title })
        assertEquals(listOf("Disc 2 Track 1", "Disc 2 Track 2"), sections[1].tracks.map { it.title })
        assertEquals(2, countAlbumDiscs(tracks))
    }

    @Test
    fun countAlbumDiscsAndFormatters_handleEdgeCases() {
        assertEquals(0, countAlbumDiscs(emptyList()))
        assertEquals(
            1,
            countAlbumDiscs(listOf(fakeTrack("a.mp3", "A", trackNumber = 1, discNumber = 0))),
        )
        assertEquals("0 tracks", formatTrackCount(-2))
        assertEquals("1 track", formatTrackCount(1))
        assertEquals("5 tracks", formatTrackCount(5))
        assertEquals("1 disc", formatDiscCount(1))
        assertEquals("2 discs", formatDiscCount(2))
    }
}
