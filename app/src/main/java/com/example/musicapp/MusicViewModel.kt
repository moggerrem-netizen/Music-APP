package com.example.musicapp

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context = app.applicationContext
    private val store = Store(ctx)
    private var controller: MediaController? = null

    // navigation
    var tab by mutableIntStateOf(0)
    var showPlayer by mutableStateOf(false)
    var openList by mutableStateOf<String?>(null)
    var playlistTarget by mutableStateOf<Song?>(null)

    // search / home
    var query by mutableStateOf("")
    var results by mutableStateOf<List<Song>>(emptyList())
    var sections by mutableStateOf<List<Pair<String, List<Song>>>>(emptyList())
    var recents by mutableStateOf(store.recent)
    var status by mutableStateOf("")
    var searching by mutableStateOf(false)

    // playback
    var current by mutableStateOf<Song?>(null)
    var isPlaying by mutableStateOf(false)
    var buffering by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    private var queue: List<Song> = emptyList()
    private var qIndex = 0

    // lyrics
    var lyrics by mutableStateOf<LyricsResult?>(null)
    var lyricsState by mutableStateOf("")
    var lang by mutableStateOf(store.lang)
    var translated by mutableStateOf<List<String>?>(null)
    var translating by mutableStateOf(false)
    private var lyricsJob: Job? = null
    private var trJob: Job? = null

    // library
    var downloads by mutableStateOf(store.downloads)
    var liked by mutableStateOf(store.liked)
    var playlists by mutableStateOf(store.playlists)
    val progress = mutableStateMapOf<String, Float>()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@MusicViewModel.isPlaying = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            buffering = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_ENDED && queue.size > 1) next()
        }
    }

    init {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                isPlaying = c.isPlaying
                if (current == null) {
                    c.currentMediaItem?.let { mi ->
                        if (mi.mediaId.isNotEmpty()) {
                            val s = Song(
                                mi.mediaId,
                                mi.mediaMetadata.title?.toString() ?: "",
                                mi.mediaMetadata.artist?.toString() ?: "",
                                mi.mediaMetadata.artworkUri?.toString() ?: ""
                            )
                            current = s
                            loadLyrics(s)
                        }
                    }
                }
            } catch (e: Exception) {
                status = "Player error: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(ctx))

        viewModelScope.launch {
            while (true) {
                delay(300)
                controller?.let { c ->
                    position = c.currentPosition
                    duration = c.duration.coerceAtLeast(0L)
                }
            }
        }
        loadSections()
    }

    // ---------- search ----------

    private fun toSong(i: StreamInfoItem) = Song(
        i.url, i.name, i.uploaderName ?: "", i.thumbnails.firstOrNull()?.url ?: "", i.duration
    )

    private fun fetch(q: String): List<Song> {
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(q, emptyList(), "")
        return SearchInfo.getInfo(service, handler).relatedItems
            .filterIsInstance<StreamInfoItem>().map { toSong(it) }
    }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        searching = true
        status = ""
        viewModelScope.launch {
            try {
                results = withContext(Dispatchers.IO) { fetch(q) }
                if (results.isEmpty()) status = "No results"
            } catch (e: Exception) {
                status = "Couldn't search: ${e.message}"
            }
            searching = false
        }
    }

    private fun loadSections() {
        viewModelScope.launch {
            val qs = listOf(
                "Top Hits" to "top hits 2026 songs",
                "Chill Vibes" to "chill music playlist",
                "Myanmar Music" to "myanmar new songs 2026"
            )
            for ((title, q) in qs) {
                try {
                    val l = withContext(Dispatchers.IO) {
                        fetch(q).filter { it.duration in 60L..600L }.take(15)
                    }
                    sections = sections + (title to l)
                } catch (e: Exception) {
                    status = "Couldn't load recommendations"
                }
            }
        }
    }

    // ---------- playback ----------

    fun play(song: Song, list: List<Song> = listOf(song)) {
        queue = list
        qIndex = list.indexOfFirst { it.url == song.url }.coerceAtLeast(0)
        start(song)
    }

    private fun start(song: Song) {
        val c = controller
        if (c == null) {
            status = "Player is starting, try again"
            return
        }
        current = song
        lyrics = null
        translated = null
        lyricsState = "loading"
        position = 0
        duration = maxOf(0L, song.duration) * 1000
        addRecent(song)
        loadLyrics(song)
        viewModelScope.launch {
            try {
                val local = (downloads.find { it.url == song.url }?.localPath ?: song.localPath)
                    ?.takeIf { File(it).exists() }
                val uri = local?.let { Uri.fromFile(File(it)).toString() }
                    ?: withContext(Dispatchers.IO) { resolveAudioUrl(song.url) }
                val meta = MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setArtworkUri(if (song.thumb.isNotEmpty()) Uri.parse(song.thumb) else null)
                    .build()
                val item = MediaItem.Builder()
                    .setMediaId(song.url)
                    .setUri(uri)
                    .setMediaMetadata(meta)
                    .build()
                c.setMediaItem(item)
                c.prepare()
                c.play()
            } catch (e: Exception) {
                status = "Couldn't play: ${e.message}"
            }
        }
    }

    fun next() {
        if (queue.isEmpty()) return
        qIndex = (qIndex + 1) % queue.size
        start(queue[qIndex])
    }

    fun prev() {
        val c = controller ?: return
        if (c.currentPosition > 4000 || queue.isEmpty()) {
            c.seekTo(0)
            return
        }
        qIndex = (qIndex - 1 + queue.size) % queue.size
        start(queue[qIndex])
    }

    fun togglePlay() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun seek(ms: Long) {
        controller?.seekTo(ms)
        position = ms
    }

    private fun addRecent(song: Song) {
        store.recent = (listOf(song) + store.recent.filter { it.url != song.url }).take(20)
        recents = store.recent
    }

    // ---------- lyrics ----------

    private fun loadLyrics(song: Song) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            val r = fetchLyrics(song.title, song.artist)
            lyrics = r
            lyricsState = if (r == null) "none" else ""
            if (r != null) applyTranslation()
        }
    }

    fun setLang(code: String) {
        lang = code
        store.lang = code
        translated = null
        applyTranslation()
    }

    private fun applyTranslation() {
        trJob?.cancel()
        val l = lyrics
        if (l == null || lang == "off") {
            translated = null
            translating = false
            return
        }
        translating = true
        trJob = viewModelScope.launch {
            val r = translateLines(l.lines.map { it.text }, lang)
            if (isActive) {
                translated = r
                translating = false
            }
        }
    }

    // ---------- library ----------

    fun isLiked(s: Song) = liked.any { it.url == s.url }

    fun toggleLike(s: Song) {
        liked = if (isLiked(s)) liked.filter { it.url != s.url } else listOf(s) + liked
        store.liked = liked
    }

    fun createPlaylist(name: String, first: Song? = null) {
        val pl = Playlist(
            System.currentTimeMillis().toString(),
            name.trim().ifEmpty { "My playlist" },
            listOfNotNull(first)
        )
        playlists = playlists + pl
        store.playlists = playlists
    }

    fun addToPlaylist(id: String, s: Song) {
        playlists = playlists.map {
            if (it.id == id && it.songs.none { x -> x.url == s.url }) it.copy(songs = it.songs + s) else it
        }
        store.playlists = playlists
    }

    fun deletePlaylist(id: String) {
        playlists = playlists.filter { it.id != id }
        store.playlists = playlists
        openList = null
    }

    fun isDownloaded(s: Song) = downloads.any { it.url == s.url }

    fun download(s: Song) {
        if (isDownloaded(s) || progress.containsKey(s.url)) return
        progress[s.url] = 0f
        viewModelScope.launch {
            try {
                val path = downloadAudio(ctx, s) { progress[s.url] = it }
                downloads = listOf(s.copy(localPath = path)) + downloads
                store.downloads = downloads
            } catch (e: Exception) {
                status = "Download failed: ${e.message}"
            }
            progress.remove(s.url)
        }
    }

    fun removeDownload(s: Song) {
        downloads.find { it.url == s.url }?.localPath?.let { File(it).delete() }
        downloads = downloads.filter { it.url != s.url }
        store.downloads = downloads
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        super.onCleared()
    }
}
