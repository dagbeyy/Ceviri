package com.ekrancevirmen.pptxpdf

import com.ekrancevirmen.pptxpdf.PptxOkuyucu.Companion.EMU
import com.ekrancevirmen.pptxpdf.PptxOkuyucu.XmlParcasi
import com.ekrancevirmen.pptxpdf.SlaytBaglami.Companion.CIZGI_YOK
import com.ekrancevirmen.pptxpdf.SlaytBaglami.Companion.DOLGU_YOK
import org.w3c.dom.Element

/** a:tbl tablolarını, tablo stiliyle (tableStyles.xml) birlikte okur. */
class TabloOkuyucu(private val b: SlaytBaglami, private val p: XmlParcasi) {

    /** Tablo stilinin bir bölümü (wholeTbl, firstRow, band1H…). */
    private class Bolum(
        val dolgu: Dolgu? = null,
        val kenarlar: Map<String, Cizgi> = emptyMap(), // left/right/top/bottom/insideH/insideV
        val renk: Int? = null,
        val kalin: Boolean? = null,
        val italik: Boolean? = null,
        val aile: String? = null,
    )

    fun tablo(tbl: Element, d: Donusum): TabloOge {
        val tblPr = tbl.cocuk("tblPr")
        fun bayrak(ad: String) = tblPr?.mantik(ad) == true
        val ilkSatir = bayrak("firstRow"); val sonSatir = bayrak("lastRow")
        val ilkSutun = bayrak("firstCol"); val sonSutun = bayrak("lastCol")
        val satirSerit = bayrak("bandRow"); val sutunSerit = bayrak("bandCol")

        val stilOgesi = tblPr?.cocuk("tableStyle")
            ?: tblPr?.cocuk("tableStyleId")?.textContent?.trim()?.let { b.okuyucu.tabloStilleri[it] }
        val stil: Map<String, Bolum> = when {
            stilOgesi != null -> stilOku(stilOgesi)
            tblPr?.cocuk("tableStyleId") != null || b.okuyucu.tabloStilleri.isEmpty() -> varsayilanStil()
            else -> emptyMap()
        }

        val sutunlar = tbl.cocuk("tblGrid")?.cocuklar("gridCol")?.map { (it.sayi("w") ?: 0.0) / EMU } ?: emptyList()
        val satirEleri = tbl.cocuklar("tr")
        val satirSayisi = satirEleri.size
        val sutunSayisi = sutunlar.size

        val txStyles = b.asil?.kok?.cocuk("txStyles")
        val satirlar = satirEleri.mapIndexed { r, tr ->
            val hucreler = tr.cocuklar("tc").mapIndexed { c, tc ->
                // Bu hücreye uygulanan stil bölümleri (düşükten yükseğe öncelik)
                val bolumler = ArrayList<Pair<String, Bolum>>()
                fun ekle(ad: String) { stil[ad]?.let { bolumler.add(ad to it) } }
                ekle("wholeTbl")
                val veriSatiri = r - (if (ilkSatir) 1 else 0)
                val veriSutunu = c - (if (ilkSutun) 1 else 0)
                val baslikSatiri = (ilkSatir && r == 0) || (sonSatir && r == satirSayisi - 1)
                val baslikSutunu = (ilkSutun && c == 0) || (sonSutun && c == sutunSayisi - 1)
                if (sutunSerit && !baslikSutunu && veriSutunu >= 0) ekle(if (veriSutunu % 2 == 0) "band1V" else "band2V")
                if (satirSerit && !baslikSatiri && veriSatiri >= 0) ekle(if (veriSatiri % 2 == 0) "band1H" else "band2H")
                if (sonSutun && c == sutunSayisi - 1) ekle("lastCol")
                if (ilkSutun && c == 0) ekle("firstCol")
                if (sonSatir && r == satirSayisi - 1) ekle("lastRow")
                if (ilkSatir && r == 0) ekle("firstRow")

                val tcPr = tc.cocuk("tcPr")
                val yatay = tc.sayi("gridSpan")?.toInt() ?: 1
                val dikey = tc.sayi("rowSpan")?.toInt() ?: 1
                val sagSutun = c + yatay - 1
                val altSatir = r + dikey - 1

                fun kenar(hucreAdi: String, stilAdi: (String) -> String): Cizgi? {
                    tcPr?.cocuk(hucreAdi)?.let { ln ->
                        return if (ln.cocuk("noFill") != null) null else (b.cizgi(ln, null) ?: null)
                    }
                    for ((ad, bolum) in bolumler.asReversed()) {
                        val k = bolum.kenarlar[stilAdi(ad)] ?: continue
                        return if (k === CIZGI_YOK) null else k
                    }
                    return null
                }
                fun bolgeKenari(ad: String, yon: String): String {
                    // Satır bölgeleri (firstRow, band1H…) için üst/alt bölgenin kenarıdır; içerdeki dikey çizgiler insideV.
                    val satirBolgesi = ad in setOf("firstRow", "lastRow", "band1H", "band2H")
                    val sutunBolgesi = ad in setOf("firstCol", "lastCol", "band1V", "band2V")
                    return when (yon) {
                        "left" -> if (sutunBolgesi || c == 0) "left" else "insideV"
                        "right" -> if (sutunBolgesi || sagSutun >= sutunSayisi - 1) "right" else "insideV"
                        "top" -> if (satirBolgesi || r == 0) "top" else "insideH"
                        else -> if (satirBolgesi || altSatir >= satirSayisi - 1) "bottom" else "insideH"
                    }
                }

                val dolgu = tcPr?.let { b.dolgu(it, p) }
                    ?: bolumler.asReversed().firstNotNullOfOrNull { it.second.dolgu }
                val stilKatmani = Katman(
                    renk = bolumler.asReversed().firstNotNullOfOrNull { it.second.renk },
                    kalin = bolumler.asReversed().firstNotNullOfOrNull { it.second.kalin },
                    italik = bolumler.asReversed().firstNotNullOfOrNull { it.second.italik },
                    aile = bolumler.asReversed().firstNotNullOfOrNull { it.second.aile },
                )
                val metin = tc.cocuk("txBody")?.let { tx ->
                    val katmanlar = listOf(
                        Katman(tx.cocuk("lstStyle")), stilKatmani,
                        Katman(txStyles?.cocuk("otherStyle")), Katman(b.okuyucu.varsayilanMetinStili),
                    )
                    val ic = MetinOkuyucu.IcBosluk(
                        (tcPr?.sayi("marL") ?: 91440.0) / EMU, (tcPr?.sayi("marT") ?: 45720.0) / EMU,
                        (tcPr?.sayi("marR") ?: 91440.0) / EMU, (tcPr?.sayi("marB") ?: 45720.0) / EMU,
                        when (tcPr?.nitelik("anchor")) { "ctr" -> DikeyHiza.ORTA; "b" -> DikeyHiza.ALT; else -> DikeyHiza.UST },
                    )
                    b.metin.govde(tx, listOfNotNull(tx.cocuk("bodyPr")), katmanlar, p, ic)
                }
                Hucre(
                    metin, dolgu?.takeIf { it !== DOLGU_YOK },
                    kenar("lnL") { bolgeKenari(it, "left") }, kenar("lnT") { bolgeKenari(it, "top") },
                    kenar("lnR") { bolgeKenari(it, "right") }, kenar("lnB") { bolgeKenari(it, "bottom") },
                    yatay, dikey,
                    tc.mantik("hMerge") == true || tc.mantik("vMerge") == true,
                )
            }
            TabloSatiri((tr.sayi("h") ?: 0.0) / EMU, hucreler)
        }
        return TabloOge(d, sutunlar, satirlar)
    }

    private fun stilOku(e: Element): Map<String, Bolum> {
        val m = HashMap<String, Bolum>()
        for (bolum in e.cocuklar()) {
            val tx = bolum.cocuk("tcTxStyle")
            val tcStyle = bolum.cocuk("tcStyle")
            val kenarlar = HashMap<String, Cizgi>()
            tcStyle?.cocuk("tcBdr")?.cocuklar()?.forEach { k ->
                val ln = k.cocuk("ln")
                val ref = k.cocuk("lnRef")
                val c = when {
                    ln != null -> if (ln.cocuk("noFill") != null) CIZGI_YOK else b.cizgi(ln, null)
                    ref != null -> b.cizgi(null, ref)
                    else -> null
                }
                if (c != null) kenarlar[k.ad] = c
            }
            val dolgu = tcStyle?.cocuk("fill")?.let { b.dolgu(it, p) }
                ?: tcStyle?.cocuk("fillRef")?.let { b.temaDolgusu(it, p) }
            val renk = tx?.let { t ->
                Renk.renkOgesi(t)?.let { b.renk.coz(it) } ?: t.cocuk("fontRef")?.let { b.renk.kaptan(it) }
            }
            val aile = tx?.cocuk("fontRef")?.nitelik("idx")?.let {
                when (it) { "major" -> b.tema.baslikYazisi; "minor" -> b.tema.govdeYazisi; else -> null }
            } ?: tx?.cocuk("font")?.cocuk("latin")?.nitelik("typeface")?.let { b.tema.yaziTipi(it) }
            m[bolum.ad] = Bolum(dolgu, kenarlar, renk, tx?.mantik("b"), tx?.mantik("i"), aile)
        }
        return m
    }

    /** Stil tanımı dosyada yoksa PowerPoint'in varsayılanı: "Orta Stil 2 - Vurgu 1". */
    private fun varsayilanStil(): Map<String, Bolum> {
        val vurgu = b.renk.sema("accent1") ?: 0xFF4472C4.toInt()
        val acik = b.renk.sema("lt1") ?: Renk.BEYAZ
        val koyu = b.renk.sema("dk1") ?: Renk.SIYAH
        fun ton(oran: Double): Int {
            fun k(x: Int) = (x * oran + 255 * (1 - oran)).toInt()
            return Renk.argb(255, k(Renk.r(vurgu)), k(Renk.g(vurgu)), k(Renk.b(vurgu)))
        }
        val ince = Cizgi(acik, 1.0)
        val kalin = Cizgi(acik, 3.0)
        val tum = mapOf("left" to ince, "right" to ince, "top" to ince, "bottom" to ince, "insideH" to ince, "insideV" to ince)
        return mapOf(
            "wholeTbl" to Bolum(Dolgu.Duz(ton(0.2)), tum, koyu),
            "band1H" to Bolum(Dolgu.Duz(ton(0.4))),
            "band1V" to Bolum(Dolgu.Duz(ton(0.4))),
            "firstRow" to Bolum(Dolgu.Duz(vurgu), mapOf("bottom" to kalin), acik, true),
            "lastRow" to Bolum(Dolgu.Duz(vurgu), mapOf("top" to kalin), acik, true),
            "firstCol" to Bolum(Dolgu.Duz(vurgu), emptyMap(), acik, true),
            "lastCol" to Bolum(Dolgu.Duz(vurgu), emptyMap(), acik, true),
        )
    }
}
