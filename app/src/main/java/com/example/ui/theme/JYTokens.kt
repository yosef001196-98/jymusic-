package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * JY Music design tokens.
 * Every redesigned screen reads its colours, spacing, radii and type from here,
 * so the look stays the same everywhere and only changes in one place.
 */
object JYColor {
    /** True black: saves battery on AMOLED panels. */
    val Background = Color(0xFF000000)
    /** Raised cards, bottom bars, the mini player. */
    val Surface = Color(0xFF121212)
    val SurfaceHigh = Color(0xFF1C1C1C)
    val SurfaceHighest = Color(0xFF2A2A2A)
    /** 12% white: the only border weight in the app. */
    val Hairline = Color(0x1FFFFFFF)
    /** Single accent of the app: active state, progress, liked heart. */
    val Accent = Color(0xFF34D175)
    val AccentDim = Color(0xFF2A9F5C)
    /** 16% accent: chips and soft highlights. */
    val AccentWash = Color(0x2934D175)
    val TextPrimary = Color(0xFFF2F2F2)
    val TextSecondary = Color(0xFFB3B3B3)
    val TextTertiary = Color(0xFF6E6E6E)
    val OnAccent = Color(0xFF000000)
    /** Unplayed part of a progress bar. */
    val TrackInactive = Color(0xFF3A3A3A)
}

/**
 * One complete set of colours. [DefaultPalette] is what ships today; the screenshot harness
 * swaps it per render so a theme can be compared on the real layouts before anything is chosen.
 */
data class JyPalette(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val hairline: Color,
    val accent: Color,
    val accentDim: Color,
    val accentWash: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val onAccent: Color,
    val trackInactive: Color
)

val DefaultPalette = JyPalette(
    background = JYColor.Background,
    surface = JYColor.Surface,
    surfaceHigh = JYColor.SurfaceHigh,
    surfaceHighest = JYColor.SurfaceHighest,
    hairline = JYColor.Hairline,
    accent = JYColor.Accent,
    accentDim = JYColor.AccentDim,
    accentWash = JYColor.AccentWash,
    textPrimary = JYColor.TextPrimary,
    textSecondary = JYColor.TextSecondary,
    textTertiary = JYColor.TextTertiary,
    onAccent = JYColor.OnAccent,
    trackInactive = JYColor.TrackInactive
)

val LocalJyPalette = androidx.compose.runtime.staticCompositionLocalOf { DefaultPalette }

/** Spacing scale: 4 / 8 / 12 / 16 / 20 / 24 / 32 dp. Nothing in between. */
object JYSpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

/** Corner radii. Square album art, soft cards, pills for chips. */
object JYRadius {
    val art = 14.dp
    val card = 20.dp
    val mini = 20.dp
    val sheet = 28.dp
    val pill = 999.dp
}

/** Fixed control sizes so the transport row lines up on every phone. */
object JYSize {
    val topBar = 56.dp
    val iconSmall = 20.dp
    val icon = 24.dp
    val iconLarge = 28.dp
    /** Minimum touch target everywhere, Spotify-style. */
    val touch = 48.dp
    val navIcon = 24.dp
    val rowArt = 56.dp
    val stepButton = 56.dp
    val stepIcon = 34.dp
    val modeIcon = 22.dp
    val playButton = 64.dp
    val playIcon = 30.dp
    val miniArt = 52.dp
    val miniPlayIcon = 28.dp
    val progressHeight = 4.dp
    val miniProgressHeight = 2.dp
}

/** Type scale: one family, weight and size carry the hierarchy. */
object JYType {
    /** Screen titles, e.g. the song name on Now Playing. */
    val Display = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    )
    /** Secondary line under the song name. */
    val Artist = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )
    /** Section headers inside lists. */
    val Section = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    )
    /** Track row title. */
    val RowTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    )
    /** Track row artist, time labels. */
    val RowMeta = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
    /** "PLAYING FROM PLAYLIST" style overline. */
    val Overline = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp
    )
    /** Labels under the quick action icons. */
    val Caption = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
}
