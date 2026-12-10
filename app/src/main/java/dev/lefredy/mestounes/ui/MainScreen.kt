package dev.lefredy.mestounes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import dev.lefredy.mestounes.R
import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.storage.ThemeMode
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.launch
import androidx.navigation.NavDestination.Companion.hasRoute

enum class MainTab(val title: String) {
    // Discovery("Discovery"), // Skipped for now (Issue #5)
    Favorites("Favorites"),
    Playlist("Playlists"),
    Artists("Artists"),
    Albums("Albums"),
    Tracks("Tracks"),
    Genres("Genres"),
    Folders("Folders"),
}

@Composable
fun MainScreen(
    navController: NavHostController,
    isLoggedIn: Boolean = false,
    onLoginClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onStatsClick: () -> Unit = {},
) {
    var currentTabIndex by rememberSaveable { mutableIntStateOf(MainTab.Tracks.ordinal) }
    var searchQuery by remember { mutableStateOf("") }

    MainScreenContent(
        isLoggedIn = isLoggedIn,
        initialPage = currentTabIndex,
        onPageChanged = { currentTabIndex = it },
        onLoginClick = onLoginClick,
        onSignInClick = onSignInClick,
        onLogoutClick = onLogoutClick,
        onSettingsClick = { onSettingsClick() },
        onStatsClick = onStatsClick,
        onSearchExecuted = { query ->
            searchQuery = query
        },
    ) { tab ->
        when (tab) {
            MainTab.Favorites -> FavoritesView(
                onAlbumClick = { album ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(AlbumRoute(album)) { launchSingleTop = true }
                    }
                },
                onGenreClick = { genre ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(GenreRoute(genre)) { launchSingleTop = true }
                    }
                },
                onPlaylistClick = { playlist ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(PlaylistRoute(playlist)) { launchSingleTop = true }
                    }
                },
                onDirectoryClick = { directory ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(DirectoryRoute(directory)) { launchSingleTop = true }
                    }
                },
            )
            MainTab.Playlist -> PlaylistListView(
                onPlaylistClick = { playlist ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(PlaylistRoute(playlist)) {
                            launchSingleTop = true
                        }
                    }
                },
                searchQuery = searchQuery
            )
            MainTab.Artists -> ArtistListView(
                onArtistClick = { artist ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(ArtistRoute(artist)) {
                            launchSingleTop = true
                        }
                    }
                },
                searchQuery = searchQuery
            )
            MainTab.Albums -> AlbumListView(
                onAlbumClick = { navController.navigate(AlbumRoute(it)) { launchSingleTop = true } },
                onArtistClick = { artist ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(ArtistRoute(artist)) {
                            launchSingleTop = true
                        }
                    }
                },
                searchQuery = searchQuery
            )
            MainTab.Tracks -> TrackListScreen(searchQuery = searchQuery)

            MainTab.Genres -> GenreListView(
                onGenreClick = { genre ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(GenreRoute(genre)) {
                            launchSingleTop = true
                        }
                    }
                },
                searchQuery = searchQuery
            )
            // MainTab.Folders -> LocalFolderTabScreen(navController, playerSheetProxy)
            MainTab.Folders -> DirectoryListView(
                onDirectoryClick = { directory ->
                    if (navController.currentDestination?.hasRoute<MainRoute>() == true) {
                        navController.navigate(DirectoryRoute(directory)) {
                            launchSingleTop = true
                        }
                    }
                },
                searchQuery = searchQuery
            )
        }
    }
}

@Composable
fun MainScreenContent(
    isLoggedIn: Boolean = false,
    initialPage: Int = MainTab.Tracks.ordinal,
    onPageChanged: (Int) -> Unit = {},
    onLoginClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onStatsClick: () -> Unit = {},
    onSearchExecuted: (String) -> Unit = {},
    tabContent: @Composable (MainTab) -> Unit,
) {
    val tabs = MainTab.entries
    val safeInitialPage = initialPage.coerceIn(0, tabs.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitialPage) { tabs.size }
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    var isSearchOpen by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        MainTopBar(
            isLoggedIn = isLoggedIn,
            isSearchOpen = isSearchOpen,
            onSearchToggle = { isSearchOpen = !isSearchOpen },
            onLoginClick = onLoginClick,
            onSignInClick = onSignInClick,
            onLogoutClick = onLogoutClick,
            onSettingsClick = onSettingsClick,
            onStatsClick = onStatsClick,
            onAboutClick = { showAboutDialog = true },
        )

        AnimatedVisibility(visible = isSearchOpen) {
            SearchInputBar(
                label = "Search library",
                onSearchExecuted = { query ->
                    onSearchExecuted(query)
                }
            )
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            modifier = Modifier.fillMaxWidth(),
            edgePadding = 8.dp,
        ) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                    text = {
                        Text(
                            text = tab.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            userScrollEnabled = false,
        ) { page ->
            tabContent(tabs[page])
        }
    }

    if (showAboutDialog) {
        AboutMestounesDialog(onDismiss = { showAboutDialog = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTopBar(
    isLoggedIn: Boolean,
    isSearchOpen: Boolean,
    onSearchToggle: () -> Unit,
    onLoginClick: () -> Unit,
    onSignInClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onStatsClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        windowInsets = WindowInsets(0),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icons.MusicNote2(
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        description = "Mestounes Logo"
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            IconButton(onClick = onSearchToggle) {
                if (isSearchOpen) Icons.Close() else Icons.Search()
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icons.MoreVert()
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (isLoggedIn) {
                        DropdownMenuItem(
                            text = { Text("Log Out") },
                            onClick = {
                                menuExpanded = false
                                onLogoutClick()
                            }
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Log In") },
                            onClick = {
                                menuExpanded = false
                                onLoginClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sign Up") },
                            onClick = {
                                menuExpanded = false
                                onSignInClick()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        onClick = {
                            menuExpanded = false
                            onSettingsClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Your Stats") },
                        onClick = {
                            menuExpanded = false
                            onStatsClick()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("About Mestounes") },
                        onClick = {
                            menuExpanded = false
                            onAboutClick()
                        }
                    )
                }
            }
        }
    )
}

@Composable
fun TabPlaceholderView(
    title: String,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AboutMestounesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About Mestounes") },
        text = {
            Text(
                "Mestounes is a client-first music application focused on local MP3 playback and remote synchronization."
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    PremierKotlinAppTheme {
        MainScreenContent { tab ->
            TabPlaceholderView(tab.title) {
                Icons.MusicNote(Modifier.size(48.dp), MaterialTheme.colorScheme.primary)
            }
        }
    }
}
