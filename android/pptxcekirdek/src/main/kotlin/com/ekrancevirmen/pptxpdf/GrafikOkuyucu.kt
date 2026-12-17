package com.ekrancevirmen.pptxpdf

import com.ekrancevirmen.pptxpdf.PptxOkuyucu.XmlParcasi
import com.ekrancevirmen.pptxpdf.SlaytBaglami.Companion.DOLGU_YOK
import org.w3c.dom.Element

/** chartN.xml'deki önbelleğe alınmış verilerden basit bir grafik modeli çıkarır. */
class GrafikOkuyucu(private val b: SlaytBaglami, private val p: XmlParcasi) {

    fun oku(d: Donusum): GrafikOge? {
        val uzay = p.kok
        val grafik = uzay.cocuk("chart") ?: return null
        val alan = grafik.cocuk("plotArea") ?: return null
        val turOgesi = alan.cocuklar().firstOrNull { it.ad.endsWith("Chart") } ?: return null
        val yatay = turOgesi.cocuk("barDir")?.nitelik("val") == "bar"
        val tur = when (turOgesi.ad) {
            "barChart", "bar3DChart" -> if (yatay) GrafikTuru.CUBUK else GrafikTuru.SUTUN
            "lineChart", "line3DChart", "stockChart", "radarChart" -> GrafikTuru.CIZGI
            "areaChart", "area3DChart" -> GrafikTuru.ALAN
            "pieChart", "pie3DChart", "ofPieChart" -> GrafikTuru.PASTA
            "doughnutChart" -> GrafikTuru.HALKA
            "scatterChart", "bubbleChart" -> GrafikTuru.NOKTA
            else -> return null
        }
        val yigin = turOgesi.cocuk("grouping")?.nitelik("val") ?: "clustered"
        val renkCesitli = turOgesi.cocuk("varyColors")?.mantik("val") == true

        val serOgeleri = turOgesi.cocuklar("ser")
        var kategoriler: List<String> = emptyList()
        val seriler = serOgeleri.mapIndexed { i, s ->
            val ad = s.cocuk("tx")?.let { metinler(it).firstOrNull() } ?: "Seri ${i + 1}"
            val cat = s.cocuk("cat") ?: s.cocuk("xVal")
            if (kategoriler.isEmpty() && cat != null) kategoriler = metinler(cat)
            val degerler = (s.cocuk("val") ?: s.cocuk("yVal"))?.let { sayilar(it) } ?: emptyList()
            val renk = s.cocuk("spPr")?.let { seriRengi(it) } ?: vurgu(i)
            val noktalar = HashMap<Int, Int>()
            s.cocuklar("dPt").forEach { dp ->
                val idx = dp.cocuk("idx")?.sayi("val")?.toInt() ?: return@forEach
                dp.cocuk("spPr")?.let { seriRengi(it) }?.let { noktalar[idx] = it }
            }
            if ((tur == GrafikTuru.PASTA || tur == GrafikTuru.HALKA) || renkCesitli && serOgeleri.size == 1) {
                for (k in degerler.indices) if (k !in noktalar) noktalar[k] = vurgu(k)
            }
            Seri(ad, degerler, renk, noktalar, s.cocuk("smooth")?.mantik("val") == true)
        }
        if (kategoriler.isEmpty()) {
            val n = seriler.maxOfOrNull { it.degerler.size } ?: 0
            kategoriler = (1..n).map { it.toString() }
        }

        val baslikOgesi = grafik.cocuk("title")
        val otomatikSilindi = grafik.cocuk("autoTitleDeleted")?.mantik("val") == true
        val baslik = when {
            baslikOgesi != null -> baslikOgesi.cocuk("tx")?.let { metinler(it).joinToString("") }
                ?: if (seriler.size == 1) seriler[0].ad else null
            !otomatikSilindi && seriler.size == 1 && (tur == GrafikTuru.PASTA || tur == GrafikTuru.HALKA) -> seriler[0].ad
            else -> null
        }
        val gosterge = grafik.cocuk("legend")?.let { it.cocuk("legendPos")?.nitelik("val") ?: "r" }
        val etiket = turOgesi.cocuk("dLbls") ?: serOgeleri.firstOrNull()?.cocuk("dLbls")
        val degerAx = alan.cocuklar("valAx").firstOrNull()

        val txPr = uzay.cocuk("txPr")
        val defRPr = txPr?.bul("defRPr")
        val yaziRengi = defRPr?.cocuk("solidFill")?.let { b.renk.kaptan(it) }
            ?: b.renk.sema("tx1")?.let { Renk.argb(255, (Renk.r(it) + 89 * 2) / 3, (Renk.g(it) + 89 * 2) / 3, (Renk.b(it) + 89 * 2) / 3) }
            ?: 0xFF595959.toInt()
        val uzaySpPr = uzay.cocuk("spPr")

        return GrafikOge(
            d, tur, yigin, kategoriler, seriler, baslik, gosterge,
            etiket?.cocuk("showVal")?.mantik("val") == true,
            etiket?.cocuk("showPercent")?.mantik("val") == true,
            degerAx?.cocuk("majorGridlines") != null,
            degerAx?.cocuk("numFmt")?.nitelik("formatCode"),
            (defRPr?.sayi("sz") ?: 1000.0) / 100,
            yaziRengi,
            uzaySpPr?.let { b.dolgu(it, p) }?.takeIf { it !== DOLGU_YOK },
            b.cizgi(uzaySpPr?.cocuk("ln"), null),
            b.tema.yaziTipi(defRPr?.cocuk("latin")?.nitelik("typeface")) ?: b.tema.govdeYazisi,
        )
    }

    private fun vurgu(i: Int): Int {
        val temel = b.renk.sema("accent${i % 6 + 1}") ?: Renk.SIYAH
        val tur = i / 6
        if (tur == 0) return temel
        // Altıdan fazla seride Office, tonu koyulaştırıp açar
        val hsl = Renk.rgbdenHsl(temel)
        hsl[2] = (hsl[2] * if (tur % 2 == 1) 0.6 else 1.4).coerceIn(0.0, 1.0)
        return Renk.hsldenRgb(hsl[0], hsl[1], hsl[2], 255)
    }

    private fun seriRengi(spPr: Element): Int? {
        val d = b.dolgu(spPr, p)
        return when (d) {
            is Dolgu.Duz -> if (d === DOLGU_YOK) null else d.renk
            is Dolgu.Gradyan -> d.duraklar.first().second
            else -> spPr.cocuk("ln")?.cocuk("solidFill")?.let { b.renk.kaptan(it) }
        }
    }

    private fun noktalar(kap: Element): List<Pair<Int, String>> {
        val cache = kap.bul("strCache") ?: kap.bul("numCache") ?: kap.bul("strLit") ?: kap.bul("numLit")
        cache?.let { c ->
            return c.cocuklar("pt").map { (it.sayi("idx")?.toInt() ?: 0) to (it.cocuk("v")?.textContent ?: "") }
        }
        kap.bul("rich")?.let { r -> return listOf(0 to r.cocuklar("p").joinToString(" ") { p -> p.cocuklar("r").joinToString("") { it.cocuk("t")?.textContent ?: "" } }) }
        kap.cocuk("v")?.let { return listOf(0 to it.textContent) }
        return emptyList()
    }

    private fun metinler(kap: Element): List<String> {
        val n = noktalar(kap)
        if (n.isEmpty()) return emptyList()
        val boyut = (kap.bul("ptCount")?.sayi("val")?.toInt() ?: (n.maxOf { it.first } + 1))
        val l = MutableList(boyut) { "" }
        for ((i, v) in n) if (i in l.indices) l[i] = v
        return l
    }

    private fun sayilar(kap: Element): List<Double?> {
        val n = noktalar(kap)
        val boyut = (kap.bul("ptCount")?.sayi("val")?.toInt() ?: ((n.maxOfOrNull { it.first } ?: -1) + 1))
        val l = MutableList<Double?>(boyut) { null }
        for ((i, v) in n) if (i in l.indices) l[i] = v.toDoubleOrNull()
        return l
    }
}
