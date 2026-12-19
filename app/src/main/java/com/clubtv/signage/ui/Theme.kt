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

/** Club colours (SPEC 6). All colours of the app are defined here. */
object Club {
    val Red = Color(0xFF7C0215)
    val Ink = Color(0xFF1A1414)
    val Muted = Color(0xFF5E5353)
    val Soft = Color(0xFF8A7C7C)
    val Background = Color(0xFFF7F3F3)
    val Card = Color(0xFFFFFFFF)
    val Dot = Color(0xFFD6CACA)
    val White = Color(0xFFFFFFFF)
    val WinBg = Color(0xFFE3F1E6)
    val WinFg = Color(0xFF1E5A2E)
    val DrawBg = Color(0xFFECE6E6)
    val DrawFg = Color(0xFF4A3F3F)
    val LossBg = Color(0xFFF6E0E2)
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
