package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import java.io.File
import java.util.concurrent.Executors

/** The two themes: by day racing green, ivory and brass; at night sage with pastels. Every colour is written with its pair. */
object Look {
    var night = false

    fun s(day: String, night: String): String = if (this.night) night else day

    fun c(day: String, night: String): Int = Tone.of(s(day, night))

    val ink get() = c("17202c", "e8eee9")
    val muted get() = c("505764", "c3cfc9")
    val faint get() = c("5a6170", "bec9c4")
    val hair get() = c("f1f4f9", "455b55")
    val note get() = c("4b5261", "c3cfc9")
    val ground get() = c("f0ece0", "2b3936")
    val onGreen get() = c("ffffff", "f3f8f4")
    val deep get() = c("0d3b2a", "e8eee9")
    val bad get() = c("c2281c", "f7a59c")
    val onMain get() = c("ffffff", "17302a")

    /** The text on a page: the size, the weight. */
    fun t(size: Number, weight: Int = 450, tone: Int = ink, gap: Float = 0f) = Ink(size, weight, tone, gap)

    private const val EDGE = "line 1 lin 158 9db8ac@0 5b706a@16 45564f@42 40504b@70 6a8078@100"

    /** A card on a page. */
    fun card(radius: Number) = Face(
        radius,
        s(
            "bg ffffff; line 1 b3c2b0; sh 0 1 2 0d3b2a/.16; sh 0 14 30 0d3b2a/.17",
            "lin 180 3e4e49 364541; rad 130% 90 32% 0 c8e8d6/.1 c8e8d6/0; $EDGE; sh 0 1 0 000/.2; sh 0 14 28 08120f/.3",
        ),
    )

    /** A card inside a panel. */
    fun cardIn(radius: Number) = if (!night) card(radius) else
        Face(radius, "lin 180 3e4e49 364541; rad 130% 90 32% 0 c8e8d6/.1 c8e8d6/0; $EDGE; sh 0 2 4 000/.133; sh 0 12 26 000/.22")

    private val GREEN get() = s("lin 170 17543c 0b3425; rad 120% 260 20% 0 2b7c5b 2b7c5b/0", "lin 170 416d5a 305547; rad 120% 260 20% 0 b0dec4/.13 b0dec4/0")

    /** The green top of a page. */
    fun top() = Face(0, 0, 38, 38, GREEN + s("; sh 0 14 30 0d3b2a/.24", "; sh 0 14 30 08120f/.26"))

    /** The same card with nothing falling outside it, for the widget. */
    fun carFlat(radius: Number) = Face(radius, GREEN + s("; line 1 0b3425; in 1.5 fff/.24", "; line 1 6f9c87; in 1 fff/.2"))

    fun car() = Face(32, GREEN + s("; line 1 0b3425; in 1.5 fff/.24; sh 0 18 34 0b3425/.36", "; line 1 6f9c87; in 1 fff/.2; sh 0 1 0 000/.2; sh 0 14 28 08120f/.3"))

    // The buttons. Green is the app's own, forest the periodic service, navy the repairs.
    private const val PALE = "lin 170 bde4cd 97caae"
    private const val SKY = "lin 170 c5d7fa 9db8ee"
    private const val UNDER = "; sh 0 6 16 08120f/.24"

    fun main(radius: Number) = Face(radius, s("lin 170 1f6b4d 0d3b2a; in 1.5 fff/.26; sh 0 10 22 0d3b2a/.34", PALE + UNDER))

    fun forest(radius: Number) = Face(radius, s("lin 145 1f6f52 175a42; in 1.5 c8ffe6/.45; sh 0 10 22 1c7654/.34", PALE + UNDER))

    fun navy(radius: Number) = Face(radius, s("lin 145 2a5cba 12327a; in 1.5 cde0ff/.5; sh 0 10 22 1c4cb0/.34", "$SKY; sh 0 6 16 080e1c/.24"))

    /** A button of less weight, inside a panel. */
    fun ghost(radius: Number) = Face(radius, s("bg ffffff; line 1 dde0e4", "bg 3b4b46; line 1 4a5b57"))

    val field get() = s("f0f2f5", "3e4e4a")
    val sage get() = s("edf1e8", "3e4e4a")

    /** The panel that rises from below. */
    fun sheet() = Face(
        30, 30, 0, 0,
        s("bg ffffff; in 1.5 ffffff; sh 0 -16 44 263046/.2", "bg 33423e; rad 110% 170 50% 0 bee2ce/.12 bee2ce/0; in 1 d2e6e1/.34; sh 0 -18 50 000/.4"),
    )

    /** What is close to its end, and what is past it. */
    fun soon(radius: Number, day: String = "", dark: String = "") = Face(radius, s("lin 160 ff9258 ff6f2c$day", "lin 160 fac5a8 ee9f79$dark"))
}

/** The pictures that come with the app. */
object Pics {
    private val kept = HashMap<String, Bitmap>()
    private val PART = mapOf(REV to "revizie", "Frâne" to "frane", "Baterie" to "baterie", "Anvelope" to "anvelope", "Distribuție" to "distributie")
    private val PAPER = mapOf(
        "Talon" to "act", "Permis" to "permis", "Buletin" to "buletin", "Cartea mașinii" to "carte", "RCA" to "polita", "ITP" to "itp", INVOICES to "factura",
    )

    fun asset(path: String): Bitmap = synchronized(kept) {
        kept.getOrPut(path) { Kit.context.assets.open(path).use { BitmapFactory.decodeStream(it) } }
    }

    fun part(kind: String) = asset("picto/${PART[kind] ?: "altceva"}.webp")

    fun paper(cat: String) = asset("picto/${PAPER[cat] ?: "altele"}.webp")

    /** With the shadow of its own shape under it; the picture stays as large and in the same place. */
    fun shaded(name: String, picture: Bitmap, side: Number, y: Number, blur: Number, tone: Int): Bitmap = synchronized(kept) {
        kept.getOrPut("$name $side $tone") {
            val k = picture.width / side.dpf
            val out = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val at = IntArray(2)
            val soft = Paint().apply { maskFilter = BlurMaskFilter(maxOf(1f, (blur.dpf / 2 * k - .5f) / .57735f), BlurMaskFilter.Blur.NORMAL) }
            val shape = picture.extractAlpha(soft, at)
            canvas.drawBitmap(shape, at[0].toFloat(), at[1] + y.dpf * k, Paint().apply { color = tone })
            canvas.drawBitmap(picture, 0f, 0f, null)
            out
        }
    }

    /** Darker, with more contrast, as in a dim room. */
    fun dim(light: Float, contrast: Float = 1f): ColorMatrixColorFilter {
        val k = light * contrast
        val b = 127.5f * (1 - contrast)
        return ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, b, 0f, k, 0f, 0f, b, 0f, 0f, k, 0f, b, 0f, 0f, 0f, 1f, 0f)))
    }
}

/** The photos of the documents, read at the size they are seen. */
object Photos {
    private val small = LruCache<String, Bitmap>(60)
    private val line = Executors.newSingleThreadExecutor()

    fun read(file: File, side: Int): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, size)
        if (size.outWidth <= 0) return null
        var step = 1
        while (maxOf(size.outWidth, size.outHeight) / (step * 2) >= side) step *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = step })
    }

    fun small(file: File): Bitmap? = small.get(file.name) ?: read(file, 420)?.also { small.put(file.name, it) }

    /** Reads them before they are needed, so that a page opens with everything on it. */
    fun warm(files: List<File>) = files.filter { small.get(it.name) == null }.forEach { line.execute { small(it) } }

    fun large(file: File, view: ImageView) {
        view.setImageBitmap(small(file))
        line.execute {
            val picture = read(file, 1400) ?: return@execute
            view.post { view.setImageBitmap(picture) }
        }
    }
}

fun picture(bitmap: Bitmap?, scale: ImageView.ScaleType = ImageView.ScaleType.FIT_CENTER): ImageView = ImageView(Kit.context).apply {
    setImageBitmap(bitmap)
    scaleType = scale
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

/** The picture of a part, with its shadow. */
fun part(kind: String, side: Number, shadow: Boolean = false): ImageView {
    val p = Pics.part(kind)
    return picture(if (shadow) Pics.shaded(kind, p, side, 6, 8, Look.c("142242/.28", "000/.5")) else p)
}

fun paper(cat: String, side: Number, shadow: Boolean = false): ImageView {
    val p = Pics.paper(cat)
    return picture(if (shadow && !Look.night) Pics.shaded("hartie $cat", p, side, 5, 9, Tone.of("263046/.2")) else p).apply { if (Look.night) colorFilter = Pics.dim(.94f) }
}

/** A sheet that says PDF, in place of a page that is not shown. */
class PdfFace(radius: Number, private val side: Number, private val top: Number) : View(Kit.context) {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Kit.font(700)
        color = Look.c("15171c", "20262f")
    }
    private val lines = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Look.c("b2b9c5", "8b94a3") }

    init {
        background = Face(radius, Look.s("lin 160 ffffff e9ecf1; line 1 cdd4df", "lin 160 dfe3e9 bfc5cf"))
    }

    override fun onDraw(canvas: Canvas) {
        val w = width - 2 * side.dpf
        val h = height - 2 * top.dpf
        val size = maxOf(12.dpf, w * .19f)
        text.textSize = size
        val m = text.fontMetrics
        canvas.drawText("PDF", side.dpf, top.dpf + size / 2 - (m.ascent + m.descent) / 2, text)
        val tall = maxOf(2.dpf, h * .04f)
        var y = top.dpf + size + h * .09f
        for (q in 0..3) {
            canvas.drawRoundRect(side.dpf, y, side.dpf + if (q % 2 == 0) w else w * .65f, y + tall, tall / 2, tall / 2, lines)
            y += tall + h * .09f
        }
    }
}

/** The app's logo, a tilted piston on a white tile. */
class Logo(private val radius: Number) : View(Kit.context) {
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tone.of("232a35") }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Tone.of("f1f4f8") }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dark.color
        style = Paint.Style.STROKE
        strokeWidth = 6.2f
    }
    private val rod = Path().apply {
        moveTo(44.5f, 50f)
        lineTo(55.5f, 50f)
        lineTo(57.5f, 66f)
        lineTo(42.5f, 66f)
        close()
    }

    /** How far the piston is pushed down, in its own units. */
    var push = 0f
        set(value) {
            field = value
            invalidate()
        }

    fun shadow(): Logo = apply { background = Face(radius, "lin 165 ffffff e6eaf0; sh 0 0 46 fff/.95; sh 0 12 24 263046/.18${Look.s("; line 1 d5dae2", "")}") }

    init {
        background = Face(radius, "lin 165 ffffff e6eaf0${Look.s("; line 1 d5dae2", "")}")
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        canvas.scale(width / 100f, height / 100f)
        canvas.translate(-1f, 3f)
        canvas.rotate(38f, 50f, 50f)
        canvas.translate(50f, 46f)
        canvas.scale(1.18f, 1.18f)
        canvas.translate(-50f, -46f + push)
        canvas.drawPath(rod, dark)
        canvas.drawCircle(50f, 72f, 7.8f, ring)
        canvas.drawRoundRect(RectF(28f, 19f, 72f, 54f), 6.5f, 6.5f, dark)
        canvas.drawRect(27f, 25.7f, 73f, 28.5f, light)
        canvas.drawRect(27f, 32f, 73f, 34.8f, light)
        canvas.drawCircle(50f, 44f, 4.4f, light)
    }
}

const val MIDDLE = Gravity.CENTER
