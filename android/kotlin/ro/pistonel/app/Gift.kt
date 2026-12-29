package ro.pistonel.app

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.MotionEvent
import android.view.View

/**
 * The question for a gift: a card with a cylinder in it, whose piston pushes up a heart. It comes by itself at the first opening of the app and at every second one
 * after it, unless it is turned off in the settings; the button with the hand opens it at any time.
 */
class Gift(private val app: Shell) : Pile() {
    var isOpen = false
        private set
    private var due = false // It has to come at this opening, once nothing else goes on.
    private var calm = 0
    private var pump: Pump? = null
    private val look = Runnable { look() }
    private val store get() = app.host.store

    var wanted: Boolean
        get() = store.getBoolean(WANTED, true)
        set(value) = store.edit().putBoolean(WANTED, value).apply()

    init {
        visibility = INVISIBLE
    }

    // ---------------------------------------------------------------- when it comes

    /** The app was opened: started, or brought back after a while. */
    fun opened() {
        val n = store.getInt(COUNT, 0) + 1
        store.edit().putInt(COUNT, n).apply()
        due = n % 2 == 1
        wake()
    }

    fun wake() {
        sleep()
        if (due) postDelayed(look, 900)
    }

    fun sleep() {
        calm = 0
        removeCallbacks(look)
    }

    /** Only over the first page, when it is still and nothing is asked or read there: never over the guide, a form or the panel of a newer version. */
    private fun look() {
        if (!due) return
        if (!wanted || app.garage.broken) return Unit.also { due = false }
        val free = app.garage.met && hasWindowFocus() && !app.busy && !app.moving && app.view.isEmpty()
        calm = if (free) calm + 1 else 0
        if (calm < 2) return Unit.also { postDelayed(look, 450) }
        open()
    }

    // ---------------------------------------------------------------- the card

    fun open() {
        if (isOpen) return
        due = false
        isOpen = true
        build()
        visibility = VISIBLE
        animate().cancel()
        alpha = 1f
        if (!Kit.lively) return
        getChildAt(0).run {
            alpha = 0f
            animate().alpha(1f).setDuration(300).start()
        }
        getChildAt(1).slideIn(dy = 60.dpf, time = 500)
        pump?.play(true)
    }

    fun shut() {
        if (!isOpen) return
        isOpen = false
        val end = {
            if (!isOpen) {
                visibility = INVISIBLE
                removeAllViews()
                pump = null
            }
        }
        if (Kit.lively) animate().alpha(0f).setDuration(220).withEndAction(end).start() else end()
    }

    /** In the colours and the words of now. */
    fun repaint() {
        if (isOpen) build()
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean = isOpen && super.dispatchTouchEvent(e)

    private fun build() {
        removeAllViews()
        val low = Kit.tall < 700
        add(View(context).apply {
            setBackgroundColor(Look.c("181e2c/.55", "0a1210/.65"))
            contentDescription = tr("Închide")
            setOnClickListener { shut() }
        }, FILL, FILL)
        add(pile {
            isClickable = true
            add(View(context).face(Look.gift()), FILL, FILL, top = Pump.OVER)
            add(col {
                pad(20, 0, 20, if (low) 6 else 12)
                val main = Look.t(if (low) 25 else 27, 600, Look.onGreen, -.035f)
                val soft = Look.c("dcebe2", "e3ede7")
                add(Txt(tr("Dă-i un impuls lui Pistonel"), main, 1.14f).centred().evenly())
                add(Txt(tr("E gratuit și fără reclame. Dacă ți-e de folos, poți dona cât vrei."), Look.t(15, tone = soft)).centred().evenly(), top = 9)
                add(button(tr("Donează pe Ko-fi"), "give", Face(27, Look.s("bg d9b468; in 1.5 ffffff/.4; sh 0 8 18 000/.25", "bg ecd59d; in 1.5 ffffff/.4; sh 0 8 18 000/.25")), Look.c("0d3b2a", "3a2d0c"), 16, 20) {
                    app.host.openGift()
                    shut()
                }.mark("gift"), FILL, if (low) 50 else 54, top = if (low) 14 else 18)
                add(button(tr("Poate altă dată"), null, null, Look.onGreen) { shut() }, FILL, 46, top = 2)
                add(Txt(tr("Poți opri acest popup din Setări."), Look.t(14, 500, Look.onGreen)).centred().evenly(), top = 2, bottom = 4)
                add(Txt(tr("Plata se face pe ko-fi.com."), Look.t(12, tone = soft)).centred(), bottom = 6)
            }, FILL, WRAP, top = Pump.OVER + if (low) 164 else 174)
            pump = add(Pump().apply {
                contentDescription = "Pistonel"
                setOnClickListener {
                    Kit.buzz(this)
                    play(false)
                }
            }, FILL, Pump.OVER + 170)
        }, minOf(340f, Kit.wide - 40), WRAP, top = app.cut / Kit.density / 2, at = MIDDLE)
    }

    private fun Txt.evenly() = apply { if (android.os.Build.VERSION.SDK_INT >= 29) breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED }

    companion object {
        private const val COUNT = "porniri"
        private const val WANTED = "donare"
    }
}

/** The cylinder cut into the card, the piston in it and the heart above. */
private class Pump : View(Kit.context) {
    private val piston = Pics.asset("picto/pistonul.webp")
    private val heart = Pics.asset("picto/inima.webp")
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val wall = Paint()
    private val hole = Paint()
    private val lower = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val at = RectF()
    private var run: ValueAnimator? = null
    private var first = true
    private var time = END // In milliseconds, since it started.

    init {
        if (Look.night) paint.colorFilter = Pics.dim(.92f)
    }

    fun play(first: Boolean) {
        if (!Kit.lively) return
        this.first = first
        run?.cancel()
        time = 0f
        run = ValueAnimator.ofFloat(0f, END).apply {
            duration = END.toLong()
            interpolator = null
            addUpdateListener {
                time = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        run?.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val x = w / 2f - 62.dpf
        fun tones(vararg t: String) = t.map { Tone.of(it) }.toIntArray()
        val edge = 7f / 124
        wall.shader = LinearGradient(
            x, 0f, x + 124.dpf, 0f, if (Look.night) tones("53625c", "c6d2cc", "66756f", "66756f", "c6d2cc", "53625c") else tones("73807a", "f4f8f6", "87938e", "87938e", "f4f8f6", "73807a"),
            floatArrayOf(0f, 3f / 124, edge, 1 - edge, 1 - 4f / 124, 1f), Shader.TileMode.CLAMP,
        )
        hole.shader = LinearGradient(x, 0f, x + 124.dpf, 0f, if (Look.night) tones("0a1512", "1a2e28", "0a1512") else tones("03130d", "0b2c20", "03130d"), null, Shader.TileMode.CLAMP)
        lower.shader = LinearGradient(0f, (OVER + 100).dpf, 0f, (OVER + 164).dpf, -0x1000000, 0, Shader.TileMode.CLAMP)
    }

    /** A value that goes through [points], each a moment and what it is then, slowing down at every one of them. */
    private fun along(vararg points: Float): Float {
        if (time <= points[0]) return points[1]
        for (i in 2 until points.size step 2) if (time < points[i]) {
            val q = (time - points[i - 2]) / (points[i] - points[i - 2])
            return points[i - 1] + (points[i + 1] - points[i - 1]) * q * q * (3 - 2 * q)
        }
        return points.last()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val top = OVER.dpf // The upper edge of the card.
        val layer = canvas.saveLayer(x - 62.dpf, 0f, x + 62.dpf, height.toFloat(), null)
        canvas.drawRect(x - 62.dpf, top, x + 62.dpf, height.toFloat(), wall)
        canvas.drawRect(x - 55.dpf, top, x + 55.dpf, height.toFloat(), hole)
        val down = if (first) along(380f, 150f, 820f, 104f, 1070f, -13f, 1260f, 4f, 1430f, 0f) else along(0f, 0f, 320f, 62f, 500f, -13f, 640f, 4f, 760f, 0f)
        val w = 108.dpf
        at.set(x - w / 2, top - 40.dpf + down.dpf, x + w / 2, top - 40.dpf + down.dpf + w * piston.height / piston.width)
        canvas.drawBitmap(piston, null, at, paint)
        canvas.drawRect(x - 62.dpf, 0f, x + 62.dpf, height.toFloat(), lower)
        canvas.restoreToCount(layer)

        val y = top - 101.dpf + 30.dpf
        if (first) {
            val seen = along(960f, 0f, 1080f, 1f)
            if (seen > 0) heart(canvas, x, y + along(960f, 120f, 1370f, -20f, 1660f, 5f, 1860f, 0f).dpf, 62 * along(960f, .2f, 1370f, 1.12f, 1660f, .97f, 1860f, 1f), along(960f, -8f, 1370f, 6f, 1660f, -12f, 1860f, -8f), seen)
            return
        }
        for (side in intArrayOf(-1, 1)) {
            val seen = along(430f, 0f, 610f, 1f, 1330f, 0f)
            val q = along(430f, 0f, 1330f, 1f)
            if (seen > 0) heart(canvas, x + side * 66.dpf * q, y + (30 - 64 * q).dpf, 28 * (.3f + .7f * q), side * 26 * q, seen)
        }
        heart(canvas, x, y + along(430f, 0f, 650f, -20f, 1050f, 0f).dpf, 62 * along(430f, 1f, 650f, 1.1f, 1050f, 1f), along(430f, -8f, 650f, 2f, 1050f, -8f), 1f)
    }

    private fun heart(canvas: Canvas, x: Float, y: Float, side: Float, turn: Float, seen: Float) {
        val w = side.dpf / 2
        val h = w * heart.height / heart.width
        canvas.save()
        canvas.rotate(turn, x, y)
        at.set(x - w, y - h, x + w, y + h)
        paint.alpha = (255 * seen).toInt()
        canvas.drawBitmap(heart, null, at, paint)
        paint.alpha = 255
        canvas.restore()
    }

    companion object {
        const val OVER = 104 // How much of it stands above the card.
        private const val END = 1900f
    }
}

/** On or off. */
class Toggle(on: Boolean, name: String, private val changed: (Boolean) -> Unit) : View(Kit.context) {
    var on = on
        private set
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var at = if (on) 1f else 0f

    init {
        contentDescription = name
        isClickable = true
        isFocusable = true
        setOnClickListener {
            this.on = !this.on
            Kit.buzz(this)
            val from = at
            val to = if (this.on) 1f else 0f
            if (Kit.lively) glide(220, Kit.OUT) { x ->
                at = from + (to - from) * x
                invalidate()
            } else at = to
            invalidate()
            changed(this.on)
        }
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Switch"
                info.isCheckable = true
                @Suppress("DEPRECATION")
                info.isChecked = this@Toggle.on
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val h = 34.dpf
        val w = 58.dpf
        val x = width - w
        val y = (height - h) / 2
        val off = Look.c("8b938f", "5b6a65")
        val full = Look.c("1f6f52", "8fcdaa")
        paint.color = android.animation.ArgbEvaluator().evaluate(at, off, full) as Int
        canvas.drawRoundRect(x, y, x + w, y + h, h / 2, h / 2, paint)
        paint.color = if (at > .5f) Look.c("ffffff", "17302a") else Tone.of("ffffff")
        canvas.drawCircle(x + 17.dpf + 24.dpf * at, height / 2f, 14.dpf, paint)
    }
}
