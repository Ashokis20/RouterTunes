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
const val PREF_OFFLINE_STORAGE = "offlineStorage"
const val STORAGE_INTERNAL = "internal"
const val STORAGE_SD_CARD = "sd_card"

data class OfflineMigrationResult(
    val success: Boolean,
    val tracks: List<OfflineTrack>,
    val movedCount: Int,
    val message: String
)

class OfflineStore(private val context: Context, private val prefs: SharedPreferences) {

    private fun internalMusicBase(): File =
        context.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC) ?: context.filesDir

    /** Returns the app-specific Music directory on the removable card, if it is mounted and writable. */
    fun sdCardMusicBase(): File? {
        return context.getExternalFilesDirs(android.os.Environment.DIRECTORY_MUSIC)
            .filterNotNull()
            .firstOrNull { candidate ->
                runCatching {
                    android.os.Environment.isExternalStorageRemovable(candidate) &&
                        android.os.Environment.getExternalStorageState(candidate) == android.os.Environment.MEDIA_MOUNTED &&
                        (candidate.isDirectory || candidate.mkdirs()) && candidate.canWrite()
                }.getOrDefault(false)
            }
    }

    fun isSdCardAvailable(): Boolean = sdCardMusicBase() != null

    /** A stable folder for the selected target. SD-card selection is not silently rewritten if the card is absent. */
    fun storageDir(storage: String): File? {
        val base = when (storage) {
            STORAGE_SD_CARD -> sdCardMusicBase() ?: return null
            else -> internalMusicBase()
        }
        return File(base, "RouterTunes").apply {
            if (!exists()) mkdirs()
        }.takeIf { it.isDirectory && it.canWrite() }
    }

    fun isTrackInStorage(track: OfflineTrack, storage: String): Boolean {
        val directory = storageDir(storage) ?: return false
        val prefix = directory.absolutePath.trimEnd(File.separatorChar) + File.separator
        return File(track.audioPath).absolutePath.startsWith(prefix)
    }

    /** New downloads follow the selected destination; if a selected SD card is absent, use internal storage. */
    fun offlineDir(): File {
        val selected = prefs.getString(PREF_OFFLINE_STORAGE, STORAGE_INTERNAL) ?: STORAGE_INTERNAL
        return storageDir(selected) ?: storageDir(STORAGE_INTERNAL) ?: context.filesDir
    }

    fun metaDir(audioPath: String): File = File("$audioPath.meta")

    /**
     * Copies all offline audio and sidecars to the selected storage, commits the new index,
     * and only then removes the old copies. On any copy/index failure, originals are retained.
     * Call from an IO dispatcher.
     */
    fun migrateTracks(tracks: List<OfflineTrack>, targetStorage: String): OfflineMigrationResult {
        val destinationDir = storageDir(targetStorage)
            ?: return OfflineMigrationResult(false, tracks, 0, "The selected storage is not available or writable.")
        val updated = mutableListOf<OfflineTrack>()
        val copiedPairs = mutableListOf<Pair<File, File>>()
        val createdFiles = mutableListOf<File>()

        try {
            tracks.forEach { track ->
                val source = File(track.audioPath)
                if (!source.isFile) throw IllegalStateException("Missing offline file: ${track.fileName}")
                if (source.absoluteFile.parentFile == destinationDir.absoluteFile) {
                    updated += track
                    return@forEach
                }

                val extension = source.extension
                val stem = source.nameWithoutExtension
                var destination = File(destinationDir, source.name)
                var suffix = 1
                while (destination.exists() || File("${destination.absolutePath}.meta").exists()) {
                    val candidateName = if (extension.isBlank()) "${stem}_$suffix" else "${stem}_$suffix.$extension"
                    destination = File(destinationDir, candidateName)
                    suffix++
                }

                val audioTemp = File(destinationDir, ".${destination.name}.${java.util.UUID.randomUUID()}.tmp")
                try {
                    source.copyTo(audioTemp, overwrite = false)
                    if (!audioTemp.renameTo(destination)) {
                        throw IllegalStateException("Could not finish copying ${track.fileName}")
                    }
                } catch (error: Exception) {
                    audioTemp.delete()
                    throw error
                }
                createdFiles += destination

                val sourceMeta = metaDir(source.absolutePath)
                val destinationMeta = metaDir(destination.absolutePath)
                if (sourceMeta.isDirectory) {
                    val metaTemp = File(destinationDir, ".${destination.name}.meta.${java.util.UUID.randomUUID()}.tmp")
                    try {
                        val copied = sourceMeta.copyRecursively(metaTemp, overwrite = false)
                        if (!copied || !metaTemp.renameTo(destinationMeta)) {
                            throw IllegalStateException("Could not copy lyrics/artwork for ${track.fileName}")
                        }
                        createdFiles += destinationMeta
                    } catch (error: Exception) {
                        metaTemp.deleteRecursively()
                        throw error
                    }
                }

                copiedPairs += source to destination
                updated += track.copy(audioPath = destination.absolutePath)
            }

            val pathUpdates = copiedPairs.associate { (oldFile, newFile) ->
                oldFile.absolutePath to newFile.absolutePath
            }
            if (!writeMigratedTracks(updated, pathUpdates)) {
                throw IllegalStateException("Could not save the updated offline library index")
            }

            // The new index is durable now; old copies can safely be removed.
            copiedPairs.forEach { (source, _) ->
                runCatching { source.delete() }
                runCatching { metaDir(source.absolutePath).deleteRecursively() }
            }
            return OfflineMigrationResult(
                success = true,
                tracks = updated,
                movedCount = copiedPairs.size,
                message = if (copiedPairs.isEmpty()) "All offline downloads are already in this location." else "Moved ${copiedPairs.size} offline download(s)."
            )
        } catch (error: Exception) {
            createdFiles.forEach { file ->
                runCatching { if (file.isDirectory) file.deleteRecursively() else file.delete() }
            }
            return OfflineMigrationResult(
                success = false,
                tracks = tracks,
                movedCount = 0,
                message = error.localizedMessage ?: "Migration failed. Your original downloads were kept."
            )
        }
    }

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
        writeTracks(tracks, synchronous = false)
    }

    private fun writeTracks(tracks: List<OfflineTrack>, synchronous: Boolean): Boolean {
        val array = JSONArray()
        val currentPaths = tracks.map { it.audioPath }.toSet()
        tracks.forEach { t ->
            array.put(JSONObject()
                .put("audioPath", t.audioPath).put("fileName", t.fileName)
                .put("album", t.album).put("artist", t.artist)
                .put("router", t.router).put("remotePath", t.remotePath)
                .put("savedAt", t.savedAt))
        }
        // Keep references to files on an unmounted SD card. They are not shown while absent,
        // but must not disappear from the index when another song is downloaded or removed.
        val missingPaths = linkedSetOf<String>()
        runCatching {
            val oldArray = JSONArray(prefs.getString("offlineIndex", "[]") ?: "[]")
            for (index in 0 until oldArray.length()) {
                val item = oldArray.optJSONObject(index) ?: continue
                val path = item.optString("audioPath")
                if (path.isNotBlank() && path !in currentPaths && !File(path).isFile) {
                    array.put(JSONObject(item.toString()))
                    missingPaths += path
                }
            }
        }
        val oldFiles = prefs.getStringSet("offlineFiles", emptySet()).orEmpty()
        oldFiles.filterTo(missingPaths) { it !in currentPaths && !File(it).isFile }
        val editor = prefs.edit()
            .putString("offlineIndex", array.toString())
            .putStringSet("offlineFiles", currentPaths + missingPaths)
        return if (synchronous) editor.commit() else { editor.apply(); true }
    }

    /** Update paths for migrated files while retaining index entries whose storage is temporarily absent. */
    private fun writeMigratedTracks(
        visibleTracks: List<OfflineTrack>,
        pathUpdates: Map<String, String>
    ): Boolean {
        val oldArray = JSONArray(prefs.getString("offlineIndex", "[]") ?: "[]")
        val newArray = JSONArray()
        val indexedPaths = HashSet<String>()
        for (index in 0 until oldArray.length()) {
            val oldObject = oldArray.optJSONObject(index) ?: continue
            val oldPath = oldObject.optString("audioPath")
            val newObject = JSONObject(oldObject.toString())
            pathUpdates[oldPath]?.let { newObject.put("audioPath", it) }
            val resultingPath = newObject.optString("audioPath")
            if (resultingPath.isNotBlank()) indexedPaths += resultingPath
            newArray.put(newObject)
        }
        // Older app versions may have only populated offlineFiles, with no JSON index entry.
        visibleTracks.forEach { track ->
            if (track.audioPath !in indexedPaths) {
                newArray.put(JSONObject()
                    .put("audioPath", track.audioPath).put("fileName", track.fileName)
                    .put("album", track.album).put("artist", track.artist)
                    .put("router", track.router).put("remotePath", track.remotePath)
                    .put("savedAt", track.savedAt))
                indexedPaths += track.audioPath
            }
        }
        val oldFiles = prefs.getStringSet("offlineFiles", emptySet()).orEmpty()
        val newFiles = oldFiles.map { pathUpdates[it] ?: it }.toMutableSet()
        visibleTracks.forEach { newFiles += it.audioPath }
        return prefs.edit()
            .putString("offlineIndex", newArray.toString())
            .putStringSet("offlineFiles", newFiles)
            .commit()
    }

    fun toSong(t: OfflineTrack): RemoteSong {
        val file = File(t.audioPath)
        return RemoteSong(t.fileName, t.playerPath, file.length(), Uri.fromFile(file).toString())
    }

    /** Writes lyrics/artwork safely and marks completion only after successful writes. Never throws. */
    fun saveSidecars(audioPath: String, sidecars: Sidecars) {
        if (!sidecars.success) return
        val dir = metaDir(audioPath)
        try {
            check(dir.isDirectory || dir.mkdirs()) { "Cannot create sidecar directory" }

            // An interrupted update must remain eligible for a later repair attempt.
            File(dir, ".checked").delete()

            fun writeAtomically(target: File, write: (File) -> Unit) {
                val temporary = File.createTempFile("${target.name}.", ".tmp", dir)
                val backup = File.createTempFile("${target.name}.", ".bak", dir)
                var backupReady = false
                var installed = false
                try {
                    write(temporary)
                    check(backup.delete()) {
                        "Cannot prepare backup path for ${target.name}"
                    }

                    if (target.exists()) {
                        check(target.renameTo(backup)) {
                            "Cannot preserve existing ${target.name}"
                        }
                        backupReady = true
                    }

                    check(temporary.renameTo(target)) {
                        "Cannot install ${target.name}"
                    }
                    installed = true
                } finally {
                    temporary.delete()
                    if (installed) {
                        if (backupReady) backup.delete()
                    } else if (backupReady) {
                        check(backup.renameTo(target)) {
                            "Cannot restore previous ${target.name}; backup remains at $backup"
                        }
                    } else {
                        backup.delete()
                    }
                }
            }

            sidecars.ttml?.let { bytes ->
                writeAtomically(File(dir, "lyrics.ttml")) { file ->
                    java.io.FileOutputStream(file).use { output ->
                        output.write(bytes)
                        output.fd.sync()
                    }
                }
            }

            sidecars.cover?.let { bytes ->
                writeAtomically(File(dir, "cover.img")) { file ->
                    java.io.FileOutputStream(file).use { output ->
                        output.write(bytes)
                        output.fd.sync()
                    }
                }
            }

            sidecars.motion?.let { bytes ->
                val name = sidecars.motionName ?: return@let
                val extension = name.substringAfterLast('.', "").lowercase()
                if (extension in setOf("mp4", "webp", "gif")) {
                    writeAtomically(File(dir, "motion.$extension")) { file ->
                        java.io.FileOutputStream(file).use { output ->
                            output.write(bytes)
                            output.fd.sync()
                        }
                    }
                    writeAtomically(File(dir, "motion.name")) { file ->
                        java.io.FileOutputStream(file).use { output ->
                            output.write(name.toByteArray(Charsets.UTF_8))
                            output.fd.sync()
                        }
                    }
                    dir.listFiles()?.filter {
                        it.name.startsWith("motion.") &&
                            it.name !in setOf("motion.$extension", "motion.name")
                    }?.forEach { it.delete() }
                }
            }

            writeAtomically(File(dir, ".checked")) { file ->
                java.io.FileOutputStream(file).use { output ->
                    output.write("1".toByteArray(Charsets.UTF_8))
                    output.fd.sync()
                }
            }
        } catch (_: Exception) {
            // Keep the track eligible for a later metadata repair.
            File(dir, ".checked").delete()
        }
    }

    /** True when sidecar lookup has not completed successfully for this track. */
    fun needsExtras(audioPath: String): Boolean =
        !File(metaDir(audioPath), ".checked").isFile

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
