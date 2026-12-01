package com.focusguard.app.core.designsystem.components.dial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.designsystem.theme.DialColors
import com.focusguard.app.core.designsystem.theme.FocusTheme

internal class FocusDialDrawing(
    val center: Offset,
    val outerEdgeRadius: Float,
    val numeralRadius: Float,
    val bezelRadius: Float,
    val trackRadius: Float,
    val bezelStroke: Stroke,
    val bezelArcStroke: Stroke,
    val trackStroke: Stroke,
    val trackArcStroke: Stroke,
    val ticks: List<FocusDialTick>
)

internal data class FocusDialTick(
    val angle: Float,
    val major: Boolean,
    val start: Offset,
    val end: Offset,
    val width: Float
)

internal fun CacheDrawScope.cacheFocusDialDrawing(): FocusDialDrawing {
    val center = Offset(size.width / 2f, size.height / 2f)
    val outer = size.minDimension / 2f - 4.dp.toPx()
    val numeral = outer - 12.dp.toPx()
    val bezel = numeral - 19.dp.toPx()
    val tickOuter = bezel - 5.dp.toPx()
    val ticks = List(60) { index ->
        val angle = index * 6f
        val major = index % 5 == 0
        val tickInner = tickOuter - if (major) 12.dp.toPx() else 6.5.dp.toPx()
        FocusDialTick(
            angle, major,
            FocusDialGeometry.pointOnCircle(center, tickInner, angle),
            FocusDialGeometry.pointOnCircle(center, tickOuter, angle),
            if (major) 2.5.dp.toPx() else 1.3.dp.toPx()
        )
    }
    return FocusDialDrawing(
        center, outer, numeral, bezel, tickOuter - 14.dp.toPx(),
        Stroke(width = 7.dp.toPx()), Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
        Stroke(width = 12.dp.toPx()), Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round),
        ticks
    )
}

internal fun DrawScope.drawFocusDialCanvas(
    drawing: FocusDialDrawing,
    dial: DialColors,
    ambientBrush: Brush,
    unwrappedAngleDeg: Float,
    minAngleDeg: Float,
    maxAngleDeg: Float,
    numeralLayouts: List<TextLayoutResult>
) {
    val (completedHours, sweepAngleDeg, thumbAngleDeg) = when {
        unwrappedAngleDeg < minAngleDeg -> {
            Triple(0, minAngleDeg.coerceIn(0f, 360f), unwrappedAngleDeg)
        }
        unwrappedAngleDeg > maxAngleDeg -> {
            val (hrs, sweep) = FocusDialGeometry.decomposeUnwrappedAngle(maxAngleDeg)
            Triple(hrs, sweep, sweep + (unwrappedAngleDeg - maxAngleDeg))
        }
        else -> {
            val (hrs, sweep) = FocusDialGeometry.decomposeUnwrappedAngle(unwrappedAngleDeg)
            Triple(hrs, sweep, sweep)
        }
    }

    val center = drawing.center
    val bezelArcRadius = drawing.bezelRadius
    val trackRadius = drawing.trackRadius

    drawCircle(
        brush = ambientBrush,
        radius = drawing.outerEdgeRadius,
        center = center
    )

    drawCircle(
        color = dial.ringTrack,
        radius = bezelArcRadius,
        center = center,
        style = drawing.bezelStroke
    )
    val bezelSweep = if (completedHours > 0) 360f else sweepAngleDeg.coerceIn(0f, 360f)
    if (bezelSweep > 0f) {
        drawArc(
            color = dial.sweepArcDark,
            startAngle = -90f,
            sweepAngle = bezelSweep,
            useCenter = false,
            topLeft = Offset(center.x - bezelArcRadius, center.y - bezelArcRadius),
            size = Size(bezelArcRadius * 2f, bezelArcRadius * 2f),
            style = drawing.bezelArcStroke
        )
    }

    drawCircle(
        color = dial.ringTrack,
        radius = trackRadius,
        center = center,
        style = drawing.trackStroke
    )
    if (sweepAngleDeg > 0f) {
        drawArc(
            color = dial.sweepArcActive,
            startAngle = -90f,
            sweepAngle = sweepAngleDeg.coerceIn(0f, 360f),
            useCenter = false,
            topLeft = Offset(center.x - trackRadius, center.y - trackRadius),
            size = Size(trackRadius * 2f, trackRadius * 2f),
            style = drawing.trackArcStroke
        )
    }

    for (index in drawing.ticks.indices) {
        val tick = drawing.ticks[index]
        val deg = tick.angle
        val isMajor = tick.major
        val isLit = (deg == 0f && completedHours > 0) || (deg >= 0.1f && deg <= sweepAngleDeg)
        val tickColor = when {
            isLit && isMajor -> dial.sweepArcActive
            isLit -> dial.sweepArcActive.copy(alpha = 0.72f)
            isMajor -> dial.tickMajor
            else -> dial.tickMinor
        }
        drawLine(
            color = tickColor,
            start = tick.start,
            end = tick.end,
            strokeWidth = tick.width,
            cap = StrokeCap.Round
        )
    }

    numeralLayouts.forEachIndexed { idx, layout ->
        val deg = idx * 60f
        val pos = FocusDialGeometry.pointOnCircle(center, drawing.numeralRadius, deg)
        val topLeft = Offset(pos.x - layout.size.width / 2f, pos.y - layout.size.height / 2f)
        val isNearSweep = deg <= sweepAngleDeg + 6f && (deg > 0f || sweepAngleDeg > 350f || completedHours > 0)
        drawText(
            textLayoutResult = layout,
            topLeft = topLeft,
            color = if (isNearSweep) dial.numeralActiveText else dial.numeralText
        )
    }

    val thumbCenter = FocusDialGeometry.pointOnCircle(center, trackRadius, thumbAngleDeg)
    drawCircle(
        color = dial.sweepArcActive.copy(alpha = 0.24f),
        radius = 20.dp.toPx(),
        center = thumbCenter
    )
    drawCircle(
        color = dial.centerDisc,
        radius = 12.5.dp.toPx(),
        center = thumbCenter
    )
    drawCircle(
        color = dial.handleFill,
        radius = 10.5.dp.toPx(),
        center = thumbCenter
    )
    drawCircle(
        color = dial.handleCore,
        radius = 4.dp.toPx(),
        center = thumbCenter
    )
}

@Composable
internal fun FocusDialPresetRow(
    presets: List<Int>,
    selectedMinutesProvider: () -> Int,
    onSelectPreset: (Int) -> Unit
) {
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val selectedMinutes = selectedMinutesProvider()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        presets.forEach { mins ->
            val selected = selectedMinutes == mins
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(r.pill))
                    .clickable { onSelectPreset(mins) },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(r.pill),
                    color = if (selected) c.accent else c.surface2,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) c.accent else c.borderSubtle
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (mins >= 60 && mins % 60 == 0) "${mins / 60}h" else "${mins}m",
                            color = if (selected) c.onAccent else c.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
