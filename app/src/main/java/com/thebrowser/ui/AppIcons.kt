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
internal val ALL_ICON_ALIASES: List<String> get() = CLASSIC_ICON_ALIASES + NEW_APP_ICONS.map { it.alias }

/** A launcher icon as shown in the gallery. [bg] is the plate behind the artwork for the two original icons. */
internal data class IconEntry(val alias: String, val label: String, val preview: Int, val plate: androidx.compose.ui.graphics.Color)

internal val ALL_ICON_ENTRIES: List<IconEntry> = listOf(
    IconEntry("IconWhite", "White", R.drawable.ic_launcher_fg_white, androidx.compose.ui.graphics.Color.White),
    IconEntry("IconBlack", "Black", R.drawable.ic_launcher_fg_black, androidx.compose.ui.graphics.Color.Black),
) + NEW_APP_ICONS.map { IconEntry(it.alias, it.label, it.preview, androidx.compose.ui.graphics.Color.Transparent) }

private fun comp(ctx: android.content.Context, alias: String) = android.content.ComponentName(ctx.packageName, "com.thebrowser.$alias")

internal fun currentAppIcon(ctx: android.content.Context): String =
    ALL_ICON_ALIASES.firstOrNull { ctx.packageManager.getComponentEnabledSetting(comp(ctx, it)) == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED } ?: "IconWhite"

/** Enables the chosen launcher alias first, then disables the others, so there is never a moment with no launcher entry. */
internal fun applyAppIcon(ctx: android.content.Context, alias: String): Boolean = runCatching {
    val pm = ctx.packageManager
    pm.setComponentEnabledSetting(comp(ctx, alias), android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
    ALL_ICON_ALIASES.filter { it != alias }.forEach { pm.setComponentEnabledSetting(comp(ctx, it), android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP) }
}.isSuccess
