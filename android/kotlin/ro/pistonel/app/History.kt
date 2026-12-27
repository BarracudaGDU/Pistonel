package ro.pistonel.app

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.ScrollView
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max

/** The three histories, each with its words and its colours. */
enum class Log(val title: String, val one: String, val few: String) {
    REV("Istoric revizii", "revizie", "revizii"),
    FIX("Istoric service", "reparație", "reparații"),
    ACTS("Istoric acte", "act plătit", "acte plătite");

    val main get() = Look.s(day("1f6f52", "1f4fa8", "0d3b2a"), if (this == FIX) "a6bff2" else "a3d1b7")
    val pale get() = Look.s(day("8fc4ad", "7f9fe0", "c3d3c4"), if (this == FIX) "6f8dcb" else "5f927a")
    val soft get() = Look.s(day("edf5f1", "eaf1fd", "edf1e8"), if (this == FIX) "37435e" else "344a42")
    val edge get() = Look.s(day("c2dccf", "b0c6f0", "b3c2b0"), if (this == FIX) "6176a4" else "5f8071")
    val text get() = Look.s(day("175a42", "153a85", "0d3b2a"), if (this == FIX) "c5d6fa" else "c3e4d0")

    private fun day(rev: String, fix: String, acts: String) = when (this) {
        REV -> rev
        FIX -> fix
        ACTS -> acts
    }
}

/** One line of a history: a service, or a document that was paid. */
private class Entry(val date: LocalDate, val kind: String, val cost: Long, val shop: String, val note: String, val km: Long, val work: Work?)

/**
 * The history of the periodic services, of the repairs or of the documents: a chart of every year that has data, then a button that picks the year
 * of the list. The chart never follows the picked year. There is no limit of years: the first one is whatever the person has entered.
 */
class History private constructor(private val app: Shell, private val kind: Log) : Stack(true) {
    init {
        minimumHeight = minOf(.8f * Kit.tall, 640f).dp
    }

    var year = 0
        private set
    private var sums = emptyList<Sum>()
    private val head = Pile()
    private val list = col()
    private var openRow: Row? = null

    class Sum(val year: Int, val cost: Long, val count: Int)

    private fun entries(): List<Entry> {
        val c = app.car ?: return emptyList()
        if (kind != Log.ACTS) return c.work.filter { it.isRev == (kind == Log.REV) }.map { Entry(it.date, it.kind, it.cost, it.shop, it.note, it.km, it) }
        return c.docs.flatMapIndexed { i, d ->
            (listOfNotNull(d.end?.let { Past(it, d.cost, d.firm, d.len) }) + d.hist).map { Entry(paidOn(it.end, it.len), DOCS[i], it.cost, it.firm, tr("până pe {0}", Say.full(it.end)), 0, null) }
        }.sortedByDescending { it.date }
    }

    private fun draw(wanted: Int): Boolean {
        val all = entries()
        sums = all.groupBy { it.date.year }.map { (y, l) -> Sum(y, l.sumOf { it.cost }, l.size) }.sortedBy { it.year }
        if (sums.isEmpty()) return false
        // The newest year, or the one closest to the wanted one.
        year = if (wanted == 0) sums.last().year else sums.minByOrNull { Math.abs(it.year - wanted) }!!.year
        removeAllViews()
        add(chart().mark("chart"))
        head.removeAllViews()
        head.add(yearRow(), FILL, 50)
        add(head.mark("year bar"), top = 14, bottom = 12)
        add(list.mark("works"), bottom = 6)
        rows(all)
        return true
    }

    /** After something was changed or deleted. */
    fun again(y: Int = year) {
        if (!draw(y)) app.panel.shut()
    }

    /** Only the button and the list change with the year; the chart stays as it is. */
    fun pick(y: Int) {
        if (y == year) return
        year = y
        head.removeAllViews()
        head.add(yearRow(), FILL, 50)
        rows(entries())
        for (i in 0 until list.childCount) list.getChildAt(i).slideIn(dy = 12.dpf, time = 500, wait = i * 70L)
    }

    // ---------------------------------------------------------------- the chart

    private fun chart() = col {
        background = Look.cardIn(28)
        pad(17)
        val paid = sums.filter { it.cost > 0 }
        val hi = paid.maxByOrNull { it.cost }
        val lo = paid.minByOrNull { it.cost }?.takeIf { it.cost < hi!!.cost } // One year alone has nothing to be compared with.
        fun tag(x: Sum, words: String, main: Boolean) = row {
            gravity = Gravity.TOP
            add(View(context).face(Face(4, if (main) "bg ${kind.main}" else "bg ${Look.s("ffffff", "34433f")}; line 2 ${kind.main}")), 10, 10, top = 5, right = 9)
            add(col {
                add(Txt(Say.lei(x.cost), Look.t(16, 600, if (main) Tone.of(kind.text) else Look.ink, -.025f), 1.2f, 1), WRAP)
                add(Txt(tr(words, x.year), Look.t(12, tone = Look.muted), 1.3f, 1), WRAP)
            })
        }
        add(row {
            gravity = Gravity.TOP
            if (hi != null) add(tag(hi, if (lo != null) "cel mai mare, {0}" else "în {0}", true))
            space()
            if (lo != null) add(tag(lo, "cel mai mic, {0}", false))
        })
        add(Columns(sums, hi, lo, kind), FILL, 132, top = 16)
        contentDescription = tr("Costul pe ani, din {0} până în {1}. {2}", sums.first().year, sums.last().year, if (lo != null) tr("Cel mai mare {0} în {1}, cel mai mic {2} în {3}.", Say.lei(hi!!.cost), hi.year, Say.lei(lo.cost), lo.year) else "")
    }

    private fun yearRow() = row {
        val x = sums.first { it.year == year }
        val main = kind == Log.ACTS
        val tone = if (main) Look.onMain else Tone.of(kind.text)
        add(row {
            pad(21, 0, 16, 0)
            background = if (main) Look.main(25) else Face(25, "bg ${kind.soft}; line 1 ${kind.edge}; " + Look.s("sh 0 1 2 263046/.06; sh 0 6 14 263046/.08", "sh 0 1 2 000/.133; sh 0 6 14 000/.176"))
            add(Txt("$year", Look.t(20, 600, tone, -.03f), 1.4f, 1), right = 8)
            add(Sign("down", 20, tone))
            contentDescription = tr("Alege anul, acum {0}", year)
            tag = "year"
        }.press { openYears(it) }.mark("year button"), WRAP, 50)
        space()
        add(col {
            val big = Look.t(22, 600, gap = -.035f)
            add(Txt("", big, 1.15f, 1).say("", Say.nr(x.cost) to big, " " to Look.t(24), tr("lei") to Look.t(14, 500, Look.muted)).ended())
            add(Txt(Say.count(x.count, kind.one, kind.few), Look.t(13, tone = Look.muted)).ended())
        }, WRAP, right = 4)
    }

    private fun openYears(from: View) {
        if (app.years != null || app.moving) return
        Kit.buzz(this)
        app.years = Years(app, kind, sums.map { it.year }.reversed(), year, from, ::pick).also {
            app.add(it, FILL, FILL)
            it.open()
        }
    }

    // ---------------------------------------------------------------- the list

    private fun rows(all: List<Entry>) {
        list.removeAllViews()
        openRow = null
        all.filter { it.date.year == year }.forEach { list.add(Row(it), bottom = 8) }
    }

    /** Shows a service with its details. */
    fun show(w: Work, reveal: Boolean = false) {
        for (i in 0 until list.childCount) (list.getChildAt(i) as Row).let {
            if (it.entry.work !== w) return@let
            it.toggle(true)
            if (reveal) app.panel.reveal(it)
        }
    }

    private inner class Row(val entry: Entry) : Stack(true) {
        private val w = entry.work
        private val files = if (w == null) emptyList() else app.car!!.photos.filter { it.work === w }
        private val fold = Fold(more(), false)
        private val title: Stack
        var shrink = -1 // The height, while it is being deleted.

        init {
            line(false)
            pad(1)
            title = row {
                pad(10, 10, 16, 10)
                add(pile {
                    background = Face(19, Look.s("lin 160 ffffff ${kind.soft}@40 ${kind.edge}", if (kind == Log.FIX) "lin 160 8ea6d8 5a71a6; sh 0 0 0 6b82b8 1" else "lin 160 6b8d84 4e6761; sh 0 0 0 607f76 1"))
                    add(if (kind == Log.ACTS) paper(entry.kind, 64) else part(entry.kind, 64), 64, 64, at = MIDDLE)
                }, 72, 72, right = 13)
                add(col {
                    val day = Say.shortLong(entry.date)
                    val km = if (entry.km > 0) "${Say.nr(entry.km)} km" else ""
                    val rev = kind == Log.REV
                    add(Txt(if (rev) day else tr(entry.kind), Look.t(15, 600)))
                    val under = if (rev) km else listOf(Say.short(entry.date), km).filter { it.isNotEmpty() }.joinToString(" · ")
                    if (under.isNotEmpty()) add(Txt(under, Look.t(13, tone = Look.muted)))
                    if (rev && entry.note.isNotEmpty()) add(Flow(5, 5).apply {
                        entry.note.split(", ").forEach { add(Txt(tr(it), Look.t(12, tone = Look.c("2f3642", "d4ddd8"))).pad(9, 3).face(Face(10, "bg " + kind.soft)), WRAP, WRAP) }
                    }, top = 7) else if (entry.note.isNotEmpty()) add(Txt(entry.note, Look.t(13, tone = Look.c("3a414e", "cfd8d3"))))
                }, 0, right = 13, share = 1f)
                add(col {
                    gravity = Gravity.END
                    if (entry.cost > 0) add(Txt(Say.lei(entry.cost), Look.t(14, 600, Tone.of(kind.text)), lines = 1), WRAP)
                    if (files.isNotEmpty()) add(row {
                        add(Sign("clip", 14, Look.muted), right = 3)
                        add(Txt("${files.size}", Look.t(12, 500, Look.muted)))
                    }, WRAP, top = 5)
                }, WRAP)
            }
            title.isClickable = true
            title.setOnClickListener { toggle(!fold.isOpen) }
            title.contentDescription = title.words()
            add(title)
            add(fold)
        }

        private fun line(open: Boolean) {
            background = Face(26, "bg ${Look.s("ffffff", "34433f")}; line 1 ${if (open) kind.pale else kind.edge}; " + Look.s("sh 0 1 2 263046/.05; sh 0 5 12 263046/.06", "sh 0 1 2 000/.11; sh 0 5 12 000/.133"))
        }

        fun toggle(open: Boolean) {
            if (open) openRow?.takeIf { it !== this }?.toggle(false)
            openRow = if (open) this else null
            line(open)
            fold.set(open)
        }

        private fun more() = col {
            if (entry.shop.isNotEmpty()) add(row {
                pad(16, 7, 16, 5)
                add(Txt(tr("Făcut la"), Look.t(13, tone = Look.muted)), right = 16)
                add(Txt(entry.shop, Look.t(13)).ended(), 0, share = 1f)
            })
            if (w == null) return@col
            val c = app.car!!
            add(Flow(9, 9).apply {
                pad(16, 10, 16, 2)
                files.forEach { p ->
                    add(tile(p, 14, true).press { app.forms.photo(c, p, kind to year) }.named(tr("Deschide {0}", p.name ?: tr("factura"))), 62, 80)
                }
                add(col {
                    gravity = MIDDLE
                    background = Face(14, "bg ${kind.soft}; line 1 ${kind.edge}")
                    add(Sign("plus", 19, Tone.of(kind.text)), WRAP, bottom = 3)
                    add(Txt(tr("Poză, PDF"), Look.t(11, tone = Tone.of(kind.text)), 1.1f).centred())
                    contentDescription = tr("Adaugă o poză sau un PDF")
                }.press { app.forms.attachTo(c, w, this@History) }, 62, 80)
            })
            add(row {
                val b = { text: String, tone: Int, tap: (View) -> Unit -> button(text, null, null, tone, tap = tap).pad(16, 0) }
                add(b(tr("Modifică"), Look.ink) { app.forms.mend(c, w, year) }, WRAP, 44)
                space()
                add(sureButton(tr("Șterge"), tr("Apasă încă o dată"), { text, tap -> b(text, Look.bad, tap) }) { drop(c, w) }, WRAP, 44)
            })
        }

        private fun drop(c: Car, w: Work) {
            val end = {
                c.work.remove(w)
                c.photos.forEach { if (it.work === w) it.work = null } // Its invoices stay in "Documente".
                c.plan()
                app.refresh()
                again()
            }
            if (!Kit.lively) return end()
            val tall = height
            glide(320, PathInterpolator(.4f, 0f, .2f, 1f), end = end) {
                shrink = (tall * (1 - it)).toInt()
                seen = 1 - it
                scaleX = 1 - .1f * it
                scaleY = scaleX
                requestLayout()
            }
        }

        override fun onMeasure(w: Int, h: Int) {
            super.onMeasure(w, h)
            if (shrink >= 0) setMeasuredDimension(measuredWidth, shrink)
        }
    }

    companion object {
        fun open(app: Shell, kind: Log, year: Int = 0): History? {
            val log = History(app, kind)
            if (!log.draw(year)) {
                app.panel.shut()
                return null
            }
            app.panel.show(tr(kind.title)) { add(log) }
            return log
        }
    }
}

/** Columns for all the years, the dearest and the cheapest ones marked. */
private class Columns(private val sums: List<History.Sum>, private val hi: History.Sum?, private val lo: History.Sum?, private val kind: Log) : View(Kit.context) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.dpf
        color = Tone.of(kind.main)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = Kit.sp(12)
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
    }
    private val drop = Face(7, "bg 000; sh 0 4 16 ${kind.main}/.5")
    private val named = named(13)

    /** Which years get a number under them, when there are too many for all. */
    private fun named(room: Int): Set<Int> {
        val step = ceil(sums.size / room.toFloat()).toInt()
        val out = sums.indices.filter { (sums.size - 1 - it) % step == 0 }.toMutableSet()
        val a = sums.indexOf(hi)
        val b = sums.indexOf(lo)
        if (step > 1) for (i in listOf(a, b)) if (i >= 0) {
            out -= i - 1
            out -= i + 1
        }
        if (step == 1 || Math.abs(a - b) > 1) out += b
        out += a
        return out
    }

    override fun onDraw(canvas: Canvas) {
        val low = height - 19.dpf
        val step = width / sums.size.toFloat()
        val w = minOf(step * .62f, 18.dpf)
        val top = maxOf(1, hi?.cost ?: 1)
        val r = 7.dpf
        sums.forEachIndexed { i, x ->
            val mid = step * (i + .5f)
            val box = RectF(mid - w / 2, low - low * if (x.cost > 0) maxOf(.05f, x.cost / top.toFloat()) else 0f, mid + w / 2, low)
            brush.shader = null
            if (x.cost > 0 && x === lo) {
                brush.color = Tone.of(kind.soft)
                canvas.drawRoundRect(box, r, r, brush)
                box.inset(1.dpf, 1.dpf)
                canvas.drawRoundRect(box, r - 1.dpf, r - 1.dpf, edge)
            } else if (x.cost > 0) {
                val main = x === hi
                if (main && !Look.night) drop.shadowsAt(canvas, box, minOf(r, w / 2), 255)
                brush.shader = LinearGradient(0f, box.top, 0f, low, if (main) Tone.of(kind.main) else Look.c("c9cfd9", "52635f"), if (main) Tone.of(kind.pale) else Look.c("dde2e9", "495a55"), Shader.TileMode.CLAMP)
                canvas.drawRoundRect(box, r, r, brush)
            }
            if (i !in named) return@forEachIndexed
            val end = x === hi || x === lo
            text.typeface = Kit.font(if (end) 600 else 450)
            text.color = if (end) Look.ink else Look.faint
            canvas.drawText("%02d".format(x.year % 100), mid, height - 6.dpf - (text.fontMetrics.ascent + text.fontMetrics.descent) / 2, text)
        }
    }
}

/** Things beside each other that go on to the next row when there is no more room. */
class Flow(private val gapX: Number, private val gapY: Number) : Pile() {
    override fun onMeasure(w: Int, h: Int) {
        val room = MeasureSpec.getSize(w) - paddingLeft - paddingRight
        for (i in 0 until childCount) measureChildWithMargins(getChildAt(i), w, 0, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0)
        setMeasuredDimension(MeasureSpec.getSize(w), place(room, false) + paddingTop + paddingBottom)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        place(width - paddingLeft - paddingRight, true)
    }

    private fun place(room: Int, now: Boolean): Int {
        var x = 0
        var y = 0
        var tall = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (x > 0 && x + v.measuredWidth > room) {
                x = 0
                y += tall + gapY.dp
                tall = 0
            }
            if (now) v.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + v.measuredWidth, paddingTop + y + v.measuredHeight)
            x += v.measuredWidth + gapX.dp
            tall = max(tall, v.measuredHeight)
        }
        return y + tall
    }
}

/** A plain panel with nothing but the years. It opens as one soft circle from the button, and closes back into it. */
class Years(private val app: Shell, kind: Log, years: List<Int>, private var on: Int, private val from: View, private val pick: (Int) -> Unit) : Pile() {
    private val shade = View(context).apply { setBackgroundColor(Look.c("181e2c/.34", "0e1815/.56")) }
    private val lift = Pile()
    private val words = ArrayList<Pair<Txt, View>>()
    private val card = object : Pile() {
        var hole: Path? = null

        override fun draw(canvas: Canvas) {
            val h = hole ?: return super.draw(canvas)
            canvas.save()
            canvas.clipPath(h)
            super.draw(canvas)
            canvas.restore()
        }
    }
    private val scroll = object : ScrollView(context) {
        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(minOf(.66f * Kit.tall, 452f).dp, MeasureSpec.AT_MOST))

        override fun draw(canvas: Canvas) {
            canvas.translate(0f, scrollY.toFloat())
            cut(canvas)
            canvas.translate(0f, -scrollY.toFloat())
            super.draw(canvas)
        }
    }
    private var closing = false
    private val tone = Tone.of(kind.text)

    init {
        isClickable = true
        add(shade, FILL, FILL)
        shade.setOnClickListener { shut() }
        val columns = minOf(3, years.size)
        val wide = when (columns) {
            1 -> 168f
            2 -> 232f
            else -> minOf(Kit.wide - 64, 312f)
        }
        lift.add(card, FILL, WRAP)
        card.mark("years")
        add(lift, wide, WRAP, at = MIDDLE)
        card.background = Face(32, Look.s("bg ffffff; sh 0 18 68 181e2c/.2", "bg 3a4a46; rad 110% 130 50% 0 bee2ce/.12 bee2ce/0; in 1 d2e6e1/.34; sh 0 24 60 000/.5"))
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = OVER_SCROLL_NEVER
        scroll.rounded(32)
        scroll.addView(grid(columns, 0, 0, years.map { y ->
            col {
                gravity = MIDDLE
                val name = Txt("$y", Look.t(19, 450, Look.c("3a414e", "cfd8d3"), -.02f), lines = 1)
                val line = View(context).apply { setBackgroundColor(Tone.of(kind.main)) }
                add(name, WRAP, top = 9)
                add(line, 46, 2, top = 5)
                words += name to line
                contentDescription = "$y"
                tag = "y:$y"
                isClickable = true
                setOnClickListener { shut(y) }
            }
        }, 64).pad(14, 18))
        card.add(scroll, FILL, WRAP)
        if (years.size > 18) card.add(View(context).face(Face(0, 0, 32, 32, Look.s("lin 180 ffffff/0 ffffff@80", "lin 180 3a4a46/0 3a4a46@80"))), FILL, 46, at = Gravity.BOTTOM)
        mark(tone)
    }

    private fun mark(tone: Int) = words.forEach { (name, line) ->
        val mine = name.text.toString() == "$on"
        name.typeface = Kit.font(if (mine) 650 else 450)
        name.setTextColor(if (mine) tone else Look.c("3a414e", "cfd8d3"))
        line.alpha = if (mine) 1f else 0f
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean = closing || super.dispatchTouchEvent(e)

    private fun reach(): FloatArray {
        val a = IntArray(2)
        val b = IntArray(2)
        card.getLocationInWindow(a)
        from.getLocationInWindow(b)
        val x = b[0] + from.width / 2f - a[0]
        val y = b[1] + from.height / 2f - a[1]
        return floatArrayOf(x, y, hypot(max(x, card.width - x), max(y, card.height - y)) + 40.dp)
    }

    private fun circle(at: FloatArray, x: Float) {
        card.hole = Path().apply { addCircle(at[0], at[1], 24.dpf + (at[2] - 24.dpf) * x, Path.Direction.CW) }
        card.invalidate()
    }

    fun open() {
        scroll.post {
            val at = words.firstOrNull { it.first.text.toString() == "$on" }?.first?.parent as? View ?: return@post
            scroll.scrollTo(0, (at.parent as View).top + at.top - scroll.height / 2 + 32.dp)
        }
        if (!Kit.lively) return
        if (app.guide.on) return slideIn(time = 240)
        lift.alpha = 0f
        shade.alpha = 0f
        shade.animate().alpha(1f).setDuration(450).start()
        card.post {
            val at = reach()
            lift.animate().alpha(1f).setDuration(160).start()
            glide(620, PathInterpolator(.5f, 0f, .15f, 1f), end = {
                card.hole = null
                card.invalidate()
            }) { circle(at, it) }
            words.take(21).forEachIndexed { i, (name, _) -> name.slideIn(dy = 10.dpf, time = 520, wait = 210 + 45L * (i / 3)) }
        }
    }

    fun shut(y: Int = 0) {
        if (closing) return
        closing = true
        val end = {
            app.removeView(this)
            app.years = null
        }
        if (y != 0) {
            Kit.buzz(this)
            on = y
            mark(tone)
            pick(y) // Under the panel, so the list is already the right one when it is seen again.
        }
        if (!Kit.lively || app.guide.on) return end()
        val at = reach()
        glide(380, PathInterpolator(.5f, 0f, .2f, 1f), if (y != 0) 160 else 0, end) {
            circle(at, 1 - it)
            shade.alpha = 1 - it
            lift.alpha = if (it < .6f) 1f else 1 - (it - .6f) / .4f
        }
    }
}
