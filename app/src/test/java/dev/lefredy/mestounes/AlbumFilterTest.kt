package dev.lefredy.mestounes

import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.entity.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

// Test simple pour vérifier qu'on retrouve uniquement les chansons d'un album précis
class AlbumFilterTest {

    // Crée une fausse chanson pour tester sans base de données
    private fun fausseChanson(titre: String, album: String, artisteAlbum: String): Track = Track(
        TrackEntity(
            path = "Music/$artisteAlbum/$album/$titre.mp3",
            trackId = null,
            title = titre,
            mediaLength = 210_000L,
            album = album,
            albumArtist = artisteAlbum,
            composer = null,
            date = 2001,
            trackNumber = 1,
            discNumber = 1,
            comment = "",
        )
    )

    @Test
    fun filtreParAlbum_gardeUniquementLesChansonsDeLAlbum() {
        // On choisit l'album qu'on veut afficher
        val albumVoulu = Album("Discovery", Artist("Daft Punk"))

        // On prépare des chansons qui viennent de plusieurs albums différents
        val toutesLesChansons = listOf(
            fausseChanson("One More Time", "Discovery", "Daft Punk"),
            fausseChanson("Aerodynamic", "Discovery", "Daft Punk"),
            fausseChanson("Get Lucky", "Random Access Memories", "Daft Punk"),
            fausseChanson("Discovery", "Discovery", "Un autre artiste"),
        )

        // On garde seulement les chansons qui ont le même nom d'album et le même artiste
        val chansonsDeLAlbum = toutesLesChansons.filter {
            it.album == albumVoulu.name && it.albumArtist == albumVoulu.albumArtist
        }

        // On vérifie qu'on obtient exactement les 2 chansons du bon album
        assertEquals(2, chansonsDeLAlbum.size)
        assertEquals("One More Time", chansonsDeLAlbum[0].title)
        assertEquals("Aerodynamic", chansonsDeLAlbum[1].title)
    }
}
