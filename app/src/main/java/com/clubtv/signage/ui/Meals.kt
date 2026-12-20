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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clubtv.signage.data.Meal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

// ---------------------------------------------------------------- Au menu (SPEC 4.7, layout B)

private const val MENU_ROW = 46f
private const val MENU_GAP = 6f
/** Width of the menu list on the left; the featured meal takes the rest. */
private const val MENU_WIDTH = 520

/**
 * Left, the whole menu as rows; right, one meal at a time, large, with its photo. Each meal with a photo is featured
 * for [stepMs] (the duration set for the section, per meal) and its row is highlighted. Without any photo, the menu
 * fills the screen and each page stays [stepMs]. More meals than fit: pages, following the featured meal.
 */
@Composable
fun MealsSection(meals: List<Meal>, stepMs: Long, onDone: () -> Unit) {
    val featured = remember(meals) { meals.indices.filter { meals[it].photo != null } }
    Column(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 16.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val fit = ((maxHeight.value + MENU_GAP) / (MENU_ROW + MENU_GAP)).toInt().coerceAtLeast(1)
            // The page dots take one line below the rows when there is more than one page.
            val perPage = if (meals.size > fit) ((maxHeight.value - 32 + MENU_GAP) / (MENU_ROW + MENU_GAP)).toInt().coerceAtLeast(1) else fit
            val pageCount = (meals.size + perPage - 1) / perPage
            // One step per featured meal, or per page when no meal has a photo.
            val steps = remember(meals, perPage) { featured.ifEmpty { (0 until pageCount).map { it * perPage } } }
            var current by remember { mutableStateOf(steps.firstOrNull() ?: 0) }
            val done by rememberUpdatedState(onDone)
            LaunchedEffect(steps) {
                for (step in steps) {
                    current = step
                    delay(stepMs)
                }
                done()
            }
            val page = current / perPage
            val rows = meals.drop(page * perPage).take(perPage)
            val highlighted = if (featured.isEmpty()) -1 else current
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    val listModifier = if (featured.isEmpty()) Modifier.fillMaxWidth() else Modifier.width(MENU_WIDTH.dp)
                    Column(listModifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(MENU_GAP.dp)) {
                        rows.forEachIndexed { i, meal ->
                            val index = page * perPage + i
                            MenuRow(meal, selected = index == highlighted, stripe = if (i % 2 == 0) Club.Card else Club.CardAlt)
                        }
                    }
                    if (featured.isNotEmpty()) {
                        Crossfade(targetState = meals.getOrNull(current), animationSpec = tween(600), label = "meal") { meal ->
                            if (meal != null) FeaturedMeal(meal)
                        }
                    }
                }
                if (pageCount > 1) PageDots(page, pageCount)
            }
        }
    }
}

/** One meal in the menu list: name, badge and price; the featured meal's row is in the club colour. */
@Composable
private fun MenuRow(meal: Meal, selected: Boolean, stripe: Color) {
    val ink = if (selected) Club.White else Club.Ink
    Row(
        Modifier.fillMaxWidth().height(MENU_ROW.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) Club.Primary else stripe).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Name and badge share the free width; the price keeps its own width at the right edge.
        NameAndBadge(meal, text(20, 700, ink), inverted = selected, modifier = Modifier.weight(1f))
        BasicText(meal.price, style = text(20, 800, ink), maxLines = 1)
    }
}

/** The featured meal, large: photo, badge, name, description and price. */
@Composable
private fun FeaturedMeal(meal: Meal) {
    val bitmap by produceState<ImageBitmap?>(null, meal.photo) {
        value = meal.photo?.let { file -> withContext(Dispatchers.IO) { Images.decode(file, 1280, 720)?.asImageBitmap() } }
    }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Club.Card)) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Club.CardAlt), contentAlignment = Alignment.Center) {
            bitmap?.let { Image(it, meal.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NameAndBadge(meal, text(28, 800, spacing = -0.3f), inverted = false, modifier = Modifier.weight(1f))
                BasicText(meal.price, style = text(30, 800, Club.Primary), maxLines = 1)
            }
            if (meal.description.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                BasicText(meal.description, style = text(18, 500, Club.Body), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** "Nouveau", "Promo"…: as on the prices screen, in the club colour (white on a highlighted row). */
@Composable
private fun Badge(label: String, inverted: Boolean) {
    BasicText(
        label.uppercase(Locale.FRENCH),
        style = text(11, 800, if (inverted) Club.Primary else Club.White, spacing = 0.5f),
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(if (inverted) Club.White else Club.Primary)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** The meal's name, cut with "…" only when it really does not fit, followed by its badge. */
@Composable
private fun NameAndBadge(meal: Meal, style: androidx.compose.ui.text.TextStyle, inverted: Boolean, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText(
            meal.name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (meal.highlight.isNotEmpty()) Badge(meal.highlight, inverted = inverted)
    }
}
