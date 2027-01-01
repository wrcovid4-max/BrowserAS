package com.thebrowser.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import android.content.Context
import android.content.Intent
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
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.core.features.DailyRanking
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ───────── Content (TEST EDITION: refreshed by hand with each release, no live news feed yet) ─────────

private const val EDITION_NOTE = "Edition of 2 January 2027. Some items are year-end reviews."

private val STORIES = listOf(
    Story("TOP STORIES", "PAKISTAN", "Soldiers martyred in Noshki and KP; 45 terrorists killed",
        "ISPR reports 18 soldiers martyred in the Noshki attack and five in KP operations.", "Dawn", "https://www.dawn.com/news/2055122/navigating-2027"),
    Story("TOP STORIES", "ECONOMY", "Saudi cabinet clears Pakistan–GCC trade pact for signing",
        "The prime minister thanked Crown Prince Mohammed bin Salman.", "Dawn", "https://www.dawn.com/news/2055122/navigating-2027"),
    Story("TOP STORIES", "IRAN", "Qatar leads push to head off conflict with Iran",
        "It comes as Washington weighs renewed strikes and Tehran warns of retaliation.", "Al Jazeera", "https://www.modernghana.com/videonews/aljazeera/1/780789"),
    Story("TOP STORIES", "GAZA", "New Year attacks kill seven relatives of a reporter",
        "The relatives belonged to the family of an Al Jazeera reporter.", "Al Jazeera", "https://www.modernghana.com/videonews/aljazeera/1/780789"),
    Story("TOP STORIES", "CUBA", "Cuba starts 2027 on edge after US strike",
        "Residents fear another attack on Havana.", "Al Jazeera", "https://www.modernghana.com/videonews/aljazeera/1/780741"),
    Story("CYBER CRIME", "BREACH", "Wyoming declares emergency after AI-assisted attacks",
        "Personal data was taken. It is the fourth US state to declare a cyber emergency in December.", "SecurityWeek", "https://www.securityweek.com/wyoming-becomes-fourth-state-to-declare-cyber-emergency-in-december/"),
    Story("CYBER CRIME", "AI THEFT", "Hacker stole code from two Gemini 4 models",
        "Google says an employee credential opened a testing environment.", "Al Jazeera", "https://www.aljazeera.com/economy/2026/12/30/google-says-hackers-stole-code-from-gemini-ai-models"),
    Story("CYBER CRIME", "BREACH", "Chemist Warehouse says customer data was accessed",
        "About 4,300 people in Australia and New Zealand are affected, including partial card details.", "The420", "https://the420.in/chemist-warehouse-data-breach-4300-customers-cyberattack"),
    Story("CYBER CRIME", "PAKISTAN", "Pakistan moves to harden cyber defences",
        "It follows December’s banking disruption. Easypaisa and JazzCash denied being attacked.", "News Alert", "https://newsalert.com.pk/pakistan-cybersecurity-ai-threats-measures/"),
    Story("CYBER CRIME", "SCAM", "Fake letter says Easypaisa is shutting down",
        "The bank says it is false. Never share your OTP, PIN or CNIC.", "TechJuice", "https://www.techjuice.pk/easypaisa-shutting-down-fake-letter/"),
    Story("CYBER CRIME", "SCAM", "Callers fishing for your OTP",
        "They pose as a bank, wallet, courier or PTA. Hang up and ring the official helpline.", "Pakistan Era", "https://pakera.pk/otp-scam-pakistan-tricks-what-to-do/"),
    Story("CYBER CRIME", "SCAM", "“Dial this code to fix your network”",
        "It can forward your calls, so voice OTPs reach the scammer. Don’t dial it.", "Pakistan Era", "https://pakera.pk/otp-scam-pakistan-tricks-what-to-do/"),
    Story("CYBER CRIME", "SCAM", "A “friend” asks for money on WhatsApp",
        "Hijacked accounts are used for this. Call them first. Report fraud to NCCIA on 1799.", "Pakistan Era", "https://pakera.pk/friend-relative-asking-money-whatsapp-scam-verify-pakistan/"),
    Story("CYBER CRIME", "SCAM", "New Year gift and reward links",
        "NCCIA has warned about them. Don’t tap. Report scam numbers to PTA on 0800-55055.", "Pakistan Era", "https://pakera.pk/new-year-quaid-day-gift-greeting-link-scam-whatsapp-pakistan/"),
    Story("TECHNOLOGY", "APPLE", "Attack code is public for a flaw fixed in iOS 27.3",
        "Working exploit kits followed within hours. Update your iPhone.", "9to5Mac", "https://9to5mac.com/2027/01/01/security-bite-apple-threat-landscape-review-december"),
    Story("TECHNOLOGY", "APPLE", "Apple breaks a 19-year iPhone tradition",
        "No new standard iPhone arrived in 2026. The iPhone 17 is still the latest.", "MacRumors", "https://www.macrumors.com/2027/01/01/apple-just-broke-a-tradition-of-19-years/"),
    Story("TECHNOLOGY", "APPLE", "Apple’s first 2027 products: what is expected",
        "Reports point to iPhone 18 and 18e, a new iPad and updated MacBooks. Unannounced.", "MacRumors", "https://www.macrumors.com/2027/01/01/apple-first-2027-products/"),
    Story("TECHNOLOGY", "APPLE TV", "Neuromancer leads Apple TV’s January",
        "It is one of three big series premieres.", "9to5Mac", "https://9to5mac.com/2027/01/01/heres-everything-new-apple-tv-has-coming-in-january-2/"),
    Story("SCIENCE", "PHYSICS", "CERN may have glimpsed the structure of empty space",
        "LHC data show a surplus that may match an effect predicted nearly 50 years ago.", "ScienceDaily", "https://www.sciencedaily.com/news/top/science/"),
    Story("SCIENCE", "HEALTH", "Three midlife risks tied to earlier dementia",
        "People free of high blood pressure, diabetes and smoking had nearly 13 more dementia-free years.", "ScienceDaily", "https://www.sciencedaily.com/news/top/science/"),
    Story("SCIENCE", "CLIMATE", "Warming could make coffee less flavourful",
        "Some Ethiopian varieties appear surprisingly resilient.", "ScienceDaily", "https://sciencedaily.com/releases/2026/12/261215075917.htm"),
    Story("NATURE", "WILDLIFE", "First palm cockatoo chick fledges from a man-made hollow",
        "The artificial nest is part of a habitat project in Australia.", "Mongabay", "https://news.mongabay.com/2027/01/mongabays-most-read-australia-stories-of-2026/"),
    Story("NATURE", "PLANTS", "Half of assessed Central Asian wild tulips are threatened",
        "27 of 53 species face extinction risk.", "Mongabay", "https://news.mongabay.com/short-article/2027/01/from-tulips-to-giant-water-lilies-four-stories-of-threatened-plants-from-2026"),
    Story("SPORT", "NBA", "Lakers edge Pelicans 116-111",
        "Los Angeles closed the year with a win in New Orleans.", "ESPN", "https://www.espn.co.uk/nba/schedule"),
    Story("SPORT", "NBA", "Thunder hold off Heat 114-109",
        "Oklahoma City won at home.", "ESPN", "https://www.espn.co.uk/nba/schedule"),
    Story("SPORT", "NCAAF", "Ole Miss beat USC 35-24",
        "The Rebels took the Las Vegas Bowl.", "ESPN", "https://www.espn.com/college-football/scoreboard"),
    Story("SPORT", "NCAAF", "UCLA shut out SMU 30-0",
        "The Bruins won the Sun Bowl.", "ESPN", "https://www.espn.com/college-football/scoreboard"),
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

// ───────── Look of the paper ─────────

private data class Look(val name: String, val paper: Color, val ink: Color, val up: Color, val down: Color)
private val LOOKS = listOf(
    Look("Cream", Color(0xFFF2ECDA), Color(0xFF1C1A16), Color(0xFF2D5A2D), Color(0xFF8B2A1F)),
    Look("White", Color(0xFFFFFFFF), Color(0xFF111111), Color(0xFF1B6E2D), Color(0xFFA32018)),
    Look("Sepia", Color(0xFFE8D5B5), Color(0xFF3B2A1A), Color(0xFF2F5D2A), Color(0xFF8B2A1F)),
    Look("Mint", Color(0xFFDDEFE3), Color(0xFF10291B), Color(0xFF1F6B35), Color(0xFF9A2C1F)),
    Look("Sky", Color(0xFFDCEBF7), Color(0xFF10223A), Color(0xFF1F6B35), Color(0xFF9A2C1F)),
    Look("Dark", Color(0xFF17171A), Color(0xFFE9E6DD), Color(0xFF7FD08A), Color(0xFFFF9C8F)),
)
private val FONTS = listOf("Newspaper" to FontFamily.Serif, "Simple" to FontFamily.SansSerif, "Typewriter" to FontFamily.Monospace, "Handwritten" to FontFamily.Cursive)
private val SIZES = listOf("Small" to 0.9f, "Normal" to 1f, "Large" to 1.15f, "Extra large" to 1.3f)
private val ONLY_CHOICES = listOf("All") + DailyRanking.defaultOrder
private val COMPANY_TARGETS = listOf("Wikipedia", "Website", "X", "Instagram", "Google Search")

private val look: Look get() = LOOKS.firstOrNull { it.name == DailyNewsSettings.background } ?: LOOKS.first()
private val Paper: Color get() = look.paper
private val Ink: Color get() = look.ink
private val Up: Color get() = look.up
private val Down: Color get() = look.down
private val PaperFont: FontFamily
    @Composable get() = if (DailyNewsSettings.syncFont) MaterialTheme.typography.bodyLarge.fontFamily ?: FontFamily.Default // Hydrogen's own font
        else FONTS.firstOrNull { it.first == DailyNewsSettings.font }?.second ?: FontFamily.Serif

/** ticker → Wikipedia article, official website, X name, Instagram name. */
private val COMPANIES = mapOf(
    "META" to listOf("Meta_Platforms", "https://www.meta.com", "Meta", "meta"),
    "AAPL" to listOf("Apple_Inc.", "https://www.apple.com", "Apple", "apple"),
    "AMZN" to listOf("Amazon_(company)", "https://www.amazon.com", "amazon", "amazon"),
    "NFLX" to listOf("Netflix", "https://www.netflix.com", "netflix", "netflix"),
    "GOOGL" to listOf("Alphabet_Inc.", "https://abc.xyz", "Google", "google"),
    "MSFT" to listOf("Microsoft", "https://www.microsoft.com", "Microsoft", "microsoft"),
    "NVDA" to listOf("Nvidia", "https://www.nvidia.com", "nvidia", "nvidia"),
    "TSLA" to listOf("Tesla,_Inc.", "https://www.tesla.com", "Tesla", "teslamotors"),
)

private fun companyUrl(symbol: String, target: String): String? {
    val c = COMPANIES[symbol] ?: return null
    return when (target) {
        "Website" -> c[1]
        "Google Search" -> "https://www.google.com/search?q=%24$symbol"
        "X" -> "https://x.com/${c[2]}"
        "Instagram" -> "https://www.instagram.com/${c[3]}/"
        else -> "https://en.wikipedia.org/wiki/${c[0]}"
    }
}

// ───────── Settings (Settings → Daily Hydrogen) ─────────

/** User switches for the paper. Kept in Compose state so Home reacts the moment a switch is flipped. */
object DailyNewsSettings {
    var popup by mutableStateOf(true)
    var paper by mutableStateOf(true)
    val currencies = mutableStateListOf<String>()
    var font by mutableStateOf("Newspaper")
    var syncFont by mutableStateOf(false)
    var size by mutableStateOf("Normal")
    var background by mutableStateOf("Cream")
    var companyTarget by mutableStateOf("Wikipedia")
    /** "All", or the one topic the whole paper is limited to. */
    var only by mutableStateOf("All")
    var learn by mutableStateOf(true)
    var order by mutableStateOf(DailyRanking.defaultOrder)
    var opens by mutableStateOf(emptyMap<String, Int>())
    private var loaded = false
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("daily_news", Context.MODE_PRIVATE)

    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        val p = prefs(ctx)
        popup = p.getBoolean("popup_enabled", true)
        paper = p.getBoolean("paper_enabled", true)
        currencies.clear(); currencies.addAll(p.getString("custom_currencies", "").orEmpty().split(",").filter { it.length == 3 })
        font = p.getString("font", null) ?: "Newspaper"
        syncFont = p.getBoolean("sync_font", false)
        size = p.getString("size", null) ?: "Normal"
        background = p.getString("background", null) ?: "Cream"
        companyTarget = p.getString("company_target", null) ?: "Wikipedia"
        learn = p.getBoolean("learn", true)
        only = p.getString("only_topic", null) ?: "All"
        order = DailyRanking.clean(p.getString("topic_order", "").orEmpty().split(","))
        opens = DailyRanking.defaultOrder.associateWith { p.getInt("opens_$it", 0) }.filterValues { it > 0 }
        loaded = true
    }
    fun choose(ctx: Context, key: String, v: String) {
        when (key) { "font" -> font = v; "size" -> size = v; "background" -> background = v; "company_target" -> companyTarget = v; "only_topic" -> only = v }
        prefs(ctx).edit().putString(key, v).apply()
    }
    fun setSync(ctx: Context, v: Boolean) { syncFont = v; prefs(ctx).edit().putBoolean("sync_font", v).apply() }
    fun setLearning(ctx: Context, v: Boolean) { learn = v; prefs(ctx).edit().putBoolean("learn", v).apply() }
    fun saveOrder(ctx: Context, v: List<String>) { order = v; prefs(ctx).edit().putString("topic_order", v.joinToString(",")).apply() }
    fun noteOpened(ctx: Context, topic: String) {
        if (!learn) return
        val n = (opens[topic] ?: 0) + 1
        opens = opens + (topic to n)
        prefs(ctx).edit().putInt("opens_$topic", n).apply()
    }
    fun forgetOpens(ctx: Context) {
        opens = emptyMap()
        prefs(ctx).edit().apply { DailyRanking.defaultOrder.forEach { remove("opens_$it") } }.apply()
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
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingSwitch("Daily Hydrogen pop-up", "Show the \"Daily Business News\" pop-up the first time you open Home each day.",
            DailyNewsSettings.popup, { DailyNewsSettings.setPopup(ctx, it) }, enabled = DailyNewsSettings.paper)
        SettingSwitch("Daily Hydrogen newspaper", "Turn this off to remove the newspaper completely: no pop-up and no button on Home.",
            DailyNewsSettings.paper, { DailyNewsSettings.setPaper(ctx, it) })
        Spacer(Modifier.height(8.dp))
        InfoHeading("Reading style", "How the newspaper looks. The preview uses example text and changes as soon as you pick a font, size or background.")
        ReadingPreview()
        SettingSwitch("Same font as Hydrogen", "The paper uses the font you picked for Hydrogen in Settings, Appearance, and changes when you change it.",
            DailyNewsSettings.syncFont, { DailyNewsSettings.setSync(ctx, it) })
        if (!DailyNewsSettings.syncFont) SettingChoice("Font", "The typeface used for headlines and stories in the paper.", FONTS.map { it.first }, DailyNewsSettings.font) { DailyNewsSettings.choose(ctx, "font", it) }
        SettingChoice("Text size", "Makes the text in the paper smaller or larger. It doesn't change the rest of Hydrogen.", SIZES.map { it.first }, DailyNewsSettings.size) { DailyNewsSettings.choose(ctx, "size", it) }
        SettingChoice("Background", "The paper colour behind the stories.", LOOKS.map { it.name }, DailyNewsSettings.background) { DailyNewsSettings.choose(ctx, "background", it) }
        SettingChoice("Tapping a company opens", "What opens when you tap a company in the share prices list.", COMPANY_TARGETS, DailyNewsSettings.companyTarget) { DailyNewsSettings.choose(ctx, "company_target", it) }
        Spacer(Modifier.height(8.dp))
        SettingChoice("Filters", "Fill the whole paper with one kind of story, such as only Sport or only Technology. Share prices, exchange rates and prayer times stay in the paper whichever you pick.",
            ONLY_CHOICES, DailyNewsSettings.only) { DailyNewsSettings.choose(ctx, "only_topic", it) }
        Spacer(Modifier.height(8.dp))
        InfoHeading("Story order", "The order topics appear in the paper. Use Up and Down to set your own. Moving a topic turns off \"Show more of what I read\".")
        SettingSwitch("Show more of what I read", "Hydrogen counts which kind of story you open or save, on this phone only, and moves those higher after a few opens. Turn it off to keep your own order.",
            DailyNewsSettings.learn, { DailyNewsSettings.setLearning(ctx, it) })
        val shown = DailyRanking.effectiveOrder(DailyNewsSettings.order, DailyNewsSettings.opens, DailyNewsSettings.learn)
        shown.forEachIndexed { i, topic ->
            fun moveBy(by: Int) {
                // Moving a topic by hand means the person wants their own order, so learning is switched off.
                DailyNewsSettings.saveOrder(ctx, DailyRanking.move(shown, topic, by))
                DailyNewsSettings.setLearning(ctx, false)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}. $topic", Modifier.weight(1f))
                TextButton({ moveBy(-1) }, enabled = i > 0) { Text("Up") }
                TextButton({ moveBy(1) }, enabled = i < shown.lastIndex) { Text("Down") }
            }
        }
        if (DailyNewsSettings.opens.isNotEmpty()) TextButton({ DailyNewsSettings.forgetOpens(ctx) }) { Text("Forget what I read") }
        Spacer(Modifier.height(8.dp))
        InfoHeading("Custom currency", "Add any 3-letter currency code (for example AED, JPY or TRY) to the exchange-rate list in the paper.")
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

@Composable
private fun SettingChoice(title: String, info: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    InfoHeading(title, info, MaterialTheme.typography.bodyMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> HChip(o == selected, { onSelect(o) }, { Text(o) }) }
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
    if (BuildConfig.TWELVE_DATA_API_KEY.isBlank()) runCatching {
        var last: Throwable? = null
        quotes = TICKERS.mapNotNull { (sym, name) ->
            runCatching {
                val o = JSONObject(httpGet("https://query1.finance.yahoo.com/v8/finance/chart/$sym?range=1d&interval=1d"))
                    .getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta")
                val price = o.getDouble("regularMarketPrice")
                val prev = o.getDouble("chartPreviousClose")
                Quote(sym, name, price, price - prev, (price - prev) / prev * 100)
            }.onFailure { last = it }.getOrNull()
        }
        if (quotes.isEmpty()) throw last ?: IllegalStateException("No quotes returned")
    }.onFailure { qErr = friendly(it, "Market data") }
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
    runCatching {
        val keyless = BuildConfig.FX_API_KEY.isBlank()
        val root = JSONObject(httpGet(if (keyless) "https://open.er-api.com/v6/latest/USD" else "https://v6.exchangerate-api.com/v6/${BuildConfig.FX_API_KEY}/latest/USD"))
        if (root.optString("result") != "success") { if (root.optString("error-type").contains("quota", true)) throw HttpStatusException(429) else error("error") }
        val cr = root.getJSONObject(if (keyless) "rates" else "conversion_rates")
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
fun DailyNewsHost(vm: BrowserViewModel, paperOpen: Boolean, setPaperOpen: (Boolean) -> Unit, onOpenLink: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    DailyNewsSettings.ensureLoaded(ctx)
    // Keep a copy of this release's edition, so it can still be read after the next update replaces it.
    LaunchedEffect(Unit) { EditionStore.save(ctx, Edition(EDITION_NOTE, STORIES)) }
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
                    Text("Daily Business News", fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Ink, textAlign = TextAlign.Center)
                    Rule(thick = false)
                    Text("Good morning. Today's top stories, the US markets and the dollar are ready.", fontFamily = PaperFont, fontSize = 14.sp, color = Ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text("TAP TO READ TODAY'S EDITION", fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Paper,
                        modifier = Modifier.background(Ink).padding(horizontal = 14.dp, vertical = 8.dp))
                    TextButton({ popup = false }) { Text("Not now", color = Ink.copy(alpha = 0.7f), fontFamily = PaperFont) }
                }
            }
        }
    }
    if (paperOpen) NewsPaper(vm, onClose = { setPaperOpen(false) }, onOpenLink = { setPaperOpen(false); onOpenLink(it) })
}

/** A heading with its (i) button right beside it. */
@Composable
private fun InfoHeading(title: String, body: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleSmall) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = style)
        InfoIcon(title, body)
    }
}

/** A story drawn exactly as the paper draws it, so a change of font, size or background shows at once. */
@Composable
private fun ReadingPreview() {
    val density = LocalDensity.current
    val scale = SIZES.firstOrNull { it.first == DailyNewsSettings.size }?.second ?: 1f
    // Made-up text on purpose: this is only a sample of the look, not a news story.
    val story = Story("", "EXAMPLE", "This is an example headline", "This sample text shows how a story summary will look with the font, text size and background you pick.", "Example Source", "")
    Text("Preview", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale)) {
        Column(Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(14.dp)) {
            Text(story.section, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp, color = Down)
            Text(story.headline, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, color = Ink)
            Spacer(Modifier.height(3.dp))
            Text(story.summary, fontFamily = PaperFont, fontSize = 14.sp, lineHeight = 19.sp, color = Ink)
            Text("Read at ${story.source} ›", fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Down,
                modifier = Modifier.padding(top = 2.dp))
        }
    }
}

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
    Text(title, Modifier.fillMaxWidth().background(Ink).padding(vertical = 4.dp), fontFamily = PaperFont, fontWeight = FontWeight.Bold,
        fontSize = 13.sp, letterSpacing = 3.sp, color = Paper, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun NewsPaper(vm: BrowserViewModel, onClose: () -> Unit, onOpenLink: (String) -> Unit) {
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    // Nothing is learnt in a private tab or while history is off.
    val mayLearn = !state.settings.features.disableHistory && state.activeTab?.isPrivate != true
    // The order is fixed while the paper is open, so stories never jump under the person's finger.
    val order = remember { DailyRanking.effectiveOrder(DailyNewsSettings.order, DailyNewsSettings.opens, DailyNewsSettings.learn) }
    val editions = remember { EditionStore.all(ctx, Edition(EDITION_NOTE, STORIES)) }
    var chosenDay by remember { mutableStateOf(editions.first().day) }
    val edition = editions.firstOrNull { it.day == chosenDay } ?: editions.first()
    val only = DailyNewsSettings.only
    val stories = remember(edition, only) {
        val groups = edition.stories.filter { only == "All" || DailyRanking.topicOf(it.group, it.section) == only }.groupBy { it.group }.toList()
        if (order == DailyRanking.defaultOrder) groups else {
            fun rank(s: Story) = order.indexOf(DailyRanking.topicOf(s.group, s.section))
            groups.map { (g, l) -> g to l.sortedBy(::rank) }.sortedBy { (_, l) -> rank(l.first()) }
        }
    }
    val scale = SIZES.firstOrNull { it.first == DailyNewsSettings.size }?.second ?: 1f
    var markets by remember { mutableStateOf<Markets?>(null) }
    val custom = DailyNewsSettings.currencies.toList()
    LaunchedEffect(custom) { markets = null; markets = loadMarkets(custom) }
    val shownDate = if (edition.day == editions.first().day) LocalDate.now() else edition.day
    val dateLine = shownDate.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH))

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val density = LocalDensity.current
        Surface(Modifier.fillMaxSize(), color = Paper) {
          CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp).widthIn(max = 720.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Vol. I · Test Edition", Modifier.weight(1f), fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontSize = 11.sp, color = Ink)
                    Button({ onClose(); vm.manage = ManageSection.DailyHydrogen }, colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                        modifier = Modifier.height(30.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)) {
                        Text("Customise", fontFamily = PaperFont, fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                    IconButton(onClose) { Icon(Icons.Default.Close, "Close", tint = Ink) }
                }
                Text("The Hydrogen Daily", Modifier.fillMaxWidth(), fontFamily = PaperFont, fontWeight = FontWeight.Black, fontSize = (27 / scale).sp, color = Ink,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
                Text("DAILY BUSINESS NEWS", Modifier.fillMaxWidth(), fontFamily = PaperFont, fontSize = 12.sp, letterSpacing = 4.sp, color = Ink, textAlign = TextAlign.Center)
                Rule(thick = true)
                Text(dateLine, Modifier.fillMaxWidth(), fontFamily = PaperFont, fontSize = 12.sp, color = Ink, textAlign = TextAlign.Center)
                Rule(thick = false)
                val labels = editions.mapIndexed { i, e -> if (i == 0) "Latest" else e.day.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)) }
                PickerLabel("EDITION")
                ChipRow(labels, labels[editions.indexOf(edition)]) { chosenDay = editions[labels.indexOf(it)].day }
                PickerLabel("FILTERS")
                ChipRow(ONLY_CHOICES, only) { DailyNewsSettings.choose(ctx, "only_topic", it) }
                if (stories.isEmpty()) Text("No $only stories in this edition. Pick another date or topic above.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink,
                    modifier = Modifier.padding(vertical = 16.dp))

                stories.forEach { (group, list) ->
                    SectionBar(group)
                    list.forEachIndexed { i, st ->
                        val topic = DailyRanking.topicOf(st.group, st.section)
                        Column(Modifier.fillMaxWidth().springClickable { if (mayLearn) DailyNewsSettings.noteOpened(ctx, topic); onOpenLink(st.url) }) {
                            Text(st.section, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp, color = Down)
                            Text(st.headline, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = if (group == "TOP STORIES" && i == 0) 24.sp else 18.sp,
                                lineHeight = if (group == "TOP STORIES" && i == 0) 28.sp else 22.sp, color = Ink)
                            Spacer(Modifier.height(3.dp))
                            Text(st.summary, fontFamily = PaperFont, fontSize = 14.sp, lineHeight = 19.sp, color = Ink)
                            Text("Read at ${st.source} ›", fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Down,
                                modifier = Modifier.padding(top = 2.dp))
                        }
                        val saved = state.bookmarks.any { it.profileId == state.activeSpace.profileId && it.url == st.url }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (saved) "★ Saved" else "☆ Save", fontFamily = PaperFont, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink,
                                modifier = Modifier.springClickable {
                                    if (!saved && mayLearn) DailyNewsSettings.noteOpened(ctx, topic)
                                    vm.toggleStoryBookmark(st.url, st.headline)
                                }.padding(horizontal = 10.dp, vertical = 8.dp))
                            Text("↗ Share", fontFamily = PaperFont, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink,
                                modifier = Modifier.springClickable {
                                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${st.headline}\n${st.url}"), "Share"))
                                }.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                        if (i < list.lastIndex) { Rule(thick = false) }
                    }
                }

                val m = markets
                SectionBar("US STOCK EXCHANGE")
                var whySlow by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("FAANG & OTHERS", fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp, color = Ink)
                    Text("ⓘ", fontSize = 18.sp, color = Ink, modifier = Modifier.semantics { contentDescription = "Why share prices can be slow" }.clickable { whySlow = true }.padding(horizontal = 12.dp, vertical = 8.dp))
                }
                if (whySlow) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { whySlow = false },
                    title = { Text("Why can prices be slow?") },
                    text = { Text(if (BuildConfig.TWELVE_DATA_API_KEY.isBlank()) "Share prices come from Yahoo Finance's free public feed. It is unofficial, so it can sometimes be slow or unavailable. If that happens, wait a minute and open the paper again." else "Share prices come from a company called Twelve Data. Hydrogen is on one of its smaller plans, which only allows a few requests each minute. So a short wait is normal. If you see \"Too many requests\", wait a minute and open the paper again.") },
                    confirmButton = { TextButton({ whySlow = false }) { Text("OK") } },
                )
                Spacer(Modifier.height(6.dp))
                when {
                    m == null -> Text("Loading, wait a few seconds…", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                    m.quotes.isEmpty() -> Text(m.quoteError ?: "Market data unavailable.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        m.quotes.forEach { q ->
                            val col = if (q.change >= 0) Up else Down
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { companyUrl(q.symbol, DailyNewsSettings.companyTarget)?.let(onOpenLink) }) {
                                    Text(q.symbol, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink, textDecoration = TextDecoration.Underline)
                                    Text(q.name, fontFamily = PaperFont, fontSize = 11.sp, color = Ink.copy(alpha = 0.7f))
                                }
                                Text("$" + String.format(Locale.US, "%,.2f", q.price), fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = Ink, modifier = Modifier.padding(end = 12.dp))
                                Text((if (q.change >= 0) "▲ " else "▼ ") + String.format(Locale.US, "%+.2f%%", q.pct), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = col)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
                        }
                        Text(if (BuildConfig.TWELVE_DATA_API_KEY.isBlank()) "Latest quotes from Yahoo Finance; may be delayed." else "Latest quotes from Twelve Data; may be delayed.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontSize = 10.sp, color = Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
                    }
                }

                SectionBar("EXCHANGE RATE")
                Text("1 USD buys you…", Modifier.fillMaxWidth(), fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                when {
                    m == null -> Text("Loading, wait a few seconds…", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                    m.rates.isEmpty() -> Text(m.rateError ?: "Exchange rates unavailable.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        (RATE_ROWS + custom.filter { c -> RATE_ROWS.none { it.first == c } }.map { it to currencyLabel(it) }).forEach { (code, label) ->
                            val r = m.rates[code] ?: return@forEach
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, Modifier.weight(1f), fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ink)
                                Text(String.format(Locale.US, if (r >= 1000) "%,.0f" else if (r >= 100) "%,.2f" else "%,.4f", r), fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = Ink)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
                        }
                        Text("Rates By Exchange Rate API. Iranian figures follow that provider; the open-market rate in Iran can differ.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontSize = 10.sp, color = Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp).clickable { onOpenLink("https://www.exchangerate-api.com") })
                    }
                }

                SectionBar("ISLAMIC PRAYER TIMINGS")
                var school by remember { mutableStateOf("Hanafi") }
                var city by remember { mutableStateOf("Lahore") }
                when {
                    m == null -> Text("Loading, wait a few seconds…", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                    m.prayers.isEmpty() -> Text(m.prayerError ?: "Prayer times unavailable.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                    else -> {
                        ChipRow(PRAYER_SCHOOLS.filter { it in m.prayers }, school) { school = it }
                        Spacer(Modifier.height(6.dp))
                        ChipRow(PRAYER_CITIES, city) { city = it }
                        Spacer(Modifier.height(8.dp))
                        val times = m.prayers[school]?.get(city) ?: m.prayers[school]?.values?.firstOrNull()
                        if (times == null) Text("No timings for this selection.", fontFamily = PaperFont, fontStyle = FontStyle.Italic, color = Ink)
                        else PRAYER_NAMES.chunked(3).forEachIndexed { row, names ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                names.forEachIndexed { col, n ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(n.uppercase(), fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp, color = Down)
                                        Text(times[row * 3 + col], fontFamily = PaperFont, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                                    }
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
                        }
                        Text("Prayer Timings from Dawn Newspaper Pakistan", fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Down,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).springClickable { onOpenLink(DAWN_PRAYERS) })
                    }
                }

                Rule(thick = true)
                Text(edition.note, Modifier.fillMaxWidth(), fontFamily = PaperFont, fontStyle = FontStyle.Italic, fontSize = 10.sp, color = Ink.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
            }
          }
        }
    }
}


@Composable
private fun PickerLabel(text: String) {
    Text(text, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 2.sp, color = Down, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
}

@Composable
private fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            val on = o == selected
            Text(o, fontFamily = PaperFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (on) Paper else Ink,
                modifier = Modifier.border(1.dp, Ink).background(if (on) Ink else Color.Transparent).springClickable { onSelect(o) }.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}
