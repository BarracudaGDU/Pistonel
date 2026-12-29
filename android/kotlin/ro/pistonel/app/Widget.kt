package ro.pistonel.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId

/**
 * The widget on the phone's screen: the card of the car whose document runs out or whose appointment comes first, close to the one on the first page; when it is made taller, the next cars too.
 * It is drawn with the app's own views and sent as a picture, because another app's window (the launcher) can't show those views.
 */
object Widget {
    private const val GAP = 8f
    private const val CARD = 150f // The least height of a card; a widget twice as tall holds two.
    private const val WIDE = 230f // Narrower than this only the large tile fits.
    private const val HEAD = 148f // Lower than this there is no place for the car's name.

    private fun manager(context: Context) = AppWidgetManager.getInstance(context)

    private fun name(context: Context) = ComponentName(context, WidgetProvider::class.java)

    /** Redraws all of them. Costs nothing when the person has none. */
    fun refresh(context: Context, only: IntArray? = null) {
        val manager = manager(context) ?: return
        val ids = only ?: manager.getAppWidgetIds(name(context))
        if (ids.isEmpty()) return
        try {
            val garage = Garage(context).peek()
            for (id in ids) manager.updateAppWidget(id, views(context, garage, manager.getAppWidgetOptions(id)))
        } catch (e: Exception) {
            Log.e("Pistonel", "Widgetul nu s-a putut desena", e)
        }
        tomorrow(context)
    }

    /** The days left change at midnight. The phone is not woken for it: the picture is ready when the screen is next looked at. */
    private fun tomorrow(context: Context) {
        val at = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 5_000
        val intent = Intent(context, WidgetProvider::class.java).setAction(WidgetProvider.DAY)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, at, 600_000, pending)
    }

    private fun views(context: Context, garage: Garage, options: Bundle): RemoteViews {
        // The size when the phone is held upright; some launchers say nothing before the first layout.
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 340
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 172
        val theme = context.getSharedPreferences("aplicatie", Context.MODE_PRIVATE).getString("tema", null) ?: "tel"
        val day = if (theme == "noapte") null else picture(context, garage, w, h, false)
        val night = if (theme == "zi") null else picture(context, garage, w, h, true)
        val said = Kit.apart(context, false) { board(garage, w, h).words().split(Regex("\\s+")).joinToString(" ").trim() }
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return RemoteViews(context.packageName, R.layout.widget).apply {
            setImageViewBitmap(R.id.widget_day, day ?: night)
            setImageViewBitmap(R.id.widget_night, night ?: day)
            setContentDescription(android.R.id.background, said)
            setOnClickPendingIntent(android.R.id.background, open)
        }
    }

    /** A widget of [w] by [h] dp. */
    fun picture(context: Context, garage: Garage, w: Int, h: Int, night: Boolean): Bitmap = Kit.apart(context, night) {
        val board = board(garage, w, h)
        val across = View.MeasureSpec.makeMeasureSpec(w.dp, View.MeasureSpec.EXACTLY)
        val down = View.MeasureSpec.makeMeasureSpec(h.dp, View.MeasureSpec.EXACTLY)
        board.measure(across, down)
        board.layout(0, 0, w.dp, h.dp)
        Bitmap.createBitmap(w.dp, h.dp, Bitmap.Config.ARGB_8888).also { board.draw(Canvas(it)) }
    }

    /** The corners are those the phone gives to every widget. */
    private fun corner(context: Context): Float =
        if (Build.VERSION.SDK_INT >= 31) context.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / Kit.density else 24f

    private fun board(garage: Garage, w: Int, h: Int) = col {
        val r = corner(context)
        val cars = order(garage).take(((h + GAP) / (CARD + GAP)).toInt().coerceAtLeast(1))
        if (cars.isEmpty()) add(none(r, h >= 130 || w >= WIDE), FILL, 0, share = 1f)
        val each = (h - GAP * (cars.size - 1)) / maxOf(1, cars.size)
        cars.forEachIndexed { i, c -> add(card(c, r, w >= WIDE, each >= HEAD, if (w < 150) 28 else 34), FILL, 0, top = if (i > 0) GAP else 0, share = 1f) }
    }

    /** The cars by what comes first; those without any date come last. */
    private fun order(garage: Garage) = garage.cars.sortedBy { c -> (c.docs.mapNotNull { it.left } + listOfNotNull(c.nextVisit?.left)).minOrNull() ?: Int.MAX_VALUE }

    fun first(garage: Garage): Car? = order(garage).firstOrNull()

    fun card(c: Car, radius: Number, wide: Boolean, head: Boolean = true, small: Int = 34) = pile {
        rounded(radius)
        add(col {
            background = Look.carFlat(radius)
            pad(8)
            if (head) add(row {
                pad(if (wide) 12 else 10, 3, 10, 8)
                add(Txt(c.name, Look.t(if (wide) 16 else 14, 600, Look.onGreen, -.02f), 1.3f, 1), 0, share = 1f)
                if (wide) add(Txt(c.plate, Look.t(12, tone = Look.onGreen, gap = .03f), lines = 1), left = 12)
            })
            add(row {
                // What comes first takes the large tile: an appointment or a document.
                val visit = c.nextVisit
                val ahead = visit != null && visit.left < (c.docs[c.nearest].left ?: Int.MAX_VALUE)
                val big = if (wide && head) 38 else small
                add(if (ahead) visitTile(visit!!, big, head) else dueTile(c, c.nearest, 0, big, false), 0, FILL, right = if (wide) 8 else 0, share = 1f)
                if (wide) add(if (ahead) laterTile(c, -1) else laterTile(c, c.nearest, visit), 0, FILL, share = 1.06f)
            }, FILL, 0, share = 1f)
        }, FILL, FILL)
    }

    private fun none(radius: Number, logo: Boolean) = pile {
        rounded(radius)
        add(col {
            background = Look.carFlat(radius)
            gravity = MIDDLE
            pad(14, 10)
            if (logo) add(Logo(11), 40, 40, bottom = 8)
            add(Txt(tr("Deschide Pistonel și adaugă o mașină."), Look.t(13, tone = Look.onGreen)).centred())
        }, FILL, FILL)
    }

    /** Whether this phone lets an app offer its widget by itself. */
    fun canPin(context: Context): Boolean = manager(context)?.isRequestPinAppWidgetSupported == true

    fun pin(context: Context) {
        manager(context).requestPinAppWidget(name(context), null, null)
    }
}

class WidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DAY) Widget.refresh(context) else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widget.refresh(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = Widget.refresh(context, intArrayOf(id))

    companion object {
        const val DAY = "ro.pistonel.app.WIDGET_DAY"
    }
}
