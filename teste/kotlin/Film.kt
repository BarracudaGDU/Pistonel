package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.LocalDateTime

/** The desktop has no android.graphics.Camera: the same turn around the vertical axis, computed. Without it the cover of the notebook stays over the page. */
@org.robolectric.annotation.Implements(android.graphics.Camera::class)
class Turn {
    private var y = 0f
    private var d = 576f
    private var kept = 0f to 576f

    @org.robolectric.annotation.Implementation fun save() { kept = y to d }

    @org.robolectric.annotation.Implementation fun restore() { y = kept.first; d = kept.second }

    @org.robolectric.annotation.Implementation fun setLocation(a: Float, b: Float, z: Float) { d = -z * 72 }

    @org.robolectric.annotation.Implementation fun rotateY(v: Float) { y += v }

    @org.robolectric.annotation.Implementation fun getMatrix(m: android.graphics.Matrix) {
        val r = Math.toRadians(y.toDouble())
        m.setValues(floatArrayOf(Math.cos(r).toFloat(), 0f, 0f, 0f, 1f, 0f, (-Math.sin(r) / d).toFloat(), 0f, 1f))
    }
}

/** Frames from the middle of the movements. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 27, 28, 29, 30, 31, 32, 33, 34, 35], shadows = [Turn::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Film {
    private lateinit var a: MainActivity
    private val s get() = a.shell
    private val dir = File("/tmp/shot/" + System.getProperty("film", "film")).apply { mkdirs() }
    private fun go(ms: Long) = Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun all(v: View, ok: (View) -> Boolean): List<View> = if (v.visibility != View.VISIBLE) emptyList() else (if (ok(v)) listOf(v) else emptyList()) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it), ok) } else emptyList()
    private fun one(m: String): View { val r: View = s.years ?: if (s.panel.isOpen) s.panel else s.top() ?: s.home; return all(r) { it.getTag(R.id.mark) == m || it.tag == m || it.isClickable && it.contentDescription?.toString() == m }.firstOrNull() ?: throw AssertionError("$m lipsește") }
    private fun film(name: String, at: List<Int> = listOf(33, 80, 144, 224, 336, 480, 700), act: () -> Unit) {
        act(); var t = 0
        for (x in at) {
            go((x - t).toLong()); t = x
            val b = Bitmap.createBitmap(390, 844, Bitmap.Config.ARGB_8888)
            val c = Canvas(b); c.scale(.5f, .5f); s.draw(c)
            File(dir, "$name-%04d.png".format(x)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 30, it) }
        }
        go(1500)
    }

    private fun open(night: Boolean) {
        Day.clock = { LocalDateTime.of(2026, 12, 26, 12, 0) }
        RuntimeEnvironment.setQualifiers("ro-rRO-w390dp-h844dp-${if (night) "night" else "notnight"}-xhdpi")
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("aplicatie", 0).edit().putString("ghid", "gata").putBoolean("donare", false).apply()
        File(app.filesDir, "date.json").writeText(File("date/full.json").readText())
        Update.latest = "http://127.0.0.1:9/"
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        a = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().visible().get()
    }

    private fun car() = s.openCar(0, all(s.home) { it.isClickable && it.contentDescription?.startsWith("Volkswagen") == true }.firstOrNull())

    private fun picture(v: View) = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }

    /** The wrench and the camera wait on their first frame until the page has arrived, run from there without a jump, go on over a redrawn page and stop on the last. */
    @Test fun cardFilms() {
        open(false)
        go(4000)
        car()
        while (s.top() == null) go(16)
        for (card in listOf("Service", "Documente")) assertTrue("$card nu pornește de la prima imagine", apart(picture(one("go:$card")), last(card)) > 4)
        var was = listOf("Service", "Documente").map { picture(one("go:$it")) }
        val steps = ArrayList<List<Double>>()
        for (t in 1..90) {
            go(48)
            Thread.sleep(12) // The frames are read on another thread, in real time.
            if (t == 20) s.refresh()
            if (t == 20) go(16)
            val now = listOf("Service", "Documente").map { picture(one("go:$it")) }
            steps += now.zip(was) { a, b -> apart(a, b) }
            was = now
        }
        println("Mișcarea între imagini, cheia și aparatul: " + steps.joinToString(" ") { "%.1f/%.1f".format(it[0], it[1]) })
        for (k in 0..1) {
            assertTrue("a sărit", steps.maxOf { it[k] } < 16)
            assertTrue("n-a mers", steps.count { it[k] > .3 } > 25)
            assertTrue("nu s-a oprit", steps.takeLast(4).all { it[k] == 0.0 })
        }
        assertTrue("alt sfârșit", listOf("Service", "Documente").zip(was).all { (card, b) -> apart(b, last(card)) == 0.0 })
    }

    /** The card as it is when nothing moves. */
    private fun last(card: String): Bitmap {
        val name = "go:$card"
        val here = one(name)
        val page = CarPage(s, s.car!!)
        page.measure(View.MeasureSpec.makeMeasureSpec(s.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(s.height, View.MeasureSpec.EXACTLY))
        page.layout(0, 0, s.width, s.height)
        return picture(page.findViewWithTag<View>(name).also { check(it.width == here.width) })
    }

    private fun apart(a: Bitmap, b: Bitmap): Double {
        var sum = 0L
        var n = 0
        for (y in 0 until a.height step 4) for (x in 0 until a.width step 4) {
            sum += Math.abs((a.getPixel(x, y) shr 8 and 255) - (b.getPixel(x, y) shr 8 and 255))
            n++
        }
        return sum.toDouble() / n
    }

    @Test fun movements() {
        val night = System.getProperty("night") == "1"
        open(night)
        film("00-pornire", listOf(33, 300, 700, 1100, 1500, 1900, 2400)) { }; go(1500)
        if (System.getProperty("part") == "1") { film("01-masina", listOf(33, 80, 224, 480, 800, 1100, 1400)) { car() }; return }
        film("01-masina") { car() }
        film("02-service") { one("go:Service").performClick() }
        film("03-panou") { one("Am făcut revizia").performClick() }
        film("04-panou-jos") { a.onBackPressed() }
        film("05-inapoi") { a.onBackPressed() }
        film("06-date") { one("go:Documente").performClick() }
        film("07-inapoi") { a.onBackPressed() }
        film("08-acte") { one("go:Expirări").performClick() }
        film("09-rand") { one("doc:0").performClick() }
        film("10-rand-inchis") { one("doc:0").performClick() }
        film("11-inapoi") { a.onBackPressed() }
        film("12-acasa") { a.onBackPressed() }
        film("13-setari") { one("gear").performClick() }
        film("14-tema") { all(s.top() ?: s.home) { it.isClickable && it.contentDescription?.toString() == if (night) "Zi" else "Noapte" }.firstOrNull()?.performClick() ?: println("fără temă") }
    }
}
