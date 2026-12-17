package dev.lefredy.mestounes.ui.component

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import dev.lefredy.mestounes.core.Track
import dev.lefredy.mestounes.modules.HttpUrlConnectionAuthClient
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.storage.Stockage
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive


@Composable
fun HeatmapGraph(
    currentlyPlaying: Track,
    backgroundColor: Color = MaterialTheme.colorScheme.background,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsPreferences(context) }
    val stockage = remember(context) { Stockage(context) }
    val scope = rememberCoroutineScope()

    val primaryColor = MaterialTheme.colorScheme.primaryContainer
    val density = LocalDensity.current.density

    var heatmap by remember { mutableStateOf(listOf(0,0)) }

    LaunchedEffect(currentlyPlaying) {
        scope.launch {
            val httpClient = HttpUrlConnectionAuthClient()
            val baseUrl = settings.getServerAddress()
            val trackId = currentlyPlaying.trackId?.toString()
            if (trackId != null) {
                val res = httpClient.request(
                    "GET", "$baseUrl/api/v1/metrics/heatmap/$trackId",
                    bearerToken = stockage.charger("auth_token", "")
                )
                Log.d("Heatmap", res.code.toString())
                Log.d("Heatmap", res.body)
                val element = Json.parseToJsonElement(res.body).jsonObject
                heatmap = element[""]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull } ?: listOf(0, 0)
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        val maxValue = heatmap.maxOrNull() ?: 1
        val minValue = 0
        val width = size.width
        val xstep = width / (heatmap.size - 1)
        val range = ((maxValue - minValue).takeIf { it > 0 } ?: 1).toFloat()

        val coordinates = heatmap.mapIndexed { index, value ->
            val x = index * xstep
            val y = size.height - ((value - minValue) / range) * size.height
            Offset(x, y)
        }

        // 2. Build the smooth spline path using cubicTo
        val strokePath = Path().apply {
            moveTo(coordinates.first().x, coordinates.first().y)

            for (i in 0 until coordinates.size - 1) {
                val p1 = coordinates[i]
                val p2 = coordinates[i + 1]

                // Midpoint horizontal control points create a smooth S-curve
                val controlPoint1 = Offset((p1.x + p2.x) / 2f, p1.y)
                val controlPoint2 = Offset((p1.x + p2.x) / 2f, p2.y)

                cubicTo(
                    controlPoint1.x, controlPoint1.y,
                    controlPoint2.x, controlPoint2.y,
                    p2.x, p2.y
                )
            }
        }

        // 3. Optional: Create a closed path for the gradient fill under the curve
        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(coordinates.last().x, size.height)
            lineTo(coordinates.first().x, size.height)
            close()
        }

        val brush = Brush.verticalGradient(
            colors = listOf(
                primaryColor,
                backgroundColor
            )
        )

        drawPath(
            path = fillPath,
            style = Fill,
            brush = brush
        )

        drawPath(
            path = fillPath,
            style = Stroke(6 * density, cap = StrokeCap.Round, join = StrokeJoin.Round),
            brush = brush
        )

        // 4. Draw the spline line
        drawPath(
            path = strokePath,
            color = primaryColor,
            style = Stroke(6 * density, cap = StrokeCap.Round)
        )
    }
}