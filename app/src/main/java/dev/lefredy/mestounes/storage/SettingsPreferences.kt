package dev.lefredy.mestounes.storage

import android.content.Context
import dev.lefredy.mestounes.modules.FileProvider
import dev.lefredy.mestounes.modules.validateServerAddress
import dev.lefredy.mestounes.ui.AlbumSortOption
import dev.lefredy.mestounes.ui.AlbumViewMode
import dev.lefredy.mestounes.ui.SortDirection
import java.io.File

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

    fun getStorageLocation(): String {
        val saved = stockage.charger(KEY_STORAGE_LOCATION, DEFAULT_STORAGE_LOCATION).trim()
        return saved.ifBlank { DEFAULT_STORAGE_LOCATION }
    }

    fun setStorageLocation(location: String) {
        stockage.sauvegarderLong("lastUpdate", 0L)
        stockage.sauvegarder(KEY_STORAGE_LOCATION, location.trim())
    }

    fun isValidStorageLocation(location: String): Boolean =
        location.isNotBlank() && File(location).exists() && File(location).isDirectory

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

    fun getAlbumViewMode(): AlbumViewMode {
        val saved = stockage.charger(KEY_ALBUM_VIEW_MODE, AlbumViewMode.BIG_GRID.name)
        return AlbumViewMode.entries.find { it.name == saved } ?: AlbumViewMode.BIG_GRID
    }

    fun setAlbumViewMode(mode: AlbumViewMode) {
        stockage.sauvegarder(KEY_ALBUM_VIEW_MODE, mode.name)
    }

    fun getAlbumSortOption(): AlbumSortOption {
        val saved = stockage.charger(KEY_ALBUM_SORT_OPTION, AlbumSortOption.NAME.name)
        return AlbumSortOption.entries.find { it.name == saved } ?: AlbumSortOption.NAME
    }

    fun setAlbumSortOption(option: AlbumSortOption) {
        stockage.sauvegarder(KEY_ALBUM_SORT_OPTION, option.name)
    }

    fun getAlbumSortDirection(): SortDirection {
        val saved = stockage.charger(KEY_ALBUM_SORT_DIRECTION, SortDirection.Ascending.name)
        return SortDirection.entries.find { it.name == saved } ?: SortDirection.Ascending
    }

    fun setAlbumSortDirection(direction: SortDirection) {
        stockage.sauvegarder(KEY_ALBUM_SORT_DIRECTION, direction.name)
    }

    companion object {
        private const val KEY_SERVER_ADDRESS = "settings_server_address"
        private const val KEY_STORAGE_LOCATION = "settings_storage_location"
        private const val KEY_THEME_MODE = "settings_theme_mode"
        private const val KEY_QUEUE_BEHAVIOR = "settings_queue_behavior"
        private const val KEY_WIFI_ONLY_SYNC = "settings_wifi_only_sync"
        private const val KEY_ALBUM_VIEW_MODE = "album_list_view_mode"
        private const val KEY_ALBUM_SORT_OPTION = "album_list_sort_option"
        private const val KEY_ALBUM_SORT_DIRECTION = "album_list_sort_direction"
        private const val LEGACY_PLACEHOLDER_SERVER_ADDRESS = "https://mestounes.example.com"
        const val DEFAULT_SERVER_ADDRESS = "https://lestounes.lefredy.dev"
        const val DEFAULT_STORAGE_LOCATION = "/storage/emulated/0/Music"
    }
}
