package com.ashok.routertunes

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.util.Xml
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.net.Uri
import android.widget.ImageView
import android.widget.VideoView
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.compose.ui.viewinterop.AndroidView
import org.xmlpull.v1.XmlPullParser
import android.media.MediaMetadataRetriever
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaStatus
import java.net.NetworkInterface
import java.net.Inet4Address

private val defaultBg = Color(0xFF17090C)
private val defaultCardBg = Color(0xFF281116)
private val defaultAccent = Color(0xFFFA2D48)
private var Bg by mutableStateOf(defaultBg)
private var CardBg by mutableStateOf(defaultCardBg)
private var Pink by mutableStateOf(defaultAccent)
private val Grey = Color(0xFF8E8E93)

private data class AlbumPalette(val background: Color, val surface: Color, val accent: Color)

private fun albumPalette(bitmap: Bitmap?): AlbumPalette {
    if (bitmap == null) return AlbumPalette(defaultBg, defaultCardBg, defaultAccent)
    val buckets = HashMap<Int, Int>()
    val hsv = FloatArray(3)
    val xStep = maxOf(1, bitmap.width / 48)
    val yStep = maxOf(1, bitmap.height / 48)
    for (y in 0 until bitmap.height step yStep) {
        for (x in 0 until bitmap.width step xStep) {
            val pixel = bitmap.getPixel(x, y)
            android.graphics.Color.colorToHSV(pixel, hsv)
            if (hsv[1] < .24f || hsv[2] < .14f || hsv[2] > .92f) continue
            val quantized = android.graphics.Color.rgb(
                android.graphics.Color.red(pixel) / 16 * 17,
                android.graphics.Color.green(pixel) / 16 * 17,
                android.graphics.Color.blue(pixel) / 16 * 17
            )
            buckets[quantized] = (buckets[quantized] ?: 0) + 1
        }
    }
    val dominant = buckets.maxByOrNull { it.value }?.key ?: bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
    android.graphics.Color.colorToHSV(dominant, hsv)
    val accentInt = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], maxOf(.62f, hsv[1]), .96f))
    val backgroundInt = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1] * .46f, .075f))
    val surfaceInt = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1] * .62f, .17f))
    fun composeColor(argb: Int) = Color(
        android.graphics.Color.red(argb) / 255f,
        android.graphics.Color.green(argb) / 255f,
        android.graphics.Color.blue(argb) / 255f,
        android.graphics.Color.alpha(argb) / 255f
    )
    return AlbumPalette(composeColor(backgroundInt), composeColor(surfaceInt), composeColor(accentInt))
}

private data class TimedLyricLine(val startMs: Long, val text: String, val speakerId: String? = null)
private data class LyricDisplayRow(val startMs: Long, val leftIndex: Int?, val rightIndex: Int?, val split: Boolean)
private data class TimedWord(val startMs: Long, val endMs: Long, val text: String, val speakerId: String? = null)
private data class CloudRemoveRequest(val kind: String, val song: RemoteSong?, val folder: String?, val title: String, val count: Int)

/** Extension to convert BinItem to RemoteSong for playback/download UI reuse. */
private fun BinItem.toRemoteSong(): RemoteSong {
    return RemoteSong(
        name = name,
        path = originalPath,
        size = 0,
        localUri = null
    )
}

private data class AudioQualityInfo(
    val codec: String = "Reading…",
    val bitrate: String = "Unavailable",
    val duration: String = "Unavailable",
    val bitDepth: Int? = null,
    val sampleRateHz: Int? = null,
    val source: String = "Original source file",
    val isLossless: Boolean = false
) {
    val isHighResolution: Boolean
        get() = isLossless && (sampleRateHz ?: 0) > 48_000

    val summary: String
        get() = listOfNotNull(
            bitDepth?.takeIf { it > 0 }?.let { "$it-bit" },
            sampleRateHz?.takeIf { it > 0 }?.let { rate ->
                if (rate % 1000 == 0) "${rate / 1000} kHz"
                else "${String.format(java.util.Locale.US, "%.1f", rate / 1000.0)} kHz"
            },
            codec.takeIf { it.contains("ALAC", true) }
        ).joinToString(" / ").ifBlank { if (isLossless) "Lossless source" else "Original source file" }

    val detailLines: List<String>
        get() = listOf(
            "Codec: $codec",
            "Bitrate: $bitrate",
            "Duration: $duration",
            "Bit depth: ${bitDepth?.takeIf { it > 0 }?.let { "$it-bit" } ?: "Unavailable"}",
            "Sample rate: ${sampleRateHz?.takeIf { it > 0 }?.let { rate ->
                if (rate % 1000 == 0) "${rate / 1000} kHz"
                else "${String.format(java.util.Locale.US, "%.1f", rate / 1000.0)} kHz"
            } ?: "Unavailable"}",
            "Source: $source"
        )
}

private data class AlacProperties(val bitDepth: Int, val sampleRateHz: Int)

private fun alacProperties(format: MediaFormat?): AlacProperties? {
        val source = runCatching { format?.getByteBuffer("csd-0")?.duplicate() }.getOrNull() ?: return null
        val data = ByteArray(source.remaining())
        source.get(data)
        val marker = (0..(data.size - 4).coerceAtLeast(-1)).firstOrNull { offset ->
            data[offset] == 'a'.code.toByte() && data[offset + 1] == 'l'.code.toByte() &&
                data[offset + 2] == 'a'.code.toByte() && data[offset + 3] == 'c'.code.toByte()
        }
        val bases = if (marker == null) listOf(0) else listOf(marker + 8, marker + 4)
        for (base in bases) {
            if (base < 0 || base + 24 > data.size) continue
            val bitDepth = data[base + 5].toInt() and 0xFF
            val sampleRate = java.nio.ByteBuffer.wrap(data, base + 20, 4)
                .order(java.nio.ByteOrder.BIG_ENDIAN).int
            if (bitDepth in setOf(16, 20, 24, 32) && sampleRate in 8_000..384_000) {
                return AlacProperties(bitDepth, sampleRate)
            }
        }
        return null
}

class MainActivity : FragmentActivity() {
    private lateinit var vlc: LibVLC
    private lateinit var player: MediaPlayer
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the last crash so it can be shown on the next launch instead of vanishing silently.
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                java.io.File(filesDir, "last_crash.txt").writeText(android.util.Log.getStackTraceString(throwable))
            } catch (_: Throwable) {}
            previousHandler?.uncaughtException(thread, throwable)
        }
        vlc = LibVLC(this, arrayListOf("--audio-time-stretch", "--network-caching=5000", "--no-video"))
        player = MediaPlayer(vlc)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 351)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false
        setContent {
            val scheme = darkColorScheme(
                primary = Pink, onPrimary = Color.White, secondary = Pink,
                background = Bg, surface = CardBg, onSurface = Color.White, onBackground = Color.White,
                secondaryContainer = CardBg.copy(alpha = .85f), onSecondaryContainer = Color.White,
                surfaceVariant = CardBg, onSurfaceVariant = Color.White.copy(alpha = .65f)
            )
            MaterialTheme(colorScheme = scheme) {
            RouterTunesApp(player, vlc)
        } }
    }
    override fun onDestroy() {
        PlaybackNotificationService.actionHandler = null
        player.stop(); player.release(); vlc.release()
        PlaybackNotificationService.stop(this)
        super.onDestroy()
    }
}

@Composable
private fun RouterTunesApp(player: MediaPlayer, vlc: LibVLC) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("routertunes2", 0) }
    // Remove obsolete private-media cache and router-control credentials from earlier installs.
    remember {
        runCatching {
            prefs.edit()
                .remove("zteSshUser")
                .remove("zteSshPassword")
                .remove("zteSshPasswordEncryptedV1")
                .remove("autoVaultShowHide")
                .remove("vaultRevealed")
                .remove("vaultBridgePort")
                .apply()
            ctx.getSharedPreferences("routertunes_vault_offline_v1", 0).edit().clear().apply()
            java.io.File(ctx.filesDir, "RouterTunesVault").deleteRecursively()
        }
        Unit
    }
    // User-managed FTP profiles. Passwords are encrypted with an Android Keystore key.
    val savedProfiles = remember {
        mutableStateListOf<RouterTunesProfile>().apply { addAll(RouterTunesProfileStore.load(prefs)) }
    }
    val startProfile = remember {
        prefs.getString("profileName", null)?.takeIf { n -> savedProfiles.any { it.name == n } }
            ?: savedProfiles.firstOrNull()?.name.orEmpty()
    }
    var profileName by remember { mutableStateOf(startProfile) }
    var editingProfileId by remember { mutableStateOf(savedProfiles.firstOrNull { it.name == startProfile }?.id) }
    var host by remember { mutableStateOf(savedProfiles.firstOrNull { it.name == startProfile }?.host.orEmpty()) }
    var port by remember { mutableStateOf(savedProfiles.firstOrNull { it.name == startProfile }?.port?.toString() ?: "21") }
    var username by remember { mutableStateOf(savedProfiles.firstOrNull { it.name == startProfile }?.username.orEmpty()) }
    var password by remember { mutableStateOf(savedProfiles.firstOrNull { it.name == startProfile }?.password.orEmpty()) }
    var root by remember { mutableStateOf(savedProfiles.firstOrNull { it.name == startProfile }?.root ?: "/") }

    var connectedHost by remember { mutableStateOf("") }
    val store = remember { OfflineStore(ctx, prefs) }
    var offlineStorage by remember {
        mutableStateOf(prefs.getString(PREF_OFFLINE_STORAGE, STORAGE_INTERNAL) ?: STORAGE_INTERNAL)
    }
    var sdCardAvailable by remember { mutableStateOf(false) }
    var storageBusy by remember { mutableStateOf(false) }
    var tracksNeedMigration by remember { mutableStateOf(false) }
    var storageMessage by remember { mutableStateOf<String?>(null) }
    var cloudSongs by remember { mutableStateOf<List<RemoteSong>>(emptyList()) }
    var offlineTracks by remember { mutableStateOf<List<OfflineTrack>>(emptyList()) }
    var offlineArt by remember { mutableStateOf<Map<String, android.graphics.Bitmap>>(emptyMap()) }
    val offlineArtTried = remember { HashSet<String>() }
    val coverTried = remember { HashSet<String>() }
    var binItems by remember { mutableStateOf<List<BinItem>>(emptyList()) }
    var binNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var autoDeleteBin by remember { mutableStateOf(prefs.getBoolean("binAutoDelete", true)) }
    var playlistTarget by remember { mutableStateOf<RemoteSong?>(null) }
    var cloudRemoveRequest by remember { mutableStateOf<CloudRemoveRequest?>(null) }
    var albumOffline by remember { mutableStateOf(false) }
    var albumHero by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var albumMotionBytes by remember { mutableStateOf<ByteArray?>(null) }
    var albumMotionPath by remember { mutableStateOf<String?>(null) }
    var offlineArtistSel by remember { mutableStateOf<String?>(null) }
    var offlinePlaylistSel by remember { mutableStateOf<String?>(null) }
    var cloudPlaylistSel by remember { mutableStateOf<String?>(null) }
    var playerReturn by remember { mutableStateOf("library") }
    var crashReport by remember { mutableStateOf<String?>(null) }
    var bridge by remember { mutableStateOf<FtpBridge?>(null) }
    var bridgePort by remember { mutableIntStateOf(8765) }
    var offlineSongs by remember { mutableStateOf<List<RemoteSong>>(emptyList()) }
    var downloadProgress by remember { mutableStateOf<String?>(null) }
    var songs by remember { mutableStateOf<List<RemoteSong>>(emptyList()) }
    var localSongs by remember { mutableStateOf<List<RemoteSong>>(emptyList()) }
    var playbackQueue by remember { mutableStateOf<List<RemoteSong>>(emptyList()) }
    var queueIndex by remember { mutableIntStateOf(-1) }
    var shuffleEnabled by remember { mutableStateOf(prefs.getBoolean("shuffle", false)) }
    var repeatMode by remember { mutableStateOf(prefs.getString("repeatMode", "off") ?: "off") }
    var trackMenuPath by remember { mutableStateOf<String?>(null) }
    var showTopPlayerMenu by remember { mutableStateOf(false) }
    var showTrackActionsMenu by remember { mutableStateOf(false) }
    
    var showSongDetails by remember { mutableStateOf(false) }
    var showExitConfirmation by remember { mutableStateOf(false) }
    // Keep Cast error dialog state as an explicit State holder. This avoids a delegated getter in the dialog composition path.
    val showCastErrorState = remember { mutableStateOf<String?>(null) }
    var pendingCastUrl by remember { mutableStateOf<String?>(null) }
    var pendingCastSong by remember { mutableStateOf<RemoteSong?>(null) }
    var castBridge by remember { mutableStateOf<FtpBridge?>(null) }
    var castSession by remember { mutableStateOf<CastSession?>(null) }
    var castRouteButton by remember { mutableStateOf<MediaRouteButton?>(null) }
    var castSongRequest by remember { mutableStateOf<RemoteSong?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var playlistNames by remember {
        mutableStateOf<Set<String>>(
            prefs.getStringSet("playlistNames", setOf("My Playlist"))?.toSet() ?: setOf("My Playlist")
        )
    }
    var playlistTracks by remember {
        mutableStateOf<Map<String, Set<String>>>(
            playlistNames.associateWith { name ->
                prefs.getStringSet("playlist_${name}", emptySet<String>())?.toSet() ?: emptySet()
            }
        )
    }
    var selected by remember { mutableStateOf<RemoteSong?>(null) }
    var screen by remember { mutableStateOf("library") }
    var settings by remember { mutableStateOf(savedProfiles.isEmpty()) }
    var status by remember { mutableStateOf("Enter your router FTP details") }
    var ftpStatus by remember { mutableStateOf("Not connected") }
    var busy by remember { mutableStateOf(false) }
    fun saveCurrentProfile(): Boolean {
        val cleanName = profileName.trim()
        val cleanHost = host.trim()
        val portNumber = port.trim().toIntOrNull()
        if (cleanName.isBlank()) { status = "Enter a connection name"; return false }
        if (cleanHost.isBlank()) { status = "Enter a server IP address or hostname"; return false }
        if (portNumber == null || portNumber !in 1..65535) { status = "Enter a valid port (1–65535)"; return false }
        val existingIndex = if (editingProfileId != null) savedProfiles.indexOfFirst { it.id == editingProfileId }
            else savedProfiles.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
        val duplicate = savedProfiles.firstOrNull { it.name.equals(cleanName, ignoreCase = true) && it.id != savedProfiles.getOrNull(existingIndex)?.id }
        if (duplicate != null) { status = "A connection named '$cleanName' already exists"; return false }
        val existingId = savedProfiles.getOrNull(existingIndex)?.id ?: java.util.UUID.randomUUID().toString()
        val profile = RouterTunesProfile(existingId, cleanName, cleanHost, portNumber, username.trim(), password, root.trim().ifBlank { "/" })
        if (existingIndex >= 0) savedProfiles[existingIndex] = profile else savedProfiles.add(profile)
        RouterTunesProfileStore.save(prefs, savedProfiles)
        profileName = cleanName
        editingProfileId = existingId
        prefs.edit().putString("profileName", cleanName).apply()
        status = "$cleanName connection saved securely on this device"
        return true
    }

    fun selectProfile(profile: RouterTunesProfile) {
        profileName = profile.name
        editingProfileId = profile.id
        host = profile.host
        port = profile.port.toString()
        username = profile.username
        password = profile.password
        root = profile.root
        prefs.edit().putString("profileName", profile.name).apply()
        status = "${profile.name} selected"
    }
    var playing by remember { mutableStateOf(false) }
    var playbackEnded by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var showQuality by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var crossfadeEnabled by remember { mutableStateOf(prefs.getBoolean("crossfade", false)) }
    var audioQuality by remember { mutableStateOf(AudioQualityInfo()) }
    var albumArtCache by remember { mutableStateOf<Map<String, android.graphics.Bitmap>>(emptyMap()) }
    var libraryTab by remember { mutableStateOf("Songs") }
    var offlineCategory by remember { mutableStateOf("Songs") }
    // Keep library scroll state alive while the album detail screen is shown.
    val libraryGridState = rememberLazyGridState()
    val libraryListState = rememberLazyListState()
    var selectedAlbumFolder by remember { mutableStateOf<String?>(null) }
    var lyricsText by remember { mutableStateOf("") }
    var artwork by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var animatedArtworkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var animatedArtworkPath by remember { mutableStateOf<String?>(null) }
    var artworkDisplayMode by remember {
        mutableIntStateOf(
            prefs.getInt("artworkDisplayMode", if (prefs.getBoolean("artworkZoomed", false)) 1 else 0).coerceIn(0, 1)
        )
    }
    val artworkZoomed = artworkDisplayMode == 1
    val animatedArtworkEnabled = true // Always enable animated artwork when available
    var timedLyrics by remember { mutableStateOf<List<TimedLyricLine>>(emptyList()) }
    var timedWords by remember { mutableStateOf<List<TimedWord>>(emptyList()) }
    var pronunciationLyrics by remember { mutableStateOf<List<TimedLyricLine>>(emptyList()) }
    var pronunciationWords by remember { mutableStateOf<List<TimedWord>>(emptyList()) }
    var lyricDisplayMode by remember {
        mutableIntStateOf(
            prefs.getInt("lyricDisplayMode", if (prefs.getBoolean("pronunciationEnabled", true)) 2 else 0).coerceIn(0, 2)
        )
    }
    var wordByWordLyrics by remember { mutableStateOf(prefs.getBoolean("wordByWordLyrics", true)) }
    var hasLyrics by remember { mutableStateOf(false) }
    var lyricsImportTargetPath by remember { mutableStateOf<String?>(null) }
    var likedPaths by remember { mutableStateOf(prefs.getStringSet("liked", emptySet())?.toSet() ?: emptySet()) }
    val scope = rememberCoroutineScope()

    fun selectSdCardStorage() {
        scope.launch {
            val available = withContext(Dispatchers.IO) {
                store.isSdCardAvailable()
            }
            sdCardAvailable = available

            if (available) {
                offlineStorage = STORAGE_SD_CARD
                prefs.edit().putString(PREF_OFFLINE_STORAGE, STORAGE_SD_CARD).apply()
                status = "New offline downloads will use the SD card"
            } else {
                status = "No writable SD card detected. Insert or remount it first."
            }
            storageMessage = status
        }
    }

    fun refreshSdCardAvailability() {
        scope.launch {
            val available = withContext(Dispatchers.IO) {
                store.isSdCardAvailable()
            }
            sdCardAvailable = available
            storageMessage = if (available) {
                "SD card detected and writable"
            } else {
                "No writable SD card detected"
            }
        }
    }

    LaunchedEffect(settings) {
        if (settings) {
            sdCardAvailable = withContext(Dispatchers.IO) {
                store.isSdCardAvailable()
            }
        }
    }

    LaunchedEffect(offlineStorage, offlineTracks) {
        tracksNeedMigration = false

        tracksNeedMigration = withContext(Dispatchers.IO) {
            val offlineTargetDir = store.storageDir(offlineStorage)
            val targetPrefix = offlineTargetDir?.absolutePath
                ?.trimEnd(java.io.File.separatorChar)
                ?.plus(java.io.File.separator)

            offlineTracks.any { track ->
                targetPrefix == null ||
                    !java.io.File(track.audioPath).absolutePath.startsWith(targetPrefix)
            }
        }
    }


    LaunchedEffect(screen, artwork, albumHero, selected?.path) {
        val paletteArtwork = if (screen == "album") albumHero ?: artwork else artwork ?: albumHero
        val palette = withContext(Dispatchers.Default) { albumPalette(paletteArtwork) }
        Bg = palette.background
        CardBg = palette.surface
        Pink = palette.accent
    }
    SideEffect {
        (ctx as? MainActivity)?.window?.let { window ->
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false
        }
    }

    fun rebuildSongs() { songs = cloudSongs + localSongs }
    fun applyOfflineTracks(list: List<OfflineTrack>, persist: Boolean = true) {
        offlineTracks = list
        offlineSongs = list.map { store.toSong(it) }
        if (persist) store.saveTracks(list)
    }
    fun migrateOfflineLibrary() {
        if (storageBusy) return
        if (playing) {
            status = "Pause playback before moving offline downloads"
            storageMessage = status
            return
        }

        val targetStorage = offlineStorage
        val previousTracks = offlineTracks

        storageBusy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    if (targetStorage == STORAGE_SD_CARD && !store.isSdCardAvailable()) {
                        null
                    } else {
                        store.migrateTracks(previousTracks, targetStorage)
                    }
                }

                if (result == null) {
                    sdCardAvailable = false
                    status = "Insert or remount the SD card before migrating downloads"
                    storageMessage = status
                    return@launch
                }

                if (targetStorage == STORAGE_SD_CARD) {
                    sdCardAvailable = true
                }

                if (result.success) {
                    val replacements = previousTracks.zip(result.tracks)
                        .associate { it.first.audioPath to it.second }

                    if (selected?.path?.startsWith("offline:") == true) {
                        player.stop()
                        playing = false
                        playbackEnded = false
                        val oldPath = selected?.path?.removePrefix("offline:")
                        selected = oldPath?.let(replacements::get)?.let { store.toSong(it) } ?: selected
                    }

                    playbackQueue = playbackQueue.map { queued ->
                        if (queued.path.startsWith("offline:")) {
                            replacements[queued.path.removePrefix("offline:")]?.let { store.toSong(it) } ?: queued
                        } else queued
                    }

                    applyOfflineTracks(result.tracks, persist = false)
                    status = result.message
                    storageMessage = result.message
                } else {
                    status = "Storage migration failed: ${result.message}"
                    storageMessage = status
                }
            } catch (error: Exception) {
                storageMessage = "Storage migration failed: ${error.localizedMessage ?: error.javaClass.simpleName}"
            } finally {
                storageBusy = false
            }
        }
    }
    fun trackFor(song: RemoteSong): OfflineTrack? =
        if (song.path.startsWith("offline:")) offlineTracks.firstOrNull { it.playerPath == song.path } else null
    // Likes and playlists use the router path, so a song stays liked/in its playlist whether it is
    // played from the router or from its offline copy.
    fun canonicalPath(song: RemoteSong): String =
        trackFor(song)?.remotePath?.takeIf { it.isNotBlank() } ?: song.path
    fun isLiked(song: RemoteSong): Boolean = canonicalPath(song) in likedPaths
    fun toggleLike(song: RemoteSong) {
        val key = canonicalPath(song)
        likedPaths = if (key in likedPaths) likedPaths - key else likedPaths + key
        prefs.edit().putStringSet("liked", likedPaths).apply()
    }
    fun savedOfflineFor(song: RemoteSong): OfflineTrack? =
        offlineTracks.firstOrNull { it.remotePath == song.path && (it.router.isBlank() || it.router == profileName) }
    fun artKeyOf(t: OfflineTrack): String = if (t.remotePath.isBlank()) t.audioPath else t.albumKey
    // Covers are small and the cache is capped, so a large library cannot exhaust memory.
    fun putAlbumArt(key: String, bmp: android.graphics.Bitmap) {
        var next = albumArtCache + (key to bmp)
        if (next.size > 220) {
            val drop = next.keys.take(next.size - 220)
            drop.forEach { coverTried.remove(it) }
            next = next - drop.toSet()
        }
        albumArtCache = next
    }
    suspend fun loadFolderCover(folder: String) {
        val b = bridge ?: return
        if (albumArtCache.containsKey(folder) || !coverTried.add(folder)) return
        val bytes = withContext(Dispatchers.IO) { b.fetchSidecars(folder, null, true).cover } ?: return
        val bmp = withContext(Dispatchers.Default) { decodeSampled(bytes, 360) } ?: return
        putAlbumArt(folder, bmp)
    }
    suspend fun loadOfflineArt(track: OfflineTrack) {
        val key = artKeyOf(track)
        if (offlineArt.containsKey(key) || !offlineArtTried.add(key)) return
        val bmp = withContext(Dispatchers.IO) { loadOfflineCover(store, track.audioPath, 360) } ?: return
        offlineArt = offlineArt + (key to bmp)
    }

    val localPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        // Document providers can block while resolving metadata, particularly for removable storage.
        // Resolve names on an I/O worker rather than blocking the Compose/UI thread.
        scope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    try {
                        ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) {}
                    val name = runCatching {
                        ctx.contentResolver.query(
                            uri,
                            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                            null,
                            null,
                            null
                        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: uri.lastPathSegment?.substringAfterLast('/')
                        ?: "Local audio"
                    RemoteSong(name, "local:${uri}", 0L, uri.toString())
                }
            }
            localSongs = (localSongs + added).distinctBy { it.localUri }
            rebuildSongs()
            prefs.edit().putStringSet("localUris", localSongs.mapNotNull { it.localUri }.toSet()).apply()
            status = "${added.size} local tracks added"
        }
    }
    val addLyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val targetPath = lyricsImportTargetPath
        if (uri != null && targetPath != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull().orEmpty()
                }
                if (imported.isNotBlank()) {
                    val looksLikeTtml = imported.contains("<tt", ignoreCase = true) ||
                        imported.contains("xmlns:tt", ignoreCase = true)
                    if (looksLikeTtml) {
                        val parsed = parseTtml(imported)
                        val words = parseTtmlWords(imported).ifEmpty { estimateTimedWords(parsed) }
                        val (pronunciationLines, pronunciationTimedWords) = transliterateLyrics(parsed, words)
                        hasLyrics = parsed.isNotEmpty()
                        if (hasLyrics) {
                            prefs.edit().putString("lyrics_override_ttml_$targetPath", imported).apply()
                            lyricsText = imported
                            timedLyrics = parsed
                            timedWords = words
                            pronunciationLyrics = pronunciationLines
                            pronunciationWords = pronunciationTimedWords
                        }
                        status = if (hasLyrics) "TTML lyrics added for this song" else "Could not read the selected TTML lyrics"
                    } else {
                        status = "Select a TTML or XML lyrics file"
                    }
                } else {
                    status = "Could not read the selected lyrics file"
                }
            }
        }
        lyricsImportTargetPath = null
    }

    fun scan() {
        if (busy) return
        if (!saveCurrentProfile()) return
        busy = true
        status = "Connecting to $profileName FTP and scanning…"
        ftpStatus = status
        scope.launch {
            try {
                val cfg = FtpConfig(host.trim(), port.toIntOrNull() ?: 21, username, password, root.trim().ifBlank { "/" })
                        // Stop any previous bridge, then choose a free loopback port. This avoids
                // EADDRINUSE if Android kept an earlier NanoHTTPD socket alive briefly.
                val oldBridge = bridge
                withContext(Dispatchers.IO) { oldBridge?.stop() }
                bridge = null
                val started = withContext(Dispatchers.IO) {
                    var result: Pair<FtpBridge, Int>? = null
                    var lastError: Exception? = null
                    for (candidatePort in 8765..8772) {
                        val candidate = FtpBridge(cfg, port = candidatePort)
                        try {
                            candidate.start(5000, false)
                            result = candidate to candidatePort
                            break
                        } catch (e: Exception) {
                            runCatching { candidate.stop() }
                            lastError = e
                        }
                    }
                    result ?: throw (lastError ?: IllegalStateException("Could not start local audio bridge"))
                }
                val newBridge = started.first
                bridge = newBridge
                bridgePort = started.second
                val result = withContext(Dispatchers.IO) { newBridge.scan() }
                cloudSongs = result
                rebuildSongs()
                albumArtCache = emptyMap()
                coverTried.clear()
                connectedHost = host.trim()
                prefs.edit().putString("profileName", profileName).apply()
                status = "${result.size} songs found"; ftpStatus = "Connected · FTP · ${result.size} tracks found"; settings = false
            } catch (e: Exception) { val message = e.localizedMessage ?: e.javaClass.simpleName; status = "FTP error: $message"; ftpStatus = "FTP error: $message"; bridge?.stop(); bridge = null; cloudSongs = emptyList(); rebuildSongs(); connectedHost = "" }
            finally { busy = false }
        }
    }

    LaunchedEffect(Unit) {
        // Restore saved local URIs without querying document/media providers on the UI thread.
        // Some Android 16 providers (or stale removable-storage URIs) can block inside query().
        // Show a safe fallback name immediately, then resolve display names on an IO worker.
        val savedLocalUris = prefs.getStringSet("localUris", emptySet()).orEmpty().toList()
        localSongs = savedLocalUris.map { raw ->
            val uri = Uri.parse(raw)
            val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "Local audio"
            RemoteSong(fallbackName, "local:$raw", 0L, raw)
        }
        rebuildSongs()

        scope.launch(Dispatchers.IO) {
            val namedLocalSongs = savedLocalUris.map { raw ->
                val uri = Uri.parse(raw)
                val name = runCatching {
                    ctx.contentResolver.query(
                        uri,
                        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment?.substringAfterLast('/')
                    ?: "Local audio"
                RemoteSong(name, "local:$raw", 0L, raw)
            }
            withContext(Dispatchers.Main) {
                localSongs = namedLocalSongs
                rebuildSongs()
            }
        }

        // File existence checks can traverse Android's emulated-storage/FUSE layer.
        // Keep that work off the startup coroutine so a slow or stale path cannot delay
        // the first screen or prevent the saved FTP profile from being scanned.
        scope.launch(Dispatchers.IO) {
            val savedTracks = runCatching { store.loadTracks() }.getOrElse {
                android.util.Log.e("RouterTunesStartup", "Could not restore offline index", it)
                emptyList()
            }
            withContext(Dispatchers.Main) {
                applyOfflineTracks(savedTracks, persist = false)
            }
        }

        val startupRecords = withContext(Dispatchers.IO) {
            val restoredBin = runCatching { store.loadBin() }.getOrElse {
                android.util.Log.e("RouterTunesStartup", "Could not restore recycle-bin index", it)
                emptyList()
            }
            val crashFile = java.io.File(ctx.filesDir, "last_crash.txt")
            val report = if (runCatching { crashFile.isFile }.getOrDefault(false)) {
                runCatching { crashFile.readText().take(4000) }.getOrNull().also {
                    runCatching { crashFile.delete() }
                }
            } else null
            restoredBin to report
        }
        binItems = startupRecords.first
        val report = startupRecords.second
        val fixedCastCrash = report?.contains("MediaRouteButton.showDialog") == true ||
            report?.contains("Activity must be a subclass of FragmentActivity") == true
        crashReport = report?.takeUnless { fixedCastCrash }
        if (savedProfiles.isNotEmpty()) {
            val activeProfile = savedProfiles.firstOrNull { it.name == profileName } ?: savedProfiles.first()
            selectProfile(activeProfile)
            scan()
        }
    }

    suspend fun downloadOne(b: FtpBridge, song: RemoteSong, label: String, includeMotion: Boolean): OfflineTrack {
        val folder = song.path.substringBeforeLast('/', "")
        val baseName = song.name.substringBeforeLast('.')
        // Keep the real (possibly non-Latin) title; only strip characters a file system rejects.
        val safe = song.name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_")
        val base = safe.substringBeforeLast('.').take(80).ifBlank { "track" }
        val ext = safe.substringAfterLast('.', "m4a")
        val dir = store.offlineDir()
        var destination = java.io.File(dir, "$base.$ext")
        if (destination.exists()) destination = java.io.File(dir, "${base}_${System.currentTimeMillis()}.$ext")
        val callback: (Long, Long) -> Unit = { done, total ->
            downloadProgress = if (total > 0) "Saving $label: ${songTitle(song)} ${done * 100 / total}%"
                else "Saving $label: ${songTitle(song)} ${done / 1048576} MB"
        }
        withContext(Dispatchers.IO) { b.downloadTo(song.path, destination, callback) }
        // TTML lyrics and artwork come from one extra FTP session and are saved beside the audio.
        val sidecars = withContext(Dispatchers.IO) {
            try { b.fetchSidecars(folder, baseName, true, includeMotion) } catch (_: Exception) { Sidecars() }
        }
        withContext(Dispatchers.IO) { store.saveSidecars(destination.absolutePath, sidecars) }
        val track = OfflineTrack(
            audioPath = destination.absolutePath,
            fileName = song.name,
            album = folder.substringAfterLast('/').ifBlank { "Saved offline" },
            artist = folder.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "Unknown artist" },
            router = profileName,
            remotePath = song.path,
            savedAt = System.currentTimeMillis()
        )
        applyOfflineTracks((offlineTracks + track).sortedBy { it.fileName.lowercase() })
        return track
    }

    fun downloadTracks(list: List<RemoteSong>) {
        val todo = list.filter { it.localUri == null && !it.path.startsWith("offline:") && savedOfflineFor(it) == null }
        if (todo.isEmpty()) { status = "Already saved offline"; return }
        if (downloadProgress != null) { status = "A download is already running"; return }
        val b = bridge ?: run { status = "Connect to your router first"; return }
        scope.launch {
            var ok = 0
            var failed = 0
            val motionFolders = HashSet<String>()
            try {
                todo.forEachIndexed { index, song ->
                    val label = "${index + 1}/${todo.size}"
                    downloadProgress = "Saving $label: ${songTitle(song)}"
                    val includeMotion = motionFolders.add(song.path.substringBeforeLast('/'))
                    try { downloadOne(b, song, label, includeMotion); ok++ } catch (e: Exception) { failed++ }
                }
            } finally { downloadProgress = null }
            status = if (failed == 0) "Saved $ok song(s) offline" else "Saved $ok, failed $failed"
        }
    }

    fun downloadTrack(song: RemoteSong) = downloadTracks(listOf(song))

    fun removeOfflineTracks(tracks: List<OfflineTrack>) {
        if (tracks.isEmpty()) return
        val paths = tracks.map { it.audioPath }.toSet()
        val current = selected
        if (current != null && current.path.startsWith("offline:") && current.path.removePrefix("offline:") in paths) {
            player.stop(); playing = false; playbackEnded = false; selected = null
            if (screen == "player" || screen == "lyrics" || screen == "queue") screen = "library"
            PlaybackNotificationService.stop(ctx)
        }
        playbackQueue = playbackQueue.filterNot { it.path.startsWith("offline:") && it.path.removePrefix("offline:") in paths }
        queueIndex = selected?.let { sel -> playbackQueue.indexOfFirst { it.path == sel.path } } ?: -1
        applyOfflineTracks(offlineTracks.filterNot { it.audioPath in paths })
        scope.launch(Dispatchers.IO) { tracks.forEach { store.deleteTrackFiles(it) } }
        status = if (tracks.size == 1) "Removed from offline" else "Removed ${tracks.size} songs from offline"
    }

    // ---- Recycle bin: "remove from cloud" moves files into a hidden folder on the router.
    fun requestCloudRemoveSong(song: RemoteSong) {
        cloudRemoveRequest = CloudRemoveRequest("song", song, null, songTitle(song), 1)
    }
    fun requestCloudRemoveAlbum(folder: String) {
        val count = cloudSongs.count { it.path.substringBeforeLast('/') == folder }
        cloudRemoveRequest = CloudRemoveRequest("album", null, folder, folder.substringAfterLast('/').ifBlank { "Album" }, count)
    }
    fun performCloudRemove(req: CloudRemoveRequest) {
        val b = bridge
        if (b == null) { status = "Connect to your router first"; return }
        scope.launch {
            status = "Moving to recycle bin…"
            val now = System.currentTimeMillis()
            val id = now.toString()
            val trashDir = b.trashRoot() + "/" + id
            val routerLabel = profileName
            val routerHost = connectedHost.ifBlank { host.trim() }
            val item: BinItem? = withContext(Dispatchers.IO) {
                if (req.kind == "song") {
                    val song = req.song ?: return@withContext null
                    val folder = song.path.substringBeforeLast('/', "")
                    val base = song.name.substringBeforeLast('.')
                    val sideNames = b.listFileNames(folder).filter { n ->
                        n.substringBeforeLast('.', "").equals(base, ignoreCase = true) &&
                                        n.substringAfterLast('.', "").lowercase() in setOf("ttml", "xml", "lrc")
                    }
                    val pairs = listOf(song.path to "$trashDir/${song.name}") + sideNames.map { "$folder/$it" to "$trashDir/$it" }
                    val moved = b.moveRemote(pairs)
                    if (moved.none { it.first == song.path }) null
                    else BinItem(id, "song", songTitle(song), routerLabel, routerHost, song.path, trashDir, moved, 1, now)
                } else {
                    val folder = req.folder ?: return@withContext null
                    val target = "$trashDir/${folder.substringAfterLast('/')}"
                    val moved = b.moveRemote(listOf(folder to target))
                    if (moved.isEmpty()) null
                    else BinItem(id, "album", req.title, routerLabel, routerHost, folder, trashDir, moved, req.count, now)
                }
            }
            if (item == null) { status = "Could not remove it from the router (check FTP write permission)"; return@launch }
            binItems = listOf(item) + binItems
            store.saveBin(binItems)
            if (req.kind == "song") {
                val removedPath = req.song?.path
                cloudSongs = cloudSongs.filterNot { it.path == removedPath }
            } else {
                val prefix = (req.folder ?: "").trimEnd('/') + "/"
                cloudSongs = cloudSongs.filterNot { it.path.startsWith(prefix) }
                if (screen == "album" && !albumOffline) { screen = "library"; selectedAlbumFolder = null }
            }
            rebuildSongs()
            status = "Moved to recycle bin"
        }
    }

    suspend fun purgeBinItem(item: BinItem): Boolean {
        val b = bridge ?: return false
        if (connectedHost != item.host) return false
        val gone = withContext(Dispatchers.IO) { b.deleteRemote(item.trashDir) || !b.folderExists(item.trashDir) }
        if (gone) {
            binItems = binItems.filterNot { it.id == item.id }
            store.saveBin(binItems)
        }
        return gone
    }

    suspend fun purgeExpiredBin() {
        if (!autoDeleteBin) return
        val now = System.currentTimeMillis()
        val expired = binItems.filter { now - it.deletedAt >= BIN_RETENTION_MS && it.host == connectedHost }
        for (item in expired) purgeBinItem(item)
    }

    fun restoreBinItem(item: BinItem) {
        val b = bridge
        if (b == null || connectedHost != item.host) { status = "Connect to ${item.routerName} first to restore this"; return }
        scope.launch {
            status = "Restoring…"
            val result: Pair<Boolean, Boolean> = withContext(Dispatchers.IO) {
                val moved = b.moveRemote(item.moves.map { it.second to it.first })
                val mainBack = moved.any { it.second == item.originalPath }
                val allBack = moved.size == item.moves.size
                if (mainBack && allBack) b.deleteRemote(item.trashDir)
                mainBack to allBack
            }
            if (!result.first) { status = "Could not restore it (the router may be busy)"; return@launch }
            binItems = binItems.filterNot { it.id == item.id }
            store.saveBin(binItems)
            status = "Restored ${item.name}"
            if (!busy) scan()
        }
    }

    fun restoreFromBin(item: BinItem) = restoreBinItem(item)

    suspend fun repairOfflineExtras() {
        val b = bridge ?: return
        val targets = offlineTracks.filter {
            it.remotePath.isNotBlank() && it.router == profileName && store.needsExtras(it.audioPath)
        }
        for (t in targets.take(40)) {
            val sc = withContext(Dispatchers.IO) {
                try {
                    b.fetchSidecars(t.remotePath.substringBeforeLast('/', ""), t.remotePath.substringAfterLast('/').substringBeforeLast('.'), true)
                } catch (_: Exception) { Sidecars() }
            }
            if (sc.success) {
                withContext(Dispatchers.IO) { store.saveSidecars(t.audioPath, sc) }
            }
        }
    }

    LaunchedEffect(bridge, autoDeleteBin, connectedHost) {
        if (bridge == null || connectedHost.isBlank()) return@LaunchedEffect
        delay(2500)
        repairOfflineExtras()
        while (true) {
            purgeExpiredBin()
            delay(600_000)
        }
    }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); binNow = System.currentTimeMillis() }
    }

    fun startSong(song: RemoteSong) {
        playbackEnded = false
        if (castSession?.isConnected == true) {
            if (screen == "library" || screen == "album") playerReturn = screen
            selected = song
            position = 0L
            duration = 0L
            screen = "player"
            castSongRequest = song
            return
        }
        if (screen == "library" || screen == "album") playerReturn = screen
        selected = song; position = 0L; duration = 0L; playing = false; screen = "player"
        try {
            player.stop()
            val mediaUri = if (song.localUri != null) Uri.parse(song.localUri) else {
                val path = URLEncoder.encode(song.path, StandardCharsets.UTF_8.name())
                Uri.parse("http://127.0.0.1:$bridgePort/stream?path=$path")
            }
            val media = Media(vlc, mediaUri)
            media.addOption(":network-caching=5000"); media.addOption(":no-video")
            player.media = media
            media.release()
            player.volume = if (crossfadeEnabled) 0 else 100
            player.play()
            if (crossfadeEnabled) {
                scope.launch { for (v in 0..100 step 5) { player.volume = v; delay(35) } }
            }
            status = "Opening ${song.name}"
            PlaybackNotificationService.start(ctx, songTitle(song), if (song.localUri != null) "On this device" else song.path.substringBeforeLast('/').substringAfterLast('/').ifBlank { "RouterTunes Library" })
        } catch (e: Exception) { status = "Playback error: ${e.message}" }
    }

    fun play(index: Int) {
        if (index !in songs.indices) return
        playbackQueue = songs
        queueIndex = index
        startSong(songs[index])
    }

    fun playFromList(list: List<RemoteSong>, index: Int) {
        if (index !in list.indices) return
        playbackQueue = list
        queueIndex = index
        startSong(list[index])
    }

    fun enqueue(song: RemoteSong, next: Boolean = false) {
        if (playbackQueue.isEmpty()) {
            playbackQueue = listOf(song); queueIndex = -1
            return
        }
        if (next) {
            val insertAt = (queueIndex + 1).coerceIn(0, playbackQueue.size)
            playbackQueue = playbackQueue.toMutableList().apply { add(insertAt, song) }
        } else {
            playbackQueue = playbackQueue + song
        }
        status = if (next) "Added to play next" else "Added to queue"
    }

    fun persistPlaylists(updatedNames: Set<String>, updatedTracks: Map<String, Set<String>>) {
        playlistNames = updatedNames
        playlistTracks = updatedTracks
        val editor = prefs.edit().putStringSet("playlistNames", updatedNames)
        updatedNames.forEach { name -> editor.putStringSet("playlist_${name}", updatedTracks[name] ?: emptySet()) }
        editor.apply()
    }

    fun addSongToPlaylist(name: String, song: RemoteSong) {
        val names = playlistNames + name
        val tracks = playlistTracks.toMutableMap()
        tracks[name] = (tracks[name] ?: emptySet()) + canonicalPath(song)
        persistPlaylists(names, tracks)
    }

    fun removeSongFromPlaylists(song: RemoteSong) {
        val tracks = playlistTracks.mapValues { (_, paths) -> paths - canonicalPath(song) }
        persistPlaylists(playlistNames, tracks)
    }

    fun setPlayback(shouldPlay: Boolean) {
        val remote = castSession?.takeIf { it.isConnected }?.remoteMediaClient
        if (remote != null) {
            if (shouldPlay) remote.play() else remote.pause()
            return
        }
        if (shouldPlay) {
            if (playbackEnded) {
                selected?.let { startSong(it) } ?: player.play()
            } else {
                player.play()
            }
        } else {
            player.pause()
        }
    }

    fun seekTo(target: Long) {
        val remote = castSession?.takeIf { it.isConnected }?.remoteMediaClient
        if (remote != null) remote.seek(target) else player.time = target
        position = target
    }

    fun loadCastMedia(session: CastSession, url: String, song: RemoteSong) {
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
            putString(MediaMetadata.KEY_TITLE, songTitle(song))
            putString(MediaMetadata.KEY_ARTIST, trackFor(song)?.artist ?: song.path.substringBeforeLast('/').substringAfterLast('/'))
            trackFor(song)?.album?.let { putString(MediaMetadata.KEY_ALBUM_TITLE, it) }
        }
        val mime = when (song.name.substringAfterLast('.', "").lowercase()) {
            "mp3" -> "audio/mpeg"
            "m4a", "mp4", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            else -> "application/octet-stream"
        }
        val remote = session.remoteMediaClient
        if (remote == null) {
            showCastErrorState.value = "The Cast device connected without a media client."
            return
        }
        remote.load(
            MediaLoadRequestData.Builder()
                .setMediaInfo(MediaInfo.Builder(url)
                    .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                    .setContentType(mime)
                    .setMetadata(metadata)
                    .build())
                .setAutoplay(true)
                .build()
        ).setResultCallback { result ->
            if (!result.status.isSuccess) {
                showCastErrorState.value = "The Cast device could not load this track (error ${result.status.statusCode})."
            } else {
                player.pause()
                playing = false
                status = "Casting ${songTitle(song)}"
            }
        }
    }

    suspend fun startCastStream(session: CastSession, song: RemoteSong) {
        if (song.localUri == null && (host.isBlank() || username.isBlank())) {
            showCastErrorState.value = "Connect to your FTP music library before casting."
            return
        }
        try {
            val oldCastBridge = castBridge
            withContext(Dispatchers.IO) { oldCastBridge?.stop() }
            val cfg = FtpConfig(host.trim(), port.toIntOrNull() ?: 21, username, password, root.trim().ifBlank { "/" })
            val token = java.util.UUID.randomUUID().toString().replace("-", "")
            val localUri = song.localUri?.let { Uri.parse(it) }
            val localSize = if (localUri == null) -1L else withContext(Dispatchers.IO) {
                if (localUri.scheme == "file") localUri.path?.let { java.io.File(it).length() } ?: -1L
                else {
                    val querySize = runCatching {
                        ctx.contentResolver.query(
                            localUri,
                            arrayOf(android.provider.OpenableColumns.SIZE),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            val index = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (cursor.moveToFirst() && index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else -1L
                        } ?: -1L
                    }.getOrDefault(-1L)
                    if (querySize >= 0L) querySize else runCatching {
                        ctx.contentResolver.openAssetFileDescriptor(localUri, "r")?.use { it.length } ?: -1L
                    }.getOrDefault(-1L)
                }
            }
            val localStream = localUri?.let { uri ->
                { offset: Long ->
                    val input = ctx.contentResolver.openInputStream(uri)
                        ?: error("Could not open the selected audio file")
                    var remaining = offset
                    while (remaining > 0) {
                        val skipped = input.skip(remaining)
                        if (skipped > 0) remaining -= skipped
                        else if (input.read() >= 0) remaining--
                        else {
                            input.close()
                            error("Could not seek to the requested audio position")
                        }
                    }
                    input
                }
            }
            var server: FtpBridge? = null
            var serverPort = 8766
            var lastStartError: Exception? = null
            for (candidatePort in 8766..8775) {
                val candidate = FtpBridge(
                    cfg,
                    bindAddress = "0.0.0.0",
                    port = candidatePort,
                    accessToken = token,
                    streamFactory = localStream,
                    streamSize = localSize
                )
                try {
                    withContext(Dispatchers.IO) { candidate.start(5000, false) }
                    server = candidate
                    serverPort = candidatePort
                    break
                } catch (e: Exception) {
                    lastStartError = e
                    runCatching { candidate.stop() }
                }
            }
            val startedServer = server ?: throw (lastStartError ?: IllegalStateException("Could not start the Cast stream server"))
            castBridge = startedServer
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList()
                ?.filterNot { it.name.startsWith("tun") || it.name.startsWith("tap") ||
                    it.name.startsWith("zt") || it.name.contains("tailscale", true) }
                ?.sortedBy { if (it.name.startsWith("wlan") || it.name.contains("wifi", true)) 0 else 1 }
            val ip = interfaces
                ?.flatMap { it.inetAddresses.toList() }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
                ?: error("Could not find this phone's Wi-Fi IPv4 address")
            val castPath = if (localUri != null) song.name else song.path
            val encodedPath = URLEncoder.encode(castPath, StandardCharsets.UTF_8.name())
            val url = "http://$ip:$serverPort/stream?path=$encodedPath&token=$token"
            pendingCastUrl = url
            pendingCastSong = song
            castSession = session
            loadCastMedia(session, url, song)
        } catch (e: Exception) {
            withContext(Dispatchers.IO) { castBridge?.stop() }
            castBridge = null
            pendingCastUrl = null
            pendingCastSong = null
            showCastErrorState.value = "Could not prepare casting: ${e.message ?: "Unknown error"}"
        }
    }

    fun openCastPicker() {
        val button = castRouteButton
        if (button == null) {
            showCastErrorState.value = "The Cast button is not ready yet. Reopen the player and try again."
            return
        }
        selected?.let { pendingCastSong = it }
        button.performClick()
    }

    LaunchedEffect(castSongRequest) {
        val song = castSongRequest ?: return@LaunchedEffect
        val activeSession = castSession?.takeIf { it.isConnected }
        if (activeSession != null && selected?.path == song.path) {
            startCastStream(activeSession, song)
        }
        castSongRequest = null
    }

    fun playQueueTrack(index: Int) {
        if (index !in playbackQueue.indices) return
        queueIndex = index
        val song = playbackQueue[index]
        val activeSession = castSession?.takeIf { it.isConnected }
        if (activeSession != null) {
            playbackEnded = false
            selected = song
            position = 0L
            duration = 0L
            scope.launch { startCastStream(activeSession, song) }
        } else startSong(song)
    }

    fun nextTrack(manual: Boolean = true) {
        if (playbackQueue.isEmpty()) return
        if (!manual && repeatMode == "one" && selected != null) {
            if (queueIndex >= 0) playQueueTrack(queueIndex) else startSong(selected!!)
            return
        }
        val nextIndex = when {
            shuffleEnabled && playbackQueue.size > 1 -> {
                val candidates = playbackQueue.indices.filter { it != queueIndex }
                candidates.random()
            }
            queueIndex < playbackQueue.lastIndex -> queueIndex + 1
            repeatMode == "all" -> 0
            else -> -1
        }
        if (nextIndex >= 0) {
            playQueueTrack(nextIndex)
        } else {
            playing = false
            val remote = castSession?.takeIf { it.isConnected }?.remoteMediaClient
            if (remote != null) remote.stop() else PlaybackNotificationService.stop(ctx)
        }
    }

    fun previousTrack() {
        if (castSession?.isConnected == true) {
            if (position > 3000L) seekTo(0L)
            else {
                val previous = if (queueIndex > 0) queueIndex - 1
                    else if (repeatMode == "all") playbackQueue.lastIndex else -1
                if (previous >= 0) playQueueTrack(previous)
                else showCastErrorState.value = "There is no previous track in the cast queue."
            }
            return
        }
        if (player.time > 3000L) { player.time = 0L; position = 0L; return }
        if (playbackQueue.isEmpty()) return
        val prev = if (queueIndex > 0) queueIndex - 1 else if (repeatMode == "all") playbackQueue.lastIndex else -1
        if (prev >= 0) { queueIndex = prev; startSong(playbackQueue[prev]) }
    }


    suspend fun readQualityDetails(song: RemoteSong): AudioQualityInfo = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(song.path, StandardCharsets.UTF_8.name())
        val streamUrl = "http://127.0.0.1:$bridgePort/stream?path=$encoded"
        val source = if (song.localUri == null) "Original FTP file" else "Original device file"
        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        var audioFormat: MediaFormat? = null
        var mimeFromRetriever: String? = null
        var bitrateFromRetriever: String? = null
        var durationFromRetriever: String? = null
        try {
            try {
                if (song.localUri != null) extractor.setDataSource(ctx, Uri.parse(song.localUri), null)
                else extractor.setDataSource(streamUrl, emptyMap())
                for (index in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(index)
                    if (format.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                        audioFormat = format
                        break
                    }
                }
            } catch (_: Exception) {
                audioFormat = null
            }
            try {
                if (song.localUri != null) retriever.setDataSource(ctx, Uri.parse(song.localUri))
                else retriever.setDataSource(streamUrl, emptyMap())
                mimeFromRetriever = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                bitrateFromRetriever = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                durationFromRetriever = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            } catch (_: Exception) {
                mimeFromRetriever = null
            }

            val mime = audioFormat?.getString(MediaFormat.KEY_MIME) ?: mimeFromRetriever.orEmpty()
            val extension = song.name.substringAfterLast('.', "").lowercase()
            val alacCookie = alacProperties(audioFormat)
            val isAlac = mime.contains("alac", true) || extension == "alac" || alacCookie != null
            val isLossless = isAlac || extension in setOf("flac", "wav", "wave", "aif", "aiff")
            val codec = when {
                isAlac -> "Apple Lossless (ALAC)"
                extension == "flac" || mime.contains("flac", true) -> "FLAC"
                extension in setOf("wav", "wave") -> "PCM/WAVE"
                extension in setOf("aif", "aiff") -> "PCM/AIFF"
                mime == "audio/mp4" -> "M4A container (codec not exposed)"
                mime.isNotBlank() -> mime
                else -> "Unavailable"
            }
            val bitRate = audioFormat?.let {
                if (it.containsKey(MediaFormat.KEY_BIT_RATE)) runCatching { it.getInteger(MediaFormat.KEY_BIT_RATE) }.getOrNull()
                else null
            }?.takeIf { it > 0 }?.let { "${it / 1000} kbps" }
                ?: bitrateFromRetriever?.toLongOrNull()?.takeIf { it > 0 }?.let { "${it / 1000} kbps" }
                ?: "Unavailable"
            val duration = durationFromRetriever?.toLongOrNull()?.takeIf { it > 0 }?.let(::clock) ?: "Unavailable"
            val bitDepth = audioFormat?.let {
                if (it.containsKey("bits-per-sample")) runCatching { it.getInteger("bits-per-sample") }.getOrNull()
                else null
            }?.takeIf { it > 0 } ?: alacCookie?.bitDepth
            val sampleRate = audioFormat?.let {
                if (it.containsKey(MediaFormat.KEY_SAMPLE_RATE)) runCatching { it.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrNull()
                else null
            }?.takeIf { it > 0 } ?: alacCookie?.sampleRateHz
            AudioQualityInfo(codec, bitRate, duration, bitDepth, sampleRate, source, isLossless)
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    LaunchedEffect(selected, bridge) {
        val song = selected ?: return@LaunchedEffect
        val activeBridge = bridge
        lyricsText = ""
        timedLyrics = emptyList()
        timedWords = emptyList()
        pronunciationLyrics = emptyList()
        pronunciationWords = emptyList()
        hasLyrics = false
        artwork = null
        animatedArtworkBytes = null
        animatedArtworkPath = null
        audioQuality = AudioQualityInfo()
        withContext(Dispatchers.IO) {
            val folder = song.path.substringBeforeLast('/', "")
            val manualTtml = prefs.getString("lyrics_override_ttml_${song.path}", null)
            var ttmlText = manualTtml.orEmpty()
            var motionBytes: ByteArray? = null
            var motionPath: String? = null
            var cover: android.graphics.Bitmap? = null
            if (song.localUri == null && activeBridge != null) {
                // One FTP session finds TTML, artwork and animated artwork for this exact track.
                val found = activeBridge.fetchSidecars(folder, song.name.substringBeforeLast('.'), true, true)
                if (manualTtml == null) ttmlText = found.ttml?.toString(Charsets.UTF_8).orEmpty()
                motionBytes = found.motion
                motionPath = found.motionName?.let { "$folder/$it" }
                cover = found.cover?.let { decodeSampled(it, 1600) }
            } else if (song.localUri != null) {
                val offlineFile = if (song.path.startsWith("offline:")) java.io.File(song.path.removePrefix("offline:")) else null
                val metaDir = offlineFile?.let { store.metaDir(it.absolutePath) }
                val savedTtml = metaDir?.let { java.io.File(it, "lyrics.ttml") }?.takeIf { it.isFile }?.readText(Charsets.UTF_8)
                if (manualTtml == null) ttmlText = savedTtml.orEmpty()
                if (offlineFile != null) {
                    cover = loadOfflineCover(store, offlineFile.absolutePath, 1600)
                    val savedMotion = store.loadMotion(offlineFile.absolutePath)
                    motionBytes = savedMotion?.bytes
                    motionPath = savedMotion?.uri
                } else {
                    try {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(ctx, Uri.parse(song.localUri))
                        val embedded = retriever.embeddedPicture
                        if (embedded != null) cover = decodeSampled(embedded, 1600)
                        retriever.release()
                    } catch (_: Exception) {}
                }
            }
            val ttmlLines = parseTtml(ttmlText)
            val hasTtml = ttmlLines.isNotEmpty()
            val ttmlWords = if (hasTtml) parseTtmlWords(ttmlText) else emptyList()
            val finalTimedWords = ttmlWords.ifEmpty { estimateTimedWords(ttmlLines) }
            val (pronunciationLines, pronunciationTimedWords) = transliterateLyrics(ttmlLines, finalTimedWords)
            val finalCover = cover ?: albumArtCache[folder]
            withContext(Dispatchers.Main) {
                lyricsText = if (hasTtml) ttmlText else ""
                timedLyrics = ttmlLines
                timedWords = finalTimedWords
                pronunciationLyrics = pronunciationLines
                pronunciationWords = pronunciationTimedWords
                hasLyrics = hasTtml
                animatedArtworkBytes = motionBytes
                animatedArtworkPath = motionPath
                artwork = finalCover
                PlaybackNotificationService.update(
                    ctx, songTitle(song),
                    if (song.localUri != null) "On this device" else folder.substringAfterLast('/').ifBlank { "RouterTunes Library" },
                    playing, position, duration, finalCover
                )
            }
            val details = readQualityDetails(song)
            withContext(Dispatchers.Main) { audioQuality = details }
        }
    }

    // Album detail: hero artwork and optional animated artwork, from the router or from the saved offline copy.
    LaunchedEffect(selectedAlbumFolder, screen, bridge, albumOffline) {
        val folder = selectedAlbumFolder
        if (screen != "album" || folder == null) return@LaunchedEffect
        albumHero = null
        albumMotionBytes = null
        albumMotionPath = null
        if (albumOffline) {
            val albumTracks = offlineTracks.filter { it.albumKey == folder }
            val first = albumTracks.firstOrNull() ?: return@LaunchedEffect
            albumHero = withContext(Dispatchers.IO) { loadOfflineCover(store, first.audioPath, 1000) }
            var motion = withContext(Dispatchers.IO) {
                albumTracks.firstNotNullOfOrNull { store.loadMotion(it.audioPath) }
            }
            if (motion == null && bridge != null && first.router == profileName && first.remotePath.isNotBlank()) {
                val remoteFolder = first.remotePath.substringBeforeLast('/')
                val found = withContext(Dispatchers.IO) { bridge?.fetchSidecars(remoteFolder, null, false, true) }
                if (found != null) {
                    if (found.motion != null) {
                        withContext(Dispatchers.IO) { store.saveSidecars(first.audioPath, found) }
                        motion = withContext(Dispatchers.IO) { store.loadMotion(first.audioPath) }
                    }
                }
            }
            albumMotionBytes = motion?.bytes
            albumMotionPath = motion?.uri
        } else {
            val activeBridge = bridge ?: return@LaunchedEffect
            val found = withContext(Dispatchers.IO) { activeBridge.fetchSidecars(folder, null, true, true) }
            albumMotionBytes = found.motion
            albumMotionPath = found.motionName?.let { "$folder/$it" }
            albumHero = found.cover?.let { bytes -> withContext(Dispatchers.Default) { decodeSampled(bytes, 1000) } }
        }
    }

    DisposableEffect(Unit) {
        val castContext = runCatching { CastContext.getSharedInstance(ctx) }.getOrNull()
        val listener = object : SessionManagerListener<CastSession> {
            override fun onSessionStarted(session: CastSession, sessionId: String) {
                castSession = session
                val song = pendingCastSong ?: selected
                if (song == null) {
                    showCastErrorState.value = "Choose a song before connecting to a Cast device."
                    return
                }
                val url = pendingCastUrl
                if (url != null) loadCastMedia(session, url, song)
                else scope.launch { startCastStream(session, song) }
            }
            override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) { castSession = session }
            override fun onSessionStarting(session: CastSession) {}
            override fun onSessionStartFailed(session: CastSession, error: Int) {
                showCastErrorState.value = "The Cast session could not start (error $error)."
                castSession = null
                playing = false
                val oldBridge = castBridge
                castBridge = null
                pendingCastUrl = null
                pendingCastSong = null
                scope.launch(Dispatchers.IO) { oldBridge?.stop() }
            }
            override fun onSessionEnding(session: CastSession) {}
            override fun onSessionEnded(session: CastSession, error: Int) {
                castSession = null
                playing = false
                pendingCastUrl = null
                pendingCastSong = null
                val oldBridge = castBridge
                castBridge = null
                scope.launch(Dispatchers.IO) { oldBridge?.stop() }
            }
            override fun onSessionResuming(session: CastSession, sessionId: String) {}
            override fun onSessionResumeFailed(session: CastSession, error: Int) {}
            override fun onSessionSuspended(session: CastSession, reason: Int) {}
        }
        castContext?.sessionManager?.addSessionManagerListener(listener, CastSession::class.java)
        onDispose {
            castContext?.sessionManager?.removeSessionManagerListener(listener, CastSession::class.java)
            castSession = null
            val active = castBridge
            castBridge = null
            pendingCastUrl = null
            pendingCastSong = null
            if (active != null) Thread { runCatching { active.stop() } }.start()
        }
    }

    DisposableEffect(bridge) {
        val active = bridge
        // NanoHTTPD.stop() joins its server thread; never do that on the UI thread.
        onDispose { if (active != null) Thread { runCatching { active.stop() } }.start() }
    }

    val offlineDetailOpen = libraryTab == "Offline" &&
        (offlineArtistSel != null || offlinePlaylistSel != null || offlineCategory == "Bin")
    val offlineRootOpen = screen == "library" &&
        libraryTab == "Offline" && !settings && !offlineDetailOpen

    BackHandler(
        enabled = screen != "library" || settings || offlineDetailOpen || offlineRootOpen
    ) {
        when {
            showExitConfirmation -> showExitConfirmation = false
            settings -> settings = false
            screen == "lyrics" -> screen = "player"
            screen == "queue" -> screen = "player"
            screen == "album" -> { screen = "library"; selectedAlbumFolder = null }
            screen == "player" -> {
                val target = if (playerReturn == "album" && selectedAlbumFolder != null) "album" else "library"
                screen = target
            }
            offlineArtistSel != null -> offlineArtistSel = null
            offlinePlaylistSel != null -> offlinePlaylistSel = null
            offlineCategory == "Bin" -> offlineCategory = "Songs"
            offlineRootOpen -> showExitConfirmation = true
            else -> settings = false
        }
    }

    DisposableEffect(Unit) {
        PlaybackNotificationService.actionHandler = { action ->
            when {
                action == PlaybackNotificationService.ACTION_PLAY -> setPlayback(true)
                action == PlaybackNotificationService.ACTION_PAUSE -> setPlayback(false)
                action == PlaybackNotificationService.ACTION_NEXT -> nextTrack()
                action == PlaybackNotificationService.ACTION_PREVIOUS -> previousTrack()
                action.startsWith(PlaybackNotificationService.ACTION_SEEK + ":") -> {
                    val target = action.substringAfter(':').toLongOrNull() ?: 0L
                    seekTo(target)
                }
            }
        }
        player.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Playing -> { playing = true; status = "Playing" }
                MediaPlayer.Event.Paused -> { playing = false; status = "Paused" }
                MediaPlayer.Event.Stopped -> playing = false
                MediaPlayer.Event.EndReached -> {
                    playbackEnded = true
                    playing = false
                    nextTrack(manual = false)
                }
                MediaPlayer.Event.EncounteredError -> { playing = false; status = "Playback failed. Check FTP path, server and codec." }
            }
            // Only publish state-changing events. Stopped/EndReached are emitted during
            // normal track replacement and must not flash a false Play state in the shade.
            if (event.type == MediaPlayer.Event.Playing ||
                event.type == MediaPlayer.Event.Paused ||
                event.type == MediaPlayer.Event.EncounteredError) {
                selected?.let { song ->
                    PlaybackNotificationService.update(ctx, songTitle(song),
                        if (song.localUri != null) "On this device" else song.path.substringBeforeLast('/').substringAfterLast('/').ifBlank { "RouterTunes Library" },
                        playing, player.time.coerceAtLeast(0L), player.length.coerceAtLeast(0L), artwork)
                }
            }
        }
        onDispose { player.setEventListener(null); PlaybackNotificationService.actionHandler = null }
    }
    LaunchedEffect(Unit) {
        var sampledAt = android.os.SystemClock.elapsedRealtime()
        var sampledPosition = 0L
        var lastNotificationUpdate = 0L
        while (true) {
            if (playing) {
                withFrameNanos { }
            } else {
                delay(250)
            }

            val now = android.os.SystemClock.elapsedRealtime()
            val remote = castSession?.takeIf { it.isConnected }?.remoteMediaClient
            if (remote != null) {
                playing = remote.playerState == MediaStatus.PLAYER_STATE_PLAYING
                position = remote.approximateStreamPosition.coerceAtLeast(0L)
                duration = remote.streamDuration.coerceAtLeast(0L)
                if (now - lastNotificationUpdate >= 1000L) {
                    PlaybackNotificationService.updateProgress(ctx, playing, position, duration)
                    lastNotificationUpdate = now
                }
            } else if (playing) {
                if (now - sampledAt >= 16L) {
                    sampledPosition = player.time.coerceAtLeast(0L)
                    sampledAt = now
                    duration = player.length.coerceAtLeast(0L)
                }
                position = (sampledPosition + (now - sampledAt)).coerceAtMost(duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
                if (now - lastNotificationUpdate >= 1000L) {
                    PlaybackNotificationService.updateProgress(ctx, playing, position, duration)
                    lastNotificationUpdate = now
                }
            } else {
                sampledPosition = player.time.coerceAtLeast(0L)
                sampledAt = now
            }
        }
    }

    @Composable
    fun MiniPlayerBar() {
        val current = selected ?: return
        val miniArt = artwork ?: albumArtCache[current.path.substringBeforeLast('/')]
        Surface(
            shape = RoundedCornerShape(28.dp), color = CardBg.copy(alpha = .94f),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)
                .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(28.dp)).clickable {
                if (screen == "library" || screen == "album") playerReturn = screen
                screen = "player"
            }
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(6.dp))) {
                    if (miniArt != null) Image(miniArt.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    else Art(Modifier.fillMaxSize(), current.name.hashCode())
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(songTitle(current), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (playing) "Now playing" else "Paused", color = Grey, fontSize = 12.sp)
                }
                IconButton(onClick = { setPlayback(!playing) }) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = { nextTrack() }) { Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
            }
        }
    }


    @Composable
    fun ColumnScope.LibraryScreenContent() {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (libraryTab == "Offline") "${offlineTracks.size} saved songs" else "${songs.size} songs",
                        color = Grey, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { localPicker.launch(arrayOf("audio/*")) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text("Local files", fontSize = 12.sp)
                    }
                    TextButton(onClick = { scan() }, enabled = !busy, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text("Rescan", fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = searchQuery, onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(52.dp),
                    placeholder = { Text("Search your library", fontSize = 15.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = { if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Close, null) } },
                    singleLine = true, shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = CardBg, unfocusedContainerColor = CardBg,
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedLeadingIconColor = Grey, unfocusedLeadingIconColor = Grey,
                        focusedPlaceholderColor = Grey, unfocusedPlaceholderColor = Grey, cursorColor = Pink
                    )
                )
                if (libraryTab == "Songs" || libraryTab == "Liked") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = libraryTab == "Songs", onClick = { libraryTab = "Songs" }, label = { Text("All songs") })
                        FilterChip(selected = libraryTab == "Liked", onClick = { libraryTab = "Liked" }, label = { Text("Liked") })
                    }
                }
                val filtered = songs.filter {
                    val q = searchQuery.trim()
                    q.isEmpty() || it.name.contains(q, true) || it.path.contains(q, true)
                }
                val visibleSongs = if (libraryTab == "Liked") filtered.filter { isLiked(it) } else filtered
                if (libraryTab == "Albums") {
                    val albumFolders = filtered.groupBy { it.path.substringBeforeLast('/') }.toList()
                    LazyVerticalGrid(state = libraryGridState, columns = GridCells.Fixed(2), modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        gridItems(albumFolders, key = { it.first }) { (folder, tracks) ->
                            val cover = albumArtCache[folder]
                            if (cover == null) LaunchedEffect(folder, bridge) { loadFolderCover(folder) }
                            Column(Modifier.fillMaxWidth().clickable { albumOffline = false; selectedAlbumFolder = folder; screen = "album" }) {
                                Box(Modifier.fillMaxWidth().aspectRatio(1f).shadow(6.dp, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp))) {
                                    if (cover != null) Image(cover.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                    else Art(Modifier.fillMaxSize(), folder.hashCode())
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(folder.substringAfterLast('/').ifBlank { "Unknown album" }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(folder.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "${tracks.size} songs" }, color = Grey, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else if (libraryTab == "Offline") {
                    val offlinePairs = offlineTracks.zip(offlineSongs)
                    val oq = searchQuery.trim()
                    val visiblePairs = if (oq.isEmpty()) offlinePairs else offlinePairs.filter { (t, sg) ->
                        sg.name.contains(oq, true) || t.album.contains(oq, true) || t.artist.contains(oq, true)
                    }
                    val inBin = offlineCategory == "Bin"
                    val offlineBottom = if (selected != null) 8.dp else 4.dp
                    if (inBin) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { offlineCategory = "Songs" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
                            Text("Recycle bin", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(if (autoDeleteBin) "Auto-delete after 24 h" else "Kept until deleted", color = Grey, fontSize = 11.sp)
                        }
                    } else {
                        ScrollableTabRow(selectedTabIndex = listOf("Songs", "Albums", "Artists", "Playlists", "Liked").indexOf(offlineCategory).coerceAtLeast(0), edgePadding = 12.dp, containerColor = Bg, contentColor = Pink, divider = {}) {
                            listOf("Songs", "Albums", "Artists", "Playlists", "Liked").forEach { cat ->
                                Tab(selected = offlineCategory == cat, onClick = {
                                    offlineCategory = cat; offlineArtistSel = null; offlinePlaylistSel = null
                                }, text = { Text(cat, fontSize = 12.sp) })
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (inBin) {
                            if (binItems.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("The recycle bin is empty. Songs and albums you remove from the router appear here.", color = Grey, modifier = Modifier.padding(28.dp))
                                }
                            } else LazyColumn(Modifier.fillMaxSize()) {
                                items(binItems, key = { it.id }) { item ->
                                    val expired = autoDeleteBin && binNow - item.deletedAt >= BIN_RETENTION_MS
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (item.kind == "album") Icons.Default.Album else Icons.Default.MusicNote, null, tint = Pink, modifier = Modifier.size(34.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text((if (item.kind == "album") "Album · ${item.trackCount} songs" else "Song") + " · " + item.routerName, color = Grey, fontSize = 11.sp)
                                                Text(binRemainingLabel(item, binNow, autoDeleteBin), color = Pink, fontSize = 11.sp)
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { restoreBinItem(item) }, enabled = !expired) { Text("Restore to cloud") }
                                            TextButton(onClick = {
                                                scope.launch {
                                                    val ok = purgeBinItem(item)
                                                    status = if (ok) "Deleted permanently" else "Connect to ${item.routerName} to delete it"
                                                }
                                            }) { Text("Delete now") }
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFF302B32))
                                }
                            }
                        } else if (offlineTracks.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Nothing saved offline yet. Use \u22EF on a song or album and choose Save offline.", color = Grey, modifier = Modifier.padding(28.dp))
                            }
                        } else when (offlineCategory) {
                            "Albums" -> {
                                val groups = visiblePairs.groupBy { it.first.albumKey }.toList()
                                LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    gridItems(groups, key = { it.first }) { (albumKey, albumPairs) ->
                                        val first = albumPairs.first().first
                                        val art = offlineArt[artKeyOf(first)]
                                        if (art == null) LaunchedEffect(albumKey) { loadOfflineArt(first) }
                                        Column(Modifier.fillMaxWidth().clickable { albumOffline = true; selectedAlbumFolder = albumKey; screen = "album" }) {
                                            Box(Modifier.fillMaxWidth().aspectRatio(1f).shadow(6.dp, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp))) {
                                                if (art != null) Image(art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                                else Art(Modifier.fillMaxSize(), albumKey.hashCode())
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Text(first.album, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${first.artist} · ${albumPairs.size} songs", color = Grey, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            "Artists" -> {
                                val artistName = offlineArtistSel
                                if (artistName == null) {
                                    val artists = visiblePairs.groupBy { it.first.artist }.toList().sortedBy { it.first.lowercase() }
                                    LazyColumn(Modifier.fillMaxSize()) {
                                        items(artists, key = { it.first }) { (artist, artistPairs) ->
                                            Row(Modifier.fillMaxWidth().clickable { offlineArtistSel = artist }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Art(Modifier.size(52.dp), artist.hashCode())
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(artist, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${artistPairs.size} songs · ${artistPairs.map { it.first.album }.distinct().size} albums", color = Grey, fontSize = 11.sp)
                                                }
                                                Icon(Icons.Default.ChevronRight, null, tint = Grey)
                                            }
                                            HorizontalDivider(color = Color(0xFF302B32))
                                        }
                                    }
                                } else {
                                    val artistPairs = visiblePairs.filter { it.first.artist == artistName }
                                    Column(Modifier.fillMaxSize()) {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { offlineArtistSel = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
                                            Text(artistName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            TextButton(onClick = { playFromList(artistPairs.map { it.second }, 0) }, enabled = artistPairs.isNotEmpty()) { Text("Play all") }
                                        }
                                        Box(Modifier.weight(1f)) {
                                            OfflineTrackList(
                                                pairs = artistPairs, arts = offlineArt, artKey = { artKeyOf(it) },
                                                isLiked = { isLiked(it) }, bottomPadding = offlineBottom,
                                                onLoadArt = { loadOfflineArt(it) },
                                                onPlay = { idx -> playFromList(artistPairs.map { it.second }, idx) },
                                                onToggleLike = { toggleLike(it) }, onPlayNext = { enqueue(it, true) }, onQueue = { enqueue(it) },
                                                onAddToPlaylist = { playlistTarget = it }, onRemove = { removeOfflineTracks(listOf(it)) }
                                            )
                                        }
                                    }
                                }
                            }
                            "Playlists" -> {
                                val playlistSel = offlinePlaylistSel
                                if (playlistSel == null) {
                                    val names = playlistNames.sorted()
                                    if (names.isEmpty()) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("No playlists yet. Use \u22EF on a song and choose Add to playlist.", color = Grey, modifier = Modifier.padding(28.dp))
                                        }
                                    } else LazyColumn(Modifier.fillMaxSize()) {
                                        items(names, key = { it }) { name ->
                                            val paths = playlistTracks[name].orEmpty()
                                            val offlineCount = offlinePairs.count { canonicalPath(it.second) in paths }
                                            Row(Modifier.fillMaxWidth().clickable { offlinePlaylistSel = name }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF29252D)), contentAlignment = Alignment.Center) {
                                                    Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = Pink)
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("$offlineCount offline · ${paths.size} total", color = Grey, fontSize = 11.sp)
                                                }
                                                Icon(Icons.Default.ChevronRight, null, tint = Grey)
                                            }
                                            HorizontalDivider(color = Color(0xFF302B32))
                                        }
                                    }
                                } else {
                                    val wanted = playlistTracks[playlistSel].orEmpty()
                                    val listPairs = visiblePairs.filter { canonicalPath(it.second) in wanted }
                                    Column(Modifier.fillMaxSize()) {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { offlinePlaylistSel = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
                                            Text(playlistSel, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            TextButton(onClick = { playFromList(listPairs.map { it.second }, 0) }, enabled = listPairs.isNotEmpty()) { Text("Play all") }
                                        }
                                        Box(Modifier.weight(1f)) {
                                            OfflineTrackList(
                                                pairs = listPairs, arts = offlineArt, artKey = { artKeyOf(it) },
                                                isLiked = { isLiked(it) }, bottomPadding = offlineBottom,
                                                onLoadArt = { loadOfflineArt(it) },
                                                onPlay = { idx -> playFromList(listPairs.map { it.second }, idx) },
                                                onToggleLike = { toggleLike(it) }, onPlayNext = { enqueue(it, true) }, onQueue = { enqueue(it) },
                                                onAddToPlaylist = { playlistTarget = it }, onRemove = { removeOfflineTracks(listOf(it)) }
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                val listPairs = if (offlineCategory == "Liked") visiblePairs.filter { isLiked(it.second) } else visiblePairs
                                OfflineTrackList(
                                    pairs = listPairs, arts = offlineArt, artKey = { artKeyOf(it) },
                                    isLiked = { isLiked(it) }, bottomPadding = offlineBottom,
                                    onLoadArt = { loadOfflineArt(it) },
                                    onPlay = { idx -> playFromList(listPairs.map { it.second }, idx) },
                                    onToggleLike = { toggleLike(it) }, onPlayNext = { enqueue(it, true) }, onQueue = { enqueue(it) },
                                    onAddToPlaylist = { playlistTarget = it }, onRemove = { removeOfflineTracks(listOf(it)) }
                                )
                            }
                        }
                    }
                    if (!inBin) {
                        Surface(color = Color(0xFF242129), modifier = Modifier.fillMaxWidth().clickable {
                            offlineCategory = "Bin"; offlineArtistSel = null; offlinePlaylistSel = null
                        }) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Delete, null, tint = Pink)
                                Spacer(Modifier.width(12.dp))
                                Text("Recycle bin", color = Color.White, modifier = Modifier.weight(1f))
                                Text("${binItems.size}", color = Grey)
                                Icon(Icons.Default.ChevronRight, null, tint = Grey)
                            }
                        }
                    }
                } else if (libraryTab == "Artists") {
                    val artists = filtered.groupBy {
                        it.path.substringBeforeLast('/', "").substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "Unknown artist" }
                    }.toList().sortedBy { it.first.lowercase() }
                    LazyColumn(state = libraryListState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(artists, key = { it.first }) { (artist, artistSongs) ->
                            val folder = artistSongs.first().path.substringBeforeLast('/')
                            val artistArt = albumArtCache[folder]
                            if (artistArt == null) LaunchedEffect(folder, bridge) { loadFolderCover(folder) }
                            SongListRow(artistArt, artist.hashCode(), artist, "${artistSongs.size} songs", round = true,
                                onClick = { libraryTab = "Songs"; searchQuery = artist }) {
                                Icon(Icons.Default.ChevronRight, null, tint = Grey, modifier = Modifier.padding(end = 12.dp))
                            }
                        }
                    }
                } else if (libraryTab == "Playlists") {
                    val playlistSel = cloudPlaylistSel
                    if (playlistSel == null) {
                        val names = playlistNames.sorted()
                        LazyColumn(state = libraryListState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
                            items(names, key = { it }) { name ->
                                val count = playlistTracks[name].orEmpty().size
                                Row(Modifier.fillMaxWidth().clickable { cloudPlaylistSel = name }.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(CardBg), contentAlignment = Alignment.Center) {
                                        Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = Pink)
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(name, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("$count songs", color = Grey, fontSize = 14.sp)
                                    }
                                    Icon(Icons.Default.ChevronRight, null, tint = Grey)
                                }
                                HorizontalDivider(Modifier.padding(start = 86.dp), color = Color(0xFF2C2C2E))
                            }
                        }
                    } else {
                        val wanted = playlistTracks[playlistSel].orEmpty()
                        val members = (filtered + offlineSongs).filter { canonicalPath(it) in wanted }.distinctBy { canonicalPath(it) }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { cloudPlaylistSel = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Pink) }
                            Text(playlistSel, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = { playFromList(members, 0) }, enabled = members.isNotEmpty()) { Text("Play") }
                        }
                        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
                            itemsIndexed(members, key = { index, song -> "${index}_${song.path}" }) { index, song ->
                                val folder = song.path.substringBeforeLast('/')
                                val rowArt = if (song.path.startsWith("offline:")) trackFor(song)?.let { offlineArt[artKeyOf(it)] } else albumArtCache[folder]
                                if (rowArt == null && song.localUri == null) LaunchedEffect(folder, bridge) { loadFolderCover(folder) }
                                SongListRow(rowArt, folder.hashCode(), song.name.substringBeforeLast('.'),
                                    trackFor(song)?.artist ?: folder.substringAfterLast('/'),
                                    onClick = { playFromList(members, index) }) {
                                    IconButton(onClick = { removeSongFromPlaylists(song) }) { Icon(Icons.Default.Close, null, tint = Grey) }
                                }
                            }
                        }
                    }
                } else LazyColumn(state = libraryListState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
                    itemsIndexed(visibleSongs, key = { index, song -> "${index}_${song.path}" }) { _, song ->
                        val folder = song.path.substringBeforeLast('/')
                        val rowArt = albumArtCache[folder]
                        if (rowArt == null) LaunchedEffect(folder, bridge) { loadFolderCover(folder) }
                        val isCloud = song.localUri == null
                        SongListRow(rowArt, folder.hashCode(), song.name.substringBeforeLast('.'),
                            if (!isCloud) "On this device" else folder.substringAfterLast('/'),
                            onClick = { play(songs.indexOf(song)) }) {
                            if (isLiked(song)) Icon(Icons.Default.Favorite, null, tint = Pink, modifier = Modifier.size(16.dp))
                            Box {
                                IconButton(onClick = { trackMenuPath = song.path }) { Icon(Icons.Default.MoreHoriz, null, tint = Grey) }
                                TrackMenu(
                                    expanded = trackMenuPath == song.path, onDismiss = { trackMenuPath = null },
                                    onPlayNext = { enqueue(song, true) }, onQueue = { enqueue(song) },
                                    onAddToPlaylist = { playlistTarget = song },
                                    saveState = if (!isCloud) -1 else if (savedOfflineFor(song) != null) 1 else 0,
                                    onSaveOffline = { downloadTracks(listOf(song)) },
                                    onRemoveCloud = if (isCloud) ({ requestCloudRemoveSong(song) }) else null,
                                    onRemoveDownload = null,
                                    liked = isLiked(song), onToggleLike = { toggleLike(song) }
                                )
                            }
                        }
                    }
                }
                MiniPlayerBar()
                NavigationBar(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xCC31131A))
                        .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(28.dp)),
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                ) {
                    listOf(
                        "Songs" to Icons.Default.MusicNote, "Albums" to Icons.Default.Album, "Artists" to Icons.Default.Person,
                        "Playlists" to Icons.AutoMirrored.Filled.QueueMusic, "Offline" to Icons.Default.Download
                    ).forEach { (tab, icon) ->
                        NavigationBarItem(
                            selected = libraryTab == tab || (tab == "Songs" && libraryTab == "Liked"),
                            onClick = {
                                libraryTab = tab; searchQuery = ""
                                offlineArtistSel = null; offlinePlaylistSel = null; cloudPlaylistSel = null
                            },
                            icon = { Icon(icon, null) },
                            label = { Text(tab, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Pink, selectedTextColor = Pink,
                                unselectedIconColor = Grey, unselectedTextColor = Grey,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
    }

    @Composable
    fun PlayerScreenContent() {
            selected?.let { song ->
                Box(
                    Modifier.fillMaxSize()
                        .background(Color.Black)
                        .pointerInput(playerReturn, selectedAlbumFolder) {
                            var dragDistance = 0f
                            var navigated = false
                            val threshold = 100.dp.toPx()

                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    dragDistance += dragAmount
                                    if (dragDistance > threshold && !navigated) {
                                        navigated = true
                                        screen = if (
                                            playerReturn == "album" &&
                                            selectedAlbumFolder != null
                                        ) "album" else "library"
                                    }
                                },
                                onDragEnd = {
                                    dragDistance = 0f
                                    navigated = false
                                },
                                onDragCancel = {
                                    dragDistance = 0f
                                    navigated = false
                                }
                            )
                        }
                ) {
                    val backdrop = artwork
                    if (artworkZoomed) {
                        PlayerArtworkSurface(
                            artwork = artwork,
                            motionPath = if (animatedArtworkEnabled) animatedArtworkPath else null,
                            motionBytes = if (animatedArtworkEnabled) animatedArtworkBytes else null,
                            streamEnabled = bridge != null && animatedArtworkEnabled,
                            bridgePort = bridgePort,
                            seed = song.name.hashCode(),
                            modifier = Modifier.fillMaxSize(),
                            zoomed = artworkZoomed
                        )
                        Box(Modifier.fillMaxSize().background(Bg.copy(alpha = .24f)))
                    } else {
                        // Match the app-wide artwork-derived palette; keep the player backdrop
                        // atmospheric without displaying a blurred copy of the cover.
                        Box(Modifier.fillMaxSize().background(Bg))
                    }
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
                        Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                val returnTo = if (playerReturn == "album" && selectedAlbumFolder != null) "album" else "library"
                                screen = returnTo
                            }) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(29.dp)) }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Playing from", color = Color.White.copy(alpha = .62f), fontSize = 11.sp)
                                Text(if (song.localUri != null) "This device" else profileName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            AndroidView(
                                factory = { buttonContext ->
                                    MediaRouteButton(buttonContext).apply {
                                        val castContext = runCatching { CastContext.getSharedInstance(buttonContext) }
                                            .onFailure {
                                                showCastErrorState.value = "Google Cast could not initialize: ${it.message ?: "Unknown error"}"
                                            }
                                            .getOrNull()
                                        if (castContext != null) {
                                            CastButtonFactory.setUpMediaRouteButton(
                                                buttonContext,
                                                androidx.core.content.ContextCompat.getMainExecutor(buttonContext),
                                                this
                                            ).addOnFailureListener {
                                                showCastErrorState.value = "Google Cast button setup failed: ${it.message ?: "Unknown error"}"
                                            }
                                            castRouteButton = this
                                        } else {
                                            isEnabled = false
                                        }
                                    }
                                },
                                modifier = Modifier.size(48.dp),
                                update = { castRouteButton = it }
                            )
                            Box {
                                IconButton(onClick = { showTopPlayerMenu = true }) {
                                    Icon(Icons.Default.MoreHoriz, "Song information and casting", tint = Color.White, modifier = Modifier.size(25.dp))
                                }
                                DropdownMenu(expanded = showTopPlayerMenu, onDismissRequest = { showTopPlayerMenu = false }) {
                                    DropdownMenuItem(text = { Text("Song details") }, onClick = {
                                        showSongDetails = true; showTopPlayerMenu = false
                                    }, leadingIcon = { Icon(Icons.Default.Info, null) })
                                }
                            }
                        }
                        // Large rounded artwork: grows while playing, shrinks while paused (like Apple Music).
                        val artScale by animateFloatAsState(if (playing) 1f else .86f, tween(450), label = "player-art-scale")
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (!artworkZoomed) {
                                Box(
                                    Modifier.fillMaxWidth(.9f).aspectRatio(1f)
                                        .graphicsLayer { scaleX = artScale; scaleY = artScale }
                                        .shadow(28.dp, RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    PlayerArtworkSurface(
                                        artwork = artwork,
                                        motionPath = if (animatedArtworkEnabled) animatedArtworkPath else null,
                                        motionBytes = if (animatedArtworkEnabled) animatedArtworkBytes else null,
                                        streamEnabled = bridge != null && animatedArtworkEnabled,
                                        bridgePort = bridgePort,
                                        seed = song.name.hashCode(),
                                        modifier = Modifier.fillMaxSize(),
                                        zoomed = artworkZoomed
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(song.name.substringBeforeLast('.'), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable {
                                        val t = trackFor(song)
                                        if (t != null) { albumOffline = true; selectedAlbumFolder = t.albumKey }
                                        else { albumOffline = false; selectedAlbumFolder = song.path.substringBeforeLast('/') }
                                        screen = "album"
                                    })
                                Text(trackFor(song)?.let { "${it.artist} · ${it.album}" } ?: if (song.localUri != null) "On this device" else song.path.substringBeforeLast('/').substringAfterLast('/').ifBlank { "Unknown Artist" }, color = Color.White.copy(alpha = .76f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { toggleLike(song) }) { Icon(if (isLiked(song)) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                            Box {
                                IconButton(onClick = { showTrackActionsMenu = true }) {
                                    Icon(Icons.Default.MoreHoriz, "More song actions", tint = Color.White)
                                }
                                DropdownMenu(expanded = showTrackActionsMenu, onDismissRequest = { showTrackActionsMenu = false }) {
                                    DropdownMenuItem(text = { Text("Play Next") }, onClick = {
                                        enqueue(song, next = true); showTrackActionsMenu = false
                                    }, leadingIcon = { Icon(Icons.Default.SkipNext, null) })
                                    DropdownMenuItem(text = { Text("Add to Queue") }, onClick = {
                                        enqueue(song); showTrackActionsMenu = false
                                    }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) })
                                    DropdownMenuItem(text = { Text("Go to Artist") }, onClick = {
                                        showTrackActionsMenu = false
                                        val t = trackFor(song)
                                        if (t != null) {
                                            libraryTab = "Offline"; offlineCategory = "Artists"; offlineArtistSel = t.artist
                                            offlinePlaylistSel = null; screen = "library"
                                        } else {
                                            val albumFolder = song.path.substringBeforeLast('/')
                                            val artist = albumFolder.substringBeforeLast('/').substringAfterLast('/').ifBlank {
                                                albumFolder.substringAfterLast('/')
                                            }
                                            libraryTab = "Songs"; searchQuery = artist; screen = "library"
                                        }
                                    }, leadingIcon = { Icon(Icons.Default.Person, null) })
                                    DropdownMenuItem(text = { Text("Go to Album") }, onClick = {
                                        val t = trackFor(song)
                                        if (t != null) { albumOffline = true; selectedAlbumFolder = t.albumKey }
                                        else { albumOffline = false; selectedAlbumFolder = song.path.substringBeforeLast('/') }
                                        screen = "album"; showTrackActionsMenu = false
                                    }, leadingIcon = { Icon(Icons.Default.Album, null) })
                                    val alreadyOffline = song.path.startsWith("offline:") || savedOfflineFor(song) != null
                                    DropdownMenuItem(text = { Text(if (alreadyOffline) "Saved offline" else "Save offline") },
                                        enabled = song.localUri == null && !alreadyOffline && downloadProgress == null,
                                        onClick = { showTrackActionsMenu = false; downloadTrack(song) },
                                        leadingIcon = { Icon(Icons.Default.Download, null) })
                                    DropdownMenuItem(
                                        text = { Text("Add lyrics") },
                                        enabled = !hasLyrics,
                                        onClick = {
                                            lyricsImportTargetPath = song.path
                                            showTrackActionsMenu = false
                                            addLyricsPicker.launch(arrayOf("*/*"))
                                        },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, null) }
                                    )
                                    DropdownMenuItem(text = { Text("Add to Playlist") }, onClick = {
                                        playlistTarget = song; showTrackActionsMenu = false
                                    }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) })
                                    if (playlistTracks.values.any { canonicalPath(song) in it }) {
                                        DropdownMenuItem(text = { Text("Remove from Playlist") }, onClick = {
                                            removeSongFromPlaylists(song); showTrackActionsMenu = false
                                        }, leadingIcon = { Icon(Icons.Default.PlaylistRemove, null) })
                                    }
                                    if (song.localUri == null) {
                                        DropdownMenuItem(text = { Text("Remove from cloud", color = Color(0xFFFF8A80)) }, onClick = {
                                            showTrackActionsMenu = false; requestCloudRemoveSong(song)
                                        }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80)) })
                                    }
                                    if (song.path.startsWith("offline:")) {
                                        DropdownMenuItem(text = { Text("Remove download", color = Color(0xFFFF8A80)) }, onClick = {
                                            showTrackActionsMenu = false
                                            trackFor(song)?.let { removeOfflineTracks(listOf(it)) }
                                        }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80)) })
                                    }
                                }
                            }
                        }
                        Slider(value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                            onValueChange = { position = it.toLong() }, onValueChangeFinished = { seekTo(position) },
                            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = .34f)))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(clock(position), color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = .12f))
                                        .clickable { showQuality = true }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (audioQuality.isLossless) {
                                        Icon(Icons.Default.GraphicEq, null, tint = Pink, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    Text(
                                        when {
                                            audioQuality.isHighResolution -> "Hi-Res Lossless"
                                            audioQuality.isLossless -> "Lossless"
                                            else -> sourceQualityLabel(song.name)
                                        },
                                        color = Color.White.copy(alpha = .86f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Text("-${clock((duration - position).coerceAtLeast(0L))}", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 13.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { previousTrack() }, modifier = Modifier.size(54.dp)) {
                                Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(36.dp))
                            }
                            IconButton(onClick = { setPlayback(!playing) }, modifier = Modifier.size(68.dp)) {
                                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(52.dp))
                            }
                            IconButton(onClick = { nextTrack() }, modifier = Modifier.size(54.dp)) {
                                Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(36.dp))
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { shuffleEnabled = !shuffleEnabled; prefs.edit().putBoolean("shuffle", shuffleEnabled).apply() }) {
                                Icon(Icons.Default.Shuffle, null, tint = if (shuffleEnabled) Pink else Color.White.copy(alpha = .90f))
                            }
                            IconButton(onClick = { screen = "lyrics" }, enabled = hasLyrics) {
                                Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color.White.copy(alpha = if (hasLyrics) .90f else .30f))
                            }
                            IconButton(
                                onClick = {
                                    artworkDisplayMode = if (artworkDisplayMode == 0) 1 else 0
                                    prefs.edit().putInt("artworkDisplayMode", artworkDisplayMode).apply()
                                }
                            ) {
                                Icon(
                                    Icons.Default.AspectRatio,
                                    contentDescription = if (artworkDisplayMode == 0) "Switch to fullscreen artwork" else "Switch to square artwork",
                                    tint = if (artworkZoomed) Pink else Color.White.copy(alpha = .90f)
                                )
                            }
                            IconButton(onClick = { repeatMode = when (repeatMode) { "off" -> "all"; "all" -> "one"; else -> "off" }; prefs.edit().putString("repeatMode", repeatMode).apply() }) {
                                Icon(if (repeatMode == "one") Icons.Default.RepeatOne else Icons.Default.Repeat, null,
                                    tint = if (repeatMode != "off") Pink else Color.White.copy(alpha = .90f))
                            }
                            IconButton(onClick = { screen = "queue" }) { Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = Color.White.copy(alpha = .90f)) }
                        }
                    }
                }
            }
    }

    @Composable
    fun QueueScreenContent() {
                Column(Modifier.fillMaxSize().background(Bg)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { screen = "player" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
                        Text("Up next", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${playbackQueue.size} tracks", color = Grey, fontSize = 12.sp)
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(selected = shuffleEnabled, onClick = {
                            shuffleEnabled = !shuffleEnabled; prefs.edit().putBoolean("shuffle", shuffleEnabled).apply()
                        }, label = { Text("Shuffle") }, leadingIcon = { Icon(Icons.Default.Shuffle, null) })
                        FilterChip(selected = repeatMode != "off", onClick = {
                            repeatMode = when (repeatMode) { "off" -> "all"; "all" -> "one"; else -> "off" }
                            prefs.edit().putString("repeatMode", repeatMode).apply()
                        }, label = { Text(when (repeatMode) { "all" -> "Repeat all"; "one" -> "Repeat one"; else -> "Repeat off" }) },
                            leadingIcon = { Icon(if (repeatMode == "one") Icons.Default.RepeatOne else Icons.Default.Repeat, null) })
                    }
                    if (playbackQueue.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Your queue is empty. Add tracks from Albums or Songs.", color = Grey)
                        }
                    } else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                        itemsIndexed(playbackQueue, key = { index, item -> "${index}_${item.path}" }) { index, item ->
                            Row(Modifier.fillMaxWidth().background(if (index == queueIndex) Color.White.copy(alpha = .08f) else Color.Transparent)
                                .clickable { queueIndex = index; startSong(item) }.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(if (index == queueIndex) "▶" else "${index + 1}", color = if (index == queueIndex) Pink else Grey, modifier = Modifier.width(28.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name.substringBeforeLast('.'), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (item.localUri != null) "On this device" else item.path.substringBeforeLast('/').substringAfterLast('/'),
                                        color = Grey, fontSize = 11.sp, maxLines = 1)
                                }
                                IconButton(onClick = { playbackQueue = playbackQueue.toMutableList().also { it.removeAt(index) }; if (index < queueIndex) queueIndex-- }) {
                                    Icon(Icons.Default.Close, null, tint = Grey)
                                }
                            }
                        }
                    }
                }
    }

    @Composable
    fun LyricsScreenContent() {
                val displayLyrics = timedLyrics
                val displayWords = timedWords
                val displayPronunciation = pronunciationLyrics
                val displayPronunciationWords = pronunciationWords
                val displayRows = remember(displayLyrics) { buildLyricDisplayRows(displayLyrics) }
                val activeLine = displayRows.indexOfLast { it.startMs <= position }.coerceAtLeast(0)
                val wordsByLine = remember(displayLyrics, displayWords) {
                    displayLyrics.indices.map { index -> wordsForLyricLine(displayLyrics, displayWords, index) }
                }
                val pronunciationWordsByLine = remember(displayLyrics, displayPronunciationWords) {
                    displayLyrics.indices.map { index -> wordsForLyricLine(displayLyrics, displayPronunciationWords, index) }
                }
                val lineSeekTargets = remember(displayLyrics, displayWords) {
                    displayLyrics.indices.map { index ->
                        wordsByLine[index].firstOrNull()?.startMs ?: displayLyrics[index].startMs.coerceAtLeast(0L)
                    }
                }
                val hasPronunciation = displayPronunciation.any { it.text.isNotBlank() }
                val displayModeLabel = when (lyricDisplayMode) {
                    1 -> "English pronunciation only"
                    2 -> "English pronunciation and original"
                    else -> "Original lyrics only"
                }
                val lyricListState = rememberLazyListState()
                val lyricScrollOffset = with(androidx.compose.ui.platform.LocalDensity.current) { -64.dp.roundToPx() }
                LaunchedEffect(activeLine, displayRows.size) {
                    if (displayRows.isNotEmpty()) lyricListState.animateScrollToItem(
                        activeLine.coerceIn(0, displayRows.lastIndex),
                        scrollOffset = lyricScrollOffset
                    )
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(Pink.copy(alpha = .34f), CardBg, Bg)
                ))) {
                    val lyricsBackdrop = artwork
                    if (lyricsBackdrop != null && android.os.Build.VERSION.SDK_INT >= 31) {
                        Image(lyricsBackdrop.asImageBitmap(), null, Modifier.fillMaxSize().blur(80.dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .52f)))
                    }
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { screen = "player" }) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White) }
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = .12f))) {
                                when {
                                    artwork != null -> Image(artwork!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                    else -> Art(Modifier.fillMaxSize(), selected?.path?.hashCode() ?: 0)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(songTitle(selected), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(selected?.path?.substringBeforeLast('/')?.substringAfterLast('/').orEmpty(), color = Color.White.copy(alpha = .65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (wordByWordLyrics) "Word" else "Line",
                                    color = Color.White.copy(alpha = .75f),
                                    fontSize = 10.sp
                                )
                                Switch(
                                    checked = wordByWordLyrics,
                                    onCheckedChange = {
                                        wordByWordLyrics = it
                                        prefs.edit().putBoolean("wordByWordLyrics", it).apply()
                                    }
                                )
                            }
                            IconButton(
                                onClick = {
                                    lyricDisplayMode = (lyricDisplayMode + 1) % 3
                                    prefs.edit()
                                        .putInt("lyricDisplayMode", lyricDisplayMode)
                                        .putBoolean("pronunciationEnabled", lyricDisplayMode != 0)
                                        .apply()
                                },
                                enabled = hasPronunciation
                            ) {
                                Icon(
                                    Icons.Default.Translate,
                                    contentDescription = "Lyrics display: $displayModeLabel. Tap to change",
                                    tint = if (!hasPronunciation) Color.White.copy(alpha = .30f)
                                    else if (lyricDisplayMode != 0) Pink else Color.White
                                )
                            }
                            IconButton(onClick = { selected?.let { toggleLike(it) } }) { Icon(if (selected?.let { isLiked(it) } == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = Color.White) }
                            IconButton(onClick = { showQuality = true }) { Icon(Icons.Default.MoreVert, null, tint = Color.White) }
                        }
                        if (displayLyrics.isNotEmpty()) {
                            LazyColumn(
                                Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 64.dp, bottom = 140.dp),
                                state = lyricListState
                            ) {
                                itemsIndexed(
                                    displayRows,
                                    key = { _, row -> "${row.startMs}_${row.leftIndex}_${row.rightIndex}" }
                                ) { index, row ->
                                    val lineDistance = index - activeLine
                                    Box(Modifier.animateItem().fillMaxWidth()) {
                                        if (row.split) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                                if (row.leftIndex != null) {
                                                    LyricLineContent(
                                                        line = displayLyrics[row.leftIndex],
                                                        pronunciation = displayPronunciation.getOrNull(row.leftIndex),
                                                        words = wordsByLine[row.leftIndex],
                                                        pronunciationWords = pronunciationWordsByLine[row.leftIndex],
                                                        displayMode = lyricDisplayMode,
                                                        wordByWord = wordByWordLyrics,
                                                        positionMs = position,
                                                        distanceFromActive = lineDistance,
                                                        rightAligned = false,
                                                        modifier = Modifier.weight(if (row.rightIndex != null) 1f else .78f),
                                                        onClick = {
                                                            seekTo(lineSeekTargets[row.leftIndex])
                                                            if (!playing) setPlayback(true)
                                                        }
                                                    )
                                                } else {
                                                    Spacer(Modifier.weight(.22f))
                                                }
                                                if (row.rightIndex != null) {
                                                    LyricLineContent(
                                                        line = displayLyrics[row.rightIndex],
                                                        pronunciation = displayPronunciation.getOrNull(row.rightIndex),
                                                        words = wordsByLine[row.rightIndex],
                                                        pronunciationWords = pronunciationWordsByLine[row.rightIndex],
                                                        displayMode = lyricDisplayMode,
                                                        wordByWord = wordByWordLyrics,
                                                        positionMs = position,
                                                        distanceFromActive = lineDistance,
                                                        rightAligned = true,
                                                        modifier = Modifier.weight(if (row.leftIndex != null) 1f else .78f),
                                                        onClick = {
                                                            seekTo(lineSeekTargets[row.rightIndex])
                                                            if (!playing) setPlayback(true)
                                                        }
                                                    )
                                                } else if (row.leftIndex != null) {
                                                    Spacer(Modifier.weight(.22f))
                                                }
                                            }
                                        } else if (row.leftIndex != null) {
                                            val lineIndex = row.leftIndex
                                            LyricLineContent(
                                                line = displayLyrics[lineIndex],
                                                pronunciation = displayPronunciation.getOrNull(lineIndex),
                                                words = wordsByLine[lineIndex],
                                                pronunciationWords = pronunciationWordsByLine[lineIndex],
                                                displayMode = lyricDisplayMode,
                                                wordByWord = wordByWordLyrics,
                                                positionMs = position,
                                                distanceFromActive = lineDistance,
                                                rightAligned = false,
                                                modifier = Modifier.fillMaxWidth(),
                                                onClick = {
                                                    seekTo(lineSeekTargets[lineIndex])
                                                    if (!playing) setPlayback(true)
                                                }
                                            )
                                        } else {
                                            Spacer(Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(if (lyricsText.isBlank()) "No TTML lyrics found beside this track." else "These lyrics have no timestamps.",
                                    color = Color.White.copy(alpha = .75f), modifier = Modifier.padding(24.dp))
                            }
                        }
                        Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .10f)).padding(horizontal = 20.dp, vertical = 8.dp)) {
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { previousTrack() }) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                                IconButton(onClick = { setPlayback(!playing) }, modifier = Modifier.size(58.dp).clip(RoundedCornerShape(50)).background(Color.White)) {
                                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color(0xFF321C2B), modifier = Modifier.size(34.dp))
                                }
                                IconButton(onClick = { nextTrack() }) { Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                            }
                        }
                    }
                }
    }

        @Composable
    fun RouterTunesMainContent() {
    Box(Modifier.fillMaxSize().background(Bg)) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // Keep branding/settings on library screens only. The player gets the full display.
        if (screen == "library" || screen == "album" || settings) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (settings) "Settings" else libraryTab.let { if (it == "Liked") "Songs" else it },
                    color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    settings = !settings
                    screen = "library"
                }) {
                    Icon(if (settings) Icons.Default.Close else Icons.Default.Settings, null, tint = Pink)
                }
            }
        }
        if (settings) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(24.dp)).background(CardBg)
                    .verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Connections", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Add any FTP server or router storage. Each connection is configured manually and saved only on this device.", color = Grey, fontSize = 12.sp)
                if (savedProfiles.isNotEmpty()) {
                    Text("Saved connections", color = Pink, fontWeight = FontWeight.SemiBold)
                    savedProfiles.forEach { saved ->
                        val chosen = profileName == saved.name
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (chosen) Pink.copy(alpha = .14f) else Color(0xFF29252D))
                                .border(if (chosen) 1.5.dp else 1.dp, if (chosen) Pink else Color(0xFF403743), RoundedCornerShape(14.dp))
                                .clickable { selectProfile(saved) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Dns, null, tint = if (chosen) Pink else Grey)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(saved.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("${saved.host}:${saved.port} · FTP", color = Grey, fontSize = 11.sp)
                            }
                            if (chosen) Icon(Icons.Default.CheckCircle, null, tint = Pink)
                        }
                    }
                } else {
                    Text("No saved connections yet. Add your first FTP server below.", color = Grey, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = {
                        profileName = ""
                        editingProfileId = null
                        host = ""; port = "21"; username = ""; password = ""; root = "/"
                        status = "Enter the details for your new FTP connection"
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("New connection")
                    }
                    if (editingProfileId != null && savedProfiles.any { it.id == editingProfileId }) {
                        OutlinedButton(onClick = {
                            val removing = profileName
                            savedProfiles.removeAll { it.id == editingProfileId }
                            RouterTunesProfileStore.save(prefs, savedProfiles)
                            profileName = ""; editingProfileId = null; host = ""; port = "21"; username = ""; password = ""; root = "/"
                            prefs.edit().remove("profileName").apply()
                            status = "$removing removed from this device"
                            if (connectedHost == host.trim() && connectedHost.isNotBlank()) {
                                scope.launch {
                                    withContext(Dispatchers.IO) { runCatching { bridge?.stop() } }
                                    bridge = null
                                    cloudSongs = emptyList()
                                    rebuildSongs()
                                    connectedHost = ""
                                    ftpStatus = "Not connected"
                                }
                            }
                        }, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = Pink)) {
                            Icon(Icons.Default.DeleteOutline, null); Spacer(Modifier.width(6.dp)); Text("Remove")
                        }
                    }
                }
                Text("Connection details", color = Pink, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(profileName, { profileName = it }, label = { Text("Connection name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(host, { host = it }, label = { Text("Server IP address / hostname") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(port, { port = it }, label = { Text("FTP port") }, singleLine = true, modifier = Modifier.weight(.35f))
                    OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.weight(.65f))
                }
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(root, { root = it }, label = { Text("Music root folder") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { saveCurrentProfile() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("Save connection")
                }
                Button(onClick = { scan() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.CloudSync, null)
                    Spacer(Modifier.width(8.dp)); Text(if (busy) "Connecting…" else "Connect & scan")
                }
                Text(downloadProgress ?: ftpStatus, color = if (downloadProgress != null || ftpStatus.contains("error", true)) Pink else Grey, fontSize = 12.sp)
                OutlinedButton(onClick = { localPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Add local music files")
                }
                HorizontalDivider(color = Color(0xFF403743))
                Text("Offline storage", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("Choose where RouterTunes saves downloaded songs, lyrics and artwork.", color = Grey, fontSize = 11.sp)
                Text(
                    "Private to RouterTunes: downloads stay in the app-specific folder on the selected storage and are not exposed as shared music files to other apps.",
                    color = Color(0xFF75D69C), fontSize = 10.sp
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (offlineStorage == STORAGE_INTERNAL) Pink.copy(alpha = .12f) else Color(0xFF29252D))
                        .clickable {
                            offlineStorage = STORAGE_INTERNAL
                            prefs.edit().putString(PREF_OFFLINE_STORAGE, STORAGE_INTERNAL).apply()
                            status = "New offline downloads will use internal storage"
                            storageMessage = status
                        }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = offlineStorage == STORAGE_INTERNAL, onClick = {
                        offlineStorage = STORAGE_INTERNAL
                        prefs.edit().putString(PREF_OFFLINE_STORAGE, STORAGE_INTERNAL).apply()
                        status = "New offline downloads will use internal storage"
                        storageMessage = status
                    })
                    Column(Modifier.weight(1f)) {
                        Text("Internal storage", color = Color.White)
                        Text("Phone app storage", color = Grey, fontSize = 10.sp)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (offlineStorage == STORAGE_SD_CARD) Pink.copy(alpha = .12f) else Color(0xFF29252D))
                        .clickable {
                            selectSdCardStorage()
                        }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = offlineStorage == STORAGE_SD_CARD, onClick = {
                        selectSdCardStorage()
                    })
                    Column(Modifier.weight(1f)) {
                        Text("SD card", color = Color.White)
                        Text(if (sdCardAvailable) "Removable storage available" else "No removable SD card detected", color = if (sdCardAvailable) Color(0xFF75D69C) else Grey, fontSize = 10.sp)
                    }
                    IconButton(onClick = {
                        refreshSdCardAvailability()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh SD card status", tint = Grey)
                    }
                }
                if (offlineStorage == STORAGE_SD_CARD && !sdCardAvailable) {
                    Text("The SD card is selected but unavailable. New downloads temporarily use internal storage; existing SD-card files are not deleted.", color = Color(0xFFFFC078), fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = { migrateOfflineLibrary() },
                    enabled = tracksNeedMigration && !storageBusy && !playing && (offlineStorage != STORAGE_SD_CARD || sdCardAvailable),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (storageBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.SwapHoriz, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (storageBusy) "Moving offline downloads…" else "Move existing downloads here")
                }
                Text("Existing downloads stay where they are until you move them. Migration copies audio and sidecars first, updates the library index, then removes the old copies.", color = Grey, fontSize = 10.sp)
                storageMessage?.let { Text(it, color = if (it.contains("failed", true) || it.contains("not detected", true)) Color(0xFFFFC078) else Pink, fontSize = 11.sp) }
                HorizontalDivider(color = Color(0xFF403743))
                Text("Playback preferences", color = Color.White, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Smooth track start", color = Color.White)
                        Text("Fade in when a track begins (not overlapping crossfade)", color = Grey, fontSize = 10.sp)
                    }
                    Switch(checked = crossfadeEnabled, onCheckedChange = {
                        crossfadeEnabled = it
                        prefs.edit().putBoolean("crossfade", it).apply()
                    })
                }
                Text("TTML lyrics are synchronized; tap a line to seek.", color = Grey, fontSize = 10.sp)
                HorizontalDivider(color = Color(0xFF403743))
                Text("Recycle bin", color = Color.White, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Delete permanently after 24 hours", color = Color.White)
                        Text(
                            if (autoDeleteBin) "On: songs and albums removed from the router are erased 24 hours later (checked while the app is connected). Restore them before that."
                            else "Off: removed songs and albums stay in the recycle bin until you delete them yourself.",
                            color = Grey, fontSize = 10.sp
                        )
                    }
                    Switch(checked = autoDeleteBin, onCheckedChange = {
                        autoDeleteBin = it
                        prefs.edit().putBoolean("binAutoDelete", it).apply()
                    })
                }
                HorizontalDivider(color = Color(0xFF403743))
                Text("FTP does not encrypt credentials in transit. Use it on trusted networks; consider FTPS or SFTP when available.", color = Grey, fontSize = 10.sp)
            }
        } else when (screen) {
            "library", "album" -> LibraryScreenContent()
            "player" -> PlayerScreenContent()
            "queue" -> QueueScreenContent()
            "lyrics" -> LyricsScreenContent()
        }
    }

    // Album detail is drawn ON TOP of the library (which stays composed underneath), so the
    // Albums grid keeps its exact scroll position when you come back.
    if (screen == "album" && !settings) {
        val albumFolder = selectedAlbumFolder
        val albumSongs: List<RemoteSong> = if (albumOffline) {
            offlineTracks.zip(offlineSongs).filter { it.first.albumKey == albumFolder }.map { it.second }
        } else songs.filter { it.path.substringBeforeLast('/') == albumFolder }
        val albumTitle = albumFolder?.substringAfterLast('/')?.ifBlank { "Unknown album" } ?: "Album"
        val artistName = albumFolder?.substringBeforeLast('/')?.substringAfterLast('/')?.ifBlank { "RouterTunes Library" } ?: "RouterTunes Library"
        val savedCount = albumSongs.count { savedOfflineFor(it) != null }
        val allSaved = albumSongs.isNotEmpty() && savedCount == albumSongs.size
        var albumMenu by remember { mutableStateOf(false) }
        val albumScrollState = rememberLazyListState()
        val albumScrollPx = if (albumScrollState.firstVisibleItemIndex == 0) albumScrollState.firstVisibleItemScrollOffset else (1200 + (albumScrollState.firstVisibleItemIndex - 1) * 180).coerceAtMost(2400)
        val albumHeroBlur = (albumScrollPx / 42f).coerceIn(0f, 22f).dp
        val albumHeroBlurPx = with(androidx.compose.ui.platform.LocalDensity.current) { albumHeroBlur.toPx() }
        val headerFade = (albumScrollPx.toFloat() / 300f).coerceIn(0f, 1f)
        val gradientAlpha = (albumScrollPx.toFloat() / 200f).coerceIn(0f, 1f)
        Box(Modifier.fillMaxSize().background(Bg)) {
            LazyColumn(state = albumScrollState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp)) {
                item(key = "album-header") {
                    Column {
                        Box(Modifier
                            .fillMaxWidth()
                            .height(if (artworkZoomed) 540.dp else 420.dp)
                            .graphicsLayer { translationY = albumScrollPx * .16f }
                            .blur(albumHeroBlur)
                        ) {
                            val motionPath = albumMotionPath
                            val motionBytes = albumMotionBytes
                            val hero = albumHero
                            val fallbackArt = albumFolder?.let { albumArtCache[it] }
                            when {
                                hero != null -> Image(hero.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                fallbackArt != null -> Image(fallbackArt.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                else -> Art(Modifier.fillMaxSize(), albumFolder?.hashCode() ?: 0)
                            }
                            when {
                                motionPath != null && motionPath.endsWith(".mp4", true) -> AndroidView(
                                    modifier = Modifier.fillMaxSize(), factory = { context -> VideoView(context).apply {
                                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                        val videoUri = if (motionPath.startsWith("file:")) Uri.parse(motionPath) else Uri.parse(
                                            "http://127.0.0.1:$bridgePort/art?path=" + URLEncoder.encode(motionPath, StandardCharsets.UTF_8.name())
                                        )
                                        setVideoURI(videoUri)
                                        setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }
                                        setOnErrorListener { _, what, extra -> android.util.Log.w("RouterTunes", "Album motion artwork playback failed: $what/$extra ($motionPath)"); true }
                                    } }, update = { view ->
                                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                                            view.setRenderEffect(if (albumHeroBlurPx > 0f)
                                                android.graphics.RenderEffect.createBlurEffect(albumHeroBlurPx, albumHeroBlurPx, android.graphics.Shader.TileMode.CLAMP)
                                            else null)
                                        }
                                    }, onRelease = { it.stopPlayback() })
                                motionBytes != null && motionPath != null && (motionPath.endsWith(".webp", true) || motionPath.endsWith(".gif", true)) -> AndroidView(
                                    modifier = Modifier.fillMaxSize(), factory = { context -> ImageView(context).apply {
                                        scaleType = ImageView.ScaleType.CENTER_CROP
                                        if (android.os.Build.VERSION.SDK_INT >= 28) {
                                            val drawable = runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(motionBytes))) }.getOrNull()
                                            if (drawable != null) { setImageDrawable(drawable); (drawable as? Animatable)?.start() }
                                            else setImageBitmap(BitmapFactory.decodeByteArray(motionBytes, 0, motionBytes.size))
                                        } else setImageBitmap(BitmapFactory.decodeByteArray(motionBytes, 0, motionBytes.size))
                                    } }, update = { view ->
                                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                                            view.setRenderEffect(if (albumHeroBlurPx > 0f)
                                                android.graphics.RenderEffect.createBlurEffect(albumHeroBlurPx, albumHeroBlurPx, android.graphics.Shader.TileMode.CLAMP)
                                            else null)
                                        }
                                    }, onRelease = { (it.drawable as? Animatable)?.stop(); it.setImageDrawable(null) })
                            }
                            Box(Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(
                                    Color.Black.copy(alpha = .26f * (1f - gradientAlpha.toFloat())),
                                    Color.Transparent,
                                    Bg.copy(alpha = .98f * (0.5f + gradientAlpha.toFloat() * 0.5f))
                                ))
                            ))
                        }
                        Column(Modifier.fillMaxWidth().padding(start = 20.dp, top = if (artworkZoomed) 8.dp else 16.dp, end = 20.dp, bottom = 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(artistName, color = Color.White.copy(alpha = 1f - headerFade * 0.3f), fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(albumTitle, color = Color.White.copy(alpha = 1f - headerFade * 0.2f), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            Text(if (albumOffline) "Downloaded album" else "Album  ·  ${albumSongs.size} songs", color = Grey, fontSize = 13.sp, textAlign = TextAlign.Center)
                            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalIconButton(
                                    onClick = { if (albumSongs.isNotEmpty()) playFromList(albumSongs.shuffled(), 0) },
                                    modifier = Modifier.size(54.dp)
                                ) { Icon(Icons.Default.Shuffle, "Shuffle", tint = Color.White) }
                                Spacer(Modifier.width(16.dp))
                                Button(
                                    onClick = { if (albumSongs.isNotEmpty()) playFromList(albumSongs, 0) },
                                    enabled = albumSongs.isNotEmpty(),
                                    modifier = Modifier.height(54.dp).width(160.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF211317)),
                                    shape = RoundedCornerShape(27.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF211317), modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Play", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF211317))
                                }
                                Spacer(Modifier.width(16.dp))
                                FilledTonalIconButton(
                                    onClick = { if (!albumOffline && albumSongs.isNotEmpty()) downloadTracks(albumSongs) },
                                    enabled = !albumOffline && albumSongs.isNotEmpty() && !allSaved && downloadProgress == null,
                                    modifier = Modifier.size(54.dp)
                                ) { Icon(if (allSaved) Icons.Default.Check else Icons.Default.Download, "Download", tint = Color.White) }
                            }
                            if (!albumOffline) downloadProgress?.let { Text(it, color = Pink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp)) }
                        }
                        // Dark gradient separator between hero and track list
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Bg.copy(alpha = 0f),
                                            Bg.copy(alpha = 0.3f),
                                            Bg.copy(alpha = 0.7f),
                                            Bg.copy(alpha = 1f)
                                        ),
                                        startY = 0f, endY = 80f
                                    )
                                )
                                .offset(y = (-80).dp)
                        )
                    }
                }
                itemsIndexed(albumSongs, key = { index, item -> "${index}_${item.path}" }) { index, track ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { playFromList(albumSongs, index) }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .background(Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val art = albumHero ?: albumFolder?.let { albumArtCache[it] }
                        if (art != null) Image(art.asImageBitmap(), null, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        else Art(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), track.path.hashCode())
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.name.substringBeforeLast('.'), color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (!albumOffline && savedOfflineFor(track) != null) "${index + 1}  ·  saved offline" else "${index + 1}", color = Grey, fontSize = 12.sp)
                        }
                        IconButton(onClick = { trackMenuPath = track.path }) { Icon(Icons.Default.MoreVert, null, tint = Grey) }
                        val isCloud = track.localUri == null
                        TrackMenu(
                            expanded = trackMenuPath == track.path, onDismiss = { trackMenuPath = null },
                            onPlayNext = { enqueue(track, true) }, onQueue = { enqueue(track) },
                            onAddToPlaylist = { playlistTarget = track },
                            saveState = if (!isCloud) -1 else if (savedOfflineFor(track) != null) 1 else 0,
                            onSaveOffline = { downloadTracks(listOf(track)) },
                            onRemoveCloud = if (isCloud) ({ requestCloudRemoveSong(track) }) else null,
                            onRemoveDownload = if (albumOffline) ({ trackFor(track)?.let { removeOfflineTracks(listOf(it)) } }) else null,
                            liked = isLiked(track), onToggleLike = { toggleLike(track) }
                        )
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = .08f), modifier = Modifier.padding(start = 90.dp))
                }
            }
            // Floating top controls
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { screen = "library"; selectedAlbumFolder = null },
                    modifier = Modifier.size(40.dp).background(Color.Black.copy(alpha = .35f), RoundedCornerShape(50))
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(
                        onClick = { albumMenu = true },
                        modifier = Modifier.size(40.dp).background(Color.Black.copy(alpha = .35f), RoundedCornerShape(50))
                    ) { Icon(Icons.Default.MoreVert, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                    DropdownMenu(expanded = albumMenu, onDismissRequest = { albumMenu = false }) {
                        if (!albumOffline) {
                            DropdownMenuItem(
                                text = { Text(if (allSaved) "Album saved offline" else "Save album offline") },
                                enabled = albumSongs.isNotEmpty() && !allSaved && downloadProgress == null,
                                onClick = { albumMenu = false; downloadTracks(albumSongs) },
                                leadingIcon = { Icon(Icons.Default.Download, null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Remove album from cloud", color = Color(0xFFFF8A80)) },
                                enabled = albumFolder != null && albumSongs.isNotEmpty() && albumSongs.all { it.localUri == null },
                                onClick = { albumMenu = false; albumFolder?.let { requestCloudRemoveAlbum(it) } },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80)) }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Remove album from offline", color = Color(0xFFFF8A80)) },
                                onClick = { albumMenu = false; removeOfflineTracks(offlineTracks.filter { it.albumKey == albumFolder }); screen = "library"; selectedAlbumFolder = null },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80)) }
                            )
                        }
                    }
                }
            }
            // Artwork mode toggle (square/fullscreen) - floating bottom-right
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 120.dp, end = 16.dp)
            ) {
                IconButton(
                    onClick = {
                        artworkDisplayMode = if (artworkDisplayMode == 0) 1 else 0
                        prefs.edit().putInt("artworkDisplayMode", artworkDisplayMode).apply()
                    },
                    modifier = Modifier.size(48.dp).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(50))
                ) {
                    Icon(
                        Icons.Default.AspectRatio,
                        contentDescription = if (artworkDisplayMode == 0) "Switch to fullscreen artwork" else "Switch to square artwork",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { MiniPlayerBar() }
        }
    }
    }

    if (showExitConfirmation) {
        AlertDialog(
            onDismissRequest = { showExitConfirmation = false },
            title = { Text("Exit RouterTunes?") },
            text = {
                Text("Do you want to exit RouterTunes?")
            },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirmation = false

                    var currentContext: android.content.Context = ctx
                    while (
                        currentContext is android.content.ContextWrapper &&
                        currentContext !is android.app.Activity
                    ) {
                        currentContext = currentContext.baseContext
                    }

                    (currentContext as? android.app.Activity)?.finish()
                }) {
                    Text("Exit")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExitConfirmation = false
                }) {
                    Text("Stay")
                }
            },
            containerColor = Color(0xFF1C1B1F),
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }

    if (showSongDetails && selected != null) {
        val song = selected!!
        val detailLines = audioQuality.detailLines
        AlertDialog(
            onDismissRequest = { showSongDetails = false },
            title = { Text("Song details") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(songTitle(song), color = Color.White, fontWeight = FontWeight.Bold)
                    Text(if (song.localUri != null) "Source: This device" else "Source: FTP library", color = Grey, fontSize = 12.sp)
                    Text("File: ${song.name}", color = Color.White, fontSize = 13.sp)
                    Text("Location: ${song.path}", color = Grey, fontSize = 11.sp)
                    Text("Size: ${if (song.size > 0) "%.2f MB".format(song.size / 1048576.0) else "Unknown"}", color = Grey, fontSize = 12.sp)
                    HorizontalDivider(color = Color(0xFF45404A))
                    detailLines.forEach { line ->
                        Text(line, color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSongDetails = false }) { Text("Done") } },
            containerColor = Color(0xFF1C1B1F),
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }

    playlistTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistTarget = null; newPlaylistName = "" },
            title = { Text("Add to playlist") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    if (playlistNames.isEmpty()) Text("No playlists yet. Create one below.", color = Grey)
                    playlistNames.sorted().forEach { name ->
                        val has = canonicalPath(target) in playlistTracks[name].orEmpty()
                        TextButton(onClick = {
                            addSongToPlaylist(name, target)
                            status = "Added to $name"
                            playlistTarget = null
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(name, modifier = Modifier.weight(1f))
                            Icon(if (has) Icons.Default.Check else Icons.Default.Add, null)
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(
                        value = newPlaylistName, onValueChange = { newPlaylistName = it },
                        label = { Text("New playlist name") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newPlaylistName.trim()
                    if (name.isNotEmpty()) {
                        addSongToPlaylist(name, target)
                        status = "Added to $name"
                        newPlaylistName = ""
                        playlistTarget = null
                    }
                }) { Text("Create & add") }
            },
            dismissButton = { TextButton(onClick = { playlistTarget = null; newPlaylistName = "" }) { Text("Cancel") } },
            containerColor = Color(0xFF1C1B1F),
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }

    cloudRemoveRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { cloudRemoveRequest = null },
            title = { Text("Remove from router?") },
            text = {
                Text(
                    "\"${req.title}\"" + (if (req.kind == "album") " and its ${req.count} songs" else "") +
                        " will be moved to the recycle bin on your router's USB drive. " +
                        (if (autoDeleteBin) "You can restore it within 24 hours; after that it is deleted permanently."
                        else "It stays there until you delete it from the recycle bin.")
                )
            },
            confirmButton = { TextButton(onClick = { cloudRemoveRequest = null; performCloudRemove(req) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { cloudRemoveRequest = null }) { Text("Cancel") } },
            containerColor = Color(0xFF1C1B1F),
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }

    crashReport?.let { report ->
        AlertDialog(
            onDismissRequest = { crashReport = null },
            title = { Text("RouterTunes closed unexpectedly") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    Text("Send this text so the problem can be fixed:", fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(report, fontSize = 10.sp)
                }
            },
            confirmButton = { TextButton(onClick = { crashReport = null }) { Text("OK") } }
        )
    }

    showCastErrorState.value?.let { message ->
        AlertDialog(
            onDismissRequest = { showCastErrorState.value = null },
            title = { Text("Cast unavailable") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { showCastErrorState.value = null }) { Text("OK") } }
        )
    }

    if (showQuality) {
        val qualityLines = audioQuality.detailLines
        AlertDialog(
            onDismissRequest = { showQuality = false },
            title = { Text("Audio quality", fontWeight = FontWeight.Medium) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.size(76.dp).clip(RoundedCornerShape(22.dp)).background(Pink.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Pink, modifier = Modifier.size(48.dp))
                    }
                    Text(
                        when {
                            audioQuality.isHighResolution -> "Hi-Res Lossless"
                            audioQuality.isLossless -> "Lossless"
                            else -> sourceQualityLabel(selected?.name.orEmpty())
                        },
                        color = Pink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text(audioQuality.summary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .055f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        qualityLines.forEach { line ->
                            val label = line.substringBefore(":", "Source")
                            val value = line.substringAfter(":", line).trim()
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Text(label, color = Grey, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text(value, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1.25f))
                            }
                        }
                    }
                    HorizontalDivider(color = Pink.copy(alpha = .25f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Smooth track transitions", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                        Switch(checked = crossfadeEnabled, onCheckedChange = {
                            crossfadeEnabled = it
                            prefs.edit().putBoolean("crossfade", it).apply()
                        })
                    }
                    Text("Track-start fade is enabled by this setting. Overlapping crossfade needs two simultaneous audio streams.",
                        color = Grey, fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showQuality = false }) { Text("Done") } },
            containerColor = CardBg,
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }
    }

    RouterTunesMainContent()
}


private fun buildLyricDisplayRows(lines: List<TimedLyricLine>): List<LyricDisplayRow> {
    val speakers = lines.mapNotNull { it.speakerId?.takeIf { id -> id.isNotBlank() } }.distinct()
    val sideBySpeaker = speakers.mapIndexed { index, speaker ->
        val normalized = speaker.lowercase()
        speaker to when {
            "female" in normalized || "woman" in normalized || "girl" in normalized -> true
            "male" in normalized || "man" in normalized || "boy" in normalized -> false
            else -> index > 0
        }
    }.toMap()
    val rows = mutableListOf<LyricDisplayRow>()
    lines.indices.groupBy { lines[it].startMs }.toSortedMap().forEach { (startMs, indices) ->
        val leftLines = indices.filter { lines[it].speakerId?.let(sideBySpeaker::get) == false }
        val rightLines = indices.filter { lines[it].speakerId?.let(sideBySpeaker::get) == true }
        val pairedCount = maxOf(leftLines.size, rightLines.size)
        repeat(pairedCount) { pairIndex ->
            rows += LyricDisplayRow(startMs, leftLines.getOrNull(pairIndex), rightLines.getOrNull(pairIndex), split = true)
        }
        indices.filter { lines[it].speakerId.isNullOrBlank() }.forEach { index ->
            rows += LyricDisplayRow(startMs, index, null, split = false)
        }
    }
    return rows
}

private fun wordsForLyricLine(
    lines: List<TimedLyricLine>,
    words: List<TimedWord>,
    index: Int
): List<TimedWord> {
    val line = lines[index]
    val nextStart = lines.drop(index + 1).firstOrNull { it.speakerId == line.speakerId }?.startMs ?: Long.MAX_VALUE
    val matchingWords = words.filter {
        it.speakerId == line.speakerId && it.startMs >= line.startMs && it.startMs < nextStart
    }
    if (matchingWords.isNotEmpty() || line.speakerId == null) return matchingWords
    return words.filter { it.startMs >= line.startMs && it.startMs < nextStart }
}

@Composable
private fun LyricLineContent(
    line: TimedLyricLine,
    pronunciation: TimedLyricLine?,
    words: List<TimedWord>,
    pronunciationWords: List<TimedWord>,
    displayMode: Int,
    wordByWord: Boolean,
    positionMs: Long,
    distanceFromActive: Int,
    rightAligned: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val showPronunciation = displayMode != 0 && !pronunciation?.text.isNullOrBlank()
    val showOriginal = displayMode != 1 || !showPronunciation
    Column(modifier, horizontalAlignment = if (rightAligned) Alignment.End else Alignment.Start) {
        if (showPronunciation) {
            if (wordByWord && pronunciationWords.isNotEmpty()) {
                KaraokeLine(
                    words = pronunciationWords,
                    positionMs = positionMs,
                    distanceFromActive = distanceFromActive,
                    rightAligned = rightAligned,
                    onClick = onClick
                )
            } else {
                PlainLyricLine(
                    text = pronunciation?.text.orEmpty(),
                    distanceFromActive = distanceFromActive,
                    rightAligned = rightAligned,
                    onClick = onClick
                )
            }
        }
        if (showOriginal) {
            val originalFontSize = if (showPronunciation) 23.sp else 30.sp
            val originalLineHeight = if (showPronunciation) 31.sp else 38.sp
            if (wordByWord && words.isNotEmpty()) {
                KaraokeLine(
                    words = words,
                    positionMs = positionMs,
                    distanceFromActive = distanceFromActive,
                    fontSize = originalFontSize,
                    lineHeight = originalLineHeight,
                    rightAligned = rightAligned,
                    onClick = onClick
                )
            } else {
                PlainLyricLine(
                    text = line.text,
                    distanceFromActive = distanceFromActive,
                    fontSize = originalFontSize,
                    lineHeight = originalLineHeight,
                    rightAligned = rightAligned,
                    onClick = onClick
                )
            }
        }
    }
}

private data class MotionArtworkVideoState(
    val path: String,
    var zoomed: Boolean,
    var videoWidth: Int = 0,
    var videoHeight: Int = 0
)

@Composable
private fun PlayerArtworkSurface(
    artwork: Bitmap?,
    motionPath: String?,
    motionBytes: ByteArray?,
    streamEnabled: Boolean,
    bridgePort: Int,
    seed: Int,
    modifier: Modifier,
    zoomed: Boolean
) {
    Box(modifier) {
        when {
            motionPath != null && motionPath.endsWith(".mp4", true) &&
                (streamEnabled || motionPath.startsWith("file:")) -> {
                artwork?.let {
                    Image(it.asImageBitmap(), "Album artwork", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                fun configureVideoArtwork(view: VideoView) {
                    val state = view.tag as? MotionArtworkVideoState
                    if (state?.path == motionPath) {
                        if (state.zoomed != zoomed) {
                            state.zoomed = zoomed
                            view.post { updateMotionArtworkVideoScale(view, state) }
                        }
                        return
                    }

                    val newState = MotionArtworkVideoState(motionPath, zoomed)
                    view.tag = newState
                    view.scaleX = 1f
                    view.scaleY = 1f
                    view.visibility = android.view.View.VISIBLE
                    val videoUri = if (motionPath.startsWith("file:")) Uri.parse(motionPath) else Uri.parse(
                        "http://127.0.0.1:$bridgePort/art?path=" +
                            URLEncoder.encode(motionPath, StandardCharsets.UTF_8.name())
                    )
                    view.setVideoURI(videoUri)
                    view.setOnPreparedListener { player ->
                        player.isLooping = true
                        newState.videoWidth = player.videoWidth
                        newState.videoHeight = player.videoHeight
                        view.post {
                            updateMotionArtworkVideoScale(view, newState)
                            view.start()
                        }
                    }
                    view.setOnErrorListener { _, _, _ ->
                        view.visibility = android.view.View.GONE
                        true
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context -> VideoView(context).also(::configureVideoArtwork) },
                    update = ::configureVideoArtwork,
                    onRelease = { it.stopPlayback(); it.tag = null }
                )
            }
            motionBytes != null && motionPath != null && !motionPath.endsWith(".mp4", true) -> {
                artwork?.let {
                    Image(it.asImageBitmap(), "Album artwork", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        ImageView(context).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            if (android.os.Build.VERSION.SDK_INT >= 28) {
                                val drawable = runCatching {
                                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(motionBytes)))
                                }.getOrNull()
                                if (drawable != null) {
                                    setImageDrawable(drawable)
                                    (drawable as? Animatable)?.start()
                                } else setImageBitmap(BitmapFactory.decodeByteArray(motionBytes, 0, motionBytes.size))
                            } else {
                                setImageBitmap(BitmapFactory.decodeByteArray(motionBytes, 0, motionBytes.size))
                            }
                        }
                    },
                    onRelease = {
                        (it.drawable as? Animatable)?.stop()
                        it.setImageDrawable(null)
                    }
                )
            }
            artwork != null -> Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = "Album artwork",
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            else -> Art(Modifier.fillMaxSize(), seed)
        }
    }
}

private fun updateMotionArtworkVideoScale(view: VideoView, state: MotionArtworkVideoState) {
    view.scaleX = 1f
    view.scaleY = 1f
    if (state.videoWidth <= 0 || state.videoHeight <= 0) return

    val container = view.parent as? android.view.View
    val width = (container?.width?.takeIf { it > 0 } ?: view.width).toFloat()
    val height = (container?.height?.takeIf { it > 0 } ?: view.height).toFloat()
    if (width <= 0f || height <= 0f) return

    val videoAspect = state.videoWidth.toFloat() / state.videoHeight
    val containerAspect = width / height
    val scale = maxOf(videoAspect / containerAspect, containerAspect / videoAspect)
    view.scaleX = scale
    view.scaleY = scale
}

private fun transliterateLyrics(
    lines: List<TimedLyricLine>,
    words: List<TimedWord>
): Pair<List<TimedLyricLine>, List<TimedWord>> {
    val transliterator = android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII")
    fun containsNonLatin(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val script = Character.UnicodeScript.of(codePoint)
            if (script != Character.UnicodeScript.LATIN &&
                script != Character.UnicodeScript.COMMON &&
                script != Character.UnicodeScript.INHERITED
            ) return true
            index += Character.charCount(codePoint)
        }
        return false
    }

    val pronunciationLines = lines.map { line ->
        line.copy(text = if (containsNonLatin(line.text)) transliterator.transliterate(line.text).trim() else "")
    }
    val pronunciationWords = words.map { word ->
        word.copy(text = transliterator.transliterate(word.text).trim())
    }
    return pronunciationLines to pronunciationWords
}

/**
 * Reads Apple Music-style TTML lyric documents. Handles clock values (hh:mm:ss.mmm),
 * seconds (s), milliseconds (ms), and nested span text. TTML karaoke word timings
 * are flattened to their containing paragraph timing in this first implementation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeLine(
    words: List<TimedWord>,
    positionMs: Long,
    distanceFromActive: Int,
    fontSize: TextUnit = 30.sp,
    lineHeight: TextUnit = 38.sp,
    rightAligned: Boolean = false,
    onClick: () -> Unit
) {
    val active = distanceFromActive == 0
    val distance = kotlin.math.abs(distanceFromActive).coerceAtMost(4)
    val dim = Color.White.copy(alpha = .52f)
    val bright = Color.White
    val blurRadius by animateDpAsState(if (active) 0.dp else (distance * .45f).dp, tween(400), label = "lyric-blur")
    val scale by animateFloatAsState(if (active) 1f else 1f - distance * .005f, tween(400), label = "lyric-scale")
    val lineAlpha by animateFloatAsState(if (active) 1f else .9f - distance * .06f, tween(400), label = "lyric-alpha")
    // A line that has just been sung fades back to the dim colour instead of snapping.
    val sungMix by animateFloatAsState(if (active) 1f else 0f, tween(400), label = "lyric-sung")
    val sung = lerp(dim, bright, sungMix)
    val feather = 0.30f

    FlowRow(
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                alpha = lineAlpha
                scaleX = scale
                scaleY = scale
                transformOrigin = if (rightAligned) TransformOrigin(1f, .5f) else TransformOrigin(0f, .5f)
            }
            .blur(blurRadius)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = if (rightAligned) Arrangement.spacedBy(9.dp, Alignment.End) else Arrangement.spacedBy(9.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        words.forEach { word ->
            val span = (word.endMs - word.startMs).coerceAtLeast(160L)
            val progress = ((positionMs - word.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            val fraction = if (active) progress else if (positionMs >= word.endMs) 1f else 0f
            // Position is already interpolated every frame, so no extra animation is layered on top:
            // the wipe follows the music exactly. A soft feathered edge gives the dim-to-bright glow.
            val brush = when {
                fraction <= 0f -> Brush.horizontalGradient(listOf(dim, dim))
                fraction >= 1f -> Brush.horizontalGradient(listOf(sung, sung))
                else -> {
                    val edge = fraction * (1f + feather)
                    val from = (edge - feather).coerceIn(0f, 1f)
                    val to = edge.coerceIn(0f, 1f)
                    Brush.horizontalGradient(colorStops = arrayOf(0f to sung, from to sung, to to dim, 1f to dim))
                }
            }
            val lift = if (active) progress * progress * (3f - 2f * progress) else 0f
            Text(
                text = word.text,
                modifier = Modifier.graphicsLayer { translationY = -3f * density * lift },
                style = TextStyle(
                    brush = brush,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    lineHeight = lineHeight
                )
            )
        }
    }
}

/** Fallback for TTML paragraphs without word-level timing. */
@Composable
private fun PlainLyricLine(
    text: String,
    distanceFromActive: Int,
    fontSize: TextUnit = 30.sp,
    lineHeight: TextUnit = 38.sp,
    rightAligned: Boolean = false,
    onClick: () -> Unit
) {
    val active = distanceFromActive == 0
    val distance = kotlin.math.abs(distanceFromActive).coerceAtMost(4)
    val blurRadius by animateDpAsState(if (active) 0.dp else (distance * .45f).dp, tween(400), label = "lyric-blur")
    val scale by animateFloatAsState(if (active) 1f else 1f - distance * .005f, tween(400), label = "lyric-scale")
    val alpha by animateFloatAsState(if (active) 1f else .9f - distance * .06f, tween(400), label = "lyric-alpha")
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = if (rightAligned) TransformOrigin(1f, .5f) else TransformOrigin(0f, .5f)
            }
            .blur(blurRadius)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        color = Color.White,
        textAlign = if (rightAligned) TextAlign.End else TextAlign.Start,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        lineHeight = lineHeight
    )
}

private fun songTitle(song: RemoteSong?): String = song?.name?.substringBeforeLast('.') ?: "Now playing"

private fun ttmlSpeaker(parser: XmlPullParser): String? =
    parser.getAttributeValue("http://www.w3.org/ns/ttml#metadata", "agent")
        ?: parser.getAttributeValue(null, "agent")
        ?: parser.getAttributeValue(null, "speaker")
        ?: parser.getAttributeValue(null, "who")

private fun parseTtml(text: String): List<TimedLyricLine> {
    if (text.isBlank()) return emptyList()
    return try {
        val parser = Xml.newPullParser()
        parser.setInput(text.reader())
        val result = mutableListOf<TimedLyricLine>()
        var event = parser.eventType
        var paragraphDepth = -1
        var paragraphStart = 0L
        var paragraphSpeaker: String? = null
        var paragraphText = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name.equals("p", true)) {
                        paragraphDepth = parser.depth
                        paragraphStart = parseTtmlTime(
                            parser.getAttributeValue(null, "begin")
                                ?: parser.getAttributeValue("http://www.w3.org/ns/ttml#parameter", "begin")
                        ) ?: 0L
                        paragraphSpeaker = ttmlSpeaker(parser)
                        paragraphText = StringBuilder()
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (paragraphDepth >= 0) paragraphText.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("p", true) && paragraphDepth == parser.depth) {
                        val line = paragraphText.toString().replace(Regex("\\s+"), " ").trim()
                        if (line.isNotBlank()) result += TimedLyricLine(paragraphStart, line, paragraphSpeaker)
                        paragraphDepth = -1
                    }
                }
            }
            event = parser.next()
        }
        result.distinctBy { Triple(it.startMs, it.text, it.speakerId) }.sortedBy { it.startMs }
    } catch (_: Exception) {
        emptyList()
    }
}


private fun parseTtmlWords(text: String): List<TimedWord> {
    if (text.isBlank()) return emptyList()
    data class SpanFrame(
        val startMs: Long,
        val endMs: Long?,
        val hasTiming: Boolean,
        val speakerId: String?,
        var hasTimedChild: Boolean = false,
        val text: StringBuilder = StringBuilder()
    )
    return try {
        val parser = Xml.newPullParser()
        parser.setInput(text.reader())
        val words = mutableListOf<TimedWord>()
        val stack = mutableListOf<SpanFrame>()
        var paragraphStart = 0L
        var paragraphSpeaker: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.equals("p", true) -> {
                        paragraphStart = parseTtmlTime(parser.getAttributeValue(null, "begin")
                            ?: parser.getAttributeValue("http://www.w3.org/ns/ttml#parameter", "begin")) ?: 0L
                        paragraphSpeaker = ttmlSpeaker(parser)
                    }
                    parser.name.equals("span", true) -> {
                        val rawStart = parseTtmlTime(parser.getAttributeValue(null, "begin"))
                        val rawEnd = parseTtmlTime(parser.getAttributeValue(null, "end"))
                        val rawDur = parseTtmlTime(parser.getAttributeValue(null, "dur"))
                        val startMs = when {
                            rawStart == null -> stack.lastOrNull()?.startMs ?: paragraphStart
                            rawStart < paragraphStart -> paragraphStart + rawStart
                            else -> rawStart
                        }
                        val endMs = when {
                            rawEnd != null && rawEnd < paragraphStart -> paragraphStart + rawEnd
                            rawEnd != null -> rawEnd
                            rawDur != null -> startMs + rawDur
                            else -> null
                        }
                        val hasTiming = rawStart != null || rawEnd != null || rawDur != null
                        if (hasTiming && stack.isNotEmpty()) stack.last().hasTimedChild = true
                        val speakerId = ttmlSpeaker(parser) ?: stack.lastOrNull()?.speakerId ?: paragraphSpeaker
                        stack += SpanFrame(startMs, endMs, hasTiming, speakerId)
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (stack.isNotEmpty()) stack.last().text.append(parser.text)
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("span", true) && stack.isNotEmpty()) {
                    val frame = stack.removeAt(stack.lastIndex)
                    val value = frame.text.toString().replace(Regex("\\s+"), " ").trim()
                    val finish = frame.endMs ?: (frame.startMs + 520L)
                    if (frame.hasTiming && !frame.hasTimedChild && value.isNotBlank() && finish > frame.startMs) {
                        words += TimedWord(frame.startMs, finish, value, frame.speakerId)
                    }
                    if (stack.isNotEmpty() && value.isNotBlank()) stack.last().text.append(value).append(' ')
                }
            }
            event = parser.next()
        }
        words.distinctBy { listOf(it.startMs, it.endMs, it.text, it.speakerId) }.sortedBy { it.startMs }
    } catch (_: Exception) { emptyList() }
}

/** Creates approximate word timings for TTML paragraphs without word spans.
 * Actual TTML word timestamps take priority.
 */
private fun estimateTimedWords(lines: List<TimedLyricLine>): List<TimedWord> {
    if (lines.isEmpty()) return emptyList()
    val result = mutableListOf<TimedWord>()
    lines.forEachIndexed { index, line ->
        val tokens = Regex("\\S+").findAll(line.text).map { it.value }.toList()
        if (tokens.isEmpty()) return@forEachIndexed
        val start = line.startMs.coerceAtLeast(0L)
        val next = lines.drop(index + 1).firstOrNull { it.speakerId == line.speakerId }?.startMs
        val end = if (next != null && next > start + 250L) next else start + 3_200L
        val usable = (end - start).coerceAtLeast(tokens.size * 140L)
        val weights = tokens.map { it.length.coerceAtLeast(1).toLong() }
        val totalWeight = weights.sum().coerceAtLeast(1L)
        var cursor = start
        tokens.forEachIndexed { tokenIndex, token ->
            val slice = if (tokenIndex == tokens.lastIndex) end - cursor
                else (usable * weights[tokenIndex] / totalWeight).coerceAtLeast(140L)
            val finish = (cursor + slice).coerceAtMost(end.coerceAtLeast(cursor + 140L))
            result += TimedWord(cursor, finish, token, line.speakerId)
            cursor = finish
        }
    }
    return result
}

private fun timedWordAnnotated(
    lineIndex: Int,
    lines: List<TimedLyricLine>,
    words: List<TimedWord>,
    position: Long
): AnnotatedString {
    val line = lines.getOrNull(lineIndex)
    val start = line?.startMs ?: 0L
    val end = lines.drop(lineIndex + 1).firstOrNull { it.speakerId == line?.speakerId }?.startMs ?: Long.MAX_VALUE
    val lineWords = words.filter { it.speakerId == line?.speakerId && it.startMs >= start && it.startMs < end }
    if (lineWords.isEmpty()) return AnnotatedString(line?.text.orEmpty())
    return buildAnnotatedString {
        lineWords.forEachIndexed { index, word ->
            val span = (word.endMs - word.startMs).coerceAtLeast(1L)
            // Continuously wipe a silver-white highlight across each word rather than
            // switching the entire word on at its start timestamp.
            val fraction = ((position - word.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            val dim = Color.White.copy(alpha = .30f)
            val silver = Color(0xFFE8EAF2)
            val bright = Color(0xFFFFFEFF)
            val stops = when {
                fraction <= 0f -> arrayOf(0f to dim, 1f to dim)
                fraction >= 1f -> arrayOf(0f to silver, 1f to silver)
                else -> arrayOf(
                    0f to bright,
                    fraction to bright,
                    (fraction + .012f).coerceAtMost(1f) to silver,
                    1f to dim
                )
            }
            withStyle(SpanStyle(
                brush = Brush.horizontalGradient(colorStops = stops),
                fontWeight = FontWeight.Bold
            )) { append(word.text) }
            if (index != lineWords.lastIndex) append(" ")
        }
    }
}

private fun parseTtmlTime(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    val v = value.trim()
    return try {
        when {
            v.endsWith("ms", true) -> v.dropLast(2).toDouble().let { it.toLong() }
            v.endsWith("s", true) -> v.dropLast(1).toDouble().let { (it * 1000.0).toLong() }
            v.contains(":") -> {
                val parts = v.split(":")
                when (parts.size) {
                    3 -> {
                        val h = parts[0].toDouble()
                        val m = parts[1].toDouble()
                        val sec = parts[2].toDouble()
                        ((h * 3600.0 + m * 60.0 + sec) * 1000.0).toLong()
                    }
                    2 -> {
                        val minutes = parts[0].toDouble()
                        val seconds = parts[1].toDouble()
                        ((minutes * 60.0 + seconds) * 1000.0).toLong()
                    }
                    else -> null
                }
            }
            v.toDoubleOrNull() != null -> (v.toDouble() * 1000.0).toLong()
            else -> null
        }
    } catch (_: Exception) { null }
}

private fun sourceQualityLabel(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "flac", "alac" -> "Lossless source"
    "wav" -> "Uncompressed source"
    "m4a", "mp4", "aac" -> "AAC / M4A source"
    "mp3" -> "MP3 source"
    "ogg", "opus" -> "Ogg / Opus source"
    else -> "Source info"
}

@Composable
private fun Art(modifier: Modifier, seed: Int, artwork: android.graphics.Bitmap? = null) {
    val sets = listOf(
        listOf(Color(0xFFB66A85), Color(0xFF3C263C)),
        listOf(Color(0xFF6D7CA8), Color(0xFF252B46)),
        listOf(Color(0xFFB68B5A), Color(0xFF49352C)),
        listOf(Color(0xFF5B9A8C), Color(0xFF203B3A))
    )
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(sets[kotlin.math.abs(seed % sets.size)])),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Album, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.fillMaxSize(.35f))
    }
}
private fun clock(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}


private fun binRemainingLabel(item: BinItem, now: Long, autoDelete: Boolean): String {
    if (!autoDelete) return "Kept until you delete it"
    val left = item.deletedAt + BIN_RETENTION_MS - now
    if (left <= 0L) return "Expired · deleted when the router is connected"
    val hours = left / 3_600_000L
    val minutes = (left % 3_600_000L) / 60_000L
    return "Restore within ${hours}h ${minutes}m"
}

/** Three-dot menu shared by library and album rows. saveState: -1 hidden, 0 can save, 1 already saved. */
@Composable
private fun TrackMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    saveState: Int,
    onSaveOffline: () -> Unit,
    onRemoveCloud: (() -> Unit)?,
    onRemoveDownload: (() -> Unit)?,
    liked: Boolean = false,
    onToggleLike: (() -> Unit)? = null
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (onToggleLike != null) {
            DropdownMenuItem(text = { Text(if (liked) "Remove from favourites" else "Favourite") },
                onClick = { onDismiss(); onToggleLike() },
                leadingIcon = { Icon(if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = Pink) })
        }
        DropdownMenuItem(text = { Text("Play next") }, onClick = { onDismiss(); onPlayNext() },
            leadingIcon = { Icon(Icons.Default.SkipNext, null) })
        DropdownMenuItem(text = { Text("Add to queue") }, onClick = { onDismiss(); onQueue() },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) })
        DropdownMenuItem(text = { Text("Add to playlist") }, onClick = { onDismiss(); onAddToPlaylist() },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) })
        if (saveState >= 0) {
            DropdownMenuItem(text = { Text(if (saveState == 1) "Saved offline" else "Save offline") }, enabled = saveState == 0,
                onClick = { onDismiss(); onSaveOffline() }, leadingIcon = { Icon(Icons.Default.Download, null) })
        }
        if (onRemoveCloud != null) {
            DropdownMenuItem(text = { Text("Remove from cloud", color = Color(0xFFFF8A80)) },
                onClick = { onDismiss(); onRemoveCloud() },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80)) })
        }
        if (onRemoveDownload != null) {
            DropdownMenuItem(text = { Text("Remove download", color = Color(0xFFFF8A80)) },
                onClick = { onDismiss(); onRemoveDownload() },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8A80)) })
        }
    }
}

/** List of songs saved on this phone, with artwork read from the saved copy. */
@Composable
private fun OfflineTrackList(
    pairs: List<Pair<OfflineTrack, RemoteSong>>,
    arts: Map<String, android.graphics.Bitmap>,
    artKey: (OfflineTrack) -> String,
    isLiked: (RemoteSong) -> Boolean,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onLoadArt: suspend (OfflineTrack) -> Unit,
    onPlay: (Int) -> Unit,
    onToggleLike: (RemoteSong) -> Unit,
    onPlayNext: (RemoteSong) -> Unit,
    onQueue: (RemoteSong) -> Unit,
    onAddToPlaylist: (RemoteSong) -> Unit,
    onRemove: (OfflineTrack) -> Unit
) {
    if (pairs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nothing here yet.", color = Grey)
        }
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPadding)) {
        itemsIndexed(pairs, key = { index, pair -> "${index}_${pair.first.audioPath}" }) { index, pair ->
            val track = pair.first
            val song = pair.second
            val art = arts[artKey(track)]
            if (art == null) LaunchedEffect(track.audioPath) { onLoadArt(track) }
            var menuOpen by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().clickable { onPlay(index) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (art != null) Image(art.asImageBitmap(), null, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                else Art(Modifier.size(52.dp), track.albumKey.hashCode())
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.name.substringBeforeLast('.'), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.artist} · ${track.album}", color = Grey, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (isLiked(song)) Icon(Icons.Default.Favorite, null, tint = Pink, modifier = Modifier.size(16.dp))
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreHoriz, null, tint = Grey) }
                    TrackMenu(
                        expanded = menuOpen, onDismiss = { menuOpen = false },
                        onPlayNext = { onPlayNext(song) }, onQueue = { onQueue(song) },
                        onAddToPlaylist = { onAddToPlaylist(song) },
                        saveState = -1, onSaveOffline = {},
                        onRemoveCloud = null, onRemoveDownload = { onRemove(track) },
                        liked = isLiked(song), onToggleLike = { onToggleLike(song) }
                    )
                }
            }
            HorizontalDivider(color = Color(0xFF302B32))
        }
    }
}


/** Apple Music style list row: square rounded artwork, title, grey subtitle, inset divider. */
@Composable
private fun SongListRow(
    art: android.graphics.Bitmap?,
    seed: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    round: Boolean = false,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(56.dp).clip(if (round) RoundedCornerShape(50) else RoundedCornerShape(6.dp))) {
            if (art != null) Image(art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            else Art(Modifier.fillMaxSize(), seed)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Grey, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
    HorizontalDivider(Modifier.padding(start = 86.dp), color = Color(0xFF2C2C2E))
}
