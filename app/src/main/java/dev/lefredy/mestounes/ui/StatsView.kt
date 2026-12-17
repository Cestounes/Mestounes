package dev.lefredy.mestounes.ui

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lefredy.mestounes.modules.HttpUrlConnectionAuthClient
import dev.lefredy.mestounes.registry.LocalLibrary
import dev.lefredy.mestounes.storage.SettingsPreferences
import dev.lefredy.mestounes.storage.Stockage
import dev.lefredy.mestounes.ui.component.PieChart
import dev.lefredy.mestounes.ui.component.PieSlice
import dev.lefredy.mestounes.ui.icons.Icons
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import kotlin.math.max

@Composable
fun StatsView(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsPreferences(context) }
    val stockage = remember(context) { Stockage(context) }
    val localLibrary = remember(context) { LocalLibrary.require(context) }
    val scope = rememberCoroutineScope()

    var personal by remember { mutableStateOf(false) }

    var track_ranking by remember { mutableStateOf(listOf<PieSlice>()) }
    var genre_ranking by remember { mutableStateOf(listOf<PieSlice>()) }
    var artist_ranking by remember { mutableStateOf(listOf<PieSlice>()) }

    LaunchedEffect(settings, personal) {
        scope.launch {
            val httpClient = HttpUrlConnectionAuthClient()
            val baseUrl = settings.getServerAddress()
            val me = if (personal) "/me" else ""
            val res = httpClient.request(
                "GET", "$baseUrl/api/v1/metrics/dashboard/score/by-track$me",
                bearerToken = stockage.charger("auth_token", "")
            )
            Log.d("StatsView", res.code.toString())
            Log.d("StatsView", res.body)
            val element = Json.parseToJsonElement(res.body)
                .jsonArray.mapNotNull {
                    it.jsonObject["trackId"]!!.jsonPrimitive.content to max(it.jsonObject["score"]!!.jsonPrimitive.int, 0)
                }.sortedByDescending { it.second }
            val _top = element.take(6)
            val others = element.takeLast(element.size - 6).sumOf { it.second }
            val top = mutableStateListOf<PieSlice>()
            var n = 0
            val colors = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Gray)
            for (item in _top) {
                val track = localLibrary.getTrackById(UUID.fromString(item.first))
                top.add(PieSlice(track?.title ?: "unknown", value = item.second.toFloat(), colors[n]))
                n++
            }
            top.add(PieSlice("others", others.toFloat(), colors[n]))
            track_ranking = top.toList()
        }
    }
    LaunchedEffect(settings, personal) {
        scope.launch {
            val httpClient = HttpUrlConnectionAuthClient()
            val baseUrl = settings.getServerAddress()
            val me = if (personal) "/me" else ""
            val res = httpClient.request(
                "GET", "$baseUrl/api/v1/metrics/dashboard/score/by-genre$me",
                bearerToken = stockage.charger("auth_token", "")
            )
            Log.d("StatsView", res.code.toString())
            Log.d("StatsView", res.body)
            val element = Json.parseToJsonElement(res.body)
                .jsonArray.mapNotNull {
                    it.jsonObject["genre"]!!.jsonPrimitive.content to max(it.jsonObject["score"]!!.jsonPrimitive.int, 0)
                }.sortedByDescending { it.second }
            val _top = element.take(6)
            val others = element.takeLast(element.size - 6).sumOf { it.second }
            val top = mutableStateListOf<PieSlice>()
            var n = 0
            val colors = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Gray)
            for (item in _top) {
                top.add(PieSlice(item.first, value = item.second.toFloat(), colors[n]))
                n++
            }
            top.add(PieSlice("others", others.toFloat(), colors[n]))
            genre_ranking = top.toList()
        }
    }
    LaunchedEffect(settings, personal) {
        scope.launch {
            val httpClient = HttpUrlConnectionAuthClient()
            val baseUrl = settings.getServerAddress()
            val me = if (personal) "/me" else ""
            val res = httpClient.request(
                "GET", "$baseUrl/api/v1/metrics/dashboard/score/by-artist$me",
                bearerToken = stockage.charger("auth_token", "")
            )
            Log.d("StatsView", res.code.toString())
            Log.d("StatsView", res.body)
            val element = Json.parseToJsonElement(res.body)
                .jsonArray.mapNotNull {
                    it.jsonObject["artist"]!!.jsonPrimitive.content to max(it.jsonObject["score"]!!.jsonPrimitive.int, 0)
                }.sortedByDescending { it.second }
            val _top = element.take(6)
            val others = element.takeLast(element.size - 6).sumOf { it.second }
            val top = mutableStateListOf<PieSlice>()
            var n = 0
            val colors = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Gray)
            for (item in _top) {
                top.add(PieSlice(item.first, value = item.second.toFloat(), colors[n]))
                n++
            }
            top.add(PieSlice("others", others.toFloat(), colors[n]))
            artist_ranking = top.toList()
        }
    }

    Column() {
        TopAppBar(
            windowInsets = WindowInsets(0),
            title = {
                Text(
                    text = "Stats",
                    fontWeight = FontWeight.SemiBold,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icons.ArrowBack()
                }
            },
        )

        Column(Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().padding(32.dp, 0.dp, 32.dp, 80.dp)) {
            Row() {
                Checkbox(checked = personal, onCheckedChange = {personal = it})
                Text("My stats only")
            }
            HorizontalDivider()
            Text("Top tracks", fontSize = 20.sp)
            PieChart(track_ranking)
            Text("Top artists", fontSize = 20.sp)
            PieChart(artist_ranking)
            Text("Top genres", fontSize = 20.sp)
            PieChart(genre_ranking)
        }
    }
}