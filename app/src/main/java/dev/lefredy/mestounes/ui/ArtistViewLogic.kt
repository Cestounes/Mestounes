package dev.lefredy.mestounes.ui

import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Track

data class ArtistAlbumSection(
    val albumName: String,
    val albumArtistName: String,
    val date: Int?,
    val discSections: List<AlbumDiscSection>,
) {
    val key: String = "$albumArtistName\u0000$albumName"
    val showDiscHeaders: Boolean =
        discSections.size > 1 || (discSections.size == 1 && discSections.first().discNumber > 0)
    val tracks: List<Track> = discSections.flatMap { it.tracks }
}

fun sortArtistDiscography(albums: List<Album>): List<Album> =
    sortAlbums(albums, AlbumSortOption.RELEASE_DATE, SortDirection.Descending)

/**
 * Soft-groups an artist's tracks by their album (preserving incoming album order)
 * and sorts each album's tracks by discNumber then trackNumber.
 */
fun groupArtistTracks(tracks: List<Track>): List<ArtistAlbumSection> {
    if (tracks.isEmpty()) return emptyList()
    return tracks
        .distinctBy { it.path }
        .groupBy { it.albumArtist.name to it.album }
        .entries
        .map { (key, albumTracks) ->
            val (albumArtistName, albumName) = key
            ArtistAlbumSection(
                albumName = albumName,
                albumArtistName = albumArtistName,
                date = albumTracks.mapNotNull { it.date }.maxOrNull(),
                discSections = groupAlbumTracksByDisc(albumTracks),
            )
        }
}

/**
 * Returns true only when the concerned artist is not alone on the track.
 */
fun shouldShowTrackArtists(track: Track, artistName: String): Boolean {
    val distinctNames = track.artists
        .map { it.name.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
    if (distinctNames.isEmpty()) return false
    return !(distinctNames.size == 1 && distinctNames.first().equals(artistName.trim(), ignoreCase = true))
}

fun formatAlbumCount(count: Int): String {
    val safeCount = count.coerceAtLeast(0)
    return if (safeCount == 1) "1 album" else "$safeCount albums"
}
