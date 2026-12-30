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
    Edition("Edition of 29 December 2026. Some science and nature items are from the past few days.", listOf(
        Story("TOP STORIES", "CUBA", "Cuba vows no concessions after US strikes",
            "China has condemned the strikes and Britain says it cannot support them. Havana has cut ties with Washington.", "Al Jazeera", "https://www.aljazeera.com/news/liveblog/2026/12/29/us-strikes-cuba-live-havana-slams-imperial-aggression-vows-to-prevail"),
        Story("TOP STORIES", "EUROPE", "Putin blames missile entry into Finland on a fault",
            "Russia’s president called it a technical malfunction, a rare admission.", "NPR", "https://www.npr.org/sections/news/"),
        Story("TOP STORIES", "BANGLADESH", "Sheikh Hasina says she was denied entry to Bangladesh",
            "The ousted prime minister, sentenced to death in absentia, vows to keep trying to return.", "Dawn", "https://www.dawn.com/news/2054337/ousted-prime-minister-sheikh-hasina-says-denied-entry-into-bangladesh"),
        Story("TOP STORIES", "UKRAINE", "Russia rules out a permanent ceasefire",
            "Foreign Minister Lavrov says Kyiv would use one to regroup. Short holiday truces are still planned.", "SRN News", "https://srnnews.com/russia-wont-agree-to-a-permanent-ceasefire-lavrov-tells-tass/"),
        Story("TOP STORIES", "GULF", "IRGC says three tankers hit mines in Hormuz",
            "The IRGC Navy says they took unauthorised routes and caught fire. The claim has not been independently confirmed.", "Mehr News", "https://en.mehrnews.com/news/250441/3-violating-oil-tankers-explode-in-north-Khasab-west-Hormuz"),
        Story("TOP STORIES", "PAKISTAN", "Five killed as a coach falls into a ravine in Chitral",
            "Officials say the road was slippery after snowfall. Twelve people were badly hurt.", "Dawn", "https://www.dawn.com/news/2054355/5-killed-as-coach-plunges-into-ravine-in-chitral-amid-snowfall"),
        Story("TOP STORIES", "ECONOMY", "Rs129bn approved to clear power sector debt",
            "The government aims to stop circular debt from growing by the end of June 2027.", "Dawn", "https://www.dawn.com/news/2054370/ecc-approves-rs129bn-grant-to-clear-power-sector-circular-debt-rs15bn-to-promote-digital-learning"),
        Story("TECHNOLOGY", "APPLE", "Pentagon delists a possible Apple memory supplier",
            "China’s CXMT is off a military blocklist. Apple has reportedly tested its memory chips.", "9to5Mac", "https://9to5mac.com/2026/12/28/department-of-defense-removes-potential-apple-memory-supplier-from-military-blocklist/"),
        Story("TECHNOLOGY", "SECURITY", "Citrix says a hacker stole customer data",
            "It urges cloud users of its device management service to change stored passwords and keys.", "The Hacker News", "https://thehackernews.com/2026/12/citrix-says-hacker-stole-customer-data.html"),
        Story("TECHNOLOGY", "SECURITY", "Singapore Pools breach hits about 494,000 people",
            "Names, ID numbers and addresses were accessed. There is no sign betting accounts were hit.", "The Edge Singapore", "https://www.theedgesingapore.com/news/cybersecurity/singapore-gaming-operator-latest-be-hit-cyber-hack"),
        Story("TECHNOLOGY", "AI", "Do not give AI agents your bank logins, says UK watchdog",
            "The Financial Conduct Authority warns against sharing banking passwords with AI assistants.", "Al Jazeera", "https://www.aljazeera.com/news/2026/12/29/uk-watchdog-warns-consumers-against-sharing-bank-logins-with-ai-agents"),
        Story("TECHNOLOGY", "PHONES", "Samsung unveils a larger 200-megapixel camera sensor",
            "The sensor is expected to appear first in a Vivo phone next spring.", "9to5Google", "https://9to5google.com/2026/12/28/samsungs-latest-200mp-camera-sensor-is-40-larger-than-the-one-in-the-galaxy-s26-ultra"),
        Story("SCIENCE", "ANCIENT HUMANS", "Five new Denisovan fossils found in China",
            "They include the first confirmed Denisovan forearm bone.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261220235624.htm"),
        Story("SCIENCE", "SPACE", "Bent light offers a new test for dark matter",
            "Simulations of ultralight particles matched a quasar’s images well, but do not prove they exist.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261222065127.htm"),
        Story("SCIENCE", "BRAIN", "Short meditation may sharpen error spotting",
            "A study links 20 minutes of practice to stronger brain activity when noticing mistakes.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261221234333.htm"),
        Story("NATURE", "INSECTS", "UK flying insects decline for a sixth year",
            "A volunteer survey counts insects splattered on car number plates.", "Mongabay", "https://news.mongabay.com/2026/12/bug-splats-show-large-scale-insect-decline-in-the-uk/"),
        Story("NATURE", "BUSHFIRES", "Southern Australia faces catastrophic fire danger",
            "Total fire bans cover parts of Victoria and South Australia amid heat and strong winds.", "Al Jazeera", "https://www.aljazeera.com/news/2026/12/29/southern-australia-warned-of-catastrophic-bushfire-risk"),
        Story("NATURE", "POLLUTION", "Another mining waste spill hits Zambia",
            "Residents near Kitwe were told not to drink stream water or eat its fish.", "Mongabay", "https://news.mongabay.com/short-article/2026/12/latest-mining-waste-spill-in-zambia-raises-concerns-over-environmental-oversight/"),
        Story("SPORT", "CRICKET", "Rain saves Australia as Boxing Day Test is drawn",
            "New Zealand were 27 for one chasing 201 and keep a 1-0 series lead.", "ANI", "https://www.aninews.in/news/sports/cricket/rain-denies-new-zealand-victory-as-boxing-day-test-against-australia-ends-in-draw20261230123442/"),
        Story("SPORT", "CRICKET", "South Africa beat England by 191 runs",
            "The hosts won the second Test at Centurion inside four days.", "VAVEL", "https://www.vavel.com/en/cricket/2026/12/29/1285396-south-africa-vs-england-2nd-test-day-4-live-proteas-cricket-scorecard-wickets-and-centurion-upd.html"),
        Story("SPORT", "NFL", "Lions beat the Giants 17-10",
            "Jahmyr Gibbs scored two touchdowns, tightening the NFC East race.", "Yahoo Sports", "https://sports.yahoo.com/nfl/live/giants-lions-score-live-updates-highlights-stats-week-16-monday-night-football-235213555.html"),
        Story("SPORT", "NBA", "Suns edge the Warriors 110-107",
            "Devin Booker scored 32 for Phoenix.", "ESPN", "https://www.espn.com/nba/boxscore/_/gameId/401910209"),
        Story("SPORT", "NBA", "Timberwolves beat the Nuggets 113-101",
            "Jaden McDaniels scored 25 points for Minnesota.", "KORN", "https://kornradio.com/sports/tuesday-sports-december-29-2026/"),
    )),
    Edition("Edition of 28 December 2026. Some science and nature items are from the past few days.", listOf(
        Story("TOP STORIES", "CUBA", "Cuba cuts ties with the US after strikes on Havana port",
            "Washington says it destroyed a military site and shipyard. Cuba calls the attack unjustified and vows to respond.", "Al Jazeera", "https://www.aljazeera.com/news/2026/12/28/cuba-warns-it-will-respond-forcefully-to-any-further-us-attacks"),
        Story("TOP STORIES", "SERBIA", "Student-backed candidate wins Serbia’s presidency",
            "Preliminary results give Radomir Saičić nearly 85% of the vote, on a turnout of about a third.", "Euronews", "https://www.euronews.com/2026/12/28/student-movement-backed-radomir-saicic-wins-serbian-presidency-vows-to-be-president-for-al"),
        Story("TOP STORIES", "UKRAINE", "Russian missiles target Kyiv after Christmas truce ends",
            "The strikes followed the end of the holiday pause.", "Euronews", "https://www.euronews.com/video/2026/12/28/latest-news-bulletin-december-28th-2026-morning"),
        Story("TOP STORIES", "RUSSIA", "Lavrov rules out a permanent ceasefire",
            "Russia’s foreign minister says Kyiv would use it to regroup.", "Reuters via Yahoo", "https://www.yahoo.com/news/world/articles/latest-news-bulletin-december-28th-060033546.html"),
        Story("TOP STORIES", "BANGLADESH", "Sheikh Hasina turned back at the Bangladesh border",
            "The ousted leader, under a death sentence, says she still wants to return.", "The Tribune", "https://www.tribuneindia.com/news/world/sheikh-hasina-sent-back-from-bangladesh-immigration-check-post-dhaka-threatens-to-execute-death-warrant-if-she-attempts-crossover"),
        Story("TOP STORIES", "ENERGY", "Oil eases on hopes of US-Iran talks",
            "Those hopes were weighed against renewed tanker attacks.", "Reuters via Yahoo", "https://sg.news.yahoo.com/latest-news-bulletin-december-28th-060033081.html"),
        Story("TECHNOLOGY", "CHIPS", "Trump will let China AI chip bill become law unsigned",
            "The bill puts tight limits on exports of advanced AI chips.", "Yahoo News", "https://sg.news.yahoo.com/latest-news-bulletin-december-28th-060033081.html"),
        Story("TECHNOLOGY", "CHIPS", "Singapore charges firm in Nvidia chip diversion case",
            "Prosecutors filed financial crime charges against Megaspeed International.", "Yahoo News", "https://sg.news.yahoo.com/latest-news-bulletin-december-28th-060033081.html"),
        Story("TECHNOLOGY", "AI", "Four US states seek a pause on new AI models",
            "The states have sued AI developers.", "NEWS.am Tech", "https://tech.news.am/en/news/8431"),
        Story("TECHNOLOGY", "INDIA", "Indian firms unveil ten home-designed chips",
            "They cover uses including edge AI, radar and electric vehicle batteries.", "Dataquest", "https://www.dqindia.com/pages/httpswwwdqindiacomnewslettersdq-signalissue-02-12954146"),
        Story("SCIENCE", "SPACE", "Webb telescope confirms the most distant quasar yet",
            "It shone just 630 million years after the Big Bang.", "ScienceDaily", "https://www.sciencedaily.com/releases/2026/12/261214215237.htm"),
        Story("SCIENCE", "SPACE STATION", "Astronauts plan a second spacewalk for cooling pump",
            "The work continues the replacement of a failed pump.", "Phys.org", "https://phys.org/space-news/"),
        Story("SCIENCE", "BIOLOGY", "The womb may not be completely dark",
            "Computer simulations suggest some light can reach it.", "Phys.org", "https://phys.org/"),
        Story("NATURE", "WILDLIFE", "Dung beetles help chimpanzees regrow rainforest",
            "In Ivory Coast’s Taï National Park, seeds the beetles bury shallowly are far more likely to sprout.", "Mongabay", "https://news.mongabay.com/short-article/2026/12/giant-dung-beetles-help-chimpanzees-regenerate-rainforests/"),
        Story("NATURE", "ARCTIC", "Arctic sea ice hides a busy world of tiny animals",
            "They survive months of darkness and near-starvation.", "ScienceDaily", "https://www.sciencedaily.com/news/top/science/"),
        Story("NATURE", "CONSERVATION", "Columbia River wetlands keep a wildlife corridor alive",
            "Climate change is adding pressure as some wetlands dry out.", "Mongabay", "https://news.mongabay.com/2026/12/columbia-river-headwaters-offer-connected-lands-for-wildlife-even-as-climate-warms/"),
        Story("SPORT", "FOOTBALL", "Crystal Palace hold leaders Arsenal to a 1-1 draw",
            "Disasi’s late header cancels out Havertz’s goal and leaves Arsenal four points ahead of Manchester City.", "ESPN", "https://www.espn.com.au/football/report/_/gameId/401878735"),
        Story("SPORT", "CRICKET", "New Zealand push for a first-innings lead at the MCG",
            "Australia went into day three of the Boxing Day Test needing early wickets.", "ABC News", "https://www.abc.net.au/news/2026-12-28/australia-vs-new-zealand-boxing-day-test-live-updates-day-three/107534726"),
        Story("SPORT", "NFL", "Jaguars clinch the AFC South",
            "Trevor Lawrence threw two touchdowns on his return as Jacksonville beat Dallas 30-24.", "KORN News Radio", "https://kornradio.com/sports/monday-sports-december-28-2026/"),
        Story("SPORT", "NBA", "Warriors edge the Timberwolves by one point",
            "Golden State won 105-104, but Stephen Curry hurt his right knee and needs a scan.", "KORN News Radio", "https://kornradio.com/sports/monday-sports-december-28-2026/"),
    )),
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
