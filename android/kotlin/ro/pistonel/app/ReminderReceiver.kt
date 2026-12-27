package ro.pistonel.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.LocalDate
import java.time.LocalTime

/** Runs the daily checks, and sets the alarms again after a restart, an update or a clock change. A phone that was off at that hour is told once it starts. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) UpdateNotice.clear(context)
        if (intent.action == PROBE) return Reminders.showProbe(context)
        Reminders.schedule(context)
        val hour = LocalTime.now().hour
        if (intent.action == SEARCH || intent.action != CHECK && hour >= UpdateJob.HOUR) UpdateJob.schedule(context)
        if (intent.action == SEARCH) return
        Widget.refresh(context)
        if (intent.action != CHECK && hour < Reminders.HOUR) return
        try {
            Reminders.check(context, LocalDate.now())
        } catch (e: Exception) {
            Log.e("Pistonel", "Verificarea expirărilor a eșuat", e)
        }
    }

    companion object {
        const val CHECK = "ro.pistonel.app.CHECK"
        const val SEARCH = "ro.pistonel.app.SEARCH"
        const val PROBE = "ro.pistonel.app.PROBE"
    }
}
