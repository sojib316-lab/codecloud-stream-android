package bd.codecloud.stream

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import android.util.Base64
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.datasource.rtmp.RtmpDataSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView

enum class Engine { EXO, WEB_EMBED, UNSUPPORTED }

fun engineFor(format: String): Engine = when (format) {
    "hls", "dash", "mpegts", "mp4", "webm", "mov", "mkv",
    "mp3", "aac", "ogg", "wav", "rtsp", "rtmp", "unknown" -> Engine.EXO
    "youtube", "vimeo" -> Engine.WEB_EMBED
    else -> Engine.UNSUPPORTED // flv, srt, udp, avi, webrtc, m3u-playlist
}

fun isAudio(format: String) = format in setOf("mp3", "aac", "ogg", "wav")

@UnstableApi
private fun mediaSource(context: Context, server: StreamServer): MediaSource {
    val item = MediaItem.Builder().setUri(server.url).apply {
        when (server.format) {
            "hls" -> setMimeType(MimeTypes.APPLICATION_M3U8)
            "dash" -> setMimeType(MimeTypes.APPLICATION_MPD)
            "mpegts" -> setMimeType(MimeTypes.VIDEO_MP2T)
        }
    }.build()
    // The Auto Sync Worker wraps every variant/segment in /hls?u=<b64url>
    // and rotates the upstream host when proxying; those segment tokens are
    // bound to the original host, so most proxied segments fail (502/429)
    // and playback freezes on a still frame. Decode u= and fetch the
    // original segment directly (verified: direct segment = 200 TS,
    // proxied = intermittent 502). A browser UA is required upstream.
    val httpFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
        )
        .setAllowCrossProtocolRedirects(true)
    val resolvingFactory = ResolvingDataSource.Factory(httpFactory) { dataSpec ->
        val uri = dataSpec.uri
        val encoded = if (uri.path?.endsWith("/hls") == true)
            uri.getQueryParameter("u") else null
        if (encoded.isNullOrBlank()) {
            dataSpec
        } else {
            try {
                val padded = encoded + "=".repeat((4 - encoded.length % 4) % 4)
                val decoded = String(
                    Base64.decode(padded, Base64.URL_SAFE or Base64.NO_WRAP),
                    Charsets.UTF_8
                )
                if (decoded.startsWith("https://") || decoded.startsWith("http://"))
                    dataSpec.withUri(Uri.parse(decoded)) else dataSpec
            } catch (_: Exception) {
                dataSpec
            }
        }
    }
    val dataFactory = DefaultDataSource.Factory(context, resolvingFactory)
    return when (server.format) {
        "hls" -> HlsMediaSource.Factory(dataFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))
            .createMediaSource(item)
        "dash" -> DashMediaSource.Factory(dataFactory).createMediaSource(item)
        "rtsp" -> RtspMediaSource.Factory().createMediaSource(item)
        "rtmp" -> ProgressiveMediaSource.Factory(RtmpDataSource.Factory()).createMediaSource(item)
        else -> ProgressiveMediaSource.Factory(dataFactory).createMediaSource(item)
    }
}

fun embedUrl(server: StreamServer): String {
    val url = server.url
    return when (server.format) {
        "youtube" -> {
            val id = Regex("""(?:v=|youtu\.be/|/live/|/embed/|/shorts/)([A-Za-z0-9_-]{6,})""")
                .find(url)?.groupValues?.get(1) ?: ""
            "https://www.youtube.com/embed/$id?autoplay=1&playsinline=1"
        }
        "vimeo" -> {
            val id = Regex("""vimeo\.com/(?:video/)?(\d+)""").find(url)?.groupValues?.get(1) ?: ""
            "https://player.vimeo.com/video/$id?autoplay=1"
        }
        else -> url
    }
}

@Composable
fun StreamPlayer(
    channel: Channel,
    server: StreamServer,
    bn: Boolean,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity

    BackHandler(enabled = fullscreen) { onFullscreenChange(false) }

    LaunchedEffect(fullscreen) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (fullscreen)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.let {
                WindowCompat.getInsetsController(it.window, it.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .then(if (fullscreen) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
            .background(Color.Black)
    ) {
        when (engineFor(server.format)) {
            Engine.EXO -> ExoPlayerView(channel, server, bn, fullscreen, onFullscreenChange, onError)
            Engine.WEB_EMBED -> WebEmbedView(server)
            Engine.UNSUPPORTED -> UnsupportedView(server, bn)
        }
    }
}

@UnstableApi
@Composable
private fun ExoPlayerView(
    channel: Channel,
    server: StreamServer,
    bn: Boolean,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var buffering by remember(server.url) { mutableStateOf(true) }
    var playing by remember(server.url) { mutableStateOf(true) }
    var playWhenReady by remember(server.url) { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var retryCount by remember(server.url) { mutableStateOf(0) }
    var gestureLabel by remember { mutableStateOf<String?>(null) }
    var brightness by remember { mutableFloatStateOf(-1f) }
    var resolvedUrl by remember(server.url) { mutableStateOf<String?>(null) }
    LaunchedEffect(server.url) { resolvedUrl = Api.resolvePlayUrl(server.url) }

    val player = remember(resolvedUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaSource(mediaSource(context, server.copy(url = resolvedUrl ?: server.url)))
            playWhenReady = true
            if (resolvedUrl != null) prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayWhenReadyChanged(newPlayWhenReady: Boolean, reason: Int) {
                playWhenReady = newPlayWhenReady
            }
            override fun onPlayerError(error: PlaybackException) {
                // Transient upstream 502/429 used to freeze on a still
                // frame forever; re-prepare a few times before giving up.
                if (retryCount < 5) {
                    retryCount++
                    android.os.Handler(android.os.Looper.getMainLooper())
                        .postDelayed({
                            try {
                                player.prepare()
                                player.play()
                            } catch (_: Exception) { /* released */ }
                        }, 1500L * retryCount)
                } else {
                    onError(error.errorCodeName)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    // Keep the screen on while playback is intended (incl. buffering);
    // clear it when the user pauses or leaves the watch page.
    DisposableEffect(playWhenReady) {
        val window = activity?.window
        if (playWhenReady) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    // Fullscreen must fill the whole landscape screen
                    // (no small centred video with empty bars).
                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                    this.player = player
                }
            },
            update = {
                it.player = player
                it.resizeMode = if (fullscreen)
                    androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                else
                    androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture layer: tap = controls, left vertical = brightness,
        // right vertical = volume, horizontal = seek (fullscreen).
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(fullscreen) {
                    detectTapGestures(onTap = { showControls = !showControls })
                }
                .pointerInput(fullscreen) {
                    if (!fullscreen) return@pointerInput
                    var totalX = 0f
                    var totalY = 0f
                    var startX = 0f
                    detectDragGestures(
                        onDragStart = { offset -> totalX = 0f; totalY = 0f; startX = offset.x },
                        onDragEnd = { gestureLabel = null },
                        onDragCancel = { gestureLabel = null }
                    ) { change, drag ->
                        change.consume()
                        totalX += drag.x; totalY += drag.y
                        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        when {
                            kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.5f -> {
                                val seekMs = (drag.x * 300).toLong()
                                val target = (player.currentPosition + seekMs)
                                    .coerceIn(0, player.duration.coerceAtLeast(0))
                                if (player.duration > 0) player.seekTo(target)
                                gestureLabel = if (bn) "সিক" else "Seek"
                            }
                            startX < size.width / 2f -> {
                                val cur = if (brightness >= 0f) brightness else 0.5f
                                brightness = (cur - drag.y / size.height).coerceIn(0.01f, 1f)
                                activity?.window?.attributes =
                                    activity.window.attributes.apply { screenBrightness = brightness }
                                gestureLabel = "${if (bn) "উজ্জ্বলতা" else "Brightness"} ${(brightness * 100).toInt()}%"
                            }
                            else -> {
                                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val delta = if (drag.y < 0) 1 else -1
                                if (kotlin.math.abs(totalY) > 24f) {
                                    audio.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (cur + delta).coerceIn(0, max), 0
                                    )
                                    totalY = 0f
                                }
                                val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                                gestureLabel = "${if (bn) "ভলিউম" else "Volume"} ${(now * 100 / max.coerceAtLeast(1))}%"
                            }
                        }
                    }
                }
        )

        if (isAudio(server.format)) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("📻", fontSize = 44.sp)
                Text(channel.name, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (bn) "রেডিও চলছে" else "Radio playing", color = Gold, fontSize = 12.sp)
            }
        }

        if (buffering) {
            CircularProgressIndicator(
                color = Gold,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            )
        }
        gestureLabel?.let {
            Text(
                it, color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
                    .background(Color(0xAA000000)).padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        if (showControls) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Color(0x66000000)).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Color.White
                    )
                }
                Text(
                    channel.name, color = Color.White, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                )
                if (activity != null) {
                    IconButton(onClick = {
                        try {
                            activity.enterPictureInPictureMode(
                                android.app.PictureInPictureParams.Builder().build()
                            )
                        } catch (_: Exception) { /* PiP unavailable on this device */ }
                    }) {
                        Icon(Icons.Filled.PictureInPictureAlt, "Picture in picture", tint = Color.White)
                    }
                }
                IconButton(onClick = { onFullscreenChange(!fullscreen) }) {
                    Icon(
                        if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen", tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun WebEmbedView(server: StreamServer) {
    val activity = LocalContext.current as? Activity
    // Embedded players autoplay, incl. fullscreen: keep screen on,
    // clear when leaving the watch page.
    DisposableEffect(server.url) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                loadUrl(embedUrl(server))
            }
        },
        modifier = Modifier.fillMaxSize()
    )
    DisposableEffect(server.url) { onDispose { } }
}

@Composable
private fun UnsupportedView(server: StreamServer, bn: Boolean) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("⚠️", fontSize = 36.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            if (bn) "এই ফরম্যাট (${server.format.uppercase()}) অ্যাপে সরাসরি চলে না"
            else "This format (${server.format.uppercase()}) cannot play directly in the app",
            color = Color.White, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (bn) "অন্য সার্ভার বেছে নাও, অথবা URL কপি করে VLC-তে চালাও।"
            else "Pick another server, or copy the URL and play it in VLC.",
            color = Color(0xFFB9C6DD), fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("stream-url", server.url))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
            ) {
                Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (bn) "URL কপি" else "Copy URL")
            }
            OutlinedButton(onClick = {
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(server.url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) { /* no external player */ }
            }) {
                Icon(Icons.Filled.OpenInNew, null, Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (bn) "বাইরে খোলো" else "Open externally", color = Gold)
            }
        }
    }
}
