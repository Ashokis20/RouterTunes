package com.ashok.routertunes

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.graphics.Bitmap
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

/** Foreground media session for notification shade and lock-screen transport controls. */
class PlaybackNotificationService : Service() {
    private lateinit var session: MediaSessionCompat
    private var title: String = "RouterTunes"
    private var artist: String = "Playing from your library"
    private var isPlaying = false
    private var positionMs = 0L
    private var durationMs = 0L
    private var albumArt: Bitmap? = null
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        session = MediaSessionCompat(this, "RouterTunesPlayback").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { actionHandler?.invoke(ACTION_PLAY) }
                override fun onPause() { actionHandler?.invoke(ACTION_PAUSE) }
                override fun onSkipToNext() { actionHandler?.invoke(ACTION_NEXT) }
                override fun onSkipToPrevious() { actionHandler?.invoke(ACTION_PREVIOUS) }
                override fun onSeekTo(pos: Long) { actionHandler?.invoke("$ACTION_SEEK:$pos") }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> actionHandler?.invoke(ACTION_PLAY)
            ACTION_PAUSE -> actionHandler?.invoke(ACTION_PAUSE)
            ACTION_NEXT -> actionHandler?.invoke(ACTION_NEXT)
            ACTION_PREVIOUS -> actionHandler?.invoke(ACTION_PREVIOUS)
            ACTION_SEEK -> actionHandler?.invoke("$ACTION_SEEK:${intent.getLongExtra(EXTRA_POSITION, 0L)}")
            ACTION_PROGRESS -> {
                positionMs = intent.getLongExtra(EXTRA_POSITION, positionMs)
                durationMs = intent.getLongExtra(EXTRA_DURATION, durationMs)
                isPlaying = intent.getBooleanExtra(EXTRA_PLAYING, isPlaying)
                updateSession()
                return START_NOT_STICKY
            }
        }
        intent?.getStringExtra(EXTRA_TITLE)?.let { title = it }
        intent?.getStringExtra(EXTRA_ARTIST)?.let { artist = it }
        isPlaying = intent?.getBooleanExtra(EXTRA_PLAYING, isPlaying) ?: isPlaying
        positionMs = intent?.getLongExtra(EXTRA_POSITION, positionMs) ?: positionMs
        durationMs = intent?.getLongExtra(EXTRA_DURATION, durationMs) ?: durationMs
        albumArt = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_ART, Bitmap::class.java) ?: albumArt
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra<Bitmap>(EXTRA_ART) ?: albumArt
        }
        val notification = buildNotification()
        if (!foregroundStarted) {
            startForeground(NOTIFICATION_ID, notification)
            foregroundStarted = true
        } else {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        }
        updateSession()
        return START_NOT_STICKY
    }

    private fun updateSession() {
        session.setMetadata(MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
            .apply { albumArt?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) } }
            .build())
        session.setPlaybackState(PlaybackStateCompat.Builder()
            .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_SEEK_TO)
            .setState(if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                positionMs, if (isPlaying) 1f else 0f)
            .build())
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(this, 10,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(open)
            .setLargeIcon(albumArt)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Previous", actionPending(ACTION_PREVIOUS, 1))
            .addAction(if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play", actionPending(if (isPlaying) ACTION_PAUSE else ACTION_PLAY, 2))
            .addAction(android.R.drawable.ic_media_next, "Next", actionPending(ACTION_NEXT, 3))
            .setStyle(MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun actionPending(action: String, request: Int) = PendingIntent.getService(
        this, request, Intent(this, PlaybackNotificationService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Music playback", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Playback controls for RouterTunes"
                setShowBadge(false)
            })
        }
    }

    override fun onDestroy() {
        if (::session.isInitialized) { session.isActive = false; session.release() }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY = "com.ashok.routertunes.PLAY"
        const val ACTION_PAUSE = "com.ashok.routertunes.PAUSE"
        const val ACTION_NEXT = "com.ashok.routertunes.NEXT"
        const val ACTION_PREVIOUS = "com.ashok.routertunes.PREVIOUS"
        const val ACTION_SEEK = "com.ashok.routertunes.SEEK"
        private const val ACTION_PROGRESS = "com.ashok.routertunes.PROGRESS"
        private const val CHANNEL_ID = "routertunes_playback"
        private const val NOTIFICATION_ID = 351
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTIST = "artist"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_POSITION = "position"
        private const val EXTRA_DURATION = "duration"
        private const val EXTRA_ART = "album_art"
        @Volatile var actionHandler: ((String) -> Unit)? = null

        fun start(context: Context, title: String, artist: String, artwork: Bitmap? = null) {
            val i = Intent(context, PlaybackNotificationService::class.java).apply {
                putExtra(EXTRA_TITLE, title); putExtra(EXTRA_ARTIST, artist)
                artwork?.let { putExtra(EXTRA_ART, scaledArt(it)) }
                putExtra(EXTRA_PLAYING, true)
            }
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        }
        fun update(
            context: Context, title: String, artist: String, playing: Boolean,
            position: Long, duration: Long, artwork: Bitmap? = null
        ) {
            val i = Intent(context, PlaybackNotificationService::class.java).apply {
                putExtra(EXTRA_TITLE, title); putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_PLAYING, playing); putExtra(EXTRA_POSITION, position); putExtra(EXTRA_DURATION, duration)
                artwork?.let { putExtra(EXTRA_ART, scaledArt(it)) }
            }
            // The service is already foreground after start(); use startService for metadata ticks
            // to avoid repeatedly restarting the foreground-service notification every second.
            context.startService(i)
        }
        /** Update the MediaSession timeline without rebuilding the notification every second.
         * Rebuilding the notification on every progress tick causes lock-screen controls to flicker.
         */
        fun updateProgress(context: Context, playing: Boolean, position: Long, duration: Long) {
            val i = Intent(context, PlaybackNotificationService::class.java).apply {
                action = ACTION_PROGRESS
                putExtra(EXTRA_PLAYING, playing)
                putExtra(EXTRA_POSITION, position)
                putExtra(EXTRA_DURATION, duration)
            }
            context.startService(i)
        }

        private fun scaledArt(source: Bitmap): Bitmap {
            val side = 320
            if (source.width <= side && source.height <= side) return source
            val scale = minOf(side.toFloat() / source.width, side.toFloat() / source.height)
            return Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1), true)
        }
        fun stop(context: Context) { context.stopService(Intent(context, PlaybackNotificationService::class.java)) }
    }
}
