package com.thebrowser.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.recap.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy")
private fun n(x: Number) = "%,d".format(x.toLong())

/** Animations are off when the person turned system animations off (reduced motion) or paused them in the story. */
@Composable private fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember { runCatching { AndroidSettings.Global.getFloat(ctx.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
}

@Composable private fun Counter(target: Long, animate: Boolean, suffix: String = "", size: Int = 56) {
    val p = remember(target) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(target, animate) { if (animate) p.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) else p.snapTo(1f) }
    Text(n((target * p.value).toLong()) + suffix, fontSize = size.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = (size + 4).sp)
}

@Composable private fun Caption(t: String, alpha: Float = 0.8f) = Text(t, color = Color.White.copy(alpha = alpha), fontSize = 16.sp)
@Composable private fun Headline(t: String) = Text(t, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
@Composable private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) =
    Column(modifier.background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(HRadius.card)).padding(HSpace.x3)) {
        Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
    }
@Composable private fun StatGrid(items: List<Pair<String, String>>) =
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        items.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) { row.forEach { (l, v) -> StatBox(l, v, Modifier.weight(1f)) }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }
    }
@Composable private fun BarRow(label: String, value: Int, max: Int, animate: Boolean) {
    val f = remember(value, max) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(value, animate) { if (animate) f.animateTo(1f, tween(800)) else f.snapTo(1f) }
    Column(Modifier.padding(vertical = 3.dp)) {
        Row { Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(n(value), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp) }
        Box(Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxWidth(if (max == 0) 0f else (value.toFloat() / max) * f.value).fillMaxHeight().background(Color.White, RoundedCornerShape(3.dp)))
        }
    }
}
@Composable private fun Columns(values: List<Int>, labels: List<String>, highlight: Int, animate: Boolean) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val f = remember(values) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(values, animate) { if (animate) f.animateTo(1f, tween(900)) else f.snapTo(1f) }
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(Modifier.fillMaxWidth().height((96.dp * (v.toFloat() / max) * f.value).coerceAtLeast(2.dp)).background(if (i == highlight) Color.White else Color.White.copy(alpha = 0.45f), RoundedCornerShape(3.dp)))
                if (labels.isNotEmpty()) Text(labels[i], color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp, maxLines = 1)
            }
        }
    }
}

class Slide(val section: String, val colours: List<Color>, val body: @Composable ColumnScope.(Boolean) -> Unit)

private fun hue(h: Float, s: Float = 0.6f, v: Float = 0.55f) = Color.hsv(h % 360f, s, v)
private fun gradient(h: Float) = listOf(hue(h, 0.65f, 0.65f), hue(h + 40, 0.7f, 0.35f))


// ---------------------------------------------------------------- the full-screen story player

@Composable
fun StoryPlayer(title: String, slides: List<Slide>, onExit: () -> Unit, onFinished: () -> Unit = {}, cards: List<ShareCard> = emptyList()) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    var paused by remember { mutableStateOf(false) }
    var jumpOpen by remember { mutableStateOf(false) }
    var pickCard by remember { mutableStateOf(false) }
    var shareThis by remember { mutableStateOf<ShareCard?>(null) }
    var replayKey by remember { mutableIntStateOf(0) }
    val pager = rememberPagerState(pageCount = { slides.size })
    LaunchedEffect(pager.currentPage) { if (pager.currentPage == slides.lastIndex) onFinished() }
    Dialog(onDismissRequest = onExit, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val s = slides[page]
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(s.colours))) {
                    key(replayKey) {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = HSpace.x6).padding(top = 64.dp, bottom = 72.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
                            s.body(this, !paused && !reduced && pager.currentPage == page)
                        }
                    }
                }
            }
            // progress + header
            Column(Modifier.fillMaxWidth().safeDrawingPadding().padding(HSpace.x3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                    slides.indices.forEach { i -> Box(Modifier.weight(1f).height(3.dp).background(if (i <= pager.currentPage) Color.White else Color.White.copy(alpha = 0.3f), RoundedCornerShape(2.dp))) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    IconButton({ paused = !paused }) { if (paused) Icon(Icons.Default.PlayArrow, "Resume animations", tint = Color.White) else Text("❚❚", color = Color.White, fontSize = 16.sp) }
                    IconButton({ jumpOpen = true }) { Icon(Icons.Default.Menu, "Jump to a section", tint = Color.White) }
                    IconButton({ replayKey++; scope.launch { pager.scrollToPage(0) } }) { Icon(Icons.Default.Refresh, "Replay recap", tint = Color.White) }
                    IconButton(onExit) { Icon(Icons.Default.Close, "Exit recap", tint = Color.White) }
                }
            }
            // controls
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding().padding(HSpace.x3), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } }, enabled = pager.currentPage > 0) { Icon(Icons.Default.KeyboardArrowLeft, "Previous", tint = Color.White) }
                TextButton({ scope.launch { pager.scrollToPage(slides.lastIndex) } }) { Text("Skip recap", color = Color.White) }
                Spacer(Modifier.weight(1f))
                if (cards.isNotEmpty() && pager.currentPage == slides.lastIndex) TextButton({ pickCard = true }) { Text("Share…", color = Color.White) }
                IconButton({ scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(slides.lastIndex)) } }, enabled = pager.currentPage < slides.lastIndex) { Icon(Icons.Default.KeyboardArrowRight, "Next", tint = Color.White) }
            }
            if (pickCard) AlertDialog(onDismissRequest = { pickCard = false }, confirmButton = { TextButton({ pickCard = false }) { Text("Cancel") } }, title = { Text("Share a card") }, text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { cards.forEach { c -> TextButton({ pickCard = false; shareThis = c }) { Text(c.title) } } }
            })
            shareThis?.let { ShareDialog(it) { shareThis = null } }
            if (jumpOpen) AlertDialog(onDismissRequest = { jumpOpen = false }, confirmButton = { TextButton({ jumpOpen = false }) { Text("Close") } }, title = { Text("Jump to") }, text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { slides.forEachIndexed { i, s -> TextButton({ jumpOpen = false; scope.launch { pager.scrollToPage(i) } }) { Text("${i + 1}. ${s.section}") } } }
            })
        }
    }
}

// ---------------------------------------------------------------- weekly slides

internal fun weeklySlides(w: WeeklyRecap, newlyUnlocked: List<BadgeDef>): List<Slide> {
    val s = w.stats
    val h = (w.weekStart.toEpochDay() % 360).toFloat()
    val range = "${w.weekStart.format(DATE)} – ${w.weekEnd.format(DATE)}"
    fun cmp(label: String) = w.comparison?.changes?.firstOrNull { it.label == label }
    fun cmpLine(c: Change?, noun: String): String? = c?.let { if (it.delta == 0) "Same $noun as last week" else if (it.percent != null) "${if (it.delta > 0) "+" else "−"}${kotlin.math.abs(it.percent!!)}% $noun vs last week (${if (it.delta > 0) "+" else "−"}${kotlin.math.abs(it.delta)})" else "${if (it.delta > 0) "+" else "−"}${kotlin.math.abs(it.delta)} $noun vs last week" }
    val out = ArrayList<Slide>()
    out += Slide("Your Week in Numbers", gradient(h)) { a ->
        Caption("Hydrogen Weekly · $range"); Headline("Your Week in Numbers")
        Counter(s.pages.toLong(), a, " pages"); Caption(listOfNotNull(cmpLine(cmp("Pages visited"), "pages")).firstOrNull() ?: "Comparison needs a previous week of data")
        StatGrid(listOf("Sessions" to n(s.sessions), "Time browsing" to RecapEngine.durationLabel(s.ms), "Websites" to n(s.uniqueSites), "Avg session" to RecapEngine.durationLabel(s.avgSessionMs), "Browsing days" to "${s.activeDays} of 7", "Searches" to n(s.searches), "Bookmarks" to n(s.bookmarks), "Downloads" to n(s.downloads), "Tabs opened" to n(s.tabsOpened), "Most tabs at once" to n(s.peakTabs)))
    }
    out += Slide("Your Favourite Destination", gradient(h + 30)) { a ->
        Caption("Your Favourite Destination")
        val top = s.topSites.firstOrNull()
        Headline(top?.name ?: "No clear favourite yet"); if (top != null) Caption("${n(top.count)} pages this week")
        w.comparison?.let { c -> if (c.favouriteChanged == true) Caption("Your favourite changed — last week it was ${c.previousFavourite}.") else if (c.favouriteChanged == false) Caption("Same favourite as last week.") }
        s.topSites.take(5).let { l -> l.forEach { BarRow(it.name, it.count, l.first().count, a) } }
        s.topEngine?.let { Caption("Most used search engine: ${it.name.replaceFirstChar { c -> c.uppercase() }}") }
        s.mostRevisited?.let { Caption("Most revisited: ${it.name} (${it.count} days)") }
    }
    out += Slide("Just One More Discovery", gradient(h + 60)) { _ ->
        Caption("Just One More Discovery"); Headline("${s.newSites.size} new websites")
        Caption("${s.revisitedSites} websites you already knew came back too.")
        cmpLine(cmp("New websites"), "new websites")?.let { Caption(it) }
        s.newSites.take(5).forEach { Text("• $it", color = Color.White, fontSize = 16.sp) }
    }
    out += Slide("Your Busiest Day", gradient(h + 90)) { a ->
        Caption("Your Busiest Day")
        val d = s.busiestDay
        Headline(d?.first?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault()) ?: "—"); if (d != null) Caption("${d.first.format(DATE)} · ${n(d.second)} pages")
        Caption("Most active hour: ${s.busiestHour?.let { RecapEngine.hourLabel(it.first) } ?: "—"}")
        Caption("You browsed on ${s.activeDays} of 7 days.")
    }
    out += Slide("Your Browsing Personality", gradient(h + 120)) { _ ->
        Caption("Your Browsing Personality")
        val p = w.personality
        if (p == null) { Headline("Not enough yet"); Caption("A personality needs at least ${RecapEngine.MIN_PAGES_FOR_PERSONALITY} pages in the period.") }
        else { Headline(p.primary.title); Caption(p.primary.blurb); p.evidence.forEach { Text("• $it", color = Color.White, fontSize = 15.sp) }; p.secondary?.let { Caption("Also: ${it.title}") } }
    }
    out += Slide("Your Favourite Corner of the Web", gradient(h + 150)) { a ->
        Caption("Your Favourite Corner of the Web"); Headline(s.topCategories.firstOrNull()?.name ?: "—")
        s.topCategories.let { l -> l.forEach { BarRow(it.name, it.count, l.first().count, a) } }
    }
    out += Slide("Down the Rabbit Hole", gradient(h + 180)) { _ ->
        Caption("Down the Rabbit Hole"); Headline(if (s.longestSessionMs > 0) RecapEngine.durationLabel(s.longestSessionMs) else "—"); Caption("Your longest session this week")
        Caption("${s.longSessions} session${if (s.longSessions == 1) "" else "s"} over 30 minutes")
    }
    out += Slide("New Faces, New Places", gradient(h + 210)) { _ ->
        Caption("New Faces, New Places"); Headline("${s.newSites.size} first-time visits")
        s.newSites.take(8).forEach { Text("• $it", color = Color.White, fontSize = 16.sp) }
        if (s.newSites.size > 8) Caption("…and ${s.newSites.size - 8} more")
    }
    out += Slide("Your Weekly Achievements", gradient(h + 240)) { _ ->
        Caption("Your Weekly Achievements"); Headline(if (newlyUnlocked.isEmpty()) "No new badges this week" else "${newlyUnlocked.size} new badge${if (newlyUnlocked.size == 1) "" else "s"}")
        newlyUnlocked.forEach { d -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) { BadgeArt(d, true, 56.dp); Column { Text(d.name, color = Color.White, fontWeight = FontWeight.Bold); Text(d.description, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp) } } }
        Caption("Badges are never a reason to browse more. There is nothing to chase.", 0.6f)
    }
    return out
}

internal fun weeklyCards(w: WeeklyRecap): List<ShareCard> {
    val st = w.stats; val h = (w.weekStart.toEpochDay() % 360).toFloat(); val range = "${w.weekStart.format(DATE)} – ${w.weekEnd.format(DATE)}"
    return listOfNotNull(
        ShareCard("Hydrogen Weekly · $range", "Your Week", listOf(ShareLine("${n(st.pages)} pages", LineKind.Stat), ShareLine("${n(st.uniqueSites)} websites", LineKind.Stat), ShareLine("${RecapEngine.durationLabel(st.ms)} browsing", LineKind.Stat), ShareLine("Favourite: ${st.topSites.firstOrNull()?.name ?: "—"}", LineKind.Site)), h),
        w.personality?.let { p -> ShareCard("Hydrogen Weekly", p.primary.title, listOf(ShareLine(p.primary.blurb)) + p.evidence.map { ShareLine(it, LineKind.Stat) }, h + 60) },
        if (st.topSites.isEmpty()) null else ShareCard("Hydrogen Weekly", "My top websites", st.topSites.take(5).mapIndexed { i, r -> ShareLine("${i + 1}. ${r.name}", LineKind.Site) }, h + 120),
        st.topCategories.firstOrNull()?.let { ShareCard("Hydrogen Weekly", "Favourite corner of the web", listOf(ShareLine(it.name, LineKind.Category)), h + 180) },
    )
}
internal fun annualCards(a: AnnualRecap): List<ShareCard> {
    val st = a.stats; val h = (a.year * 37 % 360).toFloat()
    return listOfNotNull(
        ShareCard("Hydrogen Annual ${a.year}", "Your Year", listOf(ShareLine("${n(st.pages)} pages", LineKind.Stat), ShareLine("${n(st.uniqueSites)} websites", LineKind.Stat), ShareLine("${RecapEngine.durationLabel(st.ms)} browsing", LineKind.Stat), ShareLine("${st.activeDays} active days", LineKind.Stat), ShareLine("Longest streak: ${a.longestStreak} days", LineKind.Stat)), h),
        a.personality?.let { p -> ShareCard("Hydrogen Annual ${a.year}", p.primary.title, listOf(ShareLine(p.primary.blurb)) + p.evidence.map { ShareLine(it, LineKind.Stat) }, h + 60) },
        if (st.topSites.isEmpty()) null else ShareCard("Hydrogen Annual ${a.year}", "My top five websites", st.topSites.take(5).mapIndexed { i, r -> ShareLine("${i + 1}. ${r.name}", LineKind.Site) }, h + 120),
        st.topCategories.firstOrNull()?.let { ShareCard("Hydrogen Annual ${a.year}", "Favourite category", listOf(ShareLine(it.name, LineKind.Category)), h + 180) },
        if (a.awards.isEmpty()) null else ShareCard("Hydrogen Annual ${a.year}", "My annual awards", a.awards.map { aw -> ShareLine("${aw.title}: ${aw.headline}", if (aw.id in setOf("destination", "returning", "discovery")) LineKind.Site else if (aw.id == "world") LineKind.Category else LineKind.Plain) }, h + 240),
    )
}
internal fun badgeCard(d: BadgeDef, unlockedOn: String?) = ShareCard("Hydrogen achievement", d.name, listOfNotNull(ShareLine(d.description), ShareLine("${d.rarity.label} · ${d.category.label}"), unlockedOn?.let { ShareLine("Unlocked $it", LineKind.Stat) }), (d.id.hashCode() and 0x7fffffff) % 360f)

// ---------------------------------------------------------------- annual slides

internal fun annualSlides(a: AnnualRecap, data: RecapData, unlockedThisYear: List<BadgeDef>, totalBadges: Int, onStart: (() -> Unit)? = null): List<Slide> {
    val s = a.stats; val y = a.year; val h = (y * 37 % 360).toFloat()
    val monthly = IntArray(12); val hourly = IntArray(24)
    data.days.forEach { (k, v) -> val d = runCatching { LocalDate.parse(k) }.getOrNull() ?: return@forEach; if (d.year == y) { monthly[d.monthValue - 1] += v.pages; v.hours.forEach { (hr, c) -> hr.toIntOrNull()?.let { if (it in 0..23) hourly[it] += c } } } }
    val monthNames = (1..12).map { java.time.Month.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3) }
    val out = ArrayList<Slide>()
    out += Slide("Welcome to Hydrogen Annual", gradient(h)) { _ ->
        Spacer(Modifier.height(48.dp)); Text("HYDROGEN ANNUAL", color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, letterSpacing = 4.sp)
        Text("$y", color = Color.White, fontSize = 88.sp, fontWeight = FontWeight.Bold); Text("Every visit tells a story.", color = Color.White, fontSize = 22.sp)
        Spacer(Modifier.height(24.dp)); Caption("Your Year.  Swipe or tap › to begin.")
    }
    out += Slide("Your Year in Numbers", gradient(h + 25)) { an ->
        Caption("Your Year in Numbers"); Counter(s.pages.toLong(), an, " pages")
        StatGrid(listOf("Sessions" to n(s.sessions), "Time browsing" to RecapEngine.durationLabel(s.ms), "Websites" to n(s.uniqueSites), "Avg per day" to RecapEngine.durationLabel(a.avgDailyMs), "Avg session" to RecapEngine.durationLabel(s.avgSessionMs), "Active days" to n(s.activeDays), "Longest streak" to "${a.longestStreak} days"))
    }
    out += Slide("A Year of Journeys", gradient(h + 50)) { an ->
        Caption("A Year of Journeys"); Headline("${n(s.sessions)} journeys")
        Columns(monthly.toList(), monthNames, (a.busiestMonth?.first ?: 0) - 1, an)
        StatGrid(listOf("Longest session" to RecapEngine.durationLabel(s.longestSessionMs), "Avg tabs / session" to "%.1f".format(s.avgTabsPerSession), "Searches" to n(s.searches), "Bookmarks" to n(s.bookmarks), "Downloads" to n(s.downloads)))
    }
    out += Slide("Your Favourite Destinations", gradient(h + 75)) { an ->
        Caption("Your Favourite Destinations"); Headline(s.topSites.firstOrNull()?.name ?: "—")
        s.topSites.forEach { BarRow(it.name, it.count, s.topSites.first().count, an) }
        s.mostRevisited?.let { Caption("Most revisited: ${it.name} (${it.count} days)") }; s.topEngine?.let { Caption("Search engine: ${it.name.replaceFirstChar { c -> c.uppercase() }} · ${n(it.count)} searches") }
    }
    out += Slide("Your World of Interests", gradient(h + 100)) { an ->
        Caption("Your World of Interests"); Headline(s.topCategories.firstOrNull()?.name ?: "—")
        s.topCategories.forEach { BarRow(it.name, it.count, s.topCategories.first().count, an) }
        Caption("${a.categoryDiversity} categories · diversity ${(a.diversityScore * 100).toInt()}%"); if (a.countries.isNotEmpty()) Caption("${a.countries.size} country domains: ${a.countries.take(8).joinToString { it.uppercase() }}")
    }
    out += Slide("Your Browsing Personality", gradient(h + 125)) { _ ->
        Caption("Your Browsing Personality"); val p = a.personality
        if (p == null) { Headline("Not enough yet"); Caption("A personality needs at least ${RecapEngine.MIN_PAGES_FOR_PERSONALITY} pages in the year.") }
        else { Headline(p.primary.title); Caption(p.primary.blurb); p.evidence.forEach { Text("• $it", color = Color.White, fontSize = 15.sp) }; p.secondary?.let { Caption("Also: ${it.title} — ${it.blurb}") } }
    }
    out += Slide("The Unexpected Discoveries", gradient(h + 150)) { _ ->
        Caption("The Unexpected Discoveries"); Headline("${n(s.newSites.size)} new websites")
        a.interestingNewSite?.let { Caption("The one you kept coming back to: ${it.name} (${it.count} pages)") }
        s.newSites.take(5).forEach { Text("• $it", color = Color.White, fontSize = 16.sp) }
    }
    out += Slide("Your Busiest Month", gradient(h + 175)) { an ->
        Caption("Your Busiest Month"); Headline(a.busiestMonth?.let { java.time.Month.of(it.first).getDisplayName(TextStyle.FULL, Locale.getDefault()) } ?: "—")
        Columns(monthly.toList(), monthNames, (a.busiestMonth?.first ?: 0) - 1, an)
        a.busiestWeekday?.let { Caption("Busiest weekday: ${it.first.getDisplayName(TextStyle.FULL, Locale.getDefault())}") }
    }
    out += Slide("The Hour That Was Yours", gradient(h + 200)) { an ->
        Caption("The Hour That Was Yours"); Headline(s.busiestHour?.let { RecapEngine.hourLabel(it.first) } ?: "—")
        Columns(hourly.toList(), (0..23).map { if (it % 6 == 0) "$it" else "" }, s.busiestHour?.first ?: -1, an)
        a.favouritePeriod?.let { Caption("Favourite time of day: $it") }
    }
    out += Slide("Your Achievements", gradient(h + 225)) { _ ->
        Caption("Your Achievements"); Headline("${unlockedThisYear.size} unlocked in $y"); Caption("${data.unlocked.size} of $totalBadges overall")
        unlockedThisYear.take(8).forEach { d -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) { BadgeArt(d, true, 48.dp); Text(d.name, color = Color.White, fontWeight = FontWeight.SemiBold) } }
    }
    out += Slide("Your Annual Awards", gradient(h + 250)) { _ ->
        Caption("Your Annual Awards"); a.awards.forEach { aw -> Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(HRadius.card)).padding(HSpace.x3)) { Text(aw.title, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp); Text(aw.headline, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text("${aw.detail} · ${aw.value}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp) } }
        if (a.awards.isEmpty()) Caption("Awards appear once there is browsing data for the year.")
    }
    out += Slide("A Look Back at Last Year", gradient(h + 275)) { _ ->
        Caption("A Look Back at ${y - 1}")
        val c = a.comparison
        if (c == null) { Headline("No ${y - 1} to compare"); Caption("Hydrogen has no browsing data from last year, so it will not invent a comparison.") }
        else { Headline("$y vs ${y - 1}"); c.changes.forEach { ch -> Text("${ch.label}: ${n(ch.current)} vs ${n(ch.previous)}" + (ch.percent?.let { " (${if (it >= 0) "+" else ""}$it%)" } ?: ""), color = Color.White, fontSize = 16.sp) }; c.favouriteChanged?.let { Caption(if (it) "Your favourite website changed from ${c.previousFavourite}." else "Same favourite website as last year.") } }
    }
    out += Slide("Your Final Chapter", gradient(h + 300)) { _ ->
        Caption("Your Final Chapter"); Headline("That was your $y."); Caption("${n(s.pages)} pages · ${n(s.uniqueSites)} websites · ${RecapEngine.durationLabel(s.ms)}")
        a.personality?.let { Caption("You were ${it.primary.title}.") }
        Caption("Thanks for browsing with Hydrogen. Every visit tells a story.", 0.9f)
    }
    return out
}


// ---------------------------------------------------------------- Settings → Recaps & achievements

@Composable
fun RecapSection(vm: BrowserViewModel) {
    val data = vm.recap
    val today = remember { LocalDate.now() }
    val zone = remember { java.time.ZoneId.systemDefault() }
    var screen by remember { mutableStateOf("home") }          // home | weekly | annual | achievements | archive
    var weekStart by remember { mutableStateOf(RecapEngine.latestCompletedWeekStart(today)) }
    var year by remember { mutableIntStateOf(today.year) }
    var badgeId by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    // badge unlock animation: shown once for each newly unlocked badge
    vm.recapFresh.firstOrNull()?.let { b -> BadgeUnlockDialog(b) { vm.recapFresh = vm.recapFresh.drop(1) } }
    LaunchedEffect(vm.recapJump) {
        when (vm.recapJump) {
            "weekly" -> { weekStart = RecapEngine.latestCompletedWeekStart(today); screen = "weekly" }
            "annual" -> { year = RecapEngine.annualPeriodYear(today) ?: today.year; screen = "annual" }
            "achievements" -> screen = "achievements"
        }
        vm.recapJump = null
    }

    when (screen) {
        "weekly" -> {
            val w = remember(data, weekStart) { RecapEngine.weekly(data, weekStart) }
            val unlocked = remember(data, weekStart) { RecapEngine.achievementsUnlockedIn(data, weekStart, weekStart.plusDays(6), zone).mapNotNull { Achievements.byId(it) } }
            LaunchedEffect(weekStart) { vm.recapMarkWeeklyOpened(weekStart.toString(), weekStart.year); vm.recapMarkAnnounced(weekStart.toString()) }
            StoryPlayer("Hydrogen Weekly", weeklySlides(w, unlocked), onExit = { screen = "home" }, cards = weeklyCards(w))
        }
        "annual" -> {
            val a = remember(data, year) { RecapEngine.annual(data, year) }
            val unlocked = remember(data, year) { data.unlocked.filter { java.time.Instant.ofEpochMilli(it.value).atZone(zone).year == year }.keys.mapNotNull { Achievements.byId(it) } }
            StoryPlayer("Hydrogen Annual $year", annualSlides(a, data, unlocked, Achievements.catalogue.size), onExit = { screen = "home" }, onFinished = { vm.recapMarkAnnualOpened(year) }, cards = annualCards(a))
        }
        "achievements" -> AchievementsScreen(vm, badgeId, { badgeId = it }) { screen = "home"; badgeId = null }
        "archive" -> ArchiveScreen(data, today, onBack = { screen = "home" }, onWeek = { weekStart = it; screen = "weekly" }, onYear = { year = it; screen = "annual" })
        else -> RecapHome(vm, data, today, onOpenWeekly = { weekStart = RecapEngine.latestCompletedWeekStart(today); screen = "weekly" }, onOpenAnnual = { year = today.year; screen = "annual" },
            onAchievements = { screen = "achievements" }, onArchive = { screen = "archive" }, onClear = { confirmClear = true })
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false }, title = { Text("Clear recap data?") },
        text = { Text("This deletes your recap statistics and badges. History, bookmarks and saved passwords are not touched.") },
        confirmButton = { TextButton({ vm.recapClear(); confirmClear = false }) { Text("Clear") } }, dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } })
}

@Composable
private fun RecapHome(vm: BrowserViewModel, data: RecapData, today: LocalDate, onOpenWeekly: () -> Unit, onOpenAnnual: () -> Unit, onAchievements: () -> Unit, onArchive: () -> Unit, onClear: () -> Unit) {
    val lastWeek = RecapEngine.latestCompletedWeekStart(today)
    val hasWeek = RecapEngine.statsFor(data, lastWeek, lastWeek.plusDays(6)).hasData
    val hasYear = RecapEngine.statsFor(data, LocalDate.of(today.year, 1, 1), today).hasData
    val statuses = remember(data) { Achievements.statuses(data, System.currentTimeMillis(), today) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        item { SettingSwitch("Browsing recaps", "Counts pages, sessions and time on this device to build Hydrogen Weekly and Hydrogen Annual. Private tabs are never counted. Nothing leaves your device.", data.enabled, { vm.recapSetEnabled(it) }) }
        item {
            HCard(Modifier.fillMaxWidth().clickable(enabled = hasWeek) { onOpenWeekly() }) {
                Text("Hydrogen Weekly", style = MaterialTheme.typography.titleMedium)
                Text("Seven days. Countless discoveries.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (hasWeek) "Your Week · ${lastWeek.format(DATE)} – ${lastWeek.plusDays(6).format(DATE)}" + if (data.weeklyAnnounced != lastWeek.toString()) "  ·  New" else "" else "Nothing recorded for last week yet.", color = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            HCard(Modifier.fillMaxWidth().clickable(enabled = hasYear) { onOpenAnnual() }) {
                Text("Hydrogen Annual ${today.year}", style = MaterialTheme.typography.titleMedium)
                Text("Every visit tells a story.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (hasYear) "Open Your Year" else "Browse a little and your year will appear here.", color = MaterialTheme.colorScheme.primary)
            }
        }
        item { HCard(Modifier.fillMaxWidth().clickable { onAchievements() }) { Text("My Achievements", style = MaterialTheme.typography.titleMedium); Text("${statuses.count { it.unlocked }} of ${statuses.size} earned · ${Achievements.completion(statuses)}%", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        item { HCard(Modifier.fillMaxWidth().clickable { onArchive() }) { Text("Recap archive", style = MaterialTheme.typography.titleMedium); Text("Past weeks and years", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        item { RecapNotifyCard(vm) }
        item { TextButton(onClear) { Text("Clear recap data") } }
    }
}

@Composable
private fun ArchiveScreen(data: RecapData, today: LocalDate, onBack: () -> Unit, onWeek: (LocalDate) -> Unit, onYear: (Int) -> Unit) {
    val weeks = remember(data) { RecapEngine.weeklyArchive(data, today) }
    val years = remember(data) { RecapEngine.annualYears(data) }
    val zone = remember { java.time.ZoneId.systemDefault() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("Recap archive", style = MaterialTheme.typography.titleLarge) } }
        item { Text("ANNUAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (years.isEmpty()) item { Text("No years recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(years) { y ->
            val a = remember(data, y) { RecapEngine.annual(data, y) }
            HCard(Modifier.fillMaxWidth().clickable { onYear(y) }) { Text("Hydrogen Annual $y", style = MaterialTheme.typography.titleMedium); Text("${n(a.stats.pages)} pages · ${RecapEngine.durationLabel(a.stats.ms)} · favourite ${a.stats.topSites.firstOrNull()?.name ?: "—"}", fontSize = 13.sp) }
        }
        item { Text("WEEKLY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (weeks.isEmpty()) item { Text("No completed weeks yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(weeks) { w ->
            val unlocked = RecapEngine.achievementsUnlockedIn(data, w.weekStart, w.weekEnd, zone).size
            HCard(Modifier.fillMaxWidth().clickable { onWeek(w.weekStart) }) {
                Text("Week ${w.weekOfYear} · ${w.weekStart.format(DATE)} – ${w.weekEnd.format(DATE)}", style = MaterialTheme.typography.titleSmall)
                Text("${n(w.stats.pages)} pages · ${RecapEngine.durationLabel(w.stats.ms)} · favourite ${w.stats.topSites.firstOrNull()?.name ?: "—"} · $unlocked achievement${if (unlocked == 1) "" else "s"}", fontSize = 13.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- achievements

@Composable
private fun AchievementsScreen(vm: BrowserViewModel, openId: String?, onOpen: (String?) -> Unit, onBack: () -> Unit) {
    val data = vm.recap
    val statuses = remember(data) { Achievements.statuses(data, System.currentTimeMillis(), LocalDate.now()) }
    val zone = remember { java.time.ZoneId.systemDefault() }
    val open = statuses.firstOrNull { it.def.id == openId }
    if (open != null) { BadgeDetail(open, zone) { onOpen(null) }; return }
    val recent = statuses.filter { it.unlocked }.sortedByDescending { it.unlockedAt }.take(5)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("My Achievements", style = MaterialTheme.typography.titleLarge) } }
        item {
            HCard(Modifier.fillMaxWidth()) {
                Text("${statuses.count { it.unlocked }} of ${statuses.size} earned", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress = { Achievements.completion(statuses) / 100f }, Modifier.fillMaxWidth())
                Text("${Achievements.completion(statuses)}% complete", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Badges recognise what you already do. They never ask you to browse more.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (recent.isNotEmpty()) {
            item { Text("RECENTLY UNLOCKED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { Row(Modifier.fillMaxWidth().horizontalScrollCompat(), horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) { recent.forEach { Box(Modifier.clickable { onOpen(it.def.id) }) { BadgeArt(it.def, true, 64.dp) } } } }
        }
        BadgeCategory.values().forEach { cat ->
            val list = statuses.filter { it.def.category == cat }
            item { Text("${cat.label.uppercase()}  ${list.count { it.unlocked }}/${list.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = HSpace.x3)) }
            items(list) { st ->
                Row(Modifier.fillMaxWidth().clickable { onOpen(st.def.id) }.padding(vertical = HSpace.x2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HSpace.x3)) {
                    BadgeArt(st.def, st.unlocked, 56.dp)
                    Column(Modifier.weight(1f)) {
                        Text(st.def.name, style = MaterialTheme.typography.titleSmall); Text(st.def.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!st.unlocked) { LinearProgressIndicator(progress = { st.fraction }, Modifier.fillMaxWidth().padding(top = 4.dp)); Text("${n(minOf(st.progress, st.def.target))} / ${n(st.def.target)} ${st.def.unit}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        else Text(st.def.rarity.label, fontSize = 11.sp, color = rarityColours(st.def.rarity).first)
                    }
                }
            }
        }
    }
}

@Composable private fun Modifier.horizontalScrollCompat(): Modifier = this.then(Modifier.horizontalScroll(rememberScrollState()))

@Composable
private fun BadgeDetail(st: BadgeStatus, zone: java.time.ZoneId, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { IconButton(onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("Achievement", style = MaterialTheme.typography.titleLarge) }
        BadgeArt(st.def, st.unlocked, 160.dp)
        Text(st.def.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(st.def.rarity.label, color = rarityColours(st.def.rarity).first, fontWeight = FontWeight.SemiBold)
        Text(st.def.description, textAlign = TextAlign.Center)
        Text("Category: ${st.def.category.label}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        var sharing by remember { mutableStateOf(false) }
        if (st.unlocked) { Text("Unlocked ${java.time.Instant.ofEpochMilli(st.unlockedAt!!).atZone(zone).toLocalDate().format(DATE)}", fontWeight = FontWeight.SemiBold); OutlinedButton({ sharing = true }) { Text("Share this badge") } }
        if (sharing) ShareDialog(badgeCard(st.def, st.unlockedAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate().format(DATE) })) { sharing = false }
        else { LinearProgressIndicator(progress = { st.fraction }, Modifier.fillMaxWidth()); Text("${n(minOf(st.progress, st.def.target))} / ${n(st.def.target)} ${st.def.unit}") }
    }
}

@Composable
private fun BadgeUnlockDialog(b: BadgeDef, onDone: () -> Unit) {
    val s = remember(b.id) { Animatable(0.2f) }
    val reduced = rememberReducedMotion()
    LaunchedEffect(b.id) { if (reduced) s.snapTo(1f) else s.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
    AlertDialog(onDismissRequest = onDone, confirmButton = { TextButton(onDone) { Text("Nice") } }, title = { Text("Achievement unlocked") }, text = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
            Box(Modifier.scale(s.value)) { BadgeArt(b, true, 120.dp) }
            Text(b.name, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text(b.rarity.label, color = rarityColours(b.rarity).first); Text(b.description, textAlign = TextAlign.Center)
        }
    })
}

// ---------------------------------------------------------------- Home screen cards

/** A compact Weekly card when a new recap is ready, and an Annual card during the annual period. Nothing is shown when recaps are off or empty. */
@Composable
fun RecapHomeCards(vm: BrowserViewModel, ink: Color) {
    val data = vm.recap
    if (!data.enabled) return
    val today = remember { LocalDate.now() }
    val week = RecapEngine.latestCompletedWeekStart(today)
    val newWeek = data.weeklyAnnounced != week.toString() && RecapEngine.statsFor(data, week, week.plusDays(6)).hasData
    val year = RecapEngine.annualPeriodYear(today)
    val showAnnual = year != null && data.annualHidden != year && RecapEngine.statsFor(data, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)).hasData
    if (!newWeek && !showAnnual) return
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(top = HSpace.x4), verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        if (showAnnual && year != null) HomeRecapCard("Hydrogen Annual $year", "Every visit tells a story.", "Open", { vm.recapJump = "annual"; vm.manage = com.thebrowser.ManageSection.Recap }, { vm.recapHideAnnualCard(year) })
        if (newWeek) HomeRecapCard("Your Hydrogen Weekly is ready", "Seven days. Countless discoveries.", "See your week", { vm.recapJump = "weekly"; vm.manage = com.thebrowser.ManageSection.Recap }, { vm.recapMarkAnnounced(week.toString()) })
    }
}

@Composable
private fun HomeRecapCard(title: String, sub: String, action: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF5B4BDB), Color(0xFF1F9BE0))), RoundedCornerShape(HRadius.card)).clickable { onOpen() }.padding(start = HSpace.x4, top = HSpace.x2, bottom = HSpace.x2), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp); Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp); Text(action, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        IconButton(onDismiss) { Icon(Icons.Default.Close, "Dismiss", tint = Color.White) }
    }
}
