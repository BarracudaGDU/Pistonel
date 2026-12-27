package ro.pistonel.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.ScrollView
import kotlin.math.abs

/** The first-use guide. It explains every card on the real pages, says what its buttons do, then goes in through those buttons. */
class Guide(private val app: Shell) : Pile() {
    /** A lit place, in pixels of the screen. */
    private class Spot(val box: RectF, val round: Float)

    private class Seat(val scroll: ScrollView?, val by: Int, val to: Spot, val y: Float)

    var on = false
        private set
    var at = 0
        private set
    private var run = 0 // Each step that starts leaves the one before without a word.
    var busy = false
        private set
    private var here = emptyList<String>()
    private var steps = STOPS
    private var spot: Spot? = null
    private var dim: Dim? = null
    private var ring: Ring? = null
    private var tip: Stack? = null
    private var cars = mutableListOf<Car>()
    private var driver = mutableListOf<Paper>()
    private var licence = Doc()

    init {
        visibility = INVISIBLE
        isClickable = true
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean = on && super.dispatchTouchEvent(e)

    fun first() {
        if (app.host.store.getString("ghid", "").isNullOrEmpty()) open()
    }

    fun open() {
        if (on) return
        on = true
        cars = app.garage.cars
        driver = app.garage.driver
        licence = app.garage.licence
        val car = sampleCar()
        app.garage.example = true
        app.garage.cars = mutableListOf(car)
        app.garage.driver = mutableListOf()
        app.garage.licence = Doc(Day.today.plusDays(1990))
        app.reset()
        steps = STOPS.filter { it.fits(car) }
        here = emptyList()
        spot = null
        removeAllViews()
        dim = null
        ring = null
        tip = null
        animate().cancel()
        alpha = 1f
        visibility = VISIBLE
        app.behindGuide(true)
        show(0)
    }

    fun stop(then: () -> Unit = {}) {
        if (!on) return
        on = false
        run++
        busy = false
        app.host.store.edit().putString("ghid", "gata").apply()
        app.years?.shut()
        app.garage.example = false
        app.garage.cars = cars
        app.garage.driver = driver
        app.garage.licence = licence
        app.reset()
        app.behindGuide(false)
        val end = {
            if (!on) {
                visibility = INVISIBLE
                removeAllViews()
            }
        }
        if (Kit.lively) animate().alpha(0f).setDuration(400).withEndAction(end).start() else end()
        then()
    }

    private fun next() {
        if (busy) return
        Kit.buzz(this)
        if (steps[at].last) stop { app.forms.scan() } else show(at + 1)
    }

    private fun skip() {
        if (busy) return
        Kit.buzz(this)
        val s = steps[at]
        if (s.last || s.part == steps[0].part) return stop()
        show(steps.withIndex().first { it.index > at && it.value.part != s.part }.index)
    }

    // ---------------------------------------------------------------- waiting

    private fun later(ms: Long, act: () -> Unit) {
        val mine = run
        postDelayed({ if (mine == run && on) act() }, if (Kit.lively) ms else 0)
    }

    /** Where to look: what is on top holds it. */
    private fun find(mark: String): View? = marked(app.years ?: if (app.panel.isOpen) app.panel else app.top() ?: app.home, mark)

    private fun marked(v: View, mark: String): View? {
        if (v.visibility != VISIBLE) return null
        if (v.getTag(R.id.mark) == mark) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) marked(v.getChildAt(i), mark)?.let { return it }
        return null
    }

    private fun place(v: View): RectF {
        val a = IntArray(2)
        val b = IntArray(2)
        v.getLocationInWindow(a)
        getLocationInWindow(b)
        val k = v.matrix.mapRadius(1f)
        val x = (a[0] - b[0]).toFloat()
        val y = (a[1] - b[1]).toFloat()
        return RectF(x, y, x + v.width * k, y + v.height * k)
    }

    /** Goes on once the thing is on the page and it sits still. */
    private fun ready(mark: String, tries: Int = 180, was: RectF? = null, then: (View) -> Unit) {
        val v = find(mark)
        val now = if (v == null || v.width == 0 || app.moving || v.isLayoutRequested) null else place(v)
        if (now != null && was != null && abs(now.left - was.left) < 1 && abs(now.top - was.top) < 1 && abs(now.bottom - was.bottom) < 1) return then(v!!)
        if (tries == 0) {
            android.util.Log.e("Pistonel", "Ghidul s-a oprit la ${steps[at].title}: $mark")
            return stop()
        }
        val mine = run
        postDelayed({ if (mine == run && on) ready(mark, tries - 1, now, then) }, 50)
    }

    // ---------------------------------------------------------------- the light

    private fun corner(v: View): Float {
        val face = v.background as? Face ?: ((v as? ViewGroup)?.getChildAt(0)?.takeIf { v.childCount == 1 }?.background as? Face)
        return face?.corner ?: 0f
    }

    private fun around(v: View): Spot = Spot(place(v), corner(v))

    private val cut get() = app.cut.toFloat()

    /** The frame around what is lit. */
    private fun wrap(s: Spot): Spot {
        val q = s.box
        val w = width.toFloat()
        val round = if (s.round > 0) s.round else 16.dpf
        val room = if (s.round > 0) 7.dpf else 12.dpf
        // Round buttons sit close to the edges: their frame gets thinner on all sides at once, so it stays round and centred on them.
        if (q.height() < 60.dpf && round >= q.height() / 2 - 1.dpf) {
            val p = minOf(room, minOf(q.left, q.top, w - q.right) - 3.dpf)
            if (p >= 2.dpf) return Spot(RectF(q.left - p, q.top - p, q.right + p, q.bottom + p), q.height() / 2 + p)
        }
        val box = RectF(maxOf(6.dpf, q.left - room), maxOf(6.dpf + cut, q.top - room), minOf(w - 6.dpf, q.right + room), minOf(height - 6.dpf, q.bottom + room))
        return Spot(box, minOf(round + room, box.height() / 2, box.width() / 2))
    }

    /** The light goes from one place to the next: the two dark layers cross over, and the frame slides between them. */
    private fun light(s: Spot) {
        val from = spot
        val oldDim = dim
        val oldRing = ring
        val nowDim = add(Dim(s), FILL, FILL, index = 0)
        val nowRing = Ring()
        val room = 24.dp // For what shines around it.
        val p = LayoutParams(s.box.width().toInt() + 2 * room, s.box.height().toInt() + 2 * room)
        p.leftMargin = s.box.left.toInt() - room
        p.topMargin = s.box.top.toInt() - room
        nowRing.set(s, room.toFloat())
        nowRing.setOnClickListener { next() }
        addView(nowRing, if (tip?.parent === this) indexOfChild(tip) else childCount, p)
        dim = nowDim
        ring = nowRing
        spot = s
        if (!Kit.lively) {
            removeView(oldDim)
            removeView(oldRing)
            return
        }
        nowDim.alpha = 0f
        nowDim.animate().alpha(1f).setDuration(300).setInterpolator(LINE).start()
        oldDim?.animate()?.alpha(0f)?.setStartDelay(130)?.setDuration(300)?.setInterpolator(LINE)?.withEndAction { removeView(oldDim) }?.start()
        nowRing.alpha = 0f
        if (from == null) {
            nowRing.scaleX = 1.05f
            nowRing.scaleY = 1.08f
        } else onto(nowRing, s.box, from.box)
        nowRing.animate().alpha(1f).translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(460).setInterpolator(EASE).start()
        if (oldRing != null && from != null) {
            oldRing.isClickable = false
            val a = from.box
            oldRing.animate().alpha(0f).translationX(s.box.centerX() - a.centerX()).translationY(s.box.centerY() - a.centerY())
                .scaleX(s.box.width() / a.width()).scaleY(s.box.height() / a.height()).setDuration(420).setInterpolator(EASE).withEndAction { removeView(oldRing) }.start()
        }
    }

    private fun onto(v: View, a: RectF, b: RectF) {
        v.translationX = b.centerX() - a.centerX()
        v.translationY = b.centerY() - a.centerY()
        v.scaleX = b.width() / a.width()
        v.scaleY = b.height() / a.height()
    }

    private fun away(v: View?, ms: Long) {
        if (v == null) return
        v.isClickable = false
        if (!Kit.lively) return removeView(v)
        v.fade(0f, ms, curve = LINE)
        v.postDelayed({ removeView(v) }, ms)
    }

    private fun free() {
        away(dim, 190)
        away(ring, 190)
        dim = null
        ring = null
        spot = null
    }

    // ---------------------------------------------------------------- the way

    private fun scrollOf(v: View): ScrollView? {
        var x = v.parent
        while (x is View && x !== app) {
            if (x is ScrollView && x.getChildAt(0).height > x.height - x.paddingTop - x.paddingBottom) return x
            x = x.parent
        }
        return null
    }

    private fun roll(scroll: ScrollView?, by: Int) {
        if (scroll == null || by == 0) return
        if (Kit.lively) ObjectAnimator.ofInt(scroll, "scrollY", scroll.scrollY, scroll.scrollY + by).setDuration(420).apply { interpolator = EASE }.start() else scroll.scrollBy(0, by)
    }

    private fun ScrollView.room() = getChildAt(0).height + paddingTop + paddingBottom - height

    /** The light goes to a button, the button gives in, the dark lifts and the way is free. */
    private fun press(mark: String, then: (View) -> Unit) = ready(mark) { v ->
        val s = around(v)
        val scroll = scrollOf(v)
        val out = if (s.box.top < 8.dpf + cut) s.box.top - 80.dpf - cut else if (s.box.bottom > height - 8.dpf) s.box.bottom - height + 24.dpf else 0f
        val by = if (scroll == null) 0 else out.toInt().coerceIn(-scroll.scrollY, maxOf(0, scroll.room() - scroll.scrollY))
        val to = wrap(Spot(RectF(s.box).apply { offset(0f, -by.toFloat()) }, s.round))
        roll(scroll, by)
        val was = spot?.box
        val far = was == null || abs(was.left - to.box.left) + abs(was.top - to.box.top) + abs(was.width() - to.box.width()) + abs(was.height() - to.box.height()) > 4.dpf
        if (far) light(to)
        later(if (far) 480 else 0) {
            if (Kit.lively) v.animate().scaleX(.96f).scaleY(.96f).setDuration(150).withEndAction { v.animate().scaleX(1f).scaleY(1f).setDuration(150).start() }.start()
            Kit.buzz(this)
            later(230) { then(v) }
        }
    }

    private fun travel(to: List<String>, then: () -> Unit) {
        var same = 0
        while (same < here.size && here[same] == to.getOrNull(same)) same++
        if (here.size > same) {
            val door = DOORS.getValue(here.last())
            val left = { wait: Long ->
                here = here.dropLast(1)
                later(wait) { travel(to, then) }
            }
            if (door.isPage) return press("back") {
                free()
                later(190) {
                    app.back(true)
                    left(0)
                }
            }
            free()
            return later(120) {
                when (door.mark) {
                    "year button" -> app.years?.shut()
                    "doc row" -> (app.top() as? ActsPage)?.let { if (app.front >= 0) it.pick(app.front) }
                    else -> app.panel.shut()
                }
                left(if (door.mark == "year button" || door.mark == "doc row") 0 else 260)
            }
        }
        if (here.size == to.size) return then()
        val name = to[here.size]
        press(DOORS.getValue(name).mark) { v ->
            val go = {
                v.performClick()
                here = here + name
                later(0) { travel(to, then) }
            }
            if (name == "act") return@press go()
            free()
            later(190, go)
        }
    }

    // ---------------------------------------------------------------- the card with the words

    private fun card(i: Int): Stack = col {
        val s = steps[i]
        val part = steps.filter { it.part == s.part }
        val j = part.indexOf(s)
        val soft = Look.c("596171", "bccac4")
        val quiet = Look.c("4b5261", "c6d2cc")
        pad(16, 15, 16, 13)
        background = Face(
            28,
            Look.s(
                "bg f3f5f9; rad 120% 110 40% 0 ffffff ffffff/0; in 1.5 ffffff; sh 0 20 50 0a0e18/.34",
                "bg 364742; rad 120% 120 40% 0 a9d6bc/.2 a9d6bc/0; in 1.5 cee8da/.34; sh 0 20 50 060e0c/.5",
            ),
        )
        isClickable = true
        add(row {
            add(Logo(11), 36, 36, right = 11)
            add(col {
                add(Txt(tr(s.part) + if (part.size > 1) ", " + tr("{0} din {1}", j + 1, part.size) else "", Look.t(12, tone = soft)))
                add(Txt(tr(s.title), Look.t(17, 650, gap = -.03f), 1.2f), top = 1)
            }, 0, right = 11, share = 1f)
            add(roundButton("close", tr("Închide ghidul"), 44, 18, null, soft) {
                Kit.buzz(this@Guide)
                stop()
            }, 44, 44, top = -6, right = -9, bottom = -6)
        })
        if (s.text.isNotEmpty()) add(Txt(tr(s.text), Look.t(14, tone = quiet), 1.42f), top = 10)
        s.keys.forEachIndexed { q, (name, what) ->
            val ink = Look.t(13, 600)
            add(Txt("", ink, 1.35f).say("", tr(name) to ink, "  " + tr(what) to Look.t(13, tone = quiet)).pad(12, 8, 12, 9).face(Face(14, "bg " + Look.s("e6eaf1", "42544e"))), top = if (q == 0) 11 else 6)
        }
        add(row {
            part.indices.forEach { q ->
                val tone = if (q < j) "bg " + Look.s("7b8698", "a9d6bc") else if (q == j) "lin 90 ff9258 f4692a" else "bg " + Look.s("cbd2dd", "52655e")
                add(View(context).face(Face(2, tone)), 0, 4, left = if (q > 0) 5 else 0, share = 1f)
            }
        }, FILL, 4, top = 13, bottom = 10)
        add(row {
            if (i > 0) add(roundButton("back", tr("Pasul dinainte"), 40, 18, null, quiet) {
                if (busy) return@roundButton
                Kit.buzz(this@Guide)
                show(at - 1)
            }, 40, 44, left = -8, right = 4)
            val after = steps.drop(i).firstOrNull { it.part != s.part }
            val words = when {
                s.skip.isNotEmpty() -> tr(s.skip)
                s.part == steps[0].part -> tr("Sari peste")
                after == null || after.last -> tr("Sari la final")
                else -> tr("Sari la {0}", tr(after.part))
            }
            add(pile { add(Txt(words, Look.t(14, 550, quiet), lines = 1), WRAP, WRAP, at = Gravity.CENTER_VERTICAL) }.pad(6, 0).press { skip() }.named(words), WRAP, 44)
            space()
            add(row {
                pad(18, 0, 13, 0)
                val tone = Look.c("ffffff", "17302a")
                background = Face(22, Look.s("lin 180 3a4352 20262f; in 1.5 d6e2f8/.42; sh 0 6 14 20262f/.24", "lin 170 bde4cd 97caae"))
                add(Txt(tr(s.next), Look.t(14, 600, tone), lines = 1), right = 6)
                add(Sign("next", 16, tone, 1.8f))
                contentDescription = tr(s.next)
            }.press { next() }, WRAP, 44)
        })
    }

    /** The smallest scroll that leaves room for both the lit part and the text above or below it. */
    private fun seat(v: View, s: Spot, t: Float): Seat {
        val scroll = scrollOf(v)
        val inPanel = app.panel.isOpen
        val q = s.box
        val h = height.toFloat()
        val foot = if (inPanel || scroll == null) null else find("foot")
        val floor = if (foot != null) place(foot).top + 14.dpf else h - 13.dpf
        val gap = 21.dpf
        val lo = -(scroll?.scrollY ?: 0).toFloat()
        val hi = if (scroll == null) 0f else maxOf(0, scroll.room() - scroll.scrollY).toFloat()
        val edge = 13.dpf + cut
        val top = if (scroll == null) edge else maxOf(edge, place(scroll).top + if (inPanel) 13.dpf else 0f)
        fun clamp(x: Float, a: Float, b: Float) = maxOf(a, minOf(b, x))
        val under = clamp(0f, q.bottom - (h - t - gap - 12.dpf), q.top - top)
        val over = clamp(0f, q.bottom - floor, q.top - (t + gap + 12.dpf))
        val room = h - t - gap - 24.dpf - top
        fun cut(room: Float): Seat {
            val ends = if (v is ViewGroup) (0 until v.childCount).map { place(v.getChildAt(it)).bottom }.filter { it - q.top <= room } else emptyList()
            val end = ends.maxOrNull() ?: (q.top + room)
            return seat(v, Spot(RectF(q.left, q.top, q.right, q.top + maxOf(80.dpf, minOf(room, end - q.top))), s.round), t)
        }
        if (q.height() > room + 1) return cut(room)
        fun miss(by: Float, up: Boolean): Float {
            val y = q.top - by
            return if (up) maxOf(0f, t + gap + 12.dpf - y) + maxOf(0f, y + q.height() - floor) else maxOf(0f, y + q.height() + t + gap + 12.dpf - h) + maxOf(0f, top - y)
        }
        val (by, up) = listOf(clamp(under, lo, hi) to false, clamp(over, lo, hi) to true).sortedWith(compareBy<Pair<Float, Boolean>> { miss(it.first, it.second) }.thenBy { abs(it.first) }).first()
        val short = h - t - gap - 12.dpf - (q.top - hi)
        if (miss(by, up) > 2.dpf && short > 90.dpf && short < q.height()) return cut(short)
        val step = Math.round(by)
        val w = wrap(Spot(RectF(q).apply { offset(0f, -step.toFloat()) }, s.round))
        return Seat(scroll, step, w, maxOf(12.dpf + cut, minOf(h - t - 12.dpf, if (up) w.box.top - t - 14.dpf else w.box.bottom + 14.dpf)))
    }

    private fun show(i: Int) {
        run++
        busy = true
        at = i
        val s = steps[i]
        away(tip, 170)
        tip = null
        val land = { v: View ->
            val before = spot?.box?.top
            val now = card(i)
            val wide = minOf(Kit.wide - 28, 372f).dp
            now.measure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            val place = seat(v, around(v), now.measuredHeight.toFloat())
            light(place.to)
            roll(place.scroll, place.by)
            addView(now, LayoutParams(wide, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = place.y.toInt() })
            tip = now
            val from = if (before == null || abs(before - place.to.box.top) < 8.dpf) 16.dpf else if (before > place.to.box.top) 26.dpf else -26.dpf
            now.slideIn(dy = from, time = 400, wait = 110)
            now.accessibilityPaneTitle(tr(s.title))
            later(510) {
                busy = false
                if (s.shine) app.shine(150)
            }
        }
        val arrive = { ready(s.on) { land(it) } }
        if (here == s.way) arrive() else travel(s.way, arrive)
    }

    // ---------------------------------------------------------------- what is drawn

    private class Dim(s: Spot) : View(Kit.context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.c("121722/.64", "0c1613/.7") }
        private val hole = Path().apply { addRoundRect(s.box, s.round, s.round, Path.Direction.CW) }
        private val whole = Path()

        override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
            whole.rewind()
            whole.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
            whole.op(hole, Path.Op.DIFFERENCE)
        }

        override fun onDraw(canvas: Canvas) = canvas.drawPath(whole, paint)
    }

    /** The frame, which glows and sends a wave around it. */
    private class Ring : View(Kit.context) {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Tone.of("ff7a2e")
        }
        private val box = RectF()
        private val wave = RectF()
        private var round = 0f
        private var time = 0f
        private var beat: ValueAnimator? = null
        private val glow = Face(1, "bg ffffff/0; sh 0 0 22 ff7a2e/.75 3")

        fun set(s: Spot, room: Float) {
            box.set(room, room, room + s.box.width(), room + s.box.height())
            round = s.round
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Kit.lively) beat = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1900
                repeatCount = -1
                interpolator = LINE
                addUpdateListener {
                    time = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            beat?.cancel()
        }

        override fun onDraw(canvas: Canvas) {
            val up = 1 - abs(2 * time - 1)
            val seen = 1 - .58f * up * up * (3 - 2 * up)
            canvas.save()
            canvas.clipOutPath(Path().apply { addRoundRect(box, round, round, Path.Direction.CW) })
            glow.shadowsAt(canvas, box, round, (255 * seen).toInt())
            canvas.restore()
            for (q in 5 downTo 1) stroke(canvas, box, q * 1.6f, 3.2f, .07f * (6 - q) * seen) // The same light, inside.
            stroke(canvas, box, 0f, 3f, seen)
            if (time > 0 && time < .75f) {
                val x = WAVE.getInterpolation(time / .75f)
                wave.set(box)
                wave.inset(-9.dpf * x, -9.dpf * x)
                stroke(canvas, wave, 0f, 2f, .8f * (1 - x), 9.dpf * x)
            }
        }

        private fun stroke(canvas: Canvas, at: RectF, inset: Float, w: Float, seen: Float, more: Float = 0f) {
            line.strokeWidth = w.dpf
            line.alpha = (255 * seen).toInt()
            val d = inset.dpf + w.dpf / 2
            val r = maxOf(0f, round + more - d)
            canvas.drawRoundRect(at.left + d, at.top + d, at.right - d, at.bottom - d, r, r, line)
        }
    }

    companion object {
        private val EASE = PathInterpolator(.3f, .7f, .2f, 1f)
        private val LINE = LinearInterpolator()
        private val WAVE = PathInterpolator(.2f, .6f, .3f, 1f)
    }
}
