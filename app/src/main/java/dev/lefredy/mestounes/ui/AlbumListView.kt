package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.FavoriteType
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.ui.component.SelectionBar
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun AlbumListView(
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    searchQuery: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaPlayer = remember { MediaPlayer.require() }
    val preferences = remember(context) { SettingsPreferences(context) }
    val savedViewMode = remember(preferences) { preferences.getAlbumViewMode() }
    val savedSortOption = remember(preferences) { preferences.getAlbumSortOption() }
    val savedSortDirection = remember(preferences) { preferences.getAlbumSortDirection() }
    val albumsFlow = remember(context, searchQuery) {
        LocalLibrary.require(context)
            .getAlbumsAsync(searchQuery)
            .catch { e ->
                Log.e("AlbumListView", "Failed to load albums", e)
                emit(emptyList())
            }
    }
    val albums by albumsFlow.collectAsState(initial = emptyList())
    val favoriteAlbumRefsFlow = remember(context) {
        LocalLibrary.require(context)
            .getFavoritesByTypeAsync(FavoriteType.ALBUM)
            .map { favorites -> favorites.map { it.favoriteRef }.toSet() }
            .catch { e ->
                Log.e("AlbumListView", "Failed to load favorite albums", e)
                emit(emptySet())
            }
    }
    val favoriteAlbumRefs by favoriteAlbumRefsFlow.collectAsState(initial = emptySet())

    AlbumListContent(
        albums = albums,
        favoriteAlbumRefs = favoriteAlbumRefs,
        initialViewMode = savedViewMode,
        initialSortOption = savedSortOption,
        initialSortDirection = savedSortDirection,
        onViewModeChange = { preferences.setAlbumViewMode(it) },
        onSortOptionChange = { preferences.setAlbumSortOption(it) },
        onSortDirectionChange = { preferences.setAlbumSortDirection(it) },
        onAlbumClick = onAlbumClick,
        onArtistClick = onArtistClick,
        onPlayAlbum = { album ->
            scope.launch {
                try {
                    val orderedTracks = groupAlbumTracksByDisc(album.getTracks()).flatMap { it.tracks }
                    if (orderedTracks.isNotEmpty()) {
                        mediaPlayer.loadQueue(
                            tracklist = orderedTracks,
                            at = 0,
                            ms = 0L,
                            origin = "Album@${album.albumArtist.name}:${album.name}",
                        )
                        mediaPlayer.executePlay()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("AlbumListView", "Failed to play album ${album.name}", e)
                }
            }
        },
        onAddAlbumToFavorites = { album ->
            scope.launch {
                try {
                    album.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("AlbumListView", "Failed to toggle favorite for album ${album.name}", e)
                }
            }
        },
    )
}

@Composable
fun AlbumListContent(
    albums: List<Album>,
    favoriteAlbumRefs: Set<String> = emptySet(),
    initialViewMode: AlbumViewMode = AlbumViewMode.BIG_GRID,
    initialSortOption: AlbumSortOption = AlbumSortOption.NAME,
    initialSortDirection: SortDirection = SortDirection.Ascending,
    initialSelectedKeys: Set<String> = emptySet(),
    onViewModeChange: (AlbumViewMode) -> Unit = {},
    onSortOptionChange: (AlbumSortOption) -> Unit = {},
    onSortDirectionChange: (SortDirection) -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    onPlayAlbum: (Album) -> Unit = {},
    onAddAlbumToFavorites: (Album) -> Unit = {},
) {
    var viewMode by rememberSaveable { mutableStateOf(initialViewMode) }
    var sortOption by rememberSaveable { mutableStateOf(initialSortOption) }
    var sortDirection by rememberSaveable { mutableStateOf(initialSortDirection) }
    var selectedKeys by remember { mutableStateOf(initialSelectedKeys) }

    val selectionAllowed = viewMode != AlbumViewMode.ARTIST_CAROUSEL
    val isSelectionMode = selectionAllowed && selectedKeys.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedKeys = emptySet()
    }

    LaunchedEffect(viewMode) {
        if (!selectionAllowed && selectedKeys.isNotEmpty()) {
            selectedKeys = emptySet()
        }
    }

    val sortedAlbums = remember(albums, sortOption, sortDirection) {
        sortAlbums(albums, sortOption, sortDirection)
    }

    val artistCarousels = remember(albums) {
        groupAlbumsByArtist(albums)
    }

    LaunchedEffect(sortedAlbums) {
        val validKeys = sortedAlbums.map(::albumKey).toSet()
        selectedKeys = selectedKeys.intersect(validKeys)
    }

    fun toggleSelection(album: Album) {
        if (!selectionAllowed) return
        val key = albumKey(album)
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isSelectionMode) {
            SelectionBar(
                selectedCount = selectedKeys.size,
                totalCount = sortedAlbums.size,
                onClearSelection = { selectedKeys = emptySet() },
                onSelectAll = { selectedKeys = sortedAlbums.map(::albumKey).toSet() },
            )
        }

        if (!isSelectionMode && sortedAlbums.isNotEmpty()) {
            AlbumListControlsHeader(
                albumCount = sortedAlbums.size,
                viewMode = viewMode,
                sortOption = sortOption,
                sortDirection = sortDirection,
                onViewModeSelected = {
                    viewMode = it
                    onViewModeChange(it)
                },
                onSortOptionSelected = {
                    sortOption = it
                    onSortOptionChange(it)
                },
                onToggleSortDirection = {
                    val next = if (sortDirection == SortDirection.Ascending) {
                        SortDirection.Descending
                    } else {
                        SortDirection.Ascending
                    }
                    sortDirection = next
                    onSortDirectionChange(next)
                },
            )
        }

        if (sortedAlbums.isEmpty()) {
            AlbumListEmptyState()
        } else {
            when (viewMode) {
                AlbumViewMode.CLASSIC_LIST -> AlbumClassicList(
                    albums = sortedAlbums,
                    favoriteAlbumRefs = favoriteAlbumRefs,
                    selectedKeys = selectedKeys,
                    isSelectionMode = isSelectionMode,
                    onAlbumClick = { album ->
                        if (isSelectionMode) toggleSelection(album) else onAlbumClick(album)
                    },
                    onAlbumLongClick = ::toggleSelection,
                    onPlayAlbum = onPlayAlbum,
                    onAddToFavorites = onAddAlbumToFavorites,
                    onSelectAlbum = ::toggleSelection,
                )

                AlbumViewMode.SMALL_GRID -> AlbumGrid(
                    albums = sortedAlbums,
                    columns = 3,
                    showFullInfo = false,
                    selectedKeys = selectedKeys,
                    onAlbumClick = { album ->
                        if (isSelectionMode) toggleSelection(album) else onAlbumClick(album)
                    },
                    onAlbumLongClick = ::toggleSelection,
                )

                AlbumViewMode.BIG_GRID -> AlbumGrid(
                    albums = sortedAlbums,
                    columns = 2,
                    showFullInfo = true,
                    selectedKeys = selectedKeys,
                    onAlbumClick = { album ->
                        if (isSelectionMode) toggleSelection(album) else onAlbumClick(album)
                    },
                    onAlbumLongClick = ::toggleSelection,
                )

                AlbumViewMode.ARTIST_CAROUSEL -> AlbumArtistCarouselList(
                    carousels = artistCarousels,
                    onArtistClick = onArtistClick,
                    onAlbumClick = onAlbumClick,
                )
            }
        }
    }
}

@Composable
private fun AlbumListControlsHeader(
    albumCount: Int,
    viewMode: AlbumViewMode,
    sortOption: AlbumSortOption,
    sortDirection: SortDirection,
    onViewModeSelected: (AlbumViewMode) -> Unit,
    onSortOptionSelected: (AlbumSortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
) {
    var viewMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (albumCount == 1) "1 album" else "$albumCount albums",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box {
                TextButton(onClick = { viewMenuExpanded = true }) {
                    Text(text = "View: ${viewMode.label}")
                }
                DropdownMenu(
                    expanded = viewMenuExpanded,
                    onDismissRequest = { viewMenuExpanded = false },
                ) {
                    AlbumViewMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.label,
                                    fontWeight = if (mode == viewMode) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                viewMenuExpanded = false
                                onViewModeSelected(mode)
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = viewMode != AlbumViewMode.ARTIST_CAROUSEL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = option == sortOption,
                            onClick = { onSortOptionSelected(option) },
                            label = { Text(option.label) },
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = onToggleSortDirection) {
                    Text(text = if (sortDirection == SortDirection.Ascending) "↑ Asc" else "↓ Desc")
                }
            }
        }
    }
}

@Composable
private fun AlbumClassicList(
    albums: List<Album>,
    favoriteAlbumRefs: Set<String>,
    selectedKeys: Set<String>,
    isSelectionMode: Boolean,
    onAlbumClick: (Album) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
    onPlayAlbum: (Album) -> Unit,
    onAddToFavorites: (Album) -> Unit,
    onSelectAlbum: (Album) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(albums, key = ::albumKey) { album ->
            AlbumClassicRowItem(
                album = album,
                isFavorite = album.favoriteRef in favoriteAlbumRefs,
                isSelected = albumKey(album) in selectedKeys,
                isSelectionMode = isSelectionMode,
                onClick = { onAlbumClick(album) },
                onLongClick = { onAlbumLongClick(album) },
                onPlay = { onPlayAlbum(album) },
                onAddToFavorites = { onAddToFavorites(album) },
                onSelect = { onSelectAlbum(album) },
            )
        }
    }
}

@Composable
private fun AlbumClassicRowItem(
    album: Album,
    isFavorite: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit,
    onAddToFavorites: () -> Unit,
    onSelect: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(12.dp)
    val rowBackground = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowBackground)
            .let { if (isSelected) it.border(2.dp, MaterialTheme.colorScheme.primary, rowShape) else it }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumCoverPlaceholder(
            size = 48.dp,
            iconSize = 24.dp,
            isSelected = isSelected,
            badgeCentered = true,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.albumArtist.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            album.trackCount?.let { count ->
                Text(
                    text = formatTrackCount(count),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        if (isFavorite && !isSelectionMode) {
            Icons.Favorite(
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
                description = "Favorited",
            )
            Spacer(modifier = Modifier.width(4.dp))
        }

        if (!isSelectionMode) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icons.MoreVert(
                        modifier = Modifier.size(20.dp),
                        description = "Options for ${album.name}",
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Play") },
                        onClick = {
                            menuExpanded = false
                            onPlay()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                        onClick = {
                            menuExpanded = false
                            onAddToFavorites()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Select") },
                        onClick = {
                            menuExpanded = false
                            onSelect()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumGrid(
    albums: List<Album>,
    columns: Int,
    showFullInfo: Boolean,
    selectedKeys: Set<String>,
    onAlbumClick: (Album) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 88.dp),
        horizontalArrangement = Arrangement.spacedBy(if (columns == 3) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (columns == 3) 10.dp else 12.dp),
    ) {
        items(albums, key = ::albumKey) { album ->
            AlbumGridItem(
                album = album,
                showFullInfo = showFullInfo,
                isSelected = albumKey(album) in selectedKeys,
                onClick = { onAlbumClick(album) },
                onLongClick = { onAlbumLongClick(album) },
            )
        }
    }
}

@Composable
private fun AlbumGridItem(
    album: Album,
    showFullInfo: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val cardShape = RoundedCornerShape(12.dp)
    val cardBackground = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBackground)
            .let { if (isSelected) it.border(2.dp, MaterialTheme.colorScheme.primary, cardShape) else it }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp),
    ) {
        AlbumCoverSquare(
            iconSize = if (showFullInfo) 48.dp else 36.dp,
            isSelected = isSelected,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = album.name,
            style = if (showFullInfo) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = album.albumArtist.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showFullInfo) {
            album.trackCount?.let { count ->
                Text(
                    text = formatTrackCount(count),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AlbumArtistCarouselList(
    carousels: List<ArtistAlbumCarousel>,
    onArtistClick: (Artist) -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(carousels, key = { it.artist.name }) { carousel ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onArtistClick(carousel.artist) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = carousel.artist.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (carousel.albums.size == 1) "1 album" else "${carousel.albums.size} albums",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(carousel.albums, key = ::albumKey) { album ->
                        AlbumCarouselCard(
                            album = album,
                            onClick = { onAlbumClick(album) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumCarouselCard(
    album: Album,
    onClick: () -> Unit,
) {
    val cardShape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        AlbumCoverSquare(iconSize = 40.dp, isSelected = false)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumCoverSquare(
    iconSize: Dp,
    isSelected: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icons.Album(
            modifier = Modifier.size(iconSize),
            tint = if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icons.Check(
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun AlbumCoverPlaceholder(
    size: Dp,
    iconSize: Dp,
    isSelected: Boolean,
    badgeCentered: Boolean,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected && badgeCentered) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icons.Check(
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        } else {
            Icons.Album(
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlbumListEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icons.Album(
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "No albums in library yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val samplePreviewAlbums = listOf(
    Album("Discovery", Artist("Daft Punk"), trackCount = 14, date = 2001),
    Album("Random Access Memories", Artist("Daft Punk"), trackCount = 13, date = 2013),
    Album("The Dark Side of the Moon", Artist("Pink Floyd"), trackCount = 10, date = 1973),
    Album("OK Computer", Artist("Radiohead"), trackCount = 12, date = 1997),
    Album("Kind of Blue", Artist("Miles Davis"), trackCount = 5, date = 1959),
)

@Preview(showBackground = true)
@Composable
fun AlbumListBigGridPreview() {
    PremierKotlinAppTheme {
        AlbumListContent(albums = samplePreviewAlbums, initialViewMode = AlbumViewMode.BIG_GRID)
    }
}

@Preview(showBackground = true)
@Composable
fun AlbumListClassicPreview() {
    PremierKotlinAppTheme {
        AlbumListContent(albums = samplePreviewAlbums, initialViewMode = AlbumViewMode.CLASSIC_LIST)
    }
}

@Preview(showBackground = true)
@Composable
fun AlbumListCarouselPreview() {
    PremierKotlinAppTheme {
        AlbumListContent(albums = samplePreviewAlbums, initialViewMode = AlbumViewMode.ARTIST_CAROUSEL)
    }
}
