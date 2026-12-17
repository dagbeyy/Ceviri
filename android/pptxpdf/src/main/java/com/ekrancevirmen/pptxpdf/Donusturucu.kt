package com.ekrancevirmen.pptxpdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

/** PPTX dosyasını PDF'e çevirir: her slayt bir PDF sayfası. */
class Donusturucu(private val ctx: Context) {

    class Rapor(val sayfa: Int, val atlananGizli: Int, val sorunluSlaytlar: List<Int>, val uyarilar: Map<String, Int>,
                val kucultuldu: Boolean = false)

    class Iptal : Exception()

    companion object {
        @Volatile private var motor: SekilMotoru? = null

        fun motor(ctx: Context): SekilMotoru = motor ?: synchronized(this) {
            motor ?: SekilMotoru(ctx.assets.open("sekiller.xml").use { it.readBytes() }).also { motor = it }
        }
    }

    fun donustur(
        girdi: File,
        cikti: File,
        gizlileriDahilEt: Boolean,
        iptalMi: () -> Boolean = { false },
        ilerleme: (Int, Int) -> Unit,
    ): Rapor {
        val resimler = ResimOnbellegi()
        val tuval = AndroidTuval(ctx.assets, resimler)
        val cizici = SlaytCizici(tuval, motor(ctx))
        val pdf = PdfDocument()
        var kapali = false
        try {
            PptxOkuyucu(girdi).use { o ->
                val g = o.genislik; val h = o.yukseklik
                // PDF sayfası tam sayı punto; slayt boyutu küsuratlıysa çizimi hafifçe ölçekle
                val sg = g.roundToInt().coerceAtLeast(1); val sh = h.roundToInt().coerceAtLeast(1)
                var sayfa = 0; var gizli = 0
                val sorunlu = ArrayList<Int>()
                for (i in 0 until o.slaytSayisi) {
                    if (iptalMi()) throw Iptal()
                    ilerleme(i + 1, o.slaytSayisi)
                    if (o.gizliMi(i) && !gizlileriDahilEt) { gizli++; continue }
                    sayfa++
                    val p = pdf.startPage(PdfDocument.PageInfo.Builder(sg, sh, sayfa).create())
                    tuval.canvas = p.canvas
                    p.canvas.save()
                    p.canvas.scale((sg / g).toFloat(), (sh / h).toFloat())
                    try {
                        cizici.ciz(o.slayt(i), g, h)
                        if (cizici.hatalar > 0) sorunlu.add(i + 1)
                    } catch (e: Exception) {
                        sorunlu.add(i + 1)
                    } catch (e: OutOfMemoryError) {
                        resimler.temizle()
                        sorunlu.add(i + 1)
                    }
                    p.canvas.restore()
                    pdf.finishPage(p)
                }
                if (sayfa == 0) throw IllegalStateException(
                    if (gizli > 0) "Bütün slaytlar gizli. \"Gizli slaytları da ekle\"yi işaretleyip tekrar dene."
                    else "Sunumda hiç slayt yok.")
                ilerleme(o.slaytSayisi + 1, o.slaytSayisi) // "PDF kaydediliyor"
                cikti.outputStream().use { pdf.writeTo(it) }
                pdf.close(); kapali = true
                resimler.temizle()
                val kucuk = kucult(cikti, sayfa)
                return Rapor(sayfa, gizli, sorunlu, o.uyarilar, kucuk)
            }
        } finally {
            if (!kapali) pdf.close()
            resimler.temizle()
        }
    }

    /**
     * Fotoğrafları JPEG'e çevirerek PDF'i küçültür. Sonuç PdfRenderer ile açılıp her sayfası çizilerek
     * doğrulanır; bir sorun olursa orijinal PDF olduğu gibi kalır.
     */
    private fun kucult(pdf: File, sayfa: Int): Boolean {
        if (pdf.length() > 120L * 1024 * 1024) return false
        val gecici = File(pdf.parentFile, pdf.name + ".kucuk")
        try {
            val kucuk = PdfKucultucu(::jpeg).kucult(pdf.readBytes()) ?: return false
            gecici.writeBytes(kucuk)
            if (!dogrula(gecici, sayfa)) return false
            return gecici.renameTo(pdf)
        } catch (_: Exception) {
            return false
        } catch (_: OutOfMemoryError) {
            return false
        } finally {
            gecici.delete()
        }
    }

    private fun jpeg(g: Int, h: Int, rgb: ByteArray): ByteArray? {
        val piksel = IntArray(g * h)
        for (i in piksel.indices) {
            val k = i * 3
            piksel[i] = (0xFF shl 24) or ((rgb[k].toInt() and 255) shl 16) or ((rgb[k + 1].toInt() and 255) shl 8) or (rgb[k + 2].toInt() and 255)
        }
        val bmp = Bitmap.createBitmap(piksel, g, h, Bitmap.Config.ARGB_8888)
        return try {
            ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        } finally {
            bmp.recycle()
        }
    }

    private fun dogrula(f: File, sayfa: Int): Boolean = try {
        ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r ->
                if (r.pageCount != sayfa) return false
                val bmp = Bitmap.createBitmap(48, 27, Bitmap.Config.ARGB_8888)
                for (i in 0 until r.pageCount) r.openPage(i).use { it.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
                bmp.recycle()
                true
            }
        }
    } catch (_: Exception) { false }
}
