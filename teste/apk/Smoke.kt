import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** The shrunk classes that go into the APK, used only from outside, with the movements on. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ro-rRO-w390dp-h844dp-notnight-xhdpi")
class Smoke {
    private lateinit var a: Activity
    private val root get() = a.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
    private var n = 0
    private fun settle(ms: Long = 1500) = shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun all(v: View): List<View> = if (v.visibility != View.VISIBLE) emptyList() else listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()
    private fun draw(name: String) { val b = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888); root.draw(Canvas(b)); File("/tmp/shot/smoke").mkdirs(); File("/tmp/shot/smoke/%02d-$name.png".format(n++)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 30, it) } }
    private fun tap(what: String, last: Boolean = true) {
        val l = all(root).filter { it.isClickable && ((it.contentDescription?.toString() ?: (it as? TextView)?.text?.toString() ?: "").startsWith(what) || it.contentDescription == null && it !is TextView && all(it).size < 30 && all(it).any { q -> q is TextView && q.text.startsWith(what) }) }
        assertTrue("$what nu e pe ecran: " + all(root).filter { it.isClickable }.map { it.contentDescription ?: (it as? TextView)?.text }, l.isNotEmpty()); (if (last) l.last() else l.first()).performClick(); settle(); draw(what.replace(Regex("[^A-Za-z]"), ""))
    }
    private fun back() { a.onBackPressed(); settle() }

    @Test fun walk() {
        val c = RuntimeEnvironment.getApplication()
        c.getSharedPreferences("aplicatie", 0).edit().putString("ghid", "gata").apply()
        File(c.filesDir, "date.json").writeText(File("date/full.json").readText())
        a = Robolectric.buildActivity(Class.forName("ro.pistonel.app.MainActivity") as Class<out Activity>).setup().get(); settle(); draw("start")
        tap("Volkswagen"); tap("Service"); tap("Am făcut revizia"); tap("Continuă"); tap("Continuă"); tap("Salvează revizia"); settle(3000); draw("salvat")
        assertEquals(8, org.json.JSONObject(File(c.filesDir, "date.json").readText()).getJSONArray("cars").getJSONObject(0).getJSONArray("work").length())
        tap("Istoric", false); back(); back(); tap("Acte"); tap("RCA"); tap("Reînnoiește"); tap("Salvează"); settle(3000); back()
        tap("Costuri"); tap("Pe ce"); back(); back(); tap("Date"); tap("Fotografiază"); back(); back(); back()
        tap("Setări"); tap("Noapte"); settle(3000); draw("noapte"); tap("English"); settle(3000); draw("engleza"); back()
        val m = android.appwidget.AppWidgetManager.getInstance(c); val id = shadowOf(m).createWidget(Class.forName("ro.pistonel.app.WidgetProvider") as Class<out android.appwidget.AppWidgetProvider>, c.resources.getIdentifier("widget", "layout", c.packageName))
        assertTrue(shadowOf(m).getViewFor(id).findViewById<View>(android.R.id.background).contentDescription.startsWith("Volkswagen Golf Variant"))
        val receiver = Class.forName("ro.pistonel.app.ReminderReceiver").newInstance() as android.content.BroadcastReceiver; for (q in listOf("CHECK", "PROBE")) receiver.onReceive(c, android.content.Intent("ro.pistonel.app.$q"))
        assertNotNull(shadowOf(c.getSystemService(android.app.NotificationManager::class.java)).getNotification("proba", 1))
        // The certificate, with the shrunk classes of the reader too.
        a.onBackPressed(); settle(); tap("Settings"); tap("Română"); back(); tap("Adaugă o mașină"); tap("Alege o poză"); val sa = shadowOf(a)
        var asked = sa.nextStartedActivityForResult; while (asked == null || asked.intent.action != android.content.Intent.ACTION_GET_CONTENT) asked = sa.nextStartedActivityForResult
        sa.receiveResult(asked.intent, Activity.RESULT_OK, android.content.Intent().setData(android.net.Uri.fromFile(File("date/talon.jpg").absoluteFile)))
        fun read() = all(root).filterIsInstance<android.widget.EditText>().map { it.text.toString() }
        for (i in 0..1500) { settle(20); if (read().size > 10) break; Thread.sleep(20) }; settle(3000); draw("talon")
        assertEquals("[VN 23 XMY, Ford, Focus, VF1BZ149HHF740353, K322355, 2018, 1.560 cm³, Motorină, 85 kW, Verde, B00678462X]", read().toString())
        println("ecrane $n")
    }
}
