package ro.pistonel.app

import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.view.ViewGroup

/** A newer version of the app. The phone asks GitHub at every opening and keeps the answer, so one found the last time is on the page from its first moment. */
class News(private val app: Shell) {
    var fresh: Update.Newer? = Update.newer(app.host)
        private set
    var asked = "" // What the settings say after a search: "busy", "same", "bad".
        private set
    private var hushed = false // Put aside with x, until the next opening; the gear keeps its point.
    private var openAt = 0L
    var bar: View? = null
        private set
    val shown: Boolean get() = fresh != null && !hushed && !app.garage.example && app.garage.met

    /** At the bottom of the first page. */
    fun show(home: Home) {
        bar?.let { (it.parent as? ViewGroup)?.removeView(it) }
        bar = null
        val v = fresh ?: return
        if (!shown) return
        val tone = Tone.of("f4f1e6")
        bar = row {
            background = Face(24, Look.s("lin 160 24352f 17231f; in 1 fff/.16; sh 0 14 30 14221c/.34", "lin 160 4c625b 3b4f49; in 1 fff/.18; sh 0 14 30 000/.4"))
            add(row {
                pad(18, 0, 0, 0)
                add(Txt(tr("Pistonel {0} e gata", v.version), Ink(14, 600, tone), lines = 2), 0, right = 10, share = 1f)
                add(pile {
                    background = Face(16, "bg " + Look.s("d9b468", "f0d793"))
                    pad(16, 0)
                    add(Txt(tr("Actualizează"), Ink(14, 600, Tone.of("2b2109")), lines = 1), WRAP, WRAP, at = MIDDLE)
                }, WRAP, 44)
            }.press(.98f) { open() }.apply { contentDescription = words() }, 0, 64, share = 1f)
            add(roundButton("close", tr("Nu acum"), 46, 20, null, Tone.of("f4f1e6/.8")) { hush() }, 46, 64)
        }
        UpdateNotice.seen(app.host, v.version)
        home.add(bar!!, FILL, 64, 16, 0, 16, 14, at = Gravity.BOTTOM)
    }

    private fun hush() {
        hushed = true
        val gone = bar ?: return
        val end = {
            (gone.parent as? ViewGroup)?.removeView(gone)
            app.home.stale = true
            app.home.renewIfStale()
        }
        if (Kit.lively) gone.fade(0f, 240)
        if (Kit.lively) gone.animate().translationY(24.dpf).setDuration(240).withEndAction(end).start() else end()
    }

    /** An opening is a start of the app, or a return to it after more than five minutes; the camera or a file picker is not one. */
    fun opened() {
        val now = System.currentTimeMillis()
        if (!app.garage.met || now - openAt < 300_000) return
        openAt = now
        if (hushed) {
            hushed = false
            slide()
        }
        search()
    }

    private fun slide() {
        if (app.moving) return Unit.also { app.postDelayed(::slide, 200) }
        app.home.stale = true
        if (app.view.isEmpty()) app.home.renewIfStale()
        bar?.slideIn(dy = 24.dpf, time = 520)
    }

    /** The notification was touched: its panel comes over whatever page is open, but never in place of a form. */
    fun openFromNotice() {
        if (app.moving) return Unit.also { app.postDelayed(::openFromNotice, 200) }
        val was = fresh?.version
        fresh = Update.newer(app.host)
        if (was != fresh?.version) slide()
        if (app.garage.met && !app.garage.example && !app.busy) open()
    }

    fun look() {
        asked = "busy"
        tell()
        search()
    }

    private fun tell() = (app.top() as? SettingsPage)?.showVersion()

    private fun search() = app.host.aside {
        val good = try {
            Update.search(app.host)
            true
        } catch (e: Exception) {
            android.util.Log.w("Pistonel", "GitHub nu a răspuns", e)
            false
        }
        app.host.ui {
            val was = fresh?.version
            if (good) fresh = Update.newer(app.host)
            asked = if (asked != "busy") "" else if (!good) "bad" else if (fresh == null) "same" else ""
            if (was != fresh?.version) slide()
            tell()
        }
    }

    // ---------------------------------------------------------------- the panel

    private var step: Pile? = null

    fun open() {
        val v = fresh ?: return
        Kit.buzz(app)
        app.panel.show(tr("Pistonel {0}", v.version)) {
            add(hint(tr("Acum ai {0}. Mașinile și documentele rămân.", Update.installed(context))), left = 2, right = 2)
            novelties(v.notes, Say.lang).forEachIndexed { i, text ->
                add(row {
                    gravity = Gravity.TOP
                    add(View(context).face(Face(99, "bg " + Look.s("1f6f52", "a9d8bf"))), 6, 6, left = 2, top = 7, right = 10)
                    add(Txt(text, Look.t(14)), 0, share = 1f)
                }, left = 2, top = if (i == 0) 14 else 8, right = 2)
            }
            step = add(pile { add(ask("")) }, top = 16)
        }
    }

    private fun ask(state: String) = col {
        if (state == "ready") add(hint(tr("Confirmă instalarea în fereastra deschisă de Android. Prima dată îți cere și voie ca Pistonel să instaleze aplicații.")), bottom = 16, left = 2, right = 2)
        if (state == "bad") add(wrong(tr("Descărcarea nu a mers. Verifică internetul și încearcă din nou.")), bottom = 10)
        val v = fresh
        val name = when {
            state == "bad" -> tr("Încearcă din nou")
            v == null || v.ready -> tr("Instalează")
            else -> tr("Descarcă, {0} MB", Say.mb(v.size))
        }
        add(mainButton(name) { fetch() }, FILL, 52)
    }

    private fun turn(to: View) {
        val place = step?.takeIf { it.isAttachedToWindow && app.panel.isOpen } ?: return
        app.panel.glide {
            place.removeAllViews()
            place.add(to)
        }
    }

    private fun fetch() {
        val v = fresh ?: return
        val bar = Load()
        val text = hint(tr("Se descarcă"))
        if (!v.ready) turn(col {
            add(bar, FILL, 10, top = 6)
            add(text, top = 10)
        })
        app.host.aside {
            try {
                val file = Update.fetch(app.host) { got ->
                    app.host.ui {
                        bar.share = (got / v.size.toFloat()).coerceAtMost(1f)
                        text.say(tr("{0} din {1} MB", Say.mb(got), Say.mb(v.size)))
                    }
                }
                app.host.ui {
                    fresh = Update.newer(app.host) ?: v
                    turn(ask("ready"))
                    app.host.install(file)
                }
            } catch (e: Exception) {
                android.util.Log.w("Pistonel", "Versiunea nouă nu a ajuns", e)
                app.host.ui { turn(ask("bad")) }
            }
        }
    }

    /** How much of the file has come. */
    private class Load : View(Kit.context) {
        private val under = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.c("dfe5e1", "2c3935") }
        private val over = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.c("1f6f52", "a9d8bf") }
        var share = 0f
            set(value) {
                field = value
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            val r = height / 2f
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, under)
            if (share > 0) canvas.drawRoundRect(0f, 0f, maxOf(height.toFloat(), width * share), height.toFloat(), r, r, over)
        }
    }

    companion object {
        /** What is new, from the text of the release: the list under the heading in the app's language, else the Romanian one. */
        fun novelties(text: String, lang: String): List<String> {
            val parts = ArrayList<Pair<String, MutableList<String>>>()
            for (line in text.lines()) {
                val s = line.trim().replace(Regex("`|\\*\\*|\\[([^\\]]*)\\]\\([^)]*\\)"), "$1")
                if (s.startsWith("- ") || s.startsWith("* ")) parts.lastOrNull()?.second?.add(s.substring(2)) else if (s.isNotEmpty()) parts += s to ArrayList()
            }
            fun under(word: String) = parts.firstOrNull { it.second.isNotEmpty() && it.first.replace(Regex("^#+ "), "").startsWith(word) }?.second
            return (under(mapOf("hu" to "Új", "en" to "New")[lang] ?: "Nou") ?: under("Nou")).orEmpty().take(5)
        }
    }
}
