package dev.lefredy.mestounes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Directory
import dev.lefredy.mestounes.registry.LocalLibrary

enum class DirectorySortOrder(val label: String) {
    ASCENDING("A → Z"),
    DESCENDING("Z → A"),
}

private fun formatDirectoryPath(path: String): String =
    path.trimEnd('/').ifBlank { "/" }

@Composable
fun DirectoryListView(
    onDirectoryClick: (Directory) -> Unit = {},
) {
    val context = LocalContext.current
    val directoriesFlow = remember(context) {
        LocalLibrary.require(context).getDirectoriesAsync()
    }
    val directories by directoriesFlow.collectAsState(initial = emptyList())

    DirectoryListContent(
        directories = directories,
        onDirectoryClick = onDirectoryClick,
    )
}

@Composable
fun DirectoryListContent(
    directories: List<Directory>,
    onDirectoryClick: (Directory) -> Unit = {},
    onPlayDirectory: (Directory) -> Unit = {},
    onAddDirectoryToFavorites: (Directory) -> Unit = {},
) {
    var sortOrder by remember { mutableStateOf(DirectorySortOrder.ASCENDING) }

    val sortedDirectories = remember(directories, sortOrder) {
        when (sortOrder) {
            DirectorySortOrder.ASCENDING -> directories.sortedBy { formatDirectoryPath(it.directory).lowercase() }
            DirectorySortOrder.DESCENDING -> directories.sortedByDescending { formatDirectoryPath(it.directory).lowercase() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (sortedDirectories.isNotEmpty()) {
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
                        onClick = { onDirectoryClick(directory) },
                        onPlay = { onPlayDirectory(directory) },
                        onAddToFavorites = { onAddDirectoryToFavorites(directory) },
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
    onClick: () -> Unit,
    onPlay: () -> Unit = {},
    onAddToFavorites: () -> Unit = {},
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayPath = formatDirectoryPath(directory.directory)
    val trackCountText = if (directory.trackCount == 1) "1 track" else "${directory.trackCount} tracks"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icons.Folder(
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
            }
        }
    }
}
