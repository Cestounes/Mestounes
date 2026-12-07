package dev.lefredy.mestounes.core

import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.registry.entity.PlaylistEntity
import java.util.UUID

class Playlist (
    var id: Long?,
    var name: String = "",
    val owned: Boolean = true,
    var playlistRef: UUID? = null, // null if local only
    var updatedAt: Long = 0L,
    var deleted: Boolean = false,
    var tracks: MutableList<Track>? = null
) : Favoritable {

    override val favoriteRef get() = id?.toString().orEmpty()
    override val favoriteType = FavoriteType.PLAYLIST
  
    constructor (playlistEntity: PlaylistEntity): this (
        playlistEntity.id,
        playlistEntity.name,
        playlistEntity.owned,
        playlistEntity.playlistRef,
        playlistEntity.updatedAt,
        playlistEntity.deleted,
        null
    )

    companion object {
        suspend fun createPlaylist(name: String, tracks: List<Track>): Playlist {
            return Playlist(null, name, true, null, System.currentTimeMillis(), false, tracks.toMutableList()).saveWithTracks()
        }
    }

    fun toPlaylistEntity() = PlaylistEntity(
        id, name, owned, playlistRef, updatedAt, deleted
    )

    suspend fun fetchTracks(): Playlist {
        if (tracks == null && id != null) {
            tracks = LocalLibrary.require().getPlaylistTracks(this).toMutableList()
        }
        return this
    }
    suspend fun forceFetchTracks(): Playlist {
        tracks = LocalLibrary.require().getPlaylistTracks(this).toMutableList()
        return this
    }

    suspend fun save(): Playlist {
        val localLibrary = LocalLibrary.require()
        updatedAt = System.currentTimeMillis()
        if (id == null) {
            id = localLibrary.insertPlaylist(this)
        }
        else {
            localLibrary.updatePlaylist(this)
        }
        if (owned && playlistRef != null) {
            // call server for update
        }
        return this
    }

    suspend fun saveWithTracks(): Playlist {
        val localLibrary = LocalLibrary.require()
        updatedAt = System.currentTimeMillis()
        if (id == null) {
            id = localLibrary.insertPlaylist(this)
        }
        else {
            localLibrary.updatePlaylist(this)
        }
        localLibrary.fillPlaylist(this)
        if (owned && playlistRef != null) {
            // call server for update
        }
        return this
    }

    suspend fun delete() {
        if (id == null) return
        if (playlistRef == null) {
            return LocalLibrary.require().deletePlaylist(this)
        }
        deleted = true
        tracks = mutableListOf()
        updatedAt = System.currentTimeMillis()
        saveWithTracks()
        if (owned && playlistRef != null) {
            // call server for deletion
            // if succesful, call LocalLibrary.require().deletePlaylist(this)
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Playlist) return false
        return id != null && id == other.id &&
            name == other.name &&
            owned == other.owned &&
            playlistRef == other.playlistRef &&
            updatedAt == other.updatedAt &&
            deleted == other.deleted
    }

    override fun hashCode(): Int {
        var result = id?.hashCode() ?: System.identityHashCode(this)
        result = 31 * result + name.hashCode()
        result = 31 * result + owned.hashCode()
        result = 31 * result + playlistRef.hashCode()
        result = 31 * result + updatedAt.hashCode()
        result = 31 * result + deleted.hashCode()
        return result
    }
}