package ro.pistonel.app

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.PathInterpolator
import kotlin.math.max

/**
 * The workshop bench above the list: every tool is a picture of its own, so they slide in and line up when the app opens, then rest.
 * The service notebook on it opens when a car is chosen, and the view goes into its page. Places are in % of the width of the picture.
 */
class Bench(private val top: () -> Int, private val clear: () -> Float) : Pile() { // clear: where the buttons above it end.
    private class Piece(val name: String, val x: Float, val y: Float, val w: Float, val h: Float, vararg val from: Float) // from: x, y, turn, wait, time

    private val tools = listOf(
        Piece("piston", 52.906f, 1.282f, 59.06f, 60.085f, 70f, 0f, 0f, 100f, 1500f),
        Piece("w14", 13.761f, 13.846f, 15.726f, 35.043f, -48f, 8f, -10f, 480f, 1000f),
        Piece("w17", 6.667f, 13.077f, 18.12f, 39.231f, -48f, 8f, -10f, 570f, 1000f),
        Piece("w19", -1.026f, 12.222f, 19.829f, 42.906f, -48f, 8f, -10f, 660f, 1000f),
        Piece("sockets", 2.137f, 49.829f, 40.769f, 18.205f, -62f, 0f, 0f, 860f, 1000f),
        Piece("ratchet", 3.248f, 58.034f, 46.325f, 21.197f, -72f, 6f, -16f, 960f, 1050f),
        Piece("plugs", 37.778f, 50.855f, 22.906f, 23.846f, 0f, 62f, 0f, 1010f, 950f),
        Piece("driver", 48.889f, 47.009f, 44.274f, 19.231f, 70f, 10f, 12f, 920f, 1050f),
        Piece("bolts", 64.359f, 56.752f, 34.701f, 16.581f, 60f, 14f, 0f, 1100f, 950f),
    )
    private val book = Piece("book", 19.487f, 18.376f, 32.991f, 38.803f, -8f, 78f, -24f, 700f, 1150f)
    private val front = Piece("cover", 21.624f, 19.829f, 26.581f, 32.564f)

    private var pictures: Map<String, Bitmap> = emptyMap()
    private var side = 0f
    private var drop = 0f // The tools lie this much lower, so the buttons stand on the empty bench.
    private var enter = 1f // 1 is at rest.
    private var clock = END
    private var beam = -1f
    private var open = 0f // The notebook's cover, in degrees.
    private var way = 0f // 0 is the bench, 1 the page of the notebook over the whole screen.
    private var shade = .4f // The shadow of the cover on the page.
    private var haze = 1f // The light over the bench and the way it goes into the ground.
    private var lift = 0f // The bench moves slower than the cards.
    private var lamp = 1f
    private var runs = ArrayList<ValueAnimator>()
    var waiting = true // The pictures are not there yet.
        private set
    private var sheet: View? = null // The car's page, while it is seen in the notebook.
    private val floorPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val toolPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val flat = Paint(Paint.ANTI_ALIAS_FLAG)
    private val light = Paint().apply { isDither = true }
    private val dusk = Paint().apply { isDither = true }
    private val low = Paint().apply { isDither = true }
    private val inner = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamPaint = Paint()
    private val at = RectF()
    private val camera = Camera()
    private val matrix = Matrix()

    init {
        setWillNotDraw(false)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        repaint()
    }

    fun load(done: () -> Unit = {}) {
        fun all() = (tools.map { it.name } + book.name + front.name).associateWith { Pics.asset("banc/$it.webp") } + ("floor" to Pics.asset("banc/floor.jpg"))
        fun ready(all: Map<String, Bitmap>) {
            pictures = all
            waiting = false
            invalidate()
            done()
        }
        if (Kit.still) return ready(all())
        Thread {
            val all = all()
            post { ready(all) }
        }.start()
    }

    fun repaint() {
        val filter: ColorFilter? = if (Look.night) Pics.dim(.88f, 1.03f) else null
        toolPaint.colorFilter = filter
        floorPaint.colorFilter = if (Look.night) Pics.dim(.74f, 1.02f) else null
        shaders()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        super.onSizeChanged(w, h, oldW, oldH)
        side = w.toFloat()
        shaders()
    }

    private fun shaders() {
        if (side == 0f) return
        drop = room()
        val tall = side + drop
        val f = film()
        val ground = Look.ground
        val none = ground and 0xFFFFFF
        fun tones(vararg t: String) = t.map { Tone.of(it) }.toIntArray()
        if (Look.night) {
            light.shader = RadialGradient(
                .36f * side, .42f * f, .82f * f, tones("ffe0b0/.24", "c8e2ce/.1", "c8e2ce/0", "253c34/.4", "253c34/.6"), floatArrayOf(0f, .4f, .58f, .8f, 1f), Shader.TileMode.CLAMP,
            )
            dusk.shader = LinearGradient(
                0f, 0f, 0f, tall, intArrayOf(Tone.of("1a2623/.84"), Tone.of("1a2623/.4"), Tone.of("1a2623/0"), none, Tone.of("2b3936/.7"), ground),
                floatArrayOf(0f, .13f, .28f, .62f * f / tall, .86f * f / tall, .975f * f / tall), Shader.TileMode.CLAMP,
            )
        } else {
            light.shader = RadialGradient(.36f * side, .4f * f, .85f * f, tones("fffaee/.3", "fffaee/0", "0d3b2a/.26"), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            dusk.shader = LinearGradient(
                0f, 0f, 0f, tall, intArrayOf(none, Tone.of("f0ece0/.62"), ground), floatArrayOf(.66f * f / tall, .86f * f / tall, .97f * f / tall), Shader.TileMode.CLAMP,
            )
        }
        low.shader = LinearGradient(0f, side * .84f, 0f, side, none, ground, Shader.TileMode.CLAMP)
        val c = side * COVER.w / 100
        inner.shader = LinearGradient(
            -c / 2, 0f, c / 2, 0f, if (Look.night) tones("5d5952", "6b665e", "625e57") else tones("ded8cc", "ece7dc", "e6e0d4"), floatArrayOf(0f, .3f, 1f), Shader.TileMode.CLAMP,
        )
        beamPaint.shader = LinearGradient(0f, 0f, side * .42f, 0f, tones("fff/0", "fff/.42", "fff/0"), null, Shader.TileMode.CLAMP)
    }

    private fun room() = maxOf(0f, clear() - 8.dpf)

    /** The height of the picture above the cards. */
    fun film(): Float {
        val screen = (parent as? View)?.height?.takeIf { it > 0 }?.toFloat() ?: Kit.tall.dpf
        return kotlin.math.floor(minOf(.8f * if (side > 0) side else Kit.wide.dpf, .46f * screen, 360.dpf) + top() + room())
    }

    fun scrolled(y: Int) {
        lift = -y * .45f
        invalidate()
    }

    private fun rest() {
        runs.forEach { it.cancel() }
        runs.clear()
        clock = END
        enter = 1f
        beam = -1f
    }

    /** The tools slide in, once, when the app opens. */
    fun arrive() {
        if (!Kit.lively) return
        clock = 0f
        runs += glide(END.toLong(), null, end = { beam = -1f }) {
            clock = it * END
            beam = ((clock - 1750) / 1300).let { x -> if (x in 0f..1f) x else -1f }
            invalidate()
        }
    }

    // ---------------------------------------------------------------- into the notebook and back

    /** The cover turns over and the view goes down into the page, which is the car's page itself. */
    fun dive(page: View, done: () -> Unit) {
        rest()
        hold(page)
        if (!Kit.lively || waiting) return done()
        haze = 1f
        shade = .4f
        runs += glide(420, null) { haze = 1 - it }
        runs += glide(700, PathInterpolator(0f, 0f, .58f, 1f)) { shade = .4f * (1 - it) }
        runs += glide(820, PathInterpolator(.45f, 0f, .25f, 1f)) { open = -168 * it }
        runs += glide(1000, PathInterpolator(.62f, 0f, .2f, 1f), 120, done) {
            way = it
            invalidate()
        }
    }

    /** The view leaves the page and the notebook closes. */
    fun surface(page: View, done: () -> Unit) {
        rest()
        hold(page)
        if (!Kit.lively || waiting) {
            settle()
            return done()
        }
        way = 1f
        open = -168f
        haze = 0f
        shade = 0f
        runs += glide(620, PathInterpolator(.5f, 0f, .3f, 1f), 260) { open = -168 * (1 - it) }
        runs += glide(600, null, 260) { shade = .4f * it }
        runs += glide(500, null, 380) { haze = it }
        runs += glide(900, PathInterpolator(.3f, 0f, .15f, 1f), end = {
            settle()
            done()
        }) {
            way = 1 - it
            invalidate()
        }
    }

    private fun hold(page: View) {
        sheet?.let { removeView(it) }
        (page.parent as? android.view.ViewGroup)?.removeView(page)
        sheet = page
        add(page, FILL, FILL)
    }

    /** The page is given to whoever shows it from now on. */
    fun letGo(): View? = sheet?.also {
        removeView(it)
        sheet = null
    }

    fun settle() {
        letGo()
        way = 0f
        open = 0f
        haze = 1f
        shade = .4f
        invalidate()
    }

    // ---------------------------------------------------------------- drawing

    override fun dispatchDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Look.ground)
        if (side == 0f) return
        if (way >= 1f) {
            sheet?.let { drawChild(canvas, it, drawingTime) }
            return
        }
        val u = side / 100
        val px = PAGE.x * u
        val py = PAGE.y * u + drop + lift
        val near = max(w / (PAGE.w * u), h / (PAGE.h * u)) * 1.05f
        // The bench and the page turn, move and grow by the same steps, so the page stays on its sheet all the way.
        val k = 1 + (near - 1) * way
        val turn = -PAGE.a * way
        val dx = (w / 2 - px) * way
        val dy = (h / 2 - py) * way
        val zoom = if (clock < 2400) 1.16f - .16f * SETTLE.getInterpolation(clock / 2400) else 1f
        fun view(draw: () -> Unit) {
            canvas.save()
            canvas.translate(dx + px, dy + py)
            canvas.scale(k * zoom, k * zoom)
            canvas.rotate(turn)
            canvas.translate(-px, -py + drop + lift)
            draw()
            canvas.restore()
        }
        if (!waiting) view {
            floorPaint.alpha = (255 * (clock / 700).coerceIn(0f, 1f)).toInt()
            at.set(0f, -drop, side, side)
            pictures["floor"]?.let { canvas.drawBitmap(it, null, at, floorPaint) }
            for (t in tools) piece(canvas, t)
            inBook(canvas) {
                put(canvas, book)
                val s = PAGE.w * u / 2
                val t = PAGE.h * u / 2
                canvas.save()
                canvas.translate(PAGE.x * u, PAGE.y * u)
                canvas.rotate(PAGE.a)
                flat.color = Look.ground
                canvas.drawRoundRect(-s, -t, s, t, .5f * u, .5f * u, flat)
                if (sheet == null) shadeOn(canvas, -s, -t, s, t)
                canvas.restore()
            }
            if (way > 0f) canvas.drawRect(-side, side * .84f, 2 * side, side * 2, low)
        }
        sheet?.let { page ->
            val q = 1 / near + (1 - 1 / near) * way
            canvas.save()
            canvas.translate(px + dx, py + dy)
            canvas.rotate(PAGE.a * (1 - way))
            canvas.scale(q, q)
            canvas.translate(-w / 2, -h / 2)
            canvas.clipRect(0f, 0f, w, h)
            drawChild(canvas, page, drawingTime)
            if (shade > 0f) shadeOn(canvas, 0f, 0f, w, h)
            canvas.restore()
        }
        if (!waiting) view {
            inBook(canvas) { cover(canvas) }
            if (beam >= 0f) {
                canvas.save()
                canvas.translate(side * .42f * (-1.3f + 3.6f * BEAM.getInterpolation(beam)), 0f)
                canvas.skew(-.32f, 0f)
                canvas.drawRect(0f, -side * .1f, side * .42f, side * 1.1f, beamPaint)
                canvas.restore()
            }
        }
        if (haze > 0f) {
            if (haze < 1f) canvas.saveLayerAlpha(0f, 0f, w, h, (255 * haze).toInt()) else canvas.save() // All of it fades as one, so no edge is seen where a part of it ends.
            canvas.translate(0f, lift)
            canvas.drawRect(0f, 0f, side, side + drop, light)
            canvas.drawRect(0f, 0f, side, side + drop, dusk)
            flat.color = Look.ground
            canvas.drawRect(0f, side + drop, w, h + side + drop, flat)
            canvas.restore()
        }
    }

    private fun shadeOn(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
        flat.color = Tone.of("8d8a84")
        flat.alpha = (255 * shade).toInt()
        canvas.drawRect(l, t, r, b, flat)
    }

    /** How far a piece still is from its place: 1 at the start, 0 when it has come. */
    private fun away(p: Piece): Float = 1 - EASE.getInterpolation(((clock - p.from[3]) / p.from[4]).coerceIn(0f, 1f))

    private fun piece(canvas: Canvas, p: Piece) {
        val q = away(p)
        if (q == 0f) return put(canvas, p)
        val u = side / 100
        canvas.save()
        canvas.translate(p.from[0] * u * q, p.from[1] * u * q)
        canvas.rotate(p.from[2] * q, (p.x + p.w / 2) * u, (p.y + p.h / 2) * u)
        put(canvas, p)
        canvas.restore()
    }

    private fun put(canvas: Canvas, p: Piece) {
        val u = side / 100
        at.set(p.x * u, p.y * u, (p.x + p.w) * u, (p.y + p.h) * u)
        pictures[p.name]?.let { canvas.drawBitmap(it, null, at, toolPaint) }
    }

    private inline fun inBook(canvas: Canvas, draw: () -> Unit) {
        val q = away(book)
        val u = side / 100
        canvas.save()
        if (q > 0f) {
            canvas.translate(book.from[0] * u * q, book.from[1] * u * q)
            canvas.rotate(book.from[2] * q, PAGE.x * u, PAGE.y * u)
        }
        draw()
        canvas.restore()
    }

    /** The cover turns around the spine of the notebook, which stands a little tilted. */
    private fun cover(canvas: Canvas) {
        val u = side / 100
        canvas.save()
        if (open != 0f) {
            val sx = SPINE[0] * u
            val sy = SPINE[1] * u
            camera.save()
            camera.setLocation(0f, 0f, -1100.dpf / 72)
            camera.rotateY(-open)
            camera.getMatrix(matrix)
            camera.restore()
            matrix.preRotate(-PAGE.a)
            matrix.postRotate(PAGE.a)
            matrix.preTranslate(-sx, -sy)
            matrix.postTranslate(sx, sy)
            canvas.concat(matrix)
        }
        if (open > -90f) put(canvas, front) else {
            canvas.translate(COVER.x * u, COVER.y * u)
            canvas.rotate(COVER.a)
            canvas.scale(-1f, 1f)
            val s = COVER.w * u / 2
            val t = COVER.h * u / 2
            canvas.drawRoundRect(-s, -t, s, t, .8f * u, .8f * u, inner)
        }
        canvas.restore()
    }

    private class Spot(val x: Float, val y: Float, val w: Float, val h: Float, val a: Float)

    companion object {
        private val PAGE = Spot(34.916f, 35.933f, 21.416f, 29.094f, 6.71f)
        private val COVER = Spot(35.081f, 35.901f, 22.673f, 30.306f, 6.71f)
        private val SPINE = floatArrayOf(23.857f, 34.633f)
        private const val END = 3100f
        private val EASE = PathInterpolator(.16f, 1f, .3f, 1f)
        private val SETTLE = PathInterpolator(.22f, .8f, .2f, 1f)
        private val BEAM = PathInterpolator(.45f, 0f, .3f, 1f)
    }
}

/**
 * The two short films on the car's page: the wrench that tightens, the camera that comes into focus. Their first frame is on the page from the moment
 * the page is seen, and the film goes on from exactly there, so it never jumps. The last frame stays.
 */
class Cine(private val name: String) : View(Kit.context) {
    override fun draw(canvas: Canvas) {
        cut(canvas)
        super.draw(canvas)
    }

    private val numbers = if (name == "cheie") (0..41).toList() else (0..26 step 2) + 29
    private val time = if (name == "cheie") 2100L else 1900L
    private var frames = arrayOfNulls<Bitmap>(numbers.size)
    private var place = numbers.size - 1f
    private var zoom = 1f
    private var gleam = -1f
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val over = Paint().apply { isDither = true }
    private val warm = Paint().apply { isDither = true }
    private val glow = Paint()
    private val fade = Paint().apply { isDither = true }
    private val at = RectF()
    private val low = if (name == "aparat") 22.dpf else 0f

    init {
        frames[frames.size - 1] = frame(numbers.last())
        if (Look.night) paint.colorFilter = if (name == "cheie") Pics.dim(.92f, 1.02f) else Pics.dim(.78f, 1.03f)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        rounded(25)
    }

    private fun frame(n: Int) = Pics.asset("filme/$name-${"%02d".format(n)}.webp")

    private fun read(n: Int): Bitmap = Kit.context.assets.open("filme/$name-${"%02d".format(n)}.webp").use { BitmapFactory.decodeStream(it)!! }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val W = w.toFloat()
        val H = h.toFloat()
        val k = max(W / 480, H / 387)
        at.set(W / 2 - 240 * k, H / 2 - 193.5f * k, W / 2 + 240 * k, H / 2 + 193.5f * k)
        fun tones(vararg t: String) = t.map { Tone.of(it) }.toIntArray()
        over.shader = LinearGradient(
            0f, 0f, 0f, H, if (Look.night) tones("33433f/.86", "33433f/.45", "33433f/0") else tones("fff/.92", "fff/.55", "fff/0"), floatArrayOf(0f, .26f, .52f), Shader.TileMode.CLAMP,
        )
        val far = kotlin.math.hypot(W / 2, H * .62f)
        warm.shader = RadialGradient(W / 2, H * .62f, far, tones("ffd6a0/.1", "ffd6a0/0", "1d2623/.6"), floatArrayOf(0f, .42f, 1f), Shader.TileMode.CLAMP)
        fade.shader = LinearGradient(0f, low, 0f, low + 38.dpf, if (Look.night) Tone.of("3c4c47") else Tone.of("fefefe"), if (Look.night) Tone.of("3c4c47/0") else Tone.of("fefefe/0"), Shader.TileMode.CLAMP)
        glow.shader = if (name == "cheie") LinearGradient(0f, 0f, W * .45f, 0f, tones("fff/0", "fff/.3", "fff/0"), null, Shader.TileMode.CLAMP) else
            RadialGradient(0f, 0f, 1f, if (Look.night) tones("fff", "fff/.5", "fff/.12") else tones("fff", "fff/.75", "fff/.35"), floatArrayOf(.1f, .45f, 1f), Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply {
                    setScale(W * .7f, H * .7f)
                    postTranslate(W * .47f, H * .34f)
                })
            }
    }

    /** Before the page is seen: the film stands on its first frame. */
    fun poise() {
        if (!Kit.lively) return
        frames[0] = frame(numbers.first())
        place = 0f
        zoom = 1.14f
    }

    /** After the page has arrived. The next frames are read while the film runs and dropped after they were seen. */
    fun roll() {
        if (place != 0f || !Kit.lively) return
        val all = frames
        val reader = Thread {
            for (i in 1 until numbers.size - 1) {
                while (i > place + 6 && isAttachedToWindow) Thread.sleep(8)
                if (!isAttachedToWindow) return@Thread
                all[i] = read(numbers[i])
            }
        }
        reader.start()
        glide(time + 500, PathInterpolator(.45f, 0f, .25f, 1f)) {
            zoom = 1.14f - .14f * it
            invalidate()
        }
        glide(time, null, end = ::sparkle) {
            val x = if (it < .5f) 4 * it * it * it else 1 - (2 - 2 * it).let { q -> q * q * q } / 2
            place = x * (numbers.size - 1)
            for (i in 1 until place.toInt() - 1) all[i] = null
            invalidate()
        }
    }

    private fun sparkle() {
        place = numbers.size - 1f
        glide(if (name == "cheie") 1300 else 900, PathInterpolator(0f, 0f, .58f, 1f), end = { gleam = -1f }) {
            gleam = it
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        place = numbers.size - 1f // Another page is open: when this one comes back it is already at rest.
        zoom = 1f
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.save()
        canvas.translate(0f, low)
        canvas.scale(zoom, zoom, w * .45f, h * .6f)
        val i = place.toInt().coerceAtMost(numbers.size - 1)
        val here = (i downTo 0).firstNotNullOfOrNull { frames[it] } ?: frames.last()
        paint.alpha = 255
        here?.let { canvas.drawBitmap(it, null, at, paint) }
        val part = place - i
        if (part > 0) frames.getOrNull(i + 1)?.let {
            paint.alpha = (255 * part).toInt()
            canvas.drawBitmap(it, null, at, paint)
        }
        if (Look.night) canvas.drawRect(0f, 0f, w, h, warm)
        if (gleam >= 0f) {
            if (name == "cheie") {
                canvas.save()
                canvas.translate(w * .45f * (-1.4f + 4 * gleam), 0f)
                canvas.drawRect(0f, 0f, w * .45f, h, glow)
                canvas.restore()
            } else {
                glow.alpha = (255 * .42f * if (gleam < .3f) gleam / .3f else 1 - (gleam - .3f) / .7f).toInt()
                canvas.drawRect(0f, 0f, w, h, glow)
            }
        }
        canvas.restore()
        if (name == "cheie") canvas.drawRect(0f, 0f, w, h, over) else canvas.drawRect(0f, 0f, w, low + 38.dpf, fade)
    }
}
