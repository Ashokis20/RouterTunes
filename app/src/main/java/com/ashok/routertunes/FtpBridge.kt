package com.ashok.routertunes

import fi.iki.elonen.NanoHTTPD
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import java.io.FilterInputStream
import java.io.InputStream
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

data class FtpConfig(val host: String, val port: Int, val username: String, val password: String, val root: String)
data class RemoteSong(
    val name: String,
    val path: String,
    val size: Long,
    val localUri: String? = null
)

/** Lyrics / artwork found next to a track, fetched in one FTP session. */
class Sidecars(
    val ttml: ByteArray? = null,
    val cover: ByteArray? = null,
    val motion: ByteArray? = null,
    val motionName: String? = null,
    val success: Boolean = false
)

open class FtpBridge(
    private val cfg: FtpConfig,
    bindAddress: String = "127.0.0.1",
    port: Int = 8765,
    private val accessToken: String? = null,
    private val streamFactory: ((Long) -> InputStream)? = null,
    private val streamSize: Long = -1L
) : NanoHTTPD(bindAddress, port) {
    // Many home-router FTP daemons allow only a small number of simultaneous sessions.
    // Serialize control-channel operations so artwork/lyrics requests cannot overwhelm them.
    private val ftpOperationLock = ReentrantLock()

    private fun newFtpClient(): FTPClient = FTPClient().apply {
        setConnectTimeout(8_000)
        setDefaultTimeout(8_000)
        // Do not call setSoTimeout() here: Commons Net SocketClient applies it
        // to the underlying socket immediately, but connect() has not created that
        // socket yet. setDefaultTimeout() configures the control socket on connect.
        setDataTimeout(15_000)
        controlEncoding = "UTF-8"
        setBufferSize(64 * 1024)
    }

    open override fun serve(session: IHTTPSession): Response {
        val artworkRequest = session.uri == "/art"
        if (session.uri != "/stream" && !artworkRequest) return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        if (accessToken != null && session.parameters["token"]?.firstOrNull() != accessToken) {
            return newFixedLengthResponse(Response.Status.FORBIDDEN, "text/plain", "Forbidden")
        }
        val path = session.parameters["path"]?.firstOrNull()
            ?: if (streamFactory == null) return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "Missing path")
            else "stream"
        val rangeHeader = session.headers["range"]
        val range = rangeHeader?.let { Regex("^bytes=(\\d*)-(\\d*)$").matchEntire(it.trim()) }
            ?: if (rangeHeader != null) return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Invalid byte range")
            else null
        val size = if (streamFactory != null) streamSize else -1L
        var offset = 0L
        var requestedEnd: Long? = null
        var suffixLength: Long? = null
        if (range != null) {
            val startText = range.groupValues[1]
            val endText = range.groupValues[2]
            if (startText.isBlank()) {
                val suffix = endText.toLongOrNull()
                    ?: return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Invalid byte range")
                if (suffix <= 0L) return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Invalid byte range")
                suffixLength = suffix
            } else {
                offset = startText.toLongOrNull()
                    ?: return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Invalid byte range")
                requestedEnd = endText.toLongOrNull()
            }
        }
        val ftp = if (streamFactory == null) newFtpClient() else null
        var streamToClose: InputStream? = null
        try {
            if (ftp != null) {
                ftp.connect(cfg.host, cfg.port)
                if (!ftp.login(cfg.username, cfg.password)) error("FTP login failed: ${ftp.replyString}")
                ftp.enterLocalPassiveMode()
                ftp.setFileType(FTP.BINARY_FILE_TYPE)
            }
            val fileSize = if (ftp != null) ftp.getSize(path)?.toLongOrNull() ?: -1L else size
            if (suffixLength != null) {
                if (fileSize < 0L) {
                    if (ftp?.isConnected == true) ftp.disconnect()
                    return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Unsatisfiable byte range")
                }
                offset = (fileSize - suffixLength).coerceAtLeast(0L)
                requestedEnd = fileSize - 1
            }
            if (requestedEnd != null && requestedEnd < offset) {
                if (ftp?.isConnected == true) ftp.disconnect()
                return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Unsatisfiable byte range")
            }
            val rangeHonored = range != null && fileSize >= 0L
            if (rangeHonored && (offset < 0L || offset >= fileSize)) {
                if (ftp?.isConnected == true) ftp.disconnect()
                val response = newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, "text/plain", "Unsatisfiable byte range")
                if (fileSize >= 0L) response.addHeader("Content-Range", "bytes */$fileSize")
                return response
            }
            if (range != null && !rangeHonored) {
                offset = 0L
                requestedEnd = null
            }
            if (ftp != null && offset > 0) ftp.setRestartOffset(offset)
            val rawStream = streamFactory?.invoke(offset) ?: ftp?.retrieveFileStream(path)
                ?: error("FTP RETR failed: ${ftp?.replyString}")
            val end = requestedEnd?.let { if (fileSize >= 0L) it.coerceAtMost(fileSize - 1) else it }
            val length = when {
                fileSize >= 0L -> (end ?: (fileSize - 1)) - offset + 1
                end != null -> end - offset + 1
                else -> -1L
            }
            val stream = closeWithFtp(rawStream, ftp, length.takeIf { it >= 0L })
            streamToClose = stream
            val response = if (length >= 0L) {
                newFixedLengthResponse(
                    if (rangeHonored) Response.Status.PARTIAL_CONTENT else Response.Status.OK,
                    if (artworkRequest) artworkMime(path) else mime(path), stream, length
                )
            } else {
                newChunkedResponse(
                    if (rangeHonored) Response.Status.PARTIAL_CONTENT else Response.Status.OK,
                    if (artworkRequest) artworkMime(path) else mime(path), stream
                )
            }
            if (fileSize >= 0L) response.addHeader("Accept-Ranges", "bytes")
            if (rangeHonored) {
                response.addHeader("Content-Range", "bytes $offset-${(end ?: (fileSize - 1))}/$fileSize")
            }
            streamToClose = null
            return response
        } catch (e: Exception) {
            try { streamToClose?.close() } catch (_: Exception) {}
            try { if (ftp?.isConnected == true) ftp.disconnect() } catch (_: Exception) {}
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", e.message ?: "FTP bridge error")
        }
    }

    private fun closeWithFtp(stream: InputStream, ftp: FTPClient?, byteLimit: Long?): InputStream =
        object : FilterInputStream(stream) {
            private var remaining = byteLimit
            private var closed = false

            override fun read(): Int {
                if (remaining == 0L) return -1
                val value = super.read()
                if (value >= 0 && remaining != null) remaining = remaining!! - 1
                return value
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                val allowed = remaining?.let { minOf(length.toLong(), it).toInt() } ?: length
                if (allowed == 0) return -1
                val count = super.read(buffer, offset, allowed)
                if (count > 0 && remaining != null) remaining = remaining!! - count
                return count
            }

            override fun close() {
                if (closed) return
                closed = true
                try {
                    super.close()
                } finally {
                    if (ftp?.isConnected == true) {
                        try { ftp.completePendingCommand() } catch (_: Exception) {}
                        try { ftp.logout() } catch (_: Exception) {}
                        try { ftp.disconnect() } catch (_: Exception) {}
                    }
                }
            }
        }


    open fun readRemoteFile(path: String, maxBytes: Int = 2_000_000): ByteArray? = ftpOperationLock.withLock {
        // Retry once after a short pause: some router FTP servers occasionally return
        // 421 when their session table is busy or an earlier control session was closed.
        var lastError: Exception? = null
        repeat(2) { attempt ->
            val ftp = newFtpClient()
            try {
                ftp.connect(cfg.host, cfg.port)
                if (!ftp.login(cfg.username, cfg.password)) {
                    throw IllegalStateException("FTP login failed: ${ftp.replyString}")
                }
                ftp.enterLocalPassiveMode()
                ftp.setFileType(FTP.BINARY_FILE_TYPE)
                val input = ftp.retrieveFileStream(path) ?: return@withLock null
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                input.use {
                    while (true) {
                        val n = it.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > maxBytes) throw IllegalStateException("Remote file is too large")
                        output.write(buffer, 0, n)
                    }
                }
                check(ftp.completePendingCommand()) { "FTP transfer did not complete: ${ftp.replyString}" }
                return@withLock output.toByteArray()
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) try { Thread.sleep(300) } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return@withLock null
                }
            } finally {
                try { if (ftp.isConnected) ftp.disconnect() } catch (_: Exception) {}
            }
        }
        android.util.Log.w("RouterTunesFTP", "Unable to read '$path' after retry: ${lastError?.message}")
        null
    }


    /** Downloads a complete FTP track safely through a temporary file. */
    open fun downloadTo(path: String, destination: java.io.File, onProgress: (Long, Long) -> Unit = { _, _ -> }) = ftpOperationLock.withLock {
        val ftp = newFtpClient()
        val temporary = java.io.File(destination.parentFile, destination.name + ".part")
        try {
            destination.parentFile?.let { parent ->
                check((parent.isDirectory || parent.mkdirs()) && parent.canWrite()) {
                    "Download directory is not writable: $parent"
                }
            }
            check(!destination.exists()) { "Download destination already exists: $destination" }
            if (temporary.exists()) {
                check(temporary.delete()) { "Cannot remove incomplete temporary download: $temporary" }
            }

            ftp.connect(cfg.host, cfg.port)
            check(ftp.login(cfg.username, cfg.password)) { "FTP login failed: ${ftp.replyString}" }
            ftp.enterLocalPassiveMode()
            ftp.setFileType(FTP.BINARY_FILE_TYPE)

            val total = ftp.getSize(path)?.toLongOrNull()?.takeIf { it >= 0L } ?: -1L
            val input = ftp.retrieveFileStream(path) ?: error("FTP RETR failed: ${ftp.replyString}")

            var copied = 0L
            input.use { source ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        copied += count
                        onProgress(copied, total)
                    }
                }
            }

            check(ftp.completePendingCommand()) {
                "FTP download did not complete: ${ftp.replyString}"
            }
            check(total < 0L || copied == total) {
                "Incomplete FTP download: received $copied of $total bytes"
            }
            check(temporary.length() == copied) {
                "Temporary download size does not match received data"
            }
            check(temporary.renameTo(destination)) {
                "Could not finalize downloaded file: $destination"
            }
        } catch (e: Exception) {
            temporary.delete()
            throw e
        } finally {
            try { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } } catch (_: Exception) {}
        }
    }

    /**
     * Fetches lyrics (TTML/XML) and artwork that sit beside a track, using ONE FTP session
     * and ONE directory listing. File names are matched case-insensitively and only an exact
     * track-name match is accepted for lyrics, so a song never shows another song's lyrics.
     * [baseName] is the track file name without extension (null = skip lyrics).
     */
    open fun fetchSidecars(
        folder: String,
        baseName: String?,
        wantCover: Boolean,
        wantMotion: Boolean = false
    ): Sidecars = ftpOperationLock.withLock {
        var lastError: Exception? = null
        repeat(2) { attempt ->
            val ftp = newFtpClient()
            try {
                ftp.connect(cfg.host, cfg.port)
                if (!ftp.login(cfg.username, cfg.password)) {
                    throw IllegalStateException("FTP login failed: ${ftp.replyString}")
                }
                ftp.enterLocalPassiveMode()
                ftp.setFileType(FTP.BINARY_FILE_TYPE)
                val entries = ftp.listFiles(folder).filter { it.isFile && it.name != null }
                val sizes = HashMap<String, Long>()
                entries.forEach { sizes[it.name] = it.size }
                val names = entries.map { it.name }
                fun find(vararg wanted: String): String? {
                    for (w in wanted) {
                        val hit = names.firstOrNull { it.equals(w, ignoreCase = true) }
                        if (hit != null) return hit
                    }
                    return null
                }
                fun read(name: String, maxBytes: Long): ByteArray? {
                    val size = sizes[name] ?: 0L
                    if (size > maxBytes) return null
                    val input = ftp.retrieveFileStream(folder.trimEnd('/') + "/" + name)
                        ?: error("FTP RETR failed for '$name': ${ftp.replyString}")
                    val output = java.io.ByteArrayOutputStream()
                    input.use { stream ->
                        val buffer = ByteArray(16 * 1024)
                        var received = 0L
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            received += count
                            check(received <= maxBytes) {
                                "FTP sidecar '$name' exceeds the $maxBytes byte limit"
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                    check(ftp.completePendingCommand()) {
                        "FTP sidecar transfer did not complete for '$name': ${ftp.replyString}"
                    }
                    val bytes = output.toByteArray()
                    check(size <= 0L || bytes.size.toLong() == size) {
                        "Incomplete FTP sidecar transfer for '$name': received ${bytes.size} of $size bytes"
                    }
                    return bytes.takeIf { it.isNotEmpty() }
                }
                var ttml: ByteArray? = null
                if (baseName != null) {
                    find("$baseName.ttml", "$baseName.xml")?.let { ttml = read(it, 1_500_000L) }
                }
                var motion: ByteArray? = null
                var motionName: String? = null
                if (wantMotion) {
                    val motionHit = find("cover.mp4", "artwork.mp4", "folder.mp4", "cover.webp", "folder.webp",
                        "front.webp", "artwork.webp", "cover.gif", "folder.gif", "artwork.gif")
                        ?: entries.firstOrNull { it.name.substringAfterLast('.', "").lowercase() in setOf("mp4", "webp", "gif") }?.name
                    if (motionHit != null) {
                        // MP4 motion artwork is streamed directly through /art. Do not cap it
                        // at 24 MB or buffer the whole video in memory (album videos can be larger).
                        motionName = motionHit
                        if (motionHit.substringAfterLast('.', "").lowercase() != "mp4") {
                            motion = read(motionHit, 24_000_000L)
                            if (motion == null) motionName = null
                        }
                    }
                }
                var cover: ByteArray? = null
                if (wantCover) {
                    find("cover.jpg", "folder.jpg", "front.jpg", "album.jpg", "albumart.jpg", "cover.jpeg",
                        "folder.jpeg", "cover.png", "folder.png", "front.png")?.let { cover = read(it, 8_000_000L) }
                }
                return@withLock Sidecars(ttml, cover, motion, motionName, success = true)
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) try { Thread.sleep(300) } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return@withLock Sidecars()
                }
            } finally {
                try { if (ftp.isConnected) ftp.disconnect() } catch (_: Exception) {}
            }
        }
        android.util.Log.w("RouterTunesFTP", "Unable to read sidecars in '$folder': ${lastError?.message}")
        Sidecars()
    }

    /** Lists the file names (not paths) directly inside [folder]. Empty list on any failure. */
    open fun listFileNames(folder: String): List<String> = ftpOperationLock.withLock {
        val ftp = newFtpClient()
        try {
            ftp.connect(cfg.host, cfg.port)
            if (!ftp.login(cfg.username, cfg.password)) return@withLock emptyList()
            ftp.enterLocalPassiveMode()
            ftp.listFiles(folder).filter { it.isFile }.mapNotNull { it.name }
        } catch (_: Exception) {
            emptyList()
        } finally {
            try { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } } catch (_: Exception) {}
        }
    }

    /** Root folder of the recycle bin on the router (a hidden folder inside the music root). */
    open fun trashRoot(): String = cfg.root.ifBlank { "/" }.trimEnd('/') + "/" + TRASH_DIR_NAME

    /**
     * Moves each (from -> to) pair on the router using FTP RNFR/RNTO. Parent folders of the
     * destinations are created first. Returns the list of pairs that really moved so the
     * caller can record exactly what happened. Never throws; failures are skipped.
     */
    open fun moveRemote(pairs: List<Pair<String, String>>): List<Pair<String, String>> = ftpOperationLock.withLock {
        val moved = mutableListOf<Pair<String, String>>()
        val ftp = newFtpClient()
        try {
            ftp.connect(cfg.host, cfg.port)
            if (!ftp.login(cfg.username, cfg.password)) return@withLock moved
            ftp.enterLocalPassiveMode()
            for ((from, to) in pairs) {
                try {
                    mkdirs(ftp, to.substringBeforeLast('/', ""))
                    if (ftp.rename(from, to)) moved += from to to
                } catch (_: Exception) { /* skip this item, continue with the rest */ }
            }
        } catch (_: Exception) {
        } finally {
            try { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } } catch (_: Exception) {}
        }
        moved
    }

    private fun mkdirs(ftp: FTPClient, dir: String) {
        if (dir.isBlank() || dir == "/") return
        var current = ""
        for (part in dir.split('/').filter { it.isNotEmpty() }) {
            current += "/$part"
            // The reply is ignored on purpose: "already exists" is the normal case.
            ftp.makeDirectory(current)
        }
    }

    /** Deletes a remote file, or a folder with everything inside it. Returns true on success. */
    open fun deleteRemote(path: String): Boolean = ftpOperationLock.withLock {
        val ftp = newFtpClient()
        try {
            ftp.connect(cfg.host, cfg.port)
            if (!ftp.login(cfg.username, cfg.password)) return@withLock false
            ftp.enterLocalPassiveMode()
            deleteTree(ftp, path, 0)
        } catch (_: Exception) {
            false
        } finally {
            try { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } } catch (_: Exception) {}
        }
    }

    /** True when [path] exists as a folder on the router. */
    open fun folderExists(path: String): Boolean = ftpOperationLock.withLock {
        val ftp = newFtpClient()
        try {
            ftp.connect(cfg.host, cfg.port)
            if (!ftp.login(cfg.username, cfg.password)) return@withLock true
            ftp.enterLocalPassiveMode()
            ftp.changeWorkingDirectory(path)
        } catch (_: Exception) {
            true // when unsure, assume it still exists so the record is kept
        } finally {
            try { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } } catch (_: Exception) {}
        }
    }

    private fun deleteTree(ftp: FTPClient, path: String, depth: Int): Boolean {
        if (depth > 12) return false
        // A plain file deletes directly; if that fails the path is probably a folder.
        if (ftp.deleteFile(path)) return true
        val children = try { ftp.listFiles(path) } catch (_: Exception) { return false }
        for (child in children) {
            val name = child.name ?: continue
            if (name == "." || name == "..") continue
            val childPath = path.trimEnd('/') + "/" + name
            if (child.isDirectory) deleteTree(ftp, childPath, depth + 1) else ftp.deleteFile(childPath)
        }
        return ftp.removeDirectory(path)
    }

    open fun scan(): List<RemoteSong> = ftpOperationLock.withLock {
        val ftp = newFtpClient()
        val result = mutableListOf<RemoteSong>()
        val visited = mutableSetOf<String>()
        val audio = setOf("m4a", "mp4", "aac", "flac", "mp3", "wav", "ogg", "opus")
        try {
            ftp.connect(cfg.host, cfg.port)
            check(ftp.login(cfg.username, cfg.password)) { "FTP login failed: ${ftp.replyString}" }
            ftp.enterLocalPassiveMode()
            ftp.setFileType(FTP.BINARY_FILE_TYPE)
            fun walk(dir: String, depth: Int) {
                if (depth > 12 || !visited.add(dir)) return
                for (f in ftp.listFiles(dir)) {
                    val n = f.name ?: continue
                    if (n == "." || n == "..") continue
                    if (n == TRASH_DIR_NAME) continue
                    val child = (dir.trimEnd('/') + "/" + n).replace("//", "/")
                    if (f.isDirectory) walk(child, depth + 1)
                    else if (n.substringAfterLast('.', "").lowercase() in audio) result += RemoteSong(n, child, f.size)
                }
            }
            walk(cfg.root.ifBlank { "/" }, 0)
            ftp.logout()
        } finally { if (ftp.isConnected) ftp.disconnect() }
        return@withLock result.sortedBy { it.name.lowercase() }
    }

    companion object {
        const val TRASH_DIR_NAME = ".routertunes-trash"
    }

    private fun mime(p: String) = when (p.substringAfterLast('.', "").lowercase()) {
        "m4a", "mp4", "aac" -> "audio/mp4"
        "flac" -> "audio/flac"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        else -> "application/octet-stream"
    }

    private fun artworkMime(p: String) = when (p.substringAfterLast('.', "").lowercase()) {
        "mp4" -> "video/mp4"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        else -> "application/octet-stream"
    }
}
