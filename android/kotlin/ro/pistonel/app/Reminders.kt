package ro.pistonel.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** Checks once a day which deadlines are close and notifies on the days chosen in the app for each of them. */
object Reminders {
    const val CHANNEL = "expirari"
    const val HOUR = 9
    private const val ID = 1
    const val NO_STAGE = Int.MAX_VALUE
    const val PROBE_WAIT = 10_000L // Enough to lock the phone.
    private const val PROBE = "proba"
    private const val SENT = "notificari_trimise"

    /** The last of the chosen days (so many before the end) that was reached, or NO_STAGE when none was. */
    fun stage(daysLeft: Long, days: JSONArray): Int {
        var reached = NO_STAGE
        for (i in 0 until days.length()) if (daysLeft <= days.getInt(i)) reached = minOf(reached, days.getInt(i))
        return reached
    }

    fun days(n: Long): String {
        if (n == 1L) return "o zi"
        val rest = n % 100
        return "$n" + if (n >= 20 && (rest == 0L || rest >= 20)) " de zile" else " zile"
    }

    private fun romanian(name: String, service: Boolean, left: Long) = name + when {
        service && left < 0 -> ": termen depășit"
        service && left == 0L -> ": scadentă azi"
        service -> ": scadentă în ${days(left)}"
        left < 0 -> ": a expirat"
        left == 0L -> ": expiră azi"
        left == 1L -> ": expiră mâine"
        else -> ": expiră în ${days(left)}"
    }

    private fun hungarian(name: String, service: Boolean, left: Long) = name + when {
        service && left < 0 -> ": lejárt a határideje"
        service && left == 0L -> ": ma esedékes"
        service && left == 1L -> ": holnap esedékes"
        service -> ": $left nap múlva esedékes"
        left < 0 -> ": lejárt"
        left == 0L -> ": ma lejár"
        left == 1L -> ": holnap lejár"
        else -> ": $left nap múlva lejár"
    }

    private fun english(name: String, service: Boolean, left: Long): String {
        val whenIs = if (left == 0L) "today" else if (left == 1L) "tomorrow" else "in $left days"
        return name + if (service) (if (left < 0) ": overdue" else ": due $whenIs") else if (left < 0) ": expired" else ": expires $whenIs"
    }

    fun title(language: String, name: String, service: Boolean, daysLeft: Long): String = when (language) {
        "hu" -> hungarian(name, service, daysLeft)
        "en" -> english(name, service, daysLeft)
        else -> romanian(name, service, daysLeft)
    }

    /** An appointment that comes. */
    fun visitTitle(language: String, name: String, left: Long): String = when (language) {
        "hu" -> name + ": időpont " + if (left == 0L) "ma" else if (left == 1L) "holnap" else "$left nap múlva"
        "en" -> name + ": booked " + if (left == 0L) "today" else if (left == 1L) "tomorrow" else "in $left days"
        else -> name + ": programare " + if (left == 0L) "azi" else if (left == 1L) "mâine" else "în ${days(left)}"
    }

    fun nextRun(now: ZonedDateTime, hour: Int = HOUR): ZonedDateTime {
        val today = now.truncatedTo(ChronoUnit.DAYS).withHour(hour)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** The two alarms of the day: the deadlines in the morning, a newer version of the app in the evening. */
    fun schedule(context: Context) {
        val now = ZonedDateTime.now()
        alarm(context, ReminderReceiver.CHECK, nextRun(now).toInstant().toEpochMilli())
        alarm(context, ReminderReceiver.SEARCH, nextRun(now, UpdateJob.HOUR).toInstant().toEpochMilli())
    }

    private fun alarm(context: Context, action: String, at: Long) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(action)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    /** A notification asked for in the settings. It comes the same way as the real ones, so it shows whether they get through. */
    fun probe(context: Context) = alarm(context, ReminderReceiver.PROBE, System.currentTimeMillis() + PROBE_WAIT)

    fun showProbe(context: Context) {
        createChannel(context)
        notify(
            context, context.getSystemService(NotificationManager::class.java), PROBE,
            Lang.pick(context, "Notificare de probă", "Próbaértesítés", "Test notification"),
            Lang.pick(context, "Așa te anunț când expiră un act sau vine revizia.", "Így szólok, ha lejár egy irat vagy esedékes az átvizsgálás.", "This is how I tell you when a document expires or a service is due."),
        )
    }

    /** Neither the app nor this channel is turned off in the phone. */
    fun allowed(context: Context, channel: String = CHANNEL): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun items(context: Context): List<JSONObject> {
        val json = Store.load(context)
        val list = (if (json.isEmpty()) null else JSONObject(json).optJSONArray("reminders")) ?: return emptyList()
        return (0 until list.length()).map { list.getJSONObject(it) }
    }

    private fun sent(context: Context) = context.getSharedPreferences(SENT, Context.MODE_PRIVATE)

    @Throws(IOException::class, JSONException::class)
    fun check(context: Context, today: LocalDate) {
        val manager = context.getSystemService(NotificationManager::class.java)
        createChannel(context)
        if (!allowed(context)) return
        val language = Lang.now(context)
        val sent = sent(context)
        val editor = sent.edit()
        val live = HashSet<String>()
        for (item in items(context)) {
            val date = try {
                LocalDate.parse(item.getString("date"))
            } catch (e: DateTimeParseException) {
                continue
            }
            val id = item.getString("id")
            val key = "$id|$date" // The date is part of the key, so a renewed document starts over.
            live.add(key)
            val left = ChronoUnit.DAYS.between(today, date)
            val visit = item.optBoolean("visit")
            if (visit && left < 0) continue // An appointment that has passed is not announced any more.
            val stage = stage(left, item.optJSONArray("days") ?: JSONArray("[30,7,1,0]"))
            if (stage == NO_STAGE || stage >= sent.getInt(key, NO_STAGE)) continue
            // Days that had already passed when the date or the choice was saved are not made up for.
            val from = item.optString("from")
            if (from.isNotEmpty() && date.minusDays(stage.toLong()).isBefore(LocalDate.parse(from))) continue
            val name = item.getString("name")
            notify(context, manager, id, if (visit) visitTitle(language, name, left) else title(language, name, item.optBoolean("service"), left), item.optString("text"))
            editor.putInt(key, stage)
        }
        for (key in sent.all.keys) if (key !in live) editor.remove(key)
        editor.apply()
    }

    /** Takes down the notifications of the deadlines that are no longer in the data, and what was remembered about them. */
    @Throws(IOException::class, JSONException::class)
    fun forget(context: Context) {
        val live = items(context).map { it.getString("id") }.toSet()
        val manager = context.getSystemService(NotificationManager::class.java)
        for (shown in manager.activeNotifications) if (shown.id == ID && shown.tag != null && shown.tag !in live) manager.cancel(shown.tag, shown.id)
        val sent = sent(context)
        val editor = sent.edit()
        for (key in sent.all.keys) if (key.substringBeforeLast('|') !in live) editor.remove(key)
        editor.apply()
    }

    fun cancel(context: Context, id: String) = context.getSystemService(NotificationManager::class.java).cancel(id, ID)

    fun createChannel(context: Context) {
        val name = Lang.pick(context, "Expirări, revizii și programări", "Lejáratok, átvizsgálások és időpontok", "Expiry dates, services and appointments")
        val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_HIGH)
        channel.description = Lang.pick(context, "RCA, ITP, rovinietă, revizia și programările la service", "RCA, ITP, rovinieta, az átvizsgálás és a szervizidőpontok", "RCA, ITP, vignette, servicing and garage appointments")
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notify(context: Context, manager: NotificationManager, id: String, title: String, text: String) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(id, ID, build(context, CHANNEL, title, text, text, open))
    }

    /** [more] is what shows when the notification is opened out. */
    fun build(context: Context, channel: String, title: String, text: String, more: String, open: PendingIntent): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.accent))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(more))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC) // The whole text on the lock screen too, not only "hidden content".
            .setShowWhen(true)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
}
