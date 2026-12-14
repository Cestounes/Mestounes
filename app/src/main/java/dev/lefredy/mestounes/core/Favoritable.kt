package dev.lefredy.mestounes.core

import dev.lefredy.mestounes.registry.LocalLibrary
import kotlinx.coroutines.flow.Flow

enum class FavoriteType(val dbValue: String) {
    TRACK("track"),
    ALBUM("album"),
    ARTIST("artist"),
    GENRE("genre"),
    PLAYLIST("playlist"),
    DIRECTORY("directory");

    companion object {
        fun fromDbValue(value: String): FavoriteType? {
            return entries.find { it.dbValue == value }
        }
    }
}

interface Favoritable {
    val favoriteRef: String
    val favoriteType: FavoriteType

    suspend fun isFavorite(): Boolean = LocalLibrary.require().isFavorite(this)
    fun isFavoriteAsync(): Flow<Boolean> = LocalLibrary.get().isFavoriteAsync(this)
    suspend fun addToFavorites() = LocalLibrary.require().addFavorite(this)
    suspend fun removeFromFavorites() = LocalLibrary.require().removeFavorite(this)
    suspend fun toggleFavorite(): Boolean = LocalLibrary.require().toggleFavorite(this)
}