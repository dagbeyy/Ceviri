package com.ekrancevirmen

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.roundToInt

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
        const val EN_FAZLA_KUTU = 30
        /** Ekran görüntüsü alma + işleme + çizim gecikmesi: kutular bu kadar ileriye tahmin edilir. */
        const val GECIKME_MS = 28f
        /** Bu kadar süre yeni ölçüm gelmezse kaydırma durmuş sayılır. */
        const val DURMA_MS = 70L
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

    // Akıcı hareket: ölçümler arasında kutular her ekran karesinde hıza göre ilerletilir
    private val koreograf = Choreographer.getInstance()
    private var hiz = 0f            // px / ms (dikey)
    private var olcumZamani = 0L
    private var animasyonVar = false
    private val kareGeri = Choreographer.FrameCallback { kareCiz() }

    fun icerikVar() = gorunumler.isNotEmpty()

    /**
     * Gizli kutular: pencere tamamen saydam (alpha 0) ve dokunmaları geçiriyor. Sadece
     * View'i gizlemek yetmez: pencere dokunmayı yine yutar ve güvenli pencere ekran
     * görüntüsünde yine siyah görünür.
     */
    fun gorunurYap(g: Boolean) {
        if (g == gorunur) return
        gorunur = g
        for (k in gorunumler) {
            gorunurlukUygula(k)
            runCatching { wm.updateViewLayout(k, k.params) }
        }
    }

    private fun gorunurlukUygula(k: KutuGorunumu) {
        k.visibility = if (gorunur) View.VISIBLE else View.INVISIBLE
        k.params.alpha = if (gorunur) 1f else 0f
        k.params.flags = if (gorunur) k.params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else k.params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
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

    /**
     * Kaydırma ölçüldü: kutuların ölçülen yerleri, hangilerinin kaydığı, bu ölçümdeki kayma
     * ve ölçüm zamanı. Kutular bir sonraki ölçüme kadar hıza göre tahminle ilerletilir.
     */
    fun konumlariGuncelle(nesil: Int, alanlar: List<Bolge>, hareketli: BooleanArray, dy: Int, zaman: Long) {
        if (nesil != this.nesil) return
        val gecen = zaman - olcumZamani
        val anlik = if (olcumZamani == 0L || gecen > 150) 0f else dy / gecen.coerceAtLeast(8).toFloat()
        hiz = if (hiz == 0f || anlik == 0f) anlik else hiz * 0.4f + anlik * 0.6f
        olcumZamani = zaman
        for (g in gorunumler) {
            val i = g.sira
            if (i < 0 || i >= alanlar.size) continue
            g.alan = alanlar[i]
            g.hareketli = hareketli.getOrElse(i) { true }
        }
        konumla()
        if (!animasyonVar && hiz != 0f) {
            animasyonVar = true
            koreograf.postFrameCallback(kareGeri)
        }
    }

    /** Choreographer: her ekran karesinde bir kez. */
    private fun kareCiz() {
        konumla()
        if (hiz != 0f) {
            koreograf.postFrameCallback(kareGeri)
        } else {
            animasyonVar = false
        }
    }

    /** Ölçülen yer + hız × geçen süre. */
    private fun konumla() {
        val gecen = SystemClock.uptimeMillis() - olcumZamani
        if (gecen > DURMA_MS) hiz = 0f // kaydırma durdu: tahmin yok, ölçülen yere otur
        val sinir = abs(hiz) * 100f
        val tahmin = (hiz * (gecen + GECIKME_MS)).coerceIn(-sinir, sinir).roundToInt()
        for (g in gorunumler) yerlestir(g, if (g.hareketli) tahmin else 0)
    }

    fun kaldir() = temizle()

    fun kalibrasyonuSifirla() {
        duzeltX = 0; duzeltY = 0; kalibreEdildi = false
    }

    private fun temizle() {
        for (g in gorunumler) runCatching { wm.removeView(g) }
        gorunumler.clear()
        hiz = 0f
        olcumZamani = 0L
        if (animasyonVar) { koreograf.removeFrameCallback(kareGeri); animasyonVar = false }
    }

    private fun ekle(sira: Int, k: Kutu) {
        val g = KutuGorunumu(sira, k)
        val p = WindowManager.LayoutParams(
            g.genislik, g.yukseklik,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                // Ekran görüntüsünde siyah görünsün: kaydırma takipçisi kutuları tam yerinden tanır
                WindowManager.LayoutParams.FLAG_SECURE,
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
        gorunurlukUygula(g)
        konumHesapla(g)
        try {
            wm.addView(g, p)
            gorunumler += g
        } catch (e: Exception) {
            return
        }
        if (!kalibreEdildi) kalibreEt(g)
    }

    private fun konumHesapla(g: KutuGorunumu, ekY: Int = 0) {
        g.params.x = g.alan.sol - pay + duzeltX
        g.params.y = g.alan.ust - pay + duzeltY + ekY
    }

    /** Sadece yer gerçekten değiştiyse pencereyi taşı (gereksiz pencere işlemi yapma). */
    private fun yerlestir(g: KutuGorunumu, ekY: Int = 0) {
        val eskiX = g.params.x
        val eskiY = g.params.y
        konumHesapla(g, ekY)
        if (g.params.x == eskiX && g.params.y == eskiY) return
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
                for (h in gorunumler) { h.params.x = Int.MIN_VALUE; yerlestir(h) }
            }
        }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class KutuGorunumu(val sira: Int, k: Kutu) : View(context) {
        var alan: Bolge = k.alan
        var hareketli = true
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
