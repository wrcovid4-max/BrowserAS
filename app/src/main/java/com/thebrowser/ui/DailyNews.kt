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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

private const val EDITION_NOTE = "Test edition: headlines are placeholders refreshed with each app update."

private val STORIES = listOf(
    Story("TOP STORIES", "WORLD", "Malaysia to convene special ASEAN foreign ministers' meeting on Cambodia–Thailand border tensions",
        "Prime Minister Anwar Ibrahim said Malaysia, as ASEAN chair, will call the session soon.", "Nhan Dan", "https://en.nhandan.vn/world-news-in-brief-december-13-post156691.html"),
    Story("TOP STORIES", "UNITED NATIONS", "Security Council postpones straw poll to choose next UN chief",
        "Friday's secret ballot was delayed at Britain's urging, with about two weeks left to elect a successor to António Guterres.", "Reuters", "https://www.reuters.com/world/"),
    Story("TOP STORIES", "GULF", "Houthi attack on Riyadh tower injures 13",
        "The strike came after the group threatened a landmark in the Saudi capital; the coalition reports further intercepts.", "Anadolu Agency", "https://www.aa.com.tr/en/world"),
    Story("TOP STORIES", "MIDDLE EAST", "Iran courts neighbours as it seeks relief from US blockade and sanctions",
        "Tehran is pressing regional capitals for economic breathing room.", "The Boston Globe", "https://www.bostonglobe.com/news/world/"),
    Story("TOP STORIES", "UNITED STATES", "Court rules Trump administration unlawfully ended TPS for some 600,000 Venezuelans",
        "The ruling covers one of 14 countries whose protected status was terminated.", "Democracy Now", "https://www.democracynow.org/"),
    Story("TECHNOLOGY", "AI & SECURITY", "Anthropic bans use of Claude to research weaknesses in widely used encryption",
        "The company restricted its models from work aimed at breaking internet cryptography, amid cybersecurity fears.", "The Guardian", "https://www.theguardian.com/technology/2026/dec/08/anthropic-claude-ai-encryption"),
    Story("SCIENCE", "HEALTH", "Yale study: L-carnitine, common in red meat and fitness supplements, can amplify inflammation",
        "Researchers report the nutrient can unexpectedly drive inflammatory responses.", "ScienceDaily", "https://sciencedaily.com/news/top/science/"),
    Story("NATURE", "CONSERVATION", "Tiny Pacific seabird bounces back 300-fold on key breeding island after nearly half a century",
        "A long-running recovery effort has brought the colony back from the brink.", "Mongabay", "https://news.mongabay.com/list/global/"),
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

// ───────── Data ─────────

private data class Quote(val symbol: String, val name: String, val price: Double, val change: Double, val pct: Double)
/** school -> city -> six times (Fajr, Sunrise, Zuhr, Asr, Maghrib, Isha), exactly as Dawn prints them. */
private typealias Prayers = Map<String, Map<String, List<String>>>
private data class Markets(
    val quotes: List<Quote>, val rates: Map<String, Double>, val quoteError: String?, val rateError: String?,
    val prayers: Prayers, val prayerError: String?,
)

private fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15_000; c.readTimeout = 20_000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Hydrogen")
    try {
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        if (code !in 200..299) error("HTTP $code")
        return text
    } finally { c.disconnect() }
}

private suspend fun loadMarkets(): Markets = withContext(Dispatchers.IO) {
    var quotes = emptyList<Quote>(); var qErr: String? = null
    if (BuildConfig.TWELVE_DATA_API_KEY.isBlank()) qErr = "Market data isn't set up in this build."
    else runCatching {
        val symbols = TICKERS.joinToString(",") { it.first }
        val root = JSONObject(httpGet("https://api.twelvedata.com/quote?symbol=$symbols&apikey=${BuildConfig.TWELVE_DATA_API_KEY}"))
        if (root.optString("status") == "error") error(root.optString("message", "Market data unavailable"))
        quotes = TICKERS.mapNotNull { (sym, name) ->
            val o = root.optJSONObject(sym) ?: return@mapNotNull null
            if (o.optString("status") == "error") return@mapNotNull null
            val close = o.optString("close").toDoubleOrNull() ?: return@mapNotNull null
            Quote(sym, name, close, o.optString("change").toDoubleOrNull() ?: 0.0, o.optString("percent_change").toDoubleOrNull() ?: 0.0)
        }
        if (quotes.isEmpty()) error("No quotes returned")
    }.onFailure { qErr = it.message ?: "Market data unavailable" }

    var rates = emptyMap<String, Double>(); var rErr: String? = null
    if (BuildConfig.FX_API_KEY.isBlank()) rErr = "Exchange rates aren't set up in this build."
    else runCatching {
        val root = JSONObject(httpGet("https://v6.exchangerate-api.com/v6/${BuildConfig.FX_API_KEY}/latest/USD"))
        if (root.optString("result") != "success") error(root.optString("error-type", "Rates unavailable"))
        val cr = root.getJSONObject("conversion_rates")
        val m = mutableMapOf<String, Double>()
        for (c in listOf("IRR", "SAR", "PKR", "CNY", "EUR", "INR", "GBP")) cr.optDouble(c).takeIf { !it.isNaN() }?.let { m[c] = it }
        m["IRR"]?.let { m["TMN"] = it / 10.0 } // 1 Toman = 10 Rials
        rates = m
    }.onFailure { rErr = it.message ?: "Rates unavailable" }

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
    }.onFailure { pErr = "Prayer times unavailable right now." }
    Markets(quotes, rates, qErr, rErr, prayers, pErr)
}

// ───────── Once-a-day popup + the paper ─────────

private fun today(): String = LocalDate.now().toString()

/** Shows the "Daily Business News" popup the first time Home is seen each day; tapping it opens the paper. */
@Composable
fun DailyNewsHost(paperOpen: Boolean, setPaperOpen: (Boolean) -> Unit, onOpenLink: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("daily_news", Context.MODE_PRIVATE) }
    var popup by remember { mutableStateOf(prefs.getString("last_shown", "") != today()) }
    if (popup) {
        // Marked as shown straight away so it appears once per day even if dismissed.
        LaunchedEffect(Unit) { prefs.edit().putString("last_shown", today()).apply() }
        Dialog(onDismissRequest = { popup = false }) {
            Surface(
                Modifier.clickable { popup = false; setPaperOpen(true) },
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
    LaunchedEffect(Unit) { markets = loadMarkets() }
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
                        Column(Modifier.fillMaxWidth().clickable { onOpenLink(st.url) }) {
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
                Text("FAANG & OTHERS", Modifier.fillMaxWidth(), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = Ink, textAlign = TextAlign.Start)
                Spacer(Modifier.height(6.dp))
                val m = markets
                when {
                    m == null -> Text("Setting the type…", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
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
                    m == null -> Text("Setting the type…", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    m.rates.isEmpty() -> Text(m.rateError ?: "Exchange rates unavailable.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        RATE_ROWS.forEach { (code, label) ->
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
                    m == null -> Text("Setting the type…", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = Ink)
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
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clickable { onOpenLink(DAWN_PRAYERS) })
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
                modifier = Modifier.border(1.dp, Ink).background(if (on) Ink else Color.Transparent).clickable { onSelect(o) }.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}
