package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.FavoriteType
import dev.lefredy.mestounes.core.Genre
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
fun GenreView(
    genreName: String,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val genre = remember(genreName) { Genre(genreName) }
    val tracks by remember(context, genreName) {
        LocalLibrary.require(context)
            .getTracksByGenreAsync(genre)
            .catch { e ->
                Log.e("GenreView", "Failed to load tracks for genre: $genreName", e)
                emit(emptyList())
            }
    }.collectAsState(initial = emptyList())

    val mediaPlayer = remember { MediaPlayer.require() }
    val scope = rememberCoroutineScope()

    val isFavorite by remember(context, genreName) {
        LocalLibrary.require(context)
            .isFavoriteAsync(genre)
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
            mediaPlayer.loadQueue(queue, startIndex, 0L, origin)
            mediaPlayer.executePlay()
        }
    }

    GenreContent(
        genreName = genreName,
        tracks = tracks,
        currentTrack = mediaPlayer.currentTrack,
        isFavorite = isFavorite,
        favoriteTrackRefs = favoriteTrackRefs,
        onBack = onBack,
        onPlay = { ordered, index -> playTracks(ordered, index, "Genre@$genreName") },
        onPlayRandomized = { ordered -> playTracks(ordered.shuffled(), 0, origin = null) },
        onToggleFavorite = {
            scope.launch {
                try {
                    genre.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("GenreView", "Failed to toggle favorite for genre: $genreName", e)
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
                    Log.e("GenreView", "Failed to toggle favorite for track: ${track.title}", e)
                }
            }
        },
        onPlayNext = { ordered ->
            if (ordered.isNotEmpty()) {
                scope.launch {
                    try {
                        mediaPlayer.playNext(ordered)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("GenreView", "Failed to queue next for genre: $genreName", e)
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
                        Log.e("GenreView", "Failed to add genre $genreName to queue", e)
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
                    Log.e("GenreView", "Failed to play next track: ${track.title}", e)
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
                    Log.e("GenreView", "Failed to add track ${track.title} to queue", e)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GenreContent(
    genreName: String,
    tracks: List<Track>,
    currentTrack: Track? = null,
    isFavorite: Boolean = false,
    favoriteTrackRefs: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onPlay: (orderedTracks: List<Track>, startIndex: Int) -> Unit = { _, _ -> },
    onPlayRandomized: (orderedTracks: List<Track>) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onToggleTrackFavorite: (Track) -> Unit = {},
    onPlayNext: (List<Track>) -> Unit = {},
    onAddToQueue: (List<Track>) -> Unit = {},
    onPlayTrackNext: (Track) -> Unit = {},
    onAddTrackToQueue: (Track) -> Unit = {},
) {
    val sortedTracks = remember(tracks) { tracks.sortedBy { it.title.lowercase() } }
    val displayName = remember(genreName) { genreName.replaceFirstChar { it.titlecase() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = { Text(displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icons.ArrowBack() } },
        )

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            item(key = "static_header") {
                GenreStaticHeader(
                    genreName = displayName,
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
                GenreStickyHeader(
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
                            text = "No tracks in this genre",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(sortedTracks, key = { _, track -> track.path }) { index, track ->
                    TrackListItem(
                        track = track,
                        isPlaying = currentTrack?.sameAs(track) == true,
                        isFavorite = track.favoriteRef in favoriteTrackRefs,
                        onClick = { onPlay(sortedTracks, index) },
                        onToggleFavorite = { onToggleTrackFavorite(track) },
                        onPlayNext = { onPlayTrackNext(track) },
                        onAddToQueue = { onAddTrackToQueue(track) },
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
private fun GenreStaticHeader(
    genreName: String,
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
                Icons.Equalizer(
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = genreName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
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
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icons.MoreVert(description = "Options for $genreName")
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
private fun GenreStickyHeader(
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

@Preview(showBackground = true)
@Composable
fun GenreViewPreview() {
    val tracks = listOf("One More Time", "aerodynamic", "Digital Love").map { title ->
        Track(
            TrackWithArtist(
                track = TrackEntity(
                    path = "Music/Daft Punk/$title.mp3",
                    trackId = null,
                    title = title,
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
        GenreContent(genreName = "electronic", tracks = tracks, currentTrack = tracks[1], isFavorite = true)
    }
}