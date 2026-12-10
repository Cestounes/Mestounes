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

    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%')  GROUP BY album, albumArtist ORDER BY name ASC")
    suspend fun getAll(search: String = ""): List<AlbumEntity>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%')  GROUP BY album, albumArtist ORDER BY name ASC")
    fun getAllAsync(search: String = ""): Flow<List<AlbumEntity>>

    @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE albumArtist = :albumArtist GROUP BY album, albumArtist ORDER BY date ASC")
    suspend fun getByAlbumArtist(albumArtist: String): List<AlbumEntity>
    @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE albumArtist = :albumArtist GROUP BY album, albumArtist ORDER BY date ASC")
    fun getByAlbumArtistAsync(albumArtist: String): Flow<List<AlbumEntity>>

    @Query("SELECT albumArtist FROM tracks WHERE LOWER(albumArtist) LIKE LOWER( '%' || :search || '%') GROUP BY albumArtist ORDER BY albumArtist")
    suspend fun getArtists(search: String = ""): List<String>
    @Query("SELECT albumArtist FROM tracks WHERE LOWER(albumArtist) LIKE LOWER( '%' || :search || '%') GROUP BY albumArtist ORDER BY albumArtist")
    fun getArtistsAsync(search: String = ""): Flow<List<String>>

    fun getAllAsyncSorted(sort: Sort = Sort.NAME, order: Order = Order.ASC, search: String = ""): Flow<List<AlbumEntity>> {
        return if (order == Order.ASC) when (sort) {
            Sort.NAME -> getAllAsyncSortedNameAsc(search)
            Sort.DATE -> getAllAsyncSortedDateAsc(search)
            Sort.ARTIST -> getAllAsyncSortedAArtAsc(search)
            else -> getAllAsyncSortedNameAsc(search)
        } else when (sort) {
            Sort.NAME -> getAllAsyncSortedNameDesc(search)
            Sort.DATE -> getAllAsyncSortedDateDesc(search)
            Sort.ARTIST -> getAllAsyncSortedAArtDesc(search)
            else -> getAllAsyncSortedNameDesc(search)
        }
    }

    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY album, albumArtist ORDER BY name COLLATE NOCASE ASC")
    fun getAllAsyncSortedNameAsc(search: String = ""): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY album, albumArtist ORDER BY name COLLATE NOCASE DESC")
    fun getAllAsyncSortedNameDesc(search: String = ""): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY album, albumArtist ORDER BY albumArtist COLLATE NOCASE ASC")
    fun getAllAsyncSortedAArtAsc(search: String = ""): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY album, albumArtist ORDER BY albumArtist COLLATE NOCASE DESC")
    fun getAllAsyncSortedAArtDesc(search: String = ""): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY album, albumArtist ORDER BY date ASC")
    fun getAllAsyncSortedDateAsc(search: String = ""): Flow<List<AlbumEntity>>
    @Transaction @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY album, albumArtist ORDER BY date DESC")
    fun getAllAsyncSortedDateDesc(search: String = ""): Flow<List<AlbumEntity>>
  
    @Query("SELECT album AS name, albumArtist, COUNT(*) AS trackCount, MAX(date) AS date, SUM(mediaLength) AS totalLength FROM tracks WHERE album = :name AND albumArtist = :albumArtist GROUP BY album, albumArtist")
    suspend fun getOrNull(name: String, albumArtist: String): AlbumEntity?
}