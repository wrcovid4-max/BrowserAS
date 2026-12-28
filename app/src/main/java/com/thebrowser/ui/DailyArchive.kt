package com.thebrowser.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.Month

internal data class Story(val group: String, val section: String, val headline: String, val summary: String, val source: String, val url: String)

/** One day's paper. The date is read from its note ("Edition of 28 December 2026. …"). */
internal data class Edition(val note: String, val stories: List<Story>) {
    val day: LocalDate = Regex("(\\d{1,2}) (\\p{Alpha}+) (\\d{4})").find(note)?.destructured
        ?.let { (d, m, y) -> runCatching { LocalDate.of(y.toInt(), Month.valueOf(m.uppercase()), d.toInt()) }.getOrNull() } ?: LocalDate.MIN
}

/** Past editions: the ones shipped below plus every edition this phone has had installed. */
internal object EditionStore {
    private const val KEEP = 10
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("daily_editions", Context.MODE_PRIVATE)

    private fun saved(ctx: Context): List<Edition> = runCatching {
        val root = JSONArray(prefs(ctx).getString("list", "[]"))
        List(root.length()) { i ->
            val o = root.getJSONObject(i)
            val rows = o.getJSONArray("stories")
            Edition(o.getString("note"), List(rows.length()) { j ->
                val r = rows.getJSONArray(j)
                Story(r.getString(0), r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5))
            })
        }
    }.getOrDefault(emptyList())

    /** Newest first, one per date. The current edition wins over an older copy of the same day. */
    fun all(ctx: Context, current: Edition): List<Edition> =
        (listOf(current) + saved(ctx) + PAST_EDITIONS).distinctBy { it.day }.sortedByDescending { it.day }.take(KEEP)

    fun save(ctx: Context, current: Edition) {
        val json = JSONArray()
        all(ctx, current).forEach { e ->
            val rows = JSONArray()
            e.stories.forEach { s -> rows.put(JSONArray(listOf(s.group, s.section, s.headline, s.summary, s.source, s.url))) }
            json.put(JSONObject().put("note", e.note).put("stories", rows))
        }
        prefs(ctx).edit().putString("list", json.toString()).apply()
    }
}

private val PAST_EDITIONS = listOf(
    Edition("Edition of 27 December 2026. Some science and nature items are from earlier in the week.", listOf(
        Story("TOP STORIES", "UKRAINE", "Russian strikes on Kyiv kill at least six",
            "About 27 people were reported wounded in overnight missile and drone attacks.", "Sydney Times", "https://www.sydneytimes.net.au/city-of-sydney-news/major-australian-national-and-global-headlines-as-of-sunday-december-27-2026/"),
        Story("TOP STORIES", "LEBANON", "Hezbollah says Israel killed its military commander",
            "The strike took place south of Beirut, according to a Reuters report.", "Reuters via Yahoo", "https://www.yahoo.com/news/world/articles/latest-news-bulletin-december-27th-060032565.html"),
        Story("TOP STORIES", "SERBIA", "Serbia votes for a new president",
            "A student movement is expected to do well as deadly factory blasts are investigated.", "AP via Yahoo", "https://www.yahoo.com/news/world/articles/latest-news-bulletin-december-27th-060032565.html"),
        Story("TOP STORIES", "FINLAND", "Finland reports another suspected Russian plane violation",
            "The suspected violation was reported on Sunday morning’s bulletin.", "Euronews", "https://www.euronews.com/video/2026/12/27/latest-news-bulletin-december-27th-2026-morning"),
        Story("TOP STORIES", "SYRIA", "Damascus taxi explosion kills three",
            "Seven others were reported injured.", "Euronews", "https://www.euronews.com/video/2026/12/27/latest-news-bulletin-december-27th-2026-morning"),
        Story("TOP STORIES", "AMERICAS", "US military aircraft movements near Cuba draw speculation",
            "Dozens of aircraft were reportedly moved. No operation is confirmed.", "KioskNews", "https://kiosknews.app/briefing/2026-12-27"),
        Story("TECHNOLOGY", "CHIPS", "SK hynix starts mass production of HBM4E memory",
            "The company says the chips are over 20% more power-efficient than HBM4.", "explainx.ai", "https://explainx.ai/news"),
        Story("TECHNOLOGY", "SECURITY", "Hackers claim to have stolen eToro data",
            "The group is demanding \$450,000. The theft is its claim.", "Neowin", "https://www.neowin.net/news/cybercriminals-claim-to-have-stolen-data-from-trading-platform-etoro-demand-450000/"),
        Story("TECHNOLOGY", "CRYPTO", "Turkish exchange Paribu reports \$13.58M theft",
            "Paribu says an AI-assisted attack emptied funds from a hot wallet in 12 minutes.", "AI Weekly", "https://aiweekly.co/ai-news-today"),
        Story("TECHNOLOGY", "AI", "Cambodia approves a national AI strategy",
            "The plan covers 2026 to 2030.", "AI Weekly", "https://aiweekly.co/ai-news-today"),
        Story("SCIENCE", "ARCHAEOLOGY", "New royal sarcophagi found at Saqqara",
            "Scientists made the discovery at one of Egypt’s most important burial grounds.", "Euronews", "https://www.euronews.com/video/2026/12/27/latest-news-bulletin-december-27th-2026-morning"),
        Story("SCIENCE", "OCEANS", "About 16,000 whales found feeding off East Greenland",
            "Warmer seas and less ice appear to be drawing them north after a small fish called capelin.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261215225731.htm"),
        Story("SCIENCE", "SPACE", "Hubble images a galaxy whose centre spins sideways",
            "The core of NGC 4698 rotates at right angles to its disk, perhaps after an old merger.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261213035439.htm"),
        Story("NATURE", "WILDLIFE", "Manatees reappear across the Caribbean",
            "Sightings are turning up on islands that saw few or none for generations.", "Mongabay", "https://news.mongabay.com/2026/12/as-manatees-reappear-across-the-caribbean-conservationists-push-for-regional-cooperation/"),
        Story("NATURE", "PLANTS", "New magenta orchid found in Tanzania",
            "It grows beside waterfalls in the Udzungwa Mountains. About 1,000 plants are known.", "Mongabay", "https://news.mongabay.com/2026/12/magenta-orchid-discovery-highlights-rich-biodiversity-in-tanzanian-mountains/"),
        Story("NATURE", "ARCTIC", "Inuit hunters help uncover a caribou disease",
            "Their reports led scientists to parasitic worms likely helped by a warming Arctic.", "Mongabay", "https://news.mongabay.com/2026/12/indigenous-hunters-in-canada-help-scientists-detect-caribou-disease-likely-worsened-by-climate-change/"),
    )),
    Edition("Edition of 26 December 2026. Some science and nature items are from earlier in the week.", listOf(
        Story("TOP STORIES", "UKRAINE", "Christmas truce marred by accusations from both sides",
            "Moscow and Kyiv each say the other broke the 48-hour ceasefire, though no major long-range strikes were reported.", "ABC News", "https://www.abc.net.au/news/2026-12-26/moscow-and-kyiv-trade-accusations-of-christmas-truce-violations/107537200"),
        Story("TOP STORIES", "DEFENCE", "Trump says Ukraine will get more Patriot missiles",
            "The shipment would come through NATO allies, with NATO paying.", "Taipei Times", "https://www.taipeitimes.com/News/world/archives/2026/12/26/2003870136"),
        Story("TOP STORIES", "FINLAND", "Finland shoots down a likely Russian cruise missile",
            "President Stubb said there was no reason to think Finland was deliberately attacked. An inquiry is under way.", "ABC News", "https://www.abc.net.au/news/2026-12-26/moscow-and-kyiv-trade-accusations-of-christmas-truce-violations/107537200"),
        Story("TOP STORIES", "IRAN", "Iran labels the Royal Australian Navy a terrorist group",
            "Tehran called it a reply to Australia listing the Revolutionary Guard Corps.", "Xinhua", "https://english.news.cn/20261226/0762c2cb8f7245f7827d08ff28ab12ea/c.html"),
        Story("TOP STORIES", "YEMEN", "Saudi strikes reported on Yemen’s Ras Issa oil port",
            "Houthi-run media said one person was killed and 10 wounded on Friday.", "Xinhua", "https://english.news.cn/20261226/0762c2cb8f7245f7827d08ff28ab12ea/c.html"),
        Story("TOP STORIES", "UNITED STATES", "Christmas storms disrupt about 10,000 flights",
            "Flights were cancelled or delayed, and heavy rain brought floods and landslides on the West Coast.", "SBS News", "https://news.sbs.co.kr/english/article.do?news_id=N1008910145"),
        Story("TECHNOLOGY", "JAPAN", "National ID portal hacked",
            "Data on about 300,000 people, including some bank account numbers, may have leaked.", "Taipei Times", "https://www.taipeitimes.com/News/world/archives/2026/12/26/2003870136"),
        Story("TECHNOLOGY", "SOUTH KOREA", "Suspected AI-assisted hack hits customs system",
            "Details of about 860,000 travellers may be exposed. No suspect has been named.", "Taipei Times", "https://www.taipeitimes.com/News/world/archives/2026/12/26/2003870136"),
        Story("TECHNOLOGY", "AI", "Nvidia says it will build frontier AI models",
            "Chief executive Jensen Huang set out the plan on a podcast.", "VectorWire", "https://vectorwire.ai/article/jensen-huang-says-nvidia-will-now-be-a-frontier-ai-model-company-9abdda"),
        Story("TECHNOLOGY", "SECURITY", "Palo Alto Networks to buy Terra Security",
            "The Israeli startup uses AI agents and people to test defences with simulated attacks.", "TechCrunch", "https://techcrunch.com/2026/12/23/palo-alto-networks-to-acquire-terra-security-to-tackle-ai-security-threats/"),
        Story("SCIENCE", "OCEANS", "About 16,000 whales found feeding off East Greenland",
            "Warmer seas and less ice appear to be drawing them north after a small fish called capelin.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261215225731.htm"),
        Story("SCIENCE", "SPACE", "Hubble images a galaxy whose centre spins sideways",
            "The core of NGC 4698 rotates at right angles to its disk, perhaps after an old merger.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261213035439.htm"),
        Story("SCIENCE", "ANIMALS", "Some baboons choose the harder puzzle",
            "In a small captive study, two of 22 preferred tougher tasks over easy rewards.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261222065115.htm"),
        Story("NATURE", "WILDLIFE", "Manatees reappear across the Caribbean",
            "Sightings are turning up on islands that saw few or none for generations.", "Mongabay", "https://news.mongabay.com/2026/12/as-manatees-reappear-across-the-caribbean-conservationists-push-for-regional-cooperation/"),
        Story("NATURE", "PLANTS", "New magenta orchid found in Tanzania",
            "It grows beside waterfalls in the Udzungwa Mountains. About 1,000 plants are known.", "Mongabay", "https://news.mongabay.com/2026/12/magenta-orchid-discovery-highlights-rich-biodiversity-in-tanzanian-mountains/"),
        Story("NATURE", "ARCTIC", "Inuit hunters help uncover a caribou disease",
            "Their reports led scientists to parasitic worms likely helped by a warming Arctic.", "Mongabay", "https://news.mongabay.com/2026/12/indigenous-hunters-in-canada-help-scientists-detect-caribou-disease-likely-worsened-by-climate-change/"),
    )),
    Edition("Edition of 24 December 2026. All sections updated; some science and nature items are from earlier in December.", listOf(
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
    )),
    Edition("Edition of 23 December 2026. Top stories are new; the other sections are older.", listOf(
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
        Story("TECHNOLOGY", "SOCIAL MEDIA", "Instagram, Facebook, WhatsApp and Meta's AI agent Muse hit by outage",
            "Thousands of US users reported problems; Meta said it was working to restore service as quickly as possible.", "Reuters", "https://www.reuters.com/technology/"),
        Story("TECHNOLOGY", "AI", "South Korea unveils free, government-backed AI service",
            "The service becomes available to the public from Tuesday.", "Reuters", "https://www.reuters.com/technology/"),
        Story("SCIENCE", "PHYSICS", "Physicists find strongest evidence yet for an exceptionally rare Higgs boson decay",
            "The result could help explain how fundamental particles acquire mass.", "ScienceDaily", "https://www.sciencedaily.com/news/matter_energy/physics/"),
        Story("SCIENCE", "SPACE", "NASA's Roman Space Telescope captures a billion-pixel panorama of the Carina Nebula",
            "The image reveals more than 2 million stars.", "ScienceDaily", "https://www.sciencedaily.com/news/top/science/"),
        Story("NATURE", "WILDLIFE", "Rescuers capture elusive tiger after eight-day search in southern India",
            "Wildlife officials had darted the escaped animal earlier but it evaded capture.", "Euronews", "https://www.euronews.com/video/2026/12/14/latest-news-bulletin-december-14th-2026-morning"),
        Story("NATURE", "CONSERVATION", "Benin outperforms nearly all industrialized nations on new Nature Index",
            "The West African country ranks far higher than its income level would suggest.", "Mongabay", "https://news.mongabay.com/2026/12/benin-outperforms-nearly-all-industrialized-nations-on-new-nature-index/"),
    )),
)
