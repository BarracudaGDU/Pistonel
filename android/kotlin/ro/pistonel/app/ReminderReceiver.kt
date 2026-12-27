package ro.pistonel.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.LocalDate

/** Runs the daily check, and sets the alarm again after a restart, an update or a clock change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.schedule(context)
        if (intent.action != CHECK) return
        try {
            Reminders.check(context, LocalDate.now())
        } catch (e: Exception) {
            Log.e("Pistonel", "Verificarea expirărilor a eșuat", e)
        }
    }

    companion object {
        const val CHECK = "ro.pistonel.app.CHECK"
    }
}
