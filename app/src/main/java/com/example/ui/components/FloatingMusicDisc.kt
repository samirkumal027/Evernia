package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MusicPlayerController
import kotlin.math.roundToInt

/**
 * Compact spinning vinyl music disc docked at the lower edge (right or left side).
 * - Single tap opens Music Studio immediately.
 * - Long press opens a tiny quick-controls pill (Play/Pause, Next, Close).
 * - Drag left/right to dock on either the lower-left or lower-right side, or slide slightly up/down.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BoxScope.FloatingMusicDiscOverlay(
    visible: Boolean,
    onOpenMusicStudio: () -> Unit,
) {
    val context = LocalContext.current
    val playback by MusicPlayerController.state.collectAsStateWithLifecycle()
    val track = playback.currentTrack ?: return
    if (!visible) return

    var dockRight by remember { mutableStateOf(true) }
    var showMiniControls by remember { mutableStateOf(false) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }

    val transition = rememberInfiniteTransition(label = "vinyl_spin")
    val spinAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vinyl_rotation_deg",
    )

    val discNeonBrush = remember {
        Brush.sweepGradient(
            listOf(
                Color(0xFF00BAFD),
                Color(0xFF6366F1),
                Color(0xFFD800FF),
                Color(0xFF00BAFD),
            )
        )
    }

    val discContent: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(50.dp)
                .shadow(elevation = 10.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(discNeonBrush)
                .semantics {
                    contentDescription = if (playback.isPlaying) {
                        "Playing ${track.title}. Tap to open Music Studio. Long press for controls. Drag left or right."
                    } else {
                        "Paused ${track.title}. Tap to open Music Studio. Long press for controls. Drag left or right."
                    }
                }
                .pointerInput(dockRight) {
                    detectDragGestures(
                        onDragStart = { dragAccumX = 0f },
                        onDragEnd = {
                            if (dockRight && dragAccumX < -120f) dockRight = false
                            else if (!dockRight && dragAccumX > 120f) dockRight = true
                            dragAccumX = 0f
                        },
                        onDragCancel = { dragAccumX = 0f },
                        onDrag = { _, dragAmount ->
                            dragAccumX += dragAmount.x
                            offsetY = (offsetY + dragAmount.y).coerceIn(-380f, 12f)
                        },
                    )
                }
                .combinedClickable(
                    onClick = {
                        showMiniControls = false
                        onOpenMusicStudio()
                    },
                    onLongClick = { showMiniControls = !showMiniControls },
                )
                .testTag("floating_music_disc"),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0F1F))
                    .graphicsLayer {
                        rotationZ = if (playback.isPlaying) spinAngle else 0f
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.09f),
                        radius = size.minDimension * 0.43f,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.07f),
                        radius = size.minDimension * 0.34f,
                        style = Stroke(width = 0.9.dp.toPx()),
                    )
                }
                AsyncImage(
                    model = track.artworkUrl.ifBlank { R.drawable.img_evernia_logo },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(25.dp)
                        .clip(CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0F1F)),
                )
            }
        }
    }

    val miniControlsPill: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = showMiniControls,
            enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.85f, animationSpec = tween(180)),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 8.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = { MusicPlayerController.togglePlayPause(context) },
                        modifier = Modifier.testTag("floating_disc_play_pause"),
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause music" else "Resume music",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = { MusicPlayerController.skipNext(context) },
                        modifier = Modifier.testTag("floating_disc_next"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Next shuffled track",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = {
                            showMiniControls = false
                            MusicPlayerController.stop(context)
                        },
                        modifier = Modifier.testTag("floating_disc_stop"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Stop music",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .align(if (dockRight) Alignment.BottomEnd else Alignment.BottomStart)
            .offset { IntOffset(0, offsetY.roundToInt()) }
            .padding(horizontal = 10.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dockRight) {
            miniControlsPill()
            discContent()
        } else {
            discContent()
            miniControlsPill()
        }
    }
}
