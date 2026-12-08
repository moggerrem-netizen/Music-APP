package com.example.musicapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent {
            MaterialTheme { SearchScreen(player) }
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
    var status by remember { mutableStateOf("ရှာပါ") }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("သီချင်းရှာရန်") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                status = "ရှာနေသည်..."
                scope.launch {
                    try {
                        results = withContext(Dispatchers.IO) {
                            val service = ServiceList.YouTube
                            val handler = service.searchQHFactory.fromQuery(
                                query, emptyList(), ""
                            )
                            SearchInfo.getInfo(service, handler)
                                .relatedItems
                                .filterIsInstance<StreamInfoItem>()
                        }
                        status = "ရလဒ် ${results.size} ခု"
                    } catch (e: Exception) {
                        status = "Error: ${e.message}"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ရှာမည်") }

        Text(status, Modifier.padding(vertical = 8.dp))

        LazyColumn {
            items(results) { item ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            status = "ဖွင့်နေသည်: ${item.name}"
                            scope.launch {
                                try {
                                    val url = withContext(Dispatchers.IO) {
                                        val info = StreamInfo.getInfo(ServiceList.YouTube, item.url)
                                        info.audioStreams
                                            .maxByOrNull { it.averageBitrate }!!
                                            .content
                                    }
                                    player.setMediaItem(MediaItem.fromUri(url))
                                    player.prepare()
                                    player.play()
                                    status = "ဖွင့်နေသည်: ${item.name}"
                                } catch (e: Exception) {
                                    status = "Error: ${e.message}"
                                }
                            }
                        }
                        .padding(vertical = 8.dp)
                ) {
                    Text(item.name, style = MaterialTheme.typography.bodyLarge)
                    Text(item.uploaderName ?: "", style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }
    }
}
