package com.example.musicapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Calendar

val Green = Color(0xFF1DB954)
val Bg = Color(0xFF121212)
val Card = Color(0xFF282828)
val Muted = Color(0xFFB3B3B3)

val Langs = listOf(
    "off" to "Off", "my" to "မြန်မာ", "en" to "English", "zh-CN" to "中文",
    "ja" to "日本語", "ko" to "한국어", "th" to "ไทย", "hi" to "हिन्दी"
)

fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (h) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Good night"
    }
}

fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

// ---------- small building blocks ----------

@Composable
fun Thumb(url: String, size: Dp, radius: Dp = 6.dp) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(RoundedCornerShape(radius)).background(Card)
    )
}

@Composable
fun Header(text: String) {
    Text(
        text, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.statusBarsPadding().padding(start = 16.dp, top = 20.dp, bottom = 12.dp)
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 8.dp)
    )
}

@Composable
fun SongMenu(song: Song, vm: MusicViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, null, tint = Muted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(if (vm.isLiked(song)) "Remove from Liked Songs" else "Add to Liked Songs") },
                onClick = { vm.toggleLike(song); open = false }
            )
            DropdownMenuItem(
                text = { Text("Add to playlist") },
                onClick = { vm.playlistTarget = song; open = false }
            )
            if (vm.isDownloaded(song)) {
                DropdownMenuItem(
                    text = { Text("Remove download") },
                    onClick = { vm.removeDownload(song); open = false }
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Download") },
                    onClick = { vm.download(song); open = false }
                )
            }
        }
    }
}

@Composable
fun SongRow(song: Song, vm: MusicViewModel, list: List<Song>) {
    val isCurrent = vm.current?.url == song.url
    Row(
        Modifier.fillMaxWidth().clickable { vm.play(song, list) }
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumb(song.thumb, 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title, color = if (isCurrent) Green else Color.White,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(song.artist, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val p = vm.progress[song.url]
        if (p != null) {
            CircularProgressIndicator(
                progress = { p }, color = Green, strokeWidth = 2.dp, modifier = Modifier.size(20.dp)
            )
        } else if (vm.isDownloaded(song)) {
            Icon(Icons.Rounded.DownloadDone, null, tint = Green, modifier = Modifier.size(20.dp))
        }
        SongMenu(song, vm)
    }
}

@Composable
fun SongCardRow(title: String, songs: List<Song>, vm: MusicViewModel) {
    SectionTitle(title)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(songs) { s ->
            Column(Modifier.width(140.dp).clickable { vm.play(s, songs) }) {
                Thumb(s.thumb, 140.dp, 10.dp)
                Text(
                    s.title, color = Color.White, fontSize = 13.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
                )
                Text(s.artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun LangChips(vm: MusicViewModel) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
        items(Langs) { (code, label) ->
            FilterChip(
                selected = vm.lang == code,
                onClick = { vm.setLang(code) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Green, selectedLabelColor = Color.Black
                )
            )
        }
    }
}

// ---------- Home ----------

@Composable
fun SearchBox(vm: MusicViewModel) {
    val kb = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = vm.query,
        onValueChange = { vm.query = it; if (it.isEmpty()) vm.results = emptyList() },
        placeholder = { Text("What do you want to listen to?", color = Muted) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muted) },
        trailingIcon = {
            if (vm.query.isNotEmpty()) {
                IconButton(onClick = { vm.query = ""; vm.results = emptyList() }) {
                    Icon(Icons.Rounded.Close, null, tint = Muted)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { kb?.hide(); vm.search() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedContainerColor = Card, unfocusedContainerColor = Card,
            focusedBorderColor = Green, unfocusedBorderColor = Card
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    )
}

@Composable
fun HomeScreen(vm: MusicViewModel) {
    LazyColumn(contentPadding = PaddingValues(bottom = 230.dp)) {
        item { Header(greeting()) }
        item { SearchBox(vm) }
        if (vm.searching) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Green)
                }
            }
        }
        if (vm.results.isNotEmpty()) {
            item { SectionTitle("Results") }
            items(vm.results) { SongRow(it, vm, vm.results) }
        } else {
            if (vm.recents.isNotEmpty()) item { SongCardRow("Recently played", vm.recents, vm) }
            vm.sections.forEach { (t, l) ->
                if (l.isNotEmpty()) item { SongCardRow(t, l, vm) }
            }
        }
    }
}

// ---------- Library ----------

@Composable
fun LibraryCard(title: String, subtitle: String, liked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))
                .background(if (liked) Brush.linearGradient(listOf(Color(0xFF4B2FD6), Color(0xFF9B8CFF))) else Brush.linearGradient(listOf(Card, Card))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (liked) Icons.Rounded.Favorite else Icons.Rounded.LibraryMusic,
                null, tint = Color.White
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun LibraryScreen(vm: MusicViewModel) {
    BackHandler(enabled = vm.openList != null) { vm.openList = null }
    var newDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val open = vm.openList

    if (open == null) {
        LazyColumn(contentPadding = PaddingValues(bottom = 230.dp)) {
            item { Header("Your Playlist") }
            item { LibraryCard("Liked Songs", "${vm.liked.size} songs", true) { vm.openList = "liked" } }
            items(vm.playlists) { pl ->
                LibraryCard(pl.name, "${pl.songs.size} songs", false) { vm.openList = pl.id }
            }
            item {
                TextButton(onClick = { newDialog = true }, modifier = Modifier.padding(8.dp)) {
                    Icon(Icons.Rounded.Add, null, tint = Green)
                    Spacer(Modifier.width(8.dp))
                    Text("New playlist", color = Green)
                }
            }
        }
    } else {
        val pl = vm.playlists.find { it.id == open }
        val songs = if (open == "liked") vm.liked else pl?.songs ?: emptyList()
        val title = if (open == "liked") "Liked Songs" else pl?.name ?: ""
        LazyColumn(contentPadding = PaddingValues(bottom = 230.dp)) {
            item {
                Row(Modifier.statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.openList = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White)
                    }
                    Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { if (songs.isNotEmpty()) vm.play(songs[0], songs) },
                        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Text("Play")
                    }
                    if (open != "liked") {
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { vm.deletePlaylist(open) }) {
                            Icon(Icons.Rounded.Delete, null, tint = Muted)
                            Spacer(Modifier.width(4.dp))
                            Text("Delete playlist", color = Muted)
                        }
                    }
                }
            }
            if (songs.isEmpty()) {
                item { Text("Nothing here yet. Use ⋮ on any song to add it.", color = Muted, modifier = Modifier.padding(16.dp)) }
            }
            items(songs) { SongRow(it, vm, songs) }
        }
    }

    if (newDialog) {
        AlertDialog(
            onDismissRequest = { newDialog = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { vm.createPlaylist(name); name = ""; newDialog = false }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { newDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun PlaylistPickerDialog(vm: MusicViewModel) {
    var name by remember { mutableStateOf("") }
    val target = vm.playlistTarget ?: return
    AlertDialog(
        onDismissRequest = { vm.playlistTarget = null },
        title = { Text("Add to playlist") },
        text = {
            Column {
                vm.playlists.forEach { pl ->
                    Text(
                        "${pl.name} (${pl.songs.size})",
                        Modifier.fillMaxWidth()
                            .clickable { vm.addToPlaylist(pl.id, target); vm.playlistTarget = null }
                            .padding(vertical = 12.dp)
                    )
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("New playlist") }, singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    vm.createPlaylist(name, target)
                    name = ""
                    vm.playlistTarget = null
                }
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = { vm.playlistTarget = null }) { Text("Cancel") } }
    )
}

// ---------- Downloads / Settings ----------

@Composable
fun DownloadsScreen(vm: MusicViewModel) {
    val songs = vm.downloads
    LazyColumn(contentPadding = PaddingValues(bottom = 230.dp)) {
        item { Header("Downloaded") }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${songs.size} songs · available offline", color = Muted, modifier = Modifier.weight(1f))
                if (songs.isNotEmpty()) {
                    Button(
                        onClick = { vm.play(songs[0], songs) },
                        colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Text("Play all")
                    }
                }
            }
        }
        if (songs.isEmpty()) {
            item {
                Text(
                    "No downloads yet. Tap ⋮ on a song and choose Download.",
                    color = Muted, modifier = Modifier.padding(16.dp)
                )
            }
        }
        items(songs) { SongRow(it, vm, songs) }
    }
}

@Composable
fun SettingsScreen(vm: MusicViewModel) {
    LazyColumn(contentPadding = PaddingValues(bottom = 230.dp)) {
        item { Header("Settings") }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Lyrics translation", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Text("Show a translation under each lyric line", color = Muted, fontSize = 13.sp)
                LangChips(vm)
            }
        }
        item {
            Column(Modifier.padding(16.dp)) {
                Spacer(Modifier.size(12.dp))
                Text("Library", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Text("Downloaded songs: ${vm.downloads.size}", color = Muted)
                Text("Playlists: ${vm.playlists.size}  ·  Liked: ${vm.liked.size}", color = Muted)
                Spacer(Modifier.size(20.dp))
                Text("Background playback tip", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Text(
                    "On Xiaomi/HyperOS set Settings → Apps → Music APP → Battery saver → No restrictions, " +
                        "so music keeps playing when the screen is off.",
                    color = Muted, fontSize = 13.sp
                )
                Spacer(Modifier.size(20.dp))
                Text("Music APP v1.0", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

// ---------- Full-screen player ----------

@Composable
fun SeekBar(vm: MusicViewModel) {
    var dragging by remember { mutableStateOf(false) }
    var dragVal by remember { mutableFloatStateOf(0f) }
    val dur = vm.duration.coerceAtLeast(1L).toFloat()
    val value = if (dragging) dragVal else vm.position.toFloat().coerceIn(0f, dur)
    Slider(
        value = value,
        onValueChange = { dragging = true; dragVal = it },
        onValueChangeFinished = { vm.seek(dragVal.toLong()); dragging = false },
        valueRange = 0f..dur,
        colors = SliderDefaults.colors(
            thumbColor = Color.White, activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
        )
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(fmt(value.toLong()), color = Muted, fontSize = 12.sp)
        Text(fmt(vm.duration), color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun LyricsList(vm: MusicViewModel, l: LyricsResult) {
    val state = rememberLazyListState()
    val active = if (l.synced) l.lines.indexOfLast { it.timeMs <= vm.position + 200 } else -1
    LaunchedEffect(active) {
        if (l.synced && active >= 0) state.animateScrollToItem(maxOf(0, active - 2))
    }
    LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 24.dp)) {
        itemsIndexed(l.lines) { i, line ->
            val isActive = i == active || !l.synced
            val c by animateColorAsState(
                if (isActive) Color.White else Color.White.copy(alpha = 0.4f), label = "lyric"
            )
            Column(
                Modifier.fillMaxWidth()
                    .clickable(enabled = l.synced) { vm.seek(line.timeMs) }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    if (line.text.isBlank()) "♪" else line.text,
                    color = c, fontSize = if (i == active) 24.sp else 20.sp,
                    fontWeight = FontWeight.Bold, lineHeight = 30.sp
                )
                val tr = vm.translated?.getOrNull(i)
                if (!tr.isNullOrBlank()) {
                    Text(
                        tr, color = if (isActive) Green else Green.copy(alpha = 0.5f),
                        fontSize = 16.sp, modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LyricsPane(vm: MusicViewModel) {
    Column(Modifier.fillMaxSize()) {
        LangChips(vm)
        if (vm.translating) {
            Text("Translating…", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        }
        val l = vm.lyrics
        when {
            vm.lyricsState == "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Green)
            }
            l == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No lyrics found for this song", color = Muted)
            }
            else -> LyricsList(vm, l)
        }
    }
}

@Composable
fun PlayerScreen(vm: MusicViewModel) {
    val song = vm.current ?: return
    var mode by remember { mutableIntStateOf(0) }
    BackHandler { vm.showPlayer = false }

    Box(Modifier.fillMaxSize().background(Bg)) {
        AsyncImage(
            model = song.thumb, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(80.dp).alpha(0.35f)
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Bg))))
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.showPlayer = false }) {
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Text(
                    "Now Playing", color = Color.White, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(48.dp))
            }
            Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Song", "Lyrics").forEachIndexed { i, t ->
                    FilterChip(
                        selected = mode == i, onClick = { mode = i }, label = { Text(t) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White, selectedLabelColor = Color.Black
                        )
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                if (mode == 0) {
                    AsyncImage(
                        model = song.thumb, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Card)
                    )
                } else {
                    LyricsPane(vm)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(song.artist, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.toggleLike(song) }) {
                    Icon(
                        if (vm.isLiked(song)) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        null, tint = if (vm.isLiked(song)) Green else Color.White
                    )
                }
                SongMenu(song, vm)
            }
            SeekBar(vm)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.prev() }) {
                    Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Color.White).clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    if (vm.buffering) {
                        CircularProgressIndicator(color = Color.Black, strokeWidth = 3.dp, modifier = Modifier.size(32.dp))
                    } else {
                        Icon(
                            if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            null, tint = Color.Black, modifier = Modifier.size(40.dp)
                        )
                    }
                }
                IconButton(onClick = { vm.next() }) {
                    Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
            }
        }
    }
}
