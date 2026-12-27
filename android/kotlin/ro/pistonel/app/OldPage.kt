package ro.pistonel.app

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Until version 1.26 the screens were a page in a WebView, and the theme, the language, the guide and what AIDA said were kept by that page.
 * They are read from there once, at the first start of version 2; the cars and the documents were always in the app's own file.
 */
class OldPage(private val activity: MainActivity) {
    private var web: WebView? = null
    private val hand = Handler(Looper.getMainLooper())
    private var done: (() -> Unit)? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun read(then: () -> Unit) {
        done = then
        hand.postDelayed({ end(null) }, 4000) // The app opens anyway, and tries again at the next start.
        try {
            web = WebView(activity).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                webViewClient = Client()
                loadUrl("https://$HOST/index.html")
            }
        } catch (e: RuntimeException) {
            Log.w("Pistonel", "Fără WebView", e)
            end(null)
        }
    }

    private fun end(found: JSONObject?) {
        val then = done ?: return
        done = null
        hand.removeCallbacksAndMessages(null)
        if (found != null) keep(activity, found)
        web?.destroy()
        web = null
        then()
    }

    private inner class Client : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
            WebResourceResponse("text/html", "UTF-8", ByteArrayInputStream("<!DOCTYPE html><title>Pistonel</title>".toByteArray()))

        override fun onPageFinished(view: WebView, url: String) = view.evaluateJavascript("JSON.stringify(Object.assign({}, localStorage))") {
            val found = try {
                JSONObject(JSONTokener(it ?: "").nextValue() as? String ?: "")
            } catch (e: JSONException) {
                null
            }
            end(found)
        }
    }

    companion object {
        private const val MOVED = "mutat"
        private const val HOST = "appassets.androidplatform.net" // Reserved by Google for content that an app serves to itself.

        /** Only where version 1 has been used. */
        fun isLeft(activity: MainActivity): Boolean = !activity.store.getBoolean(MOVED, false) && File(activity.dataDir, "app_webview").exists()

        fun keep(activity: MainActivity, found: JSONObject) {
            val to = activity.store.edit()
            for (key in listOf("tema", "ghid", "aida")) if (found.has(key) && !activity.store.contains(key)) to.putString(key, found.getString(key))
            to.putBoolean(MOVED, true).apply()
            // Without a choice the language goes on following the phone, though version 1 wrote the one it had found.
            found.optString("limba").let { if (it.isNotEmpty()) Lang.set(activity, it) else Lang.follow(activity) }
        }
    }
}
