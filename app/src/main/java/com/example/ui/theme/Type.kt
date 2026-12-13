package com.example.ui.theme

import android.content.Context
import android.util.Base64
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Font trio mirroring Claude: a transitional serif (Copernicus-like), a neutral
 * humanist sans (Styrene-like) and a terminal mono (Berkeley Mono-like), served
 * as downloadable Google Fonts so the APK stays small.
 */
data class ClaudeFontSet(
    val serif: FontFamily,
    val sans: FontFamily,
    val mono: FontFamily,
)

/** Platform families used before the provider resolves (and in plain previews). */
val SystemClaudeFonts =
    ClaudeFontSet(
        serif = FontFamily.Serif,
        sans = FontFamily.Default,
        mono = FontFamily.Monospace,
    )

/** Legacy aliases kept so older call sites keep compiling. */
val ClaudeSerif = SystemClaudeFonts.serif
val ClaudeSans = SystemClaudeFonts.sans
val ClaudeMono = SystemClaudeFonts.mono

/** The font set currently in effect; themed call sites should read this. */
val LocalClaudeFonts = staticCompositionLocalOf { SystemClaudeFonts }

/**
 * Decodes the Google Play Services font provider certificates bundled in
 * `res/values/font_certs.xml` into the byte lists [GoogleFont.Provider] wants.
 */
private fun fontCertificates(context: Context): List<List<ByteArray>> {
    val certificates = mutableListOf<List<ByteArray>>()
    val outer = context.resources.obtainTypedArray(R.array.com_google_android_gms_fonts_certs)
    try {
        for (index in 0 until outer.length()) {
            val innerId = outer.getResourceId(index, 0)
            if (innerId == 0) continue
            context.resources.getStringArray(innerId).forEach { encoded ->
                val compact = encoded.filterNot { it.isWhitespace() }
                if (compact.isEmpty()) return@forEach
                runCatching {
                    val decoded = Base64.decode(compact, Base64.DEFAULT)
                    if (decoded.isNotEmpty()) certificates.add(listOf(decoded))
                }
            }
        }
    } finally {
        outer.recycle()
    }
    return certificates
}

/** Builds the three families once per [Context]. */
fun buildClaudeFontSet(context: Context): ClaudeFontSet {
    val provider =
        GoogleFont.Provider(
            providerAuthority = "com.google.android.gms.fonts",
            providerPackage = "com.google.android.gms",
            certificates = fontCertificates(context),
        )
    val serif = GoogleFont("Source Serif 4")
    val sans = GoogleFont("Inter")
    val mono = GoogleFont("JetBrains Mono")
    return ClaudeFontSet(
        serif =
            FontFamily(
                Font(googleFont = serif, fontProvider = provider),
                Font(googleFont = serif, fontProvider = provider, weight = FontWeight.Medium),
                Font(googleFont = serif, fontProvider = provider, weight = FontWeight.SemiBold),
            ),
        sans =
            FontFamily(
                Font(googleFont = sans, fontProvider = provider),
                Font(googleFont = sans, fontProvider = provider, weight = FontWeight.Medium),
                Font(googleFont = sans, fontProvider = provider, weight = FontWeight.SemiBold),
            ),
        mono =
            FontFamily(
                Font(googleFont = mono, fontProvider = provider),
                Font(googleFont = mono, fontProvider = provider, weight = FontWeight.Medium),
            ),
    )
}

/** Compose-cached accessor; falls back to the platform families on failure. */
@Composable
fun rememberClaudeFontSet(): ClaudeFontSet {
    val context = LocalContext.current
    return remember(context) { buildClaudeFontSet(context) }
}

/** Editorial split: serif display for titles, humanist sans for UI, mono for code. */
fun claudeTypography(fonts: ClaudeFontSet): Typography =
  Typography(
    displaySmall =
      TextStyle(
        fontFamily = fonts.serif,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
      ),
    headlineLarge =
      TextStyle(
        fontFamily = fonts.serif,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = fonts.serif,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = fonts.serif,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = fonts.serif,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.1).sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
      ),
    titleSmall =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
      ),
    bodySmall =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = fonts.sans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
      ),
  )

/** Legacy alias built from the platform families. */
val Typography = claudeTypography(SystemClaudeFonts)
