package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.View
import java.time.LocalDate

/** A page opened from a car's page: the green top with the title, and the cards that scroll under it. */
abstract class SubPage(app: Shell, title: String, sub: String, backName: String, tall: Int = 158, bottom: Int = 20, right: View? = null) : Page(app) {
    final override val scroll = Scroll(true)
    protected val list: Stack = scroll.list

    init {
        setBackgroundColor(Look.ground)
        isClickable = true // Touches do not reach the page under it.
        val cut = app.cut / Kit.density
        scroll.under(app.cut)
        list.pad(16, 72 + cut, 16, bottom)
        add(View(context).face(Look.top()), FILL, cut + tall)
        add(scroll, FILL, FILL)
        add(bar(title, sub, backName, { app.back() }, right ?: GiveButton(false) { app.give() }.apply { tag = "give" }.sized(46)), FILL, 64, top = cut)
    }

    /** The main button of the page stands at the bottom, and the cards fade out under it. */
    protected fun foot(button: View) {
        val ground = Look.ground
        val tones = intArrayOf(ground and 0xffffff, (ground and 0xffffff) or (0xbd shl 24), ground, ground)
        add(pile {
            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, tones)
            add(button, FILL, 52, 16, 26, 16, 18)
        }.mark("foot"), FILL, WRAP, at = Gravity.BOTTOM)
    }
}

/** A wide button on a page. */
fun wide(text: String, sign: String? = null, face: Face = plainFace(), tone: Int = Look.deep, tap: (View) -> Unit) = button(text, sign, face, tone, tap = tap)

fun plainFace(radius: Number = 24) = Face(radius, Look.s("bg ffffff; line 1 b3c2b0; sh 0 1 2 263046/.07; sh 0 5 12 263046/.09", "bg 3c504a; line 1 526c65; sh 0 1 2 000/.153; sh 0 5 12 000/.196"))

/** The row that says when a notification comes, and opens the choice. */
fun bellRow(app: Shell, x: Rings, name: String, left: Int, service: Boolean, tone: Int) = row {
    minimumHeight = 48.dp
    add(Sign("bell", 19, tone), right = 10)
    add(Txt(tr(Bell.of(x).row), Look.t(13, tone = tone), lines = 1), 0, right = 10, share = 1f)
    add(Sign("next", 15, tone).apply { alpha = .6f })
}.press { app.forms.bell(x, name, left, service) }.apply { contentDescription = tr(Bell.of(x).row) }

// -------------------------------------------------------------------- service

/** Two separate parts: the periodic service that comes back, and the repairs done when something needed them. */
class ServicePage(app: Shell, c: Car) : SubPage(app, tr("Service"), c.name, tr("Înapoi la mașină")) {
    init {
        val rev = c.work.filter { it.isRev }
        val fix = c.work.filter { !it.isRev }
        val green = Look.c("175a42", "c9e9d6")
        list.add(slab("slab rev", "eef7f2 dcece4", "bcd9cc", "3d574d 2f423c", "668a79") {
            head(tr("Revizie periodică"), Look.c("1f6f52", "b9e2ca"))
            val left = c.revLeft
            if (left != null) {
                add(due(c, left))
                add(bellRow(app, c, tr("revizie"), left, true, green).pad(10, 0), top = 4)
            } else {
                add(Txt(tr("Spune-mi când ai făcut ultima revizie și îți arăt când vine următoarea."), Look.t(13, tone = Look.muted)), left = 12, right = 12, bottom = 24)
            }
            val did = Face(24, Look.s("bg 1f6f52; in 1.5 c8ffe6/.45; sh 0 10 22 1c7654/.34", "lin 170 bde4cd 97caae; sh 0 6 16 08120f/.24"))
            add(wide(tr("Am făcut revizia"), "check", did, Look.onMain) { app.forms.service(c) }.mark("add rev"), FILL, 52, top = if (left != null) 4 else 0, bottom = if (left != null) 0 else 10)
            if (rev.isNotEmpty()) add(
                wide(tr("Istoric"), null, Face(24, Look.s("bg ffffff; line 1 bcd9cc; sh 0 1 2 175a42/.08; sh 0 5 12 175a42/.1", "bg 33483f; line 1 5f8071; in 1 fff/.07; sh 0 1 2 000/.176; sh 0 5 12 000/.22")), green) { History.open(app, Log.REV) }.mark("log rev"),
                FILL, 52, top = 10,
            )
        })
        list.add(slab("slab fix", "edf2fd dae4f7", "b0c6f0", "3d4b69 303b53", "6b7fae") {
            head(tr("Serviceul mașinii"), Look.c("153a85", "c0d2f8"))
            add(spent(fix))
            add(wide(tr("Adaugă o reparație"), "plus", Face(24, Look.s("lin 180 1f4fa8 153a85; in 1.5 cde0ff/.5; sh 0 10 22 1c4cb0/.34", "lin 170 c5d7fa 9db8ee; sh 0 6 16 080e1c/.24")), Look.c("ffffff", "18264a")) { app.forms.repair(c) }.mark("add fix"), FILL, 52, top = 10)
            if (fix.isNotEmpty()) add(
                wide(tr("Istoric"), null, Face(24, Look.s("bg ffffff; line 1 b0c6f0; sh 0 1 2 153a85/.08; sh 0 5 12 153a85/.1", "bg 36425c; line 1 6176a4; in 1 fff/.07; sh 0 1 2 000/.176; sh 0 5 12 000/.22")), Look.c("153a85", "cfdcfa")) { History.open(app, Log.FIX) }.mark("log fix"),
                FILL, 52, top = 10,
            )
        }, top = 18)
    }

    private fun slab(name: String, day: String, dayLine: String, night: String, nightLine: String, build: Stack.() -> Unit) = col {
        mark(name)
        pad(11)
        background = Face(
            32,
            Look.s(
                "lin 180 $day; rad 120% 120 40% 0 ffffff ffffff/0; line 1 $dayLine; in 1.5 ffffff; sh 0 1 2 263046/.12; sh 0 18 34 263046/.16",
                "lin 180 $night; line 1 $nightLine; in 1 ffffff/.07; sh 0 1 2 000/.1; sh 0 6 14 000/.08; sh 0 22 40 000/.13",
            ),
        )
        build()
    }

    private fun Stack.head(text: String, tone: Int) = add(Txt(text, Look.t(17, 600, tone, -.02f)).pad(12, 11, 12, 13))

    private fun due(c: Car, left: Int) = col {
        val hot = left <= 30
        pad(18, 15, 18, 17)
        val tone = if (hot) Look.c("1a0a02", "45200c") else Look.onGreen
        background = Face(
            24,
            if (hot) Look.s("lin 160 ff9258 ff6f2c; in 1 ffffff/.45; sh 0 2 4 c85014/.25; sh 0 10 20 e65f1e/.3", "lin 160 fac5a8 ee9f79; sh 0 8 20 08120f/.22")
            else Look.s("lin 155 2e7a5b 1a6148; in 1.5 c8ffe6/.5; sh 0 12 28 1c7654/.42", "lin 155 4a7c65 376350; in 1 fff/.22"),
        )
        val days = Math.abs(left)
        val ink = Look.t(44, 500, tone, -.05f)
        add(Txt("", ink, 1.05f, 1).say("", Say.nr(days) to ink, " " to Look.t(24), Say.days(days) to Look.t(15, tone = tone)))
        add(Txt(tr(if (left < 0) "de când trebuia făcută, la {0} km" else "până la următoarea, sau la {0} km", Say.nr(c.next)), Look.t(13, tone = tone)), top = 2)
        add(Bars(10, 3f, left / 36.5f, if (hot) Tone.of("1a0a02") else Look.onGreen, if (hot) Tone.of("1a0a02/.2") else Tone.of("ffffff/.3")), FILL, 5, top = 13)
    }

    /** What the repairs of this year cost, beside the pictures of their kinds. */
    private fun spent(fix: List<Work>) = pile {
        val y = Day.today.year
        val l = fix.filter { it.date.year == y }
        val sum = l.sumOf { it.cost }
        val kinds = l.map { it.kind }.distinct().take(if (sum >= 10000) 1 else 3)
        minimumHeight = 104.dp
        val blue = Look.s("lin 155 2a5cba 12327a", "lin 155 5771ab 405789")
        val glow = if (kinds.isEmpty()) "" else Look.s("; rad 92 92 R62 50% d6e4ff/.95 96b6f5/.55@48 96b6f5/0", "; rad 92 92 R62 50% dee8ff/.6 b4caf6/.34@48 b4caf6/0")
        background = Face(24, blue + glow + Look.s("; in 1.5 cde0ff/.55; sh 0 12 28 1c4cb0/.42", "; in 1 fff/.24"))
        val ink = Look.t(44, 500, Look.onGreen, -.05f)
        add(col {
            add(Txt("", ink, 1.05f, 1).say("", Say.nr(sum) to ink, " " to Look.t(24), tr("lei") to Look.t(15, tone = Look.onGreen)))
            add(Txt(if (l.isEmpty()) tr("nicio reparație în {0}", y) else tr("{0} în {1}", Say.count(l.size, "reparație", "reparații"), y), Look.t(13, tone = Look.c("e3ebfb", "e3ebfb"))), top = 2)
        }, FILL, WRAP, 18, 0, 18, at = Gravity.CENTER_VERTICAL)
        val side = when (kinds.size) {
            1 -> 92
            2 -> 74
            else -> 47
        }
        add(row { kinds.forEachIndexed { i, kind -> add(part(kind, side, true), side, side, left = if (i > 0) -14 else 0) } }, WRAP, WRAP, right = 12, at = Gravity.CENTER_VERTICAL or Gravity.END)
    }
}

// -------------------------------------------------------------------- documents

/** The documents as a plain list, first to expire first, whose rows open. */
class ActsPage(app: Shell, private val c: Car) : SubPage(app, tr(Shell.ACTS), c.name, tr("Înapoi la mașină")) {
    private val rows = ArrayList<Row>()

    init {
        list.add(col {
            background = Look.card(32)
            pad(21, 7, 21, 23)
            (c.docs + app.garage.licence).withIndex().sortedBy { it.value.left ?: Int.MAX_VALUE }.forEach { (i, d) -> add(Row(i, d).also(rows::add)) }
        }.mark("docs"))
        list.add(col {
            if (c.plate.isNotEmpty() || c.fact(VIN).isNotEmpty()) add(wide(tr("Verifică toate online"), "sync", Look.main(24), Look.onMain) { app.sites.start(c, SiteLayer.ROUND) }.apply { tag = "check" }, FILL, 52, bottom = 10)
            if (c.docs.any { it.end != null || it.hist.isNotEmpty() }) add(wide(tr("Istoric")) { History.open(app, Log.ACTS) }, FILL, 52)
        }.mark("docs buttons"), top = 14)
    }

    /** Opens a row, or closes it. */
    fun pick(i: Int) {
        Kit.buzz(this)
        app.front = if (app.front == i) -1 else i
        rows.forEach { it.set(app.front == it.i) }
    }

    /** The last one, after those of the car, is the driving licence. */
    private inner class Row(val i: Int, private val d: Doc) : Pile() {
        private val own = i == DOCS.size
        private val title = tr(if (own) LICENCE else DOCS[i])
        private val rest = d.left
        private val state = level(rest)
        private val name = Txt(title, Look.t(17, 600, gap = -.025f))
        private val date = Txt(if (rest == null) tr("fără dată") else tr(if (rest < 0) "expirat din {0}" else "până pe {0}", Say.fullLong(d.end!!)), Look.t(12, 400, Look.muted), 1.633f)
        private val days = Txt("", if (rest == null) Look.t(13) else Look.t(32, 500, gap = -.045f), 1.4f, 1)
        private val note = Txt(seen(), Look.t(12, 400, Look.faint))
        private val ground = View(context).face(Face(22, Look.s("bg edf1e8; line 1 b3c2b0", "bg 314039; line 1 5d766d")))
        private val fold: Fold
        private val head: Stack
        private val line = Thread(if (rest == null || rest < 0) 0f else (rest / 365f).coerceIn(.02f, 1f), state)

        init {
            add(ground, FILL, FILL, -11, 5, -11, 5)
            fold = Fold(more(), app.front == i)
            head = row {
                minimumHeight = 96.dp
                add(col {
                    add(name)
                    add(date)
                }, 0, right = 12, share = 1f)
                add(days)
            }
            head.isClickable = true
            head.setOnClickListener { pick(i) }
            head.tag = "doc:$i"
            head.mark("doc row")
            add(col {
                add(head)
                add(line, FILL, 3)
                add(fold)
            })
            set(app.front == i, true)
        }

        private fun seen() = if (rest == null) "" else if (own) (if (d.seen == FROM_PHOTO) tr("Data e citită din poză. Compar-o cu permisul.") else "") else if (d.seen.isEmpty()) tr("neverificat pe site") else tr("verificat la {0} {1}", SITES[i], dayWord(d.seen))

        fun set(open: Boolean, quick: Boolean = false) {
            fold.set(open, quick)
            ground.mark(if (open) "doc open" else "")
            if (quick || !Kit.lively) ground.alpha = if (open) 1f else 0f else ground.animate().alpha(if (open) 1f else 0f).setDuration(300).start()
            val quiet = if (open) Look.c("434b59", "98c5b9") else Look.muted
            date.setTextColor(quiet)
            note.setTextColor(quiet)
            line.ground(open)
            val tone = when (state) {
                "soon" -> if (open) Look.c("963205", "ff9a63") else Look.c("c2460e", "f6b797")
                "bad" -> if (open) Look.c("9c1c13", "ff9086") else Look.bad
                else -> if (rest == null) Look.ink else Look.c("0d3b2a", "c3e4d0")
            }
            val unit = Look.t(13, tone = if (open) Look.c("434b59", "98c5b9") else Look.faint)
            if (rest != null && rest > 0) days.say("", Say.nr(rest) to Look.t(32, 500, tone, -.045f), " " to unit, Say.days(rest) to unit)
            else days.say("", (if (rest == null) tr("Adaugă") else if (rest < 0) tr("Expirat") else tr("Azi")) to if (rest == null) unit else Look.t(20, 600, tone))
            head.contentDescription = "$title, ${date.text}"
            head.isSelected = open
        }

        private fun more() = col {
            val paid = listOf(d.firm, if (d.cost > 0) Say.lei(d.cost) else "").filter { it.isNotEmpty() }.joinToString(" · ")
            if (paid.isNotEmpty()) add(Txt(paid, Look.t(14)), top = 14)
            if (note.text.isNotEmpty()) add(note, top = if (paid.isEmpty()) 14 else 0)
            if (rest != null) add(bellRow(app, d, title, rest, false, Look.c("2b323e", "d5ded9")).pad(2, 0, 4, 0), top = 12)
            if (own) return@col licence()
            val check = button(tr("Verifică online"), "sync", Look.main(22), Look.onMain, signSize = 17) { app.sites.start(c, listOf(i)) }
            if (rest != null) add(check, FILL, 48, top = 4)
            add(row {
                add(if (rest == null) check else button(tr("Modifică"), null, soft, tone) { app.forms.document(c, i, true) }, 0, 48, right = 8, share = 1f)
                add(button(if (rest == null) tr("Scrie data") else tr("Reînnoiește"), null, soft, tone) { app.forms.document(c, i, false) }.mark("renew"), 0, 48, share = 1f)
            }, FILL, WRAP, top = if (rest == null) 14 else 8, bottom = 14)
        }

        private val soft get() = Face(22, Look.s("bg ffffff; line 1 bcc4d0", "bg 425751; line 1 526c65"))
        private val tone get() = Look.c("0d3b2a", "dae2dd")

        /** A photo of it goes to the documents as well, and its date is read by itself. */
        private fun Stack.licence() {
            val photo = button(tr(if (rest == null) "Fotografiază" else "Poză nouă"), "cam", Look.main(22), Look.onMain, signSize = 17) { app.forms.shoot(c, LICENCE, true) }
            val read = rest == null && app.garage.licencePhotos.isNotEmpty()
            if (rest == null && !read) add(Txt(tr("Fotografiezi fața permisului și citesc de pe ea până când e valabil. Poza rămâne și la Documente."), Look.t(12, 400, Look.muted)), top = 14)
            add(row {
                add(if (read) button(tr("Citește din poză"), "doc", Look.main(22), Look.onMain, signSize = 17) { app.forms.askLicence(c) } else photo, 0, 48, right = 8, share = 1f)
                add(button(tr(if (rest == null) "Scrie data" else "Modifică"), null, soft, tone) { app.forms.licence(c) }, 0, 48, share = 1f)
            }, FILL, WRAP, top = if (rest == null) 14 else 4, bottom = 14)
        }
    }

    private fun dayWord(iso: String): String {
        val day = LocalDate.parse(iso)
        return when (Day.left(day)) {
            0 -> tr("azi")
            -1 -> tr("ieri")
            else -> tr("pe {0}", Say.full(day))
        }
    }

    /** The thin line of the days left, out of a year. */
    private class Thread(private val share: Float, private val state: String) : View(Kit.context) {
        private val under = Paint(Paint.ANTI_ALIAS_FLAG)
        private val over = Paint(Paint.ANTI_ALIAS_FLAG)

        fun ground(open: Boolean) {
            under.color = if (state == "bad") Look.c("c2281c", "b8362b") else if (open) Look.c("c3d3c4", "475853") else Look.c("dce3d6", "475853")
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawRoundRect(0f, 0f, w, h, 2.dpf, 2.dpf, under)
            if (share == 0f) return
            val soon = state == "soon"
            if (!Look.night) (if (soon) SOON else PLAIN).shadowsAt(canvas, RectF(0f, 0f, w * share, h), 2.dpf, 255)
            over.shader = LinearGradient(0f, 0f, w * share, 0f, if (soon) Look.c("ffa671", "e59069") else Look.c("1f6b4d", "7fb398"), if (soon) Look.c("f25a16", "fac5a8") else Look.c("0d3b2a", "bfe3cd"), Shader.TileMode.CLAMP)
            canvas.drawRoundRect(0f, 0f, w * share, h, 2.dpf, 2.dpf, over)
        }

        companion object {
            private val SOON by lazy { Face(2, "bg fff; sh 0 0 10 ff6a24/.6") }
            private val PLAIN by lazy { Face(2, "bg fff; sh 0 2 7 0d3b2a/.34") }
        }
    }
}

// -------------------------------------------------------------------- costs

private fun Stack.grand(sum: Long, under: String, bottom: Int) = add(col {
    pad(6, 6, 6, 0)
    val ink = Ink(48, 600, Look.onGreen, -.055f, Look.c("ffffff/0", "cfe4de/.3"))
    add(Txt("", ink, 1.1f, 1).say("", Say.nr(sum) to ink, " " to Look.t(34), tr("lei") to Look.t(17, tone = Look.onGreen)))
    if (under.isNotEmpty()) add(Txt(under, Look.t(13, tone = Look.onGreen), 1.508f))
}.mark("grand"), bottom = bottom)

private fun picOf(what: String, isAct: Boolean, side: Number): View = if (isAct) paper(what, side) else part(what, side)

/** What was paid: a picture, a name, when, how much. */
fun spendRow(what: String, isAct: Boolean, under: String, sum: Long, line: Boolean) = col {
    if (line) add(View(context).apply { setBackgroundColor(Look.hair) }, FILL, 1)
    add(row {
        add(picOf(what, isAct, 44), 44, 44, right = 12)
        add(col {
            add(Txt(tr(what), Look.t(14)))
            add(Txt(under, Look.t(12, tone = Look.muted)))
        }, 0, right = 10, share = 1f)
        add(Txt(Say.lei(sum), Look.t(14, 500), lines = 1))
    }, FILL, if (line) 59 else 60)
}

class CostsPage(app: Shell, c: Car) : SubPage(app, tr("Costuri"), c.name, tr("Înapoi la mașină"), if (c.paid().any { it.cost > 0 }) 190 else 158) {
    init {
        val all = c.paid()
        val sum = all.sumOf { it.cost }
        if (sum == 0L) list.add(Txt(tr("Aici apare tot ce ai plătit pentru mașină."), Look.t(12, tone = Look.onGreen)).centred().pad(10)) else fill(c, all, sum)
    }

    private fun fill(c: Car, all: List<Paid>, sum: Long) {
        list.grand(sum, tr("de când ții evidența"), 20)
        val now = Day.today.year
        val years = (minOf(now, all.minOf { it.date.year })..now).map { y -> y to all.filter { it.date.year == y }.sumOf { it.cost } }.dropWhile { it.second == 0L }.reversed()
        val top = maxOf(1, years.maxOf { it.second })
        list.add(col {
            background = Look.card(28)
            pad(7)
            years.forEach { (y, v) ->
                add(row {
                    pad(14, 0, 10, 0)
                    add(Txt("$y", Look.t(14, tone = Look.c("4a5160", "c7d2cd")), lines = 1), 42, right = 12)
                    add(Thin(v / top.toFloat()), 0, 4, right = 12, share = 1f)
                    add(Txt(if (v > 0) Say.nr(v) else "–", Look.t(14, 600), lines = 1).ended().apply { minWidth = 52.dp }, right = 12)
                    add(Sign("next", 16, Look.c("a3aab6", "92a19c")))
                    background = Face(22, "bg ffffff/0")
                    tag = "an:$y"
                    contentDescription = "$y, ${Say.lei(v)}"
                }.press(.985f) { app.openYear(y, it) }.mark("year row"), FILL, 46)
            }
        }.mark("year list"))
        val what = byWhat(all)
        list.add(row {
            background = Look.card(32)
            pad(13, 0, 19, 0)
            add(row { what.filter { !it.isAct }.take(3).forEach { add(part(it.what, 40), 40, 40) } }, right = 12)
            add(Txt(tr("Pe ce s-au dus"), Look.t(15, 600, gap = -.02f), lines = 1), 0, right = 12, share = 1f)
            add(Sign("next", 19, Look.muted))
            tag = "what"
        }.press(.98f) {
            app.panel.show(tr("Pe ce s-au dus")) {
                add(col { what.forEachIndexed { q, x -> add(spendRow(x.what, x.isAct, if (x.count == 1) tr("o dată") else tr("de {0} ori", x.count), x.sum, q > 0)) } }.mark("where"))
            }
        }.mark("what"), FILL, 64, top = 14)
        contentDescription = c.name
    }

    private class Group(val what: String, val isAct: Boolean, val sum: Long, val count: Int)

    private fun byWhat(all: List<Paid>) = all.groupBy { it.what }.map { (what, l) -> Group(what, l[0].isAct, l.sumOf { it.cost }, l.size) }.filter { it.sum > 0 }.sortedByDescending { it.sum }

    /** The thin line compares a year with the dearest one. */
    private class Thin(private val share: Float) : View(Kit.context) {
        private val under = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.c("dce3d6", "475853") }
        private val over = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawRoundRect(0f, 0f, w, h, 2.dpf, 2.dpf, under)
            if (share == 0f) return
            if (!Look.night) DROP.shadowsAt(canvas, RectF(0f, 0f, w * share, h), 2.dpf, 255)
            over.shader = LinearGradient(0f, 0f, w * share, 0f, Look.c("1f6b4d", "cfb06e"), Look.c("0d3b2a", "f3e0b2"), Shader.TileMode.CLAMP)
            canvas.drawRoundRect(0f, 0f, w * share, h, 2.dpf, 2.dpf, over)
        }

        companion object {
            private val DROP by lazy { Face(2, "bg fff; sh 0 2 7 0d3b2a/.34") }
        }
    }
}

/** A year, read like a diary: the month, and what was paid in it. */
class YearPage(app: Shell, c: Car, year: Int) : SubPage(app, "$year", tr("Costuri, {0}", c.name), tr("Înapoi la costuri"), 190, right = steps(app, c, year)) {
    init {
        val all = c.paid().filter { it.cost > 0 }
        val l = all.filter { it.date.year == year }.sortedByDescending { it.date }
        val before = all.filter { it.date.year == year - 1 }.sumOf { it.cost }
        val more = l.sumOf { it.cost } - before
        list.grand(
            l.sumOf { it.cost },
            when {
                year == Day.today.year -> tr("până azi")
                before > 0 && more != 0L -> tr(if (more > 0) "cu {0} lei mai mult decât în {1}" else "cu {0} lei mai puțin decât în {1}", Say.nr(Math.abs(more)), year - 1)
                else -> ""
            },
            22,
        )
        l.groupBy { it.date.monthValue }.values.forEachIndexed { q, month ->
            list.add(col {
                background = Look.card(26)
                pad(17, 15, 17, 7)
                add(row {
                    add(Txt(Say.month(month[0].date), Look.t(14, 600, Look.deep, -.01f)), 0, share = 1f)
                    if (month.size > 1) add(Txt(Say.lei(month.sumOf { it.cost }), Look.t(13, tone = Look.muted)))
                })
                month.forEachIndexed { i, x -> add(spendRow(x.what, x.isAct, Say.short(x.date), x.cost, i > 0), top = if (i == 0) 2 else 0) }
            }.mark("month"), top = if (q > 0) 12 else 0)
        }
        if (l.isEmpty()) list.add(Txt(tr("Nimic plătit în {0}", year), Look.t(12, tone = Look.onGreen)).centred().pad(10))
    }

    companion object {
        private fun steps(app: Shell, c: Car, year: Int) = row {
            val first = minOf(Day.today.year, c.paid().minOfOrNull { it.date.year } ?: Day.today.year)
            fun step(sign: String, name: String, by: Int, on: Boolean) = roundButton(sign, name, 44, 25, null, Look.onGreen) { app.hop(by) }.apply {
                isEnabled = on
                alpha = if (on) 1f else .25f
            }
            add(step("back", tr("Anul dinainte"), -1, year > first), 44, 44)
            add(step("next", tr("Anul următor"), 1, year < Day.today.year), 44, 44)
            layoutParams = android.widget.LinearLayout.LayoutParams(88.dp, 44.dp)
        }
    }
}

// -------------------------------------------------------------------- photos and facts

/** One card for each kind of document that has a photo; the kinds still missing are short rows under them. */
class PapersPage(app: Shell, private val c: Car) : SubPage(app, tr(Shell.PAPERS), c.name, tr("Înapoi la mașină"), bottom = 114) {
    init {
        val all = app.garage.papersOf(c)
        val have = CATS.filter { t -> all.any { it.cat == t } }
        val gaps = CATS - have.toSet()
        val tall = (.21f * Kit.tall).coerceIn(146f, 172f)
        if (have.isNotEmpty()) list.add(pairs(have.map { t -> cat(t, all.filter { it.cat == t }) }, 12, tall).mark("shelf"), bottom = 14)
        if (gaps.isNotEmpty()) list.add(pairs(gaps.map(::gap), 10, 54).mark("gaps"), bottom = 14)
        if (c.facts.isNotEmpty()) list.add(col {
            background = Look.card(24)
            pad(17, 7)
            add(Txt(tr("Date din talon"), Look.t(15, 600, gap = -.02f)).pad(0, 12, 0, 4))
            c.facts.forEach { (name, value) -> add(fact(tr(name), Say.fact(value), true, 45)) }
        }.mark("facts"), bottom = 12)
        list.add(wide(if (c.facts.isEmpty()) tr("Scrie datele mașinii") else tr("Modifică datele mașinii")) { app.forms.facts(c) }, FILL, 52)
        foot(mainButton(tr("Fotografiază un document"), "cam") { app.forms.whichPaper(c) }.apply { tag = "shoot" }.mark("shoot"))
    }

    /** Two in a row; the last one takes the whole row when it is alone in it. */
    private fun pairs(cells: List<View>, gap: Int, tall: Number) = col {
        cells.chunked(2).forEachIndexed { j, line ->
            add(row { line.forEachIndexed { i, v -> add(v, 0, tall, left = if (i > 0) gap else 0, share = 1f) } }, top = if (j > 0) gap else 0)
        }
    }

    private fun gap(t: String) = row {
        pad(17, 0, 15, 0)
        background = Face(20, Look.s("bg f8f6ef; line 1 b3c2b0", "bg 33433e; line 1 54685f"))
        add(Txt(tr(t), Look.t(14, 500, Look.muted), 1.2f, 2), 0, right = 8, share = 1f)
        add(Sign("cam", 19, Look.muted))
        contentDescription = tr("Fotografiază: {0}", tr(t))
    }.press { app.forms.shoot(c, t) }

    private fun cat(t: String, l: List<Paper>) = pile {
        background = Look.card(26)
        val last = l.takeLast(3)
        val own = t in OWN && last.any { !it.pdf }
        add(pile {
            add(papers(last, own), FILL, FILL, top = 32.6f)
        }.rounded(25), FILL, FILL, 1, 1, 1, 1)
        add(row {
            add(Txt(tr(t), Look.t(14, 600), lines = 1), 0, share = 1f)
            if (l.size > 1) add(Txt("${l.size}", Look.t(13, tone = Look.muted)))
        }, FILL, WRAP, 16, 14, 16)
        tag = "cat:$t"
        contentDescription = tr(t)
    }.press(.97f) { app.forms.papers(c, t) }.apply { if (l.size > 1) mark("many") }

    /** One paper, or up to three as in a hand of cards. */
    private fun papers(l: List<Paper>, own: Boolean) = Hand().apply {
        val n = l.size
        l.forEachIndexed { i, p ->
            val made = p.src == null
            val (w, h) = when {
                own -> if (n == 1) 128 to 81 else 100 to 64
                p.pdf -> if (n == 1) 116 to 152 else 92 to 120
                made -> if (n == 1) 158 to 158 else 124 to 132
                else -> if (n == 1) 122 to 158 else 92 to 158
            }
            val lap = when {
                own -> if (n == 2) 56 else 76
                else -> if (n == 2) 42 else 56
            }
            val v = shot(p, 7, true)
            put(v, w, h, if (i == 0) 0 else -lap, if (own) (if (n == 2) 14 else 12) * i else if (made && n == 1) 4 else 12)
            if (n > 1) v.rotation = if (i == 0) -4f else if (i == n - 1) 4f else 0f
        }
        if (own) middle = 8.dp
    }

    private class Hand : Pile() {
        private class Place(val left: Int, val top: Int)

        private val places = ArrayList<Place>()
        var middle = -1

        fun put(v: View, w: Int, h: Int, left: Int, top: Int) {
            add(v, w, h)
            places += Place(left.dp, top.dp)
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val all = places.indices.sumOf { getChildAt(it).measuredWidth + places[it].left }
            var x = (width - all) / 2
            for (i in places.indices) {
                val v = getChildAt(i)
                x += places[i].left
                val y = places[i].top + if (middle >= 0) (height - middle - v.measuredHeight) / 2 else 0
                v.layout(x, y, x + v.measuredWidth, y + v.measuredHeight)
                x += v.measuredWidth
            }
        }
    }
}

/** A photo or a PDF as it lies on a card. */
fun shot(p: Paper, radius: Number, shadow: Boolean): View {
    if (p.pdf) return if (shadow) PdfFace(radius, 11, 12) else PdfFace(radius, 6, 8)
    val picture = Files.photo(Kit.context, p.file)?.let(Photos::small)
    if (picture != null) return Print(picture, radius, shadow)
    return paper(p.cat, 158, shadow).apply { if (!shadow) scaleType = android.widget.ImageView.ScaleType.CENTER_CROP }
}

/** A photo or a PDF as a tile that can be opened. A drawn paper is whole on it, or as large as the tile. */
fun tile(p: Paper, radius: Number, whole: Boolean) = Pile().apply {
    background = Face(radius, Look.s("lin 160 dfe3e9 c3c9d3; sh 0 6 16 263046/.12", "lin 160 495a55 556662; sh 0 6 16 000/.263"))
    val picture = if (p.pdf) null else Files.photo(Kit.context, p.file)?.let(Photos::small)
    val on = if (p.pdf) PdfFace(radius, if (whole) 8 else 11, if (whole) 9 else 12) else if (picture != null) Print(picture, radius, false, true) else paper(p.cat, 158).apply {
        scaleType = if (whole) android.widget.ImageView.ScaleType.FIT_CENTER else android.widget.ImageView.ScaleType.CENTER_CROP
    }
    add(on, FILL, FILL)
    if (on is android.widget.ImageView) rounded(radius)
}

/** A photo that fills its place from the top, with round corners. */
class Print(private val picture: Bitmap, private val radius: Number, shadow: Boolean, private val middle: Boolean = false) : View(Kit.context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    init {
        if (shadow) background = Face(radius, "bg ffffff; sh 0 5 18 263046/.2")
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val k = maxOf(w / picture.width.toFloat(), h / picture.height.toFloat())
        paint.shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(k, k)
                postTranslate((w - picture.width * k) / 2, if (middle) (h - picture.height * k) / 2 else 0f)
            })
        }
    }

    override fun onDraw(canvas: Canvas) = canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius.dpf, radius.dpf, paint)
}
