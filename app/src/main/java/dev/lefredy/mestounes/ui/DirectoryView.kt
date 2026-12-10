package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import dev.lefredy.mestounes.core.Directory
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

fun formatDirectoryDisplayPath(directoryPath: String): String =
    directoryPath.trimEnd('/').ifBlank { "/" }

fun trackFilename(track: Track): String =
    track.path.substringAfterLast('/')

fun sortDirectoryTracks(tracks: List<Track>): List<Track> =
    tracks.sortedBy { trackFilename(it).lowercase() }

@Composable
fun DirectoryView(
    directoryPath: String,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val directory = remember(directoryPath) { Directory(directoryPath) }
    val tracks by remember(context, directoryPath) {
        LocalLibrary.require(context)
            .getTracksByDirectoryAsync(directory)
            .catch { e ->
                Log.e("DirectoryView", "Failed to load tracks for directory: $directoryPath", e)
                emit(emptyList())
            }
    }.collectAsState(initial = emptyList())

    val mediaPlayer = remember { MediaPlayer.require() }
    val scope = rememberCoroutineScope()

    val isFavorite by remember(context, directoryPath) {
        LocalLibrary.require(context)
            .isFavoriteAsync(directory)
            .catch { emit(false) }
    }.collectAsState(initial = false)

    val favoriteTrackRefs by remember(context) {
        LocalLibrary.require(context)
            .getFavoritesByTypeAsync(FavoriteType.TRACK)
            .map { favorites -> favorites.map { it.favoriteRef }.toSet() }
            .catch { emit(emptySet()) }
    }.collectAsState(initial = emptySet())

    fun playTracks(queue: List<Track>, startIndex: Int, origin: String?) {
        if (queue.isEmpty()) return
        scope.launch {
            try {
                mediaPlayer.loadQueue(queue, startIndex, 0L, origin)
                mediaPlayer.executePlay()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DirectoryView", "Failed to play directory: $directoryPath", e)
            }
        }
    }

    DirectoryContent(
        directoryPath = directoryPath,
        tracks = tracks,
        currentTrack = mediaPlayer.currentTrack,
        isFavorite = isFavorite,
        favoriteTrackRefs = favoriteTrackRefs,
        onBack = onBack,
        onPlay = { ordered, index -> playTracks(ordered, index, "Directory@$directoryPath") },
        onPlayRandomized = { ordered -> playTracks(ordered.shuffled(), 0, origin = null) },
        onPlayNext = { ordered ->
            if (ordered.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.playNext(ordered)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("DirectoryView", "Failed to play next directory: $directoryPath", e)
                    }
                }
            }
        },
        onAddToQueue = { ordered ->
            if (ordered.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.addToQueue(ordered)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("DirectoryView", "Failed to add directory to queue: $directoryPath", e)
                    }
                }
            }
        },
        onToggleFavorite = {
            scope.launch {
                try {
                    directory.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("DirectoryView", "Failed to toggle favorite for directory: $directoryPath", e)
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
                    Log.e("DirectoryView", "Failed to play next track: ${track.title}", e)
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
                    Log.e("DirectoryView", "Failed to add track to queue: ${track.title}", e)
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
                    Log.e("DirectoryView", "Failed to toggle favorite for track: ${track.title}", e)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DirectoryContent(
    directoryPath: String,
    tracks: List<Track>,
    currentTrack: Track? = null,
    isFavorite: Boolean = false,
    favoriteTrackRefs: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onPlay: (orderedTracks: List<Track>, startIndex: Int) -> Unit = { _, _ -> },
    onPlayRandomized: (orderedTracks: List<Track>) -> Unit = {},
    onPlayNext: (orderedTracks: List<Track>) -> Unit = {},
    onAddToQueue: (orderedTracks: List<Track>) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onPlayTrackNext: (Track) -> Unit = {},
    onAddTrackToQueue: (Track) -> Unit = {},
    onToggleTrackFavorite: (Track) -> Unit = {},
) {
    val sortedTracks = remember(tracks) { sortDirectoryTracks(tracks) }
    val displayPath = remember(directoryPath) { formatDirectoryDisplayPath(directoryPath) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = { Text(displayPath, maxLines = 1, overflow = TextOverflow.StartEllipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icons.ArrowBack() } },
        )

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            item(key = "static_header") {
                DirectoryStaticHeader(
                    directoryPath = displayPath,
                    firstTrack = sortedTracks.firstOrNull(),
                    trackCount = sortedTracks.size,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onPlay = { onPlay(sortedTracks, 0) },
                    onPlayRandomized = { onPlayRandomized(sortedTracks) },
                    onPlayNext = { onPlayNext(sortedTracks) },
                    onAddToQueue = { onAddToQueue(sortedTracks) },
                )
            }

            stickyHeader(key = "sticky_header") {
                DirectoryStickyHeader(
                    enabled = sortedTracks.isNotEmpty(),
                    onPlay = { onPlay(sortedTracks, 0) },
                    onPlayRandomized = { onPlayRandomized(sortedTracks) },
                )
            }

            if (sortedTracks.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No tracks in this directory",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(sortedTracks, key = { _, track -> track.path }) { index, track ->
                    DirectoryTrackRow(
                        track = track,
                        isPlaying = currentTrack?.sameAs(track) == true,
                        isFavorite = track.favoriteRef in favoriteTrackRefs,
                        onClick = { onPlay(sortedTracks, index) },
                        onPlayNext = { onPlayTrackNext(track) },
                        onAddToQueue = { onAddTrackToQueue(track) },
                        onToggleFavorite = { onToggleTrackFavorite(track) },
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(88.dp))
            }
        }
    }
}

@Composable
private fun DirectoryStaticHeader(
    directoryPath: String,
    firstTrack: Track?,
    trackCount: Int,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
    onPlayRandomized: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // TODO: Issue #22 - Replace with firstTrack cover artwork when CoverImage is implemented
        Box(
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (firstTrack != null) {
                Icons.MusicNote(
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Icons.Folder(
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = directoryPath,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (trackCount == 1) "1 track" else "$trackCount tracks",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleFavorite) {
                Icons.Favorite(
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    description = if (isFavorite) "Remove from favorites" else "Add to favorites",
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icons.MoreVert(description = "Options for $directoryPath")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Play") },
                        enabled = trackCount > 0,
                        onClick = { menuExpanded = false; onPlay() },
                    )
                    DropdownMenuItem(
                        text = { Text("Play randomized") },
                        enabled = trackCount > 0,
                        onClick = { menuExpanded = false; onPlayRandomized() },
                    )
                    DropdownMenuItem(
                        text = { Text("Play next") },
                        enabled = trackCount > 0,
                        onClick = { menuExpanded = false; onPlayNext() },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to queue") },
                        enabled = trackCount > 0,
                        onClick = { menuExpanded = false; onAddToQueue() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                        onClick = { menuExpanded = false; onToggleFavorite() },
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectoryStickyHeader(
    enabled: Boolean,
    onPlay: () -> Unit,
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlay,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            ) {
                Icons.Play(Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play")
            }
            FilledTonalButton(
                onClick = onPlayRandomized,
                enabled = enabled,
                modifier = Modifier.weight(1f),
            ) {
                Icons.Shuffle(Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Randomize")
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun DirectoryTrackRow(
    track: Track,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val filename = remember(track.path) { trackFilename(track) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, end = 20.dp, bottom = 8.dp),
    ) {
        // TODO: Issue #22 - Replace with track CoverImage
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (isPlaying) {
                Icons.Play(
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    description = "Play icon",
                )
            } else {
                Icons.MusicNote(
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    description = "Track Cover",
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = filename,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (isFavorite) {
            Icons.Favorite(
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
                description = "Favorited",
            )
            Spacer(modifier = Modifier.width(4.dp))
        }

        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = { menuExpanded = true }) {
                Icons.MoreVert(description = "Options for $filename")
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Play") },
                    onClick = { menuExpanded = false; onClick() },
                )
                DropdownMenuItem(
                    text = { Text("Play next") },
                    onClick = { menuExpanded = false; onPlayNext() },
                )
                DropdownMenuItem(
                    text = { Text("Add to queue") },
                    onClick = { menuExpanded = false; onAddToQueue() },
                )
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                    onClick = { menuExpanded = false; onToggleFavorite() },
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DirectoryViewPreview() {
    val tracks = listOf(
        "01 - One More Time.mp3",
        "02 - Aerodynamic.mp3",
        "03 - Digital Love.mp3",
    ).map { filename ->
        Track(
            TrackWithArtist(
                track = TrackEntity(
                    path = "Music/Daft Punk/Discovery/$filename",
                    trackId = null,
                    title = filename.removeSuffix(".mp3"),
                    mediaLength = 210_000L,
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
    }
    PremierKotlinAppTheme {
        DirectoryContent(
            directoryPath = "Music/Daft Punk/Discovery/",
            tracks = tracks,
            currentTrack = tracks[1],
            isFavorite = true,
        )
    }
}
