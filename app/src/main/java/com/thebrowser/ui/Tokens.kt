package com.thebrowser.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.googlefonts.Font as DownloadableFont
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Hydrogen design tokens. Every screen takes spacing, radii, sizes and type from here, never its own numbers. */
object HSpace { val x1 = 4.dp; val x2 = 8.dp; val x3 = 12.dp; val x4 = 16.dp; val x6 = 24.dp; val x8 = 32.dp }

object HRadius { val control = 12.dp; val card = 16.dp; val menu = 16.dp; val dialog = 20.dp }

object HSize {
    val touch = 44.dp        // minimum touch target
    val button = 48.dp       // primary button height
    val buttonMin = 44.dp
    val field = 48.dp
    val menuRow = 48.dp
    val icon = 20.dp
}

/** One restrained accent. The user's accent choice, Material You or the Space tint can still override it in Settings → Appearance. */
val HydrogenAccent = Color(0xFF0F7B76)

val HydrogenShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

internal val GoogleFontsProvider = androidx.compose.ui.text.googlefonts.GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = androidx.compose.ui.text.googlefonts.R.array.com_google_android_gms_fonts_certs,
)
internal val Sys = FontFamily(
    DownloadableFont(googleFont = GoogleFont("Google Sans Flex"), fontProvider = GoogleFontsProvider, weight = FontWeight.Normal),
    DownloadableFont(googleFont = GoogleFont("Google Sans Flex"), fontProvider = GoogleFontsProvider, weight = FontWeight.Medium),
    DownloadableFont(googleFont = GoogleFont("Google Sans Flex"), fontProvider = GoogleFontsProvider, weight = FontWeight.SemiBold),
) // Google Sans Flex primary; Android sans-serif/Roboto remains the platform fallback if the provider is unavailable.

/** Screen title 24 semibold, dialog title 20, section 18, card 16 medium, body 15, secondary 13, metadata 12, labels 11. */
val HydrogenTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Sys, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Sys, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = Sys, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Sys, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = Sys, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = Sys, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = Sys, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = Sys, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = Sys, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = Sys, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = Sys, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
)

private fun gFont(name: String) = FontFamily(
    DownloadableFont(googleFont = GoogleFont(name), fontProvider = GoogleFontsProvider, weight = FontWeight.Normal),
    DownloadableFont(googleFont = GoogleFont(name), fontProvider = GoogleFontsProvider, weight = FontWeight.Medium),
    DownloadableFont(googleFont = GoogleFont(name), fontProvider = GoogleFontsProvider, weight = FontWeight.SemiBold),
)
private fun sysFont(name: String) = FontFamily(android.graphics.Typeface.create(name, android.graphics.Typeface.NORMAL))

/** The browser's own interface fonts. Google fonts load on demand (Android shows the system font until they arrive or if they can't). */
val HydrogenFonts: List<Triple<String, String, FontFamily>> by lazy {
    listOf(
        Triple("default", "Google Sans Flex", Sys),
        Triple("roboto", "Roboto", FontFamily.SansSerif),
        Triple("inter", "Inter", gFont("Inter")),
        Triple("opensans", "Open Sans", gFont("Open Sans")),
        Triple("poppins", "Poppins", gFont("Poppins")),
        Triple("montserrat", "Montserrat", gFont("Montserrat")),
        Triple("nunito", "Nunito", gFont("Nunito")),
        Triple("condensed", "Condensed", sysFont("sans-serif-condensed")),
        Triple("light", "Light", sysFont("sans-serif-light")),
        Triple("serif", "Serif", FontFamily.Serif),
        Triple("lora", "Lora", gFont("Lora")),
        Triple("merriweather", "Merriweather", gFont("Merriweather")),
        Triple("mono", "Monospace", FontFamily.Monospace),
        Triple("jetbrains", "JetBrains Mono", gFont("JetBrains Mono")),
        Triple("casual", "Casual", sysFont("casual")),
        Triple("cursive", "Cursive", FontFamily.Cursive),
    )
}

fun typographyFor(fontId: String): Typography {
    if (fontId == "default") return HydrogenTypography
    val f = HydrogenFonts.firstOrNull { it.first == fontId }?.third ?: return HydrogenTypography
    val t = HydrogenTypography
    fun TextStyle.w() = copy(fontFamily = f)
    return t.copy(
        displayLarge = t.displayLarge.w(), displayMedium = t.displayMedium.w(), displaySmall = t.displaySmall.w(),
        headlineLarge = t.headlineLarge.w(), headlineMedium = t.headlineMedium.w(), headlineSmall = t.headlineSmall.w(),
        titleLarge = t.titleLarge.w(), titleMedium = t.titleMedium.w(), titleSmall = t.titleSmall.w(),
        bodyLarge = t.bodyLarge.w(), bodyMedium = t.bodyMedium.w(), bodySmall = t.bodySmall.w(),
        labelLarge = t.labelLarge.w(), labelMedium = t.labelMedium.w(), labelSmall = t.labelSmall.w(),
    )
}
