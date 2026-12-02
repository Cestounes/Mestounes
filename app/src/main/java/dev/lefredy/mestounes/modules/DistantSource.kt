package dev.lefredy.mestounes.modules

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import dev.lefredy.mestounes.DistantSourceService
import dev.lefredy.mestounes.storage.Stockage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import dev.lefredy.mestounes.core.*
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.registry.entity.PlaylistEntity
import dev.lefredy.mestounes.registry.entity.TrackEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class DistantSource private constructor(val context: Context) {
    companion object {
        private val instanceDeferred = CompletableDeferred<DistantSource>()
        fun require(context: Context): DistantSource {
            return try {
                instanceDeferred.getCompleted()
            } catch (_: Exception) {
                return DistantSource(context.applicationContext).also { instanceDeferred.complete(it) }
            }
        }

        suspend fun require() = instanceDeferred.await()
        fun get() = instanceDeferred.getCompleted()
    }

    @Serializable
    private data class TrackDto(
        val id: String,
        val path: String,
        val title: String,
        val length: Long = 0L,
        val artists: List<String> = emptyList(),
        val album: String? = null,
        val albumArtist: String? = null,
        val composer: String? = null,
        val date: String? = null,
        val genres: List<String> = emptyList(),
        val trackNumber: Int? = null,
        val discNumber: Int? = null,
        val comment: String? = null,
        val deleted: Boolean = false
    )

    @Serializable
    private data class PlaylistDto(
        val id: String,
        val name: String,
        val tracks: List<String> = emptyList(),
        val updatedAt: Long = 0L,
        val deleted: Boolean = false
    )

    private val stockage by lazy { Stockage(context) }

    var lastUpdate: Long
        get() = try {
            stockage.chargerLong("distantLastUpdate")
        } catch (_: Exception) {
            0L
        }
        set(value) = try {
            stockage.sauvegarderLong("distantLastUpdate", value)
        } catch (_: Exception) {
        }

    val baseUrl: String
        get() = try {
            stockage.charger("settings_server_address", "https://lestounes.lefredy.dev").trimEnd('/')
        } catch (_: Exception) {
            "https://lestounes.lefredy.dev"
        }

    fun resetLastUpdate() {
        lastUpdate = 0L
    }

    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun onStartup() {
        if (!isOnWifi()) return
        ContextCompat.startForegroundService(context, Intent(context, DistantSourceService::class.java))
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun syncLibrary(): String? {
        if (!isOnWifi()) return null
        val since = lastUpdate
        val syncStartedAt = System.currentTimeMillis()

        val trackDtos: List<TrackDto>
        val playlistDtos: List<PlaylistDto>
        try {
            trackDtos = json.decodeFromString(httpGet("$baseUrl/api/v1/library/track?updatedSince=$since"))
            playlistDtos = json.decodeFromString(httpGet("$baseUrl/api/v1/library/playlist?updatedSince=$since"))
        } catch (e: Exception) {
            return e.message ?: "Sync failed"
        }

        val library = LocalLibrary.require(context)

        for (dto in trackDtos) {
            val file = File("/storage/emulated/0/Music", dto.path.trimStart('/'))
            if (file.exists()) file.delete()

            if (dto.deleted) {
                library.getTrackRaw(dto.path)?.let { library.deleteTrack(it) }
            } else {
                val track = Track(
                    TrackEntity(
                        path = dto.path,
                        trackId = UUID.fromString(dto.id),
                        title = dto.title,
                        mediaLength = dto.length,
                        album = dto.album ?: "Unknown",
                        albumArtist = dto.albumArtist ?: dto.artists.firstOrNull() ?: "Unknown",
                        composer = dto.composer,
                        date = dto.date?.take(4)?.toIntOrNull(),
                        trackNumber = dto.trackNumber ?: 0,
                        discNumber = dto.discNumber ?: 0,
                        comment = dto.comment ?: ""
                    )
                ).apply {
                    artists = dto.artists.map(::Artist).toMutableList()
                    genres = dto.genres.map { Genre(it.lowercase().trim(), null) }.toMutableSet()
                }
                library.saveTrack(track)
            }
        }

        val tracksById = library.getTracks().filter { it.trackId != null }.associateBy { it.trackId!! }
        val existingByRef = library.getPlaylistsWithDeleted().associateBy { it.playlistRef }

        for (dto in playlistDtos) {
            val ref = UUID.fromString(dto.id)
            val existing = existingByRef[ref]
            if (existing?.owned == true) continue

            if (dto.deleted) {
                if (existing != null) library.deletePlaylist(existing)
            } else {
                val playlist = Playlist(
                    PlaylistEntity(
                        id = existing?.id,
                        name = dto.name,
                        owned = false,
                        playlistRef = ref,
                        updatedAt = dto.updatedAt,
                        deleted = false
                    )
                ).apply {
                    tracks = dto.tracks.mapNotNull { tracksById[UUID.fromString(it)] }.toMutableList()
                }
                if (playlist.id == null) playlist.id = library.insertPlaylist(playlist)
                else library.updatePlaylist(playlist)
                library.fillPlaylist(playlist)
            }
        }

        lastUpdate = syncStartedAt
        return null
    }

    private suspend fun httpGet(url: String): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            val token = try {
                stockage.charger("auth_token", "")
            } catch (_: Exception) {
                ""
            }
            if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")

            if (conn.responseCode !in 200..299) throw Exception("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}