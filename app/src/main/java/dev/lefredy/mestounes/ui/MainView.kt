package dev.lefredy.mestounes.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.Directory
import dev.lefredy.mestounes.core.Genre
import dev.lefredy.mestounes.core.Playlist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.modules.AuthManager
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.ui.GenreRoute
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.serialization.Serializable
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Serializable
object MainRoute

@Serializable
object SettingsRoute

@Serializable
object StatsRoute

@Serializable
data class AlbumRoute(val name: String, val artist: String) {
    constructor(album: Album) : this(album.name, album.albumArtist.name)
    fun toAlbum() = Album(name, Artist(artist))
}

@Serializable
data class ArtistRoute(val name: String) {
    constructor(artist: Artist) : this(artist.name)
    fun toArtist() = Artist(name)
}

@Serializable
data class GenreRoute(val name: String) {
    constructor(genre: Genre) : this(genre.name)
    fun toGenre() = Genre(name)
}

@Serializable
data class PlaylistRoute(val id: Long?) {
    constructor(playlist: Playlist) : this(playlist.id)
    fun toPlaylist() = Playlist(id)
}

@Serializable
data class TrackDetailRoute(val path: String) {
    constructor(track: Track) : this(track.path)
    fun toTrack() = Track(path)
}

@Serializable
data class DirectoryRoute(val directory: String = "") {
    constructor(directory: Directory) : this(directory.directory)
    fun toDirectory() = Directory(directory)
}


@Composable
fun MainView() {
    val context = LocalContext.current
    val preferences = remember(context) { SettingsPreferences(context) }
    val authManager = remember(context) { AuthManager.require(context) }
    val session by authManager.session.collectAsState()
    var currentThemeMode by remember { mutableStateOf(preferences.getThemeMode()) }
    var authDialogMode by remember { mutableStateOf<AuthDialogMode?>(null) }
    val navController = rememberNavController()

    LaunchedEffect(session.isLoggedIn) {
        if (session.isLoggedIn) {
            while (true) {
                authManager.refreshSession()
                delay((12 * 60 * 1000L).milliseconds)
            }
        }
    }

    PremierKotlinAppTheme(themeMode = currentThemeMode) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            PlayerScreen(
                screenPaddingValues = innerPadding,
                onAlbumClick = { album ->
                    navController.navigateIfNotCurrent(AlbumRoute(album))
                },
                onArtistClick = { artist ->
                    navController.navigateIfNotCurrent(ArtistRoute(artist))
                },
            ) { playerSheetProxy ->
                NavHost(
                    navController = navController,
                    startDestination = MainRoute,
                    enterTransition = { slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.Left,
                        tween(400)
                    ) },
                    exitTransition = { slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.Left,
                        tween(400),
                        targetOffset = { it / 4 }
                    ) },
                    popEnterTransition = { slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right,
                        tween(400),
                        initialOffset = { it / 4 }
                    ) },
                    popExitTransition = { slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right,
                        tween(400)
                    ) },
                    predictivePopEnterTransition = { slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right,
                        tween(400),
                        initialOffset = { it / 4 }
                    ) },
                    predictivePopExitTransition = { slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.Right,
                        tween(400)
                    ) }
                ) {
                    composable<MainRoute> {
                        MainScreen(
                            navController = navController,
                            isLoggedIn = session.isLoggedIn,
                            onLoginClick = { authDialogMode = AuthDialogMode.LOGIN },
                            onSignInClick = { authDialogMode = AuthDialogMode.SIGN_UP },
                            onLogoutClick = { authManager.logout() },
                            onStatsClick = {
                                navController.navigate(StatsRoute) {
                                    launchSingleTop = true
                                }
                            },
                            onSettingsClick = {
                                navController.navigate(SettingsRoute) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable<StatsRoute> {
                        StatsView(
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            themeMode = currentThemeMode,
                            isLoggedIn = session.isLoggedIn,
                            username = session.username,
                            onThemeModeChange = { newMode ->
                                currentThemeMode = newMode
                                preferences.setThemeMode(newMode)
                            },
                            onLoginClick = { authDialogMode = AuthDialogMode.LOGIN },
                            onSignInClick = { authDialogMode = AuthDialogMode.SIGN_UP },
                            onLogoutClick = { authManager.logout() },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable<GenreRoute> { backStackEntry ->
                        val genre = backStackEntry.toRoute<GenreRoute>().toGenre() // complete object
                        GenreView(
                            genreName = genre.name,
                            onBack = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable<ArtistRoute> { backStateEntry ->
                        val artist = backStateEntry.toRoute<ArtistRoute>().toArtist() // complete object
                        ArtistView(
                            artist = artist,
                            onBack = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                            onAlbumClick = { album ->
                                navController.navigate(AlbumRoute(album)) { launchSingleTop = true }
                            },
                        )
                    }
                    composable<AlbumRoute> { backStateEntry ->
                        val album = backStateEntry.toRoute<AlbumRoute>().toAlbum() // complete object
                        AlbumView(
                            album = album,
                            onBack = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                            onArtistClick = { artist ->
                                navController.navigate(ArtistRoute(artist)) { launchSingleTop = true }
                            },
                        )
                    }
                    composable<DirectoryRoute> { backStateEntry ->
                        val directory = backStateEntry.toRoute<DirectoryRoute>().toDirectory() // complete object
                        DirectoryView(
                            directoryPath = directory.directory,
                            onBack = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable<PlaylistRoute> { backStateEntry ->
                        val playlist = backStateEntry.toRoute<PlaylistRoute>().toPlaylist() // incomplete object
                        PlaylistView(
                            playlist = playlist,
                            onBack = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable<TrackDetailRoute> { backStateEntry ->
                        val track = backStateEntry.toRoute<TrackDetailRoute>().toTrack() // incomplete object
                    }
                }
            }
        }

        val activeDialogMode = authDialogMode
        if (activeDialogMode != null) {
            AuthDialog(
                initialMode = activeDialogMode,
                serverAddress = preferences.getServerAddress(),
                onDismiss = { authDialogMode = null },
                onLogin = { username, password -> authManager.login(username, password) },
                onSignUp = { username, password -> authManager.signUp(username, password) },
            )
        }
    }
}

@Composable
fun SearchInputBar(
    label: String = "Search",
    onSearchExecuted: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    val executeSearch = {
        if (true) {
            onSearchExecuted(searchQuery)
            keyboardController?.hide() // Hide keyboard on search
        }
    }

    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        label = {
            Text(label)
        },
        trailingIcon = {
            // Clickable search button icon on the right side of the text input
            IconButton(onClick = executeSearch) {
                Icons.Search()
            }
        },
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search // Changes the keyboard enter key to a magnifying glass icon
        ),
        keyboardActions = KeyboardActions(
            onSearch = { executeSearch() } // Handles clicks on the keyboard's search button
        ),
        singleLine = true
    )
}

private inline fun <reified T : Any> NavHostController.navigateIfNotCurrent(route: T) {
    val currentEntry = currentBackStackEntry
    val isAlreadyCurrent = (currentEntry?.destination?.hasRoute<T>() == true) &&
        (currentEntry.toRoute<T>() == route)
    if (!isAlreadyCurrent) {
        navigate(route)
    }
}
