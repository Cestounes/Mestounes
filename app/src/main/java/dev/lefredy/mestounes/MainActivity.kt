package dev.lefredy.mestounes

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.lefredy.mestounes.modules.FileProvider
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.ui.MainView

class MainActivity : ComponentActivity() {

    private var mediaPlayer: MediaPlayer? = null
    private var localLibrary: LocalLibrary? = null
    private var fileProvider: FileProvider? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controller: MediaController?
        get() = if (controllerFuture?.isDone == true) controllerFuture?.get() else null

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
            if (isGranted && !hasScannedOnStartup) {
                hasScannedOnStartup = true
                fileProvider?.onStartup()
            }
        }

    private fun checkAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onStart() {
        super.onStart()
        Log.d("MainActivity", "onStart called")

        mediaPlayer = MediaPlayer.require()
        localLibrary = LocalLibrary.require(applicationContext)
        fileProvider = FileProvider.require(applicationContext)

        val sessionToken = SessionToken(this, ComponentName(this, MediaService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d("MainActivity", "onCreate called")

        localLibrary = LocalLibrary.require(applicationContext)
        fileProvider = FileProvider.require(applicationContext)

        // Au lancement de l'application, demande l'autorisation de lire les musiques si on ne l'a pas encore
        if (checkAudioPermission()) {
            if (!hasScannedOnStartup) {
                hasScannedOnStartup = true
                fileProvider?.onStartup()
            }
        } else {
            requestAudioPermissionLauncher.launch(audioPermission)
        }

        enableEdgeToEdge()
        setContent { MainView() }
    }

    override fun onStop() {
        Log.d("MainActivity", "onStop called")
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onStop()
    }

    override fun onDestroy() {
        Log.d("MainActivity", "onDestroy called")
        mediaPlayer?.purgeListeners()
        super.onDestroy()
    }
}
