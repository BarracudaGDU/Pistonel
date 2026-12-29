package ro.pistonel.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.LineHeightSpan
import android.text.style.MetricAffectingSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

const val FILL = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/** What every view of the app needs: the screen, the letters, the ways things move. */
@SuppressLint("StaticFieldLeak")
object Kit {
    lateinit var context: Context
    var wide = 360f // The app's place on the screen, in dp.
    var tall = 780f
    var density = 1f
    private var letters = 1f // Large system text is followed only as far as the cards still hold it.
    private val faces = HashMap<Int, Typeface>()
    val OUT: Interpolator = PathInterpolator(.2f, .8f, .2f, 1f)

    fun at(place: Context) {
        context = place
        val config = place.resources
        density = config.displayMetrics.density
        letters = config.configuration.fontScale.coerceIn(.85f, 1.15f)
        wide = config.displayMetrics.widthPixels / density
        tall = config.displayMetrics.heightPixels / density
    }

    /**
     * For what is drawn outside the app's window, such as the widget: everything the views count on is set for it and put back after, so that an open window
     * notices nothing. Only on the main thread. The system's letter size is not followed: a widget can't grow with its text.
     */
    fun <T> apart(place: Context, night: Boolean, draw: () -> T): T {
        val was = if (this::context.isInitialized) context else null
        val sizes = floatArrayOf(wide, tall, density, letters)
        val look = Look.night
        val lang = Say.lang
        val day = Day.today
        try {
            at(place)
            letters = 1f
            Look.night = night
            Say.lang = Lang.now(place)
            Day.today = Day.clock().toLocalDate()
            return draw()
        } finally {
            if (was != null) {
                context = was
                wide = sizes[0]
                tall = sizes[1]
                density = sizes[2]
                letters = sizes[3]
            }
            Look.night = look
            Say.lang = lang
            Day.today = day
        }
    }

    /** False when the person has turned animations off in the phone's settings. */
    val lively: Boolean get() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f && !still
    var still = false // The tests take pictures of screens at rest.

    /** Geist, one file with all the weights. */
    fun font(weight: Int): Typeface = faces.getOrPut(weight) {
        Typeface.Builder(context.assets, "geist.ttf").setFontVariationSettings("'wght' $weight").setWeight(weight.coerceIn(1, 1000)).build() ?: Typeface.DEFAULT
    }

    fun sp(size: Number): Float = size.toFloat() * density * letters

    fun buzz(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}

val Number.dp: Int get() = (toFloat() * Kit.density).roundToInt()
val Number.dpf: Float get() = toFloat() * Kit.density

/** The spring of a card that was pressed: past its size, then back. */
object Spring : Interpolator {
    private val steps = floatArrayOf(
        0f, 0f, .021f, .035f, .067f, .281f, .129f, .723f, .167f, .938f, .205f, 1.077f, .243f, 1.149f, .27f, 1.163f, .299f, 1.154f, .328f, 1.129f, .396f, 1.051f, .431f, 1.017f,
        .51f, .977f, .571f, .975f, .698f, .997f, .769f, 1.003f, 1f, 1f,
    )

    override fun getInterpolation(x: Float): Float {
        var i = 2
        while (i < steps.size - 2 && steps[i] < x) i += 2
        val q = ((x - steps[i - 2]) / (steps[i] - steps[i - 2])).coerceIn(0f, 1f)
        return steps[i - 1] + (steps[i + 1] - steps[i - 1]) * q
    }
}

// -------------------------------------------------------------------- text

/** How a piece of text looks: size in sp, weight, colour, space between letters as a part of the size. */
class Ink(val size: Number, val weight: Int = 450, val tone: Int, val gap: Float = 0f, val glow: Int = 0)

private class InkSpan(private val ink: Ink) : MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) {
        paint.typeface = Kit.font(ink.weight)
        paint.textSize = Kit.sp(ink.size)
        paint.letterSpacing = ink.gap
    }

    override fun updateDrawState(paint: TextPaint) {
        updateMeasureState(paint)
        paint.color = ink.tone
        if (ink.glow != 0) paint.setShadowLayer(26.dpf, 0f, 0f, ink.glow) else paint.clearShadowLayer()
    }
}

/** The height of a line, with the letters in the middle of it. */
private class Line(paint: Paint, private val height: Int, private val next: Line? = null) : LineHeightSpan {
    private val up: Int

    init {
        val m = paint.fontMetrics
        up = ((height - (m.descent - m.ascent)) / 2 - m.ascent).roundToInt()
    }

    override fun chooseHeight(text: CharSequence, start: Int, end: Int, top: Int, bottom: Int, m: Paint.FontMetricsInt) {
        if (start > 0 && next != null) return next.chooseHeight(text, 0, end, top, bottom, m)
        m.ascent = -up
        m.top = -up
        m.descent = height - up
        m.bottom = height - up
    }
}

/** Text whose line has exactly the height it is given, [line] times its size. [lines] is the most it may take, 0 for as many as it needs. */
class Txt(text: String, ink: Ink, private val line: Float = 1.4f, lines: Int = 0) : TextView(Kit.context) {
    init {
        includeFontPadding = false
        typeface = Kit.font(ink.weight)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Kit.sp(ink.size))
        setTextColor(ink.tone)
        letterSpacing = ink.gap
        fontFeatureSettings = "tnum"
        breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE
        hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
        if (lines > 0) {
            maxLines = lines
            ellipsize = TextUtils.TruncateAt.END
        }
        if (lines == 1) setHorizontallyScrolling(true)
        say(text)
    }

    /** With other pieces after it, each with its own look; the line keeps the height of the first. What does not fit in it goes on with the height of the last. */
    fun say(text: String, vararg more: Pair<String, Ink>): Txt {
        val all = SpannableStringBuilder(text)
        for ((piece, ink) in more) {
            val from = all.length
            all.append(piece)
            all.setSpan(InkSpan(ink), from, all.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val last = more.lastOrNull()?.second?.let { ink -> TextPaint().apply { InkSpan(ink).updateMeasureState(this) } }
        all.setSpan(Line(paint, (paint.textSize * line).roundToInt(), if (last == null) null else Line(last, (last.textSize * 1.4f).roundToInt())), 0, all.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        setText(all, BufferType.SPANNABLE)
        return this
    }

    fun centred(): Txt = apply { gravity = Gravity.CENTER_HORIZONTAL }

    fun ended(): Txt = apply { gravity = Gravity.END }

    override fun hasOverlappingRendering() = false
}

// -------------------------------------------------------------------- boxes

/**
 * A box that fades with its shadows whole. Android draws a half seen view in a layer as large as the view, which cuts what falls outside it,
 * so the shadows would come all at once at the end; this layer leaves them room.
 */
interface Veiled {
    var veil: Float
    var fading: android.animation.ValueAnimator?
}

private val ROOM get() = 90.dpf

private inline fun View.veiled(canvas: Canvas, veil: Float, draw: () -> Unit) {
    if (veil == 0f) return
    val at = canvas.saveLayerAlpha(-ROOM, -ROOM, width + ROOM, height + ROOM, (veil * 255).roundToInt())
    draw()
    canvas.restoreToCount(at)
}

/** How much of it is seen, with its shadows. */
var View.seen: Float
    get() = if (this is Veiled) veil else alpha
    set(x) {
        if (this !is Veiled) return run { alpha = x }
        fading?.cancel()
        veil = x
    }

fun View.fade(to: Float, time: Long, wait: Long = 0, curve: Interpolator = Kit.OUT) {
    if (this !is Veiled) return animate().alpha(to).setDuration(time).setStartDelay(wait).setInterpolator(curve).start()
    fading?.cancel()
    fading = android.animation.ValueAnimator.ofFloat(veil, to).apply {
        duration = time
        startDelay = wait
        interpolator = curve
        addUpdateListener { veil = it.animatedValue as Float }
        start()
    }
}

/** Things under each other, or beside each other. Nothing is cut at its edges, so shadows are whole. */
open class Stack(vertical: Boolean) : LinearLayout(Kit.context), Veiled {
    override var fading: android.animation.ValueAnimator? = null
    override var veil = 1f
        set(x) {
            field = x
            invalidate()
        }
    private var inLayer = false

    // With a ground of its own Android calls draw, without one only dispatchDraw.
    override fun draw(canvas: Canvas) {
        if (veil == 1f) return super.draw(canvas)
        inLayer = true
        veiled(canvas, veil) { super.draw(canvas) }
        inLayer = false
    }

    override fun dispatchDraw(canvas: Canvas) = if (veil == 1f || inLayer) super.dispatchDraw(canvas) else veiled(canvas, veil) { super.dispatchDraw(canvas) }

    init {
        orientation = if (vertical) VERTICAL else HORIZONTAL
        clipChildren = false
        clipToPadding = false
        isBaselineAligned = false
        if (!vertical) gravity = Gravity.CENTER_VERTICAL
    }

    fun <V : View> add(
        view: V, w: Number = if (orientation == VERTICAL) FILL else WRAP, h: Number = WRAP, left: Number = 0, top: Number = 0, right: Number = 0, bottom: Number = 0,
        share: Float = 0f, at: Int = -1, index: Int = -1,
    ): V {
        val p = LayoutParams(length(w), length(h), share)
        p.setMargins(left.dp, top.dp, right.dp, bottom.dp)
        if (at != -1) p.gravity = at
        addView(view, index, p)
        return view
    }

    /** As tall as what is in it, see [Pile]. */
    override fun onMeasure(w: Int, h: Int) {
        if (MeasureSpec.getMode(h) == MeasureSpec.AT_MOST) {
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            if (measuredHeight <= MeasureSpec.getSize(h)) return
        }
        super.onMeasure(w, h)
    }

    fun space(share: Float = 1f) = add(View(context), if (orientation == VERTICAL) FILL else 0, if (orientation == VERTICAL) 0 else 1, share = share)
}

internal fun length(n: Number): Int = if (n == FILL || n == WRAP) n.toInt() else n.dp

/** Things over each other. */
open class Pile : FrameLayout(Kit.context), Veiled {
    override var fading: android.animation.ValueAnimator? = null
    override var veil = 1f
        set(x) {
            field = x
            invalidate()
        }
    private var inLayer = false

    override fun draw(canvas: Canvas) {
        if (veil == 1f) return super.draw(canvas)
        inLayer = true
        veiled(canvas, veil) { super.draw(canvas) }
        inLayer = false
    }

    init {
        clipChildren = false
        clipToPadding = false
    }

    fun <V : View> add(
        view: V, w: Number = FILL, h: Number = WRAP, left: Number = 0, top: Number = 0, right: Number = 0, bottom: Number = 0, at: Int = Gravity.TOP or Gravity.START, index: Int = -1,
    ): V {
        val p = LayoutParams(length(w), length(h), at)
        p.setMargins(left.dp, top.dp, right.dp, bottom.dp)
        addView(view, index, p)
        return view
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (veil == 1f || inLayer) return within(canvas)
        veiled(canvas, veil) { within(canvas) }
    }

    private fun within(canvas: Canvas) {
        cut(canvas)
        super.dispatchDraw(canvas)
    }

    /** As tall as what is in it: a ground that fills it does not make it taller. */
    override fun onMeasure(w: Int, h: Int) {
        if (MeasureSpec.getMode(h) != MeasureSpec.AT_MOST) return super.onMeasure(w, h)
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        if (measuredHeight > MeasureSpec.getSize(h)) return super.onMeasure(w, h)
        val filling = (0 until childCount).count { getChildAt(it).layoutParams.height == FILL.toInt() }
        if (filling > 0 && childCount > 1) super.onMeasure(w, MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY))
    }
}

inline fun col(build: Stack.() -> Unit = {}): Stack = Stack(true).apply(build)

inline fun row(build: Stack.() -> Unit = {}): Stack = Stack(false).apply(build)

inline fun pile(build: Pile.() -> Unit = {}): Pile = Pile().apply(build)

fun <V : View> V.pad(left: Number, top: Number = left, right: Number = left, bottom: Number = top): V = apply { setPadding(left.dp, top.dp, right.dp, bottom.dp) }

fun <V : View> V.face(face: Drawable?): V = apply { background = face }

fun <V : View> V.named(text: String): V = apply { contentDescription = text }

/** The name by which the guide finds it. */
fun <V : View> V.mark(name: String): V = apply { setTag(R.id.mark, name) }

/** Rows of equal cells, [columns] in each. */
fun grid(columns: Int, gapX: Number, gapY: Number, cells: List<View>, height: Number = WRAP): Stack = col {
    cells.chunked(columns).forEachIndexed { j, line ->
        add(row {
            gravity = Gravity.TOP
            for (i in 0 until columns) add(line.getOrNull(i) ?: View(context), 0, if (height == WRAP) FILL else height, left = if (i > 0) gapX else 0, share = 1f)
        }, top = if (j > 0) gapY else 0)
    }
}

/** A picture taken of a page does not know the round outlines, so there they are cut again. */
fun View.cut(canvas: Canvas) {
    val radius = getTag(R.id.round) as? Float ?: return
    if (!canvas.isHardwareAccelerated) canvas.clipPath(Path().apply { addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, Path.Direction.CW) })
}

/** Cuts everything inside to round corners. */
fun <V : View> V.rounded(radius: Number): V = apply {
    setTag(R.id.round, radius.dpf)
    outlineProvider = object : android.view.ViewOutlineProvider() {
        override fun getOutline(view: View, outline: android.graphics.Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius.dpf)
    }
    clipToOutline = true
}

/** It gives way under the finger and springs back. */
@SuppressLint("ClickableViewAccessibility")
fun <V : View> V.press(scale: Float = .96f, tap: (V) -> Unit): V = apply {
    isClickable = true
    isFocusable = true
    setOnClickListener { tap(this) }
    setOnTouchListener { _, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (Kit.lively) animate().scaleX(scale).scaleY(scale).setDuration(120).setInterpolator(Kit.OUT).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> animate().scaleX(1f).scaleY(1f).setDuration(if (Kit.lively) 500 else 0).setInterpolator(Spring).start()
        }
        false
    }
    accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = "android.widget.Button"
        }
    }
}

// -------------------------------------------------------------------- signs

/** A sign drawn with one line, on a 24 by 24 square. */
class Sign(private val name: String, size: Number, tone: Int, private val weight: Float = 1.6f) : View(Kit.context) {
    private val side = size.dp
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = tone
    }

    init {
        minimumWidth = side
        minimumHeight = side
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    var tone: Int
        get() = paint.color
        set(value) {
            paint.color = value
            invalidate()
        }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(resolveSize(side, w), resolveSize(side, h))

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        val k = side / 24f
        path.set(Signs.path(name))
        path.transform(Matrix().apply {
            setScale(k, k)
            postTranslate((w - side) / 2f, (h - side) / 2f)
        })
        paint.strokeWidth = weight * k
    }

    override fun onDraw(canvas: Canvas) = canvas.drawPath(path, paint)

    override fun hasOverlappingRendering() = false
}

object Signs {
    private val drawn = HashMap<String, Path>()
    private val LINES = mapOf(
        "arrow" to "M8 16L16 8M9.500 8H16V14.500",
        "clip" to "M19.5 11.2l-7.6 7.6a4.6 4.6 0 0 1-6.5-6.5l7.9-7.9a3.1 3.1 0 0 1 4.4 4.4l-7.9 7.9a1.5 1.5 0 0 1-2.2-2.2l7.2-7.2",
        "doc" to "M7 3.5h6.5L18 8v10.5a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2zM13.2 3.6V8.3H18M8.5 13h6M8.5 16.5h4",
        "close" to "M7 7l10 10M17 7L7 17",
        "gear" to "M10.16 5.35L10.48 3.13L13.52 3.13L13.84 5.35L15.40 6.00L17.20 4.65L19.35 6.80L18.00 8.60L18.65 10.16L20.87 10.48L20.87 13.52L18.65 13.84L18.00 15.40" +
            "L19.35 17.20L17.20 19.35L15.40 18.00L13.84 18.65L13.52 20.87L10.48 20.87L10.16 18.65L8.60 18.00L6.80 19.35L4.65 17.20L6.00 15.40L5.35 13.84L3.13 13.52L3.13 10.48" +
            "L5.35 10.16L6.00 8.60L4.65 6.80L6.80 4.65L8.60 6.00zM12 9.100a2.900 2.900 0 1 0 0 5.800 2.900 2.900 0 0 0 0-5.800z",
        "bin" to "M4.500 7h15M9.500 7V4.500h5V7M6.500 7l.9 12.500h9.200L17.500 7M10.300 10.800v5M13.700 10.800v5",
        "give" to "M14 10.800C11 9 9.900 7.400 9.900 5.700A2.250 2.250 0 0 1 14 4.500a2.250 2.250 0 0 1 4.100 1.200C18.100 7.400 17 9 14 10.800zM3 14.200h2.600l2.300-.8c.8-.3 1.700-.2 2.400.2l1.600.9h2.300" +
            "a1.400 1.400 0 0 1 0 2.800h-3.400M14.900 16.700l4.200-1.900a1.400 1.400 0 0 1 1.300 2.500l-5.200 3c-.9.500-2 .6-3 .3l-4-1.200H3",
        "back" to "M14.500 6l-6 6 6 6",
        "next" to "M9.500 6l6 6-6 6",
        "plus" to "M12 5v14M5 12h14",
        "check" to "M5 12.500l4.500 4.500L19 7.500",
        "photo" to "M4 5h16v14H4zM4.500 17l4.500-5 3.500 3.500 2.500-2.500 4.500 4.500M15.500 8a1.300 1.300 0 1 0 0 2.600 1.300 1.300 0 0 0 0-2.600z",
        "cam" to "M4 8h3.500L9 5.500h6L16.500 8H20v11H4zM12 10a3.500 3.500 0 1 0 0 7 3.500 3.500 0 0 0 0-7z",
        "sync" to "M19.500 9.500A8 8 0 0 0 5 8M4.500 4.500V8.500h4M4.500 14.500A8 8 0 0 0 19 16M19.500 19.500V15.500h-4",
        "day" to "M5 6.500h14v13H5zM5 10.500h14M8.500 4v4.500M15.500 4v4.500",
        "clock" to "M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 7.500V12l3 2",
        "open" to "M14 4.500h5.500V10M10 19.500H4.500V14M19 5l-6 6M5 19l6-6",
        "down" to "M6 9.500l6 6 6-6",
        "bell" to "M6.500 16.500V11a5.500 5.500 0 0 1 11 0v5.500l1.500 2H5zM10 21h4",
    )

    fun path(name: String): Path = drawn.getOrPut(name) { read(LINES.getValue(name)) }

    private val piece = Regex("[MmLlHhVvCcAaZz]|-?(?:\\d*\\.\\d+|\\d+)")

    /** The drawings are written as in SVG; only the commands they use are known here. */
    fun read(text: String): Path {
        val words = piece.findAll(text).map { it.value }.toList()
        val p = Path()
        var i = 0
        var x = 0f
        var y = 0f
        var startX = 0f
        var startY = 0f
        var command = 'M'
        fun n() = words[i++].toFloat()
        while (i < words.size) {
            if (words[i][0].isLetter()) command = words[i++][0]
            val near = command.isLowerCase()
            val ox = if (near) x else 0f
            val oy = if (near) y else 0f
            when (command.lowercaseChar()) {
                'm' -> {
                    x = ox + n()
                    y = oy + n()
                    p.moveTo(x, y)
                    startX = x
                    startY = y
                    command = if (near) 'l' else 'L'
                }
                'l' -> {
                    x = ox + n()
                    y = oy + n()
                    p.lineTo(x, y)
                }
                'h' -> {
                    x = ox + n()
                    p.lineTo(x, y)
                }
                'v' -> {
                    y = oy + n()
                    p.lineTo(x, y)
                }
                'c' -> {
                    val a = FloatArray(6) { q -> (if (q % 2 == 0) ox else oy) + n() }
                    p.cubicTo(a[0], a[1], a[2], a[3], a[4], a[5])
                    x = a[4]
                    y = a[5]
                }
                'a' -> {
                    val r = n()
                    n()
                    n()
                    val large = n() != 0f
                    val sweep = n() != 0f
                    val ex = ox + n()
                    val ey = oy + n()
                    arc(p, x, y, r, large, sweep, ex, ey)
                    x = ex
                    y = ey
                }
                'z' -> {
                    p.close()
                    x = startX
                    y = startY
                }
            }
        }
        return p
    }

    /** An arc of a circle between two points. */
    private fun arc(p: Path, x0: Float, y0: Float, radius: Float, large: Boolean, sweep: Boolean, x1: Float, y1: Float) {
        val dx = (x1 - x0) / 2.0
        val dy = (y1 - y0) / 2.0
        val half = Math.hypot(dx, dy)
        val r = maxOf(radius.toDouble(), half)
        val off = Math.sqrt(maxOf(0.0, r * r - half * half)) / half * if (large == sweep) -1 else 1
        val cx = (x0 + x1) / 2 - dy * off
        val cy = (y0 + y1) / 2 + dx * off
        val from = Math.toDegrees(Math.atan2(y0 - cy, x0 - cx))
        var turn = Math.toDegrees(Math.atan2(y1 - cy, x1 - cx)) - from
        if (sweep && turn < 0) turn += 360 else if (!sweep && turn > 0) turn -= 360
        p.arcTo((cx - r).toFloat(), (cy - r).toFloat(), (cx + r).toFloat(), (cy + r).toFloat(), from.toFloat(), turn.toFloat(), false)
    }
}

fun near(a: Float, b: Float) = abs(a - b) < .5f

/** The text of a view that is being read aloud or tested. */
fun View.words(): String = when (this) {
    is TextView -> text.toString()
    is ViewGroup -> (0 until childCount).joinToString(" ") { getChildAt(it).words() }
    else -> ""
}
