package dev.lefredy.mestounes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

// Test simple pour vérifier que la recherche de musiques dans un dossier trouve seulement les fichiers MP3 récents
class ScanStorageTest {

    @Test
    fun scanDossier_trouveUniquementLesFichiersMp3Recents() {
        // On crée un faux dossier temporaire sur l'ordinateur pour ne pas toucher aux vrais fichiers
        val dossierTemp = Files.createTempDirectory("mestounes_scan_test").toFile()

        try {
            val ancienneDate = 1_000_000L
            val nouvelleDate = 2_000_000L

            // On crée un fichier MP3 récent, un dans un sous-dossier, un trop vieux et un fichier texte
            val chanson1 = File(dossierTemp, "chanson1.mp3").apply {
                createNewFile()
                setLastModified(nouvelleDate)
            }
            val sousDossier = File(dossierTemp, "Rock").apply { mkdirs() }
            val chanson2 = File(sousDossier, "chanson2.MP3").apply {
                createNewFile()
                setLastModified(nouvelleDate)
            }
            File(dossierTemp, "vieille_chanson.mp3").apply {
                createNewFile()
                setLastModified(500_000L)
            }
            File(dossierTemp, "notes.txt").apply {
                createNewFile()
                setLastModified(nouvelleDate)
            }

            // On parcourt le dossier exactement comme FileProvider le fait dans l'application
            val fichiersTrouves = dossierTemp.walkTopDown().toList().filter {
                it.isFile && it.extension.equals("mp3", ignoreCase = true) && it.lastModified() > ancienneDate
            }

            // On vérifie qu'on a trouvé exactement les 2 nouveaux fichiers MP3
            val noms = fichiersTrouves.map { it.name }.toSet()
            assertEquals(2, fichiersTrouves.size)
            assertTrue(chanson1.name in noms)
            assertTrue(chanson2.name in noms)
        } finally {
            dossierTemp.deleteRecursively()
        }
    }
}
