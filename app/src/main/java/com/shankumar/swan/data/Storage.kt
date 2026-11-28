package com.shankumar.swan.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException

/** Saves media into the shared gallery: Pictures/Swan and Movies/Swan. No storage permission needed. */
object Downloader {
    const val FOLDER = "Swan"

    suspend fun save(context: Context, item: MediaItem, onProgress: (Float) -> Unit): Uri = withContext(Dispatchers.IO) {
        if (!Instagram.isCdnUrl(item.url)) throw IOException("Refusing to download from an unexpected address")
        val isVideo = item.kind == MediaKind.VIDEO
        val resolver = context.contentResolver
        val collection = if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                         else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH,
                (if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/$FOLDER")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("Couldn't create the file")
        try {
            // The CDN client sends no cookies, so downloads never involve the account.
            Instagram.cdn.newCall(Request.Builder().url(item.url).build()).execute().use { r ->
                if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                val body = r.body ?: throw IOException("Empty response")
                val total = body.contentLength()
                resolver.openOutputStream(uri)?.use { out ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var lastReported = -1
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                if (pct != lastReported) { lastReported = pct; onProgress(pct / 100f) }
                            }
                        }
                    }
                } ?: throw IOException("Couldn't open the file")
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Throwable) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}

/** Recently fetched links, newest first. */
object Recents {
    private const val KEY = "recents"
    private fun prefs(c: Context) = c.getSharedPreferences("swan", Context.MODE_PRIVATE)

    fun load(c: Context): List<String> = runCatching {
        val arr = JSONArray(prefs(c).getString(KEY, "[]"))
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    fun add(c: Context, link: String): List<String> {
        val list = (listOf(link) + load(c).filter { it != link }).take(8)
        prefs(c).edit().putString(KEY, JSONArray(list).toString()).apply()
        return list
    }

    fun clear(c: Context) = prefs(c).edit().remove(KEY).apply()
}
