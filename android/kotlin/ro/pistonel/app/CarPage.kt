package ro.pistonel.app

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.Gravity
import android.view.View
import java.time.LocalDate

/** The page of a car: what expires first, as a calendar open on that day, and the five ways further. */
class CarPage(app: Shell, private val c: Car) : Page(app) {
    override val scroll = Scroll(false)
    val films = ArrayList<Cine>()

    init {
        background = android.graphics.drawable.ColorDrawable(Look.ground)
        val cut = app.cut / Kit.density
        add(scroll, FILL, FILL)
        scroll.list.add(pile {
            add(View(context).face(Look.top()), FILL, cut + 330)
            add(col {
                val wipe = roundButton("bin", tr("Șterge mașina"), 46, 25, Face(99, "bg ffffff/.14" + Look.s("; line 1 ffffff/.24", "")), Look.onGreen) { app.forms.wipe(c) }
                add(bar(c.name, c.plate, tr("Înapoi la mașini"), { app.back() }, wipe.sized(46), GiveButton(false) { app.give() }.apply { tag = "give" }.sized(46)), FILL, 64, top = cut)
                add(dial(), FILL, 0, 16, 0, 16, share = 1f)
                add(tiles(), FILL, WRAP, 16, 0, 16, 20)
            }, FILL, FILL)
        }, FILL, 0, share = 1f)
    }

    override fun arrived() = films.forEach { it.roll() }

    override fun follow(old: Page) = films.zip((old as CarPage).films).forEach { (now, was) -> now.follow(was) }

    // ---------------------------------------------------------------- the calendar

    private fun dial() = pile {
        pad(0, 6, 0, DIAL - 6)
        val i = c.nearest
        val d = c.docs[i]
        val left = d.left
        val hot = left != null && left <= 30
        val tall = Kit.tall
        val wide = Kit.wide
        add(row {
            pad(4, 0, 6, 0)
            add(block(d.end ?: Day.today), minOf(190f, .44f * wide, .24f * tall), dialTall)
            add(col {
                val who = mapOf("Rovinietă" to "Rovinieta")[DOCS[i]] ?: DOCS[i]
                if (left == null) {
                    add(Txt(tr("Niciun act încă"), Look.t(14, tone = Look.onGreen)))
                    add(Txt(tr("Adaugă primul act"), Look.t(19, 600, Look.onGreen, -.02f), 1.25f), top = 4)
                } else {
                    val size = (.092f * tall).coerceIn(54f, 76f).let { if (tall < 700) 54f else it }
                    val days = Math.abs(left)
                    val unit = if (Say.lang == "hu") (if (left < 0) "napja" else "nap múlva") else Say.days(days)
                    val ink = Look.t(size, 600, if (hot) Look.c("ffab7a", "ffc3a3") else Look.onGreen, -.05f)
                    val glow = if (hot) Look.c("ff7832/.4", "ff7a34/.5") else Look.c("ffffff/0", "cfe4de/.32")
                    add(Txt(tr(if (left < 0) "{0} a expirat de" else if (left > 0) "{0} expiră în" else "{0} expiră", tr(who)), Look.t(14, tone = Look.onGreen)))
                    if (left == 0) add(Txt(tr("Azi"), Look.t(size * .62f, 600, ink.tone, -.03f), 1.3f, 1), top = 4) else add(Txt("", ink, 1f).say("", Say.nr(days) to Ink(size, 600, ink.tone, -.05f, glow), " " to Look.t(30), unit to Look.t(15, tone = Look.onGreen)), top = 4)
                    add(Gauge(left / d.len.toFloat(), hot), FILL, 8, top = 16).visibility = if (left > 0) View.VISIBLE else View.INVISIBLE
                }
            }, 0, left = 20, share = 1f)
        }.mark("dial"), FILL, WRAP, at = Gravity.CENTER_VERTICAL)
        contentDescription = words().ifBlank { tr(Shell.ACTS) }
        tag = "dial"
    }.press(.98f) { app.go(Shell.ACTS, it) }

    private fun block(day: LocalDate) = pile {
        val edge = Look.s("bg ffffff", "bg 34433f")
        fun sheet(extra: String) = View(context).face(Face(22, edge + extra))
        add(sheet(Look.s("; sh 0 0 0 cdd4df 1; sh 0 2 4 263046/.12; sh 0 20 32 263046/.2", "; sh 0 0 0 4f605c 1; sh 0 2 4 000/.263; sh 0 20 32 000/.44")), FILL, FILL, 3, 6, 3, -5)
        add(sheet(Look.s("; sh 0 0 0 d5dbe4 1", "; sh 0 0 0 4c5c58 1")), FILL, FILL, 1.5f, 3, 1.5f, -2.5f)
        add(col {
            background = Face(22, edge + Look.s("; sh 0 0 0 c3cbd7 1", "; sh 0 0 0 536460 1"))
            add(Txt(Say.monthInText(day), Look.t(13, 600, Look.c("2d2208", "3a2d0c"))).centred().pad(0, 13, 0, 7).face(Face(22, 22, 0, 0, Look.s("lin 180 e6c57f c99f4d", "lin 180 f0dcab dfc588"))))
            space()
            add(Txt("${day.dayOfMonth}", Look.t(minOf(96f, .12f * Kit.tall), 600, Look.c("15171c", "dfe7e2"), -.05f), 1f, 1).centred())
            space()
            add(Txt(Say.weekday(day), Look.t(13, tone = Look.faint)).centred(), bottom = 13)
        }, FILL, FILL)
        add(rings(), FILL, 18, top = -8)
    }

    // ---------------------------------------------------------------- the cards

    private fun tiles(): View {
        return col {
            add(grid(2, 12, 12, listOf(film("cheie", Shell.SERVICE), plans(), acts(), film("aparat", Shell.PAPERS)), tile))
            add(costs(), FILL, tile, top = 12)
        }
    }

    /** As tall as three rows of them leave the page whole; on short screens the page scrolls. */
    private val tile get() = ((Kit.tall - app.cut / Kit.density - 64 - DIAL - dialTall - 44) / 3).coerceIn(142f, 200f)
    private val dialTall get() = minOf(236f, .27f * Kit.tall)

    private fun plans() = card(Shell.PLAN) {
        head(Shell.PLAN)
        add(nextThree(c, ((tile - 43 - 10 - 8) / 3).coerceAtMost(38f)), FILL, WRAP, 9, 43, 9)
    }

    private fun Pile.head(name: String, film: Boolean = false) = add(row {
        add(Txt(tr(name), Look.t(15, 600), lines = 1), 0, share = 1f)
        add(Sign("next", 17, if (film) Look.c("3a414e", "c5dfd8") else Look.muted), 17, 17)
    }, FILL, WRAP, 14, 14, 14)

    private fun card(name: String, build: Pile.() -> Unit) = pile {
        background = Look.card(26)
        build()
        tag = "go:$name"
        contentDescription = tr(name)
    }.press(.97f) { app.go(name, it) }.mark("go:$name")

    private fun film(film: String, name: String) = card(name) {
        add(Cine(film).also { films += it }, FILL, FILL, 1, 1, 1, 1)
        head(name, true)
    }

    private fun acts() = card(Shell.ACTS) {
        head(Shell.ACTS)
        val gap = (.007f * Kit.tall).coerceIn(3f, 5f)
        val tall = ((tile - 53 - 3 * gap) / 4).coerceIn(20f, 28f)
        add(col {
            val own = app.garage.licence.takeIf { it.end != null } // Only once its day is known: here is room for what is written.
            (c.docs + listOfNotNull(own)).withIndex().sortedBy { it.value.left ?: Int.MAX_VALUE }.forEachIndexed { q, (i, doc) ->
                val d = doc.left
                val state = level(d)
                val value = if (d == null) tr("adaugă") else if (d < 0) tr("expirat") else if (d == 0) tr("azi") else if (d <= 30) "$d ${Say.days(d)}" else if (d > 366) "${doc.end!!.year}" else Say.short(doc.end!!)
                val on = if (state == "bad") Tone.of("ffffff") else if (state == "soon") Tone.of("1a0a02") else 0
                add(pile {
                    background = Face(
                        8,
                        when (state) {
                            "soon" -> Look.s("lin 100 ff9258 ff6f2c; line 1 be4a0e/.5; in 1 ffecda/.7; sh 0 4 12 ff6a24/.42", "lin 160 fac5a8 ee9f79; line 1 be4a0e/.5")
                            "bad" -> Look.s("bg c2281c; line 1 ccd3de", "bg ad5047; line 1 4f605c")
                            else -> Look.s("bg edf1e8", "bg 3f514c")
                        },
                    )
                    if (state.isEmpty()) {
                        add(Part((d ?: 0) / 365f, 8f, Look.c("c3d3c4", "4c7061")), FILL, FILL)
                        add(View(context).face(Face(8, "bg ffffff/0; line 1 " + Look.s("ccd3de", "4f605c"))), FILL, FILL)
                    }
                    add(row {
                        pad(9, 0)
                        add(Txt(tr(if (i == DOCS.size) LICENCE else DOCS[i]), Look.t(12, 500, if (on != 0) on else Look.c("3a404c", "f3f8f4")), 1f, 1), 0, right = 6, share = 1f)
                        add(Txt(value, Look.t(12, 500, if (on != 0) on else Look.ink), 1f, 1))
                    }, FILL, FILL)
                }, FILL, tall, top = if (q > 0) gap else 0)
            }
        }, FILL, WRAP, 9, 0, 9, 9, at = Gravity.BOTTOM)
    }

    private fun costs() = card(Shell.COSTS) {
        val all = c.paid()
        head(Shell.COSTS)
        add(Txt("", Look.t(12, tone = Look.muted), lines = 1).apply {
            val words = tr("<b>{0} lei</b> în total", Say.nr(all.sumOf { it.cost }))
            val parts = words.split("<b>", "</b>")
            say(parts[0], parts[1] to Look.t(14, 600), parts[2] to Look.t(12, tone = Look.muted))
        }, FILL, WRAP, 14, bottom = 15, right = 8, at = Gravity.BOTTOM)
        add(Months(all), FILL, FILL, 12, 44, 12, 38)
    }
}

private const val DIAL = 20 // What stands above and under the calendar.

fun <V : View> V.sized(side: Number): V = apply { layoutParams = android.widget.LinearLayout.LayoutParams(side.dp, side.dp) }

/** A part of a row, filled from the left. */
private class Part(private val share: Float, private val radius: Float, tone: Int) : View(Kit.context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tone }

    override fun onDraw(canvas: Canvas) {
        val w = width * share.coerceIn(0f, 1f)
        if (w > 0) canvas.drawRoundRect(0f, 0f, w, height.toFloat(), minOf(radius.dpf, w / 2), radius.dpf, paint)
    }
}

/** The time left of what was paid for. */
private class Gauge(private val share: Float, hot: Boolean) : View(Kit.context) {
    private val under = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tone.of("ffffff/.2") }
    private val over = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (hot) Tone.of("ff6f2c") else Look.c("d9b468", "ecd59d") }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        canvas.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2, h / 2, under)
        val w = width * share.coerceIn(0f, 1f)
        canvas.drawRoundRect(0f, 0f, w, h, minOf(h, w) / 2, h / 2, over)
    }
}

/** The last twelve months as columns; the dearest one is marked and named. */
private class Months(all: List<Paid>) : View(Kit.context) {
    private val sums = LongArray(12)
    private val top: Int
    private val name: String
    private val plain = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.c("c3d3c4", "5d7b6e") }
    private val best = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Kit.font(600)
        textSize = Kit.sp(12)
        color = Look.ink
        textAlign = Paint.Align.CENTER
    }

    init {
        val now = Day.today
        for (x in all) {
            val ago = (now.year - x.date.year) * 12 + now.monthValue - x.date.monthValue
            if (ago in 0..11) sums[11 - ago] += x.cost
        }
        val most = sums.max()
        top = if (most > 0) sums.indexOfFirst { it == most } else -1
        name = if (top < 0) "" else Say.monthTag(now.withDayOfMonth(1).minusMonths(11L - top))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val low = height - 16.dpf
        val step = width / 12f
        val w = step * .64f
        for (i in 0..11) {
            val h = low * if (top >= 0 && sums[i] > 0) maxOf(.09f, sums[i] / sums[top].toFloat()) else .05f
            val x = i * step + (step - w) / 2
            if (i == top) {
                best.shader = LinearGradient(0f, low - h, 0f, low, Look.c("0d3b2a", "f3e0b2"), Look.c("1f6b4d", "dcbf7e"), Shader.TileMode.CLAMP)
                if (!Look.night) MARK.shadowsAt(canvas, android.graphics.RectF(x, low - h, x + w, low), 4.dpf, 255)
            }
            canvas.drawRoundRect(x, low - h, x + w, low, 4.dpf, 4.dpf, if (i == top) best else plain)
        }
        if (top < 0) return
        val half = text.measureText(name) / 2
        val m = text.fontMetrics
        canvas.drawText(name, maxOf(half, minOf(top * step + step / 2, width - half)), height - 6.dpf - (m.ascent + m.descent) / 2, text)
    }

    companion object {
        private val MARK by lazy { Face(4, "bg 000; sh 0 4 12 2c3e66/.38") }
    }
}
