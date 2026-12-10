package dev.lefredy.mestounes.registry.dao

import androidx.room3.*
import dev.lefredy.mestounes.registry.entity.PlaylistEntity
import dev.lefredy.mestounes.registry.entity.PlaylistItem
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.registry.entity.TrackWithArtist

@Dao
interface PlaylistDao {
    // TODO: add async alts to all of those

    @Query("SELECT * FROM playlists WHERE deleted = 0 AND LOWER(name) LIKE LOWER( '%' || :search || '%') ORDER BY owned DESC, name ASC")
    suspend fun getAll(search: String = ""): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    suspend fun get(playlistId: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists ORDER BY owned DESC, name ASC")
    suspend fun getAllAndDeleted(): List<PlaylistEntity>

    @Transaction @Query("SELECT t.* FROM tracks t INNER JOIN playlist_tracks pt ON t.path = pt.path WHERE pt.id = :playlistId ORDER BY pt.`index` ASC")
    suspend fun getPlaylistTracks(playlistId: Long): List<TrackWithArtist>

    @Query("SELECT * FROM playlist_tracks WHERE id = :playlistId ORDER BY `index`")
    suspend fun getPlaylistItems(playlistId: Long): List<PlaylistItem>

    @Query("DELETE FROM playlist_tracks WHERE id = :playlistId")
    suspend fun clearPlaylist(playlistId: Long)

    @Query("SELECT * FROM playlists WHERE id = :playlistId AND deleted = 0")
    suspend fun getExisting(playlistId: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun fillPlaylist(items: List<PlaylistItem>)

    @Insert
    suspend fun insertPlaylist(playlistEntity: PlaylistEntity): Long

    @Delete
    suspend fun deletePlaylist(playlistEntity: PlaylistEntity)

    @Update
    suspend fun updatePlaylist(playlistEntity: PlaylistEntity)

    @Transaction
    @Query("DELETE FROM playlists WHERE deleted = 1")
    suspend fun flushDeletedPlaylists()

    @Transaction
    suspend fun replacePlaylistItems(playlistId: Long, items: List<PlaylistItem>) {
        clearPlaylist(playlistId)
        fillPlaylist(items)
    }
}