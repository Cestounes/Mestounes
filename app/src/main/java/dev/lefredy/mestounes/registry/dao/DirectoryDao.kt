package dev.lefredy.mestounes.registry.dao

import androidx.room3.*
import dev.lefredy.mestounes.core.Order
import dev.lefredy.mestounes.core.Sort
import dev.lefredy.mestounes.registry.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DirectoryDao {
    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks WHERE LOWER(directory) LIKE LOWER( '%' || :search || '%')  GROUP BY directory ORDER BY directory ASC")
    suspend fun getAll(search: String = ""): List<DirectoryEntity>
    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks WHERE LOWER(directory) LIKE LOWER( '%' || :search || '%')  GROUP BY directory ORDER BY directory ASC")
    fun getAllAsync(search: String = ""): Flow<List<DirectoryEntity>>

    fun getAllAsyncSorted(sort: Sort = Sort.NAME, order: Order = Order.ASC, search: String = ""): Flow<List<DirectoryEntity>> {
        return if (order == Order.ASC) {
            getAllAsyncSortedAsc(search)
        } else {
            getAllAsyncSortedDesc(search)
        }
    }

    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks WHERE LOWER(directory) LIKE LOWER( '%' || :search || '%') GROUP BY directory ORDER BY directory COLLATE NOCASE ASC")
    fun getAllAsyncSortedAsc(search: String = ""): Flow<List<DirectoryEntity>>
    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks WHERE LOWER(directory) LIKE LOWER( '%' || :search || '%') GROUP BY directory ORDER BY directory COLLATE NOCASE DESC")
    fun getAllAsyncSortedDesc(search: String = ""): Flow<List<DirectoryEntity>>
}