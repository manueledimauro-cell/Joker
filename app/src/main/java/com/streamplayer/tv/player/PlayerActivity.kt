package com.streamplayer.tv.player

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.streamplayer.tv.data.NetworkModule

/**
 * Player a schermo intero.
 * Telecomando:
 *  - Diretta: CH+/CH- oppure Su/Giù (con controlli nascosti) per cambiare canale.
 *  - Film/Serie: Sinistra/Destra (con controlli nascosti), REW/FF per -10s/+10s.
 *  - OK: mostra i controlli (Play/Pausa, avanti/indietro). Indietro: nasconde i controlli o esce.
 */
@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var overlayView: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val hideOverlay = Runnable { overlayView.visibility = View.GONE }

    private var isLive = false
    private var items: List<PlayItem> = emptyList()
    private var resumeIndex = 0
    private var resumePosition = C.TIME_UNSET

    /** Indici dei canali per cui si è già passati al flusso .m3u8. */
    private val fallbackUsed = mutableSetOf<Int>()

    /** Tasti consumati in ACTION_DOWN: consumiamo anche il relativo ACTION_UP. */
    private val consumedKeys = mutableSetOf<Int>()

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            showOverlay(mediaItem?.mediaMetadata?.title)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = player ?: return
            if (playbackState == Player.STATE_ENDED) {
                if (isLive) {
                    // Il flusso live si è interrotto: riconnessione.
                    p.seekToDefaultPosition(p.currentMediaItemIndex)
                    p.prepare()
                    p.play()
                } else {
                    finish()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val p = player ?: return
            val index = p.currentMediaItemIndex
            val item = items.getOrNull(index)

            // Diretta: fallback da .ts a .m3u8
            if (isLive && item?.fallbackUrl != null && fallbackUsed.add(index)) {
                p.replaceMediaItem(index, item.toMediaItem(useFallback = true))
                p.prepare()
                p.play()
                Toast.makeText(this@PlayerActivity, "Flusso .ts non disponibile, provo .m3u8…", Toast.LENGTH_SHORT).show()
                return
            }

            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                p.seekToDefaultPosition()
                p.prepare()
                return
            }

            Toast.makeText(
                this@PlayerActivity,
                "Errore di riproduzione: ${error.errorCodeName}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        items = PlayerQueue.items
        if (items.isEmpty()) {
            finish()
            return
        }
        isLive = PlayerQueue.isLive
        resumeIndex = savedInstanceState?.getInt(STATE_INDEX) ?: PlayerQueue.startIndex
        resumePosition = savedInstanceState?.getLong(STATE_POSITION, C.TIME_UNSET) ?: C.TIME_UNSET

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        playerView = PlayerView(this).apply {
            useController = true
            controllerShowTimeoutMs = 4000
            controllerAutoShow = true
            keepScreenOn = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            setShowNextButton(items.size > 1)
            setShowPreviousButton(items.size > 1)
            setShowFastForwardButton(!isLive)
            setShowRewindButton(!isLive)
        }

        val pad = dp(14)
        overlayView = TextView(this).apply {
            setTextColor(0xFFE8B54A.toInt()) // oro "jolly"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setBackgroundColor(0xCC0B0A0F.toInt())
            setPadding(pad * 2, pad, pad * 2, pad)
            maxLines = 2
            visibility = View.GONE
        }

        root.addView(
            playerView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        root.addView(
            overlayView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply { setMargins(dp(32), dp(32), dp(32), 0) }
        )
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        if (items.isNotEmpty() && player == null) initializePlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        player?.let {
            resumeIndex = it.currentMediaItemIndex
            resumePosition = if (isLive) C.TIME_UNSET else it.currentPosition
        }
        outState.putInt(STATE_INDEX, resumeIndex)
        outState.putLong(STATE_POSITION, resumePosition)
    }

    // ---------------------------------------------------------------- Player

    private fun initializePlayer() {
        val okHttpFactory = OkHttpDataSource.Factory(NetworkModule.client(this))
            .setUserAgent(NetworkModule.USER_AGENT)
        val dataSourceFactory = DefaultDataSource.Factory(this, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val renderersFactory = DefaultRenderersFactory(this).setEnableDecoderFallback(true)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .build()

        exo.addListener(listener)
        val mediaItems = items.mapIndexed { i, item -> item.toMediaItem(useFallback = i in fallbackUsed) }
        val start = resumeIndex.coerceIn(0, mediaItems.size - 1)
        exo.setMediaItems(mediaItems, start, if (isLive) C.TIME_UNSET else resumePosition)
        exo.playWhenReady = true
        exo.prepare()

        playerView.player = exo
        player = exo
        showOverlay(items[start].title)
    }

    private fun releasePlayer() {
        player?.let {
            resumeIndex = it.currentMediaItemIndex
            resumePosition = if (isLive) C.TIME_UNSET else it.currentPosition
            it.removeListener(listener)
            it.release()
        }
        player = null
        if (::playerView.isInitialized) playerView.player = null
    }

    private fun PlayItem.toMediaItem(useFallback: Boolean): MediaItem {
        val uri = if (useFallback && fallbackUrl != null) fallbackUrl else url
        val builder = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
        if (uri.endsWith(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    // ---------------------------------------------------------------- Telecomando

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val p = player ?: return super.dispatchKeyEvent(event)
        val keyCode = event.keyCode

        if (event.action == KeyEvent.ACTION_UP && consumedKeys.remove(keyCode)) {
            return true
        }

        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN && playerView.isControllerFullyVisible) {
                playerView.hideController()
                consumedKeys.add(keyCode)
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            val controlsVisible = playerView.isControllerFullyVisible
            val handled = when (keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP -> if (isLive) { nextChannel(); true } else false
                KeyEvent.KEYCODE_CHANNEL_DOWN -> if (isLive) { previousChannel(); true } else false
                KeyEvent.KEYCODE_DPAD_UP -> if (isLive && !controlsVisible) { nextChannel(); true } else false
                KeyEvent.KEYCODE_DPAD_DOWN -> if (isLive && !controlsVisible) { previousChannel(); true } else false
                KeyEvent.KEYCODE_DPAD_RIGHT -> if (!isLive && !controlsVisible) { seek(forward = true); true } else false
                KeyEvent.KEYCODE_DPAD_LEFT -> if (!isLive && !controlsVisible) { seek(forward = false); true } else false
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> if (!isLive) { seek(forward = true); true } else false
                KeyEvent.KEYCODE_MEDIA_REWIND -> if (!isLive) { seek(forward = false); true } else false
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    if (isLive) nextChannel() else if (p.hasNextMediaItem()) p.seekToNextMediaItem()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    if (isLive) previousChannel() else p.seekToPrevious()
                    true
                }
                else -> false
            }
            if (handled) {
                consumedKeys.add(keyCode)
                return true
            }
        }

        return playerView.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
    }

    private fun nextChannel() {
        val p = player ?: return
        if (p.mediaItemCount <= 1) return
        if (p.hasNextMediaItem()) p.seekToNextMediaItem() else p.seekToDefaultPosition(0)
        p.play()
    }

    private fun previousChannel() {
        val p = player ?: return
        if (p.mediaItemCount <= 1) return
        if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem() else p.seekToDefaultPosition(p.mediaItemCount - 1)
        p.play()
    }

    private fun seek(forward: Boolean) {
        val p = player ?: return
        if (forward) p.seekForward() else p.seekBack()
        val duration = p.duration
        val position = p.currentPosition
        val arrow = if (forward) "⏩" else "⏪"
        val text = if (duration != C.TIME_UNSET && duration > 0) {
            "$arrow  ${formatTime(position)} / ${formatTime(duration)}"
        } else {
            "$arrow  ${formatTime(position)}"
        }
        showOverlay(text, prefixChannelNumber = false)
    }

    // ---------------------------------------------------------------- Overlay

    private fun showOverlay(text: CharSequence?, prefixChannelNumber: Boolean = true) {
        if (text.isNullOrBlank()) return
        val prefix = if (isLive && prefixChannelNumber) {
            player?.let { "${it.currentMediaItemIndex + 1}. " } ?: ""
        } else ""
        overlayView.text = prefix + text
        overlayView.visibility = View.VISIBLE
        handler.removeCallbacks(hideOverlay)
        handler.postDelayed(hideOverlay, OVERLAY_MS)
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val SEEK_MS = 10_000L
        private const val OVERLAY_MS = 4_000L
        private const val STATE_INDEX = "state_index"
        private const val STATE_POSITION = "state_position"
    }
}
