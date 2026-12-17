package dev.lefredy.mestounes.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.BottomSheetScaffoldState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.lefredy.mestounes.core.Album
import dev.lefredy.mestounes.core.Artist
import dev.lefredy.mestounes.modules.MediaPlayer
import dev.lefredy.mestounes.ui.component.HeatmapGraph
import dev.lefredy.mestounes.ui.component.PlayerPrimaryButtons
import dev.lefredy.mestounes.ui.icons.Icons
import dev.lefredy.mestounes.utils.Listeners
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds

val Float.sin01: Float
    get() = cos(this * PI.toFloat()) * -0.5f + 0.5f
val Float.clamp: Float
    get() = max(0.0f, min(1.0f, this))

interface PlayerSheetProxy {
    fun hidePlayer(): Unit {}
    fun showPlayer(): Unit {}
    fun expandPlayer(): Unit {}
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    screenPaddingValues: PaddingValues = PaddingValues(),
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
    content: @Composable (PlayerSheetProxy) -> Unit,
) {

    val localWindowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val miniPlayerHeight = 80.dp
    val playerPeekHeight = miniPlayerHeight - 8.dp + androidx.compose.ui.unit.max(screenPaddingValues.calculateBottomPadding(), 8.dp)

    val windowSize = localWindowInfo.containerSize
    val windowHeight = windowSize.height.toFloat()
    val slideHeight = max(1.0f,windowHeight - playerPeekHeight.value * density.density - 140)

    val scaffoldState = rememberBottomSheetScaffoldState(
        bottomSheetState = rememberBottomSheetState(
            initialValue = SheetValue.PartiallyExpanded,
            enabledValues = setOf(SheetValue.PartiallyExpanded, SheetValue.Expanded)
        )
    )

    fun sheetAnimationAxis(): Float {
        val rawOffset =
            try { scaffoldState.bottomSheetState.requireOffset() }
            catch (_: IllegalStateException) { slideHeight }
        val ratio = 1.0f * rawOffset / slideHeight
        return max(0.0f, min(1.0f, ratio))
    }

    val playerSheetProxy = object: PlayerSheetProxy {}

    BottomSheetScaffold(
        scaffoldState = scaffoldState,
        sheetPeekHeight = playerPeekHeight,
        sheetDragHandle = null,
        sheetShape = RoundedCornerShape(
            topStart = miniPlayerHeight * 0.5f * (sheetAnimationAxis() * 4f).clamp,
            topEnd = miniPlayerHeight * 0.5f * (sheetAnimationAxis() * 4f).clamp
        ),
        sheetContainerColor = lerp(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer,
            sheetAnimationAxis()
        ),
        sheetContent = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
                BackHandler(scaffoldState.bottomSheetState.currentValue == SheetValue.Expanded) {
                    scope.launch { scaffoldState.bottomSheetState.partialExpand() }
                }
                if (sheetAnimationAxis() > 0.75) MiniPlayer(scope, miniPlayerHeight, scaffoldState, 8.dp, ::sheetAnimationAxis)
                if (sheetAnimationAxis() < 0.75) FullPlayer(
                    scope = scope,
                    scaffoldState = scaffoldState,
                    screenPaddingValues = screenPaddingValues,
                    slideHeight = slideHeight,
                    sheetAnimationAxis = ::sheetAnimationAxis,
                    onAlbumClick = onAlbumClick,
                    onArtistClick = onArtistClick,
                )
            }
        },
        content = {
            Box(
                modifier = Modifier.padding(
                    start = screenPaddingValues.calculateStartPadding(LocalLayoutDirection.current),
                    end = screenPaddingValues.calculateEndPadding(LocalLayoutDirection.current),
                    top = screenPaddingValues.calculateTopPadding(),
                    bottom = playerPeekHeight - 60.dp
                )
            ) {
                content(playerSheetProxy)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayer(
    scope: CoroutineScope,
    scaffoldState: BottomSheetScaffoldState,
    screenPaddingValues: PaddingValues,
    slideHeight: Float,
    sheetAnimationAxis: () -> Float,
    onAlbumClick: (Album) -> Unit = {},
    onArtistClick: (Artist) -> Unit = {},
) {
    val mediaPlayer = remember { MediaPlayer.require() }
    val currentTrack = mediaPlayer.currentTrack
    fun isPlayerOpen(): Boolean {
        return sheetAnimationAxis() < 0.8
    }

    fun navigateAndCollapse(navigate: () -> Unit) {
        if (isPlayerOpen()) {
            navigate()
            scope.launch { scaffoldState.bottomSheetState.partialExpand() }
        }
    }

    val artworkData by remember { derivedStateOf { mediaPlayer.currentMediaMetadata?.artworkData } }

    val bitmap by produceState<Bitmap?>(initialValue = null, artworkData) {
        value = withContext(Dispatchers.IO) {
            if (artworkData != null) {
                BitmapFactory.decodeByteArray(
                    artworkData, 0, artworkData!!.size,
                    BitmapFactory.Options().apply {
                        inSampleSize = 1
                    }
                )
            } else {
                null
            }
        }
    }

    val artworkClipShape = RoundedCornerShape(24.dp)
    val artworkContainerModifier = Modifier
        .padding(32.dp)
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(artworkClipShape)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .let { base ->
            if (currentTrack != null) {
                base.clickable(onClickLabel = "Open album ${currentTrack.album}") {
                    navigateAndCollapse { onAlbumClick(currentTrack.obtainAlbum()) }
                }
            } else {
                base
            }
        }

    Box(
        modifier = Modifier
            .padding(screenPaddingValues)
            .fillMaxWidth()
            .fillMaxHeight()
            .graphicsLayer {
                alpha = 1f - (sheetAnimationAxis() * 4f - 2f).clamp.sin01
                val offsetDp =
                    try {
                        scaffoldState.bottomSheetState.requireOffset()
                    } catch (_: IllegalStateException) {
                        slideHeight
                    }
                translationY = -offsetDp
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = artworkContainerModifier,
                contentAlignment = Alignment.Center,
            ) {
                val coverBitmap = bitmap
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap.asImageBitmap(),
                        contentDescription = currentTrack?.let { "Album cover for ${it.album}" } ?: "Cover Image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icons.MusicNote(
                        modifier = Modifier.size(96.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        description = currentTrack?.let { "Album cover for ${it.album}" } ?: "No cover image",
                    )
                }
            }
            Text(
                text = currentTrack?.title ?: "no song playing",
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            if (currentTrack != null) {
                TrackArtistLinks(
                    artists = currentTrack.artists.toList(),
                    onArtistClick = { artist ->
                        navigateAndCollapse { onArtistClick(artist) }
                    },
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )

                PlaybackSlider(::isPlayerOpen)
                PlayerPrimaryButtons(
                    mediaPlayer.willPlay,
                    mediaPlayer.willPlay && !mediaPlayer.isPlaying,
                    mediaPlayer::executePrev,
                    mediaPlayer::executeTogglePlay,
                    mediaPlayer::executeNext,
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp, 0.dp)
                )
            }
        }
    }
}

@Composable
internal fun TrackArtistLinks(
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val validArtists = remember(artists) {
        artists.filter { it.name.isNotBlank() }
    }
    val currentOnArtistClick by rememberUpdatedState(onArtistClick)
    val linkColor = MaterialTheme.colorScheme.primary
    val separatorColor = MaterialTheme.colorScheme.onSurfaceVariant

    if (validArtists.isEmpty()) {
        Text(
            text = "Unknown",
            softWrap = true,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = separatorColor,
            modifier = modifier,
        )
        return
    }

    val linkStyles = remember(linkColor) {
        TextLinkStyles(
            style = SpanStyle(color = linkColor),
            pressedStyle = SpanStyle(
                color = linkColor.copy(alpha = 0.65f),
                textDecoration = TextDecoration.Underline,
            ),
        )
    }

    val annotatedArtists = remember(validArtists, linkStyles, separatorColor) {
        buildAnnotatedString {
            validArtists.forEachIndexed { index, artist ->
                if (index > 0) {
                    withStyle(SpanStyle(color = separatorColor)) {
                        append(", ")
                    }
                }
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "artist_$index",
                        styles = linkStyles,
                    ) { currentOnArtistClick(artist) }
                ) {
                    append(artist.name)
                }
            }
        }
    }

    Text(
        text = annotatedArtists,
        softWrap = true,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(
    scope: CoroutineScope,
    miniPlayerHeight: Dp,
    scaffoldState: BottomSheetScaffoldState,
    padding: Dp,
    sheetAnimationAxis: () -> Float
) {
    val iconSize = 40.dp
    val mediaPlayer = remember { MediaPlayer.require() }
    val interactionSource = remember { MutableInteractionSource() }

    val artworkData by remember { derivedStateOf { mediaPlayer.currentMediaMetadata?.artworkData } }

    val bitmap by produceState<Bitmap?>(initialValue = null, artworkData) {
        value = withContext(Dispatchers.IO) {
            if (artworkData != null) {
                BitmapFactory.decodeByteArray(
                    artworkData, 0, artworkData!!.size,
                    BitmapFactory.Options().apply {
                        inSampleSize = 4
                    }
                )
            } else {
                null
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (0.9f < sheetAnimationAxis()) scope.launch { scaffoldState.bottomSheetState.expand() }
            }
            .height(miniPlayerHeight)
            .padding(padding, padding, miniPlayerHeight / 2 - iconSize / 2, padding)
            .graphicsLayer {
                alpha = (sheetAnimationAxis() * 4f - 3f).clamp.sin01
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(padding)
    ) {
        val artboardShape = RoundedCornerShape(percent = 50)
        if (bitmap != null) Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "", Modifier
            .size(miniPlayerHeight - padding * 2)
            .clip(artboardShape))
        else Box(
            modifier = Modifier
                .size(miniPlayerHeight - padding * 2)
                .border(
                    2.dp,
                    color = MaterialTheme.colorScheme.inversePrimary,
                    shape = artboardShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icons.MusicNote(Modifier.size(iconSize), MaterialTheme.colorScheme.primary)
        }
        Box(
            modifier = Modifier.weight(1f, fill = true)
        ) {
            Column {
                Text(
                    mediaPlayer.currentTrack?.title ?: "no song playing",
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 3000,
                        repeatDelayMillis = 2000,
                        velocity = 30.dp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    mediaPlayer.currentTrack?.artistsString() ?: "unknown artist",
                    softWrap = false,
                    fontSize = 14.sp,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (mediaPlayer.currentTrack != null) Row {
            val size = Modifier.size(iconSize)
            IconButton(
                enabled = 0.9f < sheetAnimationAxis(),
                modifier = size,
                onClick = mediaPlayer::executePrev,
                content = { Icons.SkipPrevious(size, MaterialTheme.colorScheme.primary) }
            )
            IconButton(
                enabled = 0.9f < sheetAnimationAxis(),
                modifier = size,
                onClick = { if (mediaPlayer.isPlaying) mediaPlayer.executePause() else mediaPlayer.executePlay() },
                content = {
                    if (mediaPlayer.willPlay && !mediaPlayer.isPlaying) LoadingIndicator(modifier = size.semantics{contentDescription = "Loading"}, color = LocalContentColor.current)
                    else if (mediaPlayer.isPlaying) Icons.Pause(size)
                    else Icons.Play(size)
                }
            )
            IconButton(
                enabled = 0.9f < sheetAnimationAxis(),
                modifier = size,
                onClick = mediaPlayer::executeNext,
                content = { Icons.SkipNext(size, MaterialTheme.colorScheme.primary) }
            )
        }
    }
}


fun millisToText(millis: Long): String {
    var s = millis / 1000L
    var m = s / 60L
    s -= (m * 60L)
    val h = m / 60L
    m -= (h * 60L)
    var ts = "$s"
    if (ts.length < 2) ts = "0$ts"
    if (h > 0L) {
        var tm = "$s"
        if (tm.length < 2) tm = "0$tm"
        return "$h:$tm:$ts"
    }
    return "$m:$ts"
}


@Composable
fun PlaybackSlider(isPlayerOpen: () -> Boolean) {
    val mediaPlayer = remember { MediaPlayer.require() }
    var currentPosition by remember { mutableFloatStateOf(0f) }
    var isSeeking by remember { mutableStateOf(false) }
    var mediaDuration by remember { mutableLongStateOf(mediaPlayer.getCurrentDuration().coerceAtLeast(1L)) }
    var mediaCurrentPosition by remember { mutableLongStateOf(mediaPlayer.getCurrentPosition()) }

    // Update current position periodically while playing
    LaunchedEffect(LocalLifecycleOwner.current) {
        while (true) {
//            Log.d("MainActivity", "effect iteration (${isPlayerOpen()})")
            if (!isSeeking && isPlayerOpen()) {
                currentPosition = mediaPlayer.getCurrentPosition().toFloat() / mediaPlayer.getCurrentDuration().coerceAtLeast(1L).toFloat()
                mediaCurrentPosition = mediaPlayer.getCurrentPosition()
                mediaDuration = mediaPlayer.getCurrentDuration()
            }
            delay(100L.milliseconds) // Update every half second
        }
    }
    if (mediaPlayer.currentTrack != null) {
        HeatmapGraph(
            mediaPlayer.currentTrack!!,
            modifier = Modifier
                .padding(24.dp, 24.dp, 24.dp, 0.dp)
        )
    }
    Column (
        modifier = Modifier
            .padding(24.dp, 0.dp, 24.dp, 24.dp)
    ) {
        InteractiveWavySlider(
            value = currentPosition,
            enabled = mediaPlayer.willPlay,
            onValueChange = { newValue ->
                isSeeking = true
                currentPosition = newValue
                mediaCurrentPosition = (currentPosition * mediaPlayer.getCurrentDuration()).toLong()
            },
            onValueChangeFinished = {
                mediaPlayer.executeSeek((currentPosition * mediaPlayer.getCurrentDuration()).toLong())
                isSeeking = false
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(millisToText(mediaCurrentPosition))
            Text(if (mediaDuration <= 0L) "" else millisToText(mediaDuration))
        }
    }

}

@SuppressLint("UseOfNonLambdaOffsetOverload")
@Composable
fun InteractiveWavySlider(
    value: Float,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    initialValue: Float = 0.5f,
    onValueChange: (Float) -> Unit = {},
    onValueChangeFinished: () -> Unit = {},
    onValueChangeCanceled: () -> Unit = {}
) {
    var widthPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                widthPx = coordinates.size.width.toFloat()
            }
            .pointerInput(widthPx) {
                if (widthPx <= 0f) return@pointerInput

                detectTapGestures { offset ->
                    val calculated = (offset.x / widthPx).coerceIn(0f, 1f)
                    onValueChange(calculated)
                    onValueChangeFinished()
                }
            }
            .pointerInput(widthPx) {
                if (widthPx <= 0f) return@pointerInput

                detectDragGestures(
                    onDragEnd = { onValueChangeFinished() },
                    onDragCancel = { onValueChangeCanceled() }
                ) { change, _ ->
                    change.consume()
                    val calculated = (change.position.x / widthPx).coerceIn(0f, 1f)
                    onValueChange(calculated)
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        LinearWavyProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            wavelength = 40.dp,
            stopSize = 0.dp,
            amplitude = { prg -> (if (0.05f < prg && prg < 0.95f) 1f else 0f) * (if (enabled) 1f else 0f) },
//            gapSize = 0.dp,
            waveSpeed = 18.dp,
            stroke = Stroke(6 * LocalDensity.current.density, cap = StrokeCap.Round),
            trackStroke = Stroke(6 * LocalDensity.current.density, cap = StrokeCap.Round)
        )
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(24.dp)
                .offset(x = with(LocalDensity.current) { (value * widthPx).toDp() - 3.dp }, y = 0.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}