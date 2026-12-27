package ro.pistonel.app

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Reads the registration certificate on the phone; the photo is not sent anywhere. The reader is Tesseract, which comes as a program for browsers,
 * so it runs in a page that is never shown. One reading at a time.
 */
class TalonReader(private val activity: Activity) {
    private class Answer(val text: String, val words: List<JSONArray>)

    private val line = Executors.newSingleThreadExecutor()
    private val waiting = ConcurrentHashMap<Int, Pair<CountDownLatch, Array<String?>>>()
    private val ready = CountDownLatch(1)
    private var web: WebView? = null
    @Volatile private var photo: File? = null
    private var count = 0

    /** All the fields of the certificate, in the order of [Talon.FIELDS], or null when the photo could not be read. The answer comes on the main thread. */
    fun fields(file: File, done: (List<String>?) -> Unit) = run(done) {
        val a = look(file, "11")
        val b = look(file, "6")
        // Two readings, one for scattered words and one for whole lines; each field takes the first that found it.
        val (scattered, whole) = listOf(a, b).map { Talon.parse(it.text) }
        whole.mapIndexed { i, x -> x.ifEmpty { scattered[i] } }.dropLast(1) + cert(file, a, b)
    }

    /** Only the certificate's number, "" when it is not sure. */
    fun certificate(file: File, done: (String?) -> Unit) = run(done) { cert(file, look(file, "11"), look(file, "6")) }

    fun close() {
        line.shutdownNow()
        web?.destroy()
        web = null
    }

    private fun <T> run(done: (T?) -> Unit, work: () -> T) = line.execute {
        val answer = try {
            work()
        } catch (e: Exception) {
            Log.w("Pistonel", "Talonul nu a fost citit", e)
            null
        }
        activity.runOnUiThread { if (!activity.isDestroyed) done(answer) }
    }

    /** The number is small and stands on a printed pattern, so two readings have to agree on it; until they do, its row is read enlarged. */
    private fun cert(file: File, a: Answer, b: Answer): String {
        val votes = HashMap<String, Int>()
        fun agreed(text: String): String? {
            val v = Talon.certIn(text)
            if (v.isEmpty()) return null
            votes[v] = (votes[v] ?: 0) + 1
            return v.takeIf { votes.getValue(it) > 1 }
        }
        agreed(a.text)?.let { return it }
        agreed(b.text)?.let { return it }
        val label = a.words.filter { LABEL.containsMatchIn(Talon.plain(it.getString(0))) }
        if (label.isEmpty()) return ""
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, size)
        val top = label.minOf { it.getDouble(2) }
        val tall = label.maxOf { it.getDouble(3) } - top
        val left = label.minOf { it.getDouble(1) }
        for ((zoom, mode, room) in listOf(Triple(3, "6", 1.0), Triple(2, "6", 1.0), Triple(3, "6", .3), Triple(2, "7", .6), Triple(3, "7", .6))) {
            val y = maxOf(0.0, top - tall * (room + .4))
            val crop = listOf(left, y, minOf(size.outWidth - left, tall * 22), minOf(size.outHeight - y, tall * (1.4 + 2 * room)), zoom)
            agreed(look(file, mode, JSONArray(crop)).text)?.let { return it }
        }
        return "" // Better asked for than wrong.
    }

    private fun look(file: File, mode: String, crop: JSONArray? = null): Answer {
        photo = file
        val id = ++count
        val slot = CountDownLatch(1) to arrayOfNulls<String>(1)
        waiting[id] = slot
        activity.runOnUiThread { open() }
        if (!ready.await(30, TimeUnit.SECONDS)) throw IOException("Cititorul nu a pornit")
        activity.runOnUiThread { web?.evaluateJavascript("look($id, '/poza/${Uri.encode(file.name)}', '$mode', $crop)", null) }
        val done = slot.first.await(120, TimeUnit.SECONDS)
        waiting.remove(id)
        if (!done) throw IOException("Citirea a durat prea mult")
        val answer = JSONObject(slot.second[0] ?: "{}")
        if (answer.has("error")) throw IOException(answer.getString("error"))
        val words = answer.getJSONArray("words")
        return Answer(answer.getString("text"), (0 until words.length()).map { words.getJSONArray(it) })
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun open() {
        if (web != null || activity.isDestroyed) return
        web = WebView(activity).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            addJavascriptInterface(Ear(), "Cititor")
            webViewClient = Client()
            loadUrl("https://$HOST/ocr/citire.html")
        }
    }

    private inner class Ear {
        @JavascriptInterface
        fun said(id: Int, answer: String) {
            val slot = waiting[id] ?: return
            slot.second[0] = answer
            slot.first.countDown()
        }
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

        override fun onPageFinished(view: WebView, url: String) = ready.countDown()

        /** Everything comes from the app; nothing is asked from the internet. */
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if (request.url.scheme == "blob" || request.url.scheme == "data") return null // Made by the page itself.
            val path = request.url.path ?: ""
            val mine = request.url.host == HOST
            try {
                val file = photo
                if (mine && file != null && path == "/poza/${file.name}") return WebResourceResponse("image/jpeg", null, file.inputStream())
                if (mine && PART.matches(path)) {
                    val mime = if (path.endsWith(".html")) "text/html" else if (path.endsWith(".js")) "text/javascript" else "application/octet-stream"
                    return WebResourceResponse(mime, if (path.endsWith(".bin")) null else "UTF-8", activity.assets.open(path.substring(1)))
                }
            } catch (e: IOException) {
                Log.w("Pistonel", "Lipsește $path")
            }
            return WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null, ByteArrayInputStream(ByteArray(0)))
        }
    }

    companion object {
        /** Reserved by Google for content that an app serves to itself. */
        const val HOST = "appassets.androidplatform.net"
        private val PART = Regex("/ocr/[a-z]+\\.(html|js|bin)")
        private val LABEL = Regex("^(N.{1,3}M.{0,2}RUL|CER.{3,}UL)")
    }
}
