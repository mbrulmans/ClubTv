package com.clubtv.signage

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.clubtv.signage.ui.Fonts
import androidx.lifecycle.lifecycleScope
import com.clubtv.signage.album.AlbumCache
import com.clubtv.signage.album.AlbumId
import com.clubtv.signage.data.Repo
import com.clubtv.signage.data.Sheets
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

    private val red = Color.parseColor("#7C0215")
    private val ink = Color.parseColor("#1A1414")
    private val panel = Color.parseColor("#241C1D")
    private val muted = Color.parseColor("#BFB0B1")
    private lateinit var font: Typeface
    private lateinit var bold: Typeface

    private lateinit var tvName: EditText
    private lateinit var eventAlbums: EditText
    private lateinit var sponsorsAlbum: EditText
    private lateinit var pricesSheet: EditText
    private lateinit var announcementsSheets: EditText
    private lateinit var matchDays: EditText
    private lateinit var status: TextView
    private val presetButtons = mutableMapOf<Preset, Button>()
    private lateinit var cornerButton: Button
    private var preset = Preset.ALL
    private var corner = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Fonts.init(this)
        font = Fonts.typeface(500)
        bold = Fonts.typeface(800)
        val config = Prefs(this).load()
        preset = config.preset
        corner = config.sponsorsCorner

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(48), dp(32), dp(48), dp(32))
        }
        column.addView(label("Réglages · ${config.tvName}", 28f, Color.WHITE, bold = true))
        column.addView(label("Maintenir OK ouvre cet écran. Retour : touche Back (sans enregistrer).", 14f, muted))
        column.addView(spacer(16))

        tvName = field(column, "Nom de cette TV", "ex. TV Bar", config.tvName)
        eventAlbums = field(
            column, "Albums photos (événements)", "IDs séparés par des virgules, ex. cFLp8T9qYkMyrXzt5",
            config.eventAlbums.joinToString(", "),
        )
        sponsorsAlbum = field(column, "Album sponsors", "ID de l’album", config.sponsorsAlbum)
        pricesSheet = field(column, "Feuille des prix (Google Sheet)", "ID ou lien de la feuille", config.pricesSheet)
        announcementsSheets = field(
            column, "Feuilles des annonces (Google Sheets)", "IDs ou liens séparés par des virgules",
            config.announcementsSheets.joinToString(", "),
        )
        matchDays = field(column, "Matchs et résultats : nombre de jours", "6", config.matchDays.toString()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        column.addView(caption("Sections affichées"))
        // One option per line: side by side, the last one was squeezed unreadable.
        Preset.entries.forEach { p ->
            val b = button(p.label) { preset = p; refreshToggles() }.apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(8) }
            }
            presetButtons[p] = b
            column.addView(b)
        }

        column.addView(caption("Logos sponsors dans le coin"))
        cornerButton = button("") { corner = !corner; refreshToggles() }
        column.addView(row().apply { addView(cornerButton) })
        refreshToggles()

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

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ink)
            isFillViewport = true
            addView(column)
        })
        tvName.requestFocus()
    }

    private fun refreshToggles() {
        presetButtons.forEach { (p, b) ->
            b.text = (if (p == preset) "● " else "") + p.label + "  (" + p.sections.joinToString(", ") { name(it) } + ")"
        }
        cornerButton.text = if (corner) "● Activés" else "Désactivés"
    }

    private fun name(s: Section) = when (s) {
        Section.PRICES -> "Prix"
        Section.MATCHES -> "Matchs"
        Section.RESULTS -> "Résultats"
        Section.ANNOUNCEMENTS -> "Annonces"
        Section.PHOTOS -> "Photos"
        Section.SPONSORS -> "Sponsors"
    }

    /** Reads the form; returns null and explains in [status] when a value is wrong. */
    private fun readForm(): Config? {
        val albums = eventAlbums.text.split(',', ' ', '\n').filter { it.isNotBlank() }.map { input ->
            AlbumId.normalize(input) ?: return fail("Album photos invalide : $input")
        }
        val sponsors = sponsorsAlbum.text.toString().takeIf { it.isNotBlank() }?.let {
            AlbumId.normalize(it) ?: return fail("Album sponsors invalide")
        }.orEmpty()
        val prices = pricesSheet.text.toString().takeIf { it.isNotBlank() }?.let {
            Sheets.normalizeId(it) ?: return fail("Feuille des prix invalide")
        }.orEmpty()
        val news = announcementsSheets.text.split(',', ' ', '\n').filter { it.isNotBlank() }.map { input ->
            Sheets.normalizeId(input) ?: return fail("Feuille des annonces invalide : $input")
        }
        val days = matchDays.text.toString().trim().toIntOrNull()?.takeIf { it in 1..30 }
            ?: return fail("Nombre de jours : entre 1 et 30")
        return Config(
            tvName = tvName.text.toString().trim().ifEmpty { "TV Club-house" },
            eventAlbums = albums.distinct(),
            sponsorsAlbum = sponsors,
            pricesSheet = prices,
            announcementsSheets = news.distinct(),
            preset = preset,
            matchDays = days,
            sponsorsCorner = corner,
        )
    }

    private fun fail(message: String): Config? {
        status.setTextColor(Color.parseColor("#F2B66B"))
        status.text = message
        return null
    }

    private fun save() {
        val config = readForm() ?: return
        Prefs(this).save(config)
        Repo.reload(this)
        finish()
    }

    private fun check() {
        val config = readForm() ?: return
        status.setTextColor(muted)
        status.text = "Vérification en cours…"
        lifecycleScope.launch {
            val lines = withContext(Dispatchers.IO) {
                val out = mutableListOf<String>()
                val tmp = File(cacheDir, "check")
                config.eventAlbums.forEach { id ->
                    out += "Album photos $id : " + albumStatus(AlbumCache(tmp, id, 1, 1))
                }
                if (config.sponsorsAlbum.isNotEmpty()) {
                    out += "Album sponsors : " + albumStatus(AlbumCache(tmp, config.sponsorsAlbum, 1, 1))
                }
                out += "Feuille des prix : " + sheetStatus(config.pricesSheet) { Sheets.parsePrices(it).sumOf { c -> c.items.size }.let { n -> "$n articles" } }
                if (config.announcementsSheets.isEmpty()) out += "Feuilles des annonces : aucune"
                config.announcementsSheets.forEachIndexed { i, id ->
                    out += "Feuille des annonces ${i + 1} : " + sheetStatus(id) { Sheets.parseAnnouncements(it).size.let { n -> "$n annonce(s) affichée(s)" } }
                }
                out
            }
            status.setTextColor(Color.WHITE)
            status.text = lines.joinToString("\n")
        }
    }

    private fun albumStatus(album: AlbumCache): String = try {
        val page = album.fetchPage()
        "OK · ${page.photos.size} image(s)" + (page.title?.let { " · « $it »" } ?: "")
    } catch (e: IOException) {
        "introuvable ou vide (${e.message})"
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
            setHintTextColor(Color.parseColor("#7D6E6F"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = font
            background = frame(panel, Color.parseColor("#33282A"))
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
        background = frame(if (primary) red else panel, if (primary) Color.parseColor("#A3172C") else Color.parseColor("#4A3D3E"))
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
