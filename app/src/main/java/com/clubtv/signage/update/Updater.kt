package com.clubtv.signage.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import com.clubtv.signage.Prefs
import com.clubtv.signage.net.Http
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Date
import java.util.Locale

/**
 * Self-update from GitHub releases (SPEC 11). The TV reads the latest release of the repository set in its settings
 * (pre-releases and drafts are ignored by GitHub's "latest"), and when it is newer than the installed version it
 * downloads the release's `.apk` and hands it to Android's installer. Android itself refuses an APK that is not
 * signed with the same key as the installed app.
 *
 * Checks run shortly after the app starts, then every night at [CHECK_AT].
 */
object Updater {

    private const val TAG = "Updater"
    private val CHECK_AT: LocalTime = LocalTime.of(4, 0)
    private const val FIRST_CHECK_DELAY_MS = 2 * 60 * 1000L
    private const val API_MAX_BYTES = 1024 * 1024
    private const val APK_MAX_BYTES = 64 * 1024 * 1024
    private const val STATUS_PREFS = "club_tv_update"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    data class Release(val tag: String, val version: List<Int>, val apkUrl: String, val apkName: String)

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        scope.launch {
            delay(FIRST_CHECK_DELAY_MS)
            while (true) {
                check(app)
                delay(untilNextCheck())
            }
        }
    }

    private fun untilNextCheck(): Long {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(CHECK_AT)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }

    /** One check: newer release → download → install. Every outcome is recorded for the settings screen. */
    fun check(context: Context) {
        val repo = Prefs(context).load().updateRepo
        if (repo.isBlank()) return record(context, "désactivées (aucun dépôt)")
        try {
            val release = latest(repo)
            val installed = installedVersion(context)
            if (compare(release.version, parseVersion(installed) ?: emptyList()) <= 0) {
                return record(context, "à jour (dernière publication ${release.tag})")
            }
            if (!context.packageManager.canRequestPackageInstalls()) {
                return record(context, "${release.tag} disponible, mais l’installation d’applis inconnues n’est pas autorisée pour Club TV")
            }
            val apk = download(context, release)
            verify(context, apk)
            install(context, apk)
            record(context, "installation de ${release.tag} lancée")
        } catch (e: IOException) {
            Log.w(TAG, "update check failed", e)
            record(context, "échec : ${e.message}")
        } catch (e: RuntimeException) {
            Log.w(TAG, "update failed", e)
            record(context, "échec : ${e.message}")
        }
    }

    // ------------------------------------------------------------ GitHub

    /** `owner/repo` from `owner/repo`, `github.com/owner/repo` or a full link (with or without `.git`). */
    fun normalizeRepo(input: String): String? {
        val text = input.trim().removeSuffix("/").removeSuffix(".git")
        if (text.isEmpty()) return ""
        val path = Regex("github\\.com/([^/]+/[^/?#]+)").find(text)?.groupValues?.get(1) ?: text
        return path.takeIf { Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$").matches(it) }
    }

    private fun latest(repo: String): Release {
        val json = try {
            String(Http.get("https://api.github.com/repos/$repo/releases/latest", "application/vnd.github+json", API_MAX_BYTES), Charsets.UTF_8)
        } catch (e: Http.StatusException) {
            throw IOException(if (e.code == 404) "aucune publication trouvée dans $repo" else "GitHub a répondu ${e.code}")
        }
        val o = JSONObject(json)
        val tag = o.getString("tag_name")
        val version = parseVersion(tag) ?: throw IOException("numéro de version illisible : $tag")
        val assets = o.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.getString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                return Release(tag, version, asset.getString("browser_download_url"), name)
            }
        }
        throw IOException("la publication $tag ne contient pas de fichier .apk")
    }

    /** "v0.2.1" or "0.2.1" → [0, 2, 1]. */
    fun parseVersion(text: String): List<Int>? =
        Regex("(\\d+(?:\\.\\d+)*)").find(text)?.groupValues?.get(1)?.split('.')?.map { it.toInt() }

    private fun compare(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d
        }
        return 0
    }

    // ------------------------------------------------------------ download, check, install

    private fun download(context: Context, release: Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "club-tv-${release.tag}.apk")
        file.writeBytes(Http.get(release.apkUrl, "application/octet-stream", APK_MAX_BYTES))
        return file
    }

    /** Same app, newer build. The signature itself is checked by Android when installing. */
    private fun verify(context: Context, apk: File) {
        val pm = context.packageManager
        val archive = pm.getPackageArchiveInfo(apk.path, 0) ?: throw IOException("le fichier téléchargé n’est pas une application valide")
        if (archive.packageName != context.packageName) throw IOException("le fichier téléchargé est une autre application (${archive.packageName})")
        val current = pm.getPackageInfo(context.packageName, 0)
        if (versionCode(archive) <= versionCode(current)) {
            throw IOException("la version ${archive.versionName} n’est pas plus récente que ${current.versionName} (versionCode)")
        }
    }

    private fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            // Android 12+: no confirmation when the app updates itself and installed the previous version itself.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("club-tv.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, UpdateReceiver::class.java).setAction(UpdateReceiver.ACTION_STATUS)
            val pending = PendingIntent.getBroadcast(
                context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pending.intentSender)
        }
    }

    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    fun installedVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    // ------------------------------------------------------------ status for the settings screen

    fun record(context: Context, message: String) {
        val time = SimpleDateFormat("dd/MM HH:mm", Locale.FRENCH).format(Date())
        Log.i(TAG, message)
        context.getSharedPreferences(STATUS_PREFS, Context.MODE_PRIVATE).edit().putString("last", "$time · $message").apply()
    }

    fun lastStatus(context: Context): String? =
        context.getSharedPreferences(STATUS_PREFS, Context.MODE_PRIVATE).getString("last", null)
}
