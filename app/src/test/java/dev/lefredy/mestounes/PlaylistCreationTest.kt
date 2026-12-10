package dev.lefredy.mestounes

import dev.lefredy.mestounes.core.Playlist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.entity.PlaylistEntity
import dev.lefredy.mestounes.registry.entity.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Test simple pour vérifier la création d'une playlist avec ses chansons
class PlaylistCreationTest {

    // Crée une fausse chanson pour tester sans lire de fichier audio
    private fun fausseChanson(titre: String): Track = Track(
        TrackEntity(
            path = "Music/$titre.mp3",
            trackId = null,
            title = titre,
            mediaLength = 180_000L,
            album = "Album Test",
            albumArtist = "Artiste Test",
            composer = null,
            date = 2024,
            trackNumber = 1,
            discNumber = 1,
            comment = "",
        )
    )

    @Test
    fun creationPlaylist_conserveNomEtChansons() {
        val chanson1 = fausseChanson("Chanson 1")
        val chanson2 = fausseChanson("Chanson 2")

        // On crée une nouvelle playlist locale avec deux chansons dedans
        val playlist = Playlist(
            PlaylistEntity(
                id = null,
                name = "Mes Préférées",
                owned = true,
                playlistRef = null,
                updatedAt = 1_000L,
                deleted = false,
            )
        ).apply {
            tracks = mutableListOf(chanson1, chanson2)
        }

        // On vérifie que la playlist garde bien son nom, qu'elle nous appartient et qu'elle a 2 chansons
        assertEquals("Mes Préférées", playlist.name)
        assertTrue(playlist.owned)
        assertFalse(playlist.deleted)
        assertNull(playlist.playlistRef)
        assertEquals(2, playlist.tracks?.size)
        assertEquals("Chanson 1", playlist.tracks?.get(0)?.title)
        assertEquals("Chanson 2", playlist.tracks?.get(1)?.title)

        // On vérifie que la conversion pour la sauvegarde garde aussi les bonnes infos
        val copiePourSauvegarde = playlist.toPlaylistEntity()
        assertEquals("Mes Préférées", copiePourSauvegarde.name)
        assertTrue(copiePourSauvegarde.owned)
    }
}
