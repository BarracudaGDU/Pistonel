package ro.pistonel.app

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID

/** The photos and PDFs of the app, and the way to lend one of them to the camera or to a viewer. */
class Files : ContentProvider() {
    @Throws(FileNotFoundException::class)
    private fun find(uri: Uri): File {
        val path = uri.pathSegments
        val context = context
        if (path.size == 2 && context != null) {
            val (folder, name) = path
            if (folder == "poze" && isName(name)) return File(photos(context), name)
            if (folder == "camera" && isName(name)) return File(shots(context), name)
            if (folder == "versiune" && APK.matches(name)) return File(Update.folder(context), name) // Lent only to the phone's installer.
        }
        throw FileNotFoundException(uri.toString())
    }

    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        // Only the camera writes, and only in its own place.
        val camera = uri.pathSegments.firstOrNull() == "camera"
        return ParcelFileDescriptor.open(find(uri), if (camera) ParcelFileDescriptor.parseMode(mode) else ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = mime(uri.lastPathSegment ?: "")

    override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?): Cursor {
        val names = columns ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(names, 1)
        try {
            val file = find(uri)
            cursor.addRow(names.map {
                when (it) {
                    OpenableColumns.DISPLAY_NAME -> file.name
                    OpenableColumns.SIZE -> file.length()
                    else -> null
                }
            })
        } catch (e: FileNotFoundException) {
            // An unknown address has no rows.
        }
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()

    override fun delete(uri: Uri, where: String?, args: Array<String>?): Int = throw UnsupportedOperationException()

    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?): Int = throw UnsupportedOperationException()

    companion object {
        const val AUTHORITY = "ro.pistonel.app.files"
        private val NAME = Regex("[a-z0-9-]{1,60}\\.(jpg|pdf)")
        private val APK = Regex("Pistonel-[0-9.]{3,20}\\.apk")

        fun photos(context: Context) = File(context.filesDir, "poze").apply { mkdirs() }

        private fun shots(context: Context) = File(context.cacheDir, "camera").apply { mkdirs() }

        fun isName(name: String?) = name != null && NAME.matches(name)

        /** The file with this name, or null when the name is not one the app could have given. */
        fun photo(context: Context, name: String?): File? = if (isName(name)) File(photos(context), name!!) else null

        fun newPhoto(context: Context, kind: String) = File(photos(context), "${UUID.randomUUID()}.$kind")

        /** An empty place for the camera; the photos taken before are no longer needed there. */
        fun newShot(context: Context): File {
            forgetShots(context)
            return File(shots(context), "${UUID.randomUUID()}.jpg")
        }

        fun shot(context: Context, name: String) = File(shots(context), name)

        fun forgetShots(context: Context) {
            shots(context).listFiles()?.forEach { it.delete() }
        }

        fun uri(folder: String, name: String): Uri =
            Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(folder).appendPath(name).build()

        fun mime(name: String) = when {
            name.endsWith(".apk") -> "application/vnd.android.package-archive"
            name.endsWith(".pdf") -> "application/pdf"
            else -> "image/jpeg"
        }

        /** Removes files that nothing uses any more. */
        fun clean(context: Context, used: Set<String>) {
            photos(context).listFiles()?.forEach { if (it.name !in used) it.delete() }
        }
    }
}
