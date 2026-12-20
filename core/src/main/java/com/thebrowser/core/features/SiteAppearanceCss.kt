package com.thebrowser.core.features

/** Builds the CSS Hydrogen injects into *websites*. Per-site settings override the global ones field by field. */
object SiteAppearanceCss {
    private val colour = Regex("#[0-9a-fA-F]{6}")
    private val family = Regex("[A-Za-z0-9 ,\\-_'\"]{1,80}")

    fun resolve(global: SiteAppearance, perSite: SiteAppearance?): SiteAppearance {
        if (perSite == null) return global
        val d = SiteAppearance()
        return SiteAppearance(
            fontFamily = perSite.fontFamily.ifEmpty { global.fontFamily },
            fontScalePercent = if (perSite.fontScalePercent != d.fontScalePercent) perSite.fontScalePercent else global.fontScalePercent,
            minFontPx = if (perSite.minFontPx != 0) perSite.minFontPx else global.minFontPx,
            backgroundColor = perSite.backgroundColor.ifEmpty { global.backgroundColor },
            textColor = perSite.textColor.ifEmpty { global.textColor },
            darkPage = perSite.darkPage || global.darkPage,
        )
    }

    fun forHost(f: FeatureSettings, host: String): SiteAppearance {
        val h = host.lowercase().removePrefix("www.")
        return resolve(f.globalAppearance, f.siteAppearance[h])
    }

    /** Empty string means "inject nothing": the page is untouched. Values are validated, so settings can never inject arbitrary CSS. */
    fun css(a: SiteAppearance): String {
        if (a.isDefault) return ""
        val sb = StringBuilder()
        val fam = a.fontFamily.takeIf { it.isNotBlank() && family.matches(it) }
        val scale = a.fontScalePercent.coerceIn(50, 300)
        val bg = a.backgroundColor.takeIf { colour.matches(it) }
        val fg = a.textColor.takeIf { colour.matches(it) }
        if (fam != null) sb.append("html body, html body *:not(i):not([class*=icon]):not([class*=fa-]):not(code):not(pre){font-family:$fam,sans-serif !important}")
        if (scale != 100) sb.append("html{-webkit-text-size-adjust:$scale% !important;text-size-adjust:$scale% !important}")
        if (a.minFontPx in 8..32) sb.append("html body *{min-font-size:${a.minFontPx}px}") // honoured by engines that support it; the engine's own minimum-font setting is set from minFontPx too
        if (bg != null) sb.append("html,body{background-color:$bg !important}")
        if (fg != null) sb.append("html body, html body p, html body li, html body span, html body h1, html body h2, html body h3, html body h4{color:$fg !important}")
        if (a.darkPage && bg == null && fg == null) {
            // Invert the page, then invert media back so photos and video keep their real colours.
            sb.append("html{filter:invert(1) hue-rotate(180deg) !important;background:#fff}")
            sb.append("img,picture,video,canvas,svg image,iframe,[style*=background-image]{filter:invert(1) hue-rotate(180deg) !important}")
        } else if (a.darkPage) {
            if (bg == null) sb.append("html,body{background-color:#121212 !important}")
            if (fg == null) sb.append("html body, html body p, html body li, html body span{color:#e6e6e6 !important}")
        }
        return sb.toString()
    }

    /** JavaScript that installs (or replaces) the style element. Reset = [removeJs]. */
    fun installJs(css: String): String {
        if (css.isEmpty()) return removeJs()
        val quoted = css.replace("\\", "\\\\").replace("'", "\\'")
        return "(function(){var id='hydrogen-site-appearance';var s=document.getElementById(id);if(!s){s=document.createElement('style');s.id=id;(document.head||document.documentElement).appendChild(s);}s.textContent='$quoted';})();"
    }
    fun removeJs(): String = "(function(){var s=document.getElementById('hydrogen-site-appearance');if(s)s.remove();})();"

    /** Engine-level minimum font size, in px (0 = engine default). */
    fun engineMinFont(a: SiteAppearance) = if (a.minFontPx in 8..32) a.minFontPx else 0

    fun reset(f: FeatureSettings, host: String?): FeatureSettings =
        if (host == null) f.copy(globalAppearance = SiteAppearance(), siteAppearance = emptyMap()) else f.copy(siteAppearance = f.siteAppearance - host.lowercase().removePrefix("www."))

    fun setForSite(f: FeatureSettings, host: String, a: SiteAppearance): FeatureSettings {
        val h = host.lowercase().removePrefix("www.")
        return f.copy(siteAppearance = if (a.isDefault) f.siteAppearance - h else f.siteAppearance + (h to a))
    }
}
