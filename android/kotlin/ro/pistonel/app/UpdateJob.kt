package ro.pistonel.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/** The daily search for a newer version, while the app is closed. The phone runs it once there is internet, and again later if GitHub did not answer. */
class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            val good = try {
                Update.search(this)
                UpdateNotice.tell(this)
                true
            } catch (e: Exception) {
                Log.w("Pistonel", "GitHub nu a răspuns", e)
                false
            }
            jobFinished(params, !good)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        const val HOUR = 22
        private const val ID = 1

        fun schedule(context: Context) {
            val job = JobInfo.Builder(ID, ComponentName(context, UpdateJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }
    }
}

/** The notification about a newer version: one for each version, and none for one already seen in the app. */
object UpdateNotice {
    const val CHANNEL = "versiuni"
    const val OPEN = "ro.pistonel.app.NEWS"
    const val TAG = "versiune"
    const val ID = 2
    private const val SEEN = "seen"

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    fun createChannel(context: Context) {
        val name = Lang.pick(context, "Versiuni noi", "Új verziók", "New versions")
        val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = Lang.pick(context, "Când apare o versiune nouă de Pistonel", "Ha megjelenik a Pistonel új verziója", "When a new version of Pistonel is out")
        manager(context).createNotificationChannel(channel)
    }

    fun tell(context: Context) {
        val fresh = Update.newer(context) ?: return clear(context)
        createChannel(context)
        if (Update.prefs(context).getString(SEEN, null) == fresh.version || !Reminders.allowed(context, CHANNEL)) return
        val intent = Intent(context, MainActivity::class.java).setAction(OPEN)
        val open = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = Lang.pick(context, "Atinge ca să vezi ce e nou și să actualizezi.", "Koppints rá az újdonságokért és a frissítésért.", "Tap to see what is new and to update.")
        val list = News.novelties(fresh.notes, Lang.now(context)).joinToString("") { "• $it\n" }
        val title = Lang.pick(context, "Pistonel ${fresh.version} e gata", "Itt a Pistonel ${fresh.version}", "Pistonel ${fresh.version} is out")
        manager(context).notify(TAG, ID, Reminders.build(context, CHANNEL, title, text, list + text, open))
        remember(context, fresh.version)
    }

    /** The version is on the first page, so the notification has nothing more to say. */
    fun seen(context: Context, version: String) {
        remember(context, version)
        clear(context)
    }

    fun clear(context: Context) = manager(context).cancel(TAG, ID)

    private fun remember(context: Context, version: String) = Update.prefs(context).edit().putString(SEEN, version).apply()
}
