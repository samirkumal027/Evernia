package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive circular analog clock dial picker.
 * Users drag or tap directly around the dial to spin the clock hand for Hour (1..12) and Minute (0..59).
 */
@Composable
fun CircularClockDialPicker(
    hour24: Int,
    minute: Int,
    onTimeChange: (hour24: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectingMinutes by remember { mutableStateOf(false) }

    val isPm = hour24 >= 12
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val surfaceDialColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    fun handlePoint(offset: Offset, width: Float, height: Float, finishAutoAdvance: Boolean) {
        val cx = width / 2f
        val cy = height / 2f
        val dx = offset.x - cx
        val dy = offset.y - cy
        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
        if (deg < 0.0) deg += 360.0

        if (!selectingMinutes) {
            val h12 = ((deg / 30.0).roundToInt() % 12).let { if (it == 0) 12 else it }
            val next24 = when {
                isPm && h12 < 12 -> h12 + 12
                !isPm && h12 == 12 -> 0
                else -> h12
            }
            onTimeChange(next24, minute)
            if (finishAutoAdvance) selectingMinutes = true
        } else {
            val m = ((deg / 6.0).roundToInt() % 60).coerceIn(0, 59)
            onTimeChange(hour24, m)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Digital readout chips (tap Hour or Minute to spin that hand) + AM/PM toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (!selectingMinutes) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = { selectingMinutes = false },
                modifier = Modifier.testTag("dial_select_hour"),
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", hour12),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (!selectingMinutes) MaterialTheme.colorScheme.primary else onSurfaceColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            Text(
                text = ":",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = onSurfaceColor,
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selectingMinutes) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = { selectingMinutes = true },
                modifier = Modifier.testTag("dial_select_minute"),
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", minute),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (selectingMinutes) MaterialTheme.colorScheme.primary else onSurfaceColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.size(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FilterChip(
                    selected = !isPm,
                    onClick = {
                        if (isPm) onTimeChange((hour24 - 12).coerceIn(0, 23), minute)
                    },
                    label = { Text("AM", fontWeight = FontWeight.Bold) },
                )
                FilterChip(
                    selected = isPm,
                    onClick = {
                        if (!isPm) onTimeChange((hour24 + 12).coerceIn(0, 23), minute)
                    },
                    label = { Text("PM", fontWeight = FontWeight.Bold) },
                )
            }
        }

        Text(
            text = if (!selectingMinutes) "Drag the hand to set Hour" else "Drag the hand to set Minute",
            style = MaterialTheme.typography.labelMedium,
            color = mutedColor,
        )

        // Circular draggable clock face
        Box(
            modifier = Modifier
                .size(224.dp)
                .testTag("circular_clock_dial"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(selectingMinutes, hour24, minute, isPm) {
                        detectTapGestures { pos ->
                            handlePoint(pos, size.width.toFloat(), size.height.toFloat(), finishAutoAdvance = !selectingMinutes)
                        }
                    }
                    .pointerInput(selectingMinutes, hour24, minute, isPm) {
                        detectDragGestures(
                            onDrag = { change, _ ->
                                change.consume()
                                handlePoint(change.position, size.width.toFloat(), size.height.toFloat(), finishAutoAdvance = false)
                            },
                            onDragEnd = {
                                if (!selectingMinutes) selectingMinutes = true
                            },
                        )
                    },
            ) {
                val radius = size.minDimension / 2f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val labelRadius = radius - 26.dp.toPx()

                // Dial background
                drawCircle(color = surfaceDialColor, radius = radius, center = Offset(cx, cy))

                // Tick marks for minutes
                for (i in 0 until 60) {
                    val ang = Math.toRadians((i * 6 - 90).toDouble())
                    val isMajor = i % 5 == 0
                    val rStart = radius - (if (isMajor) 10.dp.toPx() else 5.dp.toPx())
                    val rEnd = radius - 2.dp.toPx()
                    drawLine(
                        color = if (isMajor) primaryColor.copy(alpha = 0.5f) else mutedColor.copy(alpha = 0.25f),
                        start = Offset(cx + (rStart * cos(ang)).toFloat(), cy + (rStart * sin(ang)).toFloat()),
                        end = Offset(cx + (rEnd * cos(ang)).toFloat(), cy + (rEnd * sin(ang)).toFloat()),
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                    )
                }

                // Active angle & thumb
                val activeDeg = if (!selectingMinutes) (hour12 % 12) * 30.0 else minute * 6.0
                val activeRad = (activeDeg - 90.0) * PI / 180.0
                val thumbX = cx + (labelRadius * cos(activeRad)).toFloat()
                val thumbY = cy + (labelRadius * sin(activeRad)).toFloat()

                // Hand line
                drawLine(
                    color = primaryColor,
                    start = Offset(cx, cy),
                    end = Offset(thumbX, thumbY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // Center pivot
                drawCircle(color = primaryColor, radius = 5.dp.toPx(), center = Offset(cx, cy))
                // Glowing selector thumb
                drawCircle(color = primaryColor, radius = 18.dp.toPx(), center = Offset(thumbX, thumbY))

                // Numbers around the clock face
                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = 14.sp.toPx()
                    isFakeBoldText = true
                }
                val activeLabelValue = if (!selectingMinutes) hour12 else minute
                val count = 12
                for (step in 1..count) {
                    val value = if (!selectingMinutes) step else (step * 5) % 60
                    val deg = if (!selectingMinutes) step * 30.0 else value * 6.0
                    val rad = (deg - 90.0) * PI / 180.0
                    val tx = cx + (labelRadius * cos(rad)).toFloat()
                    val ty = cy + (labelRadius * sin(rad)).toFloat() - (textPaint.descent() + textPaint.ascent()) / 2f
                    val isSelected = value == activeLabelValue
                    textPaint.color = if (isSelected) onPrimaryColor.toArgb() else onSurfaceColor.toArgb()
                    val labelStr = if (!selectingMinutes) step.toString() else String.format(Locale.US, "%02d", value)
                    drawContext.canvas.nativeCanvas.drawText(labelStr, tx, ty, textPaint)
                }
            }
        }
    }
}
