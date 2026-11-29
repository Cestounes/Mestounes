package dev.lefredy.mestounes.core

import dev.lefredy.mestounes.registry.entity.PlaySessionEntity

// Actions qui peuvent démarrer une écoute
enum class MediaStartAction {
    PLAY,
    RESUME,
    SEEK,
    NEXT,
    PREVIOUS,
    QUEUE_CHANGE,
    AUTO
}

// Actions qui peuvent arrêter une écoute
enum class MediaEndAction {
    PAUSE,
    STOP,
    SEEK,
    NEXT,
    PREVIOUS,
    QUEUE_CHANGE,
    COMPLETE,
    APP_CLOSE
}

// Représente un moment d'écoute d'une musique (de quand à quand, et pourquoi ça a commencé/arrêté)
class PlaySession(
    val track: String,
    val startMS: Long,
    val stopMS: Long,
    val timestamp: Long,
    val startAction: MediaStartAction,
    val stopAction: MediaEndAction,
    val id: Long? = null,
) {
    constructor(entity: PlaySessionEntity) : this(
        entity.track,
        entity.startMS,
        entity.stopMS,
        entity.timestamp,
        entity.startAction,
        entity.stopAction,
        entity.id,
    )

    fun toPlaySessionEntity() = PlaySessionEntity(
        id = id ?: 0L,
        track = track,
        startMS = startMS,
        stopMS = stopMS,
        timestamp = timestamp,
        startAction = startAction,
        stopAction = stopAction,
    )
}
