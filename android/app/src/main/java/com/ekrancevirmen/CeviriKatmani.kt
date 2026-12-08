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
 * Çeviri kutularını ekrana koyar.
 *
 * Android 12+ tüm ekranı kaplayan bir katmanı en fazla %80 opak yapmaya izin veriyor
 * (yoksa alttaki uygulamaya hiç dokunulamıyor). Küçük, ayrı pencereler ise tam opak
 * olabiliyor. Alt alta duran kutular (bir paragraf) TEK pencerede toplanır: pencere sayısı
 * azalınca kaydırmada taşımak çok daha akıcı olur.
 *
 * Bir kutuya dokunulursa [dokunuldu] çağrılır (servis çevirileri kısa süre gizler).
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
        /**
         * Ekran görüntüsü + ölçüm + pencere taşıma gecikmesi (yaklaşık 3 ekran karesi).
         * Kutular bu kadar ileriye tahmin edilerek yazıyla aynı anda görünür.
         */
        const val GECIKME_MS = 45f
        /** Bu kadar süre yeni ölçüm gelmezse kaydırma durmuş sayılır. */
        const val DURMA_MS = 60L
    }

    private val d = context.resources.displayMetrics.density
    private val pay = (2 * d).toInt()
    private var nesil = -1
    private var gorunur = true

    /** Servisin listesiyle aynı sırada: güncel kutular ve ölçülen yerleri. */
    private var kutular: List<Kutu> = emptyList()
    private var alanlar: Array<Bolge> = emptyArray()
    private var hareketli: BooleanArray = BooleanArray(0)
    private val gruplar = ArrayList<GrupGorunumu>()

    // Sistem pencereyi istediğimizden farklı bir yere koyarsa (durum çubuğu vb.) farkı düzelt
    private var duzeltX = 0
    private var duzeltY = 0
    private var kalibreEdildi = false

    // Akıcı hareket: ölçümler arasında kutular her ekran karesinde hıza göre ilerletilir
    private val koreograf = Choreographer.getInstance()
    private var hiz = 0f            // px / ms (dikey)
    private var olcumZamani = 0L
    private var kareBekliyor = false
    private val kareGeri = Choreographer.FrameCallback { kareCiz() }

    fun icerikVar() = gruplar.isNotEmpty()

    /**
     * Gizli kutular: pencere tamamen saydam (alpha 0) ve dokunmaları geçiriyor. Sadece
     * View'i gizlemek yetmez: pencere dokunmayı yine yutar ve güvenli pencere ekran
     * görüntüsünde yine siyah görünür.
     */
    fun gorunurYap(g: Boolean) {
        if (g == gorunur) return
        gorunur = g
        for (k in gruplar) {
            gorunurlukUygula(k)
            runCatching { wm.updateViewLayout(k, k.params) }
        }
    }

    /** Yeni tarama sonucu. */
    fun kutulariAyarla(nesil: Int, yeni: List<Kutu>) {
        this.nesil = nesil
        kutular = yeni
        alanlar = Array(yeni.size) { yeni[it].alan }
        hareketli = BooleanArray(yeni.size) { true }
        hiz = 0f
        olcumZamani = 0L
        yenidenKur()
    }

    /**
     * Bayatlayan kutuları kaldır. Servis aynı kutuları kendi listesinden çıkarıp
     * [yeniNesil]'e geçer; kalan kutuların sırası korunur.
     */
    fun kutulariSil(eskiNesil: Int, yeniNesil: Int, sil: BooleanArray) {
        if (eskiNesil != nesil || sil.size != kutular.size) return
        val kalan = kutular.indices.filter { !sil[it] }
        val eskiAlanlar = alanlar
        val eskiHareketli = hareketli
        kutular = kalan.map { kutular[it] }
        alanlar = Array(kalan.size) { eskiAlanlar[kalan[it]] }
        hareketli = BooleanArray(kalan.size) { eskiHareketli[kalan[it]] }
        nesil = yeniNesil
        yenidenKur()
    }

    /**
     * Kaydırma ölçüldü: kutuların ölçülen yerleri, hangilerinin kaydığı, bu ölçümdeki kayma
     * ve ölçüm zamanı. Pencereler bir sonraki ekran karesinde (tek seferde) taşınır.
     */
    fun konumlariGuncelle(nesil: Int, yeniAlanlar: List<Bolge>, yeniHareketli: BooleanArray, dy: Int, zaman: Long) {
        if (nesil != this.nesil || yeniAlanlar.size != alanlar.size) return
        val gecen = zaman - olcumZamani
        val anlik = if (olcumZamani == 0L || gecen > 150) 0f else dy / gecen.coerceAtLeast(8).toFloat()
        hiz = if (hiz == 0f || anlik == 0f) anlik else hiz * 0.3f + anlik * 0.7f
        olcumZamani = zaman
        for (i in alanlar.indices) {
            alanlar[i] = yeniAlanlar[i]
            hareketli[i] = yeniHareketli.getOrElse(i) { true }
        }
        kareIste()
    }

    fun kaldir() = temizle()

    fun kalibrasyonuSifirla() {
        duzeltX = 0; duzeltY = 0; kalibreEdildi = false
    }

    // ------------------------------------------------------------------ Hareket

    private fun kareIste() {
        if (!kareBekliyor) {
            kareBekliyor = true
            koreograf.postFrameCallback(kareGeri)
        }
    }

    /** Her ekran karesinde bir kez: ölçülen yer + hız × geçen süre. */
    private fun kareCiz() {
        kareBekliyor = false
        val gecen = SystemClock.uptimeMillis() - olcumZamani
        if (gecen > DURMA_MS) hiz = 0f // kaydırma durdu: tahmin yok, ölçülen yere otur
        val sinir = abs(hiz) * 120f
        val tahmin = (hiz * (gecen + GECIKME_MS)).coerceIn(-sinir, sinir).roundToInt()
        for (g in gruplar) yerlestir(g, tahmin)
        if (hiz != 0f) kareIste()
    }

    // ------------------------------------------------------------------ Pencereler

    private fun temizle() {
        for (g in gruplar) runCatching { wm.removeView(g) }
        gruplar.clear()
        if (kareBekliyor) { koreograf.removeFrameCallback(kareGeri); kareBekliyor = false }
    }

    /** Kutuları paragraf gruplarına ayırıp her grup için bir pencere aç. */
    private fun yenidenKur() {
        temizle()
        if (kutular.isEmpty()) return
        // Çok fazla blok varsa en büyükleri göster
        val secilen = kutular.indices
            .sortedByDescending { val a = alanlar[it]; (a.sag - a.sol) * (a.alt - a.ust) }
            .take(EN_FAZLA_KUTU)
            .sortedBy { alanlar[it].ust }

        // Alt alta, yatayda örtüşen ve arası dar kutular aynı gruba
        val gruplarListe = ArrayList<MutableList<Int>>()
        for (i in secilen) {
            val a = alanlar[i]
            val satirH = (a.alt - a.ust) / kutular[i].satirSayisi.coerceAtLeast(1)
            val grup = gruplarListe.lastOrNull { g ->
                val son = alanlar[g.last()]
                val ortusme = minOf(a.sag, son.sag) - maxOf(a.sol, son.sol)
                val darOlan = minOf(a.sag - a.sol, son.sag - son.sol)
                val bosluk = a.ust - son.alt
                ortusme > darOlan / 2 && bosluk in -4..(satirH * 0.6f).toInt() &&
                    hareketli[g.last()] == hareketli[i]
            }
            if (grup != null) grup += i else gruplarListe += mutableListOf(i)
        }
        for (g in gruplarListe) ekle(g.toIntArray())
    }

    private fun ekle(uyeler: IntArray) {
        val g = GrupGorunumu(uyeler)
        val p = WindowManager.LayoutParams(
            g.genislik, g.yukseklik,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                // Ekran görüntüsünde siyah görünsün: kaydırma takipçisi kutuları tam yerinden tanır
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT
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
        konumHesapla(g, 0)
        try {
            wm.addView(g, p)
            gruplar += g
        } catch (e: Exception) {
            return
        }
        if (!kalibreEdildi) kalibreEt(g)
    }

    private fun gorunurlukUygula(g: GrupGorunumu) {
        g.visibility = if (gorunur) View.VISIBLE else View.INVISIBLE
        g.params.alpha = if (gorunur) 1f else 0f
        g.params.flags = if (gorunur) g.params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else g.params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }

    /** Grubun yeri ilk üyesinin güncel yerinden hesaplanır (üyeler birlikte kayar). */
    private fun konumHesapla(g: GrupGorunumu, tahmin: Int) {
        val ilk = alanlar.getOrNull(g.uyeler[0]) ?: return
        val ek = if (hareketli.getOrElse(g.uyeler[0]) { true }) tahmin else 0
        g.params.x = ilk.sol - g.ilkDx - pay + duzeltX
        g.params.y = ilk.ust - g.ilkDy - pay + duzeltY + ek
    }

    /** Sadece yer gerçekten değiştiyse pencereyi taşı. */
    private fun yerlestir(g: GrupGorunumu, tahmin: Int) {
        val eskiX = g.params.x
        val eskiY = g.params.y
        konumHesapla(g, tahmin)
        if (g.params.x == eskiX && g.params.y == eskiY) return
        runCatching { wm.updateViewLayout(g, g.params) }
    }

    /** İlk pencere ekrana yerleşince gerçek yerine bak; sistem kaydırdıysa hepsini düzelt. */
    private fun kalibreEt(g: GrupGorunumu) {
        g.post {
            if (kalibreEdildi || !g.isAttachedToWindow) return@post
            // Pencere ekran kenarına sıkışmışsa ölçüm güvenilmez, sonrakinde dene
            if (g.params.x < 0 || g.params.y < 0) return@post
            val k = IntArray(2)
            g.getLocationOnScreen(k)
            val dx = g.params.x - k[0]
            val dy = g.params.y - k[1]
            kalibreEdildi = true
            if (dx != 0 || dy != 0) {
                duzeltX += dx
                duzeltY += dy
                for (h in gruplar) { h.params.x = Int.MIN_VALUE; yerlestir(h, 0) }
            }
        }
    }

    /** Bir paragraf: birden fazla kutuyu tek pencerede çizer. */
    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class GrupGorunumu(val uyeler: IntArray) : View(context) {
        lateinit var params: WindowManager.LayoutParams
        private val parcalar: List<Parca>
        val genislik: Int
        val yukseklik: Int
        /** İlk üyenin grup köşesine göre konumu. */
        val ilkDx: Int
        val ilkDy: Int

        private inner class Parca(
            val x: Float, val y: Float, val g: Float, val h: Float, val duzen: StaticLayout, val boya: Paint,
        )

        init {
            val sol = uyeler.minOf { alanlar[it].sol }
            val ust = uyeler.minOf { alanlar[it].ust }
            var sag = 0
            var alt = 0
            val liste = ArrayList<Parca>()
            for (i in uyeler) {
                val k = kutular[i]
                val a = alanlar[i]
                val gen = (a.sag - a.sol + 2 * pay).coerceAtLeast(1)
                val kutuH = (a.alt - a.ust).toFloat()
                val yazi = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = k.yaziRenk }
                // Orijinal satır yüksekliğine yakın bir boyutla başla, sığana kadar küçült
                var boyut = (kutuH / k.satirSayisi.coerceAtLeast(1) * 0.8f).coerceIn(9 * d, 30 * d)
                var l: StaticLayout
                while (true) {
                    yazi.textSize = boyut
                    l = StaticLayout.Builder.obtain(k.metin, 0, k.metin.length, yazi, gen)
                        .setIncludePad(false)
                        .build()
                    if (l.height <= kutuH + 2 * pay || boyut <= 9 * d) break
                    boyut *= 0.92f
                }
                val h = maxOf(kutuH + 2 * pay, l.height.toFloat())
                val x = (a.sol - sol).toFloat()
                val y = (a.ust - ust).toFloat()
                liste += Parca(x, y, gen.toFloat(), h, l, Paint().apply { color = k.arkaRenk })
                sag = maxOf(sag, (x + gen).toInt())
                alt = maxOf(alt, (y + h).toInt())
            }
            parcalar = liste
            genislik = sag.coerceAtLeast(1)
            yukseklik = alt.coerceAtLeast(1)
            ilkDx = alanlar[uyeler[0]].sol - sol
            ilkDy = alanlar[uyeler[0]].ust - ust

            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_DOWN) dokunuldu()
                true
            }
        }

        override fun onDraw(canvas: Canvas) {
            for (p in parcalar) {
                canvas.drawRect(p.x, p.y, p.x + p.g, p.y + p.h, p.boya)
                canvas.save()
                canvas.translate(p.x, p.y + (p.h - p.duzen.height) / 2f) // dikeyde ortala
                p.duzen.draw(canvas)
                canvas.restore()
            }
        }
    }
}
