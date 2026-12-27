package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.LocalDateTime

/** Frames from the middle of the movements. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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

    @Test fun movements() {
        Day.clock = { LocalDateTime.of(2026, 12, 26, 12, 0) }
        val night = System.getProperty("night") == "1"
        RuntimeEnvironment.setQualifiers("ro-rRO-w390dp-h844dp-${if (night) "night" else "notnight"}-xhdpi")
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("aplicatie", 0).edit().putString("ghid", "gata").apply()
        File(app.filesDir, "date.json").writeText(File("date/full.json").readText())
        Update.latest = "http://127.0.0.1:9/"
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        a = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().visible().get()
        film("00-pornire", listOf(33, 300, 700, 1100, 1500, 1900, 2400)) { }; go(1500)
        if (System.getProperty("part") == "1") { film("01-masina", listOf(33, 80, 224, 480, 800, 1100, 1400)) { s.openCar(0, all(s.home) { it.isClickable && it.contentDescription?.startsWith("Volkswagen") == true }.firstOrNull()) }; return }
        film("01-masina") { s.openCar(0, all(s.home) { it.isClickable && it.contentDescription?.startsWith("Volkswagen") == true }.firstOrNull()) }
        film("02-service") { one("go:Service").performClick() }
        film("03-panou") { one("Am făcut revizia").performClick() }
        film("04-panou-jos") { a.onBackPressed() }
        film("05-inapoi") { a.onBackPressed() }
        film("06-date") { one("go:Date").performClick() }
        film("07-inapoi") { a.onBackPressed() }
        film("08-acte") { one("go:Acte").performClick() }
        film("09-rand") { one("doc:0").performClick() }
        film("10-rand-inchis") { one("doc:0").performClick() }
        film("11-inapoi") { a.onBackPressed() }
        film("12-acasa") { a.onBackPressed() }
        film("13-setari") { one("gear").performClick() }
        film("14-tema") { all(s.top() ?: s.home) { it.isClickable && it.contentDescription?.toString() == if (night) "Zi" else "Noapte" }.firstOrNull()?.performClick() ?: println("fără temă") }
    }
}
