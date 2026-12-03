package dev.lefredy.mestounes.ui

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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.core.Genre
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.ui.component.SelectionBar
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.ui.theme.PremierKotlinAppTheme

enum class GenreSortOrder(val label: String) {
    ASCENDING("A → Z"),
    DESCENDING("Z → A"),
}

@Composable
fun GenreListView(
    onGenreClick: (Genre) -> Unit = {},
) {
    val context = LocalContext.current
    val genresFlow = remember(context) {
        LocalLibrary.require(context).getGenresAsync()
    }
    val genres by genresFlow.collectAsState(initial = emptyList())

    GenreListContent(
        genres = genres,
        onGenreClick = onGenreClick,
    )
}

@Composable
fun GenreListContent(
    genres: List<Genre>,
    initialSelected: Set<Genre> = emptySet(),
    onGenreClick: (Genre) -> Unit = {},
    onPlayGenre: (Genre) -> Unit = {},
    onAddGenreToFavorites: (Genre) -> Unit = {},
) {
    var sortOrder by remember { mutableStateOf(GenreSortOrder.ASCENDING) }
    var selectedGenres by remember { mutableStateOf(initialSelected) }
    val isSelectionMode = selectedGenres.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedGenres = emptySet()
    }

    val sortedGenres = remember(genres, sortOrder) {
        when (sortOrder) {
            GenreSortOrder.ASCENDING -> genres.sortedBy { it.name.lowercase() }
            GenreSortOrder.DESCENDING -> genres.sortedByDescending { it.name.lowercase() }
        }
    }

    fun toggleSelection(genre: Genre) {
        selectedGenres = if (genre in selectedGenres) {
            selectedGenres - genre
        } else {
            selectedGenres + genre
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = isSelectionMode) {
            SelectionBar(
                selectedCount = selectedGenres.size,
                totalCount = sortedGenres.size,
                onClearSelection = { selectedGenres = emptySet() },
                onSelectAll = { selectedGenres = sortedGenres.toSet() },
            )
        }

        if (!isSelectionMode && sortedGenres.isNotEmpty()) {
            GenreListSortHeader(
                genreCount = sortedGenres.size,
                sortOrder = sortOrder,
                onToggleSort = {
                    sortOrder = if (sortOrder == GenreSortOrder.ASCENDING) {
                        GenreSortOrder.DESCENDING
                    } else {
                        GenreSortOrder.ASCENDING
                    }
                },
            )
        }

        if (sortedGenres.isEmpty()) {
            GenreListEmptyState()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sortedGenres, key = { it.name }) { genre ->
                    GenreListItem(
                        genre = genre,
                        isSelected = genre in selectedGenres,
                        isSelectionMode = isSelectionMode,
                        onClick = {
                            if (isSelectionMode) toggleSelection(genre)
                            else onGenreClick(genre)
                        },
                        onLongClick = { toggleSelection(genre) },
                        onPlay = { onPlayGenre(genre) },
                        onAddToFavorites = { onAddGenreToFavorites(genre) },
                        onSelect = { toggleSelection(genre) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreListSortHeader(
    genreCount: Int,
    sortOrder: GenreSortOrder,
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
            text = if (genreCount == 1) "1 genre" else "$genreCount genres",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onToggleSort) {
            Text(text = "Sort: ${sortOrder.label}")
        }
    }
}

@Composable
private fun GenreListEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icons.Equalizer(
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "No genres in library yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun GenreListItem(
    genre: Genre,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit = {},
    onAddToFavorites: () -> Unit = {},
    onSelect: () -> Unit = {},
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayName = genre.name.replaceFirstChar { it.titlecase() }
    val trackCountText = genre.trackCount?.let { count ->
        if (count == 1) "1 track" else "$count tracks"
    }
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
                Icons.Equalizer(
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trackCountText != null) {
                Text(
                    text = trackCountText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        if (!isSelectionMode) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icons.MoreVert(
                        modifier = Modifier.size(20.dp),
                        description = "Options for $displayName",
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
fun GenreListPreview() {
    val sampleGenres = listOf(
        Genre("electronic", 24),
        Genre("hip-hop", 15),
        Genre("jazz", 8),
        Genre("rock", 42),
        Genre("ambient", 1),
    )
    PremierKotlinAppTheme {
        GenreListContent(genres = sampleGenres)
    }
}

@Preview(showBackground = true)
@Composable
fun GenreListSelectionPreview() {
    val sampleGenres = listOf(
        Genre("electronic", 24),
        Genre("hip-hop", 15),
        Genre("jazz", 8),
        Genre("rock", 42),
    )
    PremierKotlinAppTheme {
        GenreListContent(
            genres = sampleGenres,
            initialSelected = setOf(sampleGenres[0], sampleGenres[2]),
        )
    }
}
