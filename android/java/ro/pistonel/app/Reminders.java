package ro.pistonel.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

/** Checks once a day which deadlines are close and notifies on the days chosen in the page for each of them. */
final class Reminders {
    static final String CHANNEL = "expirari";
    static final int HOUR = 9;
    static final int NO_STAGE = Integer.MAX_VALUE;
    private static final String SENT = "notificari_trimise";

    private Reminders() {}

    /** The last of the chosen days (so many before the end) that was reached, or NO_STAGE when none was. */
    static int stage(long daysLeft, JSONArray days) throws JSONException {
        int reached = NO_STAGE;
        for (int i = 0; i < days.length(); i++) {
            if (daysLeft <= days.getInt(i)) reached = Math.min(reached, days.getInt(i));
        }
        return reached;
    }

    static String days(long n) {
        if (n == 1) return "o zi";
        long rest = n % 100;
        return n + (n >= 20 && (rest == 0 || rest >= 20) ? " de zile" : " zile");
    }

    static String title(String name, boolean service, long daysLeft) {
        if (service) {
            if (daysLeft < 0) return name + ": termen depășit";
            if (daysLeft == 0) return name + ": scadentă azi";
            return name + ": scadentă în " + days(daysLeft);
        }
        if (daysLeft < 0) return name + ": a expirat";
        if (daysLeft == 0) return name + ": expiră azi";
        if (daysLeft == 1) return name + ": expiră mâine";
        return name + ": expiră în " + days(daysLeft);
    }

    static String titleHungarian(String name, boolean service, long daysLeft) {
        if (service) {
            if (daysLeft < 0) return name + ": lejárt a határideje";
            if (daysLeft == 0) return name + ": ma esedékes";
            if (daysLeft == 1) return name + ": holnap esedékes";
            return name + ": " + daysLeft + " nap múlva esedékes";
        }
        if (daysLeft < 0) return name + ": lejárt";
        if (daysLeft == 0) return name + ": ma lejár";
        if (daysLeft == 1) return name + ": holnap lejár";
        return name + ": " + daysLeft + " nap múlva lejár";
    }

    static String titleEnglish(String name, boolean service, long daysLeft) {
        String when = daysLeft == 0 ? "today" : daysLeft == 1 ? "tomorrow" : "in " + daysLeft + " days";
        if (service) return name + (daysLeft < 0 ? ": overdue" : ": due " + when);
        return name + (daysLeft < 0 ? ": expired" : ": expires " + when);
    }

    static String title(String language, String name, boolean service, long daysLeft) {
        if ("hu".equals(language)) return titleHungarian(name, service, daysLeft);
        if ("en".equals(language)) return titleEnglish(name, service, daysLeft);
        return title(name, service, daysLeft);
    }

    static ZonedDateTime nextRun(ZonedDateTime now) {
        ZonedDateTime today = now.truncatedTo(ChronoUnit.DAYS).withHour(HOUR);
        return today.isAfter(now) ? today : today.plusDays(1);
    }

    static void schedule(Context context) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        Intent intent = new Intent(context, ReminderReceiver.class).setAction(ReminderReceiver.CHECK);
        PendingIntent pending = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long at = nextRun(ZonedDateTime.now()).toInstant().toEpochMilli();
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
    }

    static void check(Context context, LocalDate today) throws IOException, JSONException {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        createChannel(context);
        if (!manager.areNotificationsEnabled()) return;

        String language = Lang.now(context);
        String json = Store.load(context);
        JSONArray items = json.isEmpty() ? null : new JSONObject(json).optJSONArray("reminders");
        SharedPreferences sent = context.getSharedPreferences(SENT, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sent.edit();
        Set<String> live = new HashSet<String>();

        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            LocalDate date;
            try {
                date = LocalDate.parse(item.getString("date"));
            } catch (DateTimeParseException e) {
                continue;
            }
            String id = item.getString("id");
            // The date is part of the key, so a renewed document starts over.
            String key = id + "|" + date;
            live.add(key);
            long left = ChronoUnit.DAYS.between(today, date);
            JSONArray days = item.optJSONArray("days");
            int stage = stage(left, days == null ? new JSONArray("[30,7,1,0]") : days);
            if (stage == NO_STAGE || stage >= sent.getInt(key, NO_STAGE)) continue;
            // Days that had already passed when the date or the choice was saved are not made up for.
            String from = item.optString("from");
            if (!from.isEmpty() && date.minusDays(stage).isBefore(LocalDate.parse(from))) continue;
            notify(context, manager, id,
                    title(language, item.getString("name"), item.optBoolean("service"), left),
                    item.optString("text"));
            editor.putInt(key, stage);
        }
        for (String key : sent.getAll().keySet()) {
            if (!live.contains(key)) editor.remove(key);
        }
        editor.apply();
    }

    /** Takes down the notifications of the deadlines that are no longer in the data, and what was remembered about them. */
    static void forget(Context context) throws IOException, JSONException {
        String json = Store.load(context);
        JSONArray items = json.isEmpty() ? null : new JSONObject(json).optJSONArray("reminders");
        Set<String> live = new HashSet<String>();
        for (int i = 0; items != null && i < items.length(); i++) live.add(items.getJSONObject(i).getString("id"));
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        for (StatusBarNotification shown : manager.getActiveNotifications()) {
            if (shown.getTag() != null && !live.contains(shown.getTag())) manager.cancel(shown.getTag(), shown.getId());
        }
        SharedPreferences sent = context.getSharedPreferences(SENT, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sent.edit();
        for (String key : sent.getAll().keySet()) {
            if (!live.contains(key.substring(0, key.lastIndexOf('|')))) editor.remove(key);
        }
        editor.apply();
    }

    static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, Lang.pick(context, "Expirări și revizii", "Lejáratok és átvizsgálások", "Expiry dates and services"), NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(Lang.pick(context, "RCA, ITP, rovinietă și revizia", "RCA, ITP, rovinieta és az átvizsgálás", "RCA, ITP, vignette and servicing"));
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private static void notify(Context context, NotificationManager manager,
            String id, String title, String text) {
        PendingIntent open = PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.accent))
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        manager.notify(id, 1, notification);
    }
}
