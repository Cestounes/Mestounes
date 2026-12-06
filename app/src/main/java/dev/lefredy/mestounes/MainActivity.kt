package dev.lefredy.mestounes

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.lefredy.mestounes.modules.AuthManager
import dev.lefredy.mestounes.modules.DistantSource
import dev.lefredy.mestounes.modules.FileProvider
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.ui.MainView
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import dev.lefredy.mestounes.viewModel.LocalMusicViewModel

class MainActivity : ComponentActivity() {

    private var mediaPlayer: MediaPlayer? = null
    private var localLibrary: LocalLibrary? = null
    private var fileProvider: FileProvider? = null
    private var distantSource: DistantSource? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controller: MediaController?
        get() = if (controllerFuture?.isDone == true) controllerFuture?.get() else null

    // Permet de savoir si on a le droit de lire les musiques et quand afficher le message d'explication
    private var hasAudioPermission by mutableStateOf(false)
    private var showPermissionDialog by mutableStateOf(false)
    private var isPermanentlyDenied by mutableStateOf(false)
    private var hasScannedOnStartup = false

    // Choisit la bonne autorisation à demander selon la version du téléphone (récents vs anciens Android)
    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    // Ouvre la fenêtre du téléphone pour demander l'autorisation et récupère la réponse de l'utilisateur
    private val requestAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            updatePermissionState(isGranted)
            if (!isGranted) {
                // Vérifie si l'utilisateur a bloqué la demande pour de bon (il faudra alors passer par les réglages)
                isPermanentlyDenied = !shouldShowRequestPermissionRationale(audioPermission)
                showPermissionDialog = true
            }
        }

    private fun checkAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Si l'autorisation change, on efface l'ancienne liste vide et on lance la recherche des musiques si c'est accepté
    private fun updatePermissionState(granted: Boolean) {
        if (granted != hasAudioPermission) {
            hasAudioPermission = granted
        }
        if (granted) {
            showPermissionDialog = false
            isPermanentlyDenied = false
            if (!hasScannedOnStartup) {
                hasScannedOnStartup = true
                fileProvider?.onStartup()
            }
        }
    }

    // Ouvre directement la page de réglages de l'application sur le téléphone
    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }

    override fun onStart() {
        super.onStart()
        Log.d("MainActivity", "onStart called")

        mediaPlayer = MediaPlayer.require()
        localLibrary = LocalLibrary.require(applicationContext)
        fileProvider = FileProvider.require(applicationContext)
        distantSource = DistantSource.require(applicationContext)

        val sessionToken = SessionToken(this, ComponentName(this, MediaService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d("MainActivity", "onCreate called")

        localLibrary = LocalLibrary.require(applicationContext)
        fileProvider = FileProvider.require(applicationContext)
        val authManager = AuthManager.require(applicationContext)
        if (authManager.session.value.isLoggedIn) {
            DistantSource.require(applicationContext).onStartup()
        }

        // Au lancement de l'application, demande l'autorisation de lire les musiques si on ne l'a pas encore
        if (!checkAudioPermission()) {
            requestAudioPermissionLauncher.launch(audioPermission)
        }

        enableEdgeToEdge()
        setContent {
            MainView()
            // Affiche un message simple pour expliquer pourquoi l'appli a besoin d'accéder aux musiques et proposer de réessayer ou d'ouvrir les réglages
            if (showPermissionDialog && !hasAudioPermission) {
                PremierKotlinAppTheme {
                    AlertDialog(
                        onDismissRequest = { showPermissionDialog = false },
                        title = { Text("Audio Permission Required") },
                        text = {
                            Text(
                                if (isPermanentlyDenied) {
                                    "Audio access was permanently denied. Please enable it in app settings so Mestounes can scan and display your music files."
                                } else {
                                    "Mestounes needs permission to read audio files on your device to scan your music library."
                                }
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showPermissionDialog = false
                                if (isPermanentlyDenied) {
                                    openAppSettings()
                                } else {
                                    requestAudioPermissionLauncher.launch(audioPermission)
                                }
                            }) {
                                Text(if (isPermanentlyDenied) "Open Settings" else "Retry")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showPermissionDialog = false
                                if (!isPermanentlyDenied) {
                                    openAppSettings()
                                }
                            }) {
                                Text(if (isPermanentlyDenied) "Cancel" else "Open Settings")
                            }
                        }
                    )
                }
            }
        }
    }

    // Vérifie à nouveau l'autorisation quand l'utilisateur revient sur l'appli (par exemple après être allé dans les réglages)
    override fun onResume() {
        super.onResume()
        updatePermissionState(checkAudioPermission())
    }

    override fun onStop() {
        Log.d("MainActivity", "onStop called")
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onStop()
    }

    override fun onDestroy() {
        Log.d("MainActivity", "onDestroy called")
//        mediaPlayer?.purgeListeners()
        super.onDestroy()
    }
}