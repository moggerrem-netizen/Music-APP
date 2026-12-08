package com.example.musicapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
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
        player = ExoPlayer.Builder(this).build()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Green)) {
                SearchScreen(player)
            }
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
fun SearchScreen(player: ExoPlayer) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<StreamInfoItem>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var nowPlaying by remember { mutableStateOf<StreamInfoItem?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun search() {
        if (query.isBlank()) return
        status = "Searching..."
        scope.launch {
            try {
                results = withContext(Dispatchers.IO) {
                    val service = ServiceList.YouTube
                    val handler = service.searchQHFactory.fromQuery(query, emptyList(), "")
                    SearchInfo.getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<StreamInfoItem>()
                }
                status = if (results.isEmpty()) "No results" else ""
            } catch (e: Exception) {
                status = "Error: ${e.message}"
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
    ) {
        Text(
            "Search",
            color = Color.White,
            fontSize = 28.sp,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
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
                colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.Black)
            ) { Text("Search") }
        }

        if (status.isNotEmpty()) {
            Text(status, color = Muted, modifier = Modifier.padding(16.dp))
        }

        LazyColumn(Modifier.weight(1f)) {
            items(results) { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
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
                            item.name,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            item.uploaderName ?: "",
                            color = Muted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        nowPlaying?.let { song ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Card)
                    .navigationBarsPadding()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = song.thumbnails.firstOrNull()?.url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(4.dp))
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
                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.Black)
                ) { Text(if (isPlaying) "Pause" else "Play") }
            }
        }
    }
}
