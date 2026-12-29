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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MusicPlayerController
import kotlin.math.roundToInt

/**
 * Floating side spinning vinyl disc shown whenever a music track is loaded/playing
 * outside Music Studio. Users can drag it vertically along the right edge and tap
 * to expand quick playback controls or jump back into Music Studio.
 */
@Composable
fun FloatingMusicDiscOverlay(
    visible: Boolean,
    onOpenMusicStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val playback by MusicPlayerController.state.collectAsStateWithLifecycle()
    val track = playback.currentTrack ?: return
    if (!visible) return

    var expanded by remember { mutableStateOf(false) }
    var offsetY by remember { mutableFloatStateOf(0f) }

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

    Row(
        modifier = modifier
            .offset { IntOffset(0, offsetY.roundToInt()) }
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 }),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 68.dp, max = 128.dp)
                            .clickable {
                                expanded = false
                                onOpenMusicStudio()
                            }
                            .padding(end = 4.dp),
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (playback.isPlaying) "Playing" else "Paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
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
                            expanded = false
                            onOpenMusicStudio()
                        },
                        modifier = Modifier.testTag("floating_disc_open_studio"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Music Studio",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            expanded = false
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

        // Spinning Vinyl Disc Trigger (56.dp accessible target, vertically draggable)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .shadow(elevation = 10.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(discNeonBrush)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        offsetY = (offsetY + dragAmount).coerceIn(-650f, 380f)
                    }
                }
                .clickable { expanded = !expanded }
                .testTag("floating_music_disc"),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0F1F))
                    .graphicsLayer {
                        rotationZ = if (playback.isPlaying) spinAngle else 0f
                    },
            ) {
                // Subtle vinyl groove rings
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.09f),
                        radius = size.minDimension * 0.43f,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.07f),
                        radius = size.minDimension * 0.35f,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                // Center album art or new circular EVERNIA logo
                AsyncImage(
                    model = track.artworkUrl.ifBlank { R.drawable.img_evernia_logo },
                    contentDescription = if (playback.isPlaying) "Music playing: ${track.title}" else "Music paused: ${track.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape),
                )
                // Tiny vinyl center spindle
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0F1F)),
                )
            }
        }
    }
}
