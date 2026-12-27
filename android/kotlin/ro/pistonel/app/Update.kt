package ro.pistonel.app

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestOutputStream
import java.security.MessageDigest

/** Finds a newer version among the releases on GitHub and brings its file. Android itself checks the signature and installs it. */
object Update {
    var latest = "https://api.github.com/repos/BarracudaGDU/Pistonel/releases/latest" // The tests put another one here.
    var files = "https://github.com/BarracudaGDU/Pistonel/releases/download/"
    private const val LARGEST = 60L shl 20
    private val VERSION = Regex("\\d{1,4}(\\.\\d{1,4}){1,3}")

    /** The newer version found by the last search. */
    class Newer(val version: String, val size: Long, val notes: String, val ready: Boolean)

    private fun prefs(context: Context) = context.getSharedPreferences("versiune", Context.MODE_PRIVATE)

    fun folder(context: Context) = File(context.cacheDir, "versiune").apply { mkdirs() }

    fun installed(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (e: PackageManager.NameNotFoundException) {
        ""
    }

    fun isNewer(version: String, than: String): Boolean {
        if (!VERSION.matches(version) || !VERSION.matches(than)) return false
        val a = version.split(".").map { it.toInt() }
        val b = than.split(".").map { it.toInt() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun known(context: Context): JSONObject? = try {
        JSONObject(prefs(context).getString("found", null) ?: "{}").takeIf { isNewer(it.optString("version"), installed(context)) }
    } catch (e: JSONException) {
        null
    }

    /** Null when the phone has the latest one. After an update the downloaded file is no longer needed. */
    fun newer(context: Context): Newer? {
        val found = known(context)
        if (found == null) {
            clean(context)
            return null
        }
        return Newer(found.optString("version"), found.optLong("size"), found.optString("notes"), file(context, found).exists())
    }

    /** Asks GitHub for the latest release. Nothing about the phone or the cars is in the question. */
    @Throws(IOException::class, JSONException::class)
    fun search(context: Context) {
        val out = ByteArrayOutputStream()
        val line = open(latest)
        try {
            copy(line.inputStream, out, 1L shl 20, null)
        } finally {
            line.disconnect()
        }
        val release = JSONObject(String(out.toByteArray(), Charsets.UTF_8))
        val found = JSONObject()
        val version = release.getString("tag_name").removePrefix("v")
        val assets = release.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val url = asset.getString("browser_download_url")
            if (!VERSION.matches(version) || !url.startsWith(files) || !url.endsWith(".apk")) continue
            found.put("version", version).put("url", url).put("size", asset.getLong("size"))
                .put("notes", release.optString("body")).put("digest", asset.optString("digest"))
            break
        }
        prefs(context).edit().putString("found", found.toString()).apply()
    }

    /** The file of the newer version, downloaded now or before; it is given only when it is whole and is this app. */
    @Throws(IOException::class, JSONException::class)
    fun fetch(context: Context, progress: (Long) -> Unit): File {
        val found = known(context) ?: throw IOException("Nicio versiune mai nouă")
        val file = file(context, found)
        if (file.exists()) return file
        clean(context)
        val part = File(folder(context), "descarcare.part")
        try {
            val hash = MessageDigest.getInstance("SHA-256")
            val line = open(found.getString("url"))
            try {
                part.outputStream().use { copy(line.inputStream, DigestOutputStream(it, hash), LARGEST, progress) }
            } finally {
                line.disconnect()
            }
            val digest = "sha256:" + hash.digest().joinToString("") { "%02x".format(it) }
            if (part.length() != found.getLong("size") || digest != found.getString("digest")) throw IOException("Fișierul nu e întreg")
            if (!isThisApp(context, part)) throw IOException("Fișierul nu e Pistonel")
            if (!part.renameTo(file)) throw IOException("Fișierul nu a putut fi pus la loc")
            return file
        } finally {
            part.delete()
        }
    }

    private fun isThisApp(context: Context, apk: File) =
        context.packageManager.getPackageArchiveInfo(apk.path, 0)?.packageName == context.packageName

    private fun file(context: Context, found: JSONObject) = File(folder(context), "Pistonel-${found.getString("version")}.apk")

    private fun clean(context: Context) {
        folder(context).listFiles()?.forEach { it.delete() }
    }

    private fun open(url: String): HttpURLConnection {
        val line = URL(url).openConnection() as HttpURLConnection
        line.connectTimeout = 15000
        line.readTimeout = 20000
        line.useCaches = false
        line.setRequestProperty("User-Agent", "Pistonel") // GitHub wants a name; the default one would tell the phone's model.
        if (line.responseCode != 200) {
            line.disconnect()
            throw IOException("Răspuns ${line.responseCode}")
        }
        return line
    }

    private fun copy(from: InputStream, to: OutputStream, most: Long, progress: ((Long) -> Unit)?) {
        val block = ByteArray(32768)
        var all = 0L
        var told = 0L
        while (true) {
            val n = from.read(block)
            if (n <= 0) return
            all += n
            if (all > most) throw IOException("Prea mare")
            to.write(block, 0, n)
            if (progress != null && all - told > 100000) {
                told = all
                progress(all)
            }
        }
    }
}
