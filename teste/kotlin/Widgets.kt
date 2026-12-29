package ro.pistonel.app

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.ImageView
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
import java.time.LocalDate
import java.time.LocalDateTime

/** The widget, drawn while the app is closed, and what keeps it up to date. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 27, 28, 29, 30, 31, 32, 33, 34, 35], qualifiers = "ro-rRO-w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Widgets {
    private val c get() = RuntimeEnvironment.getApplication()
    private val m get() = AppWidgetManager.getInstance(c)
    private val out = File(System.getProperty("out", "/tmp/shot/widget")).apply { mkdirs() }

    private fun car(name: String, plate: String, itp: Int?, rca: Int?, road: Int?) = Car(name, name, plate, docs = listOf(itp, rca, road).map { Doc(it?.let { d -> Day.today.plusDays(d.toLong()) }) })

    private fun save(vararg cars: Car) = Garage(c).run { this.cars = cars.toMutableList(); met = true; assertTrue(persist()) }

    @Test fun pictures() {
        Day.clock = { LocalDateTime.of(2026, 12, 26, 12, 0) }; Day.today = Day.clock().toLocalDate()
        val a = Kit.apart(c, false) { sampleCar() }
        val sets = mapOf(
            "una" to listOf(a), "departe" to listOf(car("Skoda Octavia Combi Laurin & Klement", "CJ 123 ABC", 365, 207, 331)), "azi" to listOf(car("Dacia Logan", "B 000 EXE", 0, null, 12)),
            "expirat" to listOf(car("Dacia Logan", "", 200, -3, null)), "gol" to emptyList(), "nou" to listOf(car("Dacia Logan", "B 000 EXE", null, null, null)),
            "programare" to listOf(car("Volkswagen Golf Variant", "B 123 XYZ", 143, 12, 236).apply { visits += Visit("1", Day.today.plusDays(73), "10:30", "Anvelope"); visits += Visit("2", Day.today.minusDays(2), "10:30", "Baterie") }),
            "revizie" to listOf(car("Dacia Logan", "B 000 EXE", 143, 40, null).apply { visits += Visit("1", Day.today, "10:30", REV) }), "itp" to listOf(car("Dacia Logan", "B 000 EXE", 143, 200, 236).apply { visits += Visit("1", Day.today.plusDays(120), "10:30", "ITP") }),
            "trei" to listOf(car("Skoda", "CJ 123 ABC", 300, 200, 100), a, car("Dacia Logan", "B 000 EXE", 25, 40, 1)),
        )
        for ((name, cars) in sets) for ((w, h) in listOf(340 to 172, 158 to 172, 300 to 118, 380 to 360, 130 to 104)) for (night in listOf(false, true)) {
            if (h == 360 && name != "trei" || h != 172 && name in listOf("azi", "expirat", "nou")) continue
            val b = Widget.picture(c, Garage(c).apply { this.cars = cars.toMutableList() }, w, h, night)
            assertEquals(w * 2, b.width); assertEquals(0, b.getPixel(0, 0))
            File(out, "$name-${w}x$h-${if (night) "noapte" else "zi"}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 30, it) }
        }
    }

    @Test fun keepsUp() {
        Day.clock = { LocalDateTime.now() }; Day.today = LocalDate.now(); save(car("Golf", "B 01 AAA", 100, 12, null))
        val id = shadowOf(m).createWidget(WidgetProvider::class.java, R.layout.widget); fun view() = shadowOf(m).getViewFor(id)
        fun said() = view().findViewById<View>(android.R.id.background).contentDescription.toString()
        assertTrue(said(), said().startsWith("Golf B 01 AAA RCA 12 zile"))
        assertEquals(View.VISIBLE, view().findViewById<View>(R.id.widget_day).visibility); assertEquals(View.GONE, view().findViewById<View>(R.id.widget_night).visibility)
        for (v in listOf(R.id.widget_day, R.id.widget_night)) assertNotNull(view().findViewById<ImageView>(v).drawable)
        // At midnight, and with the size it is given.
        val alarm = shadowOf(c.getSystemService(AlarmManager::class.java)).scheduledAlarms.first { shadowOf(it.operation).savedIntent.action == WidgetProvider.DAY }
        assertEquals(LocalDate.now().plusDays(1), java.time.Instant.ofEpochMilli(alarm.triggerAtTime).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
        Day.clock = { LocalDateTime.now().plusDays(1) }; WidgetProvider().onReceive(c, Intent(WidgetProvider.DAY)); assertTrue(said(), "RCA 11 zile" in said())
        m.updateAppWidgetOptions(id, Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180) })
        WidgetProvider().onAppWidgetOptionsChanged(c, m, id, m.getAppWidgetOptions(id)); assertFalse(said(), "ITP" in said())
        // An appointment takes the large tile only if it comes before the documents; one that has passed is not shown.
        val golf = car("Golf", "B 01 AAA", 100, 12, null); fun with(days: Long) { golf.visits.clear(); golf.visits += Visit("1", LocalDate.now().plusDays(days), "09:00", "Frâne"); save(golf); Day.clock = { LocalDateTime.now() }
            m.updateAppWidgetOptions(id, Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 340); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 172) }); Widget.refresh(c) }
        with(5); assertTrue(said(), said().startsWith("Golf B 01 AAA Frâne 5 zile RCA ")); with(0); assertTrue(said(), "Frâne Azi, 09:00" in said()); with(12); assertTrue(said(), said().startsWith("Golf B 01 AAA RCA 12 zile Frâne ")); with(50); assertTrue(said(), "RCA 12 zile Frâne" in said()); with(-1); assertFalse(said(), "Frâne" in said())
        // The open app: its own look stays as it was, and leaving it brings the changes to the widget.
        Day.clock = { LocalDateTime.now() }; c.getSharedPreferences("aplicatie", 0).edit().putString("ghid", "gata").putString("tema", "noapte").apply(); Update.latest = "http://127.0.0.1:9/"
        val open = Robolectric.buildActivity(MainActivity::class.java).setup(); val act = open.get(); assertTrue(Look.night)
        act.shell.garage.cars[0].docs[0].end = LocalDate.now().plusDays(3); act.shell.save(); act.pickLanguage("en"); open.pause().stop()
        assertTrue(said(), "3 days" in said()); assertTrue(Look.night); assertSame(act, Kit.context); assertEquals("en", Say.lang)
        act.shell.garage.cars.clear(); act.shell.save(); Widget.refresh(c); assertEquals("Open Pistonel and add a car.", said())
    }
}
