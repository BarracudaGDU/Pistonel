package ro.pistonel.app

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Outline
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.inputmethod.InputMethodManager
import android.widget.ScrollView

/** The panel that rises from below, with the page darkened behind it. It is dragged down to close. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Panel(private val top: () -> Int) : Pile() {
    private val shade = View(context)
    private val sheet = Holder()
    private val scroll = object : ScrollView(context) {
        override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(h), MeasureSpec.AT_MOST) else h)
    }
    var body: Stack = col()
        private set
    var isOpen = false
        private set
    var photo: java.io.File? = null // The photo of the certificate, while its data are being checked.
    var onShut: (() -> Unit)? = null
    private var startY = 0f
    private var startAt = 0L

    init {
        visibility = INVISIBLE
        add(shade, FILL, FILL)
        shade.setOnClickListener { shut() }
        shade.contentDescription = "Închide"
        add(sheet, at = Gravity.BOTTOM)
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = OVER_SCROLL_NEVER
        scroll.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height + 30.dp, 30.dpf)
        }
        scroll.clipToOutline = true
        sheet.add(scroll)
        repaint()
    }

    private inner class Holder : Pile() {
        override fun onMeasure(w: Int, h: Int) {
            val all = MeasureSpec.getSize(h)
            val most = minOf(all * 94 / 100, all - top() - 12.dp)
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(most, MeasureSpec.AT_MOST))
        }
    }

    fun repaint() {
        shade.setBackgroundColor(Look.c("181e2c/.38", "0e1815/.56"))
        sheet.background = Look.sheet()
    }

    /** Shows a title and what is under it, in place of what the panel had. */
    fun show(title: String, build: Stack.() -> Unit) {
        repaint()
        onShut?.invoke()
        onShut = null
        val was = if (isOpen) sheet.height else 0
        val now = col {
            pad(20, 0, 20, 24)
            isFocusableInTouchMode = true // So that no field takes the keyboard by itself.
            val handle = col {
                add(pile { add(View(context).face(Face(3, "bg " + Look.s("e7eaef", "526c65"))), 38, 5, at = MIDDLE) }, FILL, 40)
                add(Txt(title, Look.t(18, 600, gap = -.02f)).apply { tag = "title" }, bottom = 16)
                accessibilityPaneTitle(title)
            }
            handle.setOnTouchListener { _, e -> drag(e) }
            add(handle)
            build()
        }
        body = now
        scroll.removeAllViews()
        scroll.addView(now, FILL, WRAP)
        scroll.scrollTo(0, 0)
        if (isOpen) return glideFrom(was)
        isOpen = true
        visibility = VISIBLE
        if (!Kit.lively) {
            sheet.translationY = 0f
            shade.alpha = 1f
            return
        }
        shade.alpha = 0f
        shade.animate().alpha(1f).setDuration(300).start()
        sheet.visibility = INVISIBLE
        sheet.post {
            sheet.visibility = VISIBLE
            sheet.translationY = sheet.height + 72.dpf // Its shadow comes from outside the screen too.
            sheet.animate().translationY(0f).setDuration(500).setInterpolator(Kit.OUT).start()
        }
    }

    /** Changes something in the panel; if its height changes with it, it glides there. */
    fun glide(change: () -> Unit) {
        val was = sheet.height
        change()
        glideFrom(was)
    }

    private fun glideFrom(was: Int) {
        if (!Kit.lively || was == 0) return
        sheet.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                sheet.viewTreeObserver.removeOnPreDrawListener(this)
                val d = sheet.height - was
                if (d == 0) return true
                // A panel that gets lower is drawn on below its edge until it is down.
                val under = View(context).apply { setBackgroundColor(Look.c("ffffff", "33423e")) }
                if (d < 0) sheet.add(under, FILL, 0, at = Gravity.BOTTOM).apply {
                    layoutParams.height = -d
                    translationY = -d.toFloat()
                }
                sheet.translationY = d.toFloat()
                sheet.animate().translationY(0f).setDuration(360).setInterpolator(Kit.OUT).withEndAction { sheet.removeView(under) }.start()
                return true
            }
        })
    }

    fun toTop() = scroll.scrollTo(0, 0)

    fun reveal(view: View) = scroll.post {
        val r = android.graphics.Rect()
        view.getDrawingRect(r)
        if (view.isAttachedToWindow && isParentOf(view)) {
            scroll.offsetDescendantRectToMyCoords(view, r)
            val y = scroll.scrollY
            if (r.bottom > y + scroll.height) scroll.smoothScrollTo(0, r.bottom - scroll.height + 24.dp) else if (r.top < y) scroll.smoothScrollTo(0, r.top - 8.dp)
        }
    }

    private fun isParentOf(view: View): Boolean {
        var p = view.parent
        while (p != null && p !== scroll) p = p.parent
        return p != null
    }

    fun shut() {
        if (!isOpen) return
        isOpen = false
        onShut?.invoke()
        onShut = null
        photo = null
        context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(windowToken, 0)
        if (!Kit.lively) {
            visibility = INVISIBLE
            return
        }
        shade.animate().alpha(0f).setDuration(300).start()
        sheet.animate().translationY(sheet.height + 72.dpf).setDuration(420).setInterpolator(Kit.OUT).withEndAction { if (!isOpen) visibility = INVISIBLE }.start()
    }

    /** While it leaves, touches reach the page behind. */
    override fun dispatchTouchEvent(e: MotionEvent): Boolean = isOpen && super.dispatchTouchEvent(e)

    private fun drag(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = e.rawY
                startAt = e.eventTime
                sheet.animate().cancel()
            }
            MotionEvent.ACTION_MOVE -> {
                sheet.translationY = maxOf(0f, e.rawY - startY)
                shade.alpha = 1 - sheet.translationY / sheet.height
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val d = sheet.translationY
                val speed = d / Kit.density / maxOf(1, e.eventTime - startAt)
                if (d > sheet.height * .3f || (d > 30.dpf && speed > .6f)) return true.also { shut() }
                sheet.animate().translationY(0f).setDuration(300).setInterpolator(Kit.OUT).start()
                shade.animate().alpha(1f).setDuration(200).start()
            }
        }
        return true
    }
}

fun View.accessibilityPaneTitle(title: String) {
    if (android.os.Build.VERSION.SDK_INT >= 28) accessibilityPaneTitle = title
}

/** Runs from 0 to 1. */
fun glide(time: Long, curve: android.animation.TimeInterpolator?, wait: Long = 0, end: () -> Unit = {}, step: (Float) -> Unit): ValueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
    duration = time
    startDelay = wait
    interpolator = curve
    addUpdateListener { step(it.animatedValue as Float) }
    addListener(object : android.animation.AnimatorListenerAdapter() {
        private var stopped = false

        override fun onAnimationCancel(animation: android.animation.Animator) {
            stopped = true
        }

        override fun onAnimationEnd(animation: android.animation.Animator) {
            if (!stopped) end()
        }
    })
    start()
}
