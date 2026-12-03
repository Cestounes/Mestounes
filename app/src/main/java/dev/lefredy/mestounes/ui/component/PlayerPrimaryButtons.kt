package dev.lefredy.mestounes.ui.component

import androidx.compose.animation.core.EaseInOutExpo
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lefredy.mestounes.ui.icons.Icons


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerPrimaryButtons(
    isPlaying: Boolean,
    isLoading: Boolean,
    onSkipPrev: (() -> Unit)? = null,
    onPlayPause: (() -> Unit),
    onSkipNext: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {

    val btnHeight = 96.dp
    val iconSize = 48.dp
    val cornerSize = btnHeight/2
    val pressedCornerSize = btnHeight/4

    val sideBg = MaterialTheme.colorScheme.primaryContainer
    val sideFg = MaterialTheme.colorScheme.onPrimaryContainer
    val mainBg = MaterialTheme.colorScheme.primary
    val mainFg = MaterialTheme.colorScheme.onPrimary

    val prevInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }

    val isPrevPressed by prevInteraction.collectIsPressedAsState()
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val isNextPressed by nextInteraction.collectIsPressedAsState()

    val prevButtonWeight by animateFloatAsState(
        targetValue =
            if (isPrevPressed) 0.9f
            else if (isPlayPressed) 0.4f
            else if (isNextPressed) 0.5f
            else 0.6f,
        animationSpec = spring(0.6f, 500f),
        label = "prevButtonWeight"
    )
    val playButtonWeight by animateFloatAsState(
        targetValue =
            if (isPlayPressed) 1.6f
            else if (isPrevPressed||isNextPressed) 1.0f
            else 1.3f,
        animationSpec = spring(0.6f, 500f),
        label = "playButtonWeight"
    )
    val nextButtonWeight by animateFloatAsState(
        targetValue =
            if (isNextPressed) 0.9f
            else if (isPlayPressed) 0.4f
            else if (isPrevPressed) 0.5f
            else 0.6f,
        animationSpec = spring(0.6f, 500f),
        label = "nextButtonWeight"
    )
    val playPauseFactor by animateFloatAsState(
        targetValue =
            if (isPlaying) 2f
            else 1f,
        animationSpec = spring(0.6f, 500f),
        label = "playPauseFactor"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        FilledTonalButton(
            onClick = { onSkipPrev?.invoke() },
            enabled = onSkipPrev != null,
            shapes = ButtonDefaults.shapes(
                shape = RoundedCornerShape(cornerSize),
                pressedShape = RoundedCornerShape(pressedCornerSize)
            ),
            interactionSource = prevInteraction,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = sideBg, // .copy(alpha = 0.8f),
                contentColor = sideFg,
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .height(btnHeight)
                .weight(prevButtonWeight)
        ) { Icons.SkipPrevious(Modifier.size(iconSize)) }

        Spacer(Modifier.width(6.dp))

        FilledTonalButton(
            onClick = { onPlayPause() },
            enabled = true,
            shapes = ButtonDefaults.shapes(
                shape = RoundedCornerShape(cornerSize / playPauseFactor),
                pressedShape = RoundedCornerShape(pressedCornerSize)
            ),
            interactionSource = playInteraction,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = mainBg, // .copy(alpha = 0.8f),
                contentColor = mainFg,
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .height(btnHeight)
                .weight(playButtonWeight)
        ) {
            if (isLoading) LoadingIndicator(modifier = Modifier.size(iconSize).semantics{contentDescription = "Loading"}, color = LocalContentColor.current)
            else if (isPlaying) Icons.Pause(Modifier.size(iconSize))
            else Icons.Play(Modifier.size(iconSize))
        }

        Spacer(Modifier.width(6.dp))

        FilledTonalButton(
            onClick = { onSkipNext?.invoke() },
            enabled = onSkipNext != null,
            shapes = ButtonDefaults.shapes(
                shape = RoundedCornerShape(cornerSize),
                pressedShape = RoundedCornerShape(pressedCornerSize)
            ),
            interactionSource = nextInteraction,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = sideBg, // .copy(alpha = 0.8f),
                contentColor = sideFg,
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .height(btnHeight)
                .weight(nextButtonWeight)
        ) { Icons.SkipNext(Modifier.size(iconSize)) }
    }
}