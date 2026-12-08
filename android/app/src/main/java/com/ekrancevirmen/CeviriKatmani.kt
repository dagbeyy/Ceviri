package com.ekrancevirmen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View

/**
 * Ekranın tamamını kaplayan, dokunmaları geçiren katman.
 * Her yazı bloğunun tam üstüne, orijinal arka plan renginde, çevirisini çizer.
 * Kutuların yeri kaydırmayla birlikte güncellenir (yeniden tarama gerekmeden).
 */
class CeviriKatmani(context: Context) : View(context) {

    class Kutu(
        val alan: Bolge,
        val metin: String,
        val arkaRenk: Int,
        val yaziRenk: Int,
        val satirSayisi: Int,
    )

    private class Cizim(val duzen: StaticLayout, val boya: Paint, val yukseklik: Float, var alan: Bolge)

    private val d = resources.displayMetrics.density
    private val pay = 2 * d
    private var nesil = -1
    private var cizimler: List<Cizim> = emptyList()
    private val konum = IntArray(2)
    private val r = RectF()

    fun icerikVar() = cizimler.isNotEmpty()

    /** Yeni tarama sonucu. [nesil] sonradan gelecek konum güncellemelerini eşleştirmek için. */
    fun kutulariAyarla(nesil: Int, kutular: List<Kutu>) {
        this.nesil = nesil
        cizimler = kutular.map { hazirla(it) }
        invalidate()
    }

    /** Kaydırma sırasında kutuları yeni yerlerine taşı. */
    fun konumlariGuncelle(nesil: Int, alanlar: List<Bolge>) {
        if (nesil != this.nesil || alanlar.size != cizimler.size) return
        for (i in alanlar.indices) cizimler[i].alan = alanlar[i]
        invalidate()
    }

    private fun hazirla(k: Kutu): Cizim {
        val genislik = (k.alan.sag - k.alan.sol + 2 * pay).toInt().coerceAtLeast(1)
        val kutuH = (k.alan.alt - k.alan.ust).toFloat()
        val yazi = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = k.yaziRenk }

        // Orijinal satır yüksekliğine yakın bir boyutla başla, sığana kadar küçült
        var boyut = (kutuH / k.satirSayisi.coerceAtLeast(1) * 0.8f).coerceIn(9 * d, 30 * d)
        var duzen: StaticLayout
        while (true) {
            yazi.textSize = boyut
            duzen = StaticLayout.Builder.obtain(k.metin, 0, k.metin.length, yazi, genislik)
                .setIncludePad(false)
                .build()
            if (duzen.height <= kutuH + 2 * pay || boyut <= 9 * d) break
            boyut *= 0.92f
        }
        val boya = Paint().apply { color = k.arkaRenk } // tam opak
        return Cizim(duzen, boya, maxOf(kutuH + 2 * pay, duzen.height.toFloat()), k.alan)
    }

    override fun onDraw(canvas: Canvas) {
        // Kutular ekran koordinatında; katman pencere koordinatında. Farkı düzelt.
        getLocationOnScreen(konum)
        val ox = konum[0].toFloat()
        val oy = konum[1].toFloat()
        for (c in cizimler) {
            val sol = c.alan.sol - ox - pay
            val ust = c.alan.ust - oy - pay
            if (ust > height || ust + c.yukseklik < 0) continue // ekran dışında
            r.set(sol, ust, sol + c.duzen.width, ust + c.yukseklik)
            canvas.drawRoundRect(r, 3 * d, 3 * d, c.boya)
            canvas.save()
            canvas.translate(sol, ust + (c.yukseklik - c.duzen.height) / 2) // dikeyde ortala
            c.duzen.draw(canvas)
            canvas.restore()
        }
    }
}
