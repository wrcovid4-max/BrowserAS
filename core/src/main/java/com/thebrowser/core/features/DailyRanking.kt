package com.thebrowser.core.features

/** Orders Daily Hydrogen by topic: the person's own order, or what they open most. Counts stay on the device. */
object DailyRanking {
    val defaultOrder = listOf("Politics", "Cyber Crime", "Economy", "Technology", "Science", "Nature", "Sport")
    /** Opens needed before reading habits change the order, so one tap doesn't reshuffle the paper. */
    const val MIN_OPENS = 3

    private val economy = setOf("ECONOMY", "ENERGY", "MARKETS", "BUSINESS", "TRADE", "OIL", "FINANCE")
    private val sport = setOf("SPORT", "SPORTS", "CRICKET", "FOOTBALL", "TENNIS", "HOCKEY")

    fun topicOf(group: String, section: String): String {
        val g = group.uppercase()
        val s = section.uppercase()
        return when {
            g == "CYBER CRIME" -> "Cyber Crime"
            g.startsWith("TECH") -> "Technology"
            g == "SCIENCE" -> "Science"
            g == "NATURE" -> "Nature"
            g.startsWith("SPORT") || s in sport -> "Sport"
            s in economy -> "Economy"
            else -> "Politics"
        }
    }

    /** A saved order with unknown names dropped and missing topics added at the end. */
    fun clean(saved: List<String>): List<String> {
        val kept = saved.filter { it in defaultOrder }.distinct().toMutableList()
        if (kept.isNotEmpty() && "Cyber Crime" !in kept) kept.add(1, "Cyber Crime") // saved before the section existed
        return (kept + defaultOrder).distinct()
    }

    /** Most-opened topics first; ties keep the person's own order. */
    fun effectiveOrder(own: List<String>, opens: Map<String, Int>, learn: Boolean): List<String> =
        if (!learn || opens.values.sum() < MIN_OPENS) own else own.sortedByDescending { opens[it] ?: 0 }

    fun move(order: List<String>, topic: String, by: Int): List<String> {
        val from = order.indexOf(topic)
        if (from < 0) return order
        val to = (from + by).coerceIn(0, order.lastIndex)
        return order.toMutableList().apply { removeAt(from); add(to, topic) }
    }
}
