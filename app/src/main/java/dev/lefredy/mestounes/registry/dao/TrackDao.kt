package dev.lefredy.mestounes.registry.dao

import androidx.room3.*
import dev.lefredy.mestounes.core.Order
import dev.lefredy.mestounes.core.Sort
import dev.lefredy.mestounes.registry.entity.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface TrackDao {
    @Upsert
    suspend fun upsert(trackEntity: TrackEntity)

    @Delete
    suspend fun delete(trackEntity: TrackEntity)

    @Transaction @Query("SELECT * FROM tracks WHERE LOWER(title) LIKE LOWER( '%' || :search || '%') ")
    suspend fun getAll(search: String = ""): List<TrackWithArtist>
    @Transaction @Query("SELECT * FROM tracks WHERE LOWER(title) LIKE LOWER( '%' || :search || '%') ")
    fun getAllAsync(search: String = ""): Flow<List<TrackWithArtist>>

    @Transaction @Query("SELECT * FROM tracks WHERE path = :path")
    suspend fun get(path: String): TrackWithArtist?
    @Transaction @Query("SELECT * FROM tracks WHERE path = :path")
    fun getAsync(path: String): Flow<TrackWithArtist?>
    @Transaction @Query("SELECT * FROM tracks WHERE trackId = :uuid")
    suspend fun getById(uuid: UUID): TrackWithArtist?
    @Transaction @Query("SELECT * FROM tracks WHERE trackId = :uuid")
    fun getByIdAsync(uuid: UUID): Flow<TrackWithArtist?>

    @Transaction @Query("SELECT * FROM tracks WHERE path = :path")
    suspend fun getRaw(path: String): TrackEntity?
    @Transaction @Query("SELECT * FROM tracks WHERE path = :path")
    fun getRawAsync(path: String): Flow<TrackEntity?>

    @Transaction @Query("SELECT * FROM tracks WHERE album = :album AND albumArtist = :albumArtist")
    suspend fun getByAlbum(album: String, albumArtist: String): List<TrackWithArtist>
    @Transaction @Query("SELECT * FROM tracks WHERE album = :album AND albumArtist = :albumArtist")
    fun getByAlbumAsync(album: String, albumArtist: String): Flow<List<TrackWithArtist>>

    @Transaction @Query("SELECT * FROM tracks WHERE album = :album AND albumArtist = :albumArtist ORDER BY trackNumber, discNumber")
    suspend fun getByAlbumOrdered(album: String, albumArtist: String): List<TrackWithArtist>
    @Transaction @Query("SELECT * FROM tracks WHERE album = :album AND albumArtist = :albumArtist ORDER BY trackNumber, discNumber")
    fun getByAlbumOrderedAsync(album: String, albumArtist: String): Flow<List<TrackWithArtist>>

    @Transaction @Query("SELECT * FROM tracks WHERE albumArtist = :albumArtist")
    suspend fun getByAlbumArtist(albumArtist: String): List<TrackWithArtist>
    @Transaction @Query("SELECT * FROM tracks WHERE albumArtist = :albumArtist")
    fun getByAlbumArtistAsync(albumArtist: String): Flow<List<TrackWithArtist>>

    @Transaction @Query("SELECT * FROM tracks WHERE RTRIM(path, REPLACE(path, '/', '')) = :directory ORDER BY path")
    suspend fun getByDirectory(directory: String): List<TrackWithArtist>
    @Transaction @Query("SELECT * FROM tracks WHERE RTRIM(path, REPLACE(path, '/', '')) = :directory ORDER BY path")
    fun getByDirectoryAsync(directory: String): Flow<List<TrackWithArtist>>

    @Transaction @Query("SELECT t.* FROM tracks t WHERE EXISTS (SELECT 1 FROM genres g WHERE g.trackPath = t.path and g.name = :genre) ORDER BY t.title")
    suspend fun getByGenre(genre: String): List<TrackWithArtist>
    @Transaction @Query("SELECT t.* FROM tracks t WHERE EXISTS (SELECT 1 FROM genres g WHERE g.trackPath = t.path and g.name = :genre) ORDER BY t.title")
    fun getByGenreAsync(genre: String): Flow<List<TrackWithArtist>>

    @Transaction @Query("SELECT t.* FROM tracks t WHERE EXISTS (SELECT 1 FROM artists a WHERE a.trackPath = t.path and a.name = :artist) ORDER BY t.album, t.discNumber, t.trackNumber")
    suspend fun getByArtist(artist: String): List<TrackWithArtist>
    @Transaction @Query("SELECT t.* FROM tracks t WHERE EXISTS (SELECT 1 FROM artists a WHERE a.trackPath = t.path and a.name = :artist) ORDER BY t.album, t.discNumber, t.trackNumber")
    fun getByArtistAsync(artist: String): Flow<List<TrackWithArtist>>

    fun getAllAsyncSorted(sort: Sort = Sort.NAME, order: Order = Order.ASC, search: String = ""): Flow<List<TrackWithArtist>> {
        return if (order == Order.ASC) when (sort) {
            Sort.NAME -> getAllAsyncSortedNameAsc(search)
            Sort.DATE -> getAllAsyncSortedDateAsc(search)
            else -> getAllAsyncSortedNameAsc(search)
        } else when (sort) {
            Sort.NAME -> getAllAsyncSortedNameDesc(search)
            Sort.DATE -> getAllAsyncSortedDateDesc(search)
            else -> getAllAsyncSortedNameDesc(search)
        }
    }

    @Query("SELECT * FROM tracks WHERE LOWER(title) LIKE LOWER( '%' || :search || '%') ORDER BY title COLLATE NOCASE ASC")
    fun getAllAsyncSortedNameAsc(search: String = ""): Flow<List<TrackWithArtist>>
    @Query("SELECT * FROM tracks WHERE LOWER(title) LIKE LOWER( '%' || :search || '%') ORDER BY title COLLATE NOCASE DESC")
    fun getAllAsyncSortedNameDesc(search: String = ""): Flow<List<TrackWithArtist>>
    @Query("SELECT * FROM tracks WHERE LOWER(title) LIKE LOWER( '%' || :search || '%') ORDER BY date ASC, title COLLATE NOCASE")
    fun getAllAsyncSortedDateAsc(search: String = ""): Flow<List<TrackWithArtist>>
    @Query("SELECT * FROM tracks WHERE LOWER(title) LIKE LOWER( '%' || :search || '%') ORDER BY date DESC, title COLLATE NOCASE")
    fun getAllAsyncSortedDateDesc(search: String = ""): Flow<List<TrackWithArtist>>
}