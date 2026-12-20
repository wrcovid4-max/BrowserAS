package com.thebrowser.core.features

/** What the Mini Player knows about the media on the current page. Read from the page's own <video>/<audio>; nothing is recorded. */
data class MediaInfo(val playing: Boolean, val title: String, val speed: Float, val position: Double, val duration: Double) {
    val fraction: Float get() = if (duration <= 0) 0f else (position / duration).toFloat().coerceIn(0f, 1f)
}

object MiniPlayer {
    private const val PICK = "var m=[].slice.call(document.querySelectorAll('video,audio')).filter(function(x){return x.duration>0&&isFinite(x.duration)&&!x.ended})[0];"
    const val POLL_JS = "(function(){" + PICK + "if(!m)return '';return JSON.stringify({p:!m.paused,t:document.title,s:m.playbackRate,c:m.currentTime,d:m.duration});})()"
    const val TOGGLE_JS = "(function(){" + PICK + "if(m){if(m.paused)m.play();else m.pause();}})()"
    fun seekJs(deltaSeconds: Int) = "(function(){" + PICK + "if(m)m.currentTime=Math.max(0,Math.min(m.duration,m.currentTime+($deltaSeconds)));})()"

    /** [raw] is what evaluateJavascript returned: empty, or a JSON string possibly wrapped (and escaped) as a JS string. */
    fun parse(raw: String?): MediaInfo? {
        var s = raw?.trim().orEmpty()
        if (s.isEmpty() || s == "null" || s == "\"\"") return null
        if (s.startsWith("\"")) s = s.removeSurrounding("\"").replace("\\\"", "\"").replace("\\\\", "\\")
        if (!s.startsWith("{")) return null
        fun num(key: String): Double? = Regex("\"$key\":(-?[0-9.eE+-]+)").find(s)?.groupValues?.get(1)?.toDoubleOrNull()
        val playing = Regex("\"p\":(true|false)").find(s)?.groupValues?.get(1) == "true"
        val title = Regex("\"t\":\"((?:[^\"\\\\]|\\\\.)*)\"").find(s)?.groupValues?.get(1)?.replace("\\\"", "\"") ?: ""
        val d = num("d") ?: return null
        return MediaInfo(playing, title, (num("s") ?: 1.0).toFloat(), num("c") ?: 0.0, d)
    }
}
