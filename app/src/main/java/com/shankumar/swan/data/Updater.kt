package com.shankumar.swan.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.shankumar.swan.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val version: String,      // "2.2.0"
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val size: Long,
)

/**
 * Self-updates from this app's GitHub releases: the latest release's tag is compared with
 * the installed version, and its attached .apk is downloaded and handed to Android's installer.
 */
object Updater {
    private const val REPO = "shankumar7/Swan"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases"

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** The newer release, or null when this is already the latest version. */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(LATEST)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Swan-Android/$currentVersion")
            .build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return@withContext null // no releases published yet
            if (r.code == 403 || r.code == 429) throw IOException("GitHub is rate-limiting update checks. Try again later.")
            if (!r.isSuccessful) throw IOException("GitHub returned ${r.code}")
            val json = JSONObject(r.body?.string().orEmpty())
            val version = json.optString("tag_name").trim().removePrefix("v").removePrefix("V")
            if (version.isEmpty() || !isNewer(version, currentVersion)) return@withContext null
            val assets = json.optJSONArray("assets")
            val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                ?: return@withContext null // a release without an APK can't be installed
            val url = apk.getString("browser_download_url")
            if (!isGitHubUrl(url)) return@withContext null
            UpdateInfo(
                version = version,
                notes = json.optString("body").trim(),
                apkUrl = url,
                apkName = apk.getString("name"),
                size = apk.optLong("size"),
            )
        }
    }

    /** Downloads the APK into the app's cache, reusing a finished earlier download. */
    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Drop APKs of other versions so the cache doesn't grow.
        dir.listFiles()?.filter { it.name != "Swan-${info.version}.apk" }?.forEach { it.delete() }
        val target = File(dir, "Swan-${info.version}.apk")
        if (target.exists() && info.size > 0 && target.length() == info.size) return@withContext target

        val part = File(dir, target.name + ".part")
        val req = Request.Builder().url(info.apkUrl).header("User-Agent", "Swan-Android/$currentVersion").build()
        http.newCall(req).execute().use { r ->
            // GitHub redirects release downloads to its own storage host; nothing else is accepted.
            if (!isGitHubUrl(r.request.url.toString())) throw IOException("The download was redirected somewhere unexpected")
            if (!r.isSuccessful) throw IOException("Download failed (HTTP ${r.code})")
            val body = r.body ?: throw IOException("Empty download")
            val total = body.contentLength().takeIf { it > 0 } ?: info.size
            part.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != last) { last = pct; onProgress(pct / 100f) }
                        }
                    }
                }
            }
        }
        if (info.size > 0 && part.length() != info.size) {
            part.delete()
            throw IOException("The download was incomplete. Try again.")
        }
        try {
            verify(context, part, info.version)
        } catch (e: IOException) {
            part.delete()
            throw e
        }
        if (!part.renameTo(target)) throw IOException("Couldn't save the update")
        target
    }

    /** Android requires the user to allow "Install unknown apps" for Swan once. */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun isGitHubUrl(url: String): Boolean {
        val u = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        val host = u.host?.lowercase() ?: return false
        return u.scheme == "https" && (host == "github.com" || host.endsWith(".githubusercontent.com"))
    }

    /**
     * Only hand the installer an APK that is Swan itself, a newer version, and signed with the
     * same key as the installed app. Android enforces the key too; checking first gives a clear error.
     */
    @Suppress("DEPRECATION")
    private fun verify(context: Context, apk: File, expectedVersion: String) {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archive = pm.getPackageArchiveInfo(apk.path, flags) ?: throw IOException("The download isn't a valid app")
        if (archive.packageName != context.packageName) throw IOException("The download isn't Swan")
        val installed = pm.getPackageInfo(context.packageName, flags)
        if (archive.longVersionCode <= installed.longVersionCode) throw IOException("The download isn't newer than this version")
        fun certs(info: android.content.pm.PackageInfo): Set<String> =
            info.signingInfo?.let { si ->
                (if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory)
                    ?.map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }
            }.orEmpty().toSet()
        val mine = certs(installed)
        val theirs = certs(archive)
        if (mine.isEmpty() || theirs.isEmpty() || mine.intersect(theirs).isEmpty()) {
            throw IOException("This update isn't signed with Swan's key, so it was not installed")
        }
        if (archive.versionName != null && isNewer(expectedVersion, archive.versionName!!)) {
            throw IOException("The download's version doesn't match release $expectedVersion")
        }
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            throw IOException("No installer found on this device")
        }
    }

    fun openReleasesPage(context: Context) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Compares dotted versions numerically: 2.10.0 > 2.9.3. Pre-release suffixes are ignored. */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
