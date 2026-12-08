package com.example.musicapp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.net.URLEncoder

const val UA = "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
val http: OkHttpClient = OkHttpClient()

data class Song(
    val url: String,
    val title: String,
    val artist: String,
    val thumb: String,
    val duration: Long = 0,
    val localPath: String? = null
)

data class Playlist(val id: String, val name: String, val songs: List<Song>)
data class LyricLine(val timeMs: Long, val text: String)
class LyricsResult(val lines: List<LyricLine>, val synced: Boolean)

fun Song.toJson(): JSONObject = JSONObject()
    .put("url", url).put("title", title).put("artist", artist)
    .put("thumb", thumb).put("duration", duration).put("local", localPath ?: "")

fun JSONObject.toSong(): Song = Song(
    getString("url"), getString("title"), getString("artist"), getString("thumb"),
    optLong("duration"), optString("local").ifEmpty { null }
)

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("music_store", Context.MODE_PRIVATE)

    private fun readSongs(key: String): List<Song> = try {
        val a = JSONArray(p.getString(key, "[]"))
        (0 until a.length()).map { a.getJSONObject(it).toSong() }
    } catch (e: Exception) {
        emptyList()
    }

    private fun writeSongs(key: String, l: List<Song>) {
        p.edit().putString(key, JSONArray(l.map { it.toJson() }).toString()).apply()
    }

    var downloads: List<Song>
        get() = readSongs("downloads")
        set(v) = writeSongs("downloads", v)

    var liked: List<Song>
        get() = readSongs("liked")
        set(v) = writeSongs("liked", v)

    var recent: List<Song>
        get() = readSongs("recent")
        set(v) = writeSongs("recent", v)

    var playlists: List<Playlist>
        get() = try {
            val a = JSONArray(p.getString("playlists", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val s = o.getJSONArray("songs")
                Playlist(
                    o.getString("id"), o.getString("name"),
                    (0 until s.length()).map { s.getJSONObject(it).toSong() }
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
        set(v) {
            val arr = JSONArray(v.map { pl ->
                JSONObject().put("id", pl.id).put("name", pl.name)
                    .put("songs", JSONArray(pl.songs.map { it.toJson() }))
            })
            p.edit().putString("playlists", arr.toString()).apply()
        }

    var lang: String
        get() = p.getString("lang", "off") ?: "off"
        set(v) { p.edit().putString("lang", v).apply() }
}

fun resolveAudioUrl(videoUrl: String): String {
    val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
    val streams = info.audioStreams
    val best = streams.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
        ?: streams.maxByOrNull { it.averageBitrate }
    return best!!.content
}

// ---------- Lyrics ----------

private val noiseRx = Regex(
    """\(.*?\)|\[.*?\]|【.*?】|\b(official|music video|lyric video|lyrics|audio|visualizer|hd|4k)\b""",
    RegexOption.IGNORE_CASE
)
private val featRx = Regex("""\b(ft|feat)\.?\s.*$""", RegexOption.IGNORE_CASE)
private val lrcRx = Regex("""\[(\d+):(\d+(?:\.\d+)?)\]""")

fun guessTrack(title: String, uploader: String): Pair<String, String> {
    val cleaned = title.replace(noiseRx, " ").replace(featRx, " ")
        .replace(Regex("\\s+"), " ").trim()
    val artist = uploader.replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
        .replace("VEVO", "", true).trim()
    val idx = cleaned.indexOf(" - ")
    return if (idx > 0) {
        cleaned.substring(idx + 3).trim(' ', '-', '|') to cleaned.substring(0, idx).trim()
    } else {
        cleaned.trim(' ', '-', '|') to artist
    }
}

private fun getJson(url: String): String? {
    val req = Request.Builder().url(url).header("User-Agent", "MusicApp/1.0 (personal use)").build()
    http.newCall(req).execute().use { r ->
        return if (r.isSuccessful) r.body?.string() else null
    }
}

fun parseLrc(text: String): List<LyricLine> {
    val out = ArrayList<LyricLine>()
    for (line in text.lines()) {
        val stamps = lrcRx.findAll(line).toList()
        if (stamps.isEmpty()) continue
        val content = line.substring(stamps.last().range.last + 1).trim()
        for (m in stamps) {
            val ms = ((m.groupValues[1].toLong() * 60 + m.groupValues[2].toDouble()) * 1000).toLong()
            out.add(LyricLine(ms, content))
        }
    }
    return out.sortedBy { it.timeMs }
}

suspend fun fetchLyrics(title: String, uploader: String): LyricsResult? = withContext(Dispatchers.IO) {
    val (t, a) = guessTrack(title, uploader)
    fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    val urls = listOf(
        "https://lrclib.net/api/search?track_name=${enc(t)}&artist_name=${enc(a)}",
        "https://lrclib.net/api/search?q=${enc("$t $a")}",
        "https://lrclib.net/api/search?q=${enc(t)}"
    )
    for (u in urls) {
        try {
            val body = getJson(u) ?: continue
            val arr = JSONArray(body)
            var plain: String? = null
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val synced = o.optString("syncedLyrics", "")
                if (synced.isNotBlank() && synced != "null") {
                    return@withContext LyricsResult(parseLrc(synced), true)
                }
                if (plain == null) {
                    val pl = o.optString("plainLyrics", "")
                    if (pl.isNotBlank() && pl != "null") plain = pl
                }
            }
            val pText = plain
            if (pText != null) {
                return@withContext LyricsResult(pText.lines().map { LyricLine(-1, it) }, false)
            }
        } catch (e: Exception) {
        }
    }
    null
}

// ---------- Translation (unofficial Google endpoint) ----------

private fun gtx(text: String, tl: String): String? {
    val body = FormBody.Builder().add("q", text).build()
    val req = Request.Builder()
        .url("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$tl&dt=t")
        .header("User-Agent", UA).post(body).build()
    http.newCall(req).execute().use { r ->
        if (!r.isSuccessful) return null
        val segs = JSONArray(r.body?.string() ?: return null).getJSONArray(0)
        val sb = StringBuilder()
        for (i in 0 until segs.length()) sb.append(segs.getJSONArray(i).optString(0, ""))
        return sb.toString()
    }
}

suspend fun translateLines(lines: List<String>, tl: String): List<String>? = withContext(Dispatchers.IO) {
    try {
        val whole = gtx(lines.joinToString("\n"), tl)
        if (whole != null) {
            val parts = whole.split("\n")
            val fixed = if (parts.size == lines.size + 1 && parts.last().isBlank()) parts.dropLast(1) else parts
            if (fixed.size == lines.size) return@withContext fixed
        }
        val head = lines.take(80).map { if (it.isBlank()) "" else (gtx(it, tl) ?: "") }
        head + List(maxOf(0, lines.size - 80)) { "" }
    } catch (e: Exception) {
        null
    }
}

// ---------- Download ----------

suspend fun downloadAudio(ctx: Context, song: Song, onProgress: (Float) -> Unit): String =
    withContext(Dispatchers.IO) {
        val url = resolveAudioUrl(song.url)
        val dir = File(ctx.filesDir, "music").apply { mkdirs() }
        val file = File(dir, "${Math.abs(song.url.hashCode())}.m4a")
        val chunk = 2L * 1024 * 1024
        var start = 0L
        var total = -1L
        try {
            file.outputStream().use { out ->
                while (total < 0 || start < total) {
                    val req = Request.Builder().url(url).header("User-Agent", UA)
                        .header("Range", "bytes=$start-${start + chunk - 1}").build()
                    http.newCall(req).execute().use { r ->
                        if (r.code != 200 && r.code != 206) throw IllegalStateException("HTTP ${r.code}")
                        val body = r.body ?: throw IllegalStateException("Empty response")
                        val cr = r.header("Content-Range")
                        total = if (r.code == 206 && cr != null) {
                            cr.substringAfter('/').toLongOrNull() ?: -1L
                        } else {
                            start + body.contentLength()
                        }
                        var got = 0L
                        body.byteStream().use { input ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                got += n
                            }
                        }
                        start += got
                        if (r.code == 200) total = start
                        if (total > 0) onProgress((start.toFloat() / total).coerceIn(0f, 1f))
                        if (got == 0L) throw IllegalStateException("No data received")
                    }
                }
            }
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        file.absolutePath
    }
