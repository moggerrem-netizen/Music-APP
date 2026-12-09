package com.example.musicapp

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Green, background = Bg, surface = Card)) {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    val vm: MusicViewModel = viewModel()
    var splash by remember { mutableStateOf(true) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        delay(1800)
        splash = false
    }
    Crossfade(targetState = splash, animationSpec = tween(500), label = "splash") { s ->
        if (s) SplashScreen() else MainShell(vm)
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
fun MainShell(vm: MusicViewModel) {
    LaunchedEffect(vm.status) {
        if (vm.status.isNotEmpty()) {
            delay(4000)
            vm.status = ""
        }
    }
    Box(Modifier.fillMaxSize().background(Bg)) {
        when (vm.tab) {
            0 -> HomeScreen(vm)
            1 -> LibraryScreen(vm)
            2 -> DownloadsScreen(vm)
            else -> SettingsScreen(vm)
        }
        Column(Modifier.align(Alignment.BottomCenter)) {
            if (vm.status.isNotEmpty()) {
                Text(
                    vm.status, color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A3A3A))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            MiniPlayer(vm)
            GlassNav(vm.tab) { vm.tab = it }
        }
        AnimatedVisibility(
            visible = vm.showPlayer && vm.current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) { PlayerScreen(vm) }
        PlaylistPickerDialog(vm)
    }
}

@Composable
fun MiniPlayer(vm: MusicViewModel) {
    val s = vm.current ?: return
    Column(
        Modifier.padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF2A2A2A).copy(alpha = 0.96f))
            .clickable { vm.showPlayer = true }
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(s.thumb, 44.dp, 6.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
            }
            IconButton(onClick = { vm.toggleLike(s) }) {
                Icon(
                    if (vm.isLiked(s)) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    null, tint = if (vm.isLiked(s)) Green else Muted
                )
            }
            IconButton(onClick = { vm.togglePlay() }) {
                Icon(
                    if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    null, tint = Color.White, modifier = Modifier.size(30.dp)
                )
            }
        }
        LinearProgressIndicator(
            progress = { (vm.position.toFloat() / vm.duration.coerceAtLeast(1L)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = Color.White,
            trackColor = Color.Transparent
        )
    }
}

@Composable
fun GlassNav(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Icons.Rounded.Home to "Home",
        Icons.Rounded.LibraryMusic to "Playlist",
        Icons.Rounded.Download to "Downloaded",
        Icons.Rounded.Settings to "Settings"
    )
    val shape = RoundedCornerShape(32.dp)
    Row(
        Modifier.navigationBarsPadding()
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.1f))),
                shape
            )
            .padding(vertical = 10.dp)
    ) {
        items.forEachIndexed { i, (icon, label) ->
            val c = if (i == selected) Green else Color.White.copy(alpha = 0.8f)
            Column(
                Modifier.weight(1f).clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, null, tint = c, modifier = Modifier.size(24.dp))
                Text(label, fontSize = 11.sp, color = c)
            }
        }
    }
}
