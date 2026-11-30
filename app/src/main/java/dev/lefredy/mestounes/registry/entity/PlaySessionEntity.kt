package dev.lefredy.mestounes.registry.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import dev.lefredy.mestounes.core.MediaEndAction
import dev.lefredy.mestounes.core.MediaStartAction

// Table dans la base de données locale pour garder les sessions d'écoute en attente d'envoi
@Entity(tableName = "play_sessions")
data class PlaySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val track: String,
    val startMS: Long,
    val stopMS: Long,
    val timestamp: Long,
    val startAction: MediaStartAction,
    val stopAction: MediaEndAction,
)
