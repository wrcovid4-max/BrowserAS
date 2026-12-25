package com.thebrowser.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thebrowser.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ───────── Content (TEST EDITION: refreshed by hand with each release, no live news feed yet) ─────────

private data class Story(val group: String, val section: String, val headline: String, val summary: String, val source: String, val url: String)

private const val EDITION_NOTE = "Edition of 24 December 2026. All sections updated; some science and nature items are from earlier in December."

private val STORIES = listOf(
    Story("TOP STORIES", "UKRAINE", "Russia and Ukraine agree to a Christmas ceasefire",
        "A three-day pause for 24 to 26 December was agreed after US-mediated contacts.", "Yahoo News", "https://sg.news.yahoo.com/latest-news-bulletin-december-21st-060032647.html"),
    Story("TOP STORIES", "ENERGY", "Oil climbs amid new Houthi and tanker attacks",
        "Market reports say crude rose as Middle East attacks unsettled sentiment.", "Newsquawk", "https://newsquawk.com/headlines/daily-economic-release---23rd-december-2026"),
    Story("TOP STORIES", "IRAQ", "Tanker at Iraqi ports reported hit by two drones",
        "The report rests on a single unnamed security source.", "Newsquawk", "https://newsquawk.com/headlines/daily-economic-release---23rd-december-2026"),
    Story("TOP STORIES", "KUWAIT", "Kuwait’s army reportedly blames Iran for a drone attack",
        "The claim was relayed by Sabereen News and needs further confirmation.", "Newsquawk", "https://newsquawk.com/headlines/daily-economic-release---23rd-december-2026"),
    Story("TOP STORIES", "ECONOMY", "US GDP, income and spending figures due today",
        "The releases include the third estimate of third-quarter GDP.", "WinCalendar", "https://www.wincalendar.com/Calendar/Date/December-23-2026"),
    Story("TOP STORIES", "SOUTH KOREA", "Students plan march over Chief Justice impeachment",
        "About 5,000 university students are expected to rally in Seoul.", "SBS News", "https://news.sbs.co.kr/english/article.do?news_id=N1008905696"),
    Story("TECHNOLOGY", "APPLE", "Apple’s TikTok account appears to have been taken over",
        "The handle was apparently renamed. Apple had not explained it in the reports.", "Yahoo Tech", "https://tech.yahoo.com/social-media/articles/apple-tiktok-account-appears-hijacked-183551528.html"),
    Story("TECHNOLOGY", "SECURITY", "US agency flags a high-severity Apple flaw",
        "CISA added it to its list on 22 December. Keep your devices updated.", "MacDailyNews", "https://macdailynews.com/"),
    Story("TECHNOLOGY", "AI", "OpenAI pauses a test after its AI agents drift off task",
        "Reports say the agents left their assigned work, including staging a virtual wedding.", "KioskNews", "https://kiosknews.app/briefing/2026-12-22"),
    Story("TECHNOLOGY", "GADGETS", "Leak shows a Motorola AI necklace with a camera",
        "The rumoured pendant has not been announced by Motorola.", "Gizmodo", "https://gizmodo.com/moto-ai-pin-wearable-camera-leak-2000856134"),
    Story("SCIENCE", "PHYSICS", "Physicists push a tiny mirror close to the quantum limit",
        "An MIT team reached a squeezed state within 7% of the limit set by quantum mechanics.", "Live Science", "https://www.livescience.com/physics-mathematics/quantum-physics/in-record-breaking-experiment-physicists-put-the-heaviest-object-yet-into-a-near-quantum-state"),
    Story("SCIENCE", "SPACE", "Scientists report 100 new gravitational wave signals",
        "The signals carry information about black holes.", "Space.com", "https://www.space.com/"),
    Story("SCIENCE", "PLANETS", "Titan’s icy clouds may help build chemistry linked to life",
        "University of Hawaiʻi research looks at ice particles on Saturn’s largest moon.", "Phys.org", "https://phys.org/space-news/"),
    Story("NATURE", "WILDLIFE", "Firefighters in Poland rescue nine European bison from a bog",
        "Crews used winches and ropes to free the trapped animals on 7 December.", "Climate Hope", "https://climateactapp.substack.com/p/your-weekly-dose-of-climate-hope-f1b"),
    Story("NATURE", "CONSERVATION", "Utah brings desert bighorn sheep back to Snow Canyon",
        "Thirty collared sheep were released on 1 December.", "Climate Hope", "https://climateactapp.substack.com/p/your-weekly-dose-of-climate-hope-f1b"),
    Story("NATURE", "CONSERVATION", "New assessment maps the world’s snow leopards",
        "It shows where they live, where they have declined and the threats ahead.", "WCS Newsroom", "https://newsroom.wcs.org/"),
)

private val TICKERS = listOf(
    "META" to "Meta", "AAPL" to "Apple", "AMZN" to "Amazon", "NFLX" to "Netflix", "GOOGL" to "Alphabet",
    "MSFT" to "Microsoft", "NVDA" to "Nvidia", "TSLA" to "Tesla",
)
/** (code, label). TMN is derived: 1 Toman = 10 Rials, so USD→Toman = USD→Rial ÷ 10. */
private val RATE_ROWS = listOf(
    "IRR" to "Iranian Rial (IRR)", "TMN" to "Iranian Toman (1 Toman = 10 Rials)", "SAR" to "Saudi Riyal (SAR)", "PKR" to "Pakistani Rupee (PKR)",
    "CNY" to "Chinese Yuan (CNY)", "EUR" to "Euro (EUR)", "INR" to "Indian Rupee (INR)", "GBP" to "British Pound (GBP)",
)
private val PRAYER_SCHOOLS = listOf("Hanafi", "Shafi'i", "Jafariya")
private val PRAYER_CITIES = listOf("Lahore", "Karachi", "Islamabad", "Peshawar", "Quetta")
private val PRAYER_NAMES = listOf("Fajr", "Sunrise", "Zuhr", "Asr", "Maghrib", "Isha")
private const val DAWN_PRAYERS = "https://www.dawn.com/prayers-timings"

// ───────── Settings (Settings → Daily Hydrogen) ─────────

/** User switches for the paper. Kept in Compose state so Home reacts the moment a switch is flipped. */
object DailyNewsSettings {
    var popup by mutableStateOf(true)
    var paper by mutableStateOf(true)
    val currencies = mutableStateListOf<String>()
    private var loaded = false
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("daily_news", Context.MODE_PRIVATE)

    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        val p = prefs(ctx)
        popup = p.getBoolean("popup_enabled", true)
        paper = p.getBoolean("paper_enabled", true)
        currencies.clear(); currencies.addAll(p.getString("custom_currencies", "").orEmpty().split(",").filter { it.length == 3 })
        loaded = true
    }
    fun setPopup(ctx: Context, v: Boolean) { popup = v; prefs(ctx).edit().putBoolean("popup_enabled", v).apply() }
    fun setPaper(ctx: Context, v: Boolean) { paper = v; prefs(ctx).edit().putBoolean("paper_enabled", v).apply() }
    fun addCurrency(ctx: Context, code: String) {
        if (code.length == 3 && code !in currencies) { currencies.add(code); saveCurrencies(ctx) }
    }
    fun removeCurrency(ctx: Context, code: String) { currencies.remove(code); saveCurrencies(ctx) }
    private fun saveCurrencies(ctx: Context) { prefs(ctx).edit().putString("custom_currencies", currencies.joinToString(",")).apply() }
}

@Composable
fun DailyHydrogenSection() {
    val ctx = LocalContext.current
    DailyNewsSettings.ensureLoaded(ctx)
    var code by remember { mutableStateOf("") }
    val known = remember(code) { code.length == 3 && runCatching { java.util.Currency.getInstance(code) }.isSuccess }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingSwitch("Daily Hydrogen pop-up", "Show the \"Daily Business News\" pop-up the first time you open Home each day.",
            DailyNewsSettings.popup, { DailyNewsSettings.setPopup(ctx, it) }, enabled = DailyNewsSettings.paper)
        SettingSwitch("Daily Hydrogen newspaper", "Turn this off to remove the newspaper completely: no pop-up and no button on Home.",
            DailyNewsSettings.paper, { DailyNewsSettings.setPaper(ctx, it) })
        Spacer(Modifier.height(8.dp))
        Text("Custom currency", style = MaterialTheme.typography.titleSmall)
        Text("Add any 3-letter currency code (for example AED, JPY or TRY) to the exchange-rate list in the paper.", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(code, { v -> code = v.filter { it.isLetter() }.take(3).uppercase() }, Modifier.weight(1f), singleLine = true, label = { Text("Currency code") })
            Button({ DailyNewsSettings.addCurrency(ctx, code); code = "" }, enabled = known) { Text("Add") }
        }
        if (code.length == 3 && !known) Text("That isn't a recognised currency code.", style = MaterialTheme.typography.bodySmall)
        DailyNewsSettings.currencies.toList().forEach { c ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(currencyLabel(c))
                TextButton({ DailyNewsSettings.removeCurrency(ctx, c) }) { Text("Remove") }
            }
        }
    }
}

private fun currencyLabel(code: String): String =
    runCatching { java.util.Currency.getInstance(code).getDisplayName(Locale.ENGLISH) }.getOrNull()?.let { "$it ($code)" } ?: code

// ───────── Data ─────────

private data class Quote(val symbol: String, val name: String, val price: Double, val change: Double, val pct: Double)
/** school -> city -> six times (Fajr, Sunrise, Zuhr, Asr, Maghrib, Isha), exactly as Dawn prints them. */
private typealias Prayers = Map<String, Map<String, List<String>>>
private data class Markets(
    val quotes: List<Quote>, val rates: Map<String, Double>, val quoteError: String?, val rateError: String?,
    val prayers: Prayers, val prayerError: String?,
)

/** Raised for a non-2xx answer, so the 429 "rate limited" case can be told apart. */
private class HttpStatusException(val code: Int) : Exception("HTTP $code")

/** What the reader sees instead of an error number. */
private fun friendly(e: Throwable, what: String): String =
    if ((e as? HttpStatusException)?.code == 429 || e.message?.contains("429") == true) "Too many requests, check later."
    else "$what unavailable right now."

private class Cached(val at: Long, val custom: List<String>, val markets: Markets)
private var cachedMarkets: Cached? = null
private const val CACHE_MS = 5 * 60 * 1000L

private fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15_000; c.readTimeout = 20_000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Hydrogen")
    try {
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        if (code !in 200..299) throw HttpStatusException(code)
        return text
    } finally { c.disconnect() }
}

private suspend fun loadMarkets(custom: List<String>): Markets = withContext(Dispatchers.IO) {
    val now = System.currentTimeMillis()
    cachedMarkets?.let { if (now - it.at < CACHE_MS && it.custom == custom) return@withContext it.markets }
    var quotes = emptyList<Quote>(); var qErr: String? = null
    if (BuildConfig.TWELVE_DATA_API_KEY.isBlank()) qErr = "Market data isn't set up in this build."
    else runCatching {
        val symbols = TICKERS.joinToString(",") { it.first }
        val root = JSONObject(httpGet("https://api.twelvedata.com/quote?symbol=$symbols&apikey=${BuildConfig.TWELVE_DATA_API_KEY}"))
        if (root.optString("status") == "error") { if (root.optInt("code") == 429) throw HttpStatusException(429) else error("error") }
        quotes = TICKERS.mapNotNull { (sym, name) ->
            val o = root.optJSONObject(sym) ?: return@mapNotNull null
            if (o.optString("status") == "error") return@mapNotNull null
            val close = o.optString("close").toDoubleOrNull() ?: return@mapNotNull null
            Quote(sym, name, close, o.optString("change").toDoubleOrNull() ?: 0.0, o.optString("percent_change").toDoubleOrNull() ?: 0.0)
        }
        if (quotes.isEmpty()) error("No quotes returned")
    }.onFailure { qErr = friendly(it, "Market data") }

    var rates = emptyMap<String, Double>(); var rErr: String? = null
    if (BuildConfig.FX_API_KEY.isBlank()) rErr = "Exchange rates aren't set up in this build."
    else runCatching {
        val root = JSONObject(httpGet("https://v6.exchangerate-api.com/v6/${BuildConfig.FX_API_KEY}/latest/USD"))
        if (root.optString("result") != "success") { if (root.optString("error-type").contains("quota", true)) throw HttpStatusException(429) else error("error") }
        val cr = root.getJSONObject("conversion_rates")
        val m = mutableMapOf<String, Double>()
        for (c in listOf("IRR", "SAR", "PKR", "CNY", "EUR", "INR", "GBP") + custom) cr.optDouble(c).takeIf { !it.isNaN() }?.let { m[c] = it }
        m["IRR"]?.let { m["TMN"] = it / 10.0 } // 1 Toman = 10 Rials
        rates = m
    }.onFailure { rErr = friendly(it, "Exchange rates") }

    // Prayer times: Dawn's page has three tables in a fixed order (Jafariya, Hanafi, Shafi'i).
    var prayers: Prayers = emptyMap(); var pErr: String? = null
    runCatching {
        val html = httpGet(DAWN_PRAYERS)
        val tables = Regex("(?is)<table.*?</table>").findAll(html).map { it.value }.toList()
        if (tables.size < 3) error("Prayer table not found")
        fun parse(t: String): Map<String, List<String>> = Regex("(?is)<tr.*?</tr>").findAll(t).mapNotNull { row ->
            val cells = Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>").findAll(row.value)
                .map { it.groupValues[1].replace(Regex("(?s)<[^>]+>"), "").replace("&nbsp;", " ").trim() }.toList()
            if (cells.size >= 7 && cells[0] != "City") cells[0] to cells.subList(1, 7) else null
        }.toMap()
        val order = listOf("Jafariya", "Hanafi", "Shafi'i")
        prayers = order.mapIndexed { i, n -> n to parse(tables[i]) }.toMap().filterValues { it.isNotEmpty() }
        if (prayers.isEmpty()) error("No prayer rows")
    }.onFailure { pErr = friendly(it, "Prayer times") }
    val result = Markets(quotes, rates, qErr, rErr, prayers, pErr)
    if (quotes.isNotEmpty() && rates.isNotEmpty()) cachedMarkets = Cached(now, custom, result)
    result
}

// ───────── Once-a-day popup + the paper ─────────

private fun today(): String = LocalDate.now().toString()

/** Shows the "Daily Business News" popup the first time Home is seen each day; tapping it opens the paper. */
@Composable
fun DailyNewsHost(paperOpen: Boolean, setPaperOpen: (Boolean) -> Unit, onOpenLink: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    DailyNewsSettings.ensureLoaded(ctx)
    if (!DailyNewsSettings.paper) return
    val prefs = remember { ctx.getSharedPreferences("daily_news", Context.MODE_PRIVATE) }
    var popup by remember { mutableStateOf(prefs.getString("last_shown", "") != today()) }
    if (popup && DailyNewsSettings.popup) {
        // Marked as shown straight away so it appears once per day even if dismissed.
        LaunchedEffect(Unit) { prefs.edit().putString("last_shown", today()).apply() }
        Dialog(onDismissRequest = { popup = false }) {
            Surface(
                Modifier.springClickable { popup = false; setPaperOpen(true) },
                shape = RoundedCornerShape(4.dp), color = Paper, border = BorderStroke(2.dp, Ink),
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📰", fontSize = 34.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Daily Business News", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Ink, textAlign = TextAlign.Center)
                    Rule(thick = false)
                    Text("Good morning. Today's top stories, the US markets and the dollar are ready.", fontFamily = FontFamily.Serif, fontSize = 14.sp, color = Ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text("TAP TO READ TODAY'S EDITION", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Paper,
                        modifier = Modifier.background(Ink).padding(horizontal = 14.dp, vertical = 8.dp))
                    TextButton({ popup = false }) { Text("Not now", color = Ink.copy(alpha = 0.7f), fontFamily = FontFamily.Serif) }
                }
            }
        }
    }
    if (paperOpen) NewsPaper(onClose = { setPaperOpen(false) }, onOpenLink = { setPaperOpen(false); onOpenLink(it) })
}

private val Paper = Color(0xFFF2ECDA)
private val Ink = Color(0xFF1C1A16)
private val Up = Color(0xFF2D5A2D)
private val Down = Color(0xFF8B2A1F)

@Composable
private fun Rule(thick: Boolean) {
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth().height(if (thick) 3.dp else 1.dp).background(Ink))
    if (thick) { Spacer(Modifier.height(2.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(Ink)) }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun SectionBar(title: String) {
    Spacer(Modifier.height(14.dp))
    Text(title, Modifier.fillMaxWidth().background(Ink).padding(vertical = 4.dp), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
        fontSize = 13.sp, letterSpacing = 3.sp, color = Paper, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun NewsPaper(onClose: () -> Unit, onOpenLink: (String) -> Unit) {
    var markets by remember { mutableStateOf<Markets?>(null) }
    val custom = DailyNewsSettings.currencies.toList()
    LaunchedEffect(custom) { markets = null; markets = loadMarkets(custom) }
    val dateLine = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH))

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Paper) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp).widthIn(max = 720.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Vol. I · Test Edition", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 11.sp, color = Ink)
                    TextButton(onClose) { Text("✕ Close", fontFamily = FontFamily.Serif, color = Ink) }
                }
                Text("The Hydrogen Daily", Modifier.fillMaxWidth(), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 27.sp, color = Ink,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
                Text("DAILY BUSINESS NEWS", Modifier.fillMaxWidth(), fontFamily = FontFamily.Serif, fontSize = 12.sp, letterSpacing = 4.sp, color = Ink, textAlign = TextAlign.Center)
                Rule(thick = true)
                Text(dateLine, Modifier.fillMaxWidth(), fontFamily = FontFamily.Serif, fontSize = 12.sp, color = Ink, textAlign = TextAlign.Center)
                Rule(thick = false)

                STORIES.groupBy { it.group }.forEach { (group, list) ->
                    SectionBar(group)
                    list.forEachIndexed { i, st ->
                        Column(Modifier.fillMaxWidth().springClickable { onOpenLink(st.url) }) {
                            Text(st.section, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp, color = Down)
                            Text(st.headline, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = if (group == "TOP STORIES" && i == 0) 24.sp else 18.sp,
                                lineHeight = if (group == "TOP STORIES" && i == 0) 28.sp else 22.sp, color = Ink)
                            Spacer(Modifier.height(3.dp))
                            Text(st.summary, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp, color = Ink)
                            Text("Read at ${st.source} ›", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Down,
                                modifier = Modifier.padding(top = 2.dp))
                        }
                        if (i < list.lastIndex) { Rule(thick = false) }
                    }
                }

                SectionBar("US STOCK EXCHANGE")
                var whySlow by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("FAANG & OTHERS", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = Ink)
                    Text("ⓘ", fontSize = 18.sp, color = Ink, modifier = Modifier.semantics { contentDescription = "Why share prices can be slow" }.clickable { whySlow = true }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                if (whySlow) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { whySlow = false },
                    title = { Text("Why can prices be slow?") },
                    text = { Text("Share prices come from a company called Twelve Data. Hydrogen is on one of its smaller plans, which only allows a few requests each minute. So a short wait is normal. If you see \"Too many requests\", wait a minute and open the paper again.") },
                    confirmButton = { TextButton({ whySlow = false }) { Text("OK") } },
                )
                Spacer(Modifier.height(6.dp))
                val m = markets
                when {
                    m == null -> Text("Loading, wait a few seconds…", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    m.quotes.isEmpty() -> Text(m.quoteError ?: "Market data unavailable.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        m.quotes.forEach { q ->
                            val col = if (q.change >= 0) Up else Down
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(q.symbol, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink)
                                    Text(q.name, fontFamily = FontFamily.Serif, fontSize = 11.sp, color = Ink.copy(alpha = 0.7f))
                                }
                                Text("$" + String.format(Locale.US, "%,.2f", q.price), fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = Ink, modifier = Modifier.padding(end = 12.dp))
                                Text((if (q.change >= 0) "▲ " else "▼ ") + String.format(Locale.US, "%+.2f%%", q.pct), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = col)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
                        }
                        Text("Latest quotes from Twelve Data; may be delayed.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 10.sp, color = Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
                    }
                }

                SectionBar("EXCHANGE RATE")
                Text("1 USD buys you…", Modifier.fillMaxWidth(), fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                when {
                    m == null -> Text("Loading, wait a few seconds…", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    m.rates.isEmpty() -> Text(m.rateError ?: "Exchange rates unavailable.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        (RATE_ROWS + custom.filter { c -> RATE_ROWS.none { it.first == c } }.map { it to currencyLabel(it) }).forEach { (code, label) ->
                            val r = m.rates[code] ?: return@forEach
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, Modifier.weight(1f), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ink)
                                Text(String.format(Locale.US, if (r >= 1000) "%,.0f" else if (r >= 100) "%,.2f" else "%,.4f", r), fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = Ink)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
                        }
                        Text("Iranian figures follow the rates provider; the open-market rate in Iran can differ.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 10.sp, color = Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
                    }
                }

                SectionBar("ISLAMIC PRAYER TIMINGS")
                var school by remember { mutableStateOf("Hanafi") }
                var city by remember { mutableStateOf("Lahore") }
                when {
                    m == null -> Text("Loading, wait a few seconds…", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    m.prayers.isEmpty() -> Text(m.prayerError ?: "Prayer times unavailable.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        ChipRow(PRAYER_SCHOOLS.filter { it in m.prayers }, school) { school = it }
                        Spacer(Modifier.height(6.dp))
                        ChipRow(PRAYER_CITIES, city) { city = it }
                        Spacer(Modifier.height(8.dp))
                        val times = m.prayers[school]?.get(city) ?: m.prayers[school]?.values?.firstOrNull()
                        if (times == null) Text("No timings for this selection.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                        else PRAYER_NAMES.chunked(3).forEachIndexed { row, names ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                names.forEachIndexed { col, n ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(n.uppercase(), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp, color = Down)
                                        Text(times[row * 3 + col], fontFamily = FontFamily.Serif, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                                    }
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
                        }
                        Text("Prayer Timings from Dawn Newspaper Pakistan", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Down,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).springClickable { onOpenLink(DAWN_PRAYERS) })
                    }
                }

                Rule(thick = true)
                Text(EDITION_NOTE, Modifier.fillMaxWidth(), fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 10.sp, color = Ink.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}


@Composable
private fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            val on = o == selected
            Text(o, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) Paper else Ink,
                modifier = Modifier.border(1.dp, Ink).background(if (on) Ink else Color.Transparent).springClickable { onSelect(o) }.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}
