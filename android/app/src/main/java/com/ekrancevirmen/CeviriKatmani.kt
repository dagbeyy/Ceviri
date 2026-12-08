package com.ekrancevirmen

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * Çeviri kutularını ekrana koyar. Her kutu KENDİ küçük penceresidir:
 *
 * Android 12+ tüm ekranı kaplayan bir katmanı en fazla %80 opak yapmaya izin veriyor
 * (yoksa alttaki uygulamaya hiç dokunulamıyor). Küçük, ayrı pencereler ise tam opak
 * olabiliyor; ekranın geri kalanına dokunmak normal çalışıyor. Bir kutuya dokunulursa
 * [dokunuldu] çağrılır (servis çevirileri kısa süre gizleyip orijinali gösterir).
 */
class CeviriKatmani(
    private val context: Context,
    private val wm: WindowManager,
    private val dokunuldu: () -> Unit,
) {
    class Kutu(
        val alan: Bolge,
        val metin: String,
        val arkaRenk: Int,
        val yaziRenk: Int,
        val satirSayisi: Int,
    )

    private companion object {
        const val EN_FAZLA_KUTU = 40
    }

    private val d = context.resources.displayMetrics.density
    private val pay = (2 * d).toInt()
    private var nesil = -1
    private val gorunumler = ArrayList<KutuGorunumu>()
    private var gorunur = true

    // Sistem pencereyi istediğimizden farklı bir yere koyarsa (durum çubuğu vb.) farkı düzelt
    private var duzeltX = 0
    private var duzeltY = 0
    private var kalibreEdildi = false

    fun icerikVar() = gorunumler.isNotEmpty()

    fun gorunurYap(g: Boolean) {
        gorunur = g
        val v = if (g) View.VISIBLE else View.INVISIBLE
        for (k in gorunumler) k.visibility = v
    }

    /** Yeni tarama sonucu. [nesil] sonradan gelecek konum güncellemelerini eşleştirmek için. */
    fun kutulariAyarla(nesil: Int, kutular: List<Kutu>) {
        this.nesil = nesil
        temizle()
        // Çok fazla blok varsa en büyükleri göster (sıra numarası konum güncellemesi için korunur)
        val secilen = kutular.withIndex()
            .sortedByDescending { (_, k) -> (k.alan.sag - k.alan.sol) * (k.alan.alt - k.alan.ust) }
            .take(EN_FAZLA_KUTU)
        for ((i, k) in secilen) ekle(i, k)
    }

    /** Kaydırma sırasında kutuları yeni yerlerine taşı. */
    fun konumlariGuncelle(nesil: Int, alanlar: List<Bolge>) {
        if (nesil != this.nesil) return
        for (g in gorunumler) {
            val i = g.sira
            if (i < 0 || i >= alanlar.size) continue
            val yeni = alanlar[i]
            if (yeni != g.alan) {
                g.alan = yeni
                yerlestir(g)
            }
        }
    }

    fun kaldir() = temizle()

    fun kalibrasyonuSifirla() {
        duzeltX = 0; duzeltY = 0; kalibreEdildi = false
    }

    private fun temizle() {
        for (g in gorunumler) runCatching { wm.removeView(g) }
        gorunumler.clear()
    }

    private fun ekle(sira: Int, k: Kutu) {
        val g = KutuGorunumu(sira, k)
        g.visibility = if (gorunur) View.VISIBLE else View.INVISIBLE
        val p = WindowManager.LayoutParams(
            g.genislik, g.yukseklik,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
            windowAnimations = 0
        }
        g.params = p
        konumHesapla(g)
        try {
            wm.addView(g, p)
            gorunumler += g
        } catch (e: Exception) {
            return
        }
        if (!kalibreEdildi) kalibreEt(g)
    }

    private fun konumHesapla(g: KutuGorunumu) {
        g.params.x = g.alan.sol - pay + duzeltX
        g.params.y = g.alan.ust - pay + duzeltY
    }

    private fun yerlestir(g: KutuGorunumu) {
        konumHesapla(g)
        runCatching { wm.updateViewLayout(g, g.params) }
    }

    /** İlk kutu ekrana yerleşince gerçek yerine bak; sistem kaydırdıysa hepsini düzelt. */
    private fun kalibreEt(g: KutuGorunumu) {
        g.post {
            if (kalibreEdildi || !g.isAttachedToWindow) return@post
            val k = IntArray(2)
            g.getLocationOnScreen(k)
            val dx = g.params.x - k[0]
            val dy = g.params.y - k[1]
            // Kutu ekran kenarına sıkışmışsa ölçüm güvenilmez, sonrakinde dene
            if (g.params.x < 0 || g.params.y < 0) return@post
            kalibreEdildi = true
            if (dx != 0 || dy != 0) {
                duzeltX += dx
                duzeltY += dy
                for (h in gorunumler) yerlestir(h)
            }
        }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class KutuGorunumu(val sira: Int, k: Kutu) : View(context) {
        var alan: Bolge = k.alan
        lateinit var params: WindowManager.LayoutParams
        private val duzen: StaticLayout
        private val boya = Paint().apply { color = k.arkaRenk }
        val genislik: Int
        val yukseklik: Int

        init {
            genislik = (k.alan.sag - k.alan.sol + 2 * pay).coerceAtLeast(1)
            val kutuH = (k.alan.alt - k.alan.ust).toFloat()
            val yazi = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = k.yaziRenk }
            // Orijinal satır yüksekliğine yakın bir boyutla başla, sığana kadar küçült
            var boyut = (kutuH / k.satirSayisi.coerceAtLeast(1) * 0.8f).coerceIn(9 * d, 30 * d)
            var l: StaticLayout
            while (true) {
                yazi.textSize = boyut
                l = StaticLayout.Builder.obtain(k.metin, 0, k.metin.length, yazi, genislik)
                    .setIncludePad(false)
                    .build()
                if (l.height <= kutuH + 2 * pay || boyut <= 9 * d) break
                boyut *= 0.92f
            }
            duzen = l
            yukseklik = maxOf((kutuH + 2 * pay).toInt(), l.height)

            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_DOWN) dokunuldu()
                true
            }
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), boya)
            canvas.save()
            canvas.translate(0f, (height - duzen.height) / 2f) // dikeyde ortala
            duzen.draw(canvas)
            canvas.restore()
        }
    }
}
