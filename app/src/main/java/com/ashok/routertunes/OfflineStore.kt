package com.ashok.routertunes

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One song saved on this phone. Lyrics and artwork live in "<audioPath>.meta/". */
data class OfflineTrack(
    val audioPath: String,
    val fileName: String,
    val album: String,
    val artist: String,
    val router: String,
    val remotePath: String,
    val savedAt: Long
) {
    /** Path used by the player for this track. */
    val playerPath: String get() = "offline:$audioPath"
    val albumKey: String get() = "$artist/$album"
}

data class OfflineMotion(val bytes: ByteArray?, val uri: String, val name: String)

/** A song or album that was moved to the router's recycle-bin folder. */
data class BinItem(
    val id: String,
    val kind: String,                       // "song" or "album"
    val name: String,
    val routerName: String,
    val host: String,
    val originalPath: String,               // original file (song) or folder (album) on the router
    val trashDir: String,                   // folder on the router that holds the moved data
    val moves: List<Pair<String, String>>,  // (original path, path inside trashDir)
    val trackCount: Int,
    val deletedAt: Long
)

const val BIN_RETENTION_MS = 24L * 60L * 60L * 1000L

class OfflineStore(private val context: Context, private val prefs: SharedPreferences) {

    fun offlineDir(): File {
        val base = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC) ?: context.filesDir
        return File(base, "RouterTunes").apply { mkdirs() }
    }

    fun metaDir(audioPath: String): File = File("$audioPath.meta")

    // ---------------------------------------------------------------- offline index

    fun loadTracks(): List<OfflineTrack> {
        val result = mutableListOf<OfflineTrack>()
        val seen = HashSet<String>()
        try {
            val array = JSONArray(prefs.getString("offlineIndex", "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val path = o.optString("audioPath")
                if (path.isBlank() || !File(path).isFile || !seen.add(path)) continue
                result += OfflineTrack(
                    audioPath = path,
                    fileName = o.optString("fileName", File(path).name),
                    album = o.optString("album", "Saved offline"),
                    artist = o.optString("artist", "Unknown artist"),
                    router = o.optString("router", ""),
                    remotePath = o.optString("remotePath", ""),
                    savedAt = o.optLong("savedAt", 0L)
                )
            }
        } catch (_: Exception) { /* a damaged index must never crash the app */ }
        // Songs saved by older versions only exist in the plain "offlineFiles" set.
        try {
            for (raw in prefs.getStringSet("offlineFiles", emptySet()).orEmpty()) {
                val file = File(raw)
                if (file.isFile && seen.add(file.absolutePath)) {
                    result += OfflineTrack(file.absolutePath, file.name, "Saved offline", "Unknown artist", "", "", file.lastModified())
                }
            }
        } catch (_: Exception) {}
        return result.sortedBy { it.fileName.lowercase() }
    }

    fun saveTracks(tracks: List<OfflineTrack>) {
        val array = JSONArray()
        tracks.forEach { t ->
            array.put(JSONObject()
                .put("audioPath", t.audioPath).put("fileName", t.fileName)
                .put("album", t.album).put("artist", t.artist)
                .put("router", t.router).put("remotePath", t.remotePath)
                .put("savedAt", t.savedAt))
        }
        prefs.edit()
            .putString("offlineIndex", array.toString())
            .putStringSet("offlineFiles", tracks.map { it.audioPath }.toSet())
            .apply()
    }

    fun toSong(t: OfflineTrack): RemoteSong {
        val file = File(t.audioPath)
        return RemoteSong(t.fileName, t.playerPath, file.length(), Uri.fromFile(file).toString())
    }

    /** Writes lyrics/artwork next to the saved audio file. Never throws. */
    fun saveSidecars(audioPath: String, sidecars: Sidecars) {
        try {
            val dir = metaDir(audioPath).apply { mkdirs() }
            File(dir, ".checked").writeText("1")
            sidecars.ttml?.let { File(dir, "lyrics.ttml").writeBytes(it) }
            sidecars.cover?.let { File(dir, "cover.img").writeBytes(it) }
            sidecars.motion?.let { bytes ->
                val name = sidecars.motionName ?: return@let
                val extension = name.substringAfterLast('.', "").lowercase()
                if (extension in setOf("mp4", "webp", "gif")) {
                    dir.listFiles()?.filter { it.name.startsWith("motion.") }?.forEach { it.delete() }
                    File(dir, "motion.$extension").writeBytes(bytes)
                    File(dir, "motion.name").writeText(name)
                }
            }
        } catch (_: Exception) {}
    }

    /** True when lyrics/artwork were never saved for this track and the router was never asked for them. */
    fun needsExtras(audioPath: String): Boolean =
        !File(metaDir(audioPath), ".checked").isFile && !hasAnyExtras(audioPath)

    fun hasAnyExtras(audioPath: String): Boolean {
        val dir = metaDir(audioPath)
        return File(dir, "lyrics.ttml").isFile || File(dir, "cover.img").isFile ||
            File(dir, "motion.name").isFile
    }

    fun loadMotion(audioPath: String): OfflineMotion? {
        val dir = metaDir(audioPath)
        val name = runCatching { File(dir, "motion.name").readText().trim() }.getOrNull().orEmpty()
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension !in setOf("mp4", "webp", "gif")) return null
        val file = File(dir, "motion.$extension").takeIf { it.isFile } ?: return null
        return OfflineMotion(
            bytes = if (extension == "mp4") null else runCatching { file.readBytes() }.getOrNull() ?: return null,
            uri = Uri.fromFile(file).toString(),
            name = name
        )
    }

    fun deleteTrackFiles(t: OfflineTrack) {
        try { File(t.audioPath).delete() } catch (_: Exception) {}
        try { metaDir(t.audioPath).deleteRecursively() } catch (_: Exception) {}
    }

    // ---------------------------------------------------------------- recycle bin records

    fun loadBin(): List<BinItem> {
        val result = mutableListOf<BinItem>()
        try {
            val array = JSONArray(prefs.getString("recycleBin", "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val movesArray = o.optJSONArray("moves") ?: JSONArray()
                val moves = (0 until movesArray.length()).mapNotNull { j ->
                    val m = movesArray.optJSONObject(j) ?: return@mapNotNull null
                    m.optString("from") to m.optString("to")
                }
                result += BinItem(
                    id = o.optString("id"), kind = o.optString("kind", "song"),
                    name = o.optString("name"), routerName = o.optString("routerName"),
                    host = o.optString("host"), originalPath = o.optString("originalPath"),
                    trashDir = o.optString("trashDir"), moves = moves,
                    trackCount = o.optInt("trackCount", 1), deletedAt = o.optLong("deletedAt", 0L)
                )
            }
        } catch (_: Exception) {}
        return result.filter { it.id.isNotBlank() }.sortedByDescending { it.deletedAt }
    }

    fun saveBin(items: List<BinItem>) {
        val array = JSONArray()
        items.forEach { b ->
            val movesArray = JSONArray()
            b.moves.forEach { movesArray.put(JSONObject().put("from", it.first).put("to", it.second)) }
            array.put(JSONObject()
                .put("id", b.id).put("kind", b.kind).put("name", b.name)
                .put("routerName", b.routerName).put("host", b.host)
                .put("originalPath", b.originalPath).put("trashDir", b.trashDir)
                .put("moves", movesArray).put("trackCount", b.trackCount)
                .put("deletedAt", b.deletedAt))
        }
        prefs.edit().putString("recycleBin", array.toString()).apply()
    }
}

// -------------------------------------------------------------------- bitmap helpers

/** Decodes an image no larger than roughly [maxDim] pixels, so big covers cannot exhaust memory. */
internal fun decodeSampled(bytes: ByteArray, maxDim: Int): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDim)
    })
} catch (_: Throwable) { null }

internal fun decodeSampledFile(path: String, maxDim: Int): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxDim)
    })
} catch (_: Throwable) { null }

private fun sampleSizeFor(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    if (width <= 0 || height <= 0) return sample
    while (width / (sample * 2) >= maxDim && height / (sample * 2) >= maxDim) sample *= 2
    return sample
}

/** Cover for a saved track: the copied folder art first, then artwork embedded in the audio file. */
internal fun loadOfflineCover(store: OfflineStore, audioPath: String, maxDim: Int = 640): Bitmap? {
    val saved = File(store.metaDir(audioPath), "cover.img")
    if (saved.isFile) decodeSampledFile(saved.absolutePath, maxDim)?.let { return it }
    return try {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(audioPath)
            retriever.embeddedPicture?.let { decodeSampled(it, maxDim) }
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    } catch (_: Throwable) { null }
}
