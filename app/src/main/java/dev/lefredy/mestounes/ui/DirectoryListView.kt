package dev.lefredy.mestounes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Directory
import dev.lefredy.mestounes.registry.LocalLibrary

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
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (directories.isEmpty()) {
            DirectoryListEmptyState()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(directories, key = { it.directory }) { directory ->
                    Text(
                        text = directory.directory.ifBlank { "/" },
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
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
