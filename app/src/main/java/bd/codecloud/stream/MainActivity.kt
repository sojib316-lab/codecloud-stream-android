package bd.codecloud.stream

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Base64InputStream
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

val Navy = Color(0xFF0B1220)
val NavyGlow = Color(0xFF31497A)
val Gold = Color(0xFFE8C15A)
val GoldDeep = Color(0xFFD9A93A)
val Muted = Color(0xFF8FA3C2)
val LiveRed = Color(0xFFF43F5E)
val LiveGreen = Color(0xFF22C55E)
val Cream = Color(0xFFFFF8F1)
val Coral = Color(0xFFF43F5E)
val LogoBlue = Color(0xFF2563EB)
const val FACEBOOK_PAGE = "https://www.facebook.com/share/1LhxzeFrMG/"

sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Coral, background = Cream)) {
                Surface(Modifier.fillMaxSize(), color = Cream) { StreamApp() }
            }
        }
    }
}

@Composable
fun NavyBackground(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(NavyGlow, Navy), center = Offset(0.5f, -0.1f), radius = 1400f))) { content() }
}

@Composable
fun GoldRingMedallion(size: Int, icon: String) {
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.sweepGradient(listOf(Color(0xFFF6D987), Color(0xFF8A6A1C), Color(0xFFF6D987), Color(0xFF5C4710), Color(0xFFF6D987))), style = Stroke(size.dp.toPx() * 0.07f, cap = StrokeCap.Round))
            drawCircle(Color(0xFF0C1526), radius = this.size.minDimension * 0.42f)
        }
        Text(icon, fontSize = (size * 0.34f).sp, color = Gold)
    }
}

@Composable
fun SplashScreen() {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val scale by animateFloatAsState(if (started) 1f else 0.6f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow), label = "m")
    val alpha by animateFloatAsState(if (started) 1f else 0f, tween(900, delayMillis = 350), label = "t")
    NavyBackground {
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.scale(scale)) { GoldRingMedallion(120, "▶") }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.alpha(alpha), horizontalAlignment = Alignment.CenterHorizontally) {
                Row {
                    Text("CodeCloud", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text(".BD", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Gold)
                    Text(" Stream", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.width(120.dp).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Gold, Color.Transparent))))
                Spacer(Modifier.height(10.dp))
                Text("Most reliable TV Portal", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(28.dp))
                LinearProgressIndicator(color = Gold, trackColor = Color(0xFF22365A), modifier = Modifier.width(160.dp).height(3.dp).clip(RoundedCornerShape(2.dp)))
                Spacer(Modifier.height(28.dp))
                Text("Made With Love By: Sojib Khan", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("SINCE 2012", color = Muted, fontSize = 11.sp, letterSpacing = 3.sp)
            }
        }
    }
}

@Composable
fun StreamApp() {
    val context = LocalContext.current
    val store = remember { Store(context) }
    val scope = rememberCoroutineScope()
    val apiBase by store.apiBase.collectAsState(initial = Prefs.DEFAULT_BASE)
    val workerUrl by store.workerUrl.collectAsState(initial = Prefs.DEFAULT_WORKER)
    Api.workerUrl = workerUrl
    val bn by store.langBn.collectAsState(initial = false)
    val favorites by store.favorites.collectAsState(initial = emptySet())
    val recent by store.recent.collectAsState(initial = emptyList())
    var splashDone by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var categories by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var usingCache by remember { mutableStateOf(false) }
    var showExit by remember { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(true) }
    var dark by remember { mutableStateOf(false) }

    suspend fun load(base: String) {
        if (loading && channels.isNotEmpty()) return
        loading = true
        try {
            val (ch, cat, raw) = Api.fetchAll(base)
            channels = ch; categories = cat; loadError = null; usingCache = false
            store.saveCache(raw.first, raw.second)
        } catch (e: Exception) {
            if (channels.isEmpty()) {
                val (chJson, catJson) = store.loadCache()
                if (chJson != null) {
                    channels = Api.parseChannels(chJson)
                    categories = catJson?.let { Api.parseCategories(it) } ?: emptyList()
                    usingCache = true
                }
            }
            loadError = e.message ?: "Network error"
        } finally { loading = false }
    }

    LaunchedEffect(Unit) {
        val job = async { load(apiBase) }
        delay(2500); splashDone = true; job.await()
    }
    if (!splashDone) { SplashScreen(); return }

    BackHandler(enabled = screen == Screen.Home) { showExit = true }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    if (showNotice) {
        FacebookNoticeDialog(bn = bn, onDismiss = { showNotice = false })
    }

    if (showExit) {
        AlertDialog(
            onDismissRequest = { showExit = false },
            title = { Text("অ্যাপ থেকে বের হবে?") },
            confirmButton = { TextButton(onClick = { (context as? ComponentActivity)?.finish() }) { Text("হ্যাঁ, বের হও", color = Coral) } },
            dismissButton = { TextButton(onClick = { showExit = false }) { Text("না, থাকো") } }
        )
    }

    AnimatedContent(
        targetState = screen,
        transitionSpec = { (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 0.985f)) togetherWith (fadeOut(tween(350)) + scaleOut(tween(350), targetScale = 0.99f)) },
        label = "screen"
    ) { current ->
        when (current) {
            is Screen.Home -> HomeScreen(
                bn = bn, dark = dark, channels = channels, categories = categories,
                favorites = favorites, recent = recent, loading = loading,
                loadError = loadError, usingCache = usingCache,
                onRefresh = { scope.launch { load(apiBase) } },
                onPlayed = { slug -> scope.launch { store.addRecent(slug) } },
                onClearRecent = { scope.launch { store.clearRecent() } },
                onToggleFav = { slug -> scope.launch { store.toggleFavorite(slug) } },
                onToggleLang = { scope.launch { store.setLangBn(!bn) } },
                onToggleDark = { dark = !dark }
            )
            is Screen.Settings -> SettingsScreen(bn = bn, dark = dark, onToggleDark = { dark = !dark }, onToggleLang = { scope.launch { store.setLangBn(!bn) } }, onBack = { screen = Screen.Home })
        }
    }
}

/** Small logo with bounded decode size + cache: avoids full-size bitmaps in lists (lag fix). */
@Composable
fun ChannelLogo(url: String, name: String, sizeDp: Int, radiusDp: Int) {
    val context = LocalContext.current
    val request = remember(url, sizeDp) {
        ImageRequest.Builder(context).data(url).size(sizeDp * 3).crossfade(false).build()
    }
    AsyncImage(request, name, contentScale = ContentScale.Fit, modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(radiusDp.dp)))
}

/** Small (not fullscreen) Facebook join notice shown on app open. */
@Composable
fun FacebookNoticeDialog(bn: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Box(
            Modifier.widthIn(max = 330.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(22.dp)
        ) {
            Icon(
                Icons.Filled.Close, "Close", tint = Color(0xFF9A8F85),
                modifier = Modifier.align(Alignment.TopEnd).size(24.dp).clickable { onDismiss() }
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF1877F2)), contentAlignment = Alignment.Center) {
                    Text("f", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(14.dp))
                Text("CodeCloud.BD", color = Color(0xFF171717), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (bn) "আমাদের Facebook Page-এ জয়েন করুন\nসব আপডেট সবার আগে পেতে।" else "Join our Facebook Page\nto get every update first.",
                    color = Color(0xFF666666), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FACEBOOK_PAGE))) } catch (_: Exception) {}
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1877F2)),
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(if (bn) "Facebook Page-এ জয়েন করুন" else "Join Facebook Page", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

/** Fixed footer credit, always visible at the bottom (outside scroll). */
@Composable
fun FixedFooter(bg: Color, sub: Color) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().background(bg).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Developed By: ", color = sub, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Sojib Khan", color = Coral, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.clickable {
                try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://facebook.com/Sj.Ro0t"))) } catch (_: Exception) {}
            }
        )
    }
}

/** Promo video bundled as base64 text asset (snapshot-safe), decoded once to cache. Autoplays muted, loops. */
@Composable
fun PromoPlayer(reloadKey: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var file by remember { mutableStateOf<File?>(null) }
    var muted by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        file = withContext(Dispatchers.IO) {
            val out = File(context.cacheDir, "codecloud-promo.mp4")
            if (!out.exists() || out.length() == 0L) {
                // Stream-decode once to cache; never load the whole base64 into memory.
                val tmp = File(context.cacheDir, "codecloud-promo.tmp")
                Base64InputStream(context.assets.open("promo.b64"), Base64.DEFAULT).use { input ->
                    tmp.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
                }
                if (!tmp.renameTo(out)) { tmp.copyTo(out, overwrite = true); tmp.delete() }
            }
            out
        }
    }
    Box(modifier.background(Color.Black).clickable { muted = !muted }) {
        val f = file
        if (f == null) {
            CircularProgressIndicator(color = Coral, modifier = Modifier.align(Alignment.Center))
        } else {
            key(reloadKey) {
                val player = remember(f.absolutePath) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.fromFile(f)))
                        repeatMode = Player.REPEAT_MODE_ALL
                        volume = 0f
                        playWhenReady = true
                        prepare()
                    }
                }
                LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
                DisposableEffect(player) { onDispose { player.release() } }
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        useController = false
                        resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        this.player = player
                    } },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Watermark(Modifier.align(Alignment.TopStart))
        if (muted) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.VolumeOff, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tap for sound", color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun Watermark(modifier: Modifier = Modifier) {
    Row(
        modifier.padding(start = 12.dp, top = 10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xD9111827))
            .border(1.dp, Gold.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(Brush.linearGradient(listOf(Color(0xFF3B82F6), LogoBlue))), contentAlignment = Alignment.Center) {
            Text("▶", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(6.dp))
        Text("CodeCloud.BD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private val pastel = listOf(
    Color(0xFFD9F7E3), Color(0xFFFFE0E8), Color(0xFFDCEAFF), Color(0xFFFFF0C2),
    Color(0xFFEDE9FE), Color(0xFFFFEDD5), Color(0xFFCCFBF1), Color(0xFFFCE7F3)
)
private val pastelDark = listOf(
    Color(0xFF173B2A), Color(0xFF3D1E2A), Color(0xFF1E2F4A), Color(0xFF3D3418),
    Color(0xFF2C2444), Color(0xFF3D2C18), Color(0xFF153B38), Color(0xFF3D1E30)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    bn: Boolean, dark: Boolean,
    channels: List<Channel>, categories: List<String>,
    favorites: Set<String>, recent: List<String>,
    loading: Boolean, loadError: String?, usingCache: Boolean,
    onRefresh: () -> Unit, onPlayed: (String) -> Unit, onClearRecent: () -> Unit,
    onToggleFav: (String) -> Unit, onToggleLang: () -> Unit, onToggleDark: () -> Unit
) {
    val context = LocalContext.current
    val bg = if (dark) Color(0xFF14100E) else Cream
    val card = if (dark) Color(0xFF241D1A) else Color.White
    val text = if (dark) Color(0xFFF5EFE8) else Color(0xFF171717)
    val sub = if (dark) Color(0xFFB8AA9D) else Color(0xFF9A8F85)

    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) } // 0 All, 1 Saved
    var category by remember { mutableStateOf<String?>(null) }
    var grid by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var currentSlug by remember { mutableStateOf<String?>(null) }
    var serverIndex by remember(currentSlug) { mutableIntStateOf(0) }
    var fullscreen by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var notice by remember(currentSlug) { mutableStateOf<String?>(null) }
    var failedAll by remember(currentSlug) { mutableStateOf(false) }
    var lastSwitchAt by remember { mutableStateOf(0L) }

    val current = channels.firstOrNull { it.slug == currentSlug }
    fun play(slug: String) {
        val now = System.currentTimeMillis()
        if (slug == currentSlug || now - lastSwitchAt < 300L) return
        lastSwitchAt = now; currentSlug = slug; failedAll = false; notice = null; onPlayed(slug)
    }
    fun step(delta: Int) {
        if (channels.isEmpty()) return
        val idx = channels.indexOfFirst { it.slug == currentSlug }
        val next = if (idx < 0) channels.first() else channels[(idx + delta + channels.size) % channels.size]
        play(next.slug)
    }

    BackHandler(enabled = category != null && !fullscreen) { category = null }

    val bySlug = remember(channels) { channels.associateBy { it.slug } }
    val recentChannels = remember(recent, bySlug) { recent.mapNotNull { bySlug[it] } }
    val listChannels = remember(channels, query, tab, category, favorites) {
        when {
            query.isNotBlank() -> channels.filter { it.name.contains(query, true) || it.category.contains(query, true) }
            tab == 1 -> channels.filter { it.slug in favorites }
            category != null -> channels.filter { it.category == category }
            else -> emptyList()
        }
    }
    val cats = remember(channels, categories) {
        categories.ifEmpty { channels.map { it.category }.filter { it.isNotBlank() }.distinct() }
    }
    val catCounts = remember(channels) { channels.groupingBy { it.category }.eachCount() }
    val catRows = remember(cats) { cats.chunked(2) }
    val catLogos = remember(channels) {
        val m = HashMap<String, String>()
        for (ch in channels) if (ch.logo.isNotBlank() && ch.category !in m) m[ch.category] = ch.logo
        m
    }
    val showList = query.isNotBlank() || tab == 1 || category != null
    // Separate scroll states: home (categories) keeps its position when returning,
    // while each category / Saved / search list starts fresh at the top.
    // (One shared LazyColumn carried the home scroll index into the channel list.)
    val homeListState = rememberLazyListState()
    val channelListState = remember(category, tab, query.isNotBlank()) { LazyListState() }

    Column(Modifier.fillMaxSize().background(bg)) {
        if (!fullscreen) {
            // Header
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(Brush.linearGradient(listOf(Color(0xFF3B82F6), LogoBlue))), contentAlignment = Alignment.Center) {
                    Text("▶", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("CodeCloud", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = text, maxLines = 1)
                        Text(".BD", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Coral, maxLines = 1)
                        Text(" Stream", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = text, maxLines = 1)
                    }
                    Text("${channels.size} channels", color = sub, fontSize = 11.sp)
                }
                HeaderIcon(if (dark) Icons.Filled.LightMode else Icons.Filled.DarkMode, card, text) { onToggleDark() }
                Spacer(Modifier.width(7.dp))
                HeaderIcon(if (grid) Icons.Filled.ViewList else Icons.Filled.GridView, card, text) { grid = !grid }
                Spacer(Modifier.width(7.dp))
                HeaderIcon(Icons.Filled.Settings, card, text) { showSettings = true }
            }
            // Search pill
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(if (bn) "চ্যানেল খুঁজো…" else "Search channels…", color = sub, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = sub, modifier = Modifier.size(19.dp)) },
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, lineHeight = 18.sp),
                singleLine = true, shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Coral, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = card, unfocusedContainerColor = card,
                    focusedTextColor = text, unfocusedTextColor = text, cursorColor = Coral
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(54.dp).shadow(3.dp, RoundedCornerShape(999.dp))
            )
            Spacer(Modifier.height(8.dp))
        }

        // Pinned player: promo until a channel is selected
        Box(Modifier.fillMaxWidth().padding(horizontal = if (fullscreen) 0.dp else 16.dp)) {
            val server = current?.servers?.getOrNull(serverIndex)
            when {
                current == null -> PromoPlayer(reloadKey, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp)))
                server == null -> Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                    Text(if (bn) "এই চ্যানেলের কোনো সার্ভার নেই" else "No servers for this channel", color = Color.White)
                    Watermark(Modifier.align(Alignment.TopStart))
                }
                else -> Box(Modifier.clip(RoundedCornerShape(if (fullscreen) 0.dp else 22.dp))) {
                    key(reloadKey, current.slug, serverIndex) {
                        StreamPlayer(
                            channel = current, server = server, bn = bn,
                            fullscreen = fullscreen, onFullscreenChange = { fullscreen = it },
                            onError = {
                                if (serverIndex < current.servers.lastIndex) {
                                    serverIndex += 1
                                    notice = if (bn) "সার্ভার কাজ করছে না — পরের সার্ভারে যাচ্ছি" else "Server failed — switching to next server"
                                } else {
                                    failedAll = true
                                    notice = if (bn) "সব সার্ভার ব্যর্থ — পরে আবার চেষ্টা করো" else "All servers failed — try again later"
                                }
                            }
                        )
                    }
                }
            }
        }

        if (!fullscreen) {
            // Now playing bar
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)
                    .shadow(5.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(card)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (current != null && current.logo.isNotBlank()) {
                    ChannelLogo(current.logo, current.name, 42, 11)
                } else {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(Coral), contentAlignment = Alignment.Center) {
                        Text("▶", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(current?.name ?: "CodeCloud.BD", color = text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (current != null) {
                            Spacer(Modifier.width(7.dp))
                            Box(Modifier.clip(RoundedCornerShape(9.dp)).background(Coral).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    Text(current?.category?.ifBlank { "Uncategorized" } ?: if (bn) "প্রমো চলছে — চ্যানেল বেছে নাও" else "Promo playing — pick a channel", color = sub, fontSize = 12.sp, maxLines = 1)
                }
                SmallBtn(Icons.Filled.SkipPrevious, bg, text) { step(-1) }
                Spacer(Modifier.width(7.dp))
                SmallBtn(Icons.Filled.Refresh, bg, text) { reloadKey++; failedAll = false; notice = null }
                Spacer(Modifier.width(7.dp))
                SmallBtn(Icons.Filled.SkipNext, bg, text) { step(1) }
            }

            // All / Saved tabs
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(if (dark) Color(0xFF2E2622) else Color(0xFFF6EADD)).padding(5.dp)) {
                TabPill("All", channels.size, tab == 0, card, text, Modifier.weight(1f)) { tab = 0; category = null }
                TabPill("Saved", favorites.size, tab == 1, card, text, Modifier.weight(1f)) { tab = 1; category = null }
            }

            // Lazy list below (lag fix: only visible rows compose; was verticalScroll with all rows)
            LazyColumn(
                state = if (showList) channelListState else homeListState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                notice?.let { n -> item(key = "notice") { Text(n, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) } }
                if (failedAll) {
                    item(key = "retry") {
                        Button(onClick = { serverIndex = 0; reloadKey++; failedAll = false; notice = null }, colors = ButtonDefaults.buttonColors(containerColor = Coral), modifier = Modifier.padding(top = 8.dp)) {
                            Text(if (bn) "আবার চেষ্টা করো" else "Retry")
                        }
                    }
                }
                if (current != null && current.servers.size > 1) {
                    item(key = "servers") {
                        LazyRow(contentPadding = PaddingValues(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(current.servers.indices.toList()) { i ->
                                val sv = current.servers[i]; val active = i == serverIndex
                                Text("${sv.name} · ${sv.format.uppercase()}", color = if (active) Color.White else text, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (active) Coral else card).clickable { serverIndex = i; failedAll = false; notice = null }.padding(horizontal = 14.dp, vertical = 9.dp))
                            }
                        }
                    }
                }
                if (loadError != null) {
                    item(key = "loaderr") {
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(when { usingCache -> if (bn) "অফলাইন — সেভ করা চ্যানেল" else "Offline — saved channels"; bn -> "সার্ভারে সংযোগ হচ্ছে না"; else -> "Cannot reach the server" }, color = Coral, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = onRefresh, enabled = !loading) { Text(if (bn) "আবার চেষ্টা" else "Retry", color = Coral) }
                        }
                    }
                }

                if (!showList && recentChannels.isNotEmpty()) {
                    item(key = "recent-head") {
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (bn) "সম্প্রতি দেখা" else "Recently Watched", color = text, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            Text(if (bn) "মুছো" else "Clear", color = sub, fontSize = 13.sp, modifier = Modifier.clickable { onClearRecent() }.padding(4.dp))
                        }
                    }
                    item(key = "recent-row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentChannels, key = { "r-" + it.slug }) { ch ->
                                Column(Modifier.width(72.dp).clickable { play(ch.slug) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(62.dp).clip(RoundedCornerShape(16.dp)).background(card).border(1.dp, if (ch.slug == currentSlug) Coral else Color.Transparent, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                                        if (ch.logo.isNotBlank()) ChannelLogo(ch.logo, ch.name, 48, 10)
                                        else Text("📺", fontSize = 26.sp)
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(ch.name, color = text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }

                when {
                    loading && channels.isEmpty() -> item(key = "loading") {
                        Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Coral)
                            Spacer(Modifier.height(12.dp))
                            Text(if (bn) "চ্যানেল লোড হচ্ছে…" else "Loading channels…", color = sub)
                        }
                    }
                    showList -> {
                        item(key = "list-head") {
                            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (category != null) {
                                    Icon(Icons.Filled.ArrowBack, "Back", tint = text, modifier = Modifier.clickable { category = null }.padding(end = 8.dp))
                                }
                                Text(category ?: if (tab == 1) "Saved" else if (bn) "খোঁজার ফলাফল" else "Search results", color = text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Coral).padding(horizontal = 9.dp, vertical = 3.dp)) {
                                    Text("${listChannels.size}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                        if (listChannels.isEmpty()) {
                            item(key = "list-empty") { Text(if (bn) "কোনো চ্যানেল নেই" else "No channels here yet", color = sub, modifier = Modifier.padding(24.dp)) }
                        } else if (grid) {
                            items(listChannels.chunked(3), key = { row -> "g-" + row.first().slug }) { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                                    row.forEach { ch -> Box(Modifier.weight(1f)) { ChannelGridCard(ch, ch.slug in favorites, ch.slug == currentSlug, card, text, sub, { play(ch.slug) }, { onToggleFav(ch.slug) }) } }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        } else {
                            items(listChannels, key = { it.slug }) { ch ->
                                ChannelRow(ch, ch.slug in favorites, ch.slug == currentSlug, card, text, sub, { play(ch.slug) }, { onToggleFav(ch.slug) })
                                Spacer(Modifier.height(9.dp))
                            }
                        }
                    }
                    else -> {
                        item(key = "cats-head") {
                            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (bn) "সব ক্যাটাগরি" else "All Categories", color = text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                                Row(
                                    Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFF1877F2)).clickable {
                                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FACEBOOK_PAGE))) } catch (_: Exception) {}
                                    }.padding(horizontal = 13.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("f", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Facebook Page", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                        items(catRows, key = { row -> "c-" + row.first() }) { row ->
                            val rowIdx = catRows.indexOf(row)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                                row.forEachIndexed { colIdx, cat ->
                                    val i = rowIdx * 2 + colIdx
                                    val count = catCounts[cat] ?: 0
                                    val firstLogo = catLogos[cat] ?: ""
                                    // Compact horizontal card — small height
                                    Row(
                                        Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(16.dp))
                                            .background(if (dark) pastelDark[i % pastelDark.size] else pastel[i % pastel.size])
                                            .clickable { category = cat }.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                                            if (firstLogo.isNotBlank()) ChannelLogo(firstLogo, cat, 30, 7)
                                            else Text("📺", fontSize = 17.sp)
                                        }
                                        Spacer(Modifier.width(9.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(cat, color = text, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("$count channels", color = sub, fontSize = 11.sp)
                                        }
                                        Text("›", color = sub, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                item(key = "bottom-space") { Spacer(Modifier.height(10.dp)) }
            }
            // Fixed footer credit — always visible, outside the scroll list
            FixedFooter(bg, sub)
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }, containerColor = card) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(if (bn) "সেটিংস" else "Settings", color = text, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                Spacer(Modifier.height(14.dp))
                SheetRow("Auto Sync", if (bn) "চালু — সেটআপ লাগবে না" else "On — no setup needed", text, sub)
                SheetRow(if (bn) "মোট চ্যানেল" else "Total channels", "${channels.size}", text, sub)
                Row(Modifier.fillMaxWidth().clickable { onRefresh() }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (bn) "চ্যানেল রিফ্রেশ" else "Refresh Channels", color = text, modifier = Modifier.weight(1f))
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Coral, strokeWidth = 2.dp) else Icon(Icons.Filled.Refresh, null, tint = Coral)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (bn) "ডার্ক মোড" else "Dark mode", color = text, modifier = Modifier.weight(1f))
                    Switch(checked = dark, onCheckedChange = { onToggleDark() }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Coral))
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (bn) "ভাষা: বাংলা" else "Language: English", color = text, modifier = Modifier.weight(1f))
                    Button(onClick = onToggleLang, colors = ButtonDefaults.buttonColors(containerColor = Coral)) { Text(if (bn) "English" else "বাংলা") }
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1877F2)).clickable {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FACEBOOK_PAGE))) } catch (_: Exception) {}
                    }.padding(14.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("f", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Spacer(Modifier.width(9.dp))
                    Text("Facebook Page", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text("CodeCloud.BD v1.0", color = text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Made With Love By: Sojib Khan · SINCE 2012", color = sub, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeaderIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, card: Color, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).shadow(3.dp, RoundedCornerShape(11.dp)).clip(RoundedCornerShape(11.dp)).background(card).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SmallBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TabPill(label: String, count: Int, active: Boolean, card: Color, text: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(15.dp)).background(if (active) card else Color.Transparent).clickable { onClick() }.padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        Spacer(Modifier.width(7.dp))
        Box(Modifier.clip(RoundedCornerShape(9.dp)).background(if (active) Coral else Color(0xFFE7DDD2)).padding(horizontal = 8.dp, vertical = 2.dp)) {
            Text("$count", color = if (active) Color.White else Color(0xFF8D8175), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun SheetRow(title: String, value: String, text: Color, sub: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = text, modifier = Modifier.weight(1f))
        Text(value, color = sub, fontSize = 13.sp)
    }
}

@Composable
fun ChannelRow(channel: Channel, isFav: Boolean, active: Boolean, card: Color, text: Color, sub: Color, onOpen: () -> Unit, onToggleFav: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (active) Coral.copy(alpha = 0.10f) else card)
            .border(1.dp, if (active) Coral.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable { onOpen() }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (active) Color.White else Color(0xFFFFF1E6)), contentAlignment = Alignment.Center) {
            if (channel.logo.isNotBlank()) ChannelLogo(channel.logo, channel.name, 42, 9)
            else Text("📺", fontSize = 24.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(channel.name, color = text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(channel.category, color = sub, fontSize = 12.sp, maxLines = 1)
        }
        if (channel.name.contains("HD", true)) {
            Box(Modifier.border(1.dp, sub.copy(alpha = 0.5f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                Text("HD", color = sub, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
        }
        Icon(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite", tint = if (isFav) Coral else sub, modifier = Modifier.size(22.dp).clickable { onToggleFav() })
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(38.dp).clip(CircleShape).background(Coral), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
fun ChannelGridCard(channel: Channel, isFav: Boolean, active: Boolean, card: Color, text: Color, sub: Color, onOpen: () -> Unit, onToggleFav: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (active) Coral.copy(alpha = 0.10f) else card)
            .border(1.dp, if (active) Coral.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable { onOpen() }.padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth()) {
            Icon(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite", tint = if (isFav) Coral else sub, modifier = Modifier.align(Alignment.TopEnd).size(18.dp).clickable { onToggleFav() })
        }
        if (channel.logo.isNotBlank()) ChannelLogo(channel.logo, channel.name, 50, 10)
        else Text("📺", fontSize = 32.sp)
        Spacer(Modifier.height(7.dp))
        Text(channel.name, color = text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(LiveGreen))
            Spacer(Modifier.width(4.dp))
            Text("LIVE", color = LiveGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SettingsScreen(bn: Boolean, dark: Boolean, onToggleDark: () -> Unit, onToggleLang: () -> Unit, onBack: () -> Unit) {
    val bg = if (dark) Color(0xFF14100E) else Cream
    val text = if (dark) Color.White else Color(0xFF171717)
    Column(Modifier.fillMaxSize().background(bg).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back", tint = text) }
            Text(if (bn) "সেটিংস" else "Settings", color = text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text("Auto Sync is on — no setup needed.", color = text)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Dark mode", color = text, modifier = Modifier.weight(1f))
            Switch(checked = dark, onCheckedChange = { onToggleDark() })
        }
        Button(onClick = onToggleLang, colors = ButtonDefaults.buttonColors(containerColor = Coral)) { Text(if (bn) "English" else "বাংলা") }
        Spacer(Modifier.weight(1f))
        Text("CodeCloud.BD v1.0\nMade With Love By: Sojib Khan · SINCE 2012", color = text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
