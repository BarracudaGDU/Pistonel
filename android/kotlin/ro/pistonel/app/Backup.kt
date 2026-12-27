package ro.pistonel.app

import android.content.Context
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One zip with everything: the data and the photos. The person puts it wherever they want, Drive included. */
object Backup {
    private const val DATA = "date.json"
    private const val PHOTOS = "poze/"
    private const val MAX_DATA = 20L * 1024 * 1024
    private const val MAX_ALL = 2048L * 1024 * 1024

    @Throws(IOException::class)
    fun write(context: Context, target: OutputStream) {
        val json = Store.load(context).ifEmpty { "{\"version\":1,\"cars\":[]}" }
        val zip = ZipOutputStream(target)
        zip.putNextEntry(ZipEntry(DATA))
        zip.write(json.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        for (file in Files.photos(context).listFiles().orEmpty()) {
            if (!Files.isName(file.name)) continue
            zip.putNextEntry(ZipEntry(PHOTOS + file.name))
            file.inputStream().use { copy(it, zip, MAX_ALL) }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }

    /** Replaces the data only after the whole copy was read and looks right. */
    @Throws(IOException::class, JSONException::class)
    fun restore(context: Context, source: InputStream) {
        val waiting = File(context.cacheDir, "adusa")
        waiting.deleteRecursively()
        waiting.mkdirs()
        var json: String? = null
        var room = MAX_ALL
        try {
            val zip = ZipInputStream(source)
            while (true) {
                val name = (zip.nextEntry ?: break).name
                val photo = name.removePrefix(PHOTOS)
                if (name == DATA) {
                    val out = ByteArrayOutputStream()
                    copy(zip, out, MAX_DATA)
                    json = String(out.toByteArray(), Charsets.UTF_8)
                } else if (name.startsWith(PHOTOS) && Files.isName(photo)) {
                    File(waiting, photo).outputStream().use { room -= copy(zip, it, room) }
                }
            }
            val data = json ?: throw IOException("Nu e o copie Pistonel")
            JSONObject(data).getJSONArray("cars")
            waiting.listFiles()?.forEach { it.copyTo(File(Files.photos(context), it.name), overwrite = true) }
            Store.save(context, data)
        } finally {
            waiting.deleteRecursively()
        }
    }

    private fun copy(from: InputStream, to: OutputStream, max: Long): Long {
        val block = ByteArray(65536)
        var all = 0L
        while (true) {
            val n = from.read(block)
            if (n <= 0) return all
            all += n
            if (all > max) throw IOException("Copia e prea mare")
            to.write(block, 0, n)
        }
    }
}
