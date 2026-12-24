package com.clubtv.signage.ui

import android.graphics.BitmapFactory

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clubtv.signage.R

/** What the bottom scrolling line shows (SPEC 5.2; its content is still open, Q20). */
data class Ticker(val label: String?, val items: List<String>)

/** The standard screen: header with club badge and sponsor tile, the section, the scrolling line. */
@Composable
fun Framed(
    title: String,
    subtitle: String,
    sponsor: ImageBitmap?,
    ticker: Ticker?,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Club.Background)) {
        Header(title, subtitle, sponsor)
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
        if (ticker != null) Footer(ticker)
    }
}

/** The club logo prepared at each pixel height asked for, so it is shrunk once per size, not at every frame. */
private val logoCache = HashMap<Int, ImageBitmap>()

/**
 * The club logo, [height] high. The app makes it from the large `club_logo.png` at exactly the number of screen
 * pixels needed ([Images.shrinkLogo]) and draws it pixel for pixel: letting the TV shrink the large logo 12 times
 * for the header made its thin lines blurry. Works for any logo and any screen, nothing to prepare by hand.
 */
@Composable
fun ClubBadge(height: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val resources = LocalContext.current.resources
    val px = with(density) { height.roundToPx() }
    val logo = remember(px) {
        logoCache.getOrPut(px) {
            val source = BitmapFactory.decodeResource(resources, R.drawable.club_logo)
            Images.shrinkLogo(source, px).asImageBitmap().also { source.recycle() }
        }
    }
    Image(
        bitmap = logo,
        contentDescription = "Logo du club",
        modifier = modifier.size(with(density) { logo.width.toDp() }, with(density) { logo.height.toDp() }),
        contentScale = ContentScale.None,
        filterQuality = FilterQuality.None,
    )
}

@Composable
private fun Header(title: String, subtitle: String, sponsor: ImageBitmap?) {
    Column(Modifier.fillMaxWidth().background(Club.Card)) {
        Row(
            Modifier.fillMaxWidth().height(92.dp).padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ClubBadge(72.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(title, style = text(34, 800, Club.Primary, spacing = -0.5f), maxLines = 1)
                // An empty subtitle (e.g. the prices subtitle cleared in the settings) leaves no blank line.
                if (subtitle.isNotBlank()) {
                    BasicText(subtitle, style = text(15, 600, Club.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (sponsor != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BasicText("Merci à nos\npartenaires", style = text(13, 600, Club.Muted, align = TextAlign.End))
                    SponsorTile(sponsor, Modifier.size(150.dp, 80.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(Club.Primary))
    }
}

/** A sponsor logo on white, cross-fading when the logo changes. */
@Composable
fun SponsorTile(logo: ImageBitmap, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Club.Card).padding(6.dp)) {
        Crossfade(targetState = logo, animationSpec = tween(600), label = "sponsor") { current ->
            Image(current, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Footer(ticker: Ticker) {
    Row(Modifier.fillMaxWidth().height(48.dp).background(Club.Primary), verticalAlignment = Alignment.CenterVertically) {
        ticker.label?.let { label ->
            Box(
                Modifier.fillMaxHeight().background(Club.Ink).padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicText(label.uppercase(), style = text(14, 800, Club.White, spacing = 1f))
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds(), contentAlignment = Alignment.CenterStart) {
            BasicText(
                ticker.items.joinToString("        •        "),
                style = text(18, 600, Club.White),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .padding(start = 24.dp)
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        repeatDelayMillis = 0,
                        initialDelayMillis = 1500,
                        spacing = MarqueeSpacing(96.dp),
                        velocity = 60.dp,
                    ),
            )
        }
    }
}
