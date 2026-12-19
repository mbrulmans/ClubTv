package com.clubtv.signage.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import android.content.Context
import android.content.res.AssetManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Club colours (SPEC 6). The app uses **one** club colour, [base]; every other colour is calculated from it: same
 * hue, chosen saturation and lightness. The tinted greys (text, background, rows) take the club's hue at low
 * saturation, so they match any club colour. Pure white is the only colour not taken from the club colour.
 * The lightness and saturation values below reproduce the original Hockey Namur palette from #7C0215.
 */
object Club {
    /** The club colour: the only colour to change for another club. */
    val base = Color(0xFF7C0215)

    private val hsl = Hsl.of(base)
    /** Greys follow the club colour; a grey club colour gives plain greys. */
    private val tint = (hsl.s * 2f).coerceAtMost(1f)
    private fun shade(saturation: Float, lightness: Float) = Hsl(hsl.h, saturation * tint, lightness).toColor()

    // Club colour and its lighter version (focused button in the settings).
    val Primary = base
    val PrimaryLight = Hsl(hsl.h, hsl.s * 0.78f, (hsl.l + 0.12f).coerceAtMost(0.9f)).toColor()

    // Light screens (signage), darkest to lightest.
    val Ink = shade(0.13f, 0.09f)
    val Body = shade(0.08f, 0.27f)
    val Muted = shade(0.06f, 0.35f)
    val Soft = shade(0.056f, 0.51f)
    val Dot = shade(0.13f, 0.82f)
    /** Alternate rows: dark enough to show on low-contrast TVs. */
    val CardAlt = shade(0.20f, 0.89f)
    val Background = shade(0.20f, 0.96f)
    val Card = Color.White
    val White = Color.White

    // Dark settings screen.
    val Panel = shade(0.125f, 0.125f)
    val PanelField = shade(0.12f, 0.18f)
    val PanelFocus = shade(0.10f, 0.27f)
    val Hint = shade(0.064f, 0.46f)
    val MutedOnDark = shade(0.105f, 0.72f)
    /** Messages that need attention in the settings (missing permission, wrong value). */
    val Notice = Hsl(hsl.h, 0.85f, 0.75f).toColor()
}

/** A colour as hue (0–360), saturation and lightness (0–1), to derive the palette from the club colour. */
data class Hsl(val h: Float, val s: Float, val l: Float) {
    fun toColor(): Color = Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

    companion object {
        fun of(color: Color): Hsl {
            val r = color.red; val g = color.green; val b = color.blue
            val max = maxOf(r, g, b); val min = minOf(r, g, b)
            val l = (max + min) / 2f
            val d = max - min
            if (d == 0f) return Hsl(0f, 0f, l)
            val s = d / (1f - kotlin.math.abs(2f * l - 1f))
            val h = when (max) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }
            return Hsl(h, s, l)
        }
    }
}

/**
 * Manrope, the club website's font. The file is a variable font whose default instance is ExtraLight, so each weight
 * is built explicitly with its 'wght' axis value (Compose did not apply it on the Q20 box).
 */
object Fonts {
    private val families = mutableMapOf<Int, FontFamily>()
    private var assets: AssetManager? = null

    fun init(context: Context) {
        assets = context.applicationContext.assets
    }

    fun typeface(weight: Int): android.graphics.Typeface {
        val manager = assets ?: return android.graphics.Typeface.DEFAULT
        return android.graphics.Typeface.Builder(manager, "fonts/manrope.ttf")
            .setFontVariationSettings("'wght' $weight")
            .build() ?: android.graphics.Typeface.DEFAULT
    }

    fun family(weight: Int): FontFamily = families.getOrPut(weight) { FontFamily(Typeface(typeface(weight))) }
}

fun text(
    size: Int,
    weight: Int,
    color: Color = Club.Ink,
    spacing: Float = 0f,
    align: TextAlign = TextAlign.Unspecified,
    lineHeight: Int? = null,
) = TextStyle(
    fontFamily = Fonts.family(weight),
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    fontSynthesis = FontSynthesis.None,
    color = color,
    letterSpacing = spacing.sp,
    textAlign = align,
    lineHeight = lineHeight?.sp ?: TextStyle.Default.lineHeight,
)

/** Design size: every screen is drawn on a 1280 x 720 canvas, scaled to the TV's real resolution. */
const val DESIGN_WIDTH = 1280
const val DESIGN_HEIGHT = 720

@Composable
fun DesignCanvas(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val real = LocalDensity.current
        val scale = minOf(
            with(real) { maxWidth.toPx() } / DESIGN_WIDTH,
            with(real) { maxHeight.toPx() } / DESIGN_HEIGHT,
        )
        CompositionLocalProvider(LocalDensity provides Density(scale, 1f)) {
            Box(Modifier.size(DESIGN_WIDTH.dp, DESIGN_HEIGHT.dp)) { content() }
        }
    }
}
