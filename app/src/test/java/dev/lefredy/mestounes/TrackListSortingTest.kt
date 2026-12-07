package dev.lefredy.mestounes

import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.ui.SortDirection
import dev.lefredy.mestounes.ui.TrackSortOption
import dev.lefredy.mestounes.ui.sortAndGroupTracks
import org.junit.Assert.assertEquals
import org.junit.Test

// Test simple pour vérifier que le classement des chansons fonctionne bien
class TrackListSortingTest {

    // Crée une fausse chanson juste pour le test (sans avoir besoin de vrais fichiers sur le téléphone)
    private fun fausseChanson(titre: String): Track = Track(
        TrackEntity(
            path = "Music/$titre.mp3",
            trackId = null,
            title = titre,
            mediaLength = 200_000L,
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
    fun classementAlphabetique_rangeEtGroupeLesChansons() {
        // On prépare une petite liste de chansons dans le désordre
        val chansons = listOf(
            fausseChanson("Zelda"),
            fausseChanson("Around the World"),
            fausseChanson("Aerodynamic"),
        )

        // On demande de trier les chansons de A à Z
        val groupes = sortAndGroupTracks(
            tracks = chansons,
            sortOption = TrackSortOption.Alphabetical,
            direction = SortDirection.Ascending,
        )

        // On vérifie qu'il y a bien 2 groupes : la lettre A et la lettre Z
        assertEquals(2, groupes.size)
        assertEquals("A", groupes[0].header)
        assertEquals("Z", groupes[1].header)

        // On vérifie que les chansons en A sont dans le bon ordre
        assertEquals("Aerodynamic", groupes[0].tracks[0].title)
        assertEquals("Around the World", groupes[0].tracks[1].title)

        // On vérifie que la chanson en Z est bien dans le groupe Z
        assertEquals("Zelda", groupes[1].tracks[0].title)
    }
}
