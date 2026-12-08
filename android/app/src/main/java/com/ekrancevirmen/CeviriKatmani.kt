package com.ekrancevirmen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View

/**
 * Ekranın tamamını kaplayan, dokunmaları geçiren şeffaf katman.
 * Her yazı bloğunun tam üstüne çevirisini çizer.
 */
class CeviriKatmani(context: Context) : View(context) {

    data class Kutu(val alan: Rect, val metin: String)

    private var kutular: List<Kutu> = emptyList()
    private val d = resources.displayMetrics.density

    private val arkaPlan = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F21E1E2E") }
    private val kenar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * d
        color = Color.parseColor("#9900E5FF")
    }
    private val yazi = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val konum = IntArray(2)

    fun guncelle(yeni: List<Kutu>) {
        kutular = yeni
        invalidate()
    }

    fun icerikVar() = kutular.isNotEmpty()

    override fun onDraw(canvas: Canvas) {
        // Yakalanan görüntü ekran koordinatında; katman pencere koordinatında. Farkı düzelt.
        getLocationOnScreen(konum)
        val pay = 3 * d

        for (k in kutular) {
            val r = RectF(k.alan).apply {
                offset(-konum[0].toFloat(), -konum[1].toFloat())
                inset(-2 * d, -2 * d)
            }
            val icGenislik = (r.width() - 2 * pay).toInt().coerceAtLeast(1)
            val icYukseklik = r.height() - 2 * pay

            // Kutuya sığana kadar yazıyı küçült
            var boyut = minOf(icYukseklik, 24 * d).coerceAtLeast(10 * d)
            var duzen: StaticLayout
            while (true) {
                yazi.textSize = boyut
                duzen = StaticLayout.Builder.obtain(k.metin, 0, k.metin.length, yazi, icGenislik)
                    .setIncludePad(false)
                    .build()
                if (duzen.height <= icYukseklik || boyut <= 10 * d) break
                boyut *= 0.9f
            }
            // Yine de sığmadıysa kutuyu aşağı uzat
            if (duzen.height > icYukseklik) r.bottom = r.top + duzen.height + 2 * pay

            canvas.drawRoundRect(r, 4 * d, 4 * d, arkaPlan)
            canvas.drawRoundRect(r, 4 * d, 4 * d, kenar)
            canvas.save()
            canvas.translate(r.left + pay, r.top + pay)
            duzen.draw(canvas)
            canvas.restore()
        }
    }
}
