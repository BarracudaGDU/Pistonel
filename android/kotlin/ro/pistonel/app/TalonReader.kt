package ro.pistonel.app

import android.app.Activity
import android.net.Uri
import android.util.Log
import java.io.IOException
import java.util.concurrent.Executors

/** Reads the registration certificate on the phone, one photo at a time; nothing is sent anywhere. */
class TalonReader(private val activity: Activity) {
    private val line = Executors.newSingleThreadExecutor()

    /** The fields of the certificate, and why some could not be read. The answer comes on the main thread. */
    fun fields(photo: Uri, done: (Reading) -> Unit) = line.execute {
        val answer = try {
            read(photo)
        } catch (e: Throwable) { // Not only Exception: a phone without room for the photo, or one on which the networks don't start.
            Log.w("Pistonel", "Talonul nu a fost citit", e)
            Reading.none(if (e is OutOfMemoryError) Trouble.MEMORY else if (e is IOException || e is SecurityException) Trouble.BROKEN else Trouble.FAILED)
        }
        activity.runOnUiThread { if (!activity.isDestroyed) done(answer) }
    }

    fun close() {
        line.shutdownNow()
    }

    private fun read(photo: Uri): Reading {
        // Larger than the one that is kept: a certificate that fills only half of the photo still has clear letters.
        val picture = Intake.picture(activity, photo, 3000)
        fun part(name: String) = activity.assets.open("ocr/$name").use { it.readBytes() }
        return Eye(part("gaseste.bin"), part("citeste.bin"), String(part("semne.txt"))).use { eye ->
            val words = eye.words(picture)
            val values = Talon.parse(words) { eye.again(picture, it) }
            Reading(values, Trouble.of(picture, words, values))
        }
    }
}
