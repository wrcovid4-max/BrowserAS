package com.thebrowser.core.features

/** Resolves global blocking options against a site's overrides. Reuses the existing Shield engine; this only decides the effective flags. */
data class EffectiveBlocking(
    val trackers: Boolean, val ads: Boolean, val cookieBanners: Boolean, val popups: Boolean, val scripts: Boolean,
    val thirdPartyCookies: Boolean, val off: Boolean,
)

object SiteBlocking {
    fun effective(global: EffectiveBlocking, c: SiteControls?): EffectiveBlocking {
        if (c == null) return global
        if (c.protectionOff) return global.copy(trackers = false, ads = false, cookieBanners = false, scripts = false, off = true)
        return EffectiveBlocking(
            c.blockTrackers ?: global.trackers, c.blockAds ?: global.ads, c.blockCookieBanners ?: global.cookieBanners,
            c.blockPopups ?: global.popups, c.blockScripts ?: global.scripts, c.blockThirdPartyCookies ?: global.thirdPartyCookies, false,
        )
    }

    /** One-shot override used by reload-without-blocking (long-press reload). */
    fun withoutBlocking(global: EffectiveBlocking) = global.copy(trackers = false, ads = false, cookieBanners = false, scripts = false, off = true)

    fun controlsFor(f: FeatureSettings, host: String) = f.siteControls[host.lowercase().removePrefix("www.")]

    fun update(f: FeatureSettings, host: String, change: (SiteControls) -> SiteControls): FeatureSettings {
        val h = host.lowercase().removePrefix("www.")
        val next = change(f.siteControls[h] ?: SiteControls())
        return f.copy(siteControls = if (next == SiteControls()) f.siteControls - h else f.siteControls + (h to next))
    }

    /** Granular permission: allow | ask | block, per site, per kind; "ask" removes the override. */
    fun setPermission(c: SiteControls, kind: String, decision: String): SiteControls =
        c.copy(permissionOverrides = if (decision == "ask") c.permissionOverrides - kind else c.permissionOverrides + (kind to decision))
}
