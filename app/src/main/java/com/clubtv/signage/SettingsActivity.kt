package com.clubtv.signage

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.clubtv.signage.ui.Club
import com.clubtv.signage.ui.Fonts
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.lifecycleScope
import com.clubtv.signage.album.AlbumCache
import com.clubtv.signage.album.MealPhotos
import com.clubtv.signage.data.Repo
import com.clubtv.signage.data.Sheets
import com.clubtv.signage.data.SourceType
import com.clubtv.signage.data.Sources
import com.clubtv.signage.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Settings, opened by holding OK on the remote (SPEC 7). Plain Android views: their focus handling and on-screen
 * keyboard work reliably with a TV remote.
 */
class SettingsActivity : ComponentActivity() {

    // Colours of the dark settings screen, all calculated from the club colour (Club, SPEC 6).
    private val accent = Club.Primary.toArgb()
    private val accentFocus = Club.PrimaryLight.toArgb()
    private val ink = Club.Ink.toArgb()
    private val panel = Club.Panel.toArgb()
    private val panelField = Club.PanelField.toArgb()
    private val panelFocus = Club.PanelFocus.toArgb()
    private val hintColor = Club.Hint.toArgb()
    private val notice = Club.Notice.toArgb()
    private val muted = Club.MutedOnDark.toArgb()
    private lateinit var font: Typeface
    private lateinit var bold: Typeface

    private lateinit var tvName: EditText
    private lateinit var sourcesSheet: EditText
    private lateinit var matchDays: EditText
    private lateinit var matchRows: EditText
    private lateinit var club: EditText
    private lateinit var pricesSubtitle: EditText
    private lateinit var updateRepo: EditText
    private lateinit var status: TextView
    private lateinit var scroller: ScrollView
    private lateinit var cornerButton: Button
    private val sectionLines = mutableMapOf<Section, Pair<TextView, TextView>>()
    private val checked = mutableSetOf<Section>()
    private val seconds = mutableMapOf<Section, Int>()
    private var corner = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Fonts.init(this)
        font = Fonts.typeface(500)
        bold = Fonts.typeface(800)
        val config = Prefs(this).load()
        checked += config.sections
        Section.entries.forEach { seconds[it] = config.seconds(it) }
        corner = config.sponsorsCorner

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(48), dp(32), dp(48), dp(32))
        }
        val firstLaunch = config.sourcesSheet.isBlank()
        column.addView(label(if (firstLaunch) "Bienvenue dans Club TV" else "Réglages · ${config.tvName}", 28f, Color.WHITE, bold = true))
        column.addView(label(
            if (firstLaunch) "Indiquez la feuille centrale des sources, puis Enregistrer. Vérifier les sources la contrôle d’abord."
            else "Maintenir OK ouvre cet écran. Retour : touche Back (sans enregistrer).",
            14f, muted,
        ))
        column.addView(spacer(16))

        tvName = field(column, "Nom de cette TV", "ex. TV Bar", config.tvName)
        sourcesSheet = field(
            column, "Feuille centrale des sources (Google Sheet)", "Lien ou ID de la feuille",
            config.sourcesSheet,
        )
        pricesSubtitle = field(
            column, "Sous-titre de « Prix du bar »", "ex. $DEFAULT_PRICES_SUBTITLE (vide = aucun)",
            config.pricesSubtitle,
        )
        club = field(
            column, "Club sur hockey.be (matchs et résultats)", "ex. Namur, écrit comme sur hockey.be (vide = aucun)",
            config.club,
        )
        matchDays = field(column, "Matchs et résultats : nombre de jours", "6", config.matchDays.toString()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        matchRows = field(
            column, "Matchs et résultats : lignes par page",
            "$DEFAULT_MATCH_ROWS (de $MATCH_ROWS_MIN à $MATCH_ROWS_MAX ; moins de lignes = plus grandes)",
            config.matchRows.toString(),
        ).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        column.addView(caption("Sections affichées"))
        column.addView(label("OK : afficher ou non · ← → : durée", 14f, muted).apply { setPadding(0, 0, 0, dp(8)) })
        Section.entries.forEach { column.addView(sectionLine(it)) }

        column.addView(caption("Logos sponsors dans le coin"))
        cornerButton = button("") { corner = !corner; refreshToggles() }
        column.addView(row().apply { addView(cornerButton) })
        refreshToggles()

        updateRepo = field(column, "Dépôt GitHub des mises à jour", "ex. mbrulmans/ClubTv (vide = pas de mises à jour)", config.updateRepo)
        column.addView(label(updateLine(), 14f, muted).apply { setPadding(0, dp(6), 0, 0) })
        if (!packageManager.canRequestPackageInstalls()) {
            column.addView(label("Les mises à jour automatiques demandent une autorisation Android, à donner une fois :", 14f, notice).apply { setPadding(0, dp(8), 0, dp(6)) })
            column.addView(row().apply {
                addView(button("Autoriser les mises à jour") {
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                })
            })
        }

        column.addView(spacer(20))
        val actions = row()
        actions.addView(button("Enregistrer", primary = true) { save() })
        actions.addView(button("Vérifier les sources") { check() })
        actions.addView(button("Réglages Android") { startActivity(Intent(Settings.ACTION_SETTINGS)) })
        actions.addView(button("Annuler") { finish() })
        column.addView(actions)

        status = label("", 16f, muted).apply { setPadding(0, dp(16), 0, 0) }
        column.addView(status)
        column.addView(label("Version ${BuildConfigInfo.versionName(this)}", 13f, muted).apply { setPadding(0, dp(16), 0, 0) })

        scroller = ScrollView(this).apply {
            setBackgroundColor(ink)
            isFillViewport = true
            addView(column)
        }
        setContentView(scroller)
        (if (firstLaunch) sourcesSheet else tvName).requestFocus()
    }

    /**
     * One focusable line per section (SPEC 5.1): OK checks or unchecks it, left/right change its duration in steps
     * of [Section.step]. A single focus stop per line keeps the remote navigation to plain up/down.
     */
    private fun sectionLine(section: Section): View {
        val name = label("", 17f, Color.WHITE, bold = true)
        val duration = label("", 17f, Color.WHITE).apply { gravity = Gravity.END }
        sectionLines[section] = name to duration
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            background = frame(panel, panelFocus)
            setPadding(dp(20), dp(10), dp(20), dp(10))
            addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(duration, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            setOnClickListener {
                if (!checked.remove(section)) checked += section
                refreshToggles()
            }
            setOnKeyListener { _, keyCode, event ->
                val step = when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> -section.step
                    KeyEvent.KEYCODE_DPAD_RIGHT -> section.step
                    else -> return@setOnKeyListener false
                }
                if (event.action == KeyEvent.ACTION_DOWN) {
                    seconds[section] = (seconds.getValue(section) + step).coerceIn(section.minSeconds, section.maxSeconds)
                    refreshToggles()
                }
                true
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(8) }
        }
    }

    private fun refreshToggles() {
        sectionLines.forEach { (section, views) ->
            val on = section in checked
            val (name, duration) = views
            name.text = (if (on) "☑  " else "☐  ") + section.label
            name.setTextColor(if (on) Color.WHITE else muted)
            duration.text = "‹  ${durationText(seconds.getValue(section))} " + section.unit + "  ›"
            // The duration is kept for an unchecked section, but greyed out (SPEC 5.1).
            duration.setTextColor(if (on) Color.WHITE else hintColor)
        }
        cornerButton.text = if (corner) "● Activés" else "Désactivés"
    }

    private fun durationText(s: Int) = when {
        s < 60 -> "$s s"
        s % 60 == 0 -> "${s / 60} min"
        else -> "${s / 60} min ${s % 60} s"
    }

    /** Reads the form; returns null and explains in [status] when a value is wrong. */
    private fun readForm(): Config? {
        val input = sourcesSheet.text.toString().trim()
        if (input.isEmpty()) return fail("Indiquez la feuille centrale des sources")
        val sources = Sheets.normalizeId(input) ?: return fail("Feuille centrale : lien de feuille Google non reconnu")
        val days = matchDays.text.toString().trim().toIntOrNull()?.takeIf { it in 1..30 }
            ?: return fail("Nombre de jours : entre 1 et 30")
        val rows = matchRows.text.toString().trim().toIntOrNull()?.takeIf { it in MATCH_ROWS_MIN..MATCH_ROWS_MAX }
            ?: return fail("Lignes par page : entre $MATCH_ROWS_MIN et $MATCH_ROWS_MAX")
        val repo = Updater.normalizeRepo(updateRepo.text.toString())
            ?: return fail("Dépôt GitHub : écrire « propriétaire/dépôt » ou le lien github.com")
        if (checked.isEmpty()) return fail("Sections affichées : cochez au moins une section")
        return Config(
            tvName = tvName.text.toString().trim().ifEmpty { "TV Club-house" },
            sourcesSheet = sources,
            sections = checked.toSet(),
            durations = seconds.toMap(),
            matchDays = days,
            matchRows = rows,
            club = club.text.toString().trim(),
            pricesSubtitle = pricesSubtitle.text.toString().trim(),
            sponsorsCorner = corner,
            updateRepo = repo,
        )
    }

    private fun updateLine(): String =
        "Version installée ${Updater.installedVersion(this)} · dernière vérification : " +
            (Updater.lastStatus(this) ?: "pas encore (2 min après le démarrage, puis chaque nuit à 4 h)")

    private fun fail(message: String): Config? {
        status.setTextColor(notice)
        status.text = message
        return null
    }

    private fun save() {
        val config = readForm() ?: return
        Prefs(this).save(config)
        Repo.reload(this)
        finish()
    }

    /** Reads the central sheet, then every source it lists, and shows one line per row (SPEC 7.1). */
    private fun check() {
        val config = readForm() ?: return
        status.setTextColor(muted)
        status.text = "Vérification en cours…"
        lifecycleScope.launch {
            val lines = withContext(Dispatchers.IO) {
                val out = mutableListOf<String>()
                val sources = try {
                    Sources.parse(Sheets.fetch(config.sourcesSheet))
                } catch (e: IOException) {
                    out += "Feuille centrale : illisible (partagée publiquement ?) (${e.message})"
                    return@withContext out
                }
                out += "Feuille centrale : OK · ${sources.rows.size} ligne(s)"
                if (sources.rows.isEmpty()) out += "  Aucune source : vérifiez les colonnes « type » et « link »"
                val tmp = File(cacheDir, "check")
                for (row in sources.rows) {
                    val what = row.type?.label ?: "?"
                    val result = when {
                        row.problem != null || row.target == null -> "ignorée : ${row.problem}"
                        row.type == SourceType.PRICES -> sheetStatus(row.target) {
                            Sheets.parsePrices(it).sumOf { c -> c.items.size }.let { n -> "$n articles" }
                        }
                        row.type == SourceType.ANNOUNCEMENTS -> sheetStatus(row.target) {
                            Sheets.parseAnnouncements(it).size.let { n -> "$n annonce(s) affichée(s)" }
                        }
                        row.type == SourceType.MEALS -> mealsStatus(row.target)
                        else -> albumStatus(AlbumCache(tmp, row.target, 1, 1))
                    }
                    out += "  Ligne ${row.line} · $what : $result"
                }
                SourceType.entries.filter { t -> sources.rows.none { it.type == t && it.target != null } }
                    .forEach { out += "  ${it.label} : aucune source (section non affichée)" }
                out
            }
            status.setTextColor(Color.WHITE)
            status.text = lines.joinToString("\n")
            scroller.post { scroller.smoothScrollTo(0, status.top) }
        }
    }

    private fun albumStatus(album: AlbumCache): String = try {
        val page = album.fetchPage()
        "OK · ${page.photos.size} image(s)" + (page.title?.let { " · « $it »" } ?: "")
    } catch (e: IOException) {
        "introuvable ou vide (${e.message})"
    }

    /** A meals sheet (SPEC 4.7): number of meals, those available today, and whether each photo can be read. */
    private fun mealsStatus(id: String): String = sheetStatus(id) { csv ->
        val all = Sheets.parseMeals(csv, today = null)
        val today = all.count { it.availableOn(java.time.LocalDate.now()) }
        val photos = all.mapNotNull { meal ->
            val link = meal.photoLink ?: return@mapNotNull null
            val result = MealPhotos.problem(link)?.let { "photo ignorée : $it" } ?: try {
                MealPhotos.pick(link)
                "photo OK"
            } catch (e: IOException) {
                "photo illisible (${e.message})"
            }
            "\n      « ${meal.name} » : $result"
        }
        "${all.size} repas, $today disponible(s) aujourd’hui" + photos.joinToString("")
    }

    private fun sheetStatus(id: String, describe: (String) -> String): String {
        if (id.isEmpty()) return "non configurée"
        return try {
            "OK · " + describe(Sheets.fetch(id))
        } catch (e: IOException) {
            "illisible (partagée publiquement ?) (${e.message})"
        }
    }

    // ------------------------------------------------------------ small view helpers

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        typeface = if (bold) this@SettingsActivity.bold else font
    }

    private fun caption(text: String) = label(text, 15f, muted, bold = true).apply { setPadding(0, dp(14), 0, dp(6)) }

    private fun spacer(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun frame(fill: Int, focusedFill: Int) = StateListDrawable().apply {
        fun shape(color: Int, stroke: Int) = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(color)
            setStroke(dp(2), stroke)
        }
        addState(intArrayOf(android.R.attr.state_focused), shape(focusedFill, Color.WHITE))
        addState(intArrayOf(), shape(fill, fill))
    }

    private fun field(parent: LinearLayout, title: String, hint: String, value: String): EditText {
        parent.addView(caption(title))
        val edit = EditText(this).apply {
            setText(value)
            this.hint = hint
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_NEXT
            setTextColor(Color.WHITE)
            setHintTextColor(hintColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = font
            background = frame(panel, panelField)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        parent.addView(edit, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        return edit
    }

    private fun button(text: String, primary: Boolean = false, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        typeface = this@SettingsActivity.bold
        background = frame(if (primary) accent else panel, if (primary) accentFocus else panelFocus)
        setPadding(dp(20), dp(8), dp(20), dp(8))
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = dp(12) }
    }
}

/** Version name from the installed package (avoids enabling BuildConfig generation). */
private object BuildConfigInfo {
    fun versionName(activity: ComponentActivity): String =
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "?"
}
