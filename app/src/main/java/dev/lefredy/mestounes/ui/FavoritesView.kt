package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.core.Directory
import dev.lefredy.mestounes.core.Favoritable
import dev.lefredy.mestounes.core.FavoriteType
import dev.lefredy.mestounes.core.Genre
import dev.lefredy.mestounes.core.Playlist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.registry.entity.ArtistItem
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.registry.entity.TrackWithArtist
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class FavoriteFilter(
    val label: String,
    val type: FavoriteType?,
) {
    ALL("All", null),
    TRACKS("Tracks", FavoriteType.TRACK),
    ALBUMS("Albums", FavoriteType.ALBUM),
    ARTISTS("Artists", FavoriteType.ARTIST),
    GENRES("Genres", FavoriteType.GENRE),
    PLAYLISTS("Playlists", FavoriteType.PLAYLIST),
    DIRECTORIES("Folders", FavoriteType.DIRECTORY),
}

@Composable
fun FavoritesView(
    onAlbumClick: (Album) -> Unit = {},
    onGenreClick: (Genre) -> Unit = {},
    onPlaylistClick: (Playlist) -> Unit = {},
    onDirectoryClick: (Directory) -> Unit = {},
    onArtistClick: ((Artist) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaPlayer = remember { MediaPlayer.require() }

    val favoritesFlow = remember(context) {
        LocalLibrary.require(context)
            .getFavoritesAsync()
            .catch { e ->
                Log.e("FavoritesView", "Failed to load favorites", e)
                emit(emptyList())
            }
    }
    val favorites by favoritesFlow.collectAsState(initial = emptyList())

    fun playItem(item: Favoritable, favoriteTracks: List<Track>) {
        scope.launch {
            try {
                when (item) {
                    is Track -> {
                        val queue = favoriteTracks.ifEmpty { listOf(item) }
                        val startIndex = queue.indexOf(item).coerceAtLeast(0)
                        mediaPlayer.loadQueue(queue, at = startIndex, ms = 0L, origin = "Favorites@tracks")
                        mediaPlayer.executePlay()
                    }
                    is Album -> {
                        val tracks = groupAlbumTracksByDisc(item.getTracks()).flatMap { it.tracks }
                        if (tracks.isNotEmpty()) {
                            mediaPlayer.loadQueue(tracks, at = 0, ms = 0L, origin = "Album@${item.albumArtist.name}:${item.name}")
                            mediaPlayer.executePlay()
                        }
                    }
                    is Artist -> {
                        val tracks = item.getTracks()
                        if (tracks.isNotEmpty()) {
                            mediaPlayer.loadQueue(tracks, at = 0, ms = 0L, origin = "Artist@${item.name}")
                            mediaPlayer.executePlay()
                        }
                    }
                    is Genre -> {
                        val tracks = item.getTracks().sortedBy { it.title.lowercase() }
                        if (tracks.isNotEmpty()) {
                            mediaPlayer.loadQueue(tracks, at = 0, ms = 0L, origin = "Genre@${item.name}")
                            mediaPlayer.executePlay()
                        }
                    }
                    is Playlist -> {
                        val tracks = LocalLibrary.require(context).getPlaylistTracks(item)
                        if (tracks.isNotEmpty()) {
                            mediaPlayer.loadQueue(tracks, at = 0, ms = 0L, origin = "Playlist@${item.id}")
                            mediaPlayer.executePlay()
                        }
                    }
                    is Directory -> {
                        val tracks = sortDirectoryTracks(item.getTracks())
                        if (tracks.isNotEmpty()) {
                            mediaPlayer.loadQueue(tracks, at = 0, ms = 0L, origin = "Directory@${item.directory}")
                            mediaPlayer.executePlay()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FavoritesView", "Failed to play favorite item ${item.favoriteRef}", e)
            }
        }
    }

    suspend fun resolveItemTracks(item: Favoritable): List<Track> = when (item) {
        is Track -> listOf(item)
        is Album -> groupAlbumTracksByDisc(item.getTracks()).flatMap { it.tracks }
        is Artist -> groupArtistTracks(item.getTracks()).flatMap { it.tracks }
        is Genre -> item.getTracks().sortedBy { it.title.lowercase() }
        is Playlist -> LocalLibrary.require(context).getPlaylistTracks(item)
        is Directory -> sortDirectoryTracks(item.getTracks())
        else -> emptyList()
    }

    fun queueItem(item: Favoritable, playNext: Boolean) {
        scope.launch {
            try {
                val tracks = resolveItemTracks(item)
                if (tracks.isNotEmpty()) {
                    if (playNext) mediaPlayer.playNext(tracks) else mediaPlayer.addToQueue(tracks)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FavoritesView", "Failed to queue favorite item ${item.favoriteRef}", e)
            }
        }
    }

    FavoritesContent(
        favorites = favorites,
        currentTrack = mediaPlayer.currentTrack,
        onItemClick = { item, favoriteTracks ->
            when (item) {
                is Track -> playItem(item, favoriteTracks)
                is Album -> onAlbumClick(item)
                is Genre -> onGenreClick(item)
                is Playlist -> onPlaylistClick(item)
                is Directory -> onDirectoryClick(item)
                is Artist -> onArtistClick?.invoke(item) ?: playItem(item, favoriteTracks)
            }
        },
        onPlayItem = { item, favoriteTracks -> playItem(item, favoriteTracks) },
        onPlayNextItem = { item -> queueItem(item, playNext = true) },
        onAddToQueueItem = { item -> queueItem(item, playNext = false) },
        onRemoveFavorite = { item ->
            scope.launch {
                try {
                    item.removeFromFavorites()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("FavoritesView", "Failed to remove favorite ${item.favoriteRef}", e)
                }
            }
        },
    )
}

@Composable
fun FavoritesContent(
    favorites: List<Favoritable>,
    currentTrack: Track? = null,
    onItemClick: (Favoritable, List<Track>) -> Unit = { _, _ -> },
    onPlayItem: (Favoritable, List<Track>) -> Unit = { _, _ -> },
    onPlayNextItem: (Favoritable) -> Unit = {},
    onAddToQueueItem: (Favoritable) -> Unit = {},
    onRemoveFavorite: (Favoritable) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(FavoriteFilter.ALL) }

    val filteredFavorites = remember(favorites, selectedFilter) {
        val type = selectedFilter.type
        if (type == null) favorites else favorites.filter { it.favoriteType == type }
    }
    val favoriteTracks = remember(favorites) {
        favorites.filterIsInstance<Track>()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FavoriteFilter.entries.forEach { filter ->
                FilterChip(
                    selected = filter == selectedFilter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                )
            }
        }

        if (filteredFavorites.isEmpty()) {
            FavoritesEmptyState(
                hasAnyFavorites = favorites.isNotEmpty(),
                filterLabel = selectedFilter.label,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(
                    items = filteredFavorites,
                    key = { "${it.favoriteType.dbValue}:${it.favoriteRef}" },
                    contentType = { it.favoriteType.dbValue },
                ) { item ->
                    when (item) {
                        is Track -> TrackListItem(
                            track = item,
                            isPlaying = currentTrack?.sameAs(item) == true,
                            isFavorite = true,
                            onClick = { onItemClick(item, favoriteTracks) },
                            onToggleFavorite = { onRemoveFavorite(item) },
                            onPlayNext = { onPlayNextItem(item) },
                            onAddToQueue = { onAddToQueueItem(item) },
                        )
                        is Album -> FavoriteCollectionRow(
                            title = item.name,
                            subtitle = "Album · ${item.albumArtist.name}",
                            icon = {
                                Icons.Album(
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            },
                            onClick = { onItemClick(item, favoriteTracks) },
                            onPlay = { onPlayItem(item, favoriteTracks) },
                            onPlayNext = { onPlayNextItem(item) },
                            onAddToQueue = { onAddToQueueItem(item) },
                            onRemoveFavorite = { onRemoveFavorite(item) },
                        )
                        is Artist -> FavoriteCollectionRow(
                            title = item.name,
                            subtitle = "Artist",
                            icon = {
                                Icons.Artist(
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            },
                            onClick = { onItemClick(item, favoriteTracks) },
                            onPlay = { onPlayItem(item, favoriteTracks) },
                            onPlayNext = { onPlayNextItem(item) },
                            onAddToQueue = { onAddToQueueItem(item) },
                            onRemoveFavorite = { onRemoveFavorite(item) },
                        )
                        is Genre -> FavoriteCollectionRow(
                            title = item.name.replaceFirstChar { it.titlecase() },
                            subtitle = "Genre",
                            icon = {
                                Icons.Equalizer(
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            },
                            onClick = { onItemClick(item, favoriteTracks) },
                            onPlay = { onPlayItem(item, favoriteTracks) },
                            onPlayNext = { onPlayNextItem(item) },
                            onAddToQueue = { onAddToQueueItem(item) },
                            onRemoveFavorite = { onRemoveFavorite(item) },
                        )
                        is Playlist -> FavoriteCollectionRow(
                            title = item.name,
                            subtitle = "Playlist",
                            icon = {
                                Icons.QueueMusic(
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            },
                            onClick = { onItemClick(item, favoriteTracks) },
                            onPlay = { onPlayItem(item, favoriteTracks) },
                            onPlayNext = { onPlayNextItem(item) },
                            onAddToQueue = { onAddToQueueItem(item) },
                            onRemoveFavorite = { onRemoveFavorite(item) },
                        )
                        is Directory -> FavoriteCollectionRow(
                            title = formatDirectoryDisplayPath(item.directory),
                            subtitle = "Folder",
                            icon = {
                                Icons.Folder(
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            },
                            titleOverflow = TextOverflow.StartEllipsis,
                            onClick = { onItemClick(item, favoriteTracks) },
                            onPlay = { onPlayItem(item, favoriteTracks) },
                            onPlayNext = { onPlayNextItem(item) },
                            onAddToQueue = { onAddToQueueItem(item) },
                            onRemoveFavorite = { onRemoveFavorite(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteCollectionRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRemoveFavorite: () -> Unit,
    titleOverflow: TextOverflow = TextOverflow.Ellipsis,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = titleOverflow,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icons.Favorite(
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary,
            description = "Favorited",
        )
        Spacer(modifier = Modifier.width(4.dp))

        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icons.MoreVert(description = "Options for $title")
            }
            if (menuExpanded) {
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
                        text = { Text("Play next") },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to queue") },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Remove from favorites") },
                        leadingIcon = {
                            Icons.Favorite(
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRemoveFavorite()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesEmptyState(
    hasAnyFavorites: Boolean,
    filterLabel: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icons.Favorite(
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (hasAnyFavorites) "No favorite $filterLabel" else "No favorites yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!hasAnyFavorites) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap the menu on any track, album, artist, genre, or playlist to save it here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun FavoritesPreview() {
    val sampleTrack = Track(
        TrackWithArtist(
            track = TrackEntity(
                path = "Music/Daft Punk/Discovery/01 - One More Time.mp3",
                trackId = null,
                title = "One More Time",
                mediaLength = 320_000L,
                album = "Discovery",
                albumArtist = "Daft Punk",
                composer = null,
                date = 2001,
                trackNumber = 1,
                discNumber = 1,
                comment = "",
            ),
            artists = listOf(ArtistItem("Daft Punk", 0)),
        )
    )
    val sampleFavorites: List<Favoritable> = listOf(
        sampleTrack,
        Album("Discovery", Artist("Daft Punk"), trackCount = 14, date = 2001),
        Artist("Daft Punk"),
        Genre("electronic", 24),
        Playlist(id = 1L, name = "Late Night Drive"),
    )

    PremierKotlinAppTheme {
        FavoritesContent(
            favorites = sampleFavorites,
            currentTrack = sampleTrack,
        )
    }
}
