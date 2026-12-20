package br.com.galaxycleaner

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import br.com.galaxycleaner.core.StorageInventory
import java.io.File
import java.io.FileNotFoundException

/** Read-only temporary URI grants; every access is restricted to the cleaner's allowlist. */
class PreviewProvider : ContentProvider() {
    override fun onCreate() = true
    private fun checked(uri: Uri): File {
        val path = uri.getQueryParameter("file") ?: throw FileNotFoundException()
        val file = File(path)
        if (!Environment.isExternalStorageManager() || StorageInventory(Environment.getExternalStorageDirectory()).describe(file)?.previewable != true) {
            throw FileNotFoundException("Arquivo indisponível")
        }
        return file
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Somente leitura")
        return ParcelFileDescriptor.open(checked(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }
    // MIME queries can be made without a read grant. Never inspect the disk here.
    override fun getType(uri: Uri): String = mime(File(uri.getQueryParameter("file") ?: ""))
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val file = checked(uri)
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val values: Array<Any?> = columns.map { column ->
            when (column) { OpenableColumns.DISPLAY_NAME -> file.name; OpenableColumns.SIZE -> file.length(); else -> null }
        }.toTypedArray()
        return MatrixCursor(columns).apply { addRow(values) }
    }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    companion object {
        fun mime(file: File): String = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: when (file.extension.lowercase()) {
            "opus" -> "audio/ogg"
            "webp" -> "image/webp"
            else -> "application/octet-stream"
        }
    }
}
