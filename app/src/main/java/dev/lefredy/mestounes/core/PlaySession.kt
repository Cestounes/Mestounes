package dev.lefredy.mestounes.core

import dev.lefredy.mestounes.modules.Action
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class PlaySession (
    val trackId: String?,
    val trackPath: String,
    val startMs: Long,
    val endMs: Long,
    val startAction: Action,
    val endAction: Action,
    val timestamp: Long
) {
    override fun toString(): String {
        return """
            PlaySession (
                trackId: $trackId,
                trackPath: $trackPath,
                startMs: $startMs,
                endMs: $endMs,
                startAction: ${startAction.name},
                endAction: ${endAction.name},
                timestamp: $timestamp
            )
        """.trimIndent()
    }
}