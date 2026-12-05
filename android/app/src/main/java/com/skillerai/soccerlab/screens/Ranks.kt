package com.skillerai.soccerlab.screens

// RANKS + GLOBAL LEADERBOARD (Screens/Ranks.swift). Your rank is the level badge you already earn, fed by everything
// you do in the app (Lab.bonusXP). Signed-in players also appear on one global leaderboard: the phone sends its XP total
// to public.xp_sync, which caps how fast it can rise, and reads the table back. Shown name = first name + initial; a
// player can hide from the table and still see their own place.
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skillerai.soccerlab.core.Account
import com.skillerai.soccerlab.core.Lang
import com.skillerai.soccerlab.core.Supabase
import com.skillerai.soccerlab.core.tr
import com.skillerai.soccerlab.core.trf
import com.skillerai.soccerlab.data.AppStore
import com.skillerai.soccerlab.data.Library
import com.skillerai.soccerlab.data.Rarity
import com.skillerai.soccerlab.data.level
import com.skillerai.soccerlab.data.xp
import com.skillerai.soccerlab.ui.AppBackground
import com.skillerai.soccerlab.ui.C
import com.skillerai.soccerlab.ui.F
import com.skillerai.soccerlab.ui.Haptic
import com.skillerai.soccerlab.ui.Haptics
import com.skillerai.soccerlab.ui.SignInButtons
import com.skillerai.soccerlab.ui.Sheet
import com.skillerai.soccerlab.ui.T
import com.skillerai.soccerlab.ui.W
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.ceil
import kotlin.math.max

object Ranks {
    @Serializable
    data class Row(val place: Int, val name: String, val pos: String? = null, val xp: Int, val me: Boolean = false) {
        val id: String get() = "$place-$name-$xp-$me"
    }

    @Serializable
    private data class Reply(val rank: Int, val total: Int, val xp: Int = 0, val hidden: Boolean = false)

    /** My place among everyone, and how many players there are (once synced). */
    var rank by mutableStateOf<Int?>(null)
        private set
    var total by mutableStateOf<Int?>(null)
        private set
    var hidden by mutableStateOf(false)
        private set
    var board by mutableStateOf<List<Row>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    private var lastSync = 0L

    /** "Top 5%" from rank and total. */
    val topPercent: Int?
        get() {
            val r = rank ?: return null
            val t = total ?: return null
            if (t <= 0) return null
            return max(1, ceil(r.toDouble() / t.toDouble() * 100).toInt())
        }

    /** Send my XP and get my place. At most once a minute unless `force`. */
    suspend fun sync(store: AppStore, force: Boolean = false, hide: Boolean? = null) {
        if (!Account.signedIn) return
        if (!(force || hide != null || System.currentTimeMillis() - lastSync > 60_000)) return
        lastSync = System.currentTimeMillis()
        val a = store.answers
        val args = buildJsonObject {
            put("p_xp", store.xp); put("p_name", "${a.first} ${a.last}"); put("p_position", a.position)
            if (hide != null) put("p_hidden", hide)
        }
        val r = runCatching {
            var el: JsonElement = Supabase.rpc("xp_sync", args)
            if (el is JsonArray) el = el.first()
            Prefs_json.decodeFromJsonElement(Reply.serializer(), el)
        }.getOrNull() ?: return
        rank = r.rank; total = r.total; hidden = r.hidden
    }

    /** TODAY / WEEK / TOTAL: XP gained today, since Monday (UTC), or ever. */
    enum class Scope(val raw: String) {
        today("today"), week("week"), total("total");
        val tab: String get() = raw.uppercase()
        val subtitle: String get() = when (this) { today -> "XP today"; week -> "XP this week"; total -> "Total XP" }
    }

    /** Each period's table once loaded: the top 50 plus my own row wherever I am. */
    val boards = mutableStateMapOf<Scope, List<Row>>()

    suspend fun loadBoard(store: AppStore) = load(store, Scope.total, force = true)

    private fun rows(el: JsonElement): List<Row>? = runCatching {
        Prefs_json.decodeFromJsonElement(ListSerializer(Row.serializer()), el)
    }.getOrNull()

    suspend fun load(store: AppStore, scope: Scope, force: Boolean = false) {
        if (!Account.signedIn) return
        loading = true
        try {
            sync(store, force = force)
            // public.leaderboard_period; the old table if it isn't there yet
            val list = runCatching { rows(Supabase.rpc("leaderboard_period", buildJsonObject { put("p_scope", scope.raw); put("p_limit", 50) })) }.getOrNull()
            if (list != null) {
                boards[scope] = list
                if (scope == Scope.total) board = list
            } else if (scope == Scope.total) {
                val old = runCatching { rows(Supabase.rpc("leaderboard", buildJsonObject { put("p_limit", 50) })) }.getOrNull()
                if (old != null) { boards[Scope.total] = old; board = old }
            }
        } finally {
            loading = false
        }
    }

    suspend fun setHidden(yes: Boolean, store: AppStore) {
        sync(store, hide = yes)
        boards.clear()
        loadBoard(store)
    }
}

private val Prefs_json get() = com.skillerai.soccerlab.core.Prefs.json

// MARK: - Home: your rank

@Composable
internal fun RankXPBar(progress: Double, height: Dp) = StatsXpBar(progress, height)

@Composable
fun HomeRankCard() {
    val store = AppStore.shared
    var open by remember { mutableStateOf(false) }
    val l = store.level
    val next = com.skillerai.soccerlab.data.LevelBadge.of(l.lv + 1)
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(C.char800).border(1.dp, C.line, shape).plainTap { open = true }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BadgePatch(l.badge, earned = true, size = 58.dp, fresh = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                T("RANK", StatsKit.kern(StatsKit.heavy(11f), 1.2f), C.muted)
                Spacer(Modifier.weight(1f))
                T(trf("Level %d", l.lv), F.round(12f, W.bold), C.muted, verbatim = true)
            }
            T(l.badge.name, StatsKit.heavy(19f), if (l.badge.rarity == Rarity.common) C.creme else l.badge.rarity.tint, verbatim = true)
            RankXPBar(l.progress, 7.dp)
            T(
                if (next.lv == l.badge.lv) trf("%d XP to level %d", l.need - l.into, l.lv + 1) else trf("%d XP to %s", l.need - l.into, next.name),
                StatsKit.digits(F.round(12f, W.semibold)), C.muted, verbatim = true,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
    }
    if (open) LevelsSheet { open = false }
}

// MARK: - Home: the global leaderboard card

@Composable
fun GlobalBoardCard() {
    val store = AppStore.shared
    var open by remember { mutableStateOf(false) }
    val signedIn = Account.signedIn
    LaunchedEffect(signedIn) { Ranks.loadBoard(store) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(C.char800).border(1.dp, C.line, shape).plainTap { open = true }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(C.gold.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.EmojiEvents, null, tint = C.gold, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T("GLOBAL LEADERBOARD", StatsKit.kern(StatsKit.heavy(11f), 1.2f), C.muted)
                val r = Ranks.rank
                if (!signedIn) {
                    T("Sign in to get ranked", F.round(17f, W.bold), C.creme)
                } else if (r != null) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        T("#$r", StatsKit.digits(StatsKit.heavy(26f)), C.creme, verbatim = true)
                        Ranks.topPercent?.let { p ->
                            Box(Modifier.clip(RoundedCornerShape(50)).background(C.brandHi).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                T(trf("Top %d%%", p), StatsKit.heavy(12f), C.brandInk, verbatim = true)
                            }
                        }
                    }
                } else {
                    T("See where you stand", F.round(17f, W.bold), C.creme)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted, modifier = Modifier.size(16.dp))
        }
        if (Ranks.board.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in Ranks.board.take(3)) {
                    Row(
                        Modifier.weight(1f).background(C.char850, RoundedCornerShape(12.dp)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        T("${r.place}", StatsKit.heavy(12f), if (r.place == 1) C.gold else C.muted, verbatim = true)
                        Column {
                            T(r.name, F.round(13f, W.bold), C.creme, maxLines = 1, verbatim = true)
                            T(trf("%s XP", StatsKit.int(r.xp)), F.round(11f, W.semibold), C.muted, maxLines = 1, verbatim = true)
                        }
                    }
                }
            }
        }
    }
    if (open) LeaderboardView { open = false }
}

// MARK: - the full table (a podium for the top three, TODAY / WEEK / TOTAL, a pinned "your standing" bar)

/** 1,234 -> "1.2k", 48,100 -> "48.1k", 312 -> "312" */
fun compactXP(n: Int): String {
    if (n < 1000) return "$n"
    val k = n / 1000.0
    if (k >= 100) return "${k.toInt()}k"
    val s = String.format(java.util.Locale.US, "%.1f", k)
    return (if (s.endsWith(".0")) s.dropLast(2) else s) + "k"
}

/** A round avatar with the first letter, in a colour picked from the name (the same name always gets the same colour). */
@Composable
fun InitialDot(name: String, size: Dp = 44.dp, ring: Color? = null) {
    val fills = listOf(0x1F3A5F, 0x4A2A55, 0x2F4A3A, 0x5A3A22, 0x23465A, 0x4D4A1F, 0x3A2F5F, 0x5A2A35)
    var n = 0
    name.codePoints().forEach { n = (n * 31 + it) and 0xFFFF }
    val fill = C.hex(fills[n % fills.size].toLong())
    val pad = if (ring == null) 0.dp else size * 0.07f
    val ringW = max(2.5f, size.value * 0.07f)
    Box(
        Modifier.size(size + pad * 2).let { m ->
            if (ring == null) m else m.then(Modifier.border(ringW.dp, ring, CircleShape))
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            val dotPx = with(androidx.compose.ui.platform.LocalDensity.current) { size.toPx() }
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    Color.White.copy(alpha = 0.18f), radius = dotPx / 2 - dotPx * 0.08f,
                    style = Stroke(max(1f, dotPx * 0.02f)),
                )
            }
            val first = name.trim().take(1).uppercase()
            Text(first, style = StatsKit.heavy(size.value * 0.42f), color = Color.White)
        }
    }
}

private val boardSilver = C.hex(0xC9CFD5)
private val boardBronze = C.hex(0xD98B4E)

private fun firstName(s: String): String = s.split(" ").firstOrNull { it.isNotEmpty() } ?: s

@Composable
fun LeaderboardView(onDismiss: () -> Unit) {
    val store = AppStore.shared
    val scopeScope = rememberCoroutineScope()
    var scope by remember { mutableStateOf(Ranks.Scope.total) }
    val signedIn = Account.signedIn
    val rows = Ranks.boards[scope] ?: if (scope == Ranks.Scope.total) Ranks.board else emptyList()
    val mine = rows.firstOrNull { it.me }
    val top3 = rows.take(3).filter { it.place <= 3 }
    LaunchedEffect(scope, signedIn) { Ranks.load(store, scope, force = Ranks.boards[scope] == null) }

    fun standingLine(m: Ranks.Row): String {
        if (m.place == 1) return if (scope == Ranks.Scope.total) tr("Top of the table. Keep training to stay there.") else tr("You're top. Keep it going.")
        val up = rows.lastOrNull { !it.me && it.xp > m.xp }
        if (up != null) return trf("%s XP to pass %s.", compactXP(up.xp - m.xp + 1), firstName(up.name))
        return tr("One drill can move you up.")
    }

    Sheet(onDismiss) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            Box(Modifier.matchParentSize().background(C.char900))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = if (mine != null && !Ranks.hidden) 96.dp else 30.dp)) {
                // header
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(50.dp).background(C.char800, CircleShape).border(1.dp, C.line, CircleShape).plainTap(onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Close"), tint = C.creme, modifier = Modifier.size(24.dp)) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T("Leaderboard", StatsKit.heavy(30f), C.creme, maxLines = 1)
                        T(tr(scope.subtitle).uppercase(), StatsKit.kern(StatsKit.heavy(12f), 1.4f), C.muted, verbatim = true)
                    }
                    val p = mine?.place ?: if (scope == Ranks.Scope.total) Ranks.rank else null
                    if (signedIn && p != null) {
                        Column(
                            Modifier.size(58.dp).shadow(8.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand)
                                .background(C.char800, CircleShape).border(3.dp, C.brand, CircleShape),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            T("#$p", StatsKit.heavy(if (p >= 1000) 13f else 16f), C.creme, maxLines = 1, verbatim = true)
                            T("YOU", StatsKit.kern(StatsKit.heavy(9f), 1f), C.brandHi)
                        }
                    }
                }
                if (!signedIn) {
                    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.EmojiEvents, null, tint = C.brandHi, modifier = Modifier.size(40.dp))
                        T("Sign in to join the leaderboard.", F.round(16f, W.semibold), C.creme2)
                        SignInButtons()
                        Account.error?.let { T(it, F.round(13f, W.semibold), C.gold, verbatim = true) }
                    }
                } else {
                    // TODAY / WEEK / TOTAL
                    Row(
                        Modifier.fillMaxWidth().padding(top = 20.dp).background(C.char800, RoundedCornerShape(50)).border(1.dp, C.line, RoundedCornerShape(50)).padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (s in Ranks.Scope.values()) {
                            val on = scope == s
                            Box(
                                Modifier.weight(1f).height(46.dp)
                                    .let { if (on) it.shadow(8.dp, RoundedCornerShape(50), ambientColor = C.brand, spotColor = C.brand).background(C.brand, RoundedCornerShape(50)) else it }
                                    .plainTap { if (scope != s) { scope = s; Haptics.play(Haptic.stud) } },
                                contentAlignment = Alignment.Center,
                            ) { T(s.tab, StatsKit.kern(StatsKit.heavy(14f), 2f), if (on) Color.White else C.muted) }
                        }
                    }
                    if (rows.isEmpty()) {
                        if (Ranks.loading) {
                            Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = C.brandHi, modifier = Modifier.size(28.dp))
                            }
                        } else {
                            T(
                                if (scope == Ranks.Scope.total) "No one on the table yet." else if (scope == Ranks.Scope.today) "No XP earned today yet. Train to take the top spot." else "No XP earned this week yet. Train to take the top spot.",
                                F.round(15f, W.semibold), C.muted, Modifier.fillMaxWidth().padding(top = 60.dp, start = 20.dp, end = 20.dp), align = TextAlign.Center,
                            )
                        }
                    } else {
                        // podium (2nd, 1st, 3rd)
                        Box(Modifier.fillMaxWidth().padding(top = 26.dp)) {
                            Canvas(Modifier.matchParentSize()) {
                                drawCircle(
                                    Brush.radialGradient(listOf(C.brand.copy(alpha = 0.28f), Color.Transparent), center = Offset(size.width / 2, 170.dp.toPx()), radius = 170.dp.toPx()),
                                    radius = 170.dp.toPx(), center = Offset(size.width / 2, 170.dp.toPx()),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (i in listOf(1, 0, 2)) Box(Modifier.weight(1f)) { PodiumSpot(i, top3.getOrNull(i)) }
                            }
                        }
                        // divider
                        Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f).height(1.dp).background(C.line))
                            T("RANKINGS", StatsKit.kern(StatsKit.heavy(13f), 4f), C.muted, maxLines = 1)
                            Box(Modifier.weight(1f).height(1.dp).background(C.line))
                        }
                        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (r in rows.filter { r -> top3.none { it.id == r.id } }) BoardRow(r)
                        }
                    }
                    // show me
                    Row(
                        Modifier.fillMaxWidth().padding(top = 22.dp).background(C.char800, RoundedCornerShape(18.dp)).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            T("Show me on the leaderboard", F.round(15f, W.bold), C.creme)
                            T("Others see your first name, initial, position and XP.", F.round(12f, W.semibold), C.muted)
                        }
                        Switch(
                            checked = !Ranks.hidden, onCheckedChange = { on -> scopeScope.launch { Ranks.setHidden(!on, store) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = C.brand, checkedThumbColor = Color.White),
                        )
                    }
                    T(
                        "Earn XP by training drills with the timer, finishing sessions, reviewing film, running and logging food. Today starts again every night, and the week every Monday.",
                        F.round(12f, W.semibold), C.muted, Modifier.fillMaxWidth().padding(top = 12.dp), align = TextAlign.Center,
                    )
                }
            }
            // your standing (pinned)
            if (signedIn && mine != null && !Ranks.hidden) {
                val m = mine
                val shape = RoundedCornerShape(28.dp)
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 6.dp).fillMaxWidth()
                        .shadow(16.dp, shape, ambientColor = C.brand, spotColor = C.brand)
                        .background(Brush.linearGradient(listOf(C.brandHi.copy(alpha = 0.9f), C.brand, C.brandMid)), shape)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    T("#${m.place}", StatsKit.heavy(if (m.place >= 1000) 22f else 28f), Color.White, maxLines = 1, verbatim = true)
                    Box(
                        Modifier.size(50.dp).background(C.brandHi.copy(alpha = 0.35f), CircleShape).border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { T(store.answers.firstName.take(1).uppercase(), StatsKit.heavy(22f), Color.White, verbatim = true) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        T("YOUR STANDING", StatsKit.kern(StatsKit.heavy(12f), 1.6f), Color.White.copy(alpha = 0.85f))
                        T(standingLine(m), F.round(13f, W.semibold), Color.White, maxLines = 2, verbatim = true)
                    }
                    T(compactXP(m.xp), StatsKit.digits(StatsKit.heavy(26f)), Color.White, maxLines = 1, verbatim = true)
                }
            }
        }
    }
}

@Composable
private fun PodiumSpot(i: Int, r: Ranks.Row?) {
    val ring = listOf(C.brand, boardSilver, boardBronze)[i]
    val pic = if (i == 0) 76.dp else 58.dp
    val block = listOf(126, 90, 74)[i].dp
    val accent = if (i == 0) C.brandHi else if (i == 2) boardBronze else C.creme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (i == 0) Icon(Icons.Filled.WorkspacePremium, null, tint = C.brand, modifier = Modifier.size(30.dp))
        else Icon(Icons.Filled.MilitaryTech, null, tint = ring, modifier = Modifier.size(20.dp))
        if (r != null) {
            Box(if (i == 0) Modifier.shadow(14.dp, CircleShape, ambientColor = C.brand, spotColor = C.brand) else Modifier) { InitialDot(r.name, pic, ring) }
            T(if (r.me) tr("You") else firstName(r.name), F.round(if (i == 0) 18f else 16f, W.bold), C.creme2, maxLines = 1, verbatim = true)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                T(compactXP(r.xp), StatsKit.heavy(if (i == 0) 30f else 22f), accent, maxLines = 1, verbatim = true)
                T("XP", StatsKit.heavy(11f), if (i == 0) C.brandHi else if (i == 2) boardBronze else C.muted)
            }
        } else {
            Canvas(Modifier.size(pic)) {
                drawCircle(C.line, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * density, 5f * density))))
            }
            T("Open spot", F.round(14f, W.bold), C.muted)
            T(" ", StatsKit.heavy(22f), C.muted, verbatim = true)
        }
        val faces = listOf(
            listOf(C.brandHi, C.brand, C.brandMid),
            listOf(C.hex(0xF1F3F5), C.hex(0xC9CFD5), C.hex(0x8E969F)),
            listOf(C.hex(0xF2B482), C.hex(0xD98B4E), C.hex(0x9A5A2A)),
        )[i]
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier.padding(top = 4.dp).fillMaxWidth().height(block)
                .shadow(14.dp, shape, ambientColor = if (i == 0) C.brand else Color.Black, spotColor = if (i == 0) C.brand else Color.Black)
                .clip(shape).background(Brush.verticalGradient(faces))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), endY = block.value * 1.5f / 2)),
            contentAlignment = Alignment.Center,
        ) { T("${i + 1}", StatsKit.heavy(if (i == 0) 60f else 50f), Color.White, verbatim = true) }
    }
}

@Composable
private fun BoardRow(r: Ranks.Row) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().background(if (r.me) C.brand.copy(alpha = 0.16f) else C.char800, shape)
            .border(1.dp, if (r.me) C.brand.copy(alpha = 0.6f) else C.line, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).background(C.char700.copy(alpha = 0.7f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            T("${r.place}", StatsKit.digits(StatsKit.heavy(if (r.place >= 100) 14f else 18f)), C.muted, maxLines = 1, verbatim = true)
        }
        InitialDot(r.name, 50.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            T(if (r.me) trf("%s (you)", r.name) else r.name, StatsKit.heavy(17f), C.creme, maxLines = 1, verbatim = true)
            val p = r.pos
            if (!p.isNullOrEmpty()) {
                Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                    T(Library.shared.positions[p] ?: p, StatsKit.heavy(12f), C.creme2, maxLines = 1, verbatim = true)
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            T(compactXP(r.xp), StatsKit.digits(StatsKit.heavy(20f)), C.creme, verbatim = true)
            T("XP", StatsKit.kern(StatsKit.heavy(10f), 1.5f), C.muted)
        }
    }
}
