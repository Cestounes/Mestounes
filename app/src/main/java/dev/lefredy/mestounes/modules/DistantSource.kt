package dev.lefredy.mestounes.modules

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import dev.lefredy.mestounes.DistantSourceService
import dev.lefredy.mestounes.storage.SettingsPreferences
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
import android.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import kotlinx.coroutines.CancellationException
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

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
        val title: String = "",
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
        val name: String = "",
        val tracks: List<String> = emptyList(),
        val updatedAt: Long = 0L,
        val deleted: Boolean = false
    )

    private val stockage by lazy { Stockage(context) }
    private val settings by lazy { SettingsPreferences(context) }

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
            settings.getServerAddress().trimEnd('/').ifBlank { SettingsPreferences.DEFAULT_SERVER_ADDRESS }
        } catch (_: Exception) {
            SettingsPreferences.DEFAULT_SERVER_ADDRESS
        }

    fun resetLastUpdate() {
        lastUpdate = 0L
    }

    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun canSync(): Boolean {
        val wifiOnly = try { settings.isWifiOnlySync() } catch (_: Exception) { true }
        if (wifiOnly) return isOnWifi()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun onStartup() {
        if (!canSync()) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, DistantSourceService::class.java))
        } catch (e: Exception) {
            Log.w("DistantSource", "Could not start DistantSourceService: ${e.message}")
        }
    }

    private val json = Json { ignoreUnknownKeys = true }

    @OptIn(ExperimentalTime::class)
    suspend fun syncLibrary(): String? {
        if (!canSync()) return null
        val since = Instant.fromEpochMilliseconds(lastUpdate).toString()
        val syncStartedAt = System.currentTimeMillis()
        val musicRoot = File(SettingsPreferences(context).getStorageLocation())
        val rootPrefix = musicRoot.canonicalPath + File.separator

        try {
            // 1. Fetch & validate before touching files or DB

            val trackDtos: MutableList<TrackDto> = mutableListOf()
            var partialFetchTrackDto: List<TrackDto>
            var page = 0
            do {
                partialFetchTrackDto = json.decodeFromString(httpGet("$baseUrl/api/v1/library/track?page=$page&updatedSince=$since"))
                trackDtos.addAll(partialFetchTrackDto)
                page++
            } while (partialFetchTrackDto.isNotEmpty())

            val playlistDtos: List<PlaylistDto> =
                json.decodeFromString(httpGet("$baseUrl/api/v1/library/playlist?updatedSince=$since"))

            trackDtos.forEach {
                val rel = it.path.trimStart('/')
                require(rel.isNotBlank() && File(musicRoot, rel).canonicalPath.startsWith(rootPrefix))
                if (!it.deleted) UUID.fromString(it.id)
            }
            playlistDtos.forEach {
                UUID.fromString(it.id)
                if (!it.deleted) it.tracks.forEach(UUID::fromString)
            }

            // 2. Apply tracks
            val library = LocalLibrary.require(context)
            for (dto in trackDtos) {
                val relativePath = dto.path.trimStart('/')
                val file = File(musicRoot, relativePath)
                if (file.exists()) file.delete()

                if (dto.deleted) {
                    library.getTrackRaw(relativePath)?.let { library.deleteTrack(it) }
                } else {
                    val cleanArtists =
                        dto.artists.map(String::trim).filter(String::isNotBlank).ifEmpty { listOf("Unknown") }
                    val track = Track(
                        TrackEntity(
                            path = relativePath,
                            trackId = UUID.fromString(dto.id),
                            title = dto.title,
                            mediaLength = dto.length,
                            album = dto.album ?: "Unknown",
                            albumArtist = dto.albumArtist ?: cleanArtists.first(),
                            composer = dto.composer,
                            date = dto.date?.take(4)?.toIntOrNull(),
                            trackNumber = dto.trackNumber ?: 0,
                            discNumber = dto.discNumber ?: 0,
                            comment = dto.comment ?: ""
                        )
                    ).apply {
                        artists = cleanArtists.map(::Artist).toMutableList()
                        genres = dto.genres.map { it.lowercase().trim() }.filter(String::isNotBlank)
                            .map { Genre(it, null) }.toMutableSet()
                    }
                    library.saveTrack(track)
                }
            }

            // 3. Apply playlists
            val tracksById = library.getTracks().filter { it.trackId != null }.associateBy { it.trackId!! }
            val existingByRef = library.getPlaylistsWithDeleted()
                .filter { it.playlistRef != null }
                .associateBy { it.playlistRef }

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
        } catch (e: CancellationException) {
            throw e
            
        } catch (e: Exception) {
            return e.message ?: "Sync failed"
        }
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

    val baseHttpFactory = DefaultHttpDataSource.Factory()

    @androidx.annotation.OptIn(UnstableApi::class)
    fun createDynamicDataSourceFactory() = DataSource.Factory {
        val dataSource = baseHttpFactory.createDataSource()
        val currentToken = try {
            stockage.charger("auth_token", "") // Fetch current token
        } catch (_: Exception) {""}
        if (currentToken.isNotEmpty()) dataSource.setRequestProperty("Authorization", "Bearer $currentToken")
        dataSource
    }
}