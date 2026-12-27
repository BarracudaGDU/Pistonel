package ro.pistonel.app

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.HorizontalScrollView
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.text.Normalizer
import java.time.DateTimeException
import java.time.LocalDate

/**
 * The official sites, in a panel over the page. They ask for a code against robots, which only the person can read. The app fills in the rest,
 * then proposes the date it sees. A site is shown as it is, without any way back into the app: only the text on its screen is read.
 */
class SiteLayer(private val app: Shell) : Pile() {
    private val host get() = app.host
    private val shade = View(context)
    private val pop = col()
    private var car: Car? = null
    private var list = ROUND
    private var i = 0
    private var before: Set<LocalDate>? = null // The dates that were on the page before the search.
    private var found: LocalDate? = null
    private var day: LocalDate? = null // What will be saved.
    private var cert = ""
    private var went = false
    private var asks = 0
    private var mute = 0 // How many times in a row the site gave no text: an engine too old for it shows an empty page.
    private var reading: Car? = null
    private val tried = HashSet<String>()
    private var web: WebView? = null
    private var hole = Pile()
    private var keys: View? = null
    private var foot: View? = null
    private var said = Txt("", Look.t(13), LINE)
    private var date = Txt("", Look.t(16), lines = 1)
    private var ok: View? = null
    private val ask = Runnable { look() }
    private val slow = Runnable { failed() }
    private val probe by lazy { context.assets.open("site/completare.js").bufferedReader().use { it.readText() } }
    val isOpen: Boolean get() = car != null

    init {
        visibility = INVISIBLE
        add(shade, FILL, FILL)
        add(pop, FILL, FILL)
        shade.isClickable = true
        pop.isClickable = true
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean = isOpen && super.dispatchTouchEvent(e)

    override fun onMeasure(w: Int, h: Int) {
        // Above the keyboard there is room only for the site and the data to put in it.
        foot?.visibility = if (MeasureSpec.getSize(h) < 520.dp) GONE else VISIBLE
        super.onMeasure(w, h)
    }

    /** One document, or all of them in turn. */
    fun start(c: Car, list: List<Int>) {
        if (app.moving) return
        Kit.buzz(app)
        this.list = list
        if (2 in list) certOf(c)
        val fresh = car == null
        car = c
        if (fresh) rise()
        go(list[0], fresh)
    }

    private fun rise() {
        visibility = VISIBLE
        shade.setBackgroundColor(Look.c("1c222e/.5", "0e1815/.6"))
        pop.background = Face(
            30, 30, 0, 0,
            Look.s("bg edf1e8; in 1.5 ffffff; sh 0 -16 44 263046/.24", "bg 33423e; rad 110% 170 50% 0 bee2ce/.12 bee2ce/0; in 1 d2e6e1/.34; sh 0 -18 50 000/.4"),
        )
        (pop.layoutParams as MarginLayoutParams).topMargin = app.cut + 18.dp
        pop.requestLayout()
        if (!Kit.lively) return
        shade.alpha = 0f
        shade.animate().alpha(1f).setDuration(320).start()
        pop.translationY = Kit.tall.dpf
        pop.animate().translationY(0f).setDuration(480).setInterpolator(Kit.OUT).withEndAction(null).start()
    }

    private fun go(next: Int, first: Boolean = false) {
        val c = car ?: return
        val n = list.indexOf(next)
        close()
        removeCallbacks(ask)
        removeCallbacks(slow)
        if (n < 0) return end()
        i = next
        before = null
        found = null
        cert = ""
        went = false
        asks = 0
        mute = 0
        day = c.docs[i].end
        build(c, n)
        postDelayed({
            if (car !== c || i != next) return@postDelayed
            if (i == 1 && host.store.getString("aida", "") == "tab") return@postDelayed refused()
            open(LINKS[i])
            postDelayed(slow, 25000)
        }, if (Kit.lively && first) 520 else 60)
    }

    private fun build(c: Car, n: Int) = pop.run {
        removeAllViews()
        add(row {
            pad(22, 16, 14, 14)
            add(col {
                add(Txt(tr("{0} la {1}", tr(DOCS[i]), SITES[i]), Look.t(17, 600, gap = -.02f), lines = 1))
                add(Txt(if (list.size > 1) tr("{0} din {1}", n + 1, list.size) else c.name, Look.t(13, tone = Look.muted), lines = 1), top = 2)
            }, 0, right = 8, share = 1f)
            if (list.size > 1) add(button(tr(if (n + 1 < list.size) "Sari" else "Gata"), null, null, Look.ink) { go(list.getOrElse(n + 1) { -1 }) }.pad(14, 0), WRAP, 44, right = 8)
            add(roundButton("close", tr("Închide site-ul"), 46, 20, ring(99), Look.ink) { end() }, 46, 46)
        })
        hole = add(pile { background = ring(22) }, FILL, 0, 10, 0, 10, share = 1f)
        hole.say(tr("Deschid site-ul {0}…", SITES[i]))
        val data = dataOf(c, i)
        keys = if (data.isEmpty()) null else add(chips(data), FILL, WRAP, top = 12, bottom = 2)
        said = Txt(tr("Completez eu datele mașinii."), Look.t(13), LINE).apply { accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }
        date = Txt("", Look.t(16), lines = 1)
        foot = add(col {
            pad(20, 14, 20, 20)
            add(said.apply { minHeight = 36.dp }, bottom = 12)
            add(row {
                add(row {
                    pad(14, 0)
                    background = ring(18)
                    add(date, 0, right = 6, share = 1f)
                    add(Sign("day", 19, Look.ink))
                }.press(.985f) { pickDay(day ?: Day.today, null) { choose(it) } }.named(tr("Valabil până pe")), 0, 52, right = 10, share = 1f)
                ok = add(mainButton(tr("Confirmă")) { confirm() }, 0, 52, share = 1f)
            })
        })
        choose(day)
    }

    private fun ring(radius: Number) = Face(radius, Look.s("bg ffffff; line 1 cfd5de", "bg 34433f; line 1 4e5f5b"))

    private fun chips(data: List<Pair<String, String>>) = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        clipChildren = false
        val narrow = Kit.wide <= 380
        pad(if (narrow) 10 else 14, 0)
        addView(row {
            data.forEachIndexed { q, (kind, value) ->
                val small = Look.t(12, tone = Look.muted)
                val ink = Look.t(if (narrow) 12.5 else 13, 600)
                add(pile {
                    background = ring(16)
                    pad(if (narrow) 10 else 14, 0)
                    add(Txt("", ink, lines = 1).say("", tr(NAMED.getValue(kind)) + "  " to small, value to ink), WRAP, WRAP, at = Gravity.CENTER_VERTICAL)
                    contentDescription = "${tr(NAMED.getValue(kind))} $value"
                }.press { put(value) }, WRAP, 44, left = if (q > 0) (if (narrow) 6 else 8) else 0)
            }
        }, WRAP, WRAP)
    }

    /** What the place of the site says when the site is not in it. */
    private fun Pile.say(text: String, vararg buttons: View) {
        removeAllViews()
        add(col {
            gravity = Gravity.CENTER_HORIZONTAL
            pad(24)
            add(Txt(text, Look.t(14, tone = Look.muted)).centred().apply { maxWidth = 270.dp }, WRAP)
            buttons.forEachIndexed { q, b -> add(b, WRAP, if (q == buttons.size - 1) 50 else 46, top = 14) }
        }, FILL, WRAP, at = MIDDLE)
    }

    private fun tell(text: String, date: Boolean = false) {
        if (said.text.toString() == text) return
        said.typeface = Kit.font(if (date) 600 else 450)
        said.say(text)
    }

    private fun choose(value: LocalDate?) {
        day = value
        date.setTextColor(if (value == null) Look.muted else Look.ink)
        date.say(value?.let(Say::full) ?: tr("Valabil până pe"))
        ok?.isEnabled = value != null
        ok?.alpha = if (value != null) 1f else .5f
    }

    // ---------------------------------------------------------------- the certificate's number

    /** The certificate's number, read meanwhile from the saved photo; the form takes it at the next look. */
    private fun certOf(c: Car) {
        if (reading === c || c.fact(CERT).isNotEmpty()) return
        val p = c.photos.lastOrNull { it.cat == "Talon" && !it.pdf && it.file != null && it.src !in tried }
        val file = Files.photo(host, p?.file)
        if (p == null || file == null) return
        reading = c
        tried += p.src!!
        host.reader.fields(Uri.fromFile(file)) { all ->
            if (reading === c) reading = null
            val v = all.values.last()
            if (all.trouble in listOf(Trouble.MEMORY, Trouble.FAILED)) {
                tried -= p.src
                return@fields
            }
            if (v.isEmpty() || c.fact(CERT).isNotEmpty()) return@fields certOf(c)
            if (c !in app.garage.cars) return@fields
            c.setFact(CERT, v)
            app.save()
            val old = keys
            if (car === c && i == 2 && old != null) {
                val at = pop.indexOfChild(old)
                pop.removeView(old)
                keys = pop.add(chips(dataOf(c, 2)), FILL, WRAP, top = 12, bottom = 2, index = at)
            }
        }
    }

    // ---------------------------------------------------------------- the site

    @SuppressLint("SetJavaScriptEnabled")
    private fun open(url: String) {
        val view = try {
            WebView(host)
        } catch (e: RuntimeException) { // The phone is just updating its browser engine.
            android.util.Log.w("Pistonel", "Fără WebView", e)
            return failed()
        }
        web = view
        view.settings.run {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            useWideViewPort = true // The older sites are made for a computer's screen: shown whole, then enlarged by hand.
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true) // The code against robots needs them.
        view.rounded(22)
        view.visibility = INVISIBLE
        view.webChromeClient = WebChromeClient()
        view.webViewClient = Client()
        hole.add(view, FILL, FILL)
        view.loadUrl(url)
    }

    private fun close() {
        val old = web ?: return
        web = null
        (old.parent as? ViewGroup)?.removeView(old)
        old.stopLoading()
        old.destroy()
    }

    /** Runs the app's script in the site and takes its answer. */
    private fun run(o: JSONObject) {
        val asked = web ?: return
        asked.evaluateJavascript("($probe)($o)") { if (asked === web && it != null) heard(it) }
    }

    private fun look() {
        removeCallbacks(ask)
        val c = car ?: return
        if (hasWindowFocus() && ++mute > MUTE) return failed()
        val data = JSONArray(dataOf(c, i).map { JSONArray(listOf(it.first, it.second)) })
        run(JSONObject().put("data", data).put("one", i == 0).put("go", if (i == 1 && !went) "polite-rca" else ""))
        postDelayed(ask, 1200)
    }

    /** The person touches a field the app did not recognise, then one of the data under the site. */
    private fun put(value: String) {
        run(JSONObject().put("put", value))
        Kit.buzz(this)
    }

    /** A site that did not open, or does not want to be shown inside an app, is read in the browser. */
    private fun stop(text: String, again: Boolean, browser: String) {
        removeCallbacks(ask)
        removeCallbacks(slow)
        close()
        pop.removeView(keys)
        keys = null
        val out = button(browser, null, Face(25, Look.s("lin 180 3a4352 20262f", "bg d0e4df")), Look.c("ffffff", "25312e")) { tab() }.pad(24, 0)
        val retry = button(tr("Încearcă din nou"), null, Face(20, "bg " + Look.s("eceff4", "425751")), Look.ink) { go(i) }.pad(20, 0)
        if (again) hole.say(text, retry, out) else hole.say(text, out)
        tell(tr("După ce vezi data pe site, întoarce-te și alege-o aici."))
    }

    private fun failed() {
        if (car != null) stop(tr("Site-ul {0} nu s-a deschis. Verifică internetul sau încearcă mai târziu.", SITES[i]), true, tr("Deschide în browser"))
    }

    /** In a tab of the browser over the app, where the app cannot write: the first of the data is copied, ready to paste. */
    private fun tab() = host.openSite(if (i == 1) RCA else LINKS[i], car?.let { dataOf(it, i).firstOrNull()?.second } ?: "")

    /** AIDA may refuse to be shown and filled in by an app. Its form opens then in a tab, and from the next time straight there. */
    private fun refused() {
        val c = car ?: return
        val first = dataOf(c, i).firstOrNull()
        val copied = if (first == null) "" else tr(
            if (first.first == "plate") "Am copiat numărul {0}: ține apăsat pe câmp și alege „Lipește”." else "Am copiat seria {0}: ține apăsat pe câmp și alege „Lipește”.", first.second,
        )
        stop(tr("{0} nu acceptă completarea din aplicații, așa că pagina se deschide peste Pistonel. {1}", SITES[i], copied), false, tr("Deschide pagina din nou"))
        if (i == 1) host.store.edit().putString("aida", "tab").apply()
        tab()
    }

    private fun heard(answer: String) {
        val c = car ?: return
        val q = try {
            JSONObject(JSONTokener(answer).nextValue() as? String ?: return)
        } catch (e: JSONException) {
            return // The site was changing its page.
        }
        if (q.optBoolean("went")) {
            went = true
            mute = 0
        }
        if (!q.has("text")) return
        val text = q.optString("text")
        if (text.isNotBlank()) mute = 0
        val form = q.optBoolean("form")
        if (!form && NO.containsMatchIn(text)) return refused()
        if (form && before == null) before = SiteText.dates(text).map { it.day }.toSet()
        bare(q.optString("cert")).let { if (Regex("[A-Z0-9]{5,14}").matches(it)) cert = it }
        val filled = q.optInt("filled") > 0
        if (found == null && (filled || (q.optInt("fields") > 0 && ++asks > 2))) tell(
            when {
                !filled -> tr("Atinge câmpul gol de pe site, apoi una dintre datele de mai sus.")
                i == 2 && cert.isEmpty() && reading === c -> tr("Citesc numărul certificatului din poza talonului…")
                i == 2 && cert.isEmpty() -> tr("Scrie numărul certificatului, de jos de pe talon, și codul. Numărul îl țin minte.")
                i == 1 -> tr("Am completat numărul mașinii. Bifează acordul și codul, apoi caută. Data apare ca imagine, deci o alegi tu aici.")
                i == 2 -> tr("Compară numărul certificatului cu talonul, apoi scrie codul și apasă „Verifică”.")
                else -> tr("Am completat datele. Rămâne codul, apoi apeși pe căutare.")
            },
        )
        val end = before?.let { SiteText.end(text, it) } ?: return
        if (end == found) return
        found = end
        choose(end)
        tell(tr("Pe site scrie {0}. Compară și confirmă.", Say.full(end)), true)
        Kit.buzz(this)
    }

    // ---------------------------------------------------------------- the answer

    private fun confirm() {
        val c = car ?: return
        val end = day ?: return
        val d = c.docs[i]
        val was = d.left
        val left = Day.left(end)
        if (was != left) {
            // Bought anew near its end; anything else is a date that had been written wrong.
            val renewed = was != null && was <= 30 && left > was + if (i == 0) 150 else 20
            if (renewed) {
                d.hist.add(0, Past(d.end!!, d.cost, d.firm, d.len))
                d.cost = 0
                d.firm = ""
            }
            if (renewed || was == null) d.len = listOf(30, 180, 365, 730).firstOrNull { it >= left - 1 } ?: maxOf(1, left)
            d.end = end
            d.len = maxOf(d.len, left)
            d.from = Bell.from()
        }
        d.seen = Day.today.toString()
        if (i == 2 && cert.isNotEmpty() && cert != c.fact(CERT)) c.setFact(CERT, cert)
        Kit.buzz(this)
        app.save()
        go(list.getOrElse(list.indexOf(i) + 1) { -1 })
    }

    fun end() {
        val c = car ?: return
        removeCallbacks(ask)
        removeCallbacks(slow)
        car = null
        close()
        host.dropKeyboard()
        if (Kit.lively) {
            shade.animate().alpha(0f).setDuration(320).start()
            pop.animate().translationY(pop.height + 60.dpf).setDuration(480).setInterpolator(Kit.OUT).withEndAction { if (!isOpen) visibility = INVISIBLE }.start()
        } else visibility = INVISIBLE
        if (list.size > 1) app.front = -1 // After a single check its row stays open.
        app.refresh()
        if (c.hasDates) host.askNotify()
    }

    private inner class Client : WebViewClient() {
        private var bad = false

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame || isOfficial(request.url)) return false
            if (request.hasGesture() && request.url.scheme == "https") host.start(Intent(Intent.ACTION_VIEW, request.url)) // Other links open in the browser.
            return true
        }

        override fun onPageCommitVisible(view: WebView, url: String) {
            if (view !== web || bad) return
            view.visibility = VISIBLE
            removeCallbacks(slow)
            look()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (view === web && request.isForMainFrame) fail()
        }

        /** The connection cannot be trusted: nothing of the car's data is sent there. */
        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            if (view === web && isOfficial(Uri.parse(error.url)) && view.visibility != VISIBLE) fail()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            if (view === web) failed()
            return true
        }

        private fun fail() {
            bad = true
            post { failed() } // Not from inside the view that is going to be closed.
        }
    }

    companion object {
        val ROUND = listOf(1, 0, 2)
        private const val LINE = 18f / 13
        private const val MUTE = 12 // About 15 seconds.
        private const val RCA = "https://www.aida.info.ro/polite-rca"
        private val LINKS = listOf(
            "https://prog.rarom.ro/rarpol/rarpol.asp",
            "https://www.aida.info.ro/", // Its form refuses to be opened directly and sends here.
            "https://portal.etoll.ro/web/guest/verificare-rovinieta",
        )
        private val HOSTS = listOf("aida.info.ro", "rarom.ro", "etoll.ro", "erovinieta.ro")
        private val NAMED = mapOf("plate" to "Număr", "vin" to "Șasiu", "civ" to "CIV", "cert" to "Certificat")
        private val NO = Regex("acces (nepermis|interzis|respins)|access denied|forbidden", RegexOption.IGNORE_CASE)

        fun isOfficial(uri: Uri): Boolean {
            val host = uri.host ?: return false
            return uri.scheme == "https" && HOSTS.any { host == it || host.endsWith(".$it") }
        }

        fun bare(text: String) = text.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.uppercase()

        /** What each form may ask for, the likeliest first. */
        fun dataOf(c: Car, i: Int): List<Pair<String, String>> {
            val plate = "plate" to bare(c.plate)
            val vin = "vin" to bare(c.fact(VIN))
            val civ = "civ" to bare(c.fact(CIV)).replace(Regex("^([A-Z]+)(\\d+)$"), "$1-$2")
            val cert = "cert" to bare(c.fact(CERT))
            return when (i) {
                0 -> if (vin.second.length > 16) listOf(vin, civ) else listOf(civ, vin)
                1 -> listOf(plate, vin)
                else -> listOf(plate, vin, cert)
            }.filter { it.second.isNotEmpty() }
        }
    }
}

/** Finds in the text of a site the day until which a document is valid. */
object SiteText {
    class Found(val day: LocalDate, val before: String)

    private val MONTHS = "ian feb mar apr mai iun iul aug sep oct noi dec".split(" ")
    private val DATE = Regex("\\b(?:(\\d{1,2})[./-](\\d{1,2})[./-](20\\d\\d)|(20\\d\\d)-(\\d\\d)-(\\d\\d)|(\\d{1,2})\\s+(ian|feb|mar|apr|mai|iun|iul|aug|sep|oct|noi|dec)[a-z]*\\.?\\s+(20\\d\\d))\\b")
    private val NAMES = Regex("pana (la|pe|in)|expir|sfarsit|scaden|urmatoar|valabil")
    private val OTHER = Regex("(ultim|efectuat|emis|nastere|azi|curent|interogar)[^.]{0,40}$")

    /** Every date in the text, with the words before it. */
    fun dates(text: String): List<Found> {
        val t = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").lowercase()
        val out = ArrayList<Found>()
        var end = 0
        for (m in DATE.findAll(t)) {
            val g = m.groupValues
            val (y, mo, d) = if (g[1].isNotEmpty()) listOf(g[3], g[2], g[1]) else if (g[4].isNotEmpty()) listOf(g[4], g[5], g[6]) else listOf(g[9], "${MONTHS.indexOf(g[8]) + 1}", g[7])
            try {
                out += Found(LocalDate.of(y.toInt(), mo.toInt(), d.toInt()), t.substring(maxOf(end, m.range.first - 110), m.range.first))
            } catch (e: DateTimeException) {
                // 31.02 is not a day.
            }
            end = m.range.last + 1
        }
        return out
    }

    /**
     * The end of validity: what the words name so, otherwise the last day to come. Dates that were there before the search do not count.
     * In a table the heading stands before the first day only, so the days that follow it with no words between belong to it too.
     */
    fun end(text: String, old: Set<LocalDate>): LocalDate? {
        var named = false
        val all = dates(text).map {
            named = NAMES.containsMatchIn(it.before) || (named && it.before.none { x -> x in 'a'..'z' })
            it to named
        }.filter { it.first.day !in old && !OTHER.containsMatchIn(it.first.before) }
        val ahead = all.filter { Day.left(it.first.day) > 0 }
        val pick = listOf(ahead.filter { it.second }, ahead, all.filter { it.second }).firstOrNull { it.isNotEmpty() } ?: return null
        return pick.maxOf { it.first.day }.takeIf { Math.abs(Day.left(it)) < 1200 }
    }
}
