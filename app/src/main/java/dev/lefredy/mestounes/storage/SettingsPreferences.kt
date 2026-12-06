package dev.lefredy.mestounes.storage

import android.content.Context
import dev.lefredy.mestounes.modules.validateServerAddress

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark"),
    CUSTOM("Mestounes"),
}

enum class QueueBehavior(val label: String) {
    REPLACE("Replace current queue"),
    APPEND("Add to end of queue"),
    PLAY_NEXT("Play next"),
}

class SettingsPreferences(
    context: Context,
    private val stockage: Stockage = Stockage(context.applicationContext),
) {

    fun getServerAddress(): String {
        val saved = stockage.charger(KEY_SERVER_ADDRESS, DEFAULT_SERVER_ADDRESS).trim()
        return if (saved.isBlank() || saved == LEGACY_PLACEHOLDER_SERVER_ADDRESS) {
            DEFAULT_SERVER_ADDRESS
        } else {
            saved
        }
    }

    fun setServerAddress(address: String) {
        stockage.sauvegarder(KEY_SERVER_ADDRESS, address.trim())
    }

    fun isValidServerAddress(address: String): Boolean =
        address.isNotBlank() && validateServerAddress(address).isSuccess

    fun getThemeMode(): ThemeMode {
        val saved = stockage.charger(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return ThemeMode.entries.find { it.name == saved } ?: ThemeMode.SYSTEM
    }

    fun setThemeMode(mode: ThemeMode) {
        stockage.sauvegarder(KEY_THEME_MODE, mode.name)
    }

    fun getQueueBehavior(): QueueBehavior {
        val saved = stockage.charger(KEY_QUEUE_BEHAVIOR, QueueBehavior.REPLACE.name)
        return QueueBehavior.entries.find { it.name == saved } ?: QueueBehavior.REPLACE
    }

    fun setQueueBehavior(behavior: QueueBehavior) {
        stockage.sauvegarder(KEY_QUEUE_BEHAVIOR, behavior.name)
    }

    fun isWifiOnlySync(): Boolean {
        return stockage.charger(KEY_WIFI_ONLY_SYNC, "true").toBooleanStrictOrNull() ?: true
    }

    fun setWifiOnlySync(enabled: Boolean) {
        stockage.sauvegarder(KEY_WIFI_ONLY_SYNC, enabled.toString())
    }

    companion object {
        private const val KEY_SERVER_ADDRESS = "settings_server_address"
        private const val KEY_THEME_MODE = "settings_theme_mode"
        private const val KEY_QUEUE_BEHAVIOR = "settings_queue_behavior"
        private const val KEY_WIFI_ONLY_SYNC = "settings_wifi_only_sync"
        private const val LEGACY_PLACEHOLDER_SERVER_ADDRESS = "https://mestounes.example.com"
        const val DEFAULT_SERVER_ADDRESS = "https://lestounes.lefredy.dev"
    }
}
