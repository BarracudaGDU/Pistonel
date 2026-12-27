package ro.pistonel.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException

/** Brings a photo or a PDF into the app. Photos are kept at a size that is still easy to read, a PDF as it is. */
object Intake {
    private const val SIDE = 2000

    fun name(context: Context, uri: Uri): String = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: RuntimeException) {
        null
    } ?: uri.lastPathSegment ?: ""

    /** Null for what is neither a photo nor a PDF. */
    fun read(context: Context, uri: Uri, cat: String, work: Work? = null): Paper? {
        val name = name(context, uri)
        val pdf = context.contentResolver.getType(uri) == "application/pdf" || name.endsWith(".pdf", true)
        val file = Files.newPhoto(context, if (pdf) "pdf" else "jpg")
        return try {
            if (pdf) copy(context, uri, file) else photo(context, uri, file)
            Paper(cat, Paper.DIR + file.name, pdf, name, if (pdf) file.length() else null, work)
        } catch (e: Exception) {
            android.util.Log.w("Pistonel", "Nu s-a deschis", e)
            file.delete()
            null
        }
    }

    private fun copy(context: Context, uri: Uri, file: File) {
        val from = context.contentResolver.openInputStream(uri) ?: throw IOException("Nu se deschide")
        from.use { a -> file.outputStream().use { a.copyTo(it) } }
    }

    fun photo(context: Context, uri: Uri, file: File) {
        val picture = decode(context, uri, SIDE)
        val flat = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply {
            drawColor(Color.WHITE)
            drawBitmap(picture, 0f, 0f, null)
        }
        file.outputStream().use { if (!flat.compress(Bitmap.CompressFormat.JPEG, 82, it)) throw IOException("Nu se scrie") }
    }

    /** The pixels of a photo, for the reader. */
    fun picture(context: Context, uri: Uri, side: Int): Picture {
        val b = decode(context, uri, side)
        val dots = IntArray(b.width * b.height)
        b.getPixels(dots, 0, b.width, 0, 0, b.width, b.height)
        return Picture(b.width, b.height, dots).also { b.recycle() }
    }

    private fun decode(context: Context, uri: Uri, side: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val k = side / maxOf(info.size.width, info.size.height).toFloat()
                if (k < 1) decoder.setTargetSize(maxOf(1, Math.round(info.size.width * k)), maxOf(1, Math.round(info.size.height * k)))
            }
        } catch (e: ImageDecoder.DecodeException) {
            android.util.Log.w("Pistonel", "Încerc poza ca pe un telefon mai vechi", e)
        }
        fun <T> open(act: (java.io.InputStream) -> T): T = (context.contentResolver.openInputStream(uri) ?: throw IOException("Nu se deschide")).use(act)
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open { BitmapFactory.decodeStream(it, null, size) }
        var step = 1
        while (maxOf(size.outWidth, size.outHeight) / (step * 2) >= side) step *= 2
        val picture = open { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = step }) } ?: throw IOException("Nu e o poză")
        val turn = when (open { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }) {
            3 -> 180f
            6 -> 90f
            8 -> 270f
            else -> 0f
        }
        val k = minOf(1f, side / maxOf(picture.width, picture.height).toFloat())
        return Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, Matrix().apply {
            setScale(k, k)
            postRotate(turn)
        }, true)
    }
}
