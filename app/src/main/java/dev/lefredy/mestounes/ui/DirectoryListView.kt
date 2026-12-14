package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Directory
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.ui.component.SelectionBar
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

enum class DirectorySortOrder(val label: String) {
    ASCENDING("A → Z"),
    DESCENDING("Z → A"),
}

private fun isSafeDirectoryPath(rawPath: String): Boolean {
    if (rawPath.any { it == '\u0000' || Character.isISOControl(it) }) return false
    return rawPath.replace('\\', '/').split('/').none { it == ".." }
}

private fun sanitizeDirectoryPath(rawPath: String): String {
    val cleaned = rawPath.filterNot { Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt() }
    val normalized = cleaned.replace('\\', '/')
        .split('/')
        .filter { it.isNotBlank() && it != "." && it != ".." }
        .joinToString("/")
    return normalized.ifEmpty { "/" }
}

@Composable
fun DirectoryListView(
    onDirectoryClick: (Directory) -> Unit = {},
    searchQuery: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaPlayer = remember { MediaPlayer.require() }
    val directoriesFlow = remember(context, searchQuery) {
        LocalLibrary.require(context)
            .getDirectoriesAsync(searchQuery)
            .catch { e ->
                Log.e("DirectoryListView", "Failed to load directories", e)
                emit(emptyList())
            }
    }
    val directories by directoriesFlow.collectAsState(initial = emptyList())

    DirectoryListContent(
        directories = directories,
        onDirectoryClick = onDirectoryClick,
        onPlayDirectory = { directory ->
            scope.launch {
                try {
                    val tracks = sortDirectoryTracks(
                        LocalLibrary.require(context).getTracksByDirectory(directory)
                    )
                    if (tracks.isNotEmpty()) {
                        mediaPlayer.loadQueue(
                            tracklist = tracks,
                            at = 0,
                            ms = 0L,
                            origin = "Directory@${directory.directory}",
                        )
                        mediaPlayer.executePlay()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("DirectoryListView", "Failed to play directory ${directory.directory}", e)
                }
            }
        },
        onAddDirectoryToFavorites = { directory ->
            scope.launch {
                try {
                    directory.toggleFavorite()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("DirectoryListView", "Failed to toggle favorite for directory ${directory.directory}", e)
                }
            }
        },
    )
}

@Composable
fun DirectoryListContent(
    directories: List<Directory>,
    initialSelected: Set<String> = emptySet(),
    onDirectoryClick: (Directory) -> Unit = {},
    onPlayDirectory: (Directory) -> Unit = {},
    onAddDirectoryToFavorites: (Directory) -> Unit = {},
) {
    var sortOrder by remember { mutableStateOf(DirectorySortOrder.ASCENDING) }
    var selectedPaths by remember { mutableStateOf(initialSelected) }
    val isSelectionMode = selectedPaths.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedPaths = emptySet()
    }

    val sortedDirectories = remember(directories, sortOrder) {
        val unique = directories.distinctBy { it.directory }
        when (sortOrder) {
            DirectorySortOrder.ASCENDING -> unique.sortedBy { sanitizeDirectoryPath(it.directory).lowercase() }
            DirectorySortOrder.DESCENDING -> unique.sortedByDescending { sanitizeDirectoryPath(it.directory).lowercase() }
        }
    }

    LaunchedEffect(sortedDirectories) {
        val validPaths = sortedDirectories.map { it.directory }.toSet()
        selectedPaths = selectedPaths.intersect(validPaths)
    }

    fun toggleSelection(directory: Directory) {
        val path = directory.directory
        selectedPaths = if (path in selectedPaths) {
            selectedPaths - path
        } else {
            selectedPaths + path
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isSelectionMode) {
            SelectionBar(
                selectedCount = selectedPaths.size,
                totalCount = sortedDirectories.size,
                onClearSelection = { selectedPaths = emptySet() },
                onSelectAll = { selectedPaths = sortedDirectories.map { it.directory }.toSet() },
            )
        }

        if (!isSelectionMode && sortedDirectories.isNotEmpty()) {
            DirectoryListSortHeader(
                folderCount = sortedDirectories.size,
                sortOrder = sortOrder,
                onToggleSort = {
                    sortOrder = if (sortOrder == DirectorySortOrder.ASCENDING) {
                        DirectorySortOrder.DESCENDING
                    } else {
                        DirectorySortOrder.ASCENDING
                    }
                },
            )
        }

        if (sortedDirectories.isEmpty()) {
            DirectoryListEmptyState()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sortedDirectories, key = { it.directory }) { directory ->
                    DirectoryListItem(
                        directory = directory,
                        isSelected = directory.directory in selectedPaths,
                        isSelectionMode = isSelectionMode,
                        onClick = {
                            if (isSelectionMode) toggleSelection(directory)
                            else if (isSafeDirectoryPath(directory.directory)) onDirectoryClick(directory)
                        },
                        onLongClick = { toggleSelection(directory) },
                        onPlay = {
                            if (isSafeDirectoryPath(directory.directory)) onPlayDirectory(directory)
                        },
                        onAddToFavorites = {
                            if (isSafeDirectoryPath(directory.directory)) onAddDirectoryToFavorites(directory)
                        },
                        onSelect = { toggleSelection(directory) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectoryListSortHeader(
    folderCount: Int,
    sortOrder: DirectorySortOrder,
    onToggleSort: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (folderCount == 1) "1 folder" else "$folderCount folders",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onToggleSort) {
            Text(text = "Sort: ${sortOrder.label}")
        }
    }
}

@Composable
private fun DirectoryListEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icons.Folder(
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "No folders in library yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun DirectoryListItem(
    directory: Directory,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit = {},
    onAddToFavorites: () -> Unit = {},
    onSelect: () -> Unit = {},
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayPath = sanitizeDirectoryPath(directory.directory)
    val safeCount = (directory.trackCount ?: 0).coerceAtLeast(0)
    val trackCountText = if (safeCount == 1) "1 track" else "$safeCount tracks"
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
            .let {
                if (isSelected) it.border(2.dp, MaterialTheme.colorScheme.primary, rowShape)
                else it
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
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
                Icons.Folder(
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayPath,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
            )
            Text(
                text = trackCountText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (!isSelectionMode) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icons.MoreVert(
                        modifier = Modifier.size(20.dp),
                        description = "Options for $displayPath",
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
                        text = { Text("Add to favorites") },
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

@Preview(showBackground = true)
@Composable
fun DirectoryListPreview() {
    val sampleDirectories = listOf(
        Directory("", 3),
        Directory("Rock/Pink Floyd/The Dark Side of the Moon/", 10),
        Directory("Music/Electronic/Daft Punk/Random Access Memories (10th Anniversary Edition)/Disc 1/", 13),
        Directory("Jazz/Miles Davis/Kind of Blue/", 5),
        Directory("Soundtracks/", 1),
    )
    PremierKotlinAppTheme {
        DirectoryListContent(directories = sampleDirectories)
    }
}

@Preview(showBackground = true)
@Composable
fun DirectoryListSelectionPreview() {
    val sampleDirectories = listOf(
        Directory("Rock/Pink Floyd/The Dark Side of the Moon/", 10),
        Directory("Music/Electronic/Daft Punk/Random Access Memories (10th Anniversary Edition)/Disc 1/", 13),
        Directory("Jazz/Miles Davis/Kind of Blue/", 5),
        Directory("Soundtracks/", 1),
    )
    PremierKotlinAppTheme {
        DirectoryListContent(
            directories = sampleDirectories,
            initialSelected = setOf(sampleDirectories[0].directory, sampleDirectories[2].directory),
        )
    }
}
