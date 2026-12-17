package dev.lefredy.mestounes.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class PieSlice(
    val label: String,
    val value: Float,
    val color: Color
)

@Composable
fun PieChart(
    slices: List<PieSlice>,
    modifier: Modifier = Modifier,
    chartSize: Dp = 200.dp
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat()
    var startAngle = -90f // Start at 12 o'clock
    Column() {
        Canvas(modifier = modifier.size(chartSize)) {
            slices.forEach { slice ->
                val sweepAngle = (slice.value / total) * 360f
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = true // Set to false with Stroke() for a Donut Chart
                )
                startAngle += sweepAngle
            }
        }
        for (slice in slices) {
            Text(slice.label, color = slice.color)
        }
    }
}