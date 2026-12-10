package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun AlbumView(
    album: Album,
    onBack: () -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaPlayer = remember { MediaPlayer.require() }
    val tracksFlow = remember(context, album.name, album.albumArtist.name) {
        LocalLibrary.require(context)
            .getTracksByAlbumAsync(album)
            .catch { e ->
                Log.e("AlbumView", "Failed to load tracks for album ${album.name}", e)
                emit(emptyList())
            }
    }
    val tracks by tracksFlow.collectAsState(initial = emptyList())
    val isFavorite by remember(context, album.favoriteRef) {
        LocalLibrary.require(context)
            .isFavoriteAsync(album)
            .catch { emit(false) }
    }.collectAsState(initial = false)
    val favoriteTrackRefs by remember(context) {
        LocalLibrary.require(context)
            .getFavoritesByTypeAsync(FavoriteType.TRACK)
            .map { favorites -> favorites.map { it.favoriteRef }.toSet() }
            .catch { emit(emptySet()) }
    }.collectAsState(initial = emptySet())
    val origin = remember(album.name, album.albumArtist.name) {
        "Album@${album.albumArtist.name}:${album.name}"
    }

    AlbumViewContent(
        album = album,
        tracks = tracks,
        currentTrack = mediaPlayer.currentTrack,
        isFavorite = isFavorite,
        favoriteTrackRefs = favoriteTrackRefs,
        onBack = onBack,
        onArtistClick = onArtistClick,
        onToggleFavorite = {
            scope.launch {
                try {
                    album.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("AlbumView", "Failed to toggle favorite for album ${album.name}", e)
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
                        Log.e("AlbumView", "Failed to play album ${album.name}", e)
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
                        Log.e("AlbumView", "Failed to randomize album ${album.name}", e)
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
                    Log.e("AlbumView", "Failed to play track ${clickedTrack.title}", e)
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
                        Log.e("AlbumView", "Failed to play next album ${album.name}", e)
                    }
                }
            }
        },
        onAddAlbumToQueue = { orderedTracks ->
            if (orderedTracks.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.addToQueue(orderedTracks)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("AlbumView", "Failed to add album ${album.name} to queue", e)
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
                    Log.e("AlbumView", "Failed to play next track ${track.title}", e)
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
                    Log.e("AlbumView", "Failed to add track ${track.title} to queue", e)
                }
            }
        },
        onAddTrackToFavorites = { track ->
            scope.launch {
                try {
                    track.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("AlbumView", "Failed to toggle favorite for track ${track.title}", e)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AlbumViewContent(
    album: Album,
    tracks: List<Track>,
    currentTrack: Track? = null,
    isFavorite: Boolean = false,
    favoriteTrackRefs: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onPlayAll: (List<Track>) -> Unit = {},
    onPlayRandomized: (List<Track>) -> Unit = {},
    onPlayNext: (List<Track>) -> Unit = {},
    onAddAlbumToQueue: (List<Track>) -> Unit = {},
    onTrackClick: (Track, List<Track>) -> Unit = { _, _ -> },
    onPlayTrackNext: (Track) -> Unit = {},
    onAddTrackToQueue: (Track) -> Unit = {},
    onAddTrackToFavorites: (Track) -> Unit = {},
) {
    val discSections = remember(tracks) { groupAlbumTracksByDisc(tracks) }
    val orderedTracks = remember(discSections) { discSections.flatMap { it.tracks } }
    val trackCount = if (orderedTracks.isNotEmpty()) orderedTracks.size else (album.trackCount ?: 0)
    val discCount = countAlbumDiscs(orderedTracks)
    val showDiscHeaders = discSections.size > 1 || (discSections.size == 1 && discSections.first().discNumber > 0)

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = album.name,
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item(key = "album_static_header") {
                AlbumStaticHeader(
                    album = album,
                    trackCount = trackCount,
                    discCount = discCount,
                    isFavorite = isFavorite,
                    onArtistClick = { onArtistClick(album.albumArtist) },
                    onToggleFavorite = onToggleFavorite,
                    onPlayAll = { onPlayAll(orderedTracks) },
                    onPlayRandomized = { onPlayRandomized(orderedTracks) },
                    onPlayNext = { onPlayNext(orderedTracks) },
                    onAddToQueue = { onAddAlbumToQueue(orderedTracks) },
                )
            }

            stickyHeader(key = "album_sticky_actions") {
                AlbumStickyActionBar(
                    hasTracks = orderedTracks.isNotEmpty(),
                    onPlayAll = { onPlayAll(orderedTracks) },
                    onPlayRandomized = { onPlayRandomized(orderedTracks) },
                )
            }

            if (orderedTracks.isEmpty()) {
                item(key = "album_empty") {
                    AlbumEmptyTracksState()
                }
            } else {
                discSections.forEach { section ->
                    if (showDiscHeaders) {
                        item(key = "disc_header_${section.discNumber}") {
                            AlbumDiscHeader(discNumber = section.discNumber)
                        }
                    }
                    items(section.tracks, key = { it.path }) { track ->
                        AlbumTrackRow(
                            track = track,
                            fallbackArtist = album.albumArtist.name,
                            isPlaying = track == currentTrack,
                            isFavorite = track.favoriteRef in favoriteTrackRefs,
                            onClick = { onTrackClick(track, orderedTracks) },
                            onPlayNext = { onPlayTrackNext(track) },
                            onAddToQueue = { onAddTrackToQueue(track) },
                            onAddToFavorites = { onAddTrackToFavorites(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumStaticHeader(
    album: Album,
    trackCount: Int,
    discCount: Int,
    isFavorite: Boolean,
    onArtistClick: () -> Unit,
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
        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icons.Album(
                modifier = Modifier.size(84.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                description = "${album.name} cover",
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = album.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = album.albumArtist.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onArtistClick)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        val metadataParts = buildList {
            album.date?.let { add(it.toString()) }
            add(formatTrackCount(trackCount))
            if (discCount > 0) add(formatDiscCount(discCount))
        }
        Text(
            text = metadataParts.joinToString(" • "),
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
                    Icons.MoreVert(description = "Album options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Play") },
                        onClick = {
                            menuExpanded = false
                            onPlayAll()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Play randomized") },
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

@Composable
private fun AlbumStickyActionBar(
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
private fun AlbumDiscHeader(discNumber: Int) {
    val label = if (discNumber > 0) "Disc $discNumber" else "Other tracks"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun AlbumTrackRow(
    track: Track,
    fallbackArtist: String,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToFavorites: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val artistsText = track.artists
        .joinToString(", ") { it.name }
        .ifBlank { fallbackArtist }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isPlaying) {
                Icons.Play(
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                    description = "Now playing",
                )
            } else {
                Text(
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
            Text(
                text = artistsText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isFavorite) {
            Icons.Favorite(
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
                description = "Favorited",
            )
            Spacer(modifier = Modifier.width(4.dp))
        }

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
                        onAddToFavorites()
                    },
                )
            }
        }
    }
}

@Composable
private fun AlbumEmptyTracksState() {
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
            text = "No tracks found in this album",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun sampleAlbumTrack(title: String, trackNumber: Int, discNumber: Int): Track = Track(
    TrackWithArtist(
        track = TrackEntity(
            path = "Music/Daft Punk/Discovery/d${discNumber}_t${trackNumber}_$title.mp3",
            trackId = null,
            title = title,
            mediaLength = 240_000L,
            album = "Discovery",
            albumArtist = "Daft Punk",
            composer = null,
            date = 2001,
            trackNumber = trackNumber,
            discNumber = discNumber,
            comment = "",
        ),
        artists = listOf(ArtistItem(name = "Daft Punk", index = 0)),
    )
)

@Preview(showBackground = true)
@Composable
fun AlbumViewPreview() {
    val sampleAlbum = Album("Discovery", Artist("Daft Punk"), trackCount = 4, date = 2001)
    val sampleTracks = listOf(
        sampleAlbumTrack("One More Time", trackNumber = 1, discNumber = 1),
        sampleAlbumTrack("Aerodynamic", trackNumber = 2, discNumber = 1),
        sampleAlbumTrack("Digital Love", trackNumber = 1, discNumber = 2),
        sampleAlbumTrack("Harder Better Faster Stronger", trackNumber = 2, discNumber = 2),
    )
    PremierKotlinAppTheme {
        AlbumViewContent(
            album = sampleAlbum,
            tracks = sampleTracks,
            currentTrack = sampleTracks[0],
        )
    }
}
