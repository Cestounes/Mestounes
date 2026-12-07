package dev.lefredy.mestounes.registry.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import dev.lefredy.mestounes.registry.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favorite: FavoriteEntity): Long

    @Query("DELETE FROM favorites WHERE type = :type AND ref = :ref")
    suspend fun delete(type: String, ref: String)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM favorites ORDER BY id DESC")
    suspend fun getAll(): List<FavoriteEntity>

    @Query("SELECT * FROM favorites ORDER BY id DESC")
    fun getAllAsync(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE type = :type ORDER BY id DESC")
    suspend fun getByType(type: String): List<FavoriteEntity>

    @Query("SELECT * FROM favorites WHERE type = :type ORDER BY id DESC")
    fun getByTypeAsync(type: String): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE type = :type AND ref = :ref)")
    suspend fun isFavorite(type: String, ref: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE type = :type AND ref = :ref)")
    fun isFavoriteAsync(type: String, ref: String): Flow<Boolean>

    @Transaction
    suspend fun toggle(type: String, ref: String): Boolean {
        return if (isFavorite(type, ref)) {
            delete(type, ref)
            false
        } else {
            insert(FavoriteEntity(ref = ref, type = type))
            true
        }
    }
}