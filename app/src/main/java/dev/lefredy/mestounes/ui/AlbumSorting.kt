package dev.lefredy.mestounes.ui

import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.Track

enum class AlbumViewMode(val label: String) {
    CLASSIC_LIST("List"),
    SMALL_GRID("Small grid"),
    BIG_GRID("Big grid"),
    ARTIST_CAROUSEL("Artist carousel"),
}

enum class AlbumSortOption(val label: String) {
    NAME("Name"),
    ARTIST("Artist"),
    RELEASE_DATE("Release date"),
}

data class ArtistAlbumCarousel(
    val artist: Artist,
    val albums: List<Album>,
)

data class AlbumDiscSection(
    val discNumber: Int,
    val tracks: List<Track>,
)

fun albumKey(album: Album): String = "${album.albumArtist.name}\u0000${album.name}"

fun formatTrackCount(count: Int): String {
    val safeCount = count.coerceAtLeast(0)
    return if (safeCount == 1) "1 track" else "$safeCount tracks"
}

fun formatDiscCount(count: Int): String {
    val safeCount = count.coerceAtLeast(0)
    return if (safeCount == 1) "1 disc" else "$safeCount discs"
}

fun sortAlbums(
    albums: List<Album>,
    sortBy: AlbumSortOption,
    direction: SortDirection,
): List<Album> {
    val unique = albums.distinctBy(::albumKey)
    val baseComparator: Comparator<Album> = when (sortBy) {
        AlbumSortOption.NAME -> compareBy<Album>(
            { it.name.lowercase() },
            { it.albumArtist.name.lowercase() },
        )
        AlbumSortOption.ARTIST -> compareBy<Album>(
            { it.albumArtist.name.lowercase() },
            { it.name.lowercase() },
        )
        AlbumSortOption.RELEASE_DATE -> {
            val datedComparator = compareBy<Album>(
                { it.date ?: Int.MAX_VALUE },
                { it.name.lowercase() },
                { it.albumArtist.name.lowercase() },
            )
            return when (direction) {
                SortDirection.Ascending -> unique.sortedWith(datedComparator)
                SortDirection.Descending -> {
                    val (withDate, withoutDate) = unique.partition { it.date != null }
                    val sortedDated = withDate.sortedWith(
                        compareByDescending<Album> { it.date }
                            .thenBy { it.name.lowercase() }
                            .thenBy { it.albumArtist.name.lowercase() }
                    )
                    val sortedUndated = withoutDate.sortedWith(
                        compareBy<Album>({ it.name.lowercase() }, { it.albumArtist.name.lowercase() })
                    )
                    sortedDated + sortedUndated
                }
            }
        }
    }

    return when (direction) {
        SortDirection.Ascending -> unique.sortedWith(baseComparator)
        SortDirection.Descending -> unique.sortedWith(baseComparator.reversed())
    }
}

fun groupAlbumsByArtist(albums: List<Album>): List<ArtistAlbumCarousel> {
    val unique = albums.distinctBy(::albumKey)
    return unique
        .groupBy { it.albumArtist }
        .entries
        .sortedBy { it.key.name.lowercase() }
        .map { (artist, artistAlbums) ->
            ArtistAlbumCarousel(
                artist = artist,
                albums = sortAlbums(artistAlbums, AlbumSortOption.RELEASE_DATE, SortDirection.Ascending),
            )
        }
}

fun groupAlbumTracksByDisc(tracks: List<Track>): List<AlbumDiscSection> {
    if (tracks.isEmpty()) return emptyList()
    val sorted = tracks
        .distinctBy { it.path }
        .sortedWith(
            compareBy<Track>(
                { it.discNumber },
                { it.trackNumber },
                { it.title.lowercase() },
            )
        )
    return sorted
        .groupBy { it.discNumber }
        .entries
        .map { (discNumber, discTracks) ->
            AlbumDiscSection(discNumber = discNumber, tracks = discTracks)
        }
}

fun countAlbumDiscs(tracks: List<Track>): Int {
    if (tracks.isEmpty()) return 0
    val positiveDiscs = tracks.map { it.discNumber }.filter { it > 0 }.distinct()
    return if (positiveDiscs.isNotEmpty()) positiveDiscs.size else 1
}
