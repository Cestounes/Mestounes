package dev.lefredy.mestounes.registry.dao

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.Query
import dev.lefredy.mestounes.registry.entity.PlaySessionEntity

// Opérations pour ajouter, lire et supprimer les sessions d'écoute dans la base de données
@Dao
interface PlaySessionDao {
    @Insert
    suspend fun insert(playSession: PlaySessionEntity): Long

    @Delete
    suspend fun delete(playSession: PlaySessionEntity)

    @Query("SELECT * FROM play_sessions ORDER BY timestamp ASC")
    suspend fun getAll(): List<PlaySessionEntity>

    @Query("DELETE FROM play_sessions")
    suspend fun deleteAll()
}
