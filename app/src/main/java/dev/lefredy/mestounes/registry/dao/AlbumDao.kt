package dev.lefredy.mestounes.registry.dao

import androidx.room3.*
import dev.lefredy.mestounes.core.Order
import dev.lefredy.mestounes.core.Sort
import dev.lefredy.mestounes.registry.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE name = :name AND albumArtist = :albumArtist GROUP BY album, albumArtist ORDER BY name ASC")
    suspend fun get(name: String, albumArtist: String): AlbumEntity
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE name = :name AND albumArtist = :albumArtist GROUP BY album, albumArtist ORDER BY name ASC")
    fun getAsync(name: String, albumArtist: String): Flow<AlbumEntity>

    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY name ASC")
    suspend fun getAll(): List<AlbumEntity>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY name ASC")
    fun getAllAsync(): Flow<List<AlbumEntity>>

    @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE albumArtist = :albumArtist GROUP BY album, albumArtist ORDER BY date ASC")
    suspend fun getByAlbumArtist(albumArtist: String): List<AlbumEntity>
    @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE albumArtist = :albumArtist GROUP BY album, albumArtist ORDER BY date ASC")
    fun getByAlbumArtistAsync(albumArtist: String): Flow<List<AlbumEntity>>

    @Query("SELECT albumArtist FROM tracks GROUP BY albumArtist ORDER BY albumArtist")
    suspend fun getArtists(): List<String>
    @Query("SELECT albumArtist FROM tracks GROUP BY albumArtist ORDER BY albumArtist")
    fun getArtistsAsync(): Flow<List<String>>

    fun getAllAsyncSorted(sort: Sort = Sort.NAME, order: Order = Order.ASC): Flow<List<AlbumEntity>> {
        return if (order == Order.ASC) when (sort) {
            Sort.NAME -> getAllAsyncSortedNameAsc()
            Sort.DATE -> getAllAsyncSortedDateAsc()
            Sort.ARTIST -> getAllAsyncSortedAArtAsc()
            else -> getAllAsyncSortedNameAsc()
        } else when (sort) {
            Sort.NAME -> getAllAsyncSortedNameDesc()
            Sort.DATE -> getAllAsyncSortedDateDesc()
            Sort.ARTIST -> getAllAsyncSortedAArtDesc()
            else -> getAllAsyncSortedNameDesc()
        }
    }

    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY name COLLATE NOCASE ASC")
    fun getAllAsyncSortedNameAsc(): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY name COLLATE NOCASE DESC")
    fun getAllAsyncSortedNameDesc(): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY albumArtist COLLATE NOCASE ASC")
    fun getAllAsyncSortedAArtAsc(): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY albumArtist COLLATE NOCASE DESC")
    fun getAllAsyncSortedAArtDesc(): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY date ASC")
    fun getAllAsyncSortedDateAsc(): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks GROUP BY album, albumArtist ORDER BY date DESC")
    fun getAllAsyncSortedDateDesc(): Flow<List<AlbumEntity>>
  
    @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE album = :name AND albumArtist = :albumArtist GROUP BY album, albumArtist")
    suspend fun getOrNull(name: String, albumArtist: String): AlbumEntity?
}