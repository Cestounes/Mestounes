package dev.lefredy.mestounes.core

import dev.lefredy.mestounes.registry.LocalLibrary
import kotlinx.coroutines.flow.Flow

class Album (
    val name: String,
    val albumArtist: Artist = Artist.default,
) : Favoritable {
    var trackCount: Int? = null
        private set
    var date: Int? = null
        private set
    var totalLength: Long? = null
        private set

    override val favoriteRef get() = "$name$REF_DELIMITER${albumArtist.name}"
    override val favoriteType get() = FavoriteType.ALBUM
  
    constructor(
        name: String,
        albumArtist: Artist,
        trackCount: Int? = null,
        date: Int? = null,
        totalLength: Long? = null,
    ) : this(name, albumArtist) {
        this.trackCount = trackCount
        this.date = date
        this.totalLength = totalLength
    }
    
    companion object {
        private const val REF_DELIMITER = "\u001F" // ASCII Unit Separator

        fun decodeFavoriteRef(ref: String): Pair<String, String>? {
            val parts = ref.split(REF_DELIMITER, limit = 2)
            if (parts.size != 2) return null
            return parts[0] to parts[1]
        }
    }

    constructor(albumEntity: dev.lefredy.mestounes.registry.entity.AlbumEntity): this(
        albumEntity.name,
        Artist(albumEntity.albumArtist),
        albumEntity.trackCount,
        albumEntity.date,
        albumEntity.totalLength,
    )

    suspend fun fetchInfo(): Album {
        if (trackCount == null) {
            LocalLibrary.require().getAlbum(name, albumArtist)
        }
        return this
    }

    suspend fun getTracks(): List<Track> {
        return LocalLibrary.require().getTracksByAlbum(this)
    }
    suspend fun getTracksAsync(): Flow<List<Track>> {
        return LocalLibrary.require().getTracksByAlbumAsync(this)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Album) return false
        return name == other.name && albumArtist == other.albumArtist
    }

    override fun hashCode(): Int {
        return name.hashCode() * 31 + albumArtist.hashCode()
    }
}