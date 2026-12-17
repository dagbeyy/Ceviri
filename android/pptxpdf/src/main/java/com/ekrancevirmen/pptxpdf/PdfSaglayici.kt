package com.ekrancevirmen.pptxpdf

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

/** Oluşturulan PDF'leri "Aç" ve "Paylaş" için başka uygulamalara (okuma izniyle) verir. */
class PdfSaglayici : ContentProvider() {

    companion object {
        fun klasor(ctx: Context) = File(ctx.filesDir, "pdf").apply { mkdirs() }
        fun uri(ctx: Context, dosya: File): Uri =
            Uri.parse("content://${ctx.packageName}.pdf/" + Uri.encode(dosya.name))
    }

    private fun dosya(uri: Uri): File {
        val ad = uri.lastPathSegment ?: throw FileNotFoundException()
        if (ad.contains('/') || ad.startsWith(".")) throw FileNotFoundException()
        val f = File(klasor(context!!), ad)
        if (!f.isFile) throw FileNotFoundException()
        return f
    }

    override fun onCreate() = true

    override fun getType(uri: Uri) = "application/pdf"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(dosya(uri), ParcelFileDescriptor.MODE_READ_ONLY)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val f = dosya(uri)
        val sutunlar = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val c = MatrixCursor(sutunlar)
        c.addRow(sutunlar.map { when (it) { OpenableColumns.DISPLAY_NAME -> f.name; OpenableColumns.SIZE -> f.length(); else -> null } })
        return c
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
