package com.ekrancevirmen

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** Ekran koordinatında dikdörtgen (Android'den bağımsız, test edilebilsin diye). */
data class Bolge(val sol: Int, val ust: Int, val sag: Int, val alt: Int) {
    fun kaydir(dy: Int) = Bolge(sol, ust + dy, sag, alt + dy)
    fun genislet(px: Int) = Bolge(sol - px, ust - px, sag + px, alt + px)
    fun genisletDikey(px: Int, dikey: Int) = Bolge(sol - px, ust - dikey, sag + px, alt + dikey)
}

/**
 * Bir karenin özeti: her piksel satırı için [SUTUN] adet hücrenin ortalama parlaklığı.
 * -1 = maskelenmiş hücre (üstünde bizim çeviri kutumuz var, hesaba katma).
 *
 * Tam siyah (0,0,0) pikseller hesaba katılmaz: çeviri kutuları "güvenli" pencere olduğu
 * için ekran görüntüsünde tam siyah görünür; böylece kutular her karede tam yerinden
 * maskelenir. Gerçek tam siyah alanlar zaten düz renk olduğundan bilgi taşımaz.
 */
class Profil(val genislik: Int, val yukseklik: Int, val veri: IntArray)

/**
 * İki ardışık kareyi karşılaştırıp ekranın dikey olarak ne kadar kaydığını bulur.
 * Böylece çeviri kutuları yazıyla birlikte hareket ettirilebilir.
 */
object KaydirmaTakipcisi {
    const val SUTUN = 24
    private const val ADIM_X = 6
    /** Bu kadar parlaklık farkı olan hücre "değişmiş" sayılır (0-255). */
    private const val FARK_ESIK = 24

    enum class Tur {
        /** Görünür bir değişiklik yok (ya da sadece bizim kutularımız değişti). */
        AYNI,
        /** Yerinde küçük değişim: altyazı, oyun içi yazı… Kutular yerinde kalır, yeniden taranır. */
        KUCUK_DEGISIM,
        /** Ekran kaydı: kutular dy kadar taşınır. */
        KAYDI,
        /** Bambaşka bir ekran: kutular silinir, yeniden taranır. */
        SAHNE_DEGISTI,
        /** Ekranın neredeyse tamamı kutularla kaplı, ölçülemedi: güvenli taraf, yeniden tara. */
        BILINMIYOR,
    }

    /**
     * @param hareketli her kutu kaydı mı (sayfa içeriği) yoksa yerinde mi kaldı (sabit başlık/menü)
     * @param bayat her kutu için: çevresindeki yazı değişti, çeviri artık geçersiz → hemen kaldır
     */
    class Sonuc(
        val tur: Tur, val dy: Int, val hareketli: BooleanArray, val bayat: BooleanArray,
        /** KUCUK_DEGISIM'de değişen satırların aralığı (yoksa -1): sadece orası yeniden okunur. */
        val degisenUst: Int = -1, val degisenAlt: Int = -1,
    )

    /** Kutunun çevresi bu orandan fazla değiştiyse çevirisi bayatlamıştır. */
    private const val BAYAT_ORAN = 0.12

    fun profilCikar(
        tampon: ByteBuffer, w: Int, h: Int, satirAdim: Int, pikselAdim: Int, maske: List<Bolge>,
    ): Profil {
        val hucre = (w + SUTUN - 1) / SUTUN
        val veri = IntArray(h * SUTUN)
        // Pikselleri tek tek 3 bayt yerine tek int olarak oku (RGBA, küçük endian: 0xAABBGGRR)
        val ib = tampon.duplicate().apply { rewind() }.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
        val satirInt = satirAdim / 4
        val pikselInt = pikselAdim / 4
        val kapali = BooleanArray(SUTUN)
        for (y in 0 until h) {
            kapali.fill(false)
            for (m in maske) {
                if (y < m.ust || y >= m.alt || m.sag <= 0 || m.sol >= w) continue
                val c0 = (m.sol.coerceAtLeast(0)) / hucre
                val c1 = ((m.sag - 1).coerceAtMost(w - 1)) / hucre
                for (c in c0..c1) kapali[c] = true
            }
            val satir = y * satirInt
            for (c in 0 until SUTUN) {
                if (kapali[c]) { veri[y * SUTUN + c] = -1; continue }
                var toplam = 0
                var n = 0
                var siyah = 0
                var x = c * hucre + ADIM_X / 2
                val son = minOf(w, (c + 1) * hucre)
                while (x < son) {
                    val v = ib.get(satir + x * pikselInt)
                    val r = v and 0xFF
                    val g = (v ushr 8) and 0xFF
                    val b = (v ushr 16) and 0xFF
                    if ((r or g or b) == 0) {
                        siyah++
                    } else {
                        toplam += (r + 2 * g + b) shr 2
                        n++
                    }
                    x += ADIM_X
                }
                // Hücrenin yarısından fazlası kutu (siyah) ise güvenilmez
                veri[y * SUTUN + c] = if (n > 0 && siyah * 2 <= n + siyah) toplam / n else -1
            }
        }
        return Profil(w, h, veri)
    }

    private class Skor(val fark: Double, val farkliOran: Double, val n: Int)

    /**
     * simdiki[y] ile onceki[y - dy] karşılaştırılır (içerik dy kadar aşağı kaydıysa eşleşir).
     * [satirlar] verilirse sadece işaretli satırlar (simdiki karede) hesaba katılır.
     */
    private fun skor(
        a: Profil, b: Profil, dy: Int, y0: Int, y1: Int, satirAtla: Int, satirlar: BooleanArray? = null,
    ): Skor {
        var toplam = 0L
        var n = 0
        var farkli = 0
        val bas = maxOf(y0, dy, 0)
        val son = minOf(y1, b.yukseklik, a.yukseklik + dy)
        var y = bas
        while (y < son) {
            if (satirlar != null && !satirlar[y]) { y += satirAtla; continue }
            val ib = y * SUTUN
            val ia = (y - dy) * SUTUN
            for (c in 0 until SUTUN) {
                val vb = b.veri[ib + c]
                val va = a.veri[ia + c]
                if (vb < 0 || va < 0) continue
                val d = abs(vb - va)
                toplam += d
                n++
                if (d > FARK_ESIK) farkli++
            }
            y += satirAtla
        }
        return if (n == 0) Skor(255.0, 1.0, 0) else Skor(toplam.toDouble() / n, farkli.toDouble() / n, n)
    }

    /**
     * @param kutular önceki karedeki çeviri kutularının yerleri. Her biri için kaydı mı
     *   (liste içeriği) yoksa sabit mi kaldı (üst başlık, alt menü) ayrı ayrı karar verilir.
     */
    fun karsilastir(a: Profil, b: Profil, kutular: List<Bolge>, tahminDy: Int = 0): Sonuc {
        val bos = BooleanArray(kutular.size)
        val hepsi = BooleanArray(kutular.size) { true }
        if (a.genislik != b.genislik || a.yukseklik != b.yukseklik) return Sonuc(Tur.SAHNE_DEGISTI, 0, bos, hepsi)
        val h = b.yukseklik

        /** Kutunun üstü/altı ve iki yanındaki şerit, verilen kaymayla ne kadar uyuşmuyor? */
        fun cevreFarki(k: Bolge, dy: Int): Skor {
            val y0 = (minOf(k.ust, k.ust + dy) - 32).coerceAtLeast(0)
            val y1 = (maxOf(k.alt, k.alt + dy) + 32).coerceAtMost(h)
            return skor(a, b, dy, y0, y1, 1)
        }
        /** Yerinde kalan kutular için: çevresi değişti mi? */
        fun yerindeBayat() = BooleanArray(kutular.size) { i ->
            val s = cevreFarki(kutular[i], 0)
            s.n >= 20 && s.farkliOran > BAYAT_ORAN
        }

        val s0 = skor(a, b, 0, 0, h, 1)
        // Karşılaştırılabilecek hücre çok azsa tahmin yürütme
        if (s0.n < h * SUTUN / 40) return Sonuc(Tur.BILINMIYOR, 0, bos, hepsi)
        if (s0.farkliOran < 0.003) return Sonuc(Tur.AYNI, 0, bos, bos)

        // Sadece DEĞİŞEN satırlara bak: sabit başlık/menü her zaman "kayma yok" der ve
        // sayfanın büyük kısmı kutularla kaplıyken kaymayı bastırır.
        val degisen = BooleanArray(h)
        var degisenSayi = 0
        var degisenUst = -1
        var degisenAlt = -1
        for (y in 0 until h) {
            val i = y * SUTUN
            for (c in 0 until SUTUN) {
                val va = a.veri[i + c]
                val vb = b.veri[i + c]
                if (va >= 0 && vb >= 0 && abs(va - vb) > FARK_ESIK) {
                    degisen[y] = true; degisenSayi++
                    if (degisenUst < 0) degisenUst = y
                    degisenAlt = y + 1
                    break
                }
            }
        }
        fun kucukDegisim() = Sonuc(Tur.KUCUK_DEGISIM, 0, bos, yerindeBayat(), degisenUst, degisenAlt)
        val sd0 = skor(a, b, 0, 0, h, 1, degisen)

        val minN = (sd0.n / 4).coerceAtLeast(SUTUN * 4)
        val maxD = h / 3

        /** Kaba arama (satır atlayarak) + 1 piksel hassasiyetle ince arama. */
        fun ara(dMin: Int, dMax: Int, adim: Int): Pair<Int, Skor> {
            var kabaD = 0
            var kabaFark = Double.MAX_VALUE
            var d = dMin.coerceAtLeast(-maxD)
            while (d <= dMax.coerceAtMost(maxD)) {
                val s = skor(a, b, d, 0, h, 3, degisen)
                if (s.n * 3 >= minN && s.fark < kabaFark) { kabaFark = s.fark; kabaD = d }
                d += adim
            }
            var enIyiD = kabaD
            var enIyi = skor(a, b, kabaD, 0, h, 1, degisen)
            for (dd in kabaD - adim + 1 until kabaD + adim) {
                if (dd == kabaD) continue
                val s = skor(a, b, dd, 0, h, 1, degisen)
                if (s.n >= minN && s.fark < enIyi.fark) { enIyi = s; enIyiD = dd }
            }
            return enIyiD to enIyi
        }
        fun iyiEslesme(d: Int, s: Skor) = d != 0 && s.n >= minN && s.fark < sd0.fark * 0.5 && s.farkliOran <= 0.3

        // Kaydırma kareden kareye az değişir: önce bir önceki kaymanın çevresine bak (hızlı),
        // olmazsa tüm aralığı tara.
        var (dy, iyi) = if (tahminDy != 0) ara(tahminDy - 64, tahminDy + 64, 2) else (0 to sd0)
        if (!iyiEslesme(dy, iyi)) {
            val tam = ara(-maxD, maxD, 4)
            dy = tam.first
            iyi = tam.second
        }

        // Kayma yoksa ya da kaymış hali belirgin şekilde daha iyi eşleşmiyorsa: yerinde değişim
        if (degisenSayi == 0 || dy == 0 || iyi.n < minN || iyi.fark >= sd0.fark * 0.5) {
            return if (s0.farkliOran > 0.25) Sonuc(Tur.SAHNE_DEGISTI, 0, bos, hepsi)
            else kucukDegisim()
        }
        // Kayan sayfada bile kutu kenarları vb. biraz uyuşmazlık yaratır; gerçekten başka sayfaysa çok daha fazla
        if (iyi.farkliOran > 0.3) {
            return if (s0.farkliOran > 0.25) Sonuc(Tur.SAHNE_DEGISTI, 0, bos, hepsi)
            else kucukDegisim()
        }

        // 3) Her kutu için: çevresi kayarak mı yoksa yerinde durarak mı daha iyi eşleşiyor?
        //    İkisi de uyuşmuyorsa kutunun altındaki içerik değişmiş: bayat.
        val hareketli = BooleanArray(kutular.size)
        val bayat = BooleanArray(kutular.size)
        for (i in kutular.indices) {
            val sk = cevreFarki(kutular[i], dy)
            val ss = cevreFarki(kutular[i], 0)
            if (sk.n < 20 || ss.n < 20) { hareketli[i] = true; continue }
            // Sayfa kayarken kutu da kayar; sadece "yerinde durmak" AÇIKÇA daha iyi eşleşiyorsa
            // sabit say (başlık/menü). Düz arka planda ikisi de benzer çıkar: o zaman kaydır,
            // yoksa kutu yanlış yerde takılı kalır.
            hareketli[i] = !(ss.fark * 1.5 + 1.0 < sk.fark)
            bayat[i] = minOf(sk.farkliOran, ss.farkliOran) > 0.25
        }
        return Sonuc(Tur.KAYDI, dy, hareketli, bayat)
    }
}
