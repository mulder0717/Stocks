package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.DonutMode
import com.example.domain.DonutSlice
import com.example.ui.theme.PortfolioTheme
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.util.Formatters
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun AllocationDonutCard(
    slices: List<DonutSlice>,
    donutMode: DonutMode,
    onModeSelected: (DonutMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PortfolioTheme.colors
    var selectedSliceIndex by remember(slices, donutMode) { mutableIntStateOf(-1) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Top Row: Cost / Market Value Switcher on Left
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.subtleSurface,
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        DonutModeButton(
                            label = stringResource(R.string.mode_cost),
                            selected = donutMode == DonutMode.COST,
                            onClick = { onModeSelected(DonutMode.COST) },
                            tag = "donut_mode_cost"
                        )
                        DonutModeButton(
                            label = stringResource(R.string.mode_market_value),
                            selected = donutMode == DonutMode.MARKET_VALUE,
                            onClick = { onModeSelected(DonutMode.MARKET_VALUE) },
                            tag = "donut_mode_value"
                        )
                    }
                }

                Text(
                    text = if (donutMode == DonutMode.COST) "依買入總成本" else "依即時總市值",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (slices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "暫無持倉比例資料",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textTertiary
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left: Interactive Animated Canvas Donut Chart
                    val animatedSweeps = slices.map { slice ->
                        val target = (slice.percentage / 100.0 * 360.0).toFloat()
                        val animated by animateFloatAsState(
                            targetValue = target,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "slice_sweep_${slice.label}"
                        )
                        animated
                    }

                    Box(
                        modifier = Modifier.size(144.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val gapAngle = if (slices.size > 1) 2.2f else 0f
                        Canvas(
                            modifier = Modifier
                                .size(144.dp)
                                .pointerInput(slices) {
                                    detectTapGestures { tapOffset ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx = tapOffset.x - cx
                                        val dy = tapOffset.y - cy
                                        val dist = hypot(dx, dy)
                                        val outerR = minOf(cx, cy)
                                        val innerR = outerR * 0.45f
                                        if (dist < innerR) {
                                            selectedSliceIndex = -1
                                            return@detectTapGestures
                                        }
                                        // Convert angle to clockwise from -90 deg (12 o'clock)
                                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                        if (deg < 0f) deg += 360f
                                        var acc = 0f
                                        var hit = -1
                                        slices.forEachIndexed { idx, slice ->
                                            val sweep = (slice.percentage / 100.0 * 360.0).toFloat()
                                            if (deg >= acc && deg <= acc + sweep) {
                                                hit = idx
                                            }
                                            acc += sweep
                                        }
                                        selectedSliceIndex = if (selectedSliceIndex == hit) -1 else hit
                                    }
                                }
                        ) {
                            val strokePx = 21.dp.toPx()
                            val selectedExtra = 4.dp.toPx()
                            val inset = strokePx / 2f + selectedExtra
                            val arcSize = Size(
                                width = (size.width - inset * 2f).coerceAtLeast(1f),
                                height = (size.height - inset * 2f).coerceAtLeast(1f)
                            )
                            val topLeft = Offset(inset, inset)

                            // Subtle track ring
                            drawArc(
                                color = colors.cardElevated,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx)
                            )

                            var startAngle = -90f
                            slices.forEachIndexed { index, slice ->
                                val rawSweep = animatedSweeps.getOrElse(index) { 0f }
                                val drawSweep = (rawSweep - gapAngle).coerceAtLeast(0.8f)
                                val isSelected = selectedSliceIndex == index
                                val baseColor = colors.donutColors[slice.colorIndex % colors.donutColors.size]
                                val alpha = if (selectedSliceIndex == -1 || isSelected) 1f else 0.38f

                                drawArc(
                                    color = baseColor.copy(alpha = alpha),
                                    startAngle = startAngle + gapAngle / 2f,
                                    sweepAngle = drawSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (isSelected) strokePx + selectedExtra else strokePx,
                                        cap = StrokeCap.Butt
                                    )
                                )
                                startAngle += rawSweep
                            }
                        }

                        // Center Label ("持股占比" or active tapped slice)
                        val activeSlice = slices.getOrNull(selectedSliceIndex)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            if (activeSlice != null) {
                                Text(
                                    text = activeSlice.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = Formatters.formatPlainPercent(activeSlice.percentage),
                                    style = TabularNumberStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = colors.gold
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.label_allocation_ratio),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (donutMode == DonutMode.COST) "成本權重" else "市值權重",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary
                                )
                            }
                        }
                    }

                    // Right: Top-5 + Other Ranked Legend List (2 decimal precision)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slices.forEachIndexed { index, slice ->
                            val dotColor = colors.donutColors[slice.colorIndex % colors.donutColors.size]
                            val isHighlighted = selectedSliceIndex == index
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isHighlighted) colors.cardElevated else colors.cardSurface
                                    )
                                    .clickable {
                                        selectedSliceIndex = if (selectedSliceIndex == index) -1 else index
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (slice.isOther) colors.textSecondary else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatPlainPercent(slice.percentage),
                                    style = TabularNumberStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (isHighlighted) colors.gold else colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val colors = PortfolioTheme.colors
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.gold else colors.subtleSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary
        )
    }
}
