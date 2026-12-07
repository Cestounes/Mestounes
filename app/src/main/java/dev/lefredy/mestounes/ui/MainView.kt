package dev.lefredy.mestounes.ui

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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import dev.lefredy.mestounes.modules.AuthManager
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.lefredy.mestounes.core.Genre
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.serialization.Serializable
import kotlinx.coroutines.delay

@Serializable
object MainRoute

@Serializable
data class GenreRoute(val genreName: String)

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
                delay(12 * 60 * 1000L)
            }
        }
    }

    PremierKotlinAppTheme(themeMode = currentThemeMode) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            PlayerScreen(screenPaddingValues = innerPadding) { playerSheetProxy ->
                NavHost(navController = navController, startDestination = MainRoute) {
                    composable<MainRoute> {
                        MainScreen(
                            navController = navController,
                            playerSheetProxy = playerSheetProxy,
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
                        )
                    }
                    composable<Genre> { backStackEntry ->
                        val genre = backStackEntry.toRoute<Genre>()
                        GenreView(
                            genreName = genre.name,
                            onBack = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                        )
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
        if (searchQuery.isNotBlank()) {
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
