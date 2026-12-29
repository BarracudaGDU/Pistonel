package ro.pistonel.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 27, 28, 29, 30, 31, 32, 33, 34, 35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Shots {
    private val w = Integer.getInteger("w", 390)
    private val h = Integer.getInteger("h", 844)
    private val night = System.getProperty("night") == "1"
    private val kind = System.getProperty("kind", "full")
    private val out = File(System.getProperty("out", "/tmp/shot/x")).apply { mkdirs() }
    private val only = Regex(System.getProperty("only", "."))
    private val lang = System.getProperty("lang", "ro")
    private lateinit var a: MainActivity
    private val s get() = a.shell
    private var n = 0

    private val move = System.getProperty("move") != null
    private fun idle() = if (move) Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1600)) else repeat(3) { Shadows.shadowOf(Looper.getMainLooper()).idle() }

    private fun shot(name: String) {
        idle()
        val f = "%02d-%s".format(n++, name)
        if (!only.containsMatchIn(name)) return
        val b = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888)
        s.draw(Canvas(b))
        File(out, "$f.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 30, it) }
    }

    private fun all(v: View, ok: (View) -> Boolean, to: MutableList<View> = ArrayList()): List<View> {
        if (v.visibility != View.VISIBLE) return to
        if (ok(v)) to += v
        if (v is ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i), ok, to)
        return to
    }

    private fun root(): View = if (s.gift.isOpen) s.gift else s.years ?: if (s.sites.isOpen) s.sites else if (s.panel.isOpen) s.panel else s.top() ?: s.home

    private fun has(ok: (View) -> Boolean) = all(root(), ok).isNotEmpty()

    private fun tap(ok: (View) -> Boolean, i: Int = 0) {
        val v = all(root(), ok).getOrNull(i) ?: throw AssertionError("nu e pe ecran după ${n - 1}")
        v.performClick()
        idle()
    }

    private fun mark(m: String) = { v: View -> v.getTag(R.id.mark) == m }
    private fun tag(m: String) = { v: View -> v.tag == m }
    private fun said(m: String) = { v: View -> v.isClickable && v.contentDescription?.toString() == tr(m) }
    private fun back() { a.onBackPressed(); idle() }
    private fun down() {
        val y = s.top()?.scroll ?: all(s.home, { it is Scroll })[0] as Scroll
        y.scrollTo(0, 100000); idle()
    }

    private fun fill(v: View, text: String) = (all(v, { it is android.widget.EditText })[0] as android.widget.EditText).setText(text)

    @Test
    fun run() {
        Kit.still = !move
        Day.clock = { LocalDateTime.of(2026, 12, 26, 12, 0) }
        RuntimeEnvironment.setQualifiers("ro-rRO-w${w}dp-h${h}dp-${if (night) "night" else "notnight"}-xhdpi")
        val app = RuntimeEnvironment.getApplication()
        if (lang != "ro") Lang.set(app, lang)
        app.getSharedPreferences("aplicatie", 0).edit().putString("ghid", if (kind == "ghid") "" else "gata").putBoolean("donare", false).apply()
        if (kind == "talon") File(app.filesDir, "date.json").writeText(File("date/full.json").readText())
        else if (kind != "new" && kind != "ghid") File(app.filesDir, "date.json").writeText(File("date/$kind.json").readText())
        if (kind == "odd") app.getSharedPreferences("versiune", 0).edit().putString("found", "{\"version\":\"3.0\",\"size\":5400000,\"url\":\"x\",\"digest\":\"\",\"notes\":\"**Nou în 3.0**\\n- Prima noutate\\n- A doua noutate, ceva mai lungă, ca să treacă pe al doilea rând\"}").apply()
        Update.latest = "http://127.0.0.1:9/"
        if (kind == "odd") org.robolectric.Shadows.shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).setNotificationsEnabled(false)
        if (kind == "full") org.robolectric.Shadows.shadowOf(android.appwidget.AppWidgetManager.getInstance(app)).setRequestPinAppWidgetSupported(true)
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        a = c.get()
        idle()
        System.getProperty("cut")?.let { s.cutout((it.toInt() * 2), System.getProperty("right") != null); idle() }
        when (kind) {
            "new" -> fresh()
            "ghid" -> guide()
            "talon" -> certificate()
            else -> cars()
        }
        println("$out $n")
    }

    private fun fresh() {
        shot("hello")
        tap(said("Începe")); shot("gol")
        tap(mark("give")); shot("dona"); back()
        tap(mark("new")); shot("nou")
        tap(said("Completez eu")); shot("scris"); back()
        tap(mark("gear")); shot("setari"); down(); shot("setari-jos")
        tap(said("Adu o copie")); shot("adu")
    }

    /** The certificate from a photo of the phone: read whole, by half, not at all, and into a car that is already here. */
    private fun certificate() {
        val whole = android.graphics.BitmapFactory.decodeFile("date/talon.jpg")
        fun photo(name: String, b: Bitmap) = File(a.cacheDir, "$name.jpg").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 85, it) } }
        fun give(f: File) = Shadows.shadowOf(a).let { it.receiveResult(it.nextStartedActivityForResult.intent, android.app.Activity.RESULT_OK, android.content.Intent().setData(android.net.Uri.fromFile(f))) }
        fun wait(ok: (View) -> Boolean) { for (q in 0 until 1500) { idle(); if (has(ok)) return; Thread.sleep(20) }; throw AssertionError("nu a apărut") }
        val gray = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(0xff8a8a8a.toInt()) }
        for ((name, b) in listOf("intreg" to whole, "jumatate" to Bitmap.createBitmap(whole, 0, 0, whole.width / 2 - 20, whole.height), "gol" to gray)) {
            s.forms.scan(); idle(); tap(said("Alege o poză din telefon")); give(photo(name, b))
            wait { it is android.widget.EditText || it.tag == "warning" }; shot("talon-$name"); back()
        }
        s.forms.facts(s.garage.cars[0]); idle(); shot("date-inainte"); tap(said("Citește talonul dintr-o poză")); give(photo("jumatate", Bitmap.createBitmap(whole, 0, 0, whole.width / 2 - 20, whole.height)))
        shot("date-citesc"); wait(tag("warning")); shot("date-dupa")
    }

    private fun guide() {
        tap(said("Începe"))
        for (i in 0 until 60) {
            for (q in 0 until 400) { idle(); if (!s.guide.on || !s.guide.busy) break; Thread.sleep(5); Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(60)) }
            if (!s.guide.on) break
            shot("ghid-${s.guide.at}")
            val go = all(s.guide, { v -> v.isClickable && v.contentDescription != null }).last()
            go.performClick()
        }
        shot("dupa")
    }

    private fun plans(t: String) {
        shot(t + "fara")
        tap(mark("go:Planificare")); shot(t + "plan-gol")
        s.garage.cars[0].visits += listOf(
            Visit("a", LocalDate.of(2027, 1, 4), "09:00", "Frâne", "Service Auto Nord", listOf(3, 1)), Visit("b", LocalDate.of(2027, 3, 9), "10:30", "Anvelope"),
            Visit("c", LocalDate.of(2026, 12, 22), "08:00", "Baterie", "Service Auto Nord"), Visit("d", LocalDate.of(2027, 6, 1), "08:00", "Revizie", "Service Auto Nord"),
        )
        s.refresh(); idle(); shot(t + "plan"); down(); shot(t + "plan-jos")
        tap(tag("month:2027-01-01")); shot(t + "luna"); tap(said("Luna următoare")); shot(t + "luna2"); back()
        tap(tag("plan")); shot(t + "programare"); tap({ v -> v.isClickable && v.contentDescription?.toString() == tr("ITP") }); shot(t + "programare-itp"); down(); back()
        s.forms.plan(s.garage.cars[0], day = LocalDate.of(2027, 12, 20)); idle(); shot(t + "programare-tarziu"); back()
        for (v in s.garage.cars[0].visits.toList()) { s.forms.visit(s.garage.cars[0], v); idle(); shot(t + "vizita-" + v.id); back() }
        s.forms.visit(s.garage.cars[0], s.garage.cars[0].visits[2]); idle(); tap(mark("went")); shot(t + "am-fost"); back()
        back(); s.refresh(); idle(); shot(t + "vedere2")
        s.garage.cars[0].visits.removeAll { it.id == "c" }; s.refresh(); idle(); shot(t + "vedere3")
        tap(mark("go:Planificare")); shot(t + "plan3"); back()
    }

    /** Real files, which open when touched. */
    private fun files() {
        val c = s.garage.cars[0]
        s.openCar(0, null); idle(); s.go(Shell.PAPERS, null); idle()
        val photo = Files.newPhoto(a, "jpg").apply { outputStream().use { android.graphics.BitmapFactory.decodeFile("date/talon.jpg").compress(Bitmap.CompressFormat.JPEG, 80, it) } }
        val pdf = Files.newPhoto(a, "pdf").apply { writeText("%PDF") }
        val both = listOf(Paper("Altele", "/poze/${photo.name}"), Paper("Altele", "/poze/${pdf.name}"))
        c.photos += both; s.refresh()
        for ((i, p) in both.withIndex()) { s.forms.photo(c, p, null); idle(); Thread.sleep(300); shot("fisier$i"); back() }
        tap(tag("cat:Altele")); Thread.sleep(300); shot("fisiere"); back(); back(); back()
    }

    private fun cars() {
        tap(mark("give")); shot("dona"); back()
        shot("start"); down(); shot("start-jos")
        val many = s.garage.cars.size
        for (i in 0 until many) {
            val t = "m$i-"
            tap(mark("car"), i); shot(t + "vedere")
            if (i == 0) plans(t)
            tap(mark("go:Service")); shot(t + "service"); down(); shot(t + "service-jos")
            val bell = { v: View -> v.isClickable && Bell.entries.any { b -> v.contentDescription?.toString() == tr(b.row) } }
            if (has(bell)) { tap(bell); shot(t + "clopot"); back() }
            for (q in listOf("rev" to "log", "fix" to "fixlog")) if (has(mark("log ${q.first}"))) {
                tap(mark("log ${q.first}")); shot(t + q.second)
                val works = all(s.panel, mark("works"))[0] as ViewGroup
                ((works.getChildAt(0) as ViewGroup).getChildAt(0)).performClick(); idle(); shot(t + q.second + "-rand")
                tap(mark("year button")); shot(t + q.second + "-ani"); back()
                tap(said("Modifică")); shot(t + q.second + "-modifica"); back()
            }
            tap(mark("add rev")); shot(t + "rev1")
            tap({ v -> (v as? Txt)?.text?.toString() == tr("Altă zi") })
            fill(s.panel, "214860"); shot(t + "rev1b")
            tap(said("Continuă")); shot(t + "rev2")
            tap(said("Continuă")); shot(t + "rev3"); back()
            tap(mark("add fix")); shot(t + "rep")
            tap(said("Mai demult")); shot(t + "rep2"); back(); back()
            tap(mark("go:Expirări")); shot(t + "acte")
            tap(mark("doc row")); shot(t + "act")
            if (has(said("Modifică"))) { tap(said("Modifică")); shot(t + "corect"); back() }
            tap(mark("renew")); shot(t + "innoire"); back()
            tap(tag("doc:3")); shot(t + "permis"); tap(said(if (s.garage.licence.end == null) "Scrie data" else "Modifică")); shot(t + "permis-data"); back()
            if (has(tag("check"))) { tap(tag("check")); shot(t + "verifica"); back() }
            if (has(said("Istoric"))) { tap(said("Istoric")); shot(t + "actlog"); back() }
            back()
            tap(mark("go:Costuri")); shot(t + "costuri")
            if (has(mark("what"))) { tap(mark("what")); shot(t + "pece"); back(); tap(mark("year row")); shot(t + "an"); back() }
            back()
            tap(mark("go:Documente")); shot(t + "date"); down(); shot(t + "date-jos")
            tap(mark("shoot")); shot(t + "foto"); back()
            val cats = CATS.filter { q -> s.garage.papersOf(s.car!!).any { it.cat == q } }
            cats.forEachIndexed { q, x ->
                tap(tag("cat:$x")); shot(t + "cat$q")
                if (has(said("Vezi"))) { tap(said("Vezi")); shot(t + "cat$q-poza"); back() } else back()
            }
            tap({ v -> v.isClickable && v.contentDescription?.toString() in listOf(tr("Scrie datele mașinii"), tr("Modifică datele mașinii")) }); shot(t + "edit"); back(); back()
            tap(said("Șterge mașina")); shot(t + "sterge"); back(); back()
        }
        if (kind == "full") files()
        if (kind == "odd") { s.news.open(); shot("versiune"); back() }
        tap(mark("gear")); shot("setari")
        if (has(mark("probe"))) { tap(mark("probe")); shot("proba") }
        if (has(mark("pin"))) { s.top()!!.scroll.scrollTo(0, 380.dp); shot("setari-widget") }
        down(); shot("setari-jos")
    }
}
