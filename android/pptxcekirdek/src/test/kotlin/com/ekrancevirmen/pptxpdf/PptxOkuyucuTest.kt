package com.ekrancevirmen.pptxpdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class PptxOkuyucuTest {

    private val ornek = File(javaClass.classLoader!!.getResource("ornek.pptx")!!.toURI())
    private val assets = File(System.getProperty("varliklar") ?: "../pptxpdf/src/main/assets")
    private val motor by lazy { SekilMotoru(File(assets, "sekiller.xml").readBytes()) }

    private fun oku(blok: (PptxOkuyucu) -> Unit) = PptxOkuyucu(ornek).use(blok)

    private fun SekilOge.yazi() = metin?.paragraflar?.joinToString("\n") { p -> p.parcalar.joinToString("") { it.metin } } ?: ""

    private fun tumOgeler(l: List<Oge>): List<Oge> = l.flatMap { if (it is GrupOge) listOf(it) + tumOgeler(it.ogeler) else listOf(it) }

    @Test
    fun sunumBilgileri() = oku { o ->
        assertEquals(7, o.slaytSayisi)
        assertEquals(960.0, o.genislik, 0.1)
        assertEquals(540.0, o.yukseklik, 0.1)
        assertTrue(o.gizliMi(6))
        assertFalse(o.gizliMi(0))
    }

    @Test
    fun baslikYerTutucusuKalitimla() = oku { o ->
        val s = o.slayt(0)
        val baslik = s.ogeler.filterIsInstance<SekilOge>().first { it.yazi().startsWith("Çeyrek") }
        // Konum ve boyut düzenden, yazı stili asıl slayttan gelir
        assertTrue(baslik.donusum.kutu.g > 500)
        val p = baslik.metin!!.paragraflar[0]
        assertEquals(YatayHiza.ORTA, p.hiza)
        assertEquals(44.0, p.parcalar[0].stil.boyut, 0.1)
        assertEquals("Calibri", p.parcalar[0].stil.aile)
    }

    @Test
    fun maddeIsaretleriVeSeviyeler() = oku { o ->
        val govde = o.slayt(1).ogeler.filterIsInstance<SekilOge>().first { it.yazi().startsWith("Birinci") }
        val pler = govde.metin!!.paragraflar
        assertNotNull(pler[0].madde)
        assertTrue("ikinci seviye daha girintili", pler[1].solGirinti > pler[0].solGirinti)
        val son = pler.last().parcalar
        assertTrue(son[0].stil.kalin)
        assertTrue(son[1].stil.italik)
        assertTrue(son[2].stil.altiCizili)
        assertEquals(0xFFC00000.toInt(), son[2].stil.renk)
    }

    @Test
    fun sekillerResimVeGrup() = oku { o ->
        val ogeler = tumOgeler(o.slayt(2).ogeler)
        assertTrue(ogeler.any { it is GrupOge })
        assertTrue(ogeler.filterIsInstance<SekilOge>().any { it.dolgu is Dolgu.Resim })
        val gradyanli = ogeler.filterIsInstance<SekilOge>().any { it.dolgu is Dolgu.Gradyan }
        assertTrue(gradyanli)
        val donuk = ogeler.filterIsInstance<SekilOge>().first { it.yazi() == "Dönük" }
        assertEquals(15.0, donuk.donusum.donus, 0.01)
        val baglanti = ogeler.filterIsInstance<SekilOge>().first { it.metin == null && it.cizgi?.kalinlik == 3.0 }
        assertNotNull(baglanti)
    }

    @Test
    fun tablo() = oku { o ->
        val t = o.slayt(3).ogeler.filterIsInstance<TabloOge>().single()
        assertEquals(4, t.sutunlar.size)
        assertEquals(4, t.satirlar.size)
        val baslik = t.satirlar[0].hucreler[0]
        assertNotNull(baslik.dolgu)
        assertTrue(baslik.metin!!.paragraflar[0].parcalar[0].stil.kalin)
        assertEquals("Marmara", t.satirlar[1].hucreler[0].metin!!.paragraflar[0].parcalar[0].metin)
    }

    @Test
    fun grafikler() = oku { o ->
        val g = o.slayt(4).ogeler.filterIsInstance<GrafikOge>()
        assertEquals(2, g.size)
        val sutun = g.first { it.tur == GrafikTuru.SUTUN }
        assertEquals(listOf("Ocak", "Şubat", "Mart", "Nisan"), sutun.kategoriler)
        assertEquals(2, sutun.seriler.size)
        assertEquals(18.0, sutun.seriler[0].degerler[3]!!, 0.001)
        val pasta = g.first { it.tur == GrafikTuru.PASTA }
        assertEquals(3, pasta.seriler[0].noktaRenkleri.size)
        assertTrue(pasta.yuzdeEtiketi)
    }

    @Test
    fun arkaplan() = oku { o ->
        val bg = o.slayt(5).arkaplan as Dolgu.Duz
        assertEquals(0xFF1F2A44.toInt(), bg.renk)
    }

    @Test
    fun butunHazirSekillerHesaplanir() {
        val adlar = Xml.oku(File(assets, "sekiller.xml").readBytes()).cocuklar().map { it.ad }
        assertTrue(adlar.size > 180)
        for (ad in adlar) {
            val s = motor.hesapla(Geometri.Hazir(ad, emptyMap()), 200.0, 100.0)
            assertTrue("$ad yolsuz", s.yollar.isNotEmpty() && s.yollar.all { it.komutlar.isNotEmpty() })
            for (y in s.yollar) for (k in y.komutlar) {
                val xs = when (k) {
                    is YolKomutu.Git -> listOf(k.x, k.y)
                    is YolKomutu.Cizgi -> listOf(k.x, k.y)
                    is YolKomutu.Egri -> listOf(k.x1, k.y1, k.x2, k.y2, k.x, k.y)
                    YolKomutu.Kapat -> emptyList()
                }
                assertTrue("$ad: geçersiz sayı", xs.all { it.isFinite() && it > -500 && it < 700 })
            }
        }
    }

    @Test
    fun elipsKutuyaSigar() {
        val s = motor.hesapla(Geometri.Hazir("ellipse", emptyMap()), 200.0, 100.0)
        val noktalar = s.yollar[0].komutlar.flatMap {
            when (it) { is YolKomutu.Egri -> listOf(it.x to it.y); is YolKomutu.Git -> listOf(it.x to it.y); else -> emptyList() }
        }
        assertEquals(200.0, noktalar.maxOf { it.first }, 0.01)
        assertEquals(0.0, noktalar.minOf { it.first }, 0.01)
        assertEquals(100.0, noktalar.maxOf { it.second }, 0.01)
        assertEquals(0.0, noktalar.minOf { it.second }, 0.01)
    }

    @Test
    fun renkDegistiricileri() {
        val e = Xml.oku("""<a:srgbClr xmlns:a="x" val="4472C4"><a:lumMod val="75000"/></a:srgbClr>""".toByteArray())
        val c = Renk.coz(e, { null })!!
        assertTrue(Renk.b(c) < 0xC4)
        val t = Xml.oku("""<a:srgbClr xmlns:a="x" val="000000"><a:tint val="0"/></a:srgbClr>""".toByteArray())
        assertEquals(Renk.BEYAZ, Renk.coz(t, { null }))
        val a = Xml.oku("""<a:srgbClr xmlns:a="x" val="FF0000"><a:alpha val="50000"/></a:srgbClr>""".toByteArray())
        assertEquals(128, Renk.a(Renk.coz(a, { null })!!))
    }

    @Test
    fun numaralandirma() {
        assertEquals("IV.", MetinOkuyucu.numara("romanUcPeriod", 4))
        assertEquals("b)", MetinOkuyucu.numara("alphaLcParenR", 2))
        assertEquals("(3)", MetinOkuyucu.numara("arabicParenBoth", 3))
        assertEquals("▪" to true, MetinOkuyucu.maddeKarakteri("§", "Wingdings"))
    }

    /** Bütün slaytlar hatasız çizilmeli. -PresimKlasoru=... verilirse PNG'ler oraya yazılır. */
    @Test
    fun butunSlaytlarCizilir() = oku { o ->
        val klasor = System.getProperty("resimKlasoru")?.let { File(it).apply { mkdirs() } }
        val olcek = 1.0
        for (i in 0 until o.slaytSayisi) {
            val img = BufferedImage((o.genislik * olcek).toInt(), (o.yukseklik * olcek).toInt(), BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            g.scale(olcek, olcek)
            val cizici = SlaytCizici(AwtTuval(g, File(assets, "fontlar")), motor)
            cizici.hataDinleyici = { it.printStackTrace() }
            cizici.ciz(o.slayt(i), o.genislik, o.yukseklik)
            assertEquals("slayt ${i + 1}: çizilemeyen öğe", 0, cizici.hatalar)
            g.dispose()
            klasor?.let { ImageIO.write(img, "png", File(it, "slayt-${i + 1}.png")) }
        }
        assertTrue(o.uyarilar.toString(), o.uyarilar.isEmpty())
    }
}
