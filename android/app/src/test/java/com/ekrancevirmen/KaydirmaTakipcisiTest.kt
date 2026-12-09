package com.ekrancevirmen

import com.ekrancevirmen.KaydirmaTakipcisi.Tur
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.random.Random

class KaydirmaTakipcisiTest {
    private val w = 1080
    private val h = 2400
    private val ust = 200   // sabit başlık
    private val alt = 150   // sabit alt menü

    /** Beyaz zemin üstünde rastgele "yazı satırları" olan uzun bir sayfa. */
    private fun sayfa(tohum: Int, uzunluk: Int): Array<IntArray> {
        val r = Random(tohum)
        val s = Array(uzunluk) { IntArray(w) { 245 } }
        var y = 20
        while (y < uzunluk - 40) {
            val satirH = 24 + r.nextInt(16)
            var x = 40
            while (x < w - 80) {
                val kelime = 30 + r.nextInt(120)
                val renk = r.nextInt(80)
                for (yy in y until minOf(uzunluk, y + satirH)) for (xx in x until minOf(w, x + kelime))
                    if ((xx * 7 + yy * 3) % 5 != 0) s[yy][xx] = renk
                x += kelime + 15 + r.nextInt(20)
            }
            y += satirH + 18 + r.nextInt(30)
        }
        return s
    }

    /** Sayfanın `kayma` konumundan görünen ekran: üstte sabit başlık, altta sabit menü. */
    private fun ekran(sayfa: Array<IntArray>, kayma: Int, baslik: Array<IntArray>): ByteBuffer {
        val b = ByteBuffer.allocate(w * h * 4)
        for (y in 0 until h) {
            val satir = when {
                y < ust -> baslik[y]
                y >= h - alt -> baslik[y - (h - alt) + 20]
                else -> sayfa[y + kayma]
            }
            for (x in 0 until w) {
                val v = satir[x].toByte()
                val i = (y * w + x) * 4
                b.put(i, v); b.put(i + 1, v); b.put(i + 2, v); b.put(i + 3, -1)
            }
        }
        return b
    }

    private fun profil(b: ByteBuffer, maske: List<Bolge> = emptyList()) =
        KaydirmaTakipcisi.profilCikar(b, w, h, w * 4, 4, maske)

    private val sayfa = sayfa(1, 6000)
    private val baslik = sayfa(99, 400)

    @Test fun ayniEkranAyniCikar() {
        val a = profil(ekran(sayfa, 500, baslik))
        val b = profil(ekran(sayfa, 500, baslik))
        assertEquals(Tur.AYNI, KaydirmaTakipcisi.karsilastir(a, b, emptyList()).tur)
    }

    @Test fun asagiKaydirmaBulunur() {
        for (dy in listOf(3, 37, 137, 412)) {
            val a = profil(ekran(sayfa, 1000, baslik))
            val b = profil(ekran(sayfa, 1000 + dy, baslik)) // içerik yukarı kayar
            val s = KaydirmaTakipcisi.karsilastir(a, b, emptyList())
            assertEquals("dy=$dy", Tur.KAYDI, s.tur)
            assertEquals("dy=$dy", -dy, s.dy)
        }
    }

    @Test fun yukariKaydirmaBulunur() {
        val a = profil(ekran(sayfa, 1000, baslik))
        val b = profil(ekran(sayfa, 1000 - 250, baslik))
        val s = KaydirmaTakipcisi.karsilastir(a, b, emptyList())
        assertEquals(Tur.KAYDI, s.tur)
        assertEquals(250, s.dy)
    }

    @Test fun sabitBaslikKaymaz_icerikKayar() {
        val baslikKutusu = Bolge(300, 60, 800, 120)
        val icerikKutusu = Bolge(100, 1200, 900, 1300)
        val maske = listOf(baslikKutusu.genislet(12), icerikKutusu.genislet(12))
        val a = profil(ekran(sayfa, 1000, baslik), maske)
        val b = profil(ekran(sayfa, 1100, baslik), maske)
        val s = KaydirmaTakipcisi.karsilastir(a, b, listOf(baslikKutusu, icerikKutusu))
        assertEquals(Tur.KAYDI, s.tur)
        assertEquals(-100, s.dy)
        assertFalse("başlık sabit kalmalı", s.hareketli[0])
        assertTrue("içerik kaymalı", s.hareketli[1])
    }

    @Test fun bambaskaSayfaSahneDegisimi() {
        val a = profil(ekran(sayfa, 1000, baslik))
        val b = profil(ekran(sayfa(7, 6000), 1000, sayfa(8, 400)))
        assertEquals(Tur.SAHNE_DEGISTI, KaydirmaTakipcisi.karsilastir(a, b, emptyList()).tur)
    }

    @Test fun maskelenmisAlandakiDegisimGormezdenGelinir() {
        val kutu = Bolge(100, 800, 1000, 1000)
        val b1 = ekran(sayfa, 1000, baslik)
        val b2 = ekran(sayfa, 1000, baslik)
        for (y in 800 until 1000) for (x in 100 until 1000) b2.put((y * w + x) * 4 + 1, 0) // kutu çizildi
        val a = profil(b1, listOf(kutu.genislet(12)))
        val b = profil(b2, listOf(kutu.genislet(12)))
        assertEquals(Tur.AYNI, KaydirmaTakipcisi.karsilastir(a, b, listOf(kutu)).tur)
    }

    @Test fun kucukYerindeDegisim() {
        val b1 = ekran(sayfa, 1000, baslik)
        val b2 = ekran(sayfa, 1000, baslik)
        // altyazı gibi bir satır değişti
        for (y in 1800 until 1850) for (x in 200 until 900) b2.put((y * w + x) * 4 + 1, if (x % 9 < 4) 0 else -1)
        val s = KaydirmaTakipcisi.karsilastir(profil(b1), profil(b2), emptyList())
        assertEquals(Tur.KUCUK_DEGISIM, s.tur)
        // Sadece değişen satırlar yeniden okunacak
        assertTrue(s.degisenUst in 1790..1800)
        assertTrue(s.degisenAlt in 1850..1860)
    }

    /** Güvenli çeviri kutuları ekran görüntüsünde tam siyah görünür. */
    private fun kutulariCiz(b: ByteBuffer, kutular: List<Bolge>) {
        for (k in kutular) for (y in maxOf(0, k.ust) until minOf(h, k.alt)) for (x in maxOf(0, k.sol) until minOf(w, k.sag)) {
            val i = (y * w + x) * 4
            b.put(i, 0); b.put(i + 1, 0); b.put(i + 2, 0)
        }
    }

    @Test fun yogunKutularlaHizliKaydirmaTakipEdilir() {
        // Ekranın büyük kısmını kaplayan, yazı satırlarının üstünde duran kutular
        val kutular = (0 until 18).map { i -> Bolge(40, ust + 40 + i * 110, 1000, ust + 40 + i * 110 + 80) }
            .filter { it.alt < h - alt }
        var kayma = 1000
        var oncekiProfil: Profil? = null
        var oncekiDy = 0
        var aktif = kutular
        for (adim in 0 until 6) {
            val dy = 70 // her karede 70 px yukarı
            val ekran = ekran(sayfa, kayma, baslik)
            // Kutular yazının 25 px gerisinde çiziliyor (tahmin tam tutmadı); maske yok,
            // kutular siyah göründüğü için kendiliğinden atlanmalı
            kutulariCiz(ekran, aktif.map { it.kaydir(if (adim == 0) 0 else 25) })
            val p = profil(ekran)
            val o = oncekiProfil
            if (o != null) {
                val s = KaydirmaTakipcisi.karsilastir(o, p, aktif, oncekiDy)
                oncekiDy = s.dy
                assertEquals("adım $adim", Tur.KAYDI, s.tur)
                assertEquals("adım $adim", -dy, s.dy)
                aktif = aktif.mapIndexed { i, k -> if (s.hareketli[i]) k.kaydir(s.dy) else k }
            }
            oncekiProfil = p
            kayma += dy
        }
    }

    @Test fun herSeyMaskeliyseBilinmiyor() {
        val tam = listOf(Bolge(0, 0, w, h))
        val a = profil(ekran(sayfa, 1000, baslik), tam)
        val b = profil(ekran(sayfa, 1100, baslik), tam)
        assertEquals(Tur.BILINMIYOR, KaydirmaTakipcisi.karsilastir(a, b, emptyList()).tur)
    }

    @Test fun yanlisTahminleDeDogruKaymaBulunur() {
        val a = profil(ekran(sayfa, 1000, baslik))
        val b = profil(ekran(sayfa, 1000 + 90, baslik))
        for (tahmin in listOf(-90, -60, 0, 200, -700)) {
            val s = KaydirmaTakipcisi.karsilastir(a, b, emptyList(), tahmin)
            assertEquals("tahmin=$tahmin", Tur.KAYDI, s.tur)
            assertEquals("tahmin=$tahmin", -90, s.dy)
        }
    }

    @Test fun kaymaBittiktenSonraTahminYanlisKaymaUretmez() {
        // Kaydırma bitti, sadece altyazı gibi küçük bir değişim var; önceki hız tahmini -70
        val b1 = ekran(sayfa, 1000, baslik)
        val b2 = ekran(sayfa, 1000, baslik)
        for (y in 1800 until 1850) for (x in 200 until 900) b2.put((y * w + x) * 4 + 1, if (x % 9 < 4) 0 else -1)
        val s = KaydirmaTakipcisi.karsilastir(profil(b1), profil(b2), emptyList(), -70)
        assertEquals(Tur.KUCUK_DEGISIM, s.tur)
    }

    @Test fun cevresiDegisenKutuBayatDigerleriYerinde() {
        // İki kutu (güvenli pencere = siyah). Sadece alttakinin çevresindeki yazı değişiyor.
        val ustKutu = Bolge(100, 500, 900, 600)
        val altKutu = Bolge(100, 1600, 900, 1700)
        val b1 = ekran(sayfa, 1000, baslik)
        val b2 = ekran(sayfa, 1000, baslik)
        val baska = sayfa(55, 3000)
        for (y in 1450 until 1850) for (x in 0 until w) { // alt kutunun çevresi başka içerik oldu
            val v = baska[y][x].toByte()
            val i = (y * w + x) * 4
            b2.put(i, v); b2.put(i + 1, v); b2.put(i + 2, v)
        }
        kutulariCiz(b1, listOf(ustKutu, altKutu))
        kutulariCiz(b2, listOf(ustKutu, altKutu))
        val s = KaydirmaTakipcisi.karsilastir(profil(b1), profil(b2), listOf(ustKutu, altKutu))
        assertEquals(Tur.KUCUK_DEGISIM, s.tur)
        assertFalse("üst kutu geçerli kalmalı", s.bayat[0])
        assertTrue("alt kutu bayatlamalı", s.bayat[1])
    }

    @Test fun kayarkenKutularBayatSayilmaz() {
        val kutu = Bolge(100, 1200, 900, 1300)
        val b1 = ekran(sayfa, 1000, baslik)
        val b2 = ekran(sayfa, 1080, baslik)
        kutulariCiz(b1, listOf(kutu))
        kutulariCiz(b2, listOf(kutu.kaydir(-80)))
        val s = KaydirmaTakipcisi.karsilastir(profil(b1), profil(b2), listOf(kutu))
        assertEquals(Tur.KAYDI, s.tur)
        assertFalse(s.bayat[0])
        assertTrue(s.hareketli[0])
    }
}
