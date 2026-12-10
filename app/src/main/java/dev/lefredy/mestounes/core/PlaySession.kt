package dev.lefredy.mestounes.core

import dev.lefredy.mestounes.modules.Action
import kotlinx.serialization.Serializable

@Serializable
data class PlaySession (
    val trackId: String?,
    val trackPath: String,
    val startMs: Long,
    val endMs: Long,
    val startAction: Action,
    val stopAction: Action,
    val timestamp: Long
) {
    override fun toString(): String {
        return """
            PlaySession (
                trackId: "$trackId",
                trackPath: "$trackPath",
                startMs: $startMs,
                endMs: $endMs,
                startAction: "${startAction.name}",
                stopAction: "${stopAction.name}",
                timestamp: $timestamp
            )
        """.trimIndent()
    }
}