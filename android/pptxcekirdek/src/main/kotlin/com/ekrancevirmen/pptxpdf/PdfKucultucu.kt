package com.ekrancevirmen.pptxpdf

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * Android'in PDF motoru (Skia) resimleri kayıpsız (Flate) sıkıştırır; fotoğraflı sunumlarda PDF çok büyür.
 * Bu sınıf Skia'nın yazdığı PDF'teki büyük RGB resimleri JPEG'e (DCTDecode) çevirip dosyayı yeniden yazar.
 * Saydamlık maskeleri (SMask) ayrı nesne olduğu için olduğu gibi kalır.
 * Beklenmeyen bir yapı görürse null döner; çağıran taraf orijinal PDF'i kullanır.
 */
class PdfKucultucu(
    /** (genişlik, yükseklik, RGB baytları) -> JPEG baytları */
    private val jpeg: (Int, Int, ByteArray) -> ByteArray?,
    private val enAzBayt: Int = 40_000,
) {
    private class Nesne(val no: Int, val bas: Int, val son: Int) // [bas, son) aralığı "N 0 obj ... endobj"

    fun kucult(pdf: ByteArray): ByteArray? = try { yaz(pdf) } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null }

    private fun yaz(pdf: ByteArray): ByteArray? {
        val metin = String(pdf, Charsets.ISO_8859_1) // bayt = karakter; konumlar aynı kalır
        val sx = metin.lastIndexOf("startxref")
        if (sx < 0) return null
        val xrefKonum = Regex("startxref\\s+(\\d+)").find(metin, sx)?.groupValues?.get(1)?.toInt() ?: return null
        if (!metin.startsWith("xref", xrefKonum)) return null // xref akışı vb.: dokunma
        val trailerKonum = metin.indexOf("trailer", xrefKonum)
        if (trailerKonum < 0) return null

        // Klasik xref tablosu
        val satirlar = metin.substring(xrefKonum, trailerKonum).lines().map { it.trim() }.filter { it.isNotEmpty() }
        val nesneler = ArrayList<Pair<Int, Int>>() // no, konum
        var i = 1
        while (i < satirlar.size) {
            val bolum = satirlar[i].split(Regex("\\s+"))
            if (bolum.size != 2) return null
            val ilk = bolum[0].toInt(); val sayi = bolum[1].toInt()
            for (k in 0 until sayi) {
                val g = satirlar[i + 1 + k].split(Regex("\\s+"))
                if (g.size >= 3 && g[2] == "n") nesneler.add((ilk + k) to g[0].toInt())
            }
            i += 1 + sayi
        }
        if (nesneler.isEmpty()) return null
        val sirali = nesneler.sortedBy { it.second }
        val liste = ArrayList<Nesne>()
        for ((no, konum) in sirali) {
            if (!metin.startsWith("$no 0 obj", konum)) return null
            val son = metin.indexOf("endobj", konum)
            if (son < 0) return null
            liste.add(Nesne(no, konum, son + "endobj".length))
        }
        if (liste.last().son > xrefKonum) return null

        val cikti = ByteArrayOutputStream(pdf.size)
        cikti.write(pdf, 0, liste.first().bas) // başlık (%PDF-1.4 ...)
        val yeniKonum = HashMap<Int, Int>()
        var degisti = false
        for (n in liste) {
            yeniKonum[n.no] = cikti.size()
            val yeni = resimNesnesi(pdf, metin, n)
            if (yeni != null) { cikti.write(yeni); degisti = true }
            else cikti.write(pdf, n.bas, n.son - n.bas)
            cikti.write('\n'.code)
        }
        if (!degisti) return null

        val boyut = (nesneler.maxOf { it.first }) + 1
        val xref = cikti.size()
        val sb = StringBuilder()
        sb.append("xref\n0 ").append(boyut).append('\n')
        sb.append("0000000000 65535 f \n")
        for (no in 1 until boyut) {
            val k = yeniKonum[no]
            if (k == null) sb.append("0000000000 65535 f \n")
            else sb.append(String.format("%010d 00000 n \n", k))
        }
        // trailer sözlüğünü olduğu gibi kopyala
        val trailerSonu = metin.indexOf("startxref", trailerKonum)
        sb.append(metin, trailerKonum, trailerSonu)
        sb.append("startxref\n").append(xref).append("\n%%EOF\n")
        cikti.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        val sonuc = cikti.toByteArray()
        return if (sonuc.size < pdf.size) sonuc else null
    }

    /** Uygun bir resim nesnesiyse JPEG'li halini döndürür. */
    private fun resimNesnesi(pdf: ByteArray, metin: String, n: Nesne): ByteArray? {
        val sozBas = metin.indexOf("<<", n.bas)
        if (sozBas < 0 || sozBas > n.son) return null
        val sozSon = sozlukSonu(metin, sozBas) ?: return null
        val soz = metin.substring(sozBas, sozSon)
        if (!soz.contains("/Subtype /Image") && !soz.contains("/Subtype/Image")) return null
        if (!Regex("/ColorSpace\\s*/DeviceRGB").containsMatchIn(soz)) return null
        if (!Regex("/BitsPerComponent\\s+8").containsMatchIn(soz)) return null
        if (!Regex("/Filter\\s*/FlateDecode").containsMatchIn(soz)) return null
        if (soz.contains("/DecodeParms") || soz.contains("/Decode ") || soz.contains("/Decode[")) return null
        val g = Regex("/Width\\s+(\\d+)").find(soz)?.groupValues?.get(1)?.toInt() ?: return null
        val h = Regex("/Height\\s+(\\d+)").find(soz)?.groupValues?.get(1)?.toInt() ?: return null
        val uzunluk = Regex("/Length\\s+(\\d+)(?!\\s+\\d+\\s+R)").find(soz)?.groupValues?.get(1)?.toInt() ?: return null
        if (uzunluk < enAzBayt) return null

        var akisBas = metin.indexOf("stream", sozSon)
        if (akisBas < 0) return null
        akisBas += "stream".length
        if (pdf[akisBas] == '\r'.code.toByte()) akisBas++
        if (pdf[akisBas] == '\n'.code.toByte()) akisBas++
        if (akisBas + uzunluk > n.son) return null

        val ham = ac(pdf, akisBas, uzunluk, g.toLong() * h * 3) ?: return null
        if (ham.size != g * h * 3) return null
        val j = jpeg(g, h, ham) ?: return null
        if (j.size >= uzunluk * 0.9) return null

        val yeniSoz = soz
            .replace(Regex("/Filter\\s*/FlateDecode"), "/Filter /DCTDecode")
            .replace(Regex("/Length\\s+\\d+"), "/Length ${j.size}")
        val o = ByteArrayOutputStream(j.size + 300)
        o.write(metin.substring(n.bas, sozBas).toByteArray(Charsets.ISO_8859_1))
        o.write(yeniSoz.toByteArray(Charsets.ISO_8859_1))
        o.write("\nstream\n".toByteArray(Charsets.ISO_8859_1))
        o.write(j)
        o.write("\nendstream\nendobj".toByteArray(Charsets.ISO_8859_1))
        return o.toByteArray()
    }

    private fun sozlukSonu(s: String, bas: Int): Int? {
        var derinlik = 0
        var i = bas
        while (i < s.length - 1) {
            if (s[i] == '<' && s[i + 1] == '<') { derinlik++; i += 2; continue }
            if (s[i] == '>' && s[i + 1] == '>') { derinlik--; i += 2; if (derinlik == 0) return i; continue }
            i++
        }
        return null
    }

    private fun ac(pdf: ByteArray, bas: Int, uzunluk: Int, beklenen: Long): ByteArray? {
        if (beklenen > 64L * 1024 * 1024) return null
        val inf = Inflater()
        try {
            inf.setInput(pdf, bas, uzunluk)
            val sonuc = ByteArray(beklenen.toInt())
            var n = 0
            while (n < sonuc.size && !inf.finished()) {
                val k = inf.inflate(sonuc, n, sonuc.size - n)
                if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break
                n += k
            }
            return if (n == sonuc.size) sonuc else null
        } finally {
            inf.end()
        }
    }
}
