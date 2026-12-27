package ro.pistonel.app

import android.app.Activity
import android.net.Uri
import android.util.Log
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.Executors

/** Reads the registration certificate and the driving licence on the phone, one photo at a time; nothing is sent anywhere. */
class TalonReader(private val activity: Activity) {
    private val line = Executors.newSingleThreadExecutor()

    /** The fields of the certificate, and why some could not be read. The answer comes on the main thread. */
    fun fields(photo: Uri, done: (Reading) -> Unit) = aside(done) {
        try {
            read(photo)
        } catch (e: Throwable) { // Not only Exception: a phone without room for the photo, or one on which the networks don't start.
            Log.w("Pistonel", "Talonul nu a fost citit", e)
            Reading.none(if (e is OutOfMemoryError) Trouble.MEMORY else if (e is IOException || e is SecurityException) Trouble.BROKEN else Trouble.FAILED)
        }
    }

    /** The day the licence runs out, from any of its photos; null when none of them shows it clearly. */
    fun until(photos: List<Uri>, done: (LocalDate?) -> Unit) = aside(done) {
        try {
            eye().use { eye ->
                photos.mapNotNull { photo ->
                    val picture = Intake.picture(activity, photo, 3000)
                    Licence.until(eye.words(picture), LocalDate.now()) { eye.again(picture, it) }
                }.maxOrNull()
            }
        } catch (e: Throwable) {
            Log.w("Pistonel", "Permisul nu a fost citit", e)
            null
        }
    }

    private fun <T> aside(done: (T) -> Unit, act: () -> T) = line.execute {
        val answer = act()
        activity.runOnUiThread { if (!activity.isDestroyed) done(answer) }
    }

    fun close() {
        line.shutdownNow()
    }

    private fun eye(): Eye {
        fun part(name: String) = activity.assets.open("ocr/$name").use { it.readBytes() }
        return Eye(part("gaseste.bin"), part("citeste.bin"), String(part("semne.txt")))
    }

    private fun read(photo: Uri): Reading {
        // Larger than the one that is kept: a certificate that fills only half of the photo still has clear letters.
        val picture = Intake.picture(activity, photo, 3000)
        return eye().use { eye ->
            val words = eye.words(picture)
            val values = Talon.parse(words) { eye.again(picture, it) }
            Reading(values, Trouble.of(picture, words, values))
        }
    }
}
