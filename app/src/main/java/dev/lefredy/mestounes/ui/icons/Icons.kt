package dev.lefredy.mestounes.ui.icons

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import dev.lefredy.mestounes.R

object Icons {
    @Composable fun Search(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Search") =
        Icon(search, description, modifier, tint)
    @Composable fun Play(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Play") =
        Icon(play_arrow, description, modifier, tint)
    @Composable fun Pause(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Pause") =
        Icon(pause, description, modifier, tint)
    @Composable fun SkipPrevious(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Skip Previous") =
        Icon(skip_previous, description, modifier, tint)
    @Composable fun SkipNext(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Skip Next") =
        Icon(skip_next, description, modifier, tint)
    @Composable fun Favorite(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Favorite") =
        Icon(favorite, description, modifier, tint)
    @Composable fun Stop(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Stop") =
        Icon(stop, description, modifier, tint)
    @Composable fun Shuffle(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Shuffle") =
        Icon(shuffle, description, modifier, tint)
    @Composable fun MusicNote(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Song") =
        Icon(music_note, description, modifier, tint)
    @Composable fun MusicNote2(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Music") =
        Icon(music_note_2, description, modifier, tint)
    @Composable fun Folder(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Folder") =
        Icon(folder, description, modifier, tint)
    @Composable fun QueueMusic(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Playlists") =
        Icon(queue_music, description, modifier, tint)
    @Composable fun Artist(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Artists") =
        Icon(artist, description, modifier, tint)
    @Composable fun Album(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Albums") =
        Icon(album, description, modifier, tint)
    @Composable fun Equalizer(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Genres") =
        Icon(equalizer, description, modifier, tint)
    @Composable fun Tag(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Tags") =
        Icon(tag, description, modifier, tint)
    @Composable fun MoreVert(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Menu") =
        Icon(more_vert, description, modifier, tint)
    @Composable fun Close(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Close") =
        Icon(close, description, modifier, tint)
    @Composable fun Check(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Selected") =
        Icon(check, description, modifier, tint)
    @Composable fun ArrowBack(modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, description: String = "Back") =
        Icon(painterResource(R.drawable.arrow_back_24px), description, modifier, tint)
}