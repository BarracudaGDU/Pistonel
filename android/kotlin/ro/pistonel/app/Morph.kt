package ro.pistonel.app

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator

/**
 * Holds a page that opens from a card and closes back into it. While it moves, the page and a picture of the card are seen in one frame,
 * which has the card's corners and shadow at one end and the edges of the screen at the other.
 */
class Morph(page: View) : Pile() {
    var page = page
        private set

    private class Card(val picture: Bitmap?, val at: RectF, val face: Face?, val corner: Float)

    private var card: Card? = null
    private var open = 1f // 0 is the card, 1 the whole page.
    private var old = 0f // How much of what is leaving is still seen.
    private var new = 1f
    private var closing = false
    private var run: ValueAnimator? = null
    private val frame = RectF()
    private val clip = Path()
    private val ground = Paint()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        add(page, FILL, FILL)
    }

    /** The same page, drawn again. */
    fun swap(now: View) {
        removeView(page)
        page = now
        add(now, FILL, FILL)
    }

    /** The place of the card, whatever its size while it is pressed. */
    private fun card(of: View?): Card? {
        if (of == null || of.width == 0 || !Kit.lively || !isAttachedToWindow && parent == null) return null
        val stage = parent as ViewGroup
        val r = android.graphics.Rect(0, 0, of.width, of.height)
        stage.offsetDescendantRectToMyCoords(of, r)
        val picture = Bitmap.createBitmap(of.width, of.height, Bitmap.Config.ARGB_8888)
        of.draw(Canvas(picture))
        val face = of.background as? Face
        return Card(picture, RectF(r), face, if (face == null) 0f else face.corner)
    }

    fun openFrom(view: View?, done: () -> Unit) {
        closing = false
        card = card(view)
        if (card == null) return done()
        view?.visibility = INVISIBLE
        play({ open = it }) {
            view?.visibility = VISIBLE
            card = null
            page.alpha = 1f
            invalidate()
            done()
        }
    }

    fun closeInto(view: View?, done: () -> Unit) {
        closing = true
        card = card(view)
        if (card == null) return done()
        view?.visibility = INVISIBLE
        play({ open = 1 - it }) {
            view?.visibility = VISIBLE
            done()
        }
    }

    private fun play(step: (Float) -> Unit, end: () -> Unit) {
        run?.cancel()
        val time = 600f
        step(0f)
        old = 1f
        new = 0f
        page.alpha = if (closing) 1f else 0f
        invalidate()
        run = glide(time.toLong(), null, end = end) {
            step(CURVE.getInterpolation(it))
            old = 1 - (it * time / 140).coerceAtMost(1f)
            new = (it * time / 250).coerceAtMost(1f)
            page.alpha = if (closing) old else new
            invalidate()
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        val c = card ?: return super.dispatchDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        frame.set(c.at.left * (1 - open), c.at.top * (1 - open), c.at.right + (w - c.at.right) * open, c.at.bottom + (h - c.at.bottom) * open)
        val r = c.corner * (1 - open)
        c.face?.shadowsAt(canvas, frame, r, 255)
        canvas.save()
        if (c.face != null || !closing) {
            clip.rewind()
            clip.addRoundRect(frame, r, r, Path.Direction.CW)
            canvas.clipPath(clip)
            ground.color = Look.ground
            canvas.drawPath(clip, ground)
        }
        canvas.save()
        canvas.translate(frame.left, frame.top)
        val k = frame.width() / w
        canvas.scale(k, k)
        if (page.alpha > 0f) super.dispatchDraw(canvas)
        canvas.restore()
        val seen = if (closing) new else old
        val picture = c.picture
        if (seen > 0f && picture != null) {
            paint.alpha = (255 * seen).toInt()
            val q = if (closing) maxOf(frame.width() / picture.width, frame.height() / picture.height) else frame.width() / picture.width
            canvas.translate(frame.left, frame.top)
            canvas.scale(q, q)
            canvas.drawBitmap(picture, 0f, 0f, paint)
        }
        canvas.restore()
    }

    override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean = card != null || super.dispatchTouchEvent(e) // Nothing is pressed while it moves.

    companion object {
        private val CURVE = PathInterpolator(.22f, .9f, .24f, 1f)
    }
}
