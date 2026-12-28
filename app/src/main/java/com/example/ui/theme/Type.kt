package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SpaceGroteskFontFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal), Font(R.font.space_grotesk, FontWeight.SemiBold), Font(R.font.space_grotesk, FontWeight.Bold))
val PlusJakartaSansFontFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal), Font(R.font.plus_jakarta_sans, FontWeight.Medium), Font(R.font.plus_jakarta_sans, FontWeight.SemiBold), Font(R.font.plus_jakarta_sans, FontWeight.Bold))
val JetBrainsMonoFontFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal), Font(R.font.jetbrains_mono, FontWeight.Medium))
val InterFontFamily = FontFamily(Font(R.font.inter))
val RobotoFontFamily = FontFamily(Font(R.font.roboto))
val PoppinsFontFamily = FontFamily(Font(R.font.poppins))
val MontserratFontFamily = FontFamily(Font(R.font.montserrat))
val NunitoFontFamily = FontFamily(Font(R.font.nunito))
val OpenSansFontFamily = FontFamily(Font(R.font.open_sans))
val LatoFontFamily = FontFamily(Font(R.font.lato))
val ManropeFontFamily = FontFamily(Font(R.font.manrope))
val DmSansFontFamily = FontFamily(Font(R.font.dm_sans))
val MerriweatherFontFamily = FontFamily(Font(R.font.merriweather))
val PlayfairDisplayFontFamily = FontFamily(Font(R.font.playfair_display))
val SourceSans3FontFamily = FontFamily(Font(R.font.source_sans_3))
val NotoSansDevanagariFontFamily = FontFamily(Font(R.font.noto_sans_devanagari))

enum class EverniaFontOption(val key: String, val label: String, val family: FontFamily, val sample: String) {
    PLUS_JAKARTA("plus_jakarta_sans", "Plus Jakarta Sans", PlusJakartaSansFontFamily, "Clean SaaS elegance"),
    INTER("inter", "Inter", InterFontFamily, "Modern geometric clarity"),
    ROBOTO("roboto", "Roboto", RobotoFontFamily, "Balanced Android classic"),
    POPPINS("poppins", "Poppins", PoppinsFontFamily, "Bold friendly rounds"),
    MONTSERRAT("montserrat", "Montserrat", MontserratFontFamily, "Urban display character"),
    NUNITO("nunito", "Nunito", NunitoFontFamily, "Warm soft readability"),
    OPEN_SANS("open_sans", "Open Sans", OpenSansFontFamily, "Neutral crisp paragraphs"),
    LATO("lato", "Lato", LatoFontFamily, "Sleek human warmth"),
    MANROPE("manrope", "Manrope", ManropeFontFamily, "Minimal tech precision"),
    DM_SANS("dm_sans", "DM Sans", DmSansFontFamily, "Compact interface polish"),
    SOURCE_SANS_3("source_sans_3", "Source Sans 3", SourceSans3FontFamily, "Editorial clarity"),
    MERRIWEATHER("merriweather", "Merriweather", MerriweatherFontFamily, "Book-grade serif comfort"),
    PLAYFAIR("playfair_display", "Playfair Display", PlayfairDisplayFontFamily, "Classic editorial prestige"),
    SPACE_GROTESK("space_grotesk", "Space Grotesk", SpaceGroteskFontFamily, "Futuristic product style"),
    NOTO_DEVANAGARI("noto_sans_devanagari", "Noto Sans Devanagari", NotoSansDevanagariFontFamily, "नमस्ते • हिन्दी • नेपाली");

    companion object {
        fun fromKey(key: String): EverniaFontOption =
            entries.firstOrNull { it.key == key } ?: PLUS_JAKARTA
    }
}

fun buildEverniaTypography(
    fontKey: String = "plus_jakarta_sans",
    fontScaleKey: String = "normal",
    languageCode: String = "en",
): Typography {
    // Protect Nepali and Hindi script rendering automatically!
    val usesDevanagari = languageCode == "ne" || languageCode == "hi"
    val bodyFamily = if (usesDevanagari) NotoSansDevanagariFontFamily else EverniaFontOption.fromKey(fontKey).family
    val displayFamily = if (usesDevanagari) NotoSansDevanagariFontFamily else EverniaFontOption.fromKey(fontKey).family
    val s = when (fontScaleKey) {
        "small" -> 0.90f
        "large" -> 1.12f
        "xlarge" -> 1.24f
        else -> 1.0f
    }

    return Typography(
        displayLarge = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = (38 * s).sp, lineHeight = (44 * s).sp, letterSpacing = (-0.8).sp),
        displayMedium = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = (30 * s).sp, lineHeight = (36 * s).sp, letterSpacing = (-0.5).sp),
        headlineLarge = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold, fontSize = (25 * s).sp, lineHeight = (31 * s).sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold, fontSize = (21 * s).sp, lineHeight = (27 * s).sp),
        titleLarge = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold, fontSize = (18 * s).sp, lineHeight = (24 * s).sp),
        titleMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = (16 * s).sp, lineHeight = (22 * s).sp),
        titleSmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = (14 * s).sp, lineHeight = (20 * s).sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = (15 * s).sp, lineHeight = (22 * s).sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = (14 * s).sp, lineHeight = (20 * s).sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = (12 * s).sp, lineHeight = (16 * s).sp),
        labelLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = (14 * s).sp, lineHeight = (20 * s).sp),
        labelMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Medium, fontSize = (12 * s).sp, lineHeight = (16 * s).sp),
        labelSmall = TextStyle(fontFamily = if (usesDevanagari) NotoSansDevanagariFontFamily else JetBrainsMonoFontFamily, fontWeight = FontWeight.Medium, fontSize = (10 * s).sp, lineHeight = (14 * s).sp, letterSpacing = 0.4.sp),
    )
}
