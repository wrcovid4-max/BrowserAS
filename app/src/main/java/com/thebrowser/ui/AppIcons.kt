package com.thebrowser.ui

import com.thebrowser.R

/** Launcher icon choices. Each is a launcher alias in the manifest; exactly one is enabled at a time. */
internal data class AppIconChoice(val alias: String, val label: String, val preview: Int)

internal val NEW_APP_ICONS = listOf(
    AppIconChoice("IconYellowBlue", "Yellow & Blue", R.drawable.icon_yellow_blue),
    AppIconChoice("IconBlackTwinkles", "Black with Twinkles", R.drawable.icon_black_twinkles),
    AppIconChoice("IconOffwhiteHplus", "Off-White H+", R.drawable.icon_offwhite_hplus),
    AppIconChoice("IconOffwhiteHminus", "Off-White H−", R.drawable.icon_offwhite_hminus),
    AppIconChoice("IconGreen", "Green", R.drawable.icon_green),
    AppIconChoice("IconChristmas", "Christmas", R.drawable.icon_christmas),
    AppIconChoice("IconGoogleDesign", "Google Design", R.drawable.icon_google_design),
    AppIconChoice("IconDisco", "Disco", R.drawable.icon_disco),
    AppIconChoice("IconSkeuomorphic", "Skeuomorphic", R.drawable.icon_skeuomorphic),
    AppIconChoice("IconDarkHplus", "Dark H+", R.drawable.icon_dark_hplus),
    AppIconChoice("IconDarkHminus", "Dark H−", R.drawable.icon_dark_hminus),
    AppIconChoice("IconDarkYellowBlue", "Dark Yellow & Blue", R.drawable.icon_dark_yellow_blue),
    AppIconChoice("IconGoogleMerged", "Google Merged Colours", R.drawable.icon_google_merged),
    AppIconChoice("IconSky", "Sky", R.drawable.icon_sky),
    AppIconChoice("IconAutumn", "Autumn", R.drawable.icon_autumn),
    AppIconChoice("IconOrange", "Orange", R.drawable.icon_orange),
    AppIconChoice("IconTealGlitter", "Teal Glitter", R.drawable.icon_teal_glitter),
    AppIconChoice("IconStarryBlueGlow", "Starry Blue Glow", R.drawable.icon_starry_blue_glow),
    AppIconChoice("IconNebulaGoldGlow", "Nebula Gold Glow", R.drawable.icon_nebula_gold_glow),
    AppIconChoice("IconTitanium", "Titanium", R.drawable.icon_titanium),
    AppIconChoice("IconPurple", "Purple", R.drawable.icon_purple),
    AppIconChoice("IconCosmicOrange", "Cosmic Orange", R.drawable.icon_cosmic_orange),
    AppIconChoice("IconValentine", "Valentine", R.drawable.icon_valentine),
    AppIconChoice("IconPink", "Pink", R.drawable.icon_pink),
    AppIconChoice("IconHeart", "Heart", R.drawable.icon_heart),
)

/** Aliases for the two original icons (kept as they were). */
internal val CLASSIC_ICON_ALIASES = listOf("IconWhite", "IconBlack")
/** The dot-matrix mark, on white and on black. */
internal val DOT_ICON_ALIASES = listOf("IconDotsWhite", "IconDotsDark")
internal val ALL_ICON_ALIASES: List<String> get() = CLASSIC_ICON_ALIASES + DOT_ICON_ALIASES + NEW_APP_ICONS.map { it.alias }

/** A launcher icon as shown in the gallery. [bg] is the plate behind the artwork for the two original icons. */
internal data class IconEntry(val alias: String, val label: String, val preview: Int, val plate: androidx.compose.ui.graphics.Color)

internal val ALL_ICON_ENTRIES: List<IconEntry> = listOf(
    IconEntry("IconWhite", "White", R.drawable.ic_launcher_fg_white, androidx.compose.ui.graphics.Color.White),
    IconEntry("IconBlack", "Black", R.drawable.ic_launcher_fg_black, androidx.compose.ui.graphics.Color.Black),
    IconEntry("IconDotsWhite", "Dots", R.drawable.ic_launcher_fg_dots_black, androidx.compose.ui.graphics.Color.White),
    IconEntry("IconDotsDark", "Dots Dark", R.drawable.ic_launcher_fg_dots_white, androidx.compose.ui.graphics.Color.Black),
) + NEW_APP_ICONS.map { IconEntry(it.alias, it.label, it.preview, androidx.compose.ui.graphics.Color.Transparent) }

private fun comp(ctx: android.content.Context, alias: String) = android.content.ComponentName(ctx.packageName, "com.thebrowser.$alias")

/** Alias class names are fixed ("com.thebrowser.IconX") whatever the build's application id (debug adds a suffix), because the manifest uses relative names. */
private fun aliasEnabled(ctx: android.content.Context, alias: String): Boolean = runCatching {
    when (ctx.packageManager.getComponentEnabledSetting(comp(ctx, alias))) {
        android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> alias == "IconWhite"   // the manifest enables only this one by default
        else -> false
    }
}.getOrDefault(false)

internal fun currentAppIcon(ctx: android.content.Context): String = ALL_ICON_ALIASES.firstOrNull { aliasEnabled(ctx, it) } ?: "IconWhite"

/** Turns the new icon on first, then turns off only the one(s) that were on, so there is never a moment without a launcher entry and the system is not flooded with changes. */
internal fun applyAppIcon(ctx: android.content.Context, alias: String): Boolean = runCatching {
    val pm = ctx.packageManager
    val wasOn = ALL_ICON_ALIASES.filter { it != alias && aliasEnabled(ctx, it) }
    if (!aliasEnabled(ctx, alias) || pm.getComponentEnabledSetting(comp(ctx, alias)) != android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        pm.setComponentEnabledSetting(comp(ctx, alias), android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
    wasOn.forEach { pm.setComponentEnabledSetting(comp(ctx, it), android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP) }
}.isSuccess
