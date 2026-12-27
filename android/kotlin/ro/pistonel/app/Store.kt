package ro.pistonel.app

import android.content.Context
import android.util.AtomicFile
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Keeps all app data in one JSON file in the app's private storage. The form of the file is the same since version 1.0. */
object Store {
    private val lock = Any()

    private fun file(context: Context) = File(context.filesDir, "date.json")

    /** Returns the saved JSON, or an empty string when nothing usable is saved. */
    @Throws(IOException::class)
    fun load(context: Context): String = synchronized(lock) {
        val file = file(context)
        val text = try {
            String(AtomicFile(file).readFully(), Charsets.UTF_8)
        } catch (e: FileNotFoundException) {
            return ""
        }
        try {
            JSONObject(text)
            text
        } catch (e: JSONException) {
            // Set the damaged file aside so that the next save cannot destroy it.
            file.renameTo(File(context.filesDir, "date-deteriorat.json"))
            ""
        }
    }

    @Throws(IOException::class, JSONException::class)
    fun save(context: Context, json: String) {
        JSONObject(json)
        synchronized(lock) {
            val atomic = AtomicFile(file(context))
            val out = atomic.startWrite()
            try {
                out.write(json.toByteArray(Charsets.UTF_8))
                atomic.finishWrite(out)
            } catch (e: IOException) {
                atomic.failWrite(out)
                throw e
            }
        }
    }

    /** Once, before version 2 writes for the first time: the file as the last 1.x version left it. It goes when a car is deleted. */
    fun keepOld(context: Context): Unit = synchronized(lock) {
        val prefs = context.getSharedPreferences("aplicatie", Context.MODE_PRIVATE)
        val now = file(context)
        if (prefs.getBoolean("copie1x", false) || !now.exists()) return
        try {
            now.copyTo(old(context), overwrite = true)
            prefs.edit().putBoolean("copie1x", true).apply()
        } catch (e: IOException) {
            old(context).delete()
        }
    }

    private fun old(context: Context) = File(context.filesDir, "date-1x.json")

    fun forgetOld(context: Context) {
        old(context).delete()
    }
}
