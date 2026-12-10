package dev.lefredy.mestounes.registry.dao

import androidx.room3.*
import dev.lefredy.mestounes.core.Order
import dev.lefredy.mestounes.core.Sort
import dev.lefredy.mestounes.registry.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ArtistDao {
    @Upsert
    suspend fun upsert(artistEntity: ArtistEntity)

    @Query("DELETE FROM artists WHERE trackPath = :trackPath")
    suspend fun deleteFromTrack(trackPath: String)

    @Query("SELECT * FROM artists WHERE trackPath = :trackPath ORDER BY `index`")
    suspend fun getFromTrack(trackPath: String): List<ArtistEntity>
    @Query("SELECT * FROM artists WHERE trackPath = :trackPath ORDER BY `index`")
    fun getFromTrackAsync(trackPath: String): Flow<List<ArtistEntity>>

    @Query("SELECT name FROM artists WHERE LOWER(name) LIKE LOWER( '%' || :search || '%')  GROUP BY name")
    suspend fun getAll(search: String = ""): List<String>
    @Query("SELECT name FROM artists WHERE LOWER(name) LIKE LOWER( '%' || :search || '%')  GROUP BY name")
    fun getAllAsync(search: String = ""): Flow<List<String>>

    fun getAllAsyncSorted(sort: Sort = Sort.NAME, order: Order = Order.ASC, search: String = ""): Flow<List<String>> {
        return if (order == Order.ASC) {
            getAllAsyncSortedNameAsc(search)
        } else {
            getAllAsyncSortedNameDesc(search)
        }
    }

    @Query("SELECT name FROM artists WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY name ORDER BY name COLLATE NOCASE ASC")
    fun getAllAsyncSortedNameAsc(search: String = ""): Flow<List<String>>
    @Query("SELECT name FROM artists WHERE LOWER(name) LIKE LOWER( '%' || :search || '%') GROUP BY name ORDER BY name COLLATE NOCASE DESC")
    fun getAllAsyncSortedNameDesc(search: String = ""): Flow<List<String>>

}