package com.ekrancevirmen.pptxpdf

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max

/** Tuval'in Android Canvas (PDF sayfası) uygulaması. */
class AndroidTuval(private val assets: AssetManager, private val resimler: ResimOnbellegi) : Tuval {

    lateinit var canvas: Canvas

    private val dolguBoyasi = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val cizgiBoyasi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT; strokeJoin = Paint.Join.MITER
    }
    private val resimBoyasi = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val yaziBoyasi = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        // Bitişik harfler (Carlito'daki "ti" gibi) PDF'te metin kopyalamayı/aramayı bozar
        fontFeatureSettings = "'liga' 0, 'clig' 0"
    }

    override fun kaydet() { canvas.save() }
    override fun geriYukle() { canvas.restore() }
    override fun tasi(x: Double, y: Double) = canvas.translate(x.toFloat(), y.toFloat())
    override fun dondur(derece: Double) = canvas.rotate(derece.toFloat())
    override fun olcekle(sx: Double, sy: Double) = canvas.scale(sx.toFloat(), sy.toFloat())
    override fun kirp(yol: Yol) { canvas.clipPath(path(yol)) }

    private fun path(y: Yol): Path {
        val p = Path()
        for (k in y.komutlar) when (k) {
            is YolKomutu.Git -> p.moveTo(k.x.toFloat(), k.y.toFloat())
            is YolKomutu.Cizgi -> p.lineTo(k.x.toFloat(), k.y.toFloat())
            is YolKomutu.Egri -> p.cubicTo(k.x1.toFloat(), k.y1.toFloat(), k.x2.toFloat(), k.y2.toFloat(), k.x.toFloat(), k.y.toFloat())
            YolKomutu.Kapat -> p.close()
        }
        return p
    }

    override fun doldur(yol: Yol, dolgu: Dolgu, kutu: Kutu) {
        dolguBoyasi.shader = null
        when (dolgu) {
            is Dolgu.Duz -> {
                if (Renk.a(dolgu.renk) == 0) return
                dolguBoyasi.color = dolgu.renk
            }
            is Dolgu.Gradyan -> {
                val renkler = dolgu.duraklar.map { it.second }.toIntArray()
                val konumlar = dolgu.duraklar.map { it.first.toFloat() }.toFloatArray()
                dolguBoyasi.color = Renk.SIYAH
                dolguBoyasi.shader = if (dolgu.dairesel) {
                    RadialGradient((kutu.x + kutu.g / 2).toFloat(), (kutu.y + kutu.h / 2).toFloat(),
                        max(1.0, Gradyanlar.yaricap(kutu)).toFloat(), renkler, konumlar, Shader.TileMode.CLAMP)
                } else {
                    val n = Gradyanlar.dogrusal(dolgu.aci, kutu)
                    LinearGradient(n[0].toFloat(), n[1].toFloat(), n[2].toFloat(), n[3].toFloat(),
                        renkler, konumlar, Shader.TileMode.CLAMP)
                }
            }
            is Dolgu.Resim -> return
        }
        canvas.drawPath(path(yol), dolguBoyasi)
        dolguBoyasi.shader = null
    }

    override fun ciz(yol: Yol, cizgi: Cizgi) {
        if (Renk.a(cizgi.renk) == 0 || cizgi.kalinlik <= 0) return
        cizgiBoyasi.color = cizgi.renk
        cizgiBoyasi.strokeWidth = cizgi.kalinlik.toFloat()
        cizgiBoyasi.pathEffect = cizgi.kesikler?.let { k -> DashPathEffect(k.map { it.toFloat() }.toFloatArray(), 0f) }
        canvas.drawPath(path(yol), cizgiBoyasi)
    }

    override fun resim(resim: ResimVerisi, hedef: Kutu, saydamlik: Double): Boolean {
        val bmp = resimler.al(resim, max(hedef.g, hedef.h)) ?: return false
        resimBoyasi.alpha = (saydamlik * 255).toInt().coerceIn(0, 255)
        canvas.drawBitmap(bmp, null, RectF(hedef.x.toFloat(), hedef.y.toFloat(), hedef.sag.toFloat(), hedef.alt.toFloat()), resimBoyasi)
        return true
    }

    // ------------------------------------------------------------------ Yazı

    private val yaziTipleri = HashMap<String, Typeface>()

    private fun yaziTipi(stil: YaziStili): Typeface {
        val aile = YaziTipleri.aile(stil.aile)
        val dosya = YaziTipleri.dosyaAdi(aile, stil.kalin, stil.italik)
        return yaziTipleri.getOrPut(dosya) {
            try { Typeface.createFromAsset(assets, dosya) } catch (_: Exception) { Typeface.DEFAULT }
        }
    }

    private fun boya(stil: YaziStili): Paint {
        val aile = YaziTipleri.aile(stil.aile)
        yaziBoyasi.typeface = yaziTipi(stil)
        yaziBoyasi.textSize = stil.etkinBoyut.toFloat()
        yaziBoyasi.textSkewX = if (stil.italik && !aile.italikVar) -0.2f else 0f
        yaziBoyasi.letterSpacing = if (stil.boyut > 0) (stil.harfAraligi / stil.etkinBoyut).toFloat() else 0f
        yaziBoyasi.color = stil.renk
        return yaziBoyasi
    }

    override fun olcu(stil: YaziStili): YaziOlcusu {
        val m = boya(stil).fontMetrics
        return YaziOlcusu(-m.ascent.toDouble(), m.descent.toDouble())
    }

    override fun genislik(metin: String, stil: YaziStili): Double = boya(stil).measureText(metin).toDouble()

    override fun yazi(metin: String, x: Double, taban: Double, stil: YaziStili) {
        canvas.drawText(metin, x.toFloat(), taban.toFloat(), boya(stil))
    }
}

/** Çözülmüş resimleri tutar; aynı logo her slaytta yeniden çözülmez. Bellek dolmasın diye sınırlıdır. */
class ResimOnbellegi(private val enFazlaPiksel: Long = 40_000_000L) {
    private class Kayit(val bmp: Bitmap?, val enBuyukKenar: Int, val tam: Boolean)
    private val kayitlar = LinkedHashMap<String, Kayit>(16, 0.75f, true)
    private var toplam = 0L

    /** hedefPunto: resmin sayfada kaplayacağı en uzun kenar (punto). ~200 dpi yeter. */
    fun al(r: ResimVerisi, hedefPunto: Double): Bitmap? {
        val istenen = (hedefPunto * 2.8).toInt().coerceIn(64, 3000)
        kayitlar[r.ad]?.let { k -> if (k.bmp == null || k.tam || k.enBuyukKenar >= istenen) return k.bmp }
        val veri = r.veri() ?: return null
        val sinir = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(veri, 0, veri.size, sinir)
        if (sinir.outWidth <= 0 || sinir.outHeight <= 0) {
            kayitlar[r.ad] = Kayit(null, 0, true); return null
        }
        var ornek = 1
        while (max(sinir.outWidth, sinir.outHeight) / (ornek * 2) >= istenen) ornek *= 2
        val bmp = try {
            BitmapFactory.decodeByteArray(veri, 0, veri.size, BitmapFactory.Options().apply { inSampleSize = ornek })
        } catch (_: OutOfMemoryError) {
            temizle()
            BitmapFactory.decodeByteArray(veri, 0, veri.size, BitmapFactory.Options().apply { inSampleSize = ornek * 4 })
        }
        kayitlar.remove(r.ad)?.bmp?.let { toplam -= it.width.toLong() * it.height }
        if (bmp != null) {
            toplam += bmp.width.toLong() * bmp.height
            while (toplam > enFazlaPiksel && kayitlar.isNotEmpty()) {
                val ilk = kayitlar.entries.first()
                kayitlar.remove(ilk.key)
                ilk.value.bmp?.let { toplam -= it.width.toLong() * it.height }
            }
        }
        kayitlar[r.ad] = Kayit(bmp, max(sinir.outWidth, sinir.outHeight) / ornek, ornek == 1)
        return bmp
    }

    fun temizle() { kayitlar.clear(); toplam = 0 }
}
