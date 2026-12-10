package dev.lefredy.mestounes.ui

import android.text.format.DateUtils
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Playlist
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.registry.entity.ArtistItem
import dev.lefredy.mestounes.registry.entity.PlaylistEntity
import dev.lefredy.mestounes.registry.entity.TrackEntity
import dev.lefredy.mestounes.registry.entity.TrackWithArtist
import dev.lefredy.mestounes.ui.component.SelectionBar
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class PlaylistSort(val label: String) {
    DEFAULT("Order"),
    TITLE("Title"),
    ARTIST("Artist"),
    DATE("Year"),
}

@Composable
fun PlaylistView(
    playlist: Playlist,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val mediaPlayer = remember { MediaPlayer.require() }
    val scope = rememberCoroutineScope()

    var loadedPlaylist by remember(playlist.id) { mutableStateOf(playlist) }
    var tracks by remember(playlist.id) { mutableStateOf<List<Track>>(emptyList()) }

    LaunchedEffect(context, playlist.id) {
        try {
            val full = LocalLibrary.require(context).getPlaylist(playlist.id) ?: playlist
            full.fetchTracks()
            loadedPlaylist = full
            tracks = full.tracks.orEmpty().toList()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PlaylistView", "Failed to load playlist ${playlist.id}", e)
        }
    }

    val isFavorite by remember(context, loadedPlaylist.favoriteRef) {
        LocalLibrary.require(context).isFavoriteAsync(loadedPlaylist).catch { emit(false) }
    }.collectAsState(initial = false)

    fun playQueue(queue: List<Track>, index: Int, origin: String?) {
        if (queue.isEmpty()) return
        scope.launch {
            try {
                mediaPlayer.loadQueue(queue, index, 0L, origin)
                mediaPlayer.executePlay()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PlaylistView", "Failed to play playlist", e)
            }
        }
    }

    PlaylistContent(
        playlist = loadedPlaylist,
        tracks = tracks,
        currentTrack = mediaPlayer.currentTrack,
        isFavorite = isFavorite,
        onBack = onBack,
        onPlay = { ordered, index, sort ->
            playQueue(ordered, index, "Playlist@${loadedPlaylist.id}:${sort.name}:${loadedPlaylist.updatedAt}")
        },
        onPlayRandomized = { ordered -> playQueue(ordered.shuffled(), 0, null) },
        onToggleFavorite = {
            scope.launch {
                try { loadedPlaylist.toggleFavorite() }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { Log.e("PlaylistView", "Failed to toggle favorite", e) }
            }
        },
        onSaveTracks = { updatedTracks ->
            val previousTracks = tracks
            val previousUpdatedAt = loadedPlaylist.updatedAt
            scope.launch {
                try {
                    loadedPlaylist.tracks = updatedTracks.toMutableList()
                    loadedPlaylist.saveWithTracks()
                    val refreshed = LocalLibrary.require(context).getPlaylist(loadedPlaylist.id)
                    if (refreshed != null) {
                        refreshed.fetchTracks()
                        loadedPlaylist = refreshed
                        tracks = refreshed.tracks.orEmpty().toList()
                    } else {
                        tracks = updatedTracks
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    loadedPlaylist.tracks = previousTracks.toMutableList()
                    loadedPlaylist.updatedAt = previousUpdatedAt
                    tracks = previousTracks
                    Log.e("PlaylistView", "Failed to save playlist order", e)
                }
            }
        },
        onDelete = {
            scope.launch {
                try {
                    loadedPlaylist.delete()
                    onBack()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PlaylistView", "Failed to delete playlist", e)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlaylistContent(
    playlist: Playlist,
    tracks: List<Track>,
    currentTrack: Track? = null,
    isFavorite: Boolean = false,
    onBack: () -> Unit = {},
    onPlay: (List<Track>, Int, PlaylistSort) -> Unit = { _, _, _ -> },
    onPlayRandomized: (List<Track>) -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onSaveTracks: (List<Track>) -> Unit = {},
    onDelete: () -> Unit = {},
) {
    var sort by remember { mutableStateOf(PlaylistSort.DEFAULT) }
    var isEditing by remember { mutableStateOf(false) }
    var editableTracks by remember(tracks) { mutableStateOf(tracks) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedPaths.isNotEmpty()

    val displayedTracks = remember(tracks, sort) {
        when (sort) {
            PlaylistSort.DEFAULT -> tracks
            PlaylistSort.TITLE -> tracks.sortedBy { it.title.lowercase() }
            PlaylistSort.ARTIST -> tracks.sortedBy { it.artistsString().lowercase() }
            PlaylistSort.DATE -> tracks.sortedByDescending { it.date ?: Int.MIN_VALUE }
        }
    }
    val activeTracks = if (isEditing) editableTracks else displayedTracks
    val allPaths = remember(activeTracks) { activeTracks.map { it.path }.toSet() }

    LaunchedEffect(allPaths) { selectedPaths = selectedPaths.intersect(allPaths) }
    BackHandler(enabled = isSelectionMode || isEditing) {
        if (isSelectionMode) selectedPaths = emptySet()
        else { editableTracks = tracks; isEditing = false }
    }

    fun toggleSelect(track: Track) {
        selectedPaths = if (track.path in selectedPaths) selectedPaths - track.path else selectedPaths + track.path
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = { Text(playlist.name.ifBlank { "Playlist" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icons.ArrowBack() } },
        )

        AnimatedVisibility(visible = isSelectionMode) {
            SelectionBar(
                selectedCount = selectedPaths.size,
                totalCount = allPaths.size,
                onClearSelection = { selectedPaths = emptySet() },
                onSelectAll = { selectedPaths = allPaths },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item(key = "static_header") {
                PlaylistStaticHeader(
                    playlist = playlist,
                    trackCount = tracks.size,
                    hasTopTrack = tracks.isNotEmpty(),
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onPlay = { onPlay(displayedTracks, 0, sort) },
                    onPlayRandomized = { onPlayRandomized(displayedTracks) },
                    onDelete = if (playlist.owned) onDelete else null,
                )
            }

            stickyHeader(key = "sticky_header") {
                PlaylistStickyHeader(
                    hasTracks = activeTracks.isNotEmpty(),
                    sort = sort,
                    canEdit = playlist.owned,
                    isEditing = isEditing,
                    onPlay = { onPlay(displayedTracks, 0, sort) },
                    onPlayRandomized = { onPlayRandomized(displayedTracks) },
                    onSortChange = { sort = it; isEditing = false },
                    onToggleEdit = {
                        if (isEditing) {
                            onSaveTracks(editableTracks)
                            isEditing = false
                        } else {
                            editableTracks = tracks
                            selectedPaths = emptySet()
                            isEditing = true
                        }
                    },
                )
            }

            if (activeTracks.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No tracks in this playlist", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                itemsIndexed(activeTracks, key = { index, t -> "${t.path}_$index" }) { index, track ->
                    PlaylistTrackRow(
                        track = track,
                        isPlaying = currentTrack?.sameAs(track) == true,
                        isSelected = track.path in selectedPaths,
                        isSelectionMode = isSelectionMode,
                        isEditing = isEditing,
                        canMoveUp = index > 0,
                        canMoveDown = index < editableTracks.lastIndex,
                        onClick = {
                            if (isSelectionMode) toggleSelect(track)
                            else if (!isEditing) onPlay(displayedTracks, index, sort)
                        },
                        onLongClick = { if (!isEditing) toggleSelect(track) },
                        onSelect = { toggleSelect(track) },
                        onMoveUp = {
                            if (index > 0 && index in editableTracks.indices) {
                                editableTracks = editableTracks.toMutableList().apply {
                                    add(index - 1, removeAt(index))
                                }
                            }
                        },
                        onMoveDown = {
                            if (index >= 0 && index < editableTracks.lastIndex) {
                                editableTracks = editableTracks.toMutableList().apply {
                                    add(index + 1, removeAt(index))
                                }
                            }
                        },
                        onRemove = {
                            if (index in editableTracks.indices) {
                                editableTracks = editableTracks.toMutableList().apply { removeAt(index) }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistStaticHeader(
    playlist: Playlist,
    trackCount: Int,
    hasTopTrack: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
    onPlayRandomized: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val updatedText = remember(playlist.updatedAt) {
        if (playlist.updatedAt <= 0L) "Updated recently"
        else "Updated ${DateUtils.getRelativeTimeSpanString(playlist.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)}"
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // TODO: Issue #22 - Replace with first track CoverImage
        Box(
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (hasTopTrack) Icons.MusicNote(Modifier.size(64.dp), MaterialTheme.colorScheme.onPrimaryContainer)
            else Icons.QueueMusic(Modifier.size(64.dp), MaterialTheme.colorScheme.onPrimaryContainer)
        }

        Spacer(Modifier.height(12.dp))
        Text(playlist.name.ifBlank { "Playlist" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            text = "${if (trackCount == 1) "1 track" else "$trackCount tracks"} • $updatedText",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleFavorite) {
                Icons.Favorite(tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) { Icons.MoreVert(description = "Playlist menu") }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Play") }, enabled = trackCount > 0, onClick = { menuExpanded = false; onPlay() })
                    DropdownMenuItem(text = { Text("Play randomized") }, enabled = trackCount > 0, onClick = { menuExpanded = false; onPlayRandomized() })
                    DropdownMenuItem(text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") }, onClick = { menuExpanded = false; onToggleFavorite() })
                    if (onDelete != null) DropdownMenuItem(text = { Text("Delete playlist") }, onClick = { menuExpanded = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun PlaylistStickyHeader(
    hasTracks: Boolean,
    sort: PlaylistSort,
    canEdit: Boolean,
    isEditing: Boolean,
    onPlay: () -> Unit,
    onPlayRandomized: () -> Unit,
    onSortChange: (PlaylistSort) -> Unit,
    onToggleEdit: () -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPlay, enabled = hasTracks && !isEditing) { Icons.Play() }
            IconButton(onClick = onPlayRandomized, enabled = hasTracks && !isEditing) { Icons.Shuffle() }
            Spacer(Modifier.weight(1f))

            if (!isEditing) {
                Box {
                    TextButton(onClick = { sortMenuExpanded = true }) { Text("Sort: ${sort.label}") }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        PlaylistSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = { sortMenuExpanded = false; onSortChange(option) },
                            )
                        }
                    }
                }
            }
            if (canEdit && sort == PlaylistSort.DEFAULT) {
                FilledTonalButton(onClick = onToggleEdit) {
                    Text(if (isEditing) "Done" else "Edit")
                }
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun PlaylistTrackRow(
    track: Track,
    isPlaying: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    isEditing: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface)
            .let { if (isSelected) it.border(1.dp, MaterialTheme.colorScheme.primary) else it }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // TODO: Issue #22 - Replace with track CoverImage
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isSelected -> Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                    Icons.Check(Modifier.size(14.dp), MaterialTheme.colorScheme.onPrimary)
                }
                isPlaying -> Icons.Play(Modifier.size(20.dp), MaterialTheme.colorScheme.onPrimaryContainer)
                else -> Icons.MusicNote(Modifier.size(20.dp), MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artistsString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isEditing) {
            IconButton(onClick = onMoveUp, enabled = canMoveUp) { Text("↑", style = MaterialTheme.typography.titleMedium) }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) { Text("↓", style = MaterialTheme.typography.titleMedium) }
            IconButton(onClick = onRemove) { Icons.Close(Modifier.size(18.dp), description = "Remove") }
        } else if (!isSelectionMode) {
            Box {
                IconButton(onClick = { menuExpanded = true }) { Icons.MoreVert() }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Play") }, onClick = { menuExpanded = false; onClick() })
                    DropdownMenuItem(text = { Text("Select") }, onClick = { menuExpanded = false; onSelect() })
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PlaylistViewPreview() {
    val tracks = listOf("One More Time", "Aerodynamic", "Digital Love").map { title ->
        Track(
            TrackWithArtist(
                TrackEntity("Music/$title.mp3", null, title, 210_000L, "Discovery", "Daft Punk", null, 2001, 1, 1, ""),
                listOf(ArtistItem("Daft Punk", 0)),
            )
        )
    }
    val playlist = Playlist(PlaylistEntity(1L, "Road Trip", owned = true, playlistRef = null, updatedAt = System.currentTimeMillis() - 172_800_000L, deleted = false))
    PremierKotlinAppTheme { PlaylistContent(playlist = playlist, tracks = tracks, currentTrack = tracks[0], isFavorite = true) }
}
