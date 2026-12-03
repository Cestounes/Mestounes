package dev.lefredy.mestounes

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dev.lefredy.mestounes.modules.DistantSource
import dev.lefredy.mestounes.registry.LocalLibrary
import kotlinx.coroutines.*

class DistantSourceService : Service() {
    private val scope = CoroutineScope(Dispatchers.IO)
    @Volatile
    private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DistantSource.require(applicationContext)
        LocalLibrary.require(applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("sync", "Library Sync", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notif = NotificationCompat.Builder(this, "sync")
            .setContentTitle("Mestounes")
            .setContentText("Syncing library...")
            .setSmallIcon(R.drawable.lan_24px)
            .build()

        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, 2001, notif, type)

        if (running) return START_NOT_STICKY
        running = true

        scope.launch {
            try {
                val error = DistantSource.get().syncLibrary()
                if (error != null) Log.e("DistantSourceService", error)
            } catch (e: Exception) {
                Log.e("DistantSourceService", "Unexpected sync error", e)
            } finally {
                running = false
                ServiceCompat.stopForeground(this@DistantSourceService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        scope.cancel()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}