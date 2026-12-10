package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import dev.lefredy.mestounes.core.FavoriteType
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.registry.entity.ArtistItem
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.registry.entity.TrackWithArtist
import dev.lefredy.mestounes.ui.component.SelectionBar
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun ArtistView(
    artist: Artist,
    onBack: () -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaPlayer = remember { MediaPlayer.require() }

    val albumsFlow = remember(context, artist.name) {
        LocalLibrary.require(context)
            .getAlbumsByAlbumArtistAsync(artist)
            .catch { e ->
                Log.e("ArtistView", "Failed to load albums for artist ${artist.name}", e)
                emit(emptyList())
            }
    }
    val albums by albumsFlow.collectAsState(initial = emptyList())

    val tracksFlow = remember(context, artist.name) {
        LocalLibrary.require(context)
            .getTracksByArtistAsync(artist)
            .catch { e ->
                Log.e("ArtistView", "Failed to load tracks for artist ${artist.name}", e)
                emit(emptyList())
            }
    }
    val tracks by tracksFlow.collectAsState(initial = emptyList())

    val isFavorite by remember(context, artist.favoriteRef) {
        LocalLibrary.require(context)
            .isFavoriteAsync(artist)
            .catch { emit(false) }
    }.collectAsState(initial = false)

    val favoriteTrackRefs by remember(context) {
        LocalLibrary.require(context)
            .getFavoritesByTypeAsync(FavoriteType.TRACK)
            .map { favorites -> favorites.map { it.favoriteRef }.toSet() }
            .catch { emit(emptySet()) }
    }.collectAsState(initial = emptySet())

    val origin = remember(artist.name) { "Artist@${artist.name}" }

    ArtistViewContent(
        artist = artist,
        albums = albums,
        tracks = tracks,
        currentTrack = mediaPlayer.currentTrack,
        isFavorite = isFavorite,
        favoriteTrackRefs = favoriteTrackRefs,
        onBack = onBack,
        onAlbumClick = onAlbumClick,
        onToggleFavorite = {
            scope.launch {
                try {
                    artist.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("ArtistView", "Failed to toggle favorite for artist ${artist.name}", e)
                }
            }
        },
        onPlayAll = { orderedTracks ->
            if (orderedTracks.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.loadQueue(orderedTracks, at = 0, ms = 0L, origin = origin)
                        mediaPlayer.executePlay()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("ArtistView", "Failed to play artist ${artist.name}", e)
                    }
                }
            }
        },
        onPlayRandomized = { orderedTracks ->
            if (orderedTracks.isNotEmpty()) {
                scope.launch {
                    try {
                        // Queue tracks in a random order without enabling ExoPlayer shuffle mode.
                        mediaPlayer.loadQueue(orderedTracks.shuffled(), at = 0, ms = 0L, origin = null)
                        mediaPlayer.executePlay()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("ArtistView", "Failed to randomize artist ${artist.name}", e)
                    }
                }
            }
        },
        onTrackClick = { clickedTrack, orderedTracks ->
            val startIndex = orderedTracks.indexOf(clickedTrack).coerceAtLeast(0)
            scope.launch {
                try {
                    mediaPlayer.loadQueue(orderedTracks, at = startIndex, ms = 0L, origin = origin)
                    mediaPlayer.executePlay()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("ArtistView", "Failed to play track ${clickedTrack.title}", e)
                }
            }
        },
        onPlayNext = { orderedTracks ->
            if (orderedTracks.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.playNext(orderedTracks)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("ArtistView", "Failed to play next artist ${artist.name}", e)
                    }
                }
            }
        },
        onAddArtistToQueue = { orderedTracks ->
            if (orderedTracks.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.addToQueue(orderedTracks)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("ArtistView", "Failed to add artist ${artist.name} to queue", e)
                    }
                }
            }
        },
        onPlayTrackNext = { track ->
            scope.launch {
                try {
                    mediaPlayer.playNext(track)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("ArtistView", "Failed to play next track ${track.title}", e)
                }
            }
        },
        onAddTrackToQueue = { track ->
            scope.launch {
                try {
                    mediaPlayer.addToQueue(track)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("ArtistView", "Failed to add track ${track.title} to queue", e)
                }
            }
        },
        onToggleTrackFavorite = { track ->
            scope.launch {
                try {
                    track.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("ArtistView", "Failed to toggle favorite for track ${track.title}", e)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ArtistViewContent(
    artist: Artist,
    albums: List<Album>,
    tracks: List<Track>,
    currentTrack: Track? = null,
    isFavorite: Boolean = false,
    favoriteTrackRefs: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onAlbumClick: (Album) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onPlayAll: (List<Track>) -> Unit = {},
    onPlayRandomized: (List<Track>) -> Unit = {},
    onPlayNext: (List<Track>) -> Unit = {},
    onAddArtistToQueue: (List<Track>) -> Unit = {},
    onTrackClick: (Track, List<Track>) -> Unit = { _, _ -> },
    onPlayTrackNext: (Track) -> Unit = {},
    onAddTrackToQueue: (Track) -> Unit = {},
    onToggleTrackFavorite: (Track) -> Unit = {},
) {
    val sortedAlbums = remember(albums) { sortArtistDiscography(albums) }
    val albumSections = remember(tracks) { groupArtistTracks(tracks) }
    val orderedTracks = remember(albumSections) { albumSections.flatMap { it.tracks } }
    val allTrackPaths = remember(orderedTracks) { orderedTracks.map { it.path }.toSet() }

    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedPaths.isNotEmpty()

    LaunchedEffect(allTrackPaths) {
        selectedPaths = selectedPaths.intersect(allTrackPaths)
    }

    fun toggleSelect(track: Track) {
        selectedPaths = if (track.path in selectedPaths) {
            selectedPaths - track.path
        } else {
            selectedPaths + track.path
        }
    }

    BackHandler {
        if (isSelectionMode) {
            selectedPaths = emptySet()
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = artist.name,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icons.ArrowBack()
                }
            },
        )

        AnimatedVisibility(visible = isSelectionMode) {
            SelectionBar(
                selectedCount = selectedPaths.size,
                totalCount = allTrackPaths.size,
                onClearSelection = { selectedPaths = emptySet() },
                onSelectAll = { selectedPaths = allTrackPaths },
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item(key = "artist_static_header", contentType = "static_header") {
                ArtistStaticHeader(
                    artist = artist,
                    firstTrack = orderedTracks.firstOrNull(),
                    firstAlbum = sortedAlbums.firstOrNull(),
                    trackCount = orderedTracks.size,
                    albumCount = sortedAlbums.size,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onPlayAll = { onPlayAll(orderedTracks) },
                    onPlayRandomized = { onPlayRandomized(orderedTracks) },
                    onPlayNext = { onPlayNext(orderedTracks) },
                    onAddToQueue = { onAddArtistToQueue(orderedTracks) },
                )
            }

            if (sortedAlbums.isNotEmpty()) {
                item(key = "artist_discography", contentType = "discography") {
                    ArtistDiscographyCarousel(
                        albums = sortedAlbums,
                        onAlbumClick = onAlbumClick,
                    )
                }
            }

            stickyHeader(key = "artist_sticky_actions", contentType = "sticky_actions") {
                ArtistStickyActionBar(
                    hasTracks = orderedTracks.isNotEmpty(),
                    onPlayAll = { onPlayAll(orderedTracks) },
                    onPlayRandomized = { onPlayRandomized(orderedTracks) },
                )
            }

            if (orderedTracks.isEmpty()) {
                item(key = "artist_empty", contentType = "empty") {
                    ArtistEmptyTracksState()
                }
            } else {
                albumSections.forEach { albumSection ->
                    item(
                        key = "album_header_${albumSection.key}",
                        contentType = "album_header",
                    ) {
                        ArtistAlbumSoftHeader(
                            albumName = albumSection.albumName,
                            date = albumSection.date,
                            onClick = if (!isSelectionMode) {
                                {
                                    onAlbumClick(
                                        Album(
                                            name = albumSection.albumName,
                                            albumArtist = Artist(albumSection.albumArtistName),
                                            trackCount = albumSection.tracks.size,
                                            date = albumSection.date,
                                        )
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }

                    albumSection.discSections.forEach { discSection ->
                        if (albumSection.showDiscHeaders) {
                            item(
                                key = "disc_header_${albumSection.key}_${discSection.discNumber}",
                                contentType = "disc_header",
                            ) {
                                ArtistDiscSoftHeader(discNumber = discSection.discNumber)
                            }
                        }

                        items(
                            items = discSection.tracks,
                            key = { it.path },
                            contentType = { "track" },
                        ) { track ->
                            ArtistTrackRow(
                                track = track,
                                artistName = artist.name,
                                isPlaying = currentTrack?.sameAs(track) == true,
                                isFavorite = track.favoriteRef in favoriteTrackRefs,
                                isSelected = track.path in selectedPaths,
                                isSelectionMode = isSelectionMode,
                                onClick = {
                                    if (isSelectionMode) {
                                        toggleSelect(track)
                                    } else {
                                        onTrackClick(track, orderedTracks)
                                    }
                                },
                                onLongClick = { toggleSelect(track) },
                                onSelect = { toggleSelect(track) },
                                onPlayNext = { onPlayTrackNext(track) },
                                onAddToQueue = { onAddTrackToQueue(track) },
                                onToggleFavorite = { onToggleTrackFavorite(track) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistStaticHeader(
    artist: Artist,
    firstTrack: Track?,
    firstAlbum: Album?,
    trackCount: Int,
    albumCount: Int,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayRandomized: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // TODO: Issue #22 - Replace with CoverImage(firstTrack) else CoverImage(firstAlbum)
        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            when {
                firstTrack != null -> Icons.MusicNote(
                    modifier = Modifier.size(84.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    description = "${artist.name} cover",
                )
                firstAlbum != null -> Icons.Album(
                    modifier = Modifier.size(84.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    description = "${artist.name} cover",
                )
                else -> Icons.Artist(
                    modifier = Modifier.size(84.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    description = "${artist.name} cover",
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = artist.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${formatTrackCount(trackCount)} • ${formatAlbumCount(albumCount)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onToggleFavorite) {
                Icons.Favorite(
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    description = if (isFavorite) "Remove from favorites" else "Add to favorites",
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icons.MoreVert(description = "Options for ${artist.name}")
                }
                if (menuExpanded) {
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Play") },
                            enabled = trackCount > 0,
                            onClick = {
                                menuExpanded = false
                                onPlayAll()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Play randomized") },
                            enabled = trackCount > 0,
                            onClick = {
                                menuExpanded = false
                                onPlayRandomized()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Play next") },
                            enabled = trackCount > 0,
                            onClick = {
                                menuExpanded = false
                                onPlayNext()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Add to queue") },
                            enabled = trackCount > 0,
                            onClick = {
                                menuExpanded = false
                                onAddToQueue()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistDiscographyCarousel(
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
    ) {
        Text(
            text = "Discography",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = ::albumKey) { album ->
                ArtistAlbumCarouselCard(
                    album = album,
                    onClick = { onAlbumClick(album) },
                )
            }
        }
    }
}

@Composable
private fun ArtistAlbumCarouselCard(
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
        // TODO: Issue #22 - Replace with album CoverImage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icons.Album(
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                description = "${album.name} cover",
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        album.date?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ArtistStickyActionBar(
    hasTracks: Boolean,
    onPlayAll: () -> Unit,
    onPlayRandomized: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlayAll,
                enabled = hasTracks,
                modifier = Modifier.weight(1f),
            ) {
                Icons.Play(modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play")
            }
            FilledTonalButton(
                onClick = onPlayRandomized,
                enabled = hasTracks,
                modifier = Modifier.weight(1f),
            ) {
                Icons.Shuffle(modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Randomize")
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun ArtistAlbumSoftHeader(
    albumName: String,
    date: Int?,
    onClick: (() -> Unit)?,
) {
    val label = if (date != null) "$albumName ($date)" else albumName
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .let { mod -> if (onClick != null) mod.clickable(onClick = onClick) else mod }
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ArtistDiscSoftHeader(discNumber: Int) {
    val label = if (discNumber > 0) "Disc $discNumber" else "Other tracks"
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistTrackRow(
    track: Track,
    artistName: String,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSelect: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val showArtists = remember(track, artistName) { shouldShowTrackArtists(track, artistName) }
    val artistsText = remember(track, showArtists) {
        if (showArtists) track.artists.joinToString(", ") { it.name } else ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface
            )
            .let { if (isSelected) it.border(1.dp, MaterialTheme.colorScheme.primary) else it }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isSelected -> Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icons.Check(
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        description = "Selected",
                    )
                }
                isPlaying -> Icons.Play(
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    description = "Now playing",
                )
                else -> Text(
                    text = if (track.trackNumber > 0) track.trackNumber.toString() else "–",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showArtists && artistsText.isNotEmpty()) {
                Text(
                    text = artistsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                    modifier = Modifier.size(40.dp),
                ) {
                    Icons.MoreVert(
                        modifier = Modifier.size(20.dp),
                        description = "Options for ${track.title}",
                    )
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
                                onClick()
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
                            text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                            onClick = {
                                menuExpanded = false
                                onToggleFavorite()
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
}

@Composable
private fun ArtistEmptyTracksState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icons.MusicNote(
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "No tracks found for this artist",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun sampleArtistTrack(
    title: String,
    album: String,
    date: Int?,
    trackNumber: Int,
    discNumber: Int,
    artists: List<String>,
): Track = Track(
    TrackWithArtist(
        track = TrackEntity(
            path = "Music/Daft Punk/$album/d${discNumber}_t${trackNumber}_$title.mp3",
            trackId = null,
            title = title,
            mediaLength = 240_000L,
            album = album,
            albumArtist = "Daft Punk",
            composer = null,
            date = date,
            trackNumber = trackNumber,
            discNumber = discNumber,
            comment = "",
        ),
        artists = artists.mapIndexed { index, name -> ArtistItem(name = name, index = index.toByte()) },
    )
)

@Preview(showBackground = true)
@Composable
fun ArtistViewPreview() {
    val daftPunk = Artist("Daft Punk")
    val sampleAlbums = listOf(
        Album("Discovery", daftPunk, trackCount = 14, date = 2001),
        Album("Random Access Memories", daftPunk, trackCount = 13, date = 2013),
    )
    val sampleTracks = listOf(
        sampleArtistTrack("One More Time", "Discovery", 2001, 1, 1, listOf("Daft Punk", "Romanthony")),
        sampleArtistTrack("Aerodynamic", "Discovery", 2001, 2, 1, listOf("Daft Punk")),
        sampleArtistTrack("Get Lucky", "Random Access Memories", 2013, 8, 1, listOf("Daft Punk", "Pharrell Williams", "Nile Rodgers")),
        sampleArtistTrack("Contact", "Random Access Memories", 2013, 1, 2, listOf("Daft Punk")),
    )
    PremierKotlinAppTheme {
        ArtistViewContent(
            artist = daftPunk,
            albums = sampleAlbums,
            tracks = sampleTracks,
            currentTrack = sampleTracks[0],
            isFavorite = true,
            favoriteTrackRefs = setOf(sampleTracks[0].favoriteRef),
        )
    }
}
