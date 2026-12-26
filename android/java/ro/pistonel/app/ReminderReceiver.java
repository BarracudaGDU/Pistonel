package ro.pistonel.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.time.LocalDate;

/** Runs the daily check, and sets the alarm again after a restart, an update or a clock change. */
public class ReminderReceiver extends BroadcastReceiver {
    static final String CHECK = "ro.pistonel.app.CHECK";

    @Override
    public void onReceive(Context context, Intent intent) {
        Reminders.schedule(context);
        if (!CHECK.equals(intent.getAction())) return;
        try {
            Reminders.check(context, LocalDate.now());
        } catch (Exception e) {
            Log.e("Pistonel", "Verificarea expirărilor a eșuat", e);
        }
    }
}
