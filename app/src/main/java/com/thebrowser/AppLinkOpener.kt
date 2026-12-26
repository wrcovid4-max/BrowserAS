package com.thebrowser

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Finds and opens the installed app (not a browser) that handles a web link. */
object AppLinkOpener {
    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)

    /** The app's name, or null if only browsers can open this link. */
    fun appFor(ctx: Context, url: String): String? {
        val pm = ctx.packageManager
        val browsers = pm.queryIntentActivities(view("https://example.invalid"), 0).map { it.activityInfo.packageName }.toSet()
        return pm.queryIntentActivities(view(url), 0).firstOrNull { it.activityInfo.packageName !in browsers && it.activityInfo.packageName != ctx.packageName }
            ?.loadLabel(pm)?.toString()
    }

    /** True if an app took the link. Android itself refuses to hand it to a browser. */
    fun open(ctx: Context, url: String): Boolean = runCatching {
        ctx.startActivity(view(url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER))
    }.isSuccess
}
