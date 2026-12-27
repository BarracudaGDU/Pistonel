package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** "17543c" or, with an opacity, "17543c/.36". */
object Tone {
    private val known = HashMap<String, Int>()

    fun of(text: String): Int = known.getOrPut(text) {
        val (hex, alpha) = if ('/' in text) text.split('/') else listOf(text, "1")
        val full = if (hex.length == 3) hex.map { "$it$it" }.joinToString("") else hex
        (full.toInt(16) and 0xFFFFFF) or ((alpha.toFloat() * 255 + .5f).toInt() shl 24)
    }
}

/**
 * How a surface is painted: colours and lights in layers, a fine line around, shadows under it. It is written in short, one layer after another
 * from the bottom up, separated by ";", with sizes in dp:
 *   bg COLOUR | lin ANGLE COLOUR[@PLACE]... | rad RX RY X Y COLOUR[@PLACE]...   (RX and X may be in % of the width, RY and Y of the height)
 *   (R62 is a place at 62 dp from the right)
 *   line WIDTH COLOUR, or line WIDTH lin ...      the border
 *   sh X Y BLUR COLOUR [SPREAD]                   a shadow under the surface
 *   in Y COLOUR                                   light along the upper edge, inside
 */
class Face private constructor(private val recipe: Recipe, radii: FloatArray) : Drawable() {
    constructor(radius: Number, spec: String) : this(Recipe.of(spec), FloatArray(4) { radius.toFloat() * Kit.density })

    /** Radii: top left, top right, bottom right, bottom left. */
    constructor(a: Number, b: Number, c: Number, d: Number, spec: String) :
        this(Recipe.of(spec), floatArrayOf(a.toFloat() * Kit.density, b.toFloat() * Kit.density, c.toFloat() * Kit.density, d.toFloat() * Kit.density))

    private val radius = radii
    private val shape = Path()
    private val box = RectF()
    private val paints = ArrayList<Paint>()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePath = Path()
    private val lights = ArrayList<Pair<Path, Paint>>()
    private var round = 0f
    private var opacity = 255

    override fun onBoundsChange(bounds: Rect) {
        box.set(bounds)
        val most = minOf(box.width(), box.height()) / 2
        round = minOf(radius.max(), most)
        shape(shape, 0f, 0f)
        paints.clear()
        for (fill in recipe.fills) paints += Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            fill.dress(this, box)
        }
        val line = recipe.line
        if (line != null) {
            val w = maxOf(1f, recipe.lineWidth * Kit.density)
            linePaint.style = Paint.Style.STROKE
            linePaint.strokeWidth = w
            line.dress(linePaint, box)
            shape(linePath, w / 2, 0f)
        }
        lights.clear()
        for ((y, tone) in recipe.lights) {
            val inset = if (line == null) 0f else maxOf(1f, recipe.lineWidth * Kit.density)
            val whole = Path()
            val lower = Path()
            shape(whole, inset, 0f)
            shape(lower, inset, y * Kit.density)
            whole.op(lower, Path.Op.DIFFERENCE)
            lights += whole to Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tone }
        }
    }

    private fun shape(path: Path, inset: Float, down: Float) {
        path.rewind()
        val r = RectF(box.left + inset, box.top + inset + down, box.right - inset, box.bottom - inset + down)
        val most = minOf(r.width(), r.height()) / 2
        val corners = FloatArray(8) { (minOf(radius[it / 2], most + inset) - inset).coerceAtLeast(0f) }
        path.addRoundRect(r, corners, Path.Direction.CW)
    }

    override fun draw(canvas: Canvas) {
        if (box.isEmpty) return
        for (s in recipe.shadows) {
            val clear = recipe.glassy
            if (clear) {
                canvas.save()
                canvas.clipOutPath(shape)
            }
            Shadow.draw(canvas, box, round, s.x * Kit.density, s.y * Kit.density, s.blur * Kit.density, s.spread * Kit.density, s.tone, opacity)
            if (clear) canvas.restore()
        }
        for (p in paints) painted(p) { canvas.drawPath(shape, p) }
        for ((path, p) in lights) painted(p) { canvas.drawPath(path, p) }
        if (recipe.line != null) painted(linePaint) { canvas.drawPath(linePath, linePaint) }
    }

    private inline fun painted(p: Paint, draw: () -> Unit) {
        if (opacity == 255) return draw()
        val was = p.alpha
        p.alpha = was * opacity / 255
        draw()
        p.alpha = was
    }

    override fun setAlpha(alpha: Int) {
        opacity = alpha
        invalidateSelf()
    }

    override fun getAlpha() = opacity

    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    val corner: Float get() = round

    /** Only the shadows, for a frame that is moving. */
    fun shadowsAt(canvas: Canvas, at: RectF, corner: Float, opacity: Int) {
        for (s in recipe.shadows) Shadow.draw(canvas, at, corner, s.x * Kit.density, s.y * Kit.density, s.blur * Kit.density, s.spread * Kit.density, s.tone, opacity)
    }
}

private class ShadowSpec(val x: Float, val y: Float, val blur: Float, val spread: Float, val tone: Int)

/** One layer of paint. */
private class Fill(private val words: List<String>) {
    private val stops = words.drop(when (words[0]) {
        "lin" -> 2
        "rad" -> 5
        else -> 1
    })
    private val tones = stops.map { Tone.of(it.substringBefore('@')) }.toIntArray()
    private val places = FloatArray(stops.size) { i -> stops[i].substringAfter('@', "").toFloatOrNull()?.div(100) ?: (i / maxOf(1f, stops.size - 1f)) }
    val clear = words[0] == "bg" && Color.alpha(tones[0]) < 255

    fun dress(paint: Paint, box: RectF) {
        if (words[0] == "bg" || tones.size == 1) {
            paint.color = tones[0]
            return
        }
        paint.shader = if (words[0] == "lin") {
            val turn = Math.toRadians(words[1].toDouble())
            val sx = sin(turn).toFloat()
            val cy = -cos(turn).toFloat()
            val half = (abs(box.width() * sx) + abs(box.height() * cy)) / 2 // As in CSS: the ends of the line reach the corners.
            LinearGradient(
                box.centerX() - sx * half, box.centerY() - cy * half, box.centerX() + sx * half, box.centerY() + cy * half, tones, places, Shader.TileMode.CLAMP,
            )
        } else {
            val rx = size(words[1], box.width())
            val ry = size(words[2], box.height())
            RadialGradient(0f, 0f, 1f, tones, places, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply {
                    setScale(rx, ry)
                    postTranslate(box.left + size(words[3], box.width()), box.top + size(words[4], box.height()))
                })
            }
        }
    }

    private fun size(text: String, all: Float): Float = if (text[0] == 'R') all - size(text.substring(1), all) else if (text.endsWith("%")) text.dropLast(1).toFloat() / 100 * all else text.toFloat() * Kit.density
}

private class Recipe(spec: String) {
    val fills = ArrayList<Fill>()
    val shadows = ArrayList<ShadowSpec>()
    val lights = ArrayList<Pair<Float, Int>>()
    var line: Fill? = null
    var lineWidth = 0f
    val glassy: Boolean

    init {
        for (part in spec.split(';')) {
            val w = part.trim().split(' ').filter { it.isNotEmpty() }
            when (w.firstOrNull()) {
                null -> Unit
                "bg", "lin", "rad" -> fills += Fill(w)
                "sh" -> shadows += ShadowSpec(w[1].toFloat(), w[2].toFloat(), w[3].toFloat(), w.getOrNull(5)?.toFloat() ?: 0f, Tone.of(w[4]))
                "in" -> lights += w[1].toFloat() to Tone.of(w[2])
                "line" -> {
                    lineWidth = w[1].toFloat()
                    line = Fill(if (w[2] == "lin") w.drop(2) else listOf("bg", w[2]))
                }
                else -> throw IllegalArgumentException(part)
            }
        }
        glassy = fills.all { it.clear }
    }

    companion object {
        private val known = HashMap<String, Recipe>()

        fun of(spec: String) = known.getOrPut(spec) { Recipe(spec) }
    }
}

/** A soft shadow, kept as a small picture whose corners stay as they are while its middle stretches. */
private object Shadow {
    private class Stamp(val picture: Bitmap, val scale: Float, val margin: Float)

    private val stamps = HashMap<String, Stamp>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG)
    private val from = Rect()
    private val to = RectF()

    fun draw(canvas: Canvas, box: RectF, round: Float, x: Float, y: Float, blur: Float, spread: Float, tone: Int, opacity: Int) {
        val alpha = Color.alpha(tone) * opacity / 255
        val r = if (round > 0) round + spread else 0f
        if (blur < 1f) {
            solid.color = tone
            solid.alpha = alpha
            canvas.drawRoundRect(box.left + x - spread, box.top + y - spread, box.right + x + spread, box.bottom + y + spread, r, r, solid)
            return
        }
        val w = box.width() + 2 * spread
        val h = box.height() + 2 * spread
        if (w <= 0 || h <= 0) return
        val corner = maxOf(r, 1f) + 1.6f * blur // From here on the shadow is even.
        val wide = w > 2 * corner + 8
        val tall = h > 2 * corner + 8
        val pw = if (wide) 2 * corner + 8 else w
        val ph = if (tall) 2 * corner + 8 else h
        if (stamps.size > 400) stamps.clear() // Shapes that change their size while they move leave one for every step.
        val stamp = stamps.getOrPut("${pw.toInt()} ${ph.toInt()} ${r.toInt()} ${blur.toInt()}") { stamp(pw, ph, r, blur) }
        paint.color = tone
        paint.alpha = alpha
        val left = box.left + x - spread - stamp.margin
        val top = box.top + y - spread - stamp.margin
        val columns = cuts(stamp.picture.width, w + 2 * stamp.margin, stamp.scale, wide)
        val rows = cuts(stamp.picture.height, h + 2 * stamp.margin, stamp.scale, tall)
        for (i in columns.indices) for (j in rows.indices) {
            val c = columns[i]
            val d = rows[j]
            from.set(c[0].toInt(), d[0].toInt(), c[1].toInt(), d[1].toInt())
            to.set(left + c[2], top + d[2], left + c[3], top + d[3])
            canvas.drawBitmap(stamp.picture, from, to, paint)
        }
    }

    /** Pieces along one side: from, to in the picture; from, to on the screen. */
    private fun cuts(picture: Int, screen: Float, scale: Float, stretch: Boolean): List<FloatArray> {
        val whole = picture.toFloat()
        if (!stretch) return listOf(floatArrayOf(0f, whole, 0f, screen))
        val a = (picture / 2 - 1).toFloat()
        val b = a + 2
        return listOf(
            floatArrayOf(0f, a, 0f, a / scale), floatArrayOf(a, b, a / scale, screen - (whole - b) / scale), floatArrayOf(b, whole, screen - (whole - b) / scale, screen),
        )
    }

    private fun stamp(w: Float, h: Float, r: Float, blur: Float): Stamp {
        val scale = minOf(1f, 9f / blur) // A wide blur has no detail to lose.
        val margin = 1.6f * blur
        val bw = ceil((w + 2 * margin) * scale).toInt().coerceAtLeast(3)
        val bh = ceil((h + 2 * margin) * scale).toInt().coerceAtLeast(3)
        val picture = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8)
        val sigma = blur / 2 * scale
        val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            maskFilter = BlurMaskFilter(maxOf(.1f, (sigma - .5f) / .57735f), BlurMaskFilter.Blur.NORMAL)
        }
        val m = margin * scale
        Canvas(picture).drawRoundRect(m, m, bw - m, bh - m, r * scale, r * scale, brush)
        return Stamp(picture, scale, margin)
    }
}
