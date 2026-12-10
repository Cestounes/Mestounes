package dev.lefredy.mestounes

import android.util.Log
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dev.lefredy.mestounes.modules.DistantSource
import dev.lefredy.mestounes.modules.FileProvider
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.modules.playSessionListener
import dev.lefredy.mestounes.registry.LocalLibrary


class MediaService : MediaSessionService() {
    private var exoPlayer: ExoPlayer? = null
    private var mediaPlayerCleanup: () -> Unit = {}
    private var playSessionListenerCleanup: () -> Unit = {}
    private var mediaSession: MediaSession? = null
    private var localLibrary: LocalLibrary? = null
    private var fileProvider: FileProvider? = null
    private var distantSource: DistantSource? = null

    override fun onCreate() {

        Log.d("MediaService", "onCreate called")

        localLibrary = LocalLibrary.require(applicationContext)
        fileProvider = FileProvider.require(applicationContext)
        distantSource = DistantSource.require(applicationContext)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        super.onCreate()
        val player = ExoPlayer
            .Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(applicationContext)
                    .setDataSourceFactory(
                        DefaultDataSource.Factory(
                            applicationContext,
                            distantSource!!.createDynamicDataSourceFactory()
                        )
                    )
            )
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true) // 'true' handles audio focus automatically
                setHandleAudioBecomingNoisy(true) // Pauses playback if headphones are unplugged
            }
        exoPlayer = player
        mediaSession = MediaSession.Builder(this, player).build()
        playSessionListenerCleanup = playSessionListener(applicationContext, player)
        mediaPlayerCleanup = MediaPlayer.require().init(player)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {

        Log.d("MediaService", "onDestroy called")

        mediaPlayerCleanup()
        playSessionListenerCleanup()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }
}