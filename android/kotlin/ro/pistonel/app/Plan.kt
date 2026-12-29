package ro.pistonel.app

import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import java.time.LocalDate

/** Something on a day of the calendar: an appointment, or the last day of a document or of the periodic service. */
class Mark(val date: LocalDate, val kind: String, val visit: Visit? = null) {
    val left: Int get() = Day.left(date)
    val name: String get() = if (visit != null) tr(kind) else if (kind == REV) tr("Termen pentru revizie") else tr("{0} expiră", tr(kind))

    /** Green for the periodic service, navy for repairs, brass for documents; orange only for a deadline that is close or gone. */
    val tone: Int get() = if (visit == null && left <= 30) Look.c("d4500f", "f6b797") else toneOf(kind)
}

private fun isAct(kind: String) = kind in DOCS || kind == LICENCE

private fun toneOf(kind: String) = if (kind == REV) Look.c("1f6f52", "8fcdaa") else if (isAct(kind)) Look.c("a5781d", "ecd59d") else Look.c("1f4fa8", "a9c0f4")

private val onTone get() = Look.c("ffffff", "17241f")

/** All that stands in the calendar of a car, by day; on the same day appointments come first. */
fun Car.marks(licence: Doc): List<Mark> = (
    visits.sortedBy { it.time }.map { Mark(it.date, it.kind, it) } + docs.mapIndexedNotNull { i, d -> d.end?.let { Mark(it, DOCS[i]) } } +
        listOfNotNull(lastRev?.let { Mark(it.date.plusDays(365), REV) }, licence.end?.let { Mark(it, LICENCE) })
    ).sortedBy { it.date }

private fun List<Mark>.on(day: LocalDate) = filter { it.date == day }

/** azi, mâine, în 9 zile */
fun soon(n: Int): String = if (n == 0) tr("azi") else if (n == 1) tr("mâine") else tr("în {0} {1}", n, Say.days(n))

private fun dated(day: LocalDate) = if (Say.lang == "hu") "${Say.shortLong(day).lowercase()}, ${Say.weekday(day)}" else "${Say.weekday(day)}, ${Say.shortLong(day)}"

private fun big(text: String) = text.replaceFirstChar { it.uppercaseChar() }

private fun picture(kind: String, side: Number): View = if (isAct(kind)) paper(kind, side) else part(kind, side, true)

// -------------------------------------------------------------------- on the car's page

/** The next three things to do at the service, each with its picture and its day. Documents have their own card. */
fun nextThree(c: Car, height: Float) = col {
    // Those that have passed and wait for an answer come first; the periodic service only until it has an appointment.
    val due = c.lastRev?.date?.plusDays(365)?.takeIf { c.visits.none { v -> v.kind == REV } }
    val all = (c.visits.sortedBy { it.time }.map { Mark(it.date, it.kind, it) } + listOfNotNull(due?.let { Mark(it, REV) })).sortedBy { it.date }
    all.take(3).forEachIndexed { q, x ->
        val name = tr(x.kind)
        val asked = x.visit != null && x.left < 0
        val near = asked || x.visit == null && x.left <= 30
        add(row {
            pad(4, 0, 8, 0)
            background = Face(11, "bg " + Look.s("f0f2f5", "4a5b56"))
            add(picture(x.kind, 24), 24, 24, right = 5)
            add(Txt(name, Look.t(if (name.length > 9) 11 else 12, 600, gap = if (name.length > 9) -.05f else -.025f), 1f, 1), 0, right = 4, share = 1f)
            val day = if (asked) tr("ai fost?") else if (x.left == 0) tr("azi") else if (x.left == 1) tr("mâine") else if (x.left < 0) tr("depășit") else if (x.left > 366) "${x.date.year}" else Say.short(x.date)
            add(Txt(day, Look.t(11.5f, 450, if (near) Look.c("c2460e", "f6b797") else Look.muted, -.02f), 1f, 1))
        }, FILL, height, top = if (q > 0) 4 else 0)
    }
    if (c.visits.isEmpty()) add(Txt(tr("Nicio programare"), Look.t(13, tone = Look.muted), lines = 1), left = 5, top = if (all.isEmpty()) 2 else 9)
}

// -------------------------------------------------------------------- the page

/** Two rings hold the leaf of a calendar. */
fun rings() = row {
    fun ring() = View(context).face(Face(4, "lin 90 6f7887 ffffff@45 8d96a4; sh 0 1 2 141a26/.4"))
    space(.24f)
    add(ring(), 7, 18)
    space(.52f)
    add(ring(), 7, 18)
    space(.24f)
}

private fun leaf(head: View, build: Stack.() -> Unit) = pile {
    add(col {
        background = Look.card(28)
        pad(1, 1, 1, 14)
        add(pile {
            background = Face(27, 27, 0, 0, Look.s("lin 180 e6c57f c99f4d", "lin 180 f0dcab dfc588"))
            add(head, FILL, FILL)
        }, FILL, 52)
        build()
    })
    add(rings(), FILL, 18, top = -8)
}

private val onBand get() = Look.c("2d2208", "3a2d0c")

/** What the two signs mean. */
private fun key() = row {
    gravity = MIDDLE
    add(Dot(Look.c("1f4fa8", "a9c0f4"), true), 12, 12, right = 7)
    add(Txt(tr("programare"), Look.t(12, tone = Look.muted)), right = 16)
    add(Dot(Look.c("a5781d", "ecd59d"), false), 12, 12, right = 7)
    add(Txt(tr("expirare sau termen"), Look.t(12, tone = Look.muted)))
}

private class Dot(tone: Int, private val full: Boolean) : View(Kit.context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tone
        if (!full) {
            style = Paint.Style.STROKE
            strokeWidth = 2.dpf
        }
    }

    override fun onDraw(canvas: Canvas) = canvas.drawCircle(width / 2f, height / 2f, width / 2f - if (full) 0f else 1.dpf, paint)
}

/** The service planner of a car: the year ahead, and what comes in it. */
class PlanPage(app: Shell, private val c: Car) : SubPage(app, tr(Shell.PLAN), c.name, tr("Înapoi la mașină"), bottom = 114) {
    init {
        val marks = c.marks(app.garage.licence)
        list.add(leaf(Txt(tr("Următoarele 12 luni"), Look.t(16, 600, onBand, -.01f), lines = 1).apply { gravity = MIDDLE }) {
            val first = Day.today.withDayOfMonth(1)
            val months = List(12) { i -> first.plusMonths(i.toLong()) }
            add(grid(3, 6, 6, months.map { m ->
                val here = marks.filter { it.date.withDayOfMonth(1) == m }
                monthCell(m, here).apply {
                    tag = "month:$m"
                    contentDescription = (listOf("${Say.month(m)} ${m.year}") + here.map { it.name }).joinToString(", ")
                }.press { app.forms.month(c, m) }
            }, 64), left = 9, top = 9, right = 9, bottom = 11)
            add(key())
        }.mark("year plan"), top = 12)
        val over = marks.filter { it.visit != null && it.left < 0 }
        val ahead = marks.filter { it.left >= 0 && it.left <= 366 }
        val next = ahead.firstOrNull { it.visit != null }
        val rest = ahead.filter { it !== next }
        // First those that have passed and wait for an answer.
        if (over.isNotEmpty()) list.add(lines(over), top = 14)
        if (next != null) list.add(hero(next), top = 14)
        if (next == null && over.isEmpty() || rest.isNotEmpty()) list.add(lines(rest) {
            add(Txt(tr("Urmează"), Look.t(16, 600, gap = -.01f)), top = 12, bottom = 6)
            if (next == null) add(Txt(tr("Când ai o programare la service, o pui aici și te anunț din timp."), Look.t(14, tone = Look.muted)), bottom = 10)
        }, top = 14)
        foot(mainButton(tr("Adaugă o programare"), "plus") { app.forms.plan(c) }.apply { tag = "plan" }.mark("plan add"))
    }

    private fun lines(marks: List<Mark>, head: Stack.() -> Unit = {}) = col {
        background = Look.card(28)
        pad(18, 4)
        head()
        marks.forEachIndexed { q, x ->
            if (q > 0) add(View(context).apply { setBackgroundColor(Look.hair) }, FILL, 1)
            add(line(x))
        }
    }

    private fun hero(x: Mark) = pile {
        val v = x.visit!!
        val face = if (x.kind == REV) Look.s("lin 155 2e7a5b 1a6148", "lin 155 4a7c65 376350") else if (isAct(x.kind)) Look.s("lin 155 8a6a24 5f4714", "lin 155 7d6b3f 5d4f2c") else Look.s("lin 155 2a5cba 12327a", "lin 155 5771ab 405789")
        background = Face(28, face + Look.s("; rad 104 104 R64 50% ffffff/.62 ffffff/.2@52 ffffff/0; in 1.5 ffffff/.4; sh 0 12 26 263046/.26", "; rad 104 104 R64 50% ffffff/.34 ffffff/.12@52 ffffff/0; in 1 ffffff/.24; sh 0 8 20 08120f/.22"))
        minimumHeight = 122.dp
        add(col {
            val ink = Look.t(44, 500, Look.onGreen, -.05f)
            add(Txt(tr(x.kind), Look.t(15, 600, Look.onGreen)))
            if (x.left < 2) add(Txt(big(soon(x.left)), Look.t(34, 500, Look.onGreen, -.04f), 1.3f, 1))
            else add(Txt("", ink, 1.1f, 1).say("", "${x.left}" to ink, " " to Look.t(24), Say.days(x.left) to Look.t(15, tone = Look.onGreen)))
            add(Txt(whenOf(v), Look.t(13, tone = Look.onGreen)), right = 100)
        }, FILL, WRAP, 18, 14, 14, 15, at = Gravity.CENTER_VERTICAL)
        add(picture(x.kind, 100), 100, 100, right = 14, at = Gravity.CENTER_VERTICAL or Gravity.END)
        contentDescription = words()
    }.press(.98f) { app.forms.visit(c, x.visit!!) }.mark("next visit")

    private fun line(x: Mark) = row {
        minimumHeight = 66.dp
        pad(0, 9)
        add(Dot(x.tone, x.visit != null), 12, 12, right = 12)
        val gone = x.left < 0
        add(col {
            add(Txt(x.name, Look.t(15, 600)))
            val under = if (x.visit != null) whenOf(x.visit) else if (x.kind == REV) "${Say.shortLong(x.date)}, ${tr("sau la {0} km", Say.nr(c.next))}" else Say.shortLong(x.date)
            add(Txt(under, Look.t(13, tone = Look.muted)))
        }, 0, right = 10, share = 1f)
        if (gone) add(Txt(big(tr("ai fost?")), Look.t(14, 600, Look.c("c2460e", "f6b797")), lines = 1))
        else if (x.left == 0) add(Txt(tr("Azi"), Look.t(20, 600, x.tone), lines = 1))
        else {
            val tone = if (x.visit == null && x.left <= 30) Look.c("c2460e", "f6b797") else Look.ink
            add(Txt("", Look.t(28, 500, tone, -.045f), 1.3f, 1).say("", "${x.left}" to Look.t(28, 500, tone, -.045f), " " to Look.t(13), Say.days(x.left) to Look.t(13, tone = Look.faint)))
        }
        contentDescription = words()
    }.apply { if (x.visit != null) press(.985f) { app.forms.visit(c, x.visit) } }
}

private fun whenOf(v: Visit) = "${dated(v.date)}, ${tr("ora {0}", v.time)}"

/** A month of the year ahead: its name, and the days that have something. */
private fun monthCell(month: LocalDate, marks: List<Mark>) = col {
    pad(10, 9, 6, 9)
    background = Face(16, if (marks.isEmpty()) "bg ffffff/0; line 1 " + Look.s("e3e7e0", "4a5c56") else "bg " + Look.s("f0f2f5", "4a5b56"))
    val tone = if (marks.isEmpty()) Look.muted else Look.ink
    add(Txt(Say.month(month), Look.t(13, if (marks.isEmpty()) 500 else 600, tone), 1.2f, 1))
    space(1f)
    add(row {
        gravity = Gravity.CENTER_VERTICAL
        marks.take(3).forEachIndexed { i, x -> add(DayMark(x), 24, 24, left = if (i > 0) 4 else 0) }
        if (marks.size > 3) add(Txt("+${marks.size - 3}", Look.t(11, 600, Look.muted), lines = 1), left = 2)
    }, WRAP, 24)
}

/** The number of a day, full or ringed. */
private class DayMark(private val mark: Mark) : View(Kit.context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val full = mark.visit != null
        paint.color = mark.tone
        paint.style = if (full) Paint.Style.FILL else Paint.Style.STROKE
        paint.strokeWidth = 2.dpf
        canvas.drawCircle(c, c, if (full) c else c - 1.dpf, paint)
        paint.style = Paint.Style.FILL
        if (full) paint.color = onTone
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Kit.font(600)
        paint.textSize = minOf(Kit.sp(12), 13.dpf)
        canvas.drawText("${mark.date.dayOfMonth}", c, c - (paint.ascent() + paint.descent()) / 2, paint)
    }
}

// -------------------------------------------------------------------- a month, in the panel

/** A whole month, with the chosen day under it. */
class MonthView(private val app: Shell, private val c: Car, private var month: LocalDate) : Stack(true) {
    private val marks = c.marks(app.garage.licence)
    private var day: LocalDate? = null

    init {
        choose()
        draw()
    }

    /** The first thing in it that is still ahead. */
    private fun choose() {
        day = marks.firstOrNull { it.date.withDayOfMonth(1) == month && it.left >= 0 }?.date
    }

    private fun again(change: () -> Unit) {
        Kit.buzz(this)
        app.panel.glide {
            change()
            draw()
        }
    }

    private fun draw() {
        removeAllViews()
        add(leaf(row {
            fun step(sign: String, name: String, by: Long) = roundButton(sign, name, 46, 22, null, onBand) {
                again {
                    month = month.plusMonths(by)
                    choose()
                }
            }
            pad(4, 0)
            add(step("back", tr("Luna dinainte"), -1), 46, 46)
            add(Txt(if (Say.lang == "hu") "${month.year}. ${Say.monthInText(month)}" else "${Say.month(month)} ${month.year}", Look.t(16, 600, onBand, -.01f), lines = 1).centred(), 0, share = 1f)
            add(step("next", tr("Luna următoare"), 1), 46, 46)
        }) {
            add(row { Say.weekdays.forEach { add(Txt(it, Look.t(13, tone = Look.faint), lines = 1).centred(), 0, share = 1f) } }, left = 9, top = 11, right = 9, bottom = 2)
            val skip = month.dayOfWeek.value - 1
            val cells: List<View> = List(skip) { View(context) } + List(month.lengthOfMonth()) { i ->
                val d = month.withDayOfMonth(i + 1)
                DayCell(d, marks.on(d), d == day).apply {
                    isClickable = true
                    isSelected = d == day
                    contentDescription = (listOf(dated(d)) + marks.on(d).map { it.name }).joinToString(", ")
                    setOnClickListener { again { day = if (d == day) null else d } }
                }
            }
            add(grid(7, 0, 0, cells, 44), left = 9, right = 9, bottom = 8)
            add(key())
        }, top = 10)
        day?.let { add(chosen(it), top = 12) }
    }

    private fun chosen(d: LocalDate) = row {
        pad(18, 14)
        background = Look.cardIn(24)
        add(col {
            add(Txt("${d.dayOfMonth}", Look.t(40, 600, gap = -.05f), 1f, 1).centred())
            add(Txt(Say.weekday(d), Look.t(13, tone = Look.faint), lines = 1).centred(), top = 4)
        }, 74)
        add(View(context).apply { setBackgroundColor(Look.hair) }, 1, FILL, 14, 0, 14)
        add(col {
            val here = marks.on(d)
            here.forEach { x ->
                add(col {
                    add(Txt(x.name, Look.t(15, 600)))
                    val under = if (x.visit != null) listOf(tr("ora {0}", x.visit.time), x.visit.shop).filter { it.isNotEmpty() }.joinToString(", ") else if (x.kind == REV) tr("sau la {0} km", Say.nr(c.next)) else ""
                    if (under.isNotEmpty()) add(Txt(under, Look.t(13, tone = Look.muted)))
                    if (x.visit != null) {
                        minimumHeight = 44.dp
                        contentDescription = words()
                        press(.985f) { app.forms.visit(c, x.visit) }
                    }
                }, bottom = 6)
            }
            if (here.isEmpty()) add(Txt(tr(if (d < Day.today) "Zi trecută" else "Zi liberă"), Look.t(14, tone = Look.muted)))
            if (d >= Day.today) add(row {
                minimumHeight = 40.dp
                add(Sign("plus", 18, Look.c("1f6f52", "b9e2ca"), 1.8f), right = 6)
                add(Txt(tr("Pune o programare aici"), Look.t(14, 600, Look.c("1f6f52", "b9e2ca"))), 0, share = 1f)
                contentDescription = tr("Pune o programare aici")
            }.press { app.forms.plan(c, day = d) })
        }, 0, share = 1f)
    }

    private class DayCell(private val day: LocalDate, here: List<Mark>, private val picked: Boolean) : View(Kit.context) {
        private val v = here.firstOrNull { it.visit != null }
        private val e = here.firstOrNull { it.visit == null }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = Kit.sp(15)
        }

        override fun onDraw(canvas: Canvas) {
            val x = width / 2f
            val y = height / 2f
            val r = 16.5f.dpf
            val today = day == Day.today
            fun ring(tone: Int, r: Float, w: Float) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = w
                paint.color = tone
                canvas.drawCircle(x, y, r - w / 2, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = v?.tone ?: Look.c("f0f2f5", "50635d")
            if (v != null || today) canvas.drawCircle(x, y, if (e != null && v != null) r - 3.5f.dpf else r, paint)
            if (e != null) ring(e.tone, r, 2.dpf)
            if (picked) ring(Look.ink, r + 4.dpf, 2.5f.dpf)
            text.typeface = Kit.font(if (v != null || e != null || today) 600 else 500)
            text.color = if (v != null) onTone else e?.tone ?: if (day < Day.today) Look.faint else Look.ink
            if (v == null && e == null && day < Day.today) text.alpha = 170
            val m = text.fontMetrics
            canvas.drawText("${day.dayOfMonth}", x, y - (m.ascent + m.descent) / 2, text)
        }
    }
}

/** What an opened appointment shows first: what it is for, and how long until it. */
fun visitFace(v: Visit) = pile {
    val face = if (v.kind == REV) Look.s("lin 155 2e7a5b 1a6148", "lin 155 4a7c65 376350") else if (isAct(v.kind)) Look.s("lin 155 8a6a24 5f4714", "lin 155 7d6b3f 5d4f2c") else Look.s("lin 155 2a5cba 12327a", "lin 155 5771ab 405789")
    background = Face(24, face + Look.s("; rad 104 104 R62 50% ffffff/.62 ffffff/.2@52 ffffff/0; in 1.5 ffffff/.4", "; rad 104 104 R62 50% ffffff/.34 ffffff/.12@52 ffffff/0; in 1 ffffff/.24"))
    minimumHeight = 112.dp
    val n = Math.abs(v.left)
    val ink = Look.t(50, 500, Look.onGreen, -.05f)
    add(
        if (v.left == 0 || v.left == 1) Txt(big(soon(v.left)), Look.t(34, 500, Look.onGreen, -.04f), 1.2f, 1)
        else if (v.left < 0) Txt(if (n == 1) big(tr("ieri")) else tr("Acum {0} {1}", n, Say.days(n)), Look.t(26, 500, Look.onGreen, -.03f), 1.2f, 2)
        else Txt("", ink, 1.1f, 1).say("", "$n" to ink, " " to Look.t(26), Say.days(n) to Look.t(15, tone = Look.onGreen)),
        FILL, WRAP, 20, 0, 116, at = Gravity.CENTER_VERTICAL,
    )
    add(picture(v.kind, 92), 92, 92, right = 16, at = Gravity.CENTER_VERTICAL or Gravity.END)
}
