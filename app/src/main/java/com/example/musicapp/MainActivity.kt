package com.example.musicapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

private val Green = Color(0xFF1DB954)
private val Bg = Color(0xFF121212)
private val Card = Color(0xFF282828)
private val Muted = Color(0xFFB3B3B3)

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        player = ExoPlayer.Builder(this).build()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Green)) {
                AppRoot(player)
            }
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

fun searchSongs(q: String): List<StreamInfoItem> {
    val service = ServiceList.YouTube
    val handler = service.searchQHFactory.fromQuery(q, emptyList(), "")
    return SearchInfo.getInfo(service, handler)
        .relatedItems
        .filterIsInstance<StreamInfoItem>()
}

fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (h) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Good night"
    }
}

@Composable
fun AppRoot(player: ExoPlayer) {
    var splash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1800)
        splash = false
    }
    Crossfade(targetState = splash, animationSpec = tween(500), label = "splash") { s ->
        if (s) SplashScreen() else MainScreen(player)
    }
}

@Composable
fun SplashScreen() {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val s by animateFloatAsState(if (go) 1f else 0.6f, tween(700), label = "logo")
    Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(s)) {
            Box(
                Modifier.size(110.dp).clip(RoundedCornerShape(28.dp)).background(Green),
                contentAlignment = Alignment.Center
            ) { Text("♪", fontSize = 64.sp, color = Color.Black) }
            Spacer(Modifier.height(16.dp))
            Text("Music APP", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MainScreen(player: ExoPlayer) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<StreamInfoItem>>(emptyList()) }
    var recommended by remember { mutableStateOf<List<StreamInfoItem>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var nowPlaying by remember { mutableStateOf<StreamInfoItem?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            recommended = withContext(Dispatchers.IO) { searchSongs("top music hits").take(12) }
        } catch (e: Exception) {
            status = "Error: ${e.message}"
        }
    }

    fun search() {
        if (query.isBlank()) return
        status = "Searching..."
        scope.launch {
            try {
                results = withContext(Dispatchers.IO) { searchSongs(query) }
                status = if (results.isEmpty()) "No results" else ""
            } catch (e: Exception) {
                status = "Error: ${e.message}"
            }
        }
    }

    fun play(item: StreamInfoItem) {
        status = "Loading..."
        scope.launch {
            try {
                val url = withContext(Dispatchers.IO) {
                    StreamInfo.getInfo(ServiceList.YouTube, item.url)
                        .audioStreams
                        .maxByOrNull { it.averageBitrate }!!
                        .content
                }
                player.setMediaItem(MediaItem.fromUri(url))
                player.prepare()
                player.play()
                nowPlaying = item
                isPlaying = true
                status = ""
            } catch (e: Exception) {
                status = "Error: ${e.message}"
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Bg)) {
        if (tab == 0) {
            LazyColumn(contentPadding = PaddingValues(bottom = 190.dp)) {
                item {
                    Text(
                        greeting(),
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
                    )
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Songs, artists, or albums", color = Muted) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Card,
                                unfocusedContainerColor = Card,
                                focusedBorderColor = Green,
                                unfocusedBorderColor = Card
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { search() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Green,
                                contentColor = Color.Black
                            )
                        ) { Text("Search") }
                    }
                }
                if (status.isNotEmpty()) {
                    item { Text(status, color = Muted, modifier = Modifier.padding(16.dp)) }
                }
                if (recommended.isNotEmpty()) {
                    item {
                        Text(
                            "Recommended for you",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)
                        )
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recommended) { song ->
                                Column(Modifier.width(140.dp).clickable { play(song) }) {
                                    AsyncImage(
                                        model = song.thumbnails.firstOrNull()?.url,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(140.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Card)
                                    )
                                    Text(
                                        song.name, color = Color.White, fontSize = 13.sp,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                    Text(
                                        song.uploaderName ?: "", color = Muted, fontSize = 12.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                if (results.isNotEmpty()) {
                    item {
                        Text(
                            "Results",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp)
                        )
                    }
                    items(results) { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { play(item) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = item.thumbnails.firstOrNull()?.url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Card)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    item.name, color = Color.White,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    item.uploaderName ?: "", color = Muted, fontSize = 13.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val title = listOf("Home", "Your Playlist", "Downloaded", "Settings")[tab]
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("$title\nComing soon", color = Muted, fontSize = 18.sp)
            }
        }

        Column(Modifier.align(Alignment.BottomCenter)) {
            nowPlaying?.let { song ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Card.copy(alpha = 0.95f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = song.thumbnails.firstOrNull()?.url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.uploaderName ?: "", color = Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (isPlaying) player.pause() else player.play()
                            isPlaying = !isPlaying
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Green,
                            contentColor = Color.Black
                        )
                    ) { Text(if (isPlaying) "Pause" else "Play") }
                }
            }
            GlassNav(tab) { tab = it }
        }
    }
}

@Composable
fun GlassNav(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf("🏠" to "Home", "🎶" to "Playlist", "⬇️" to "Downloaded", "⚙️" to "Settings")
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier
            .navigationBarsPadding()
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.1f))
                ),
                shape
            )
            .padding(vertical = 10.dp)
    ) {
        items.forEachIndexed { i, (icon, label) ->
            Column(
                Modifier.weight(1f).clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(icon, fontSize = 20.sp)
                Text(
                    label,
                    fontSize = 11.sp,
                    color = if (i == selected) Green else Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}
