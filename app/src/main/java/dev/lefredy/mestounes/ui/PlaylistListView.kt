package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import dev.lefredy.mestounes.core.FavoriteType
import dev.lefredy.mestounes.core.Playlist
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.registry.entity.PlaylistEntity
import dev.lefredy.mestounes.ui.component.SelectionBar
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.icons.cloud
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun PlaylistListView(onPlaylistClick: (Playlist) -> Unit = {}, searchQuery: String = "") {
    val context = LocalContext.current
    val mediaPlayer = remember { MediaPlayer.require() }
    val scope = rememberCoroutineScope()

    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var favoriteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCreatePopup by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(context, refreshKey, searchQuery) {
        try {
            val library = LocalLibrary.require(context)
            playlists = library.getPlaylists(searchQuery).onEach { it.fetchTracks() }
            favoriteIds = library.getFavoritesByType(FavoriteType.PLAYLIST)
                .mapNotNull { (it as? Playlist)?.id }.toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PlaylistListView", "Failed to load playlists", e)
        }
    }

    PlaylistListContent(
        playlists = playlists,
        favoriteIds = favoriteIds,
        onPlaylistClick = onPlaylistClick,
        onCreateClick = { showCreatePopup = true },
        onPlay = { playlist ->
            scope.launch {
                try {
                    val tracks = playlist.fetchTracks().tracks.orEmpty()
                    if (tracks.isNotEmpty()) {
                        mediaPlayer.loadQueue(tracks, 0, 0L, "Playlist@${playlist.id}")
                        mediaPlayer.executePlay()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PlaylistListView", "Failed to play playlist ${playlist.name}", e)
                }
            }
        },
        onToggleFavorite = { playlist ->
            scope.launch {
                try {
                    val isFav = playlist.toggleFavorite()
                    val id = playlist.id ?: return@launch
                    favoriteIds = if (isFav) favoriteIds + id else favoriteIds - id
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PlaylistListView", "Failed to toggle favorite", e)
                }
            }
        },
        onDelete = { playlist ->
            scope.launch {
                try {
                    playlist.delete()
                    refreshKey++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PlaylistListView", "Failed to delete playlist", e)
                }
            }
        },
    )

    if (showCreatePopup) {
        PlaylistCreationPopup(
            onDismiss = { showCreatePopup = false },
            onCreate = { name ->
                scope.launch {
                    try {
                        Playlist.createPlaylist(name.trim(), emptyList())
                        showCreatePopup = false
                        refreshKey++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("PlaylistListView", "Failed to create playlist", e)
                    }
                }
            },
        )
    }
}

@Composable
fun PlaylistListContent(
    playlists: List<Playlist>,
    favoriteIds: Set<Long> = emptySet(),
    onPlaylistClick: (Playlist) -> Unit = {},
    onCreateClick: () -> Unit = {},
    onPlay: (Playlist) -> Unit = {},
    onToggleFavorite: (Playlist) -> Unit = {},
    onDelete: (Playlist) -> Unit = {},
) {
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val isSelectionMode = selectedIds.isNotEmpty()
    val selectableIds = remember(playlists) { playlists.mapNotNull { it.id }.toSet() }

    LaunchedEffect(selectableIds) { selectedIds = selectedIds.intersect(selectableIds) }
    BackHandler(enabled = isSelectionMode) { selectedIds = emptySet() }

    fun toggleSelect(playlist: Playlist) {
        val id = playlist.id ?: return
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isSelectionMode) {
            SelectionBar(
                selectedCount = selectedIds.size,
                totalCount = selectableIds.size,
                onClearSelection = { selectedIds = emptySet() },
                onSelectAll = { selectedIds = selectableIds },
            )
        }

        if (!isSelectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (playlists.size == 1) "1 playlist" else "${playlists.size} playlists",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(onClick = onCreateClick) { Text("Create playlist") }
            }
        }

        if (playlists.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icons.QueueMusic(Modifier.size(48.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Text("No playlists yet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            val sections = remember(playlists) {
                listOf(
                    "My Playlists" to playlists.filter { it.owned },
                    "Community Playlists" to playlists.filter { !it.owned },
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sections.forEach { (title, list) ->
                    item(key = "header_$title") {
                        Text(
                            text = "$title (${list.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    if (list.isEmpty()) {
                        item(key = "empty_$title") {
                            Text(
                                text = "None yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    } else {
                        items(list, key = { "${title}_${it.id ?: it.name}" }) { playlist ->
                            PlaylistListItem(
                                playlist = playlist,
                                isFavorite = playlist.id in favoriteIds,
                                isSelected = playlist.id in selectedIds,
                                isSelectionMode = isSelectionMode,
                                onClick = { if (isSelectionMode) toggleSelect(playlist) else onPlaylistClick(playlist) },
                                onLongClick = { toggleSelect(playlist) },
                                onPlay = { onPlay(playlist) },
                                onToggleFavorite = { onToggleFavorite(playlist) },
                                onSelect = { toggleSelect(playlist) },
                                onDelete = if (playlist.owned) ({ onDelete(playlist) }) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistListItem(
    playlist: Playlist,
    isFavorite: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val trackCount = playlist.tracks?.size ?: 0
    val hasTopTrack = playlist.tracks?.firstOrNull() != null
    val isPublic = playlist.playlistRef != null
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .let { if (isSelected) it.border(2.dp, MaterialTheme.colorScheme.primary, shape) else it }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // TODO: Issue #22 - Replace with topmost track CoverImage
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                    Icons.Check(Modifier.size(16.dp), MaterialTheme.colorScheme.onPrimary)
                }
            } else if (hasTopTrack) {
                Icons.MusicNote(Modifier.size(24.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Icons.QueueMusic(Modifier.size(24.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPublic) Icon(cloud, "Public", Modifier.size(14.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                else Icons.Folder(Modifier.size(14.dp), MaterialTheme.colorScheme.onSurfaceVariant, "Private")
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (trackCount == 1) "1 track" else "$trackCount tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!isSelectionMode) {
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                    Icons.MoreVert(Modifier.size(20.dp), description = "Options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Play") }, enabled = trackCount > 0, onClick = { menuExpanded = false; onPlay() })
                    DropdownMenuItem(text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") }, onClick = { menuExpanded = false; onToggleFavorite() })
                    DropdownMenuItem(text = { Text("Select") }, onClick = { menuExpanded = false; onSelect() })
                    if (onDelete != null) DropdownMenuItem(text = { Text("Delete") }, onClick = { menuExpanded = false; onDelete() })
                }
            }
        }
    }
}

@Composable
fun PlaylistCreationPopup(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Preview(showBackground = true)
@Composable
fun PlaylistListPreview() {
    val sample = listOf(
        Playlist(PlaylistEntity(1L, "Road Trip", owned = true, playlistRef = null, updatedAt = 0L, deleted = false)),
        Playlist(PlaylistEntity(2L, "Community Mix", owned = false, playlistRef = UUID.randomUUID(), updatedAt = 0L, deleted = false)),
    )
    PremierKotlinAppTheme { PlaylistListContent(playlists = sample) }
}
