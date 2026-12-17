package com.ekrancevirmen.pptxpdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

class PdfKucultucuTest {

    private val ornek = File(javaClass.classLoader!!.getResource("skia_ornek.pdf")!!.toURI()).readBytes()

    private fun jpeg(g: Int, h: Int, rgb: ByteArray): ByteArray {
        val img = BufferedImage(g, h, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until g) {
            val i = (y * g + x) * 3
            img.setRGB(x, y, ((rgb[i].toInt() and 255) shl 16) or ((rgb[i + 1].toInt() and 255) shl 8) or (rgb[i + 2].toInt() and 255))
        }
        return ByteArrayOutputStream().also { ImageIO.write(img, "jpg", it) }.toByteArray()
    }

    @Test
    fun resimleriJpegYapar() {
        val sonuc = PdfKucultucu(::jpeg).kucult(ornek)
        assertNotNull(sonuc)
        sonuc!!
        assertTrue("küçülmeli: ${ornek.size} -> ${sonuc.size}", sonuc.size < ornek.size * 0.7)
        val metin = String(sonuc, Charsets.ISO_8859_1)
        // İki büyük RGB resim JPEG olmalı; küçük resim ve saydamlık maskesi Flate kalmalı
        assertEquals(2, Regex("/DCTDecode").findAll(metin).count())
        assertTrue(metin.contains("/SMask"))
        // xref'teki her konum doğru nesneyi göstermeli
        val xref = Regex("startxref\\s+(\\d+)").findAll(metin).last().groupValues[1].toInt()
        assertTrue(metin.startsWith("xref", xref))
        val satirlar = metin.substring(xref).lines().drop(2).takeWhile { !it.startsWith("trailer") }
        for ((no, s) in satirlar.withIndex()) {
            if (!s.endsWith("n ") && !s.endsWith("n")) continue
            val konum = s.substring(0, 10).toInt()
            assertTrue("nesne $no", metin.startsWith("$no 0 obj", konum))
        }
        System.getProperty("resimKlasoru")?.let { File(it, "kucuk.pdf").writeBytes(sonuc) }
    }

    @Test
    fun bilinmeyenYapidaDokunmaz() {
        assertNull(PdfKucultucu(::jpeg).kucult("%PDF-1.7\nbozuk".toByteArray()))
        // Küçültülecek resim yoksa null
        assertNull(PdfKucultucu(::jpeg, enAzBayt = Int.MAX_VALUE).kucult(ornek))
    }
}
