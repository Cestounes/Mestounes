package dev.lefredy.mestounes.registry.entity

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["type", "ref"], unique = true)]
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long? = null,
    val ref: String,
    val type: String,
)