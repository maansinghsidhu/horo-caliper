package com.northfield.horocaliper.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.northfield.horocaliper.domain.CaliperEngine
import com.northfield.horocaliper.domain.FitZone
import com.northfield.horocaliper.domain.WristFitAssessment
import com.northfield.horocaliper.ui.state.CaliperStudioState
import com.northfield.horocaliper.ui.theme.BluedSteelAccent
import com.northfield.horocaliper.ui.theme.BrassInstrumentGold
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dual-jaw Compose Canvas vernier caliper overlay with sub-millimeter pinch-zoom lock
 * and tick-by-tick haptic detents.
 */
@Composable
fun VernierCaliperCanvas(
    state: CaliperStudioState,
    onReadingChanged: (Double) -> Unit,
    onReferenceSpanChanged: (Float) -> Unit,
    onZoomChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(state.photoBitmap) { state.photoBitmap?.asImageBitmap() }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(256.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .testTag("vernier_caliper_canvas")
                .semantics {
                    contentDescription =
                        "${state.activeAxis.label}: ${CaliperEngine.formatMm(state.activeReadingMm)} millimeters"
                },
    ) {
        CaliperDrawingSurface(
            state = state,
            imageBitmap = imageBitmap,
            onReadingChanged = onReadingChanged,
            onReferenceSpanChanged = onReferenceSpanChanged,
            onZoomChanged = onZoomChanged,
        )

        ReadoutPillOverlay(
            state = state,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
        )

        ZoomBadgeOverlay(
            zoomFactor = state.zoomFactor,
            isLocked = state.isZoomLocked,
            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
        )
    }
}

@Composable
private fun CaliperDrawingSurface(
    state: CaliperStudioState,
    imageBitmap: ImageBitmap?,
    onReadingChanged: (Double) -> Unit,
    onReferenceSpanChanged: (Float) -> Unit,
    onZoomChanged: (Float) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val scaleTickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    var dragAnchorMm by remember(state.activeAxis) { mutableFloatStateOf(state.activeReadingMm.toFloat()) }
    var dragRefPx by remember(state.referenceObject) { mutableFloatStateOf(state.referenceSpanPx) }
    val latestZoom by rememberUpdatedState(state.zoomFactor)

    Canvas(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(state.isZoomLocked) {
                    if (!state.isZoomLocked) {
                        detectTwoFingerPinchZoom(
                            getCurrentZoom = { latestZoom },
                            onZoomChanged = onZoomChanged,
                        )
                    }
                }
                .pointerInput(state.isCalibrationMode, state.activeAxis, state.calibrationResult.pixelsPerMm) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragAnchorMm = state.activeReadingMm.toFloat()
                            dragRefPx = state.referenceSpanPx
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (state.isCalibrationMode) {
                                dragRefPx = (dragRefPx + dragAmount * 2f).coerceIn(100f, 1200f)
                                onReferenceSpanChanged(dragRefPx)
                            } else {
                                val pxPerMm = state.calibrationResult.pixelsPerMm.coerceAtLeast(2.0)
                                val deltaMm = (dragAmount * 2f / pxPerMm).toFloat()
                                val prev = dragAnchorMm.toDouble()
                                val next = (dragAnchorMm + deltaMm).coerceIn(4.0f, 78.0f)
                                dragAnchorMm = next
                                if (CaliperEngine.crossedDetent(prev, next.toDouble())) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onReadingChanged(next.toDouble())
                            }
                        },
                    )
                },
    ) {
        drawStageBackdrop(state, imageBitmap, gridColor, onSurfaceColor.copy(alpha = 0.35f))
        drawVernierScaleRail(
            pixelsPerMm = state.calibrationResult.pixelsPerMm.toFloat(),
            tickColor = if (imageBitmap != null) Color.White.copy(alpha = 0.85f) else scaleTickColor,
        )
        drawActiveCalipers(state, imageBitmap != null, primaryColor, secondaryColor)
    }
}

private fun DrawScope.drawStageBackdrop(
    state: CaliperStudioState,
    imageBitmap: ImageBitmap?,
    gridColor: Color,
    caseStroke: Color,
) {
    if (imageBitmap != null) {
        val destW = (size.width * state.zoomFactor).roundToInt()
        val destH = (size.height * state.zoomFactor).roundToInt()
        val offsetX = ((size.width - destW) / 2f).roundToInt()
        val offsetY = ((size.height - destH) / 2f).roundToInt()
        drawImage(
            image = imageBitmap,
            dstOffset = IntOffset(offsetX, offsetY),
            dstSize = IntSize(destW, destH),
        )
        drawRect(color = Color.Black.copy(alpha = 0.22f))
    } else {
        drawWatchBlueprintBackground(
            state = state,
            gridColor = gridColor,
            caseStroke = caseStroke,
            brassAccent = BrassInstrumentGold,
        )
    }
}

private fun DrawScope.drawActiveCalipers(
    state: CaliperStudioState,
    hasPhoto: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
) {
    if (state.isCalibrationMode) {
        drawCalibrationBrackets(
            spanPx = state.referenceSpanPx.coerceIn(80f, size.width * 0.9f),
            steelColor = if (hasPhoto) Color(0xFF8EC5FF) else secondaryColor,
        )
    } else {
        val jawSpanPx =
            CaliperEngine.mmToSpanPx(
                state.activeReadingMm,
                state.calibrationResult.pixelsPerMm,
            ).coerceIn(24f, size.width * 0.88f)
        drawDualVernierJaws(
            jawSpanPx = jawSpanPx,
            brassColor = if (hasPhoto) Color(0xFFF3C363) else primaryColor,
            accentFill = BrassInstrumentGold.copy(alpha = 0.14f),
        )
    }
}

@Composable
private fun ZoomBadgeOverlay(
    zoomFactor: Float,
    isLocked: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Text(
            text =
                if (isLocked) {
                    "LOCKED %.1fx".format(java.util.Locale.US, zoomFactor)
                } else {
                    "ZOOM %.1fx".format(java.util.Locale.US, zoomFactor)
                },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ReadoutPillOverlay(
    state: CaliperStudioState,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
        shape = RoundedCornerShape(999.dp),
        tonalElevation = 2.dp,
        modifier =
            modifier.border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                RoundedCornerShape(999.dp),
            ),
    ) {
        val text =
            if (state.isCalibrationMode) {
                "REF ${state.referenceObject.displayName}: " +
                    "${CaliperEngine.formatMm(state.calibrationResult.effectiveReferenceMm)} mm"
            } else {
                "${state.activeAxis.label}: ${CaliperEngine.formatMm(state.activeReadingMm)} mm"
            }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("caliper_live_readout"),
        )
    }
}

private fun DrawScope.drawWatchBlueprintBackground(
    state: CaliperStudioState,
    gridColor: Color,
    caseStroke: Color,
    brassAccent: Color,
) {
    val step = 24.dp.toPx()
    var x = step
    while (x < size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }

    val center = Offset(size.width / 2f, size.height / 2f + 10.dp.toPx())
    val pxPerMm = state.calibrationResult.pixelsPerMm.toFloat().coerceIn(2.5f, 16f)
    val radius = ((state.readings.caseDiameterMm.toFloat() * pxPerMm) / 2f).coerceIn(28f, size.height * 0.34f)
    val lugSpanHalf = ((state.readings.lugToLugMm.toFloat() * pxPerMm) / 2f).coerceIn(radius + 8f, size.height * 0.44f)
    val lugHalfWidth = ((state.readings.lugWidthMm.toFloat() * pxPerMm) / 2f).coerceIn(14f, radius * 0.78f)

    val lugThickness = 5.dp.toPx()
    drawRect(
        color = caseStroke,
        topLeft = Offset(center.x - lugHalfWidth - lugThickness, center.y - lugSpanHalf),
        size = Size(lugThickness, lugSpanHalf * 2f),
    )
    drawRect(
        color = caseStroke,
        topLeft = Offset(center.x + lugHalfWidth, center.y - lugSpanHalf),
        size = Size(lugThickness, lugSpanHalf * 2f),
    )
    drawRoundRect(
        color = brassAccent.copy(alpha = 0.55f),
        topLeft = Offset(center.x + radius - 2f, center.y - 7.dp.toPx()),
        size = Size(8.dp.toPx(), 14.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx()),
    )
    drawCircle(color = caseStroke, radius = radius, center = center, style = Stroke(width = 2.dp.toPx()))
    drawCircle(
        color = brassAccent.copy(alpha = 0.35f),
        radius = radius * 0.84f,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawLine(
        color = brassAccent.copy(alpha = 0.65f),
        start = center,
        end = Offset(center.x, center.y - radius * 0.58f),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = caseStroke,
        start = center,
        end = Offset(center.x + radius * 0.42f, center.y + radius * 0.12f),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawVernierScaleRail(
    pixelsPerMm: Float,
    tickColor: Color,
) {
    val railY = size.height - 22.dp.toPx()
    drawLine(
        color = tickColor.copy(alpha = 0.5f),
        start = Offset(16.dp.toPx(), railY),
        end = Offset(size.width - 16.dp.toPx(), railY),
        strokeWidth = 1.5f,
    )
    val safeStep = pixelsPerMm.coerceIn(4f, 40f)
    val centerX = size.width / 2f
    var index = -40
    while (index <= 40) {
        val tickX = centerX + index * safeStep
        if (tickX in 18.dp.toPx()..(size.width - 18.dp.toPx())) {
            val tickHeight =
                when {
                    index % 10 == 0 -> 14.dp.toPx()
                    index % 5 == 0 -> 10.dp.toPx()
                    else -> 6.dp.toPx()
                }
            drawLine(
                color = tickColor,
                start = Offset(tickX, railY - tickHeight),
                end = Offset(tickX, railY),
                strokeWidth = if (index % 5 == 0) 2f else 1f,
            )
        }
        index++
    }
}

private fun DrawScope.drawCalibrationBrackets(
    spanPx: Float,
    steelColor: Color,
) {
    val leftX = (size.width - spanPx) / 2f
    val rightX = (size.width + spanPx) / 2f
    val topY = 52.dp.toPx()
    val bottomY = size.height - 32.dp.toPx()

    drawRect(
        color = BluedSteelAccent.copy(alpha = 0.12f),
        topLeft = Offset(leftX, topY),
        size = Size(spanPx, bottomY - topY),
    )
    drawLine(steelColor, Offset(leftX, topY), Offset(leftX, bottomY), strokeWidth = 3.dp.toPx())
    drawLine(steelColor, Offset(rightX, topY), Offset(rightX, bottomY), strokeWidth = 3.dp.toPx())
    drawLine(
        steelColor,
        Offset(leftX, (topY + bottomY) / 2f),
        Offset(rightX, (topY + bottomY) / 2f),
        strokeWidth = 2.dp.toPx(),
    )
}

private fun DrawScope.drawDualVernierJaws(
    jawSpanPx: Float,
    brassColor: Color,
    accentFill: Color,
) {
    val leftX = (size.width - jawSpanPx) / 2f
    val rightX = (size.width + jawSpanPx) / 2f
    val topY = 48.dp.toPx()
    val bottomY = size.height - 28.dp.toPx()
    val midY = (topY + bottomY) / 2f

    drawRect(
        color = accentFill,
        topLeft = Offset(leftX, topY),
        size = Size(jawSpanPx, bottomY - topY),
    )
    drawLine(brassColor, Offset(leftX, topY), Offset(leftX, bottomY), strokeWidth = 3.dp.toPx())
    drawLine(brassColor, Offset(rightX, topY), Offset(rightX, bottomY), strokeWidth = 3.dp.toPx())
    drawLine(brassColor, Offset(leftX, midY), Offset(rightX, midY), strokeWidth = 1.5.dp.toPx())

    drawCircle(color = brassColor, radius = 7.dp.toPx(), center = Offset(leftX, midY))
    drawCircle(color = brassColor, radius = 7.dp.toPx(), center = Offset(rightX, midY))
}

/**
 * Ergonomic wrist-fit proportion arc visualizing lug-to-lug span vs flat wrist width.
 */
@Composable
fun WristFitProportionArc(
    assessment: WristFitAssessment,
    lugToLugMm: Double,
    wristWidthMm: Double,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val zoneColor =
        when (assessment.fitZone) {
            FitZone.COMPACT_VINTAGE -> MaterialTheme.colorScheme.secondary
            FitZone.BALANCED_DAILY -> MaterialTheme.colorScheme.tertiary
            FitZone.FULL_WRIST_SPAN -> MaterialTheme.colorScheme.primary
            FitZone.LUG_OVERHANG_RISK -> MaterialTheme.colorScheme.error
        }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Canvas(modifier = Modifier.height(64.dp).fillMaxWidth(0.28f)) {
                val strokeW = 8.dp.toPx()
                val arcSize = Size(size.width - strokeW, (size.width - strokeW))
                val topLeft = Offset(strokeW / 2f, 8.dp.toPx())
                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
                val progress =
                    ((assessment.lugToLugToWristRatio - 0.50) / 0.55)
                        .toFloat()
                        .coerceIn(0.08f, 1f)
                drawArc(
                    color = zoneColor,
                    startAngle = 180f,
                    sweepAngle = 180f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = assessment.fitZone.label, style = MaterialTheme.typography.titleMedium, color = zoneColor)
                Text(
                    text =
                        "L2L ${CaliperEngine.formatMm(lugToLugMm)} / " +
                            "Wrist ${CaliperEngine.formatMm(wristWidthMm)} mm " +
                            "(${(assessment.lugToLugToWristRatio * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Strap: ${assessment.recommendedStrapTaper} Â· ${assessment.guidanceText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private suspend fun PointerInputScope.detectTwoFingerPinchZoom(
    getCurrentZoom: () -> Float,
    onZoomChanged: (Float) -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } < 2) continue
            val zoom = event.calculateZoom()
            if (abs(zoom - 1f) > 0.01f) {
                onZoomChanged((getCurrentZoom() * zoom).coerceIn(1f, 4f))
                event.changes.forEach { change -> change.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}
