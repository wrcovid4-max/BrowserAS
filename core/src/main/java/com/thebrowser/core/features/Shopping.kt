package com.thebrowser.core.features

import kotlinx.serialization.Serializable
import org.json.JSONArray
import org.json.JSONObject

@Serializable
data class Order(val id: String, val title: String, val site: String, val url: String, val number: String = "", val at: Long = 0)

@Serializable
data class Watch(
    val id: String, val title: String, val url: String,
    val price: Double? = null, val currency: String = "", val inStock: Boolean? = null,
    val checked: Long = 0, val note: String = "",
)

@Serializable
data class ShoppingData(
    val trackOrders: Boolean = true,
    val orders: List<Order> = emptyList(),
    val watches: List<Watch> = emptyList(),
    val asked: List<String> = emptyList(),   // confirmation pages already asked about
)

data class Offer(val price: Double?, val currency: String, val inStock: Boolean?) {
    val isEmpty get() = price == null && inStock == null
}

object Shopping {
    private val phrases = listOf("thank you for your order", "thanks for your order", "your order has been placed", "order has been placed",
        "order placed", "order confirmed", "your order is confirmed", "order confirmation", "we've received your order", "we have received your order",
        "order successful", "order was successful")
    private val urlHints = Regex("(?i)(order|checkout|thank|confirm|success|receipt)")
    private val number = Regex("(?i)order\\s*(?:number|no\\.?|id|#)?\\s*(?:is)?\\s*[:#]\\s*#?\\s*([A-Z0-9][A-Z0-9\\-]{4,39})")

    /** Cheap first check, made before reading anything from the page. */
    fun mightBeOrderPage(url: String) = url.startsWith("http") && urlHints.containsMatchIn(url)

    fun isOrderConfirmation(url: String, title: String, text: String): Boolean {
        if (!mightBeOrderPage(url)) return false
        val head = (title + "\n" + text.take(3000)).lowercase()
        return phrases.any { it in head }
    }

    fun orderNumber(text: String): String = number.findAll(text).map { it.groupValues[1] }.firstOrNull { n -> n.any { it.isDigit() } }.orEmpty()

    /** Reads price and availability from the structured data shops put in their pages (JSON-LD and product meta tags). */
    fun offerFromHtml(html: String): Offer {
        var price: Double? = null; var currency = ""; var stock: Boolean? = null
        fun walk(v: Any?, depth: Int) {
            if (depth > 8) return
            when (v) {
                is JSONArray -> for (i in 0 until v.length()) walk(v.opt(i), depth + 1)
                is JSONObject -> {
                    val type = v.opt("@type")?.toString().orEmpty()
                    if ("Offer" in type) {
                        if (price == null) price = number(v.opt("price") ?: v.opt("lowPrice"))
                        if (currency.isEmpty()) currency = v.optString("priceCurrency")
                        if (stock == null) stock = availability(v.optString("availability"))
                    }
                    v.keys().forEach { walk(v.opt(it), depth + 1) }
                }
            }
        }
        Regex("(?is)<script[^>]*application/ld\\+json[^>]*>(.*?)</script>").findAll(html).forEach { m ->
            val t = m.groupValues[1].trim()
            runCatching { walk(if (t.startsWith("[")) JSONArray(t) else JSONObject(t), 0) }
        }
        fun meta(name: String): String = Regex("(?is)<meta[^>]+>").findAll(html).map { it.value }
            .firstOrNull { Regex("(?i)(?:property|name|itemprop)\\s*=\\s*[\"']$name[\"']").containsMatchIn(it) }
            ?.let { Regex("(?i)content\\s*=\\s*[\"']([^\"']*)[\"']").find(it)?.groupValues?.get(1) }.orEmpty()
        if (price == null) price = number(meta("product:price:amount").ifEmpty { meta("og:price:amount") })
        if (currency.isEmpty()) currency = meta("product:price:currency").ifEmpty { meta("og:price:currency") }
        if (stock == null) stock = availability(meta("product:availability").ifEmpty { meta("og:availability") })
        return Offer(price, currency, stock)
    }

    /** The AI's answer when a page has no structured data: {"price": 12.5, "currency": "USD", "in_stock": true}. */
    fun offerFromAnswer(answer: String): Offer {
        val json = answer.substring(answer.indexOf('{').coerceAtLeast(0), answer.lastIndexOf('}') + 1)
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return Offer(null, "", null)
        return Offer(number(o.opt("price")), o.optString("currency").takeIf { it != "null" }.orEmpty(), o.opt("in_stock") as? Boolean)
    }

    /** What to tell the person, or null if nothing worth a notification changed. */
    fun alert(w: Watch, now: Offer): String? {
        val old = w.price; val new = now.price
        val dropped = old != null && new != null && new < old - 0.005 && (w.currency.isEmpty() || now.currency.isEmpty() || w.currency == now.currency)
        return when {
            w.inStock == false && now.inStock == true -> "Back in stock: ${w.title}" + (new?.let { " (${money(it, now.currency)})" } ?: "")
            dropped && now.inStock != false -> "Price dropped from ${money(old!!, w.currency)} to ${money(new!!, now.currency)}: ${w.title}"
            else -> null
        }
    }

    fun updated(w: Watch, o: Offer, time: Long) = if (o.isEmpty) w.copy(checked = time, note = "Couldn't read the price or stock last time.")
        else w.copy(price = o.price ?: w.price, currency = o.currency.ifEmpty { w.currency }, inStock = o.inStock ?: w.inStock, checked = time, note = "")

    fun money(v: Double, currency: String): String = (if (currency.isEmpty()) "" else "$currency ") + "%,.2f".format(java.util.Locale.US, v)

    private fun number(v: Any?): Double? = when (v) {
        is Number -> v.toDouble()
        is String -> v.replace(",", "").trim().toDoubleOrNull()
        else -> null
    }?.takeIf { it > 0 }

    private fun availability(s: String): Boolean? {
        val v = s.lowercase().replace(" ", "").replace("_", "")
        return when {
            v.isEmpty() -> null
            "outofstock" in v || "soldout" in v || "discontinued" in v || v == "oos" -> false
            "instock" in v || "limitedavailability" in v || "onlineonly" in v -> true
            else -> null
        }
    }
}
