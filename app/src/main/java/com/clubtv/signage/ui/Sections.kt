package com.clubtv.signage.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clubtv.signage.data.Announcement
import com.clubtv.signage.data.Match
import com.clubtv.signage.data.PhotoRef
import com.clubtv.signage.data.PriceCategory
import com.clubtv.signage.data.Team
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- timings (section durations come from the settings, SPEC 5.1)

private const val PHOTO_MS = 8_000L

// ---------------------------------------------------------------- French dates

private val FR = Locale.FRENCH
private val DAY_LONG = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
private val DAY_ONLY = DateTimeFormatter.ofPattern("EEEE d", FR)
private val TIME = DateTimeFormatter.ofPattern("HH:mm", FR)

fun String.capitalized() = replaceFirstChar { it.titlecase(FR) }

/** "Du vendredi 18 au mercredi 23 décembre". */
fun dateRange(from: LocalDate, to: LocalDate): String {
    val start = if (from.month == to.month) from.format(DAY_ONLY) else from.format(DAY_LONG)
    return "Du $start au ${to.format(DAY_LONG)}"
}

/** "mercredi 14 avril 2027" or "du 6 au 10 avril", for the scrolling line. */
fun Announcement.dateText(today: LocalDate = LocalDate.now()): String {
    val year = if (lastDay.year != today.year) " ${lastDay.year}" else ""
    val e = end ?: return start.format(DAY_LONG) + year
    val from = if (start.month == e.month) "${start.dayOfMonth}" else start.format(DateTimeFormatter.ofPattern("d MMMM", FR))
    return "du $from au ${e.format(DateTimeFormatter.ofPattern("d MMMM", FR))}$year"
}

// ---------------------------------------------------------------- shared timing helper

@Composable
private fun AfterDelay(ms: Long, onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        delay(ms)
        done()
    }
}

// ---------------------------------------------------------------- Prices

@Composable
fun PricesSection(categories: List<PriceCategory>, pageMs: Long, onDone: () -> Unit) {
    val pages = remember(categories) { PricesLayout.pages(categories) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        var i = 0
        while (i < pages.size) {
            pageIndex = i
            delay(pageMs)
            i++
        }
        done()
    }
    val page = pages.getOrNull(pageIndex.coerceAtMost(pages.lastIndex)) ?: return
    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 28.dp, bottom = 16.dp)) {
        Crossfade(targetState = page, animationSpec = tween(500), modifier = Modifier.weight(1f), label = "prices") { columns ->
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                repeat(4) { c ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PricesLayout.BLOCK_GAP.dp)) {
                        columns.getOrNull(c)?.forEach { block -> PriceBlockView(block) }
                    }
                }
            }
        }
        if (pages.size > 1) PageDots(pageIndex, pages.size)
    }
}

@Composable
private fun PriceBlockView(block: PriceBlock) {
    Column {
        BasicText(
            block.title.uppercase(FR),
            style = text(20, 800, Club.Primary, spacing = 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Box(Modifier.fillMaxWidth().height(2.dp).background(Club.Primary))
        Spacer(Modifier.height(8.dp))
        block.items.forEach { item ->
            Row(
                Modifier.fillMaxWidth().height(PricesLayout.ROW.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BasicText(
                        item.name,
                        style = text(18, 600),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.highlight.isNotEmpty()) {
                        BasicText(
                            item.highlight.uppercase(FR),
                            style = text(10, 800, Club.White, spacing = 0.5f),
                            maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Club.Primary)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                BasicText(item.price, style = text(18, 800), maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------- Matches and results

/**
 * Matches or results, [rows] rows a page (a setting, SPEC 4.5), on one white panel with a line between rows (SPEC 4.5): the rows share
 * the panel's height, so the logos and text get all the room there is. Each page stays [pageMs], the duration set for
 * the section (SPEC 5.1).
 */
@Composable
fun MatchesSection(matches: List<Match>, results: Boolean, rows: Int, pageMs: Long, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 12.dp, bottom = 10.dp)) {
        if (!results) {
            MatchRow(
                first = "Date", division = "Division", home = null, away = null, homeLabel = "Domicile",
                awayLabel = "Visiteurs", last = "Terrain", header = true,
            )
            Spacer(Modifier.height(8.dp))
        }
        val pages = remember(matches, rows) { matches.chunked(rows) }
        var pageIndex by remember { mutableIntStateOf(0) }
        val done by rememberUpdatedState(onDone)
        LaunchedEffect(pages) {
            for (i in pages.indices) {
                pageIndex = i
                delay(pageMs)
            }
            done()
        }
        val page = pages.getOrNull(pageIndex) ?: return@Column
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // The page dots take one line below the panel when there is more than one page.
            val dots = if (pages.size > 1) PAGE_DOTS else 0f
            val rowHeight = ((maxHeight.value - dots - (rows - 1) * MATCH_LINE) / rows).toInt()
            val size = RowSize(rowHeight, logo = (rowHeight * 0.7f).toInt().coerceIn(34, 60))
            Column(Modifier.fillMaxSize()) {
                Crossfade(targetState = page, animationSpec = tween(500), modifier = Modifier.weight(1f), label = "matches") { shown ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Club.Card)) {
                            shown.forEachIndexed { i, m ->
                                if (i > 0) RowLine()
                                if (results) ResultRow(m, size) else MatchRow(
                                    first = m.at.format(TIME), date = m.at.format(SHORT_DAY).capitalized(),
                                    division = m.division, home = m.home, away = m.away, last = m.field, size = size,
                                )
                            }
                        }
                    }
                }
                if (pages.size > 1) PageDots(pageIndex, pages.size)
            }
        }
    }
}

/** Height of the line between two rows. */
private const val MATCH_LINE = 2f
/** Height of the page dots line ([PageDots]: 10 dp above, about 16 dp of text). */
private const val PAGE_DOTS = 28f
private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d MMM", FR)

/** Height of a match row and of its team logos, in dp. */
private data class RowSize(val height: Int, val logo: Int)

/** The line between two rows: clear enough to show on low-contrast TVs. */
@Composable
private fun RowLine() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(MATCH_LINE.dp).background(Club.Dot))
}

/** "● ━ ●   2 / 3", bottom right. */
@Composable
internal fun PageDots(index: Int, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(
                Modifier.size(if (i == index) 22.dp else 10.dp, 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (i == index) Club.Primary else Club.Dot),
            )
        }
        BasicText("${index + 1} / $count", style = text(15, 700, Club.Muted))
    }
}

/** Date over time, in the first column of a match or result row. */
@Composable
private fun WhenCell(date: String, time: String, timeColor: Color = Club.Ink) {
    Column(Modifier.width(WHEN_WIDTH.dp)) {
        BasicText(date, style = text(14, 700, Club.Muted), maxLines = 1)
        BasicText(time, style = text(20, 800, timeColor), maxLines = 1)
    }
}

private const val WHEN_WIDTH = 120
/** Wide enough for the longest poule name, "Nat. Honour A". */
private const val DIVISION_WIDTH = 125

@Composable
private fun MatchRow(
    first: String,
    division: String,
    date: String = "",
    home: Team?,
    away: Team?,
    last: String,
    homeLabel: String = "",
    awayLabel: String = "",
    size: RowSize? = null,
    header: Boolean = false,
) {
    val rowModifier = if (header || size == null) {
        Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    } else {
        Modifier.fillMaxWidth().height(size.height.dp).padding(horizontal = 20.dp)
    }
    val small = text(13, 800, Club.Muted, spacing = 1f)
    Row(rowModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (header) BasicText(first.uppercase(FR), style = small, modifier = Modifier.width(WHEN_WIDTH.dp)) else WhenCell(date, first)
        BasicText(if (header) division.uppercase(FR) else division, style = if (header) small else text(15, 700, Club.Muted), modifier = Modifier.width(DIVISION_WIDTH.dp), maxLines = 1)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (header) BasicText(homeLabel.uppercase(FR), style = small) else TeamView(home!!, logoFirst = false, logo = size!!.logo)
        }
        BasicText(if (header) "" else "VS", style = text(14, 800, Club.Soft, align = TextAlign.Center), modifier = Modifier.width(40.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (header) BasicText(awayLabel.uppercase(FR), style = small) else TeamView(away!!, logoFirst = true, logo = size!!.logo)
        }
        BasicText(if (header) last.uppercase(FR) else last, style = if (header) small else text(15, 600, Club.Muted), modifier = Modifier.width(150.dp), maxLines = 1)
    }
}

@Composable
private fun ResultRow(m: Match, size: RowSize) {
    val hs = m.homeScore ?: 0
    val aws = m.awayScore ?: 0
    val ours = if (m.home.isClub) hs - aws else aws - hs
    // Result icon (SPEC 4.5), from the club's side; first matching rule wins. A plain win (by 2 to 4), a draw and a
    // loss by 2 or more show no icon (2026-12-24).
    val conceded = if (m.home.isClub) aws else hs
    val icon = when {
        ours >= 5 -> "🔥🔥🔥"
        ours > 0 && conceded == 0 -> "💪"
        ours == 1 -> "😅"
        ours == -1 -> "😢"
        else -> ""
    }
    Row(
        Modifier.fillMaxWidth().height(size.height.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WhenCell(m.at.format(SHORT_DAY).capitalized(), m.at.format(TIME), timeColor = Club.Muted)
        BasicText(m.division, style = text(15, 700, Club.Muted), modifier = Modifier.width(DIVISION_WIDTH.dp), maxLines = 1)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { TeamView(m.home, logoFirst = false, logo = size.logo) }
        // Same box for every score, wide enough for "99 – 99": each side has a fixed width, the home score sits against
        // the dash from the left and the away score from the right.
        Box(Modifier.width(140.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.width(128.dp).clip(RoundedCornerShape(8.dp)).background(Club.Primary).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicText("$hs", style = text(24, 800, Club.White, align = TextAlign.End), maxLines = 1, modifier = Modifier.weight(1f))
                BasicText("–", style = text(18, 800, Club.White.copy(alpha = 0.6f)))
                BasicText("$aws", style = text(24, 800, Club.White, align = TextAlign.Start), maxLines = 1, modifier = Modifier.weight(1f))
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { TeamView(m.away, logoFirst = true, logo = size.logo) }
        Box(Modifier.width(100.dp), contentAlignment = Alignment.CenterEnd) {
            BasicText(icon, style = text(26, 400, Club.Ink), maxLines = 1)
        }
    }
}

/**
 * A team: name and logo, [logo] dp square. The club's own teams show the app's club logo (the large, sharp one of the
 * header); other teams their logo from hockey.be, or their initials when there is none.
 */
@Composable
private fun TeamView(team: Team, logoFirst: Boolean, logo: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val logoView = @Composable {
            val image = team.logo
            Box(Modifier.size(logo.dp), contentAlignment = Alignment.Center) {
                when {
                    team.isClub -> ClubBadge(logo.dp)
                    image != null -> {
                        // Shrunk by the app to the exact pixel size and drawn pixel for pixel: letting the TV scale it
                        // down made it blurry (as for the header logo).
                        val px = with(LocalDensity.current) { logo.dp.roundToPx() }
                        val fitted = remember(image, px) { TeamLogos.fit(image, px) }
                        Image(fitted, contentDescription = null, contentScale = ContentScale.None, filterQuality = FilterQuality.None)
                    }
                    else -> Box(
                        Modifier.size((logo * 0.8f).dp).clip(CircleShape).background(Color(team.color)),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(team.initials, style = text(13, 800, Club.White))
                    }
                }
            }
        }
        val name = @Composable {
            // The club's own teams in the club colour (SPEC 6), the opponents in the text colour.
            BasicText(
                team.name,
                style = if (team.isClub) text(20, 800, Club.Primary) else text(20, 600),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (logoFirst) { logoView(); name() } else { name(); logoView() }
    }
}

/** Team logos fitted in a square of a given pixel size, kept so each one is shrunk only once. */
private object TeamLogos {
    private const val MAX = 200
    private val cache = object : LinkedHashMap<Pair<ImageBitmap, Int>, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<ImageBitmap, Int>, ImageBitmap>) = size > MAX
    }

    fun fit(image: ImageBitmap, px: Int): ImageBitmap = synchronized(cache) {
        cache.getOrPut(image to px) {
            // The longer side becomes px: a wide logo gets a smaller height.
            val height = if (image.width > image.height) maxOf(1, Math.round(px * image.height.toFloat() / image.width)) else px
            Images.shrinkLogo(image.asAndroidBitmap(), height).asImageBitmap()
        }
    }
}

// ---------------------------------------------------------------- Announcements

@Composable
fun AnnouncementsSection(items: List<Announcement>, pageMs: Long, onDone: () -> Unit) {
    val pages = remember(items) { items.chunked(4) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        var i = 0
        while (i < pages.size) {
            pageIndex = i
            delay(pageMs)
            i++
        }
        done()
    }
    val page = pages.getOrNull(pageIndex) ?: return
    Crossfade(targetState = page, animationSpec = tween(500), label = "announcements") { list ->
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            list.forEachIndexed { i, a -> AnnouncementCard(a, if (i % 2 == 0) Club.CardAlt else Club.Card) }
        }
    }
}

@Composable
private fun AnnouncementCard(a: Announcement, stripe: Color = Club.Card) {
    val today = LocalDate.now()
    val e = a.end
    val top: String
    val big: String
    val bottom: String
    if (e == null) {
        top = a.start.format(DateTimeFormatter.ofPattern("EEEE", FR))
        big = "${a.start.dayOfMonth}"
        bottom = a.start.format(DateTimeFormatter.ofPattern("MMMM", FR)) + if (a.start.year != today.year) " ${a.start.year}" else ""
    } else {
        top = if (a.start.month == e.month) "Du ${a.start.dayOfMonth} au" else "Du " + a.start.format(DateTimeFormatter.ofPattern("d MMM", FR)) + " au"
        big = "${e.dayOfMonth}"
        bottom = e.format(DateTimeFormatter.ofPattern("MMMM", FR)) + if (e.year != today.year) " ${e.year}" else ""
    }
    Row(
        Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).background(stripe),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            Modifier.width(168.dp).fillMaxHeight().background(Club.Primary),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(top.uppercase(FR), style = text(13, 700, Club.White.copy(alpha = 0.85f), spacing = 1f))
            BasicText(big, style = text(34, 800, Club.White))
            BasicText(bottom.uppercase(FR), style = text(14, 700, Club.White, spacing = 1f))
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().padding(end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            BasicText(a.title, style = text(28, 800, spacing = -0.3f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.description.isNotEmpty()) {
                BasicText(a.description, style = text(19, 500, Club.Body), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---------------------------------------------------------------- Photos

/** Walks through all photos in a shuffled order; each photo is shown once before any repeats (SPEC 4.3). */
class PhotoCursor {
    private var order: List<PhotoRef> = emptyList()
    private var index = 0
    var position = 0
        private set

    fun next(photos: List<PhotoRef>): PhotoRef? {
        if (photos.isEmpty()) return null
        if (order.toSet() != photos.toSet() || index >= order.size) {
            order = photos.shuffled()
            index = 0
        }
        position = index + 1
        return order[index++]
    }

    val total: Int get() = order.size
}

@Composable
fun PhotosSection(
    photos: List<PhotoRef>,
    cursor: PhotoCursor,
    totalMs: Long,
    sponsor: ImageBitmap?,
    ticker: Ticker?,
    onDone: () -> Unit,
) {
    var current by remember { mutableStateOf(cursor.next(photos)) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        // One photo every PHOTO_MS for the section's total time (SPEC 5.1); the last photo gets what is left. An album
        // with fewer photos shows each one once per pass, so the section is then shorter.
        val count = minOf(photos.size.toLong(), (totalMs + PHOTO_MS - 1) / PHOTO_MS).toInt().coerceAtLeast(1)
        repeat(count) { i ->
            if (i > 0) {
                current = cursor.next(photos)
            }
            delay(minOf(PHOTO_MS, totalMs - i * PHOTO_MS).coerceAtLeast(1_000L))
        }
        done()
    }
    val photo = current ?: return
    val bitmap by produceState<ImageBitmap?>(null, photo.file) {
        value = withContext(Dispatchers.IO) { Images.decode(photo.file, 1280, 720)?.asImageBitmap() }
    }
    Box(Modifier.fillMaxSize().background(Club.Ink)) {
        Crossfade(targetState = bitmap, animationSpec = tween(800), label = "photo") { image ->
            if (image != null) {
                Box(Modifier.fillMaxSize()) {
                    Image(image, null, Modifier.fillMaxSize().blur(40.dp), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Club.Ink.copy(alpha = 0.35f)))
                    Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(140.dp)
                .background(Brush.verticalGradient(listOf(Club.Ink.copy(alpha = 0.45f), Color.Transparent))),
        )
        Box(Modifier.padding(start = 24.dp, top = 20.dp).clip(RoundedCornerShape(12.dp)).background(Club.Card).padding(horizontal = 12.dp, vertical = 8.dp)) {
            ClubBadge(72.dp)
        }
        if (sponsor != null) {
            SponsorTile(sponsor, Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 20.dp).size(150.dp, 80.dp))
        }
        if (ticker != null) {
            Box(Modifier.align(Alignment.BottomCenter)) { Footer(ticker) }
        }
    }
}

// ---------------------------------------------------------------- Sponsors (full screen)

@Composable
fun SponsorsSection(logos: List<ImageBitmap>, pageMs: Long, onDone: () -> Unit) {
    val pages = remember(logos) { logos.chunked(6) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        val perPage = pageMs
        var i = 0
        while (i < pages.size) {
            pageIndex = i
            delay(perPage)
            i++
        }
        done()
    }
    val page = pages.getOrNull(pageIndex) ?: return
    Crossfade(targetState = page, animationSpec = tween(600), label = "sponsors") { list ->
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            list.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { logo ->
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(Club.Card).padding(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(logo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (list.size <= 3) Spacer(Modifier.weight(1f))
        }
    }
}

// ---------------------------------------------------------------- Waiting screen

@Composable
fun WaitingScreen(message: String) {
    Column(
        Modifier.fillMaxSize().background(Club.Background),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ClubBadge(220.dp)
        BasicText(message, style = text(22, 600, Club.Muted))
    }
}
