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
