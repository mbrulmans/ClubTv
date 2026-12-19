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
import androidx.compose.ui.graphics.asImageBitmap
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

// ---------------------------------------------------------------- timings (SPEC 5.1 defaults)

private const val PRICE_PAGE_MS = 10_000L
private const val SECTION_MIN_MS = 15_000L
private const val PHOTO_MS = 8_000L
private const val PHOTOS_SECTION_MS = 60_000L
private const val SPONSOR_PAGE_MS = 5_000L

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
fun PricesSection(categories: List<PriceCategory>, onDone: () -> Unit) {
    val pages = remember(categories) { PricesLayout.pages(categories) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        var i = 0
        while (i < pages.size) {
            pageIndex = i
            delay(PRICE_PAGE_MS)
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
            style = text(20, 800, Club.Red, spacing = 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Box(Modifier.fillMaxWidth().height(2.dp).background(Club.Red))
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
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Club.Red)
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
 * Matches or results, a page of whole rows at a time: as many rows as fit, never a row cut at the top or bottom.
 * Each page stays [MATCH_PAGE_MS]; the section lasts at least [SECTION_MIN_MS].
 */
@Composable
fun MatchesSection(matches: List<Match>, results: Boolean, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 16.dp)) {
        if (!results) {
            MatchRow(
                first = "Date", division = "Division", home = null, away = null, homeLabel = "Domicile",
                awayLabel = "Visiteurs", last = "Terrain", header = true,
            )
            Spacer(Modifier.height(10.dp))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // The page dots take one line below the rows when there is more than one page.
            val fit = ((maxHeight.value + MATCH_GAP) / (MATCH_ROW + MATCH_GAP)).toInt().coerceAtLeast(1)
            val perPage = if (matches.size > fit) ((maxHeight.value - 32 + MATCH_GAP) / (MATCH_ROW + MATCH_GAP)).toInt().coerceAtLeast(1) else fit
            val pages = remember(matches, perPage) { matches.chunked(perPage) }
            var pageIndex by remember { mutableIntStateOf(0) }
            val done by rememberUpdatedState(onDone)
            LaunchedEffect(pages) {
                val each = if (pages.size <= 1) SECTION_MIN_MS else MATCH_PAGE_MS
                for (i in pages.indices) {
                    pageIndex = i
                    delay(each)
                }
                done()
            }
            val page = pages.getOrNull(pageIndex) ?: return@BoxWithConstraints
            Column(Modifier.fillMaxSize()) {
                Crossfade(targetState = page, animationSpec = tween(500), modifier = Modifier.weight(1f), label = "matches") { rows ->
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(MATCH_GAP.dp)) {
                        rows.forEach { m ->
                            if (results) ResultRow(m) else MatchRow(
                                first = m.at.format(TIME), date = m.at.format(SHORT_DAY).capitalized(),
                                division = m.division, home = m.home, away = m.away, last = m.field,
                            )
                        }
                    }
                }
                if (pages.size > 1) PageDots(pageIndex, pages.size)
            }
        }
    }
}

private const val MATCH_ROW = 54f
private const val MATCH_GAP = 8f
private const val MATCH_PAGE_MS = 10_000L
private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d MMM", FR)

/** "● ━ ●   2 / 3", bottom right. */
@Composable
private fun PageDots(index: Int, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(
                Modifier.size(if (i == index) 22.dp else 10.dp, 6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (i == index) Club.Red else Club.Dot),
            )
        }
        BasicText("${index + 1} / $count", style = text(15, 700, Club.Muted))
    }
}

/** Date over time, in the first column of a match or result row. */
@Composable
private fun WhenCell(date: String, time: String, timeColor: Color = Club.Ink) {
    Column(Modifier.width(WHEN_WIDTH.dp)) {
        BasicText(date, style = text(13, 700, Club.Muted), maxLines = 1)
        BasicText(time, style = text(19, 800, timeColor), maxLines = 1)
    }
}

private const val WHEN_WIDTH = 120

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
    header: Boolean = false,
) {
    val rowModifier = if (header) {
        Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    } else {
        Modifier.fillMaxWidth().height(MATCH_ROW.dp).clip(RoundedCornerShape(10.dp)).background(Club.Card).padding(horizontal = 20.dp)
    }
    val small = text(13, 800, Club.Muted, spacing = 1f)
    Row(rowModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (header) BasicText(first.uppercase(FR), style = small, modifier = Modifier.width(WHEN_WIDTH.dp)) else WhenCell(date, first)
        BasicText(if (header) division.uppercase(FR) else division, style = if (header) small else text(15, 700, Club.Muted), modifier = Modifier.width(150.dp), maxLines = 1)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (header) BasicText(homeLabel.uppercase(FR), style = small) else TeamView(home!!, logoFirst = false)
        }
        BasicText(if (header) "" else "VS", style = text(14, 800, Club.Soft, align = TextAlign.Center), modifier = Modifier.width(40.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (header) BasicText(awayLabel.uppercase(FR), style = small) else TeamView(away!!, logoFirst = true)
        }
        BasicText(if (header) last.uppercase(FR) else last, style = if (header) small else text(15, 600, Club.Muted), modifier = Modifier.width(150.dp), maxLines = 1)
    }
}

@Composable
private fun ResultRow(m: Match) {
    val hs = m.homeScore ?: 0
    val aws = m.awayScore ?: 0
    val ours = if (m.home.isClub) hs - aws else aws - hs
    val (label, bg, fg) = when {
        ours > 0 -> Triple("Victoire", Club.WinBg, Club.WinFg)
        ours < 0 -> Triple("Défaite", Club.LossBg, Club.Red)
        else -> Triple("Nul", Club.DrawBg, Club.DrawFg)
    }
    Row(
        Modifier.fillMaxWidth().height(MATCH_ROW.dp).clip(RoundedCornerShape(10.dp)).background(Club.Card).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WhenCell(m.at.format(SHORT_DAY).capitalized(), m.at.format(TIME), timeColor = Club.Muted)
        BasicText(m.division, style = text(15, 700, Club.Muted), modifier = Modifier.width(150.dp), maxLines = 1)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { TeamView(m.home, logoFirst = false) }
        // Same box for every score, wide enough for "99 – 99": each side has a fixed width, the home score sits against
        // the dash from the left and the away score from the right.
        Box(Modifier.width(140.dp), contentAlignment = Alignment.Center) {
            Row(
                Modifier.width(128.dp).clip(RoundedCornerShape(8.dp)).background(Club.Ink).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicText("$hs", style = text(24, 800, Club.White, align = TextAlign.End), maxLines = 1, modifier = Modifier.weight(1f))
                BasicText("–", style = text(18, 800, Club.Soft))
                BasicText("$aws", style = text(24, 800, Club.White, align = TextAlign.Start), maxLines = 1, modifier = Modifier.weight(1f))
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { TeamView(m.away, logoFirst = true) }
        Box(Modifier.width(110.dp), contentAlignment = Alignment.CenterEnd) {
            BasicText(
                label.uppercase(FR),
                style = text(13, 800, fg, spacing = 0.5f),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun TeamView(team: Team, logoFirst: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val logo = @Composable {
            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(team.color)), contentAlignment = Alignment.Center) {
                BasicText(team.initials, style = text(12, 800, Club.White))
            }
        }
        val name = @Composable {
            BasicText(team.name, style = text(19, if (team.isClub) 800 else 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (logoFirst) { logo(); name() } else { name(); logo() }
    }
}

// ---------------------------------------------------------------- Announcements

@Composable
fun AnnouncementsSection(items: List<Announcement>, onDone: () -> Unit) {
    val pages = remember(items) { items.chunked(4) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        var i = 0
        while (i < pages.size) {
            pageIndex = i
            delay(SECTION_MIN_MS)
            i++
        }
        done()
    }
    val page = pages.getOrNull(pageIndex) ?: return
    Crossfade(targetState = page, animationSpec = tween(500), label = "announcements") { list ->
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            list.forEach { AnnouncementCard(it) }
        }
    }
}

@Composable
private fun AnnouncementCard(a: Announcement) {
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
        Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).background(Club.Card),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            Modifier.width(168.dp).fillMaxHeight().background(Club.Red),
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
                BasicText(a.description, style = text(19, 500, Club.DrawFg), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    sponsor: ImageBitmap?,
    ticker: Ticker?,
    onDone: () -> Unit,
) {
    var current by remember { mutableStateOf(cursor.next(photos)) }
    var counter by remember { mutableStateOf("${cursor.position} / ${cursor.total}") }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        val count = minOf(photos.size, (PHOTOS_SECTION_MS / PHOTO_MS).toInt()).coerceAtLeast(1)
        repeat(count) { i ->
            if (i > 0) {
                current = cursor.next(photos)
                counter = "${cursor.position} / ${cursor.total}"
            }
            delay(PHOTO_MS)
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
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                    Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(140.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
        )
        Box(Modifier.padding(start = 24.dp, top = 20.dp).clip(RoundedCornerShape(12.dp)).background(Club.Card).padding(horizontal = 12.dp, vertical = 8.dp)) {
            ClubBadge(72.dp)
        }
        if (sponsor != null) {
            SponsorTile(sponsor, Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 20.dp).size(150.dp, 80.dp))
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = if (ticker != null) 68.dp else 20.dp)
                .clip(RoundedCornerShape(10.dp)).background(Club.Ink.copy(alpha = 0.72f)).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText("PHOTOS", style = text(14, 800, Color(0xFFF2C5CB), spacing = 1f))
            photo.albumTitle?.let { BasicText(it, style = text(18, 700, Club.White)) }
            BasicText(counter, style = text(15, 600, Color(0xFFCDBDBE)))
        }
        if (ticker != null) {
            Box(Modifier.align(Alignment.BottomCenter)) { Footer(ticker) }
        }
    }
}

// ---------------------------------------------------------------- Sponsors (full screen)

@Composable
fun SponsorsSection(logos: List<ImageBitmap>, onDone: () -> Unit) {
    val pages = remember(logos) { logos.chunked(6) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        val perPage = maxOf(SPONSOR_PAGE_MS, SECTION_MIN_MS / pages.size.coerceAtLeast(1))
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
