package ro.pistonel.app

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.ScrollView

/** A wide button: a sign, if any, and its name in the middle. */
fun button(text: String, sign: String?, face: Drawable?, tone: Int, size: Number = 14, signSize: Number = 19, gap: Number = 9, tap: (View) -> Unit): Stack = row {
    gravity = MIDDLE
    if (sign != null) add(Sign(sign, signSize, tone, 1.8f), right = gap)
    add(Txt(text, Ink(size, 600, tone), lines = 1))
    background = face
    named(text)
}.press(tap = tap)

/** The main button of a panel. */
fun mainButton(text: String, sign: String? = null, face: Drawable = Look.main(18), tone: Int = Look.onMain, tap: (View) -> Unit) = button(text, sign, face, tone, signSize = 20, tap = tap)

fun ghostButton(text: String, sign: String? = null, bad: Boolean = false, tap: (View) -> Unit) =
    button(text, sign, Look.ghost(18), if (bad) Look.bad else Look.deep, signSize = 20, tap = tap)

/** A button that asks once more before it does something that cannot be taken back. */
fun sureButton(text: String, ask: String, make: (String, (View) -> Unit) -> Stack, act: () -> Unit): Stack {
    var asked = false
    lateinit var name: Txt
    val b = make(text) { b ->
        if (asked) return@make act()
        asked = true
        name.say(ask)
        b.contentDescription = ask
        Kit.buzz(b)
        b.postDelayed({
            asked = false
            name.say(text)
            b.contentDescription = text
        }, 3500)
    }
    name = b.getChildAt(b.childCount - 1) as Txt
    return b
}

fun roundButton(sign: String, name: String, side: Number, signSize: Number, face: Drawable?, tone: Int, tap: (View) -> Unit): Pile = pile {
    add(Sign(sign, signSize, tone, if (signSize.toFloat() == 25f) 2.1f else 1.6f), signSize, signSize, at = MIDDLE) // The signs in the title are thicker.
    background = face
    named(name)
    minimumWidth = side.dp
    minimumHeight = side.dp
}.press(tap = tap)

/** The button with which a form is saved: its name leaves and a tick is drawn in its place. */
class SaveButton(text: String, face: Drawable, private val tone: Int, tap: () -> Unit) : Pile() {
    private val name = Txt(text, Ink(14, 600, tone), lines = 1)
    private val tick = Tick(tone)
    var done = false
        private set

    init {
        background = face
        named(text)
        add(name, WRAP, WRAP, at = MIDDLE)
        add(tick, 26, 26, at = MIDDLE)
        press { if (!done && isEnabled) tap() }
    }

    fun say(text: String) {
        name.say(text)
        named(text)
    }

    override fun setEnabled(on: Boolean) {
        super.setEnabled(on)
        seen = if (on) 1f else .5f
    }

    /** Draws the tick, then goes on. */
    fun finish(then: () -> Unit) {
        if (done) return
        done = true
        Kit.buzz(this)
        if (!Kit.lively) return then()
        name.animate().alpha(0f).translationY(-14.dpf).setDuration(300).setInterpolator(Kit.OUT).start()
        tick.draw()
        postDelayed(then, 620)
    }
}

private class Tick(tone: Int) : View(Kit.context) {
    private val whole = Path(Signs.path("check"))
    private val measure = PathMeasure(whole, false)
    private val part = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = tone
    }
    private var at = 0f

    fun draw() = ValueAnimator.ofFloat(0f, 1f).run {
        startDelay = 120
        duration = 400
        addUpdateListener {
            at = it.animatedValue as Float
            invalidate()
        }
        start()
    }

    override fun onDraw(canvas: Canvas) {
        if (at == 0f) return
        canvas.scale(width / 24f, height / 24f)
        part.rewind()
        measure.getSegment(0f, measure.length * at, part, true)
        canvas.drawPath(part, paint)
    }
}

/** The sign for a gift, in the corner of every main page. Two waves leave it when a page is opened. */
class GiveButton(onBench: Boolean, tap: (View) -> Unit) : Pile() {
    private val sign: Sign
    private val waves = List(2) { Wave() }

    init {
        val side = if (onBench) 44 else 46
        val signSize = if (onBench) 19 else 25
        background = Face(
            99,
            if (Look.night) "bg 18211e/.86" + if (onBench) "; sh 0 0 0 fff/.12 1; sh 0 4 12 000/.3" else ""
            else if (onBench) SKIN else "lin 180 ffffff f3f5f9; sh 0 5 14 081e14/.22",
        )
        minimumWidth = side.dp
        minimumHeight = side.dp
        waves.forEach { add(it, FILL, FILL) }
        sign = add(Sign("give", signSize, Look.c("cf1f2e", "ff5a55"), if (onBench) 1.6f else 2.1f), signSize, signSize, at = MIDDLE)
        named(tr("Susține Pistonel"))
        press(tap = tap)
    }

    fun shine() {
        if (!Kit.lively) return
        waves.forEachIndexed { i, w ->
            w.alpha = 0f
            w.scaleX = 1f
            w.scaleY = 1f
            ValueAnimator.ofFloat(0f, 1f).run {
                startDelay = i * 1100L
                duration = 1600
                interpolator = PathInterpolator(.2f, .6f, .3f, 1f)
                addUpdateListener {
                    val x = it.animatedValue as Float
                    w.alpha = if (x < .45f) 1 - x / 3 else .85f * (1 - (x - .45f) / .55f)
                    w.scaleX = 1 + .6f * x
                    w.scaleY = w.scaleX
                }
                start()
            }
        }
        ValueAnimator.ofFloat(0f, 2f).run {
            duration = 2200
            interpolator = null
            addUpdateListener {
                val x = (it.animatedValue as Float) % 1f
                val up = if (x < .25f) x / .25f else if (x < .55f) 1 - (x - .25f) / .3f else 0f
                sign.scaleX = 1 + .16f * up * up * (3 - 2 * up)
                sign.scaleY = sign.scaleX
            }
            start()
        }
    }

    private class Wave : View(Kit.context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        init {
            alpha = 0f
        }

        override fun onDraw(canvas: Canvas) {
            val r = width / 2f
            paint.color = Tone.of("ffffff/.3")
            paint.strokeWidth = 7.dpf
            canvas.drawCircle(r, r, r - 1.dpf, paint)
            paint.color = Tone.of("ffffff")
            paint.strokeWidth = 2.5f.dpf
            canvas.drawCircle(r, r, r - 1.25f.dpf, paint)
        }
    }

    companion object {
        const val SKIN = "bg ffffff/.78; sh 0 0 0 263046/.1 1; sh 0 4 12 263046/.14"
        const val SKIN_NIGHT = "bg 33433f/.82; sh 0 0 0 fff/.12 1; sh 0 4 12 000/.3"
    }
}

/** What stands over the top of a page: the way back, the title, and what is on the right. */
fun bar(title: String, sub: String, backName: String, back: () -> Unit, vararg right: View): Stack = row {
    val face = Face(99, Look.s("lin 180 ffffff f3f5f9; sh 0 0 0 263046/.1 1; sh 0 5 14 263046/.18", "lin 160 eef5ef cfe3d6; sh 0 5 14 08120f/.28"))
    pad(12, 0)
    add(roundButton("back", backName, 50, 25, face, Look.c("0d3b2a", "17302a")) { back() }.apply { tag = "back" }.mark("back"), 50, 50)
    add(col {
        add(Txt(title, Ink(16, 600, Look.onGreen, -.02f), 1.25f, 1))
        add(Txt(sub, Ink(12, 450, Look.onGreen), lines = 1))
    }, 0, left = 12, right = 12, share = 1f)
    right.forEachIndexed { i, v ->
        val size = v.layoutParams
        add(v, left = if (i > 0) 12 else 0)
        if (size != null) v.layoutParams.apply {
            width = size.width
            height = size.height
        }
    }
}

/** A page that scrolls under the title; what goes up fades out before it reaches it. */
class Scroll(private val fade: Boolean) : ScrollView(Kit.context) {
    val list = col()
    private val mask = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private var from = 0f
    private var to = 0f
    var onScroll: ((Int) -> Unit)? = null
    var startAt = 0 // Where a page that was drawn again has to stand.

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (startAt > 0) scrollTo(0, startAt)
        startAt = 0
    }

    init {
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        clipChildren = false
        isFillViewport = true
        addView(list, FILL, WRAP)
    }

    /** Where the title ends, from the top of the screen. */
    fun under(top: Int) {
        from = (top + 56.dp).toFloat()
        to = (top + 71.dp).toFloat()
        mask.shader = LinearGradient(0f, from, 0f, to, 0, -0x1000000, Shader.TileMode.CLAMP)
    }

    /** Brings something of the page into sight, below the title. */
    fun reveal(view: View) {
        val r = android.graphics.Rect(0, 0, view.width, view.height)
        offsetDescendantRectToMyCoords(view, r)
        if (r.bottom > scrollY + height - paddingBottom) smoothScrollTo(0, r.bottom - height + 24.dp) else if (r.top < scrollY + to) smoothScrollTo(0, r.top - to.toInt() - 8.dp)
    }

    override fun onScrollChanged(l: Int, t: Int, oldL: Int, oldT: Int) {
        super.onScrollChanged(l, t, oldL, oldT)
        onScroll?.invoke(t)
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (!fade || scrollY == 0) return super.dispatchDraw(canvas)
        val y = scrollY.toFloat()
        val w = width.toFloat()
        canvas.save()
        canvas.clipRect(-w, y + to, 2 * w, y + height + 200.dpf)
        super.dispatchDraw(canvas)
        canvas.restore()
        val layer = canvas.saveLayer(0f, y + from, w, y + to, null)
        super.dispatchDraw(canvas)
        canvas.translate(0f, y)
        canvas.drawRect(0f, from, w, to, mask)
        canvas.restoreToCount(layer)
    }
}

/** A name and its value on one row. */
fun fact(name: String, value: String, line: Boolean, tall: Number = 46): Stack = col {
    if (line) add(View(context).apply { setBackgroundColor(Look.hair) }, FILL, 1)
    add(row {
        minimumHeight = tall.dp
        add(Txt(name, Look.t(14, tone = Look.muted)), right = 16)
        add(Txt(value, Look.t(14, 500)).ended(), 0, share = 1f)
    })
}

fun hint(text: String): Txt = Txt(text, Look.t(14, tone = Look.muted))

/** A small note in the middle. */
fun note(text: String): Txt = Txt(text, Look.t(12, tone = Look.note)).centred()

/** What did not work, in red. */
fun wrong(text: String): Txt = Txt(text, Look.t(13, tone = Look.bad))

/** Opens or closes what is under a row. */
class Fold(val body: View, open: Boolean) : Pile() {
    private var at = if (open) 1f else 0f
    var isOpen = open
        private set

    init {
        add(body)
        body.visibility = if (open) VISIBLE else INVISIBLE
        clipChildren = false
    }

    fun set(open: Boolean, quick: Boolean = false) {
        if (open == isOpen) return
        isOpen = open
        body.visibility = VISIBLE
        val end = if (open) 1f else 0f
        if (quick || !Kit.lively) {
            at = end
            body.seen = end
            if (!open) body.visibility = INVISIBLE
            requestLayout()
            return
        }
        ValueAnimator.ofFloat(at, end).run {
            duration = 430
            interpolator = Kit.OUT
            addUpdateListener {
                if (isOpen != open) return@addUpdateListener cancel()
                at = it.animatedValue as Float
                body.seen = at
                if (!open && at == 0f) body.visibility = INVISIBLE
                requestLayout()
            }
            start()
        }
    }

    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        setMeasuredDimension(measuredWidth, Math.round(body.measuredHeight * at))
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (at == 1f) return super.dispatchDraw(canvas)
        canvas.save()
        canvas.clipRect(-40.dp, 0, width + 40.dp, height) // Room at the sides, so the shadow of a button is not cut.
        super.dispatchDraw(canvas)
        canvas.restore()
    }
}

/** A choice between two or three words, with a tile that slides under the chosen one. */
class Seg(
    private val names: List<Pair<String, String>>, chosen: String, ground: Drawable, private val tile: Drawable, private val on: Ink, private val off: Ink, private val pick: (String, View) -> Unit,
) : Pile() {
    private val under = View(context).face(tile)
    private val words = names.map { (_, name) -> Txt(name, off, lines = 1) }
    var value = chosen
        private set

    init {
        background = ground
        pad(4)
        add(under, 10, 44)
        add(row {
            names.forEachIndexed { i, (key, name) ->
                add(pile {
                    add(words[i], WRAP, WRAP, at = MIDDLE)
                    named(name)
                    isClickable = true
                    setOnClickListener { choose(key, this) }
                }, 0, 44, share = 1f)
            }
        })
        paint()
    }

    private fun paint() = names.forEachIndexed { i, (key, _) ->
        val ink = if (key == value) on else off
        words[i].setTextColor(ink.tone)
        words[i].typeface = Kit.font(ink.weight)
        (words[i].parent as? View)?.isSelected = key == value
    }

    private fun choose(key: String, from: View) {
        if (key == value) return
        value = key
        Kit.buzz(this)
        paint()
        val x = place()
        if (Kit.lively) under.animate().translationX(x).setDuration(500).setInterpolator(Kit.OUT).start() else under.translationX = x
        pick(key, from)
    }

    private fun place() = names.indexOfFirst { it.first == value } * (width - 8.dp) / names.size.toFloat()

    override fun onMeasure(w: Int, h: Int) {
        under.layoutParams.width = (MeasureSpec.getSize(w) - 8.dp) / names.size
        super.onMeasure(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        super.onSizeChanged(w, h, oldW, oldH)
        under.translationX = place()
    }
}

/** The light choice, used in the settings and for "when". */
fun lightSeg(names: List<Pair<String, String>>, chosen: String, navy: Boolean = false, pick: (String, View) -> Unit) = Seg(
    names, chosen, Face(18, "bg " + Look.s("f0f2f5", if (navy) "3e4e4a" else "425751")),
    Face(15, Look.s("bg ffffff; sh 0 1 5 263046/.16", "bg ${if (navy) "4d6396" else "526c65"}; sh 0 1 5 000/.353")), Look.t(14, 500), Look.t(14, 500), pick,
)

/** Moves a view in from a side, faintly. */
fun View.slideIn(dx: Float = 0f, dy: Float = 0f, time: Long = 420, wait: Long = 0) {
    if (!Kit.lively) return
    seen = 0f
    translationX = dx
    translationY = dy
    fade(1f, time, wait)
    animate().translationX(0f).translationY(0f).setDuration(time).setStartDelay(wait).setInterpolator(Kit.OUT).withEndAction { animate().startDelay = 0 }.start()
}

fun Stack.endRow(): Stack = apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END }
