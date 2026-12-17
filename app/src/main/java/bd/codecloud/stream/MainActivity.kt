package bd.codecloud.stream

import android.os.Bundle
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import coil.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Navy = Color(0xFF0B1220)
val NavyGlow = Color(0xFF31497A)
val Gold = Color(0xFFE8C15A)
val GoldDeep = Color(0xFFD9A93A)
val Muted = Color(0xFF8FA3C2)
val LiveRed = Color(0xFFC0392B)
val LiveGreen = Color(0xFF3DDC84)

sealed interface Screen {
    data object Home : Screen
    data class Watch(val slug: String) : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold, background = Navy, surface = Color(0xFF131F33),
                    onPrimary = Navy, onBackground = Color.White, onSurface = Color.White
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Navy) { StreamApp() }
            }
        }
    }
}

@Composable
fun NavyBackground(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(NavyGlow, Navy),
                center = Offset(0.5f, -0.1f), radius = 1400f
            )
        )
    ) { content() }
}

@Composable
fun GoldRingMedallion(size: Int, icon: String) {
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(Color(0xFFF6D987), Color(0xFF8A6A1C), Color(0xFFF6D987),
                        Color(0xFF5C4710), Color(0xFFF6D987))
                ),
                style = Stroke(width = size.dp.toPx() * 0.07f, cap = StrokeCap.Round)
            )
            drawCircle(color = Color(0xFF0C1526), radius = this.size.minDimension * 0.42f)
        }
        Text(icon, fontSize = (size * 0.34f).sp, color = Gold)
    }
}

@Composable
fun SplashScreen() {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val medallionScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.6f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "medallion"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(900, delayMillis = 350), label = "text"
    )
    val pulse by animateFloatAsState(
        targetValue = if (started) 1.12f else 1f,
        animationSpec = tween(1100), label = "pulse"
    )
    NavyBackground {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.scale(medallionScale * pulse)) { GoldRingMedallion(120, "▶") }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.alpha(textAlpha), horizontalAlignment = Alignment.CenterHorizontally) {
                Row {
                    Text("CodeCloud", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text(".BD", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Gold)
                    Text(" Stream", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.width(120.dp).height(2.dp).background(
                    Brush.horizontalGradient(listOf(Color.Transparent, Gold, Color.Transparent))))
                Spacer(Modifier.height(10.dp))
                Text("Most reliable TV Portal", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(28.dp))
                LinearProgressIndicator(
                    color = Gold, trackColor = Color(0xFF22365A),
                    modifier = Modifier.width(160.dp).height(3.dp).clip(RoundedCornerShape(2.dp))
                )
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

    suspend fun load(base: String) {
        if (loading && channels.isNotEmpty()) return // busy guard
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
        } finally {
            loading = false
        }
    }

    // Splash ~2.5s while data loads in parallel; never blocks on network.
    LaunchedEffect(Unit) {
        val loadJob = async { load(apiBase) }
        delay(2500)
        splashDone = true
        loadJob.await()
    }

    if (!splashDone) { SplashScreen(); return }

    BackHandler(enabled = screen == Screen.Home) { showExit = true }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    if (showExit) {
        AlertDialog(
            onDismissRequest = { showExit = false },
            containerColor = Color(0xFF131F33),
            title = { Text("অ্যাপ থেকে বের হবে?", color = Color.White) },
            confirmButton = {
                TextButton(onClick = {
                    (context as? ComponentActivity)?.finish()
                }) { Text("হ্যাঁ, বের হও", color = Gold) }
            },
            dismissButton = {
                TextButton(onClick = { showExit = false }) { Text("না, থাকো", color = Muted) }
            }
        )
    }

    // Gentle fade + subtle scale only — no slide transitions anywhere.
    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 0.985f)) togetherWith
                (fadeOut(tween(350)) + scaleOut(tween(350), targetScale = 0.99f))
        },
        label = "screen"
    ) { current ->
        when (current) {
            is Screen.Home -> HomeScreen(
                bn = bn, channels = channels, categories = categories,
                favorites = favorites, recent = recent,
                loading = loading, loadError = loadError, usingCache = usingCache,
                onRefresh = { scope.launch { load(apiBase) } },
                onOpen = { slug ->
                    scope.launch { store.addRecent(slug) }
                    screen = Screen.Watch(slug)
                },
                onToggleFav = { slug -> scope.launch { store.toggleFavorite(slug) } },
                onToggleLang = { scope.launch { store.setLangBn(!bn) } },
                onSettings = { screen = Screen.Settings }
            )
            is Screen.Watch -> {
                val channel = channels.firstOrNull { it.slug == current.slug }
                if (channel == null) {
                    NavyBackground {
                        Column(
                            Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                if (bn) "চ্যানেল পাওয়া যায়নি" else "Channel not found",
                                color = Color.White, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { screen = Screen.Home },
                                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                            ) { Text(if (bn) "হোমে যাও" else "Go home") }
                        }
                    }
                } else {
                    WatchScreen(
                        channel = channel, channels = channels, bn = bn,
                        favorites = favorites,
                        onToggleFav = { slug -> scope.launch { store.toggleFavorite(slug) } },
                        onChannelPlayed = { slug -> scope.launch { store.addRecent(slug) } },
                        onBack = { screen = Screen.Home }
                    )
                }
            }
            is Screen.Settings -> SettingsScreen(
                bn = bn, apiBase = apiBase, workerUrl = workerUrl,
                onSaveWorker = { v -> scope.launch { store.setWorkerUrl(v); Api.workerUrl = v; load(apiBase) } },
                onSaveBase = { v ->
                    scope.launch { store.setApiBase(v); load(v) }
                    screen = Screen.Home
                },
                onToggleLang = { scope.launch { store.setLangBn(!bn) } },
                onBack = { screen = Screen.Home }
            )
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0x14FFFFFF), Color(0x05FFFFFF))))
            .border(1.dp, Gold.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
    ) { content() }
}

@Composable
fun HomeScreen(
    bn: Boolean,
    channels: List<Channel>,
    categories: List<String>,
    favorites: Set<String>,
    recent: List<String>,
    loading: Boolean,
    loadError: String?,
    usingCache: Boolean,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onToggleFav: (String) -> Unit,
    onToggleLang: () -> Unit,
    onSettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) } // null=All, "@fav", "@recent"

    val filtered = channels.filter { ch ->
        val catOk = when (category) {
            null -> true
            "@fav" -> ch.slug in favorites
            "@recent" -> ch.slug in recent
            else -> ch.category == category
        }
        catOk && (query.isBlank() || ch.name.contains(query, ignoreCase = true) ||
            ch.category.contains(query, ignoreCase = true))
    }.let { list ->
        if (category == "@recent") list.sortedBy { recent.indexOf(it.slug) } else list
    }

    NavyBackground {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GoldRingMedallion(40, "▶")
                Spacer(Modifier.width(10.dp))
                Row(Modifier.weight(1f)) {
                    Text("CodeCloud", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color.White)
                    Text(".BD", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Gold)
                    Text(" Stream", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color.White)
                }
                Text(
                    if (bn) "EN" else "BN", color = Gold, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).border(1.dp, Gold.copy(0.4f), CircleShape)
                        .clickable { onToggleLang() }.padding(horizontal = 10.dp, vertical = 5.dp)
                )
                IconButton(onClick = onRefresh, enabled = !loading) {
                    if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = Gold, strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Refresh, "Refresh", tint = Color.White)
                }
                IconButton(onClick = onSettings) {
                    Icon(Icons.Filled.Settings, "Settings", tint = Color.White)
                }
            }

            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(if (bn) "চ্যানেল খুঁজো…" else "Search channels…", color = Muted) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Muted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF22365A),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    cursorColor = Gold
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )


            val recentChannels = recent.mapNotNull { slug -> channels.firstOrNull { it.slug == slug } }
            if (recentChannels.isNotEmpty() && query.isBlank()) {
                Text(
                    if (bn) "🕘 সাম্প্রতিক" else "🕘 Recent",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(recentChannels, key = { "recent-" + it.slug }) { ch ->
                        GlassCard(Modifier.width(104.dp).clickable { onOpen(ch.slug) }) {
                            Column(
                                Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (ch.logo.isNotBlank()) {
                                    AsyncImage(
                                        model = ch.logo, contentDescription = ch.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                } else Text("📺", fontSize = 28.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    ch.name, color = Color.White, fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(LiveGreen))
                                    Spacer(Modifier.width(4.dp))
                                    Text("LIVE", color = LiveGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            val chips = listOf<Pair<String?, String>>(
                null to if (bn) "সব" else "All",
                "@fav" to if (bn) "★ পছন্দ" else "★ Favorites",
                "@recent" to if (bn) "সাম্প্রতিক" else "Recent"
            ) + categories.map { it to it }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chips) { (value, label) ->
                    val active = category == value
                    Text(
                        label,
                        color = if (active) Navy else Color.White,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp))
                            .background(if (active) Brush.horizontalGradient(listOf(GoldDeep, Color(0xFFF6D987)))
                                        else Brush.horizontalGradient(listOf(Color(0xFF131F33), Color(0xFF131F33))))
                            .border(1.dp, Gold.copy(0.3f), RoundedCornerShape(999.dp))
                            .clickable { category = value }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            if (loadError != null) {
                GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(
                        Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when {
                                usingCache && bn -> "অফলাইন — আগের সেভ করা চ্যানেল দেখাচ্ছি"
                                usingCache -> "Offline — showing saved channels"
                                bn -> "সার্ভারে সংযোগ হচ্ছে না"
                                else -> "Cannot reach the server"
                            },
                            color = Color(0xFFFFD27D), fontSize = 13.sp, modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRefresh, enabled = !loading) {
                            Text(if (bn) "আবার চেষ্টা" else "Retry", color = Gold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            when {
                loading && channels.isEmpty() -> Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = Gold)
                    Spacer(Modifier.height(12.dp))
                    Text(if (bn) "চ্যানেল লোড হচ্ছে…" else "Loading channels…", color = Muted)
                }
                filtered.isEmpty() -> Column(
                    Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("📺", fontSize = 40.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (bn) "কোনো চ্যানেল নেই" else "No channels here yet",
                        color = Color.White, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (bn) "অ্যাডমিন প্যানেল থেকে চ্যানেল যোগ করো"
                        else "Add channels from the admin panel",
                        color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.slug }) { ch ->
                        ChannelCard(ch, ch.slug in favorites, { onOpen(ch.slug) }, { onToggleFav(ch.slug) })
                    }
                }
            }

            Text(
                "Made With Love By: Sojib Khan · SINCE 2012",
                color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
            )
        }
    }
}

@Composable
fun ChannelCard(channel: Channel, isFav: Boolean, onOpen: () -> Unit, onToggleFav: () -> Unit) {
    GlassCard(Modifier.clickable { onOpen() }) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth()) {
                Icon(
                    if (isFav) Icons.Filled.Star else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFav) Gold else Muted,
                    modifier = Modifier.align(Alignment.TopEnd).size(20.dp)
                        .clickable { onToggleFav() }
                )
            }
            if (channel.logo.isNotBlank()) {
                AsyncImage(
                    model = channel.logo, contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                Text("📺", fontSize = 36.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                channel.name, color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (channel.category.isNotBlank()) {
                Text(channel.category, color = Muted, fontSize = 11.sp, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(LiveGreen))
                Spacer(Modifier.width(5.dp))
                Text("LIVE", color = LiveGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun WatchScreen(
    channel: Channel,
    channels: List<Channel>,
    bn: Boolean,
    favorites: Set<String>,
    onToggleFav: (String) -> Unit,
    onChannelPlayed: (String) -> Unit,
    onBack: () -> Unit
) {
    // Current channel lives here so next/prev + "more channels" switch in
    // place without leaving the player screen.
    var currentSlug by remember(channel.slug) { mutableStateOf(channel.slug) }
    val current = channels.firstOrNull { it.slug == currentSlug } ?: channel
    val isFav = current.slug in favorites
    var serverIndex by remember(current.slug) { mutableIntStateOf(0) }
    var fullscreen by remember { mutableStateOf(false) }
    var notice by remember(current.slug) { mutableStateOf<String?>(null) }
    var failedAll by remember(current.slug) { mutableStateOf(false) }
    val server = current.servers.getOrNull(serverIndex)

    // Busy guard: ignore switches faster than 300ms so rapid tapping can
    // never queue a wrong channel or stack up players.
    var lastSwitchAt by remember { mutableStateOf(0L) }
    fun switchTo(slug: String) {
        val now = System.currentTimeMillis()
        if (slug == currentSlug || now - lastSwitchAt < 300L) return
        lastSwitchAt = now
        currentSlug = slug
        onChannelPlayed(slug)
    }
    val sameCategory = channels.filter { it.category == current.category && current.category.isNotBlank() }
    val order = if (sameCategory.size > 1) sameCategory else channels
    fun step(delta: Int) {
        if (order.size < 2) return
        val idx = order.indexOfFirst { it.slug == currentSlug }.coerceAtLeast(0)
        switchTo(order[(idx + delta + order.size) % order.size].slug)
    }
    val moreChannels = (sameCategory.filter { it.slug != current.slug } +
        channels.filter { it.slug != current.slug && it !in sameCategory }).take(24)

    NavyBackground {
        // Fixed layout: header + player stay pinned at the top and the
        // footer stays pinned at the bottom; only the middle section
        // (info / servers / more channels) scrolls.
        Column(Modifier.fillMaxSize()) {
            if (!fullscreen) {
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                    Text(
                        current.name, color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        Modifier.clip(RoundedCornerShape(4.dp)).background(LiveRed)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) { Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    IconButton(onClick = { onToggleFav(current.slug) }) {
                        Icon(
                            if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            "Favorite", tint = if (isFav) Gold else Color.White
                        )
                    }
                }
            }

            if (server == null) {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("📺", fontSize = 40.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (bn) "এই চ্যানেলের কোনো সার্ভার নেই" else "This channel has no servers yet",
                        color = Color.White, fontWeight = FontWeight.Bold
                    )
                }
            } else {
                StreamPlayer(
                    channel = current, server = server, bn = bn,
                    fullscreen = fullscreen,
                    onFullscreenChange = { fullscreen = it },
                    onError = {
                        // Auto-failover to the next server.
                        if (serverIndex < current.servers.lastIndex) {
                            serverIndex += 1
                            notice = if (bn) "সার্ভার কাজ করছে না — পরের সার্ভারে যাচ্ছি"
                                     else "Server failed — switching to the next server"
                        } else {
                            failedAll = true
                            notice = if (bn) "সব সার্ভার ব্যর্থ — পরে আবার চেষ্টা করো"
                                     else "All servers failed — please try again later"
                        }
                    }
                )
            }

            if (!fullscreen) {
              // Premium channel name + prev/next bar: fixed with the player,
              // outside the scroll area; only the list below scrolls.
              Row(
                  Modifier.fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp)
                      .shadow(12.dp, RoundedCornerShape(18.dp))
                      .clip(RoundedCornerShape(18.dp))
                      .background(
                          Brush.linearGradient(
                              listOf(Color(0xFF16294D), Color(0xFF0B1220))
                          )
                      )
                      .border(1.dp, Gold.copy(0.35f), RoundedCornerShape(18.dp))
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically
              ) {
                  // Gold-ring logo
                  Box(
                      Modifier.size(56.dp)
                          .clip(CircleShape)
                          .background(
                              Brush.sweepGradient(
                                  listOf(Color(0xFFF6D365), GoldDeep, Color(0xFFF6D365))
                              )
                          )
                          .padding(2.dp)
                          .clip(CircleShape)
                          .background(Navy),
                      contentAlignment = Alignment.Center
                  ) {
                      if (current.logo.isNotBlank()) {
                          AsyncImage(
                              model = current.logo, contentDescription = current.name,
                              contentScale = ContentScale.Fit,
                              modifier = Modifier.size(44.dp).clip(CircleShape)
                          )
                      } else {
                          Text(
                              current.name.take(3).uppercase(), color = Gold,
                              fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                              maxLines = 1
                          )
                      }
                  }
                  Spacer(Modifier.width(14.dp))
                  Column(Modifier.weight(1f)) {
                      Text(
                          current.name, color = Color.White,
                          fontWeight = FontWeight.ExtraBold, fontSize = 20.sp,
                          maxLines = 1, overflow = TextOverflow.Ellipsis
                      )
                      Row(verticalAlignment = Alignment.CenterVertically) {
                          if (current.category.isNotBlank()) {
                              Text(
                                  current.category, color = Color(0xFFCBD5E1),
                                  fontSize = 13.sp, maxLines = 1,
                                  overflow = TextOverflow.Ellipsis
                              )
                              Text("  ·  ", color = Muted, fontSize = 13.sp)
                          }
                          Text(
                              "● LIVE", color = LiveGreen, fontSize = 12.sp,
                              fontWeight = FontWeight.Bold
                          )
                      }
                  }
                  IconButton(
                      onClick = { step(-1) }, enabled = order.size > 1,
                      modifier = Modifier.size(48.dp).clip(CircleShape)
                          .background(Color.White.copy(0.08f))
                          .border(1.dp, Gold.copy(0.6f), CircleShape)
                  ) {
                      Icon(
                          Icons.Filled.SkipPrevious, "Previous channel",
                          tint = Color(0xFFF6D365), modifier = Modifier.size(24.dp)
                      )
                  }
                  Spacer(Modifier.width(10.dp))
                  IconButton(
                      onClick = { step(1) }, enabled = order.size > 1,
                      modifier = Modifier.size(56.dp)
                          .shadow(10.dp, CircleShape)
                          .clip(CircleShape)
                          .background(
                              Brush.linearGradient(
                                  listOf(Color(0xFFF6D365), GoldDeep)
                              )
                          )
                  ) {
                      Icon(
                          Icons.Filled.SkipNext, "Next channel",
                          tint = Navy, modifier = Modifier.size(28.dp)
                      )
                  }
              }
              Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
              ) {
                notice?.let {
                    Text(
                        it, color = Color(0xFFFFD27D), fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                if (failedAll && current.servers.isNotEmpty()) {
                    Button(
                        onClick = { serverIndex = 0; failedAll = false; notice = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) { Text(if (bn) "আবার চেষ্টা করো" else "Retry") }
                }


                if (current.servers.size > 1) {
                    Text(
                        if (bn) "সার্ভার বেছে নাও" else "Choose server",
                        color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(current.servers.indices.toList()) { i ->
                            val s = current.servers[i]
                            val active = i == serverIndex
                            Text(
                                "${s.name} · ${s.format.uppercase()}",
                                color = if (active) Navy else Color.White,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                    .background(if (active) Gold else Color(0xFF1D2C47))
                                    .border(1.dp, Gold.copy(0.3f), RoundedCornerShape(10.dp))
                                    .clickable { serverIndex = i; failedAll = false; notice = null }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                if (current.description.isNotBlank()) {
                    Text(
                        current.description, color = Muted, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                if (moreChannels.isNotEmpty()) {
                    Text(
                        if (bn) "আরো চ্যানেল" else "More channels",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp)
                    )
                    Column(
                        Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        moreChannels.chunked(3).forEach { rowChannels ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowChannels.forEach { ch ->
                                    Box(Modifier.weight(1f)) {
                                        ChannelCard(
                                            ch, ch.slug in favorites,
                                            { switchTo(ch.slug) }, { onToggleFav(ch.slug) }
                                        )
                                    }
                                }
                                repeat(3 - rowChannels.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
              } // end scrollable middle section
                // Footer fixed at the bottom, outside the scroll area.
                Text(
                    "Made With Love By: Sojib Khan · SINCE 2012",
                    color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(
    bn: Boolean,
    apiBase: String,
    workerUrl: String = "",
    onSaveWorker: (String) -> Unit = {},
    onSaveBase: (String) -> Unit,
    onToggleLang: () -> Unit,
    onBack: () -> Unit
) {
    var base by remember(apiBase) { mutableStateOf(apiBase) }
    var worker by remember(workerUrl) { mutableStateOf(workerUrl) }
    var saving by remember { mutableStateOf(false) }
    NavyBackground {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Text(
                    if (bn) "সেটিংস" else "Settings",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp
                )
            }
            Spacer(Modifier.height(16.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (bn) "Auto Sync চালু আছে" else "Auto Sync is on",
                        color = Color.White, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (bn) "কোনো সেটআপ লাগবে না — চ্যানেল নিজে নিজে আপডেট হবে।"
                        else "No setup needed — channels update automatically.",
                        color = Muted, fontSize = 13.sp
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (bn) "ভাষা: বাংলা" else "Language: English",
                        color = Color.White, modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onToggleLang,
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                    ) { Text(if (bn) "English" else "বাংলা", fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoldRingMedallion(56, "▶")
                Spacer(Modifier.height(10.dp))
                Text("CodeCloud.BD Stream v1.0", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Made With Love By: Sojib Khan", color = Gold, fontSize = 13.sp)
                Text("SINCE 2012", color = Muted, fontSize = 11.sp, letterSpacing = 3.sp)
            }
        }
    }
}
