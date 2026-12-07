package dev.lefredy.mestounes.registry.dao

import androidx.room3.*
import dev.lefredy.mestounes.core.Order
import dev.lefredy.mestounes.core.Sort
import dev.lefredy.mestounes.registry.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DirectoryDao {
    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks GROUP BY directory ORDER BY directory ASC")
    suspend fun getAll(): List<DirectoryEntity>
    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks GROUP BY directory ORDER BY directory ASC")
    fun getAllAsync(): Flow<List<DirectoryEntity>>

    fun getAllAsyncSorted(sort: Sort = Sort.NAME, order: Order = Order.ASC): Flow<List<DirectoryEntity>> {
        return if (order == Order.ASC) {
            getAllAsyncSortedAsc()
        } else {
            getAllAsyncSortedDesc()
        }
    }

    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks GROUP BY directory ORDER BY directory COLLATE NOCASE ASC")
    fun getAllAsyncSortedAsc(): Flow<List<DirectoryEntity>>
    @Query("SELECT RTRIM(path, REPLACE(path, '/', '')) AS directory, COUNT(*) AS trackCount FROM tracks GROUP BY directory ORDER BY directory COLLATE NOCASE DESC")
    fun getAllAsyncSortedDesc(): Flow<List<DirectoryEntity>>
}