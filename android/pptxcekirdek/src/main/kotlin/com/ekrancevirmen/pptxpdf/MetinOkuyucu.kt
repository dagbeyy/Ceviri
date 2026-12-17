package com.ekrancevirmen.pptxpdf

import com.ekrancevirmen.pptxpdf.PptxOkuyucu.Companion.EMU
import com.ekrancevirmen.pptxpdf.PptxOkuyucu.XmlParcasi
import com.ekrancevirmen.pptxpdf.SlaytBaglami.Companion.emu
import com.ekrancevirmen.pptxpdf.SlaytBaglami.Companion.oran
import org.w3c.dom.Element
import java.util.Locale

/**
 * Metin stili katmanı. Yazı özellikleri öncelik sırasıyla katmanlarda aranır:
 * şeklin lstStyle'ı, tema yazı göndermesi, düzen/asıl yer tutucu, asıl slayt metin stilleri, sunum varsayılanı.
 */
class Katman(
    val liste: Element? = null,
    val renk: Int? = null,
    val aile: String? = null,
    val kalin: Boolean? = null,
    val italik: Boolean? = null,
) {
    fun ppr(seviye: Int): Element? = liste?.cocuk("lvl${seviye + 1}pPr")
}

class MetinOkuyucu(private val b: SlaytBaglami) {

    /** Bir şeklin (sp) metni. */
    fun govde(txBody: Element, zincir: List<Element>, ph: SlaytBaglami.YerTutucu?, stil: Element?, p: XmlParcasi): MetinGovdesi {
        val katmanlar = ArrayList<Katman>()
        katmanlar.add(Katman(txBody.cocuk("lstStyle")))
        stil?.cocuk("fontRef")?.let { fr ->
            katmanlar.add(Katman(
                renk = b.renk.kaptan(fr),
                aile = when (fr.nitelik("idx")) { "major" -> b.tema.baslikYazisi; "minor" -> b.tema.govdeYazisi; else -> null },
            ))
        }
        for (z in zincir.drop(1)) katmanlar.add(Katman(z.cocuk("txBody")?.cocuk("lstStyle")))
        val txStyles = b.asil?.kok?.cocuk("txStyles")
        val anaStil = when {
            ph == null -> "otherStyle"
            ph.anaTur == "title" -> "titleStyle"
            ph.anaTur == "body" -> "bodyStyle"
            else -> "otherStyle"
        }
        katmanlar.add(Katman(txStyles?.cocuk(anaStil)))
        katmanlar.add(Katman(b.okuyucu.varsayilanMetinStili))

        val bodyPrZinciri = zincir.mapNotNull { it.cocuk("txBody")?.cocuk("bodyPr") }
        return govde(txBody, bodyPrZinciri, katmanlar, p, null)
    }

    class IcBosluk(val sol: Double, val ust: Double, val sag: Double, val alt: Double, val hiza: DikeyHiza?)

    fun govde(txBody: Element, bodyPrZinciri: List<Element>, katmanlar: List<Katman>, p: XmlParcasi, ic: IcBosluk?): MetinGovdesi {
        fun bp(ad: String): String? = bodyPrZinciri.firstNotNullOfOrNull { it.nitelik(ad) }
        fun ins(ad: String, v: Double) = bp(ad)?.toDoubleOrNull()?.div(EMU) ?: v
        val sigdirma = bodyPrZinciri.firstNotNullOfOrNull { e ->
            e.cocuklar().firstOrNull { it.ad in setOf("noAutofit", "normAutofit", "spAutoFit") }
        }
        val norm = sigdirma?.takeIf { it.ad == "normAutofit" }

        val paragraflar = ArrayList<Paragraf>()
        val sayaclar = IntArray(10)
        for (pe in txBody.cocuklar("p")) {
            val par = paragraf(pe, katmanlar, p, sayaclar)
            paragraflar.add(par)
        }

        val dikey = when (bp("vert")) {
            "vert", "eaVert", "wordArtVertRtl" -> 90
            "vert270" -> 270
            else -> 0
        }
        return MetinGovdesi(
            paragraflar,
            ic?.sol ?: ins("lIns", 7.2), ic?.ust ?: ins("tIns", 3.6),
            ic?.sag ?: ins("rIns", 7.2), ic?.alt ?: ins("bIns", 3.6),
            ic?.hiza ?: when (bp("anchor")) { "ctr" -> DikeyHiza.ORTA; "b" -> DikeyHiza.ALT; else -> DikeyHiza.UST },
            bp("wrap") != "none",
            oran(norm?.nitelik("fontScale")) ?: 1.0,
            oran(norm?.nitelik("lnSpcReduction")) ?: 0.0,
            norm != null,
            dikey,
            bp("anchorCtr").let { it == "1" || it == "true" },
        )
    }

    private fun <T> pBul(pPr: Element?, katmanlar: List<Katman>, sv: Int, f: (Element) -> T?): T? {
        pPr?.let(f)?.let { return it }
        for (k in katmanlar) k.ppr(sv)?.let(f)?.let { return it }
        return null
    }

    private fun paragraf(pe: Element, katmanlar: List<Katman>, p: XmlParcasi, sayaclar: IntArray): Paragraf {
        val pPr = pe.cocuk("pPr")
        val sv = (pPr?.sayi("lvl")?.toInt() ?: 0).coerceIn(0, 8)

        val parcalar = ArrayList<Parca>()
        for (c in pe.cocuklar()) when (c.ad) {
            "r", "fld" -> {
                var t = c.cocuk("t")?.textContent ?: ""
                if (c.ad == "fld" && c.nitelik("type") == "slidenum") t = b.slaytNo.toString()
                val stil = yaziStili(c.cocuk("rPr"), pPr, katmanlar, sv)
                if (t.isNotEmpty()) parcalar.add(Parca(buyukHarf(t, c.cocuk("rPr"), pPr, katmanlar, sv), stil))
            }
            "br" -> parcalar.add(Parca("\n", yaziStili(c.cocuk("rPr"), pPr, katmanlar, sv)))
        }
        val bosStil = yaziStili(pe.cocuk("endParaRPr"), pPr, katmanlar, sv)

        fun aralik(ad: String): Aralik? = pBul(pPr, katmanlar, sv) { it.cocuk(ad) }?.let { a ->
            a.cocuk("spcPct")?.let { return@let Aralik(yuzde = oran(it.nitelik("val")) ?: 1.0) }
            a.cocuk("spcPts")?.let { return@let Aralik(punto = (it.sayi("val") ?: 0.0) / 100) }
            null
        }

        val hiza = when (pBul(pPr, katmanlar, sv) { it.nitelik("algn") }) {
            "ctr" -> YatayHiza.ORTA
            "r" -> YatayHiza.SAG
            "just", "dist", "justLow", "thaiDist" -> YatayHiza.IKI_YANA
            else -> YatayHiza.SOL
        }
        val solGirinti = pBul(pPr, katmanlar, sv) { it.sayi("marL") }?.div(EMU) ?: 0.0
        val ilkSatir = pBul(pPr, katmanlar, sv) { it.sayi("indent") }?.div(EMU) ?: 0.0
        val sekme = pBul(pPr, katmanlar, sv) { it.sayi("defTabSz") }?.div(EMU) ?: 72.0
        val sekmeler = pBul(pPr, katmanlar, sv) { it.cocuk("tabLst") }?.cocuklar("tab")
            ?.mapNotNull { emu(it, "pos") }?.sorted() ?: emptyList()

        // Madde işareti
        val ilkStil = parcalar.firstOrNull { it.metin != "\n" }?.stil ?: bosStil
        val maddeOgesi = pBul(pPr, katmanlar, sv) { e ->
            e.cocuklar().firstOrNull { it.ad in setOf("buNone", "buChar", "buAutoNum", "buBlip") }
        }
        for (i in sv + 1 until sayaclar.size) sayaclar[i] = 0
        val bos = parcalar.isEmpty()
        val madde: Madde? = if (bos || maddeOgesi == null || maddeOgesi.ad == "buNone") {
            if (!bos) sayaclar[sv] = 0
            null
        } else {
            val boyutOrani = pBul(pPr, katmanlar, sv) { it.cocuk("buSzPct") }?.let { oran(it.nitelik("val")) }
            val boyutPt = pBul(pPr, katmanlar, sv) { it.cocuk("buSzPts") }?.sayi("val")?.div(100)
            val bRenk = pBul(pPr, katmanlar, sv) { it.cocuk("buClr") }?.let { b.renk.kaptan(it) }
            val bYazi = pBul(pPr, katmanlar, sv) { it.cocuk("buFont") }?.nitelik("typeface")
            var stil = ilkStil.copy(
                boyut = boyutPt ?: (ilkStil.boyut * (boyutOrani ?: 1.0)),
                renk = bRenk ?: ilkStil.renk,
                altiCizili = false, ustuCizili = false, taban = 0.0, vurgu = null,
            )
            when (maddeOgesi.ad) {
                "buChar" -> {
                    val (k, sembol) = maddeKarakteri(maddeOgesi.nitelik("char") ?: "•", bYazi)
                    if (!sembol && bYazi != null) stil = stil.copy(aile = b.tema.yaziTipi(bYazi) ?: stil.aile)
                    stil = stil.copy(kalin = false, italik = false)
                    Madde(k, stil)
                }
                "buAutoNum" -> {
                    val bas = maddeOgesi.sayi("startAt")?.toInt() ?: 1
                    val n = bas + sayaclar[sv]
                    sayaclar[sv]++
                    Madde(numara(maddeOgesi.nitelik("type") ?: "arabicPeriod", n), stil)
                }
                "buBlip" -> {
                    val r = maddeOgesi.cocuk("blip")?.iliski("embed")?.let { b.okuyucu.resim(p, it) }
                    Madde("•", stil, r)
                }
                else -> null
            }
        }

        return Paragraf(
            parcalar, hiza, solGirinti, ilkSatir,
            aralik("lnSpc") ?: Aralik(yuzde = 1.0),
            aralik("spcBef") ?: Aralik(punto = 0.0),
            aralik("spcAft") ?: Aralik(punto = 0.0),
            madde, bosStil, sekmeler, sekme,
        )
    }

    private fun <T> rBul(rPr: Element?, pPr: Element?, katmanlar: List<Katman>, sv: Int,
                         ozel: (Katman) -> T? = { null }, f: (Element) -> T?): T? {
        rPr?.let(f)?.let { return it }
        pPr?.cocuk("defRPr")?.let(f)?.let { return it }
        for (k in katmanlar) {
            ozel(k)?.let { return it }
            k.ppr(sv)?.cocuk("defRPr")?.let(f)?.let { return it }
        }
        return null
    }

    private fun buyukHarf(t: String, rPr: Element?, pPr: Element?, katmanlar: List<Katman>, sv: Int): String {
        val cap = rBul(rPr, pPr, katmanlar, sv) { it.nitelik("cap") }
        if (cap != "all" && cap != "small") return t
        val dil = rBul(rPr, pPr, katmanlar, sv) { it.nitelik("lang") }
        val yerel = dil?.let { Locale.forLanguageTag(it) } ?: Locale.ROOT
        return t.uppercase(yerel)
    }

    fun yaziStili(rPr: Element?, pPr: Element?, katmanlar: List<Katman>, sv: Int): YaziStili {
        val boyut = rBul(rPr, pPr, katmanlar, sv) { it.sayi("sz") }?.div(100) ?: 18.0
        val kalin = rBul(rPr, pPr, katmanlar, sv, { it.kalin }) { it.mantik("b") } ?: false
        val italik = rBul(rPr, pPr, katmanlar, sv, { it.italik }) { it.mantik("i") } ?: false
        val alti = rBul(rPr, pPr, katmanlar, sv) { it.nitelik("u") }
        val ustu = rBul(rPr, pPr, katmanlar, sv) { it.nitelik("strike") }
        val taban = rBul(rPr, pPr, katmanlar, sv) { it.nitelik("baseline") }?.let { oran(it) } ?: 0.0
        val aralik = rBul(rPr, pPr, katmanlar, sv) { it.sayi("spc") }?.div(100) ?: 0.0

        val aile = rBul(rPr, pPr, katmanlar, sv, { it.aile }) { e ->
            b.tema.yaziTipi(e.cocuk("latin")?.nitelik("typeface"))
        } ?: b.tema.govdeYazisi

        val baglanti = rPr?.cocuk("hlinkClick") != null
        var renk = rBul(rPr, pPr, katmanlar, sv, { it.renk }) { e ->
            e.cocuk("solidFill")?.let { b.renk.kaptan(it) }
                ?: e.cocuk("gradFill")?.cocuk("gsLst")?.cocuk("gs")?.let { b.renk.kaptan(it) }
                ?: e.cocuk("noFill")?.let { 0 }
        } ?: b.renk.sema("tx1") ?: Renk.SIYAH
        if (baglanti && rPr?.cocuk("solidFill") == null) renk = b.renk.sema("hlink") ?: renk
        val vurgu = rPr?.cocuk("highlight")?.let { b.renk.kaptan(it) }

        return YaziStili(
            boyut = boyut,
            aile = aile,
            kalin = kalin,
            italik = italik,
            altiCizili = (alti != null && alti != "none") || (baglanti && alti == null),
            ustuCizili = ustu != null && ustu != "noStrike",
            renk = renk,
            harfAraligi = aralik,
            taban = taban,
            vurgu = vurgu,
        )
    }

    companion object {
        /** Wingdings/Symbol yazı tipindeki madde karakterlerini Unicode karşılığına çevirir. */
        fun maddeKarakteri(c: String, yazi: String?): Pair<String, Boolean> {
            if (c.isEmpty()) return "•" to false
            var k = c[0].code
            if (k in 0xF000..0xF0FF) k -= 0xF000
            val y = yazi?.lowercase() ?: ""
            if (y.startsWith("wingdings")) {
                val m = when (k) {
                    0x6C -> "●"; 0x6E -> "■"; 0x71 -> "❑"; 0x75 -> "◆"; 0x76 -> "❖"; 0xA7 -> "▪"
                    0xD8 -> "➢"; 0xFC -> "✓"; 0xFB -> "✗"; 0xE0 -> "➔"; 0xE8 -> "➔"; 0xF0 -> "⇨"
                    0x9F -> "•"; 0xA8 -> "◻"; 0x6F -> "□"; 0x70 -> "◼"; 0xAA -> "✦"; 0x77 -> "⬥"
                    0x4A -> "☺"; 0x46 -> "☞"; 0xD7 -> "➢"; 0xE2 -> "➔"
                    else -> "•"
                }
                return m to true
            }
            if (y == "symbol") {
                return (when (k) { 0xB7 -> "•"; 0xAE -> "→"; 0xDE -> "⇒"; 0xD8 -> "¬"; else -> "•" }) to true
            }
            if (c[0].code in 0xF000..0xF0FF) return "•" to true
            return c to false
        }

        fun numara(tur: String, n: Int): String {
            val govde = when {
                tur.startsWith("romanUc") -> roma(n)
                tur.startsWith("romanLc") -> roma(n).lowercase()
                tur.startsWith("alphaUc") -> harf(n)
                tur.startsWith("alphaLc") -> harf(n).lowercase()
                tur.startsWith("circleNum") -> if (n in 1..20) (0x2460 + n - 1).toChar().toString() else n.toString()
                else -> n.toString()
            }
            return when {
                tur.endsWith("ParenBoth") -> "($govde)"
                tur.endsWith("ParenR") -> "$govde)"
                tur.endsWith("Period") -> "$govde."
                tur.endsWith("Minus") -> "- $govde -"
                else -> govde
            }
        }

        private fun roma(n0: Int): String {
            var n = n0.coerceIn(1, 3999)
            val d = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
                50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
            val s = StringBuilder()
            for ((v, h) in d) while (n >= v) { s.append(h); n -= v }
            return s.toString()
        }

        private fun harf(n0: Int): String {
            val n = n0.coerceAtLeast(1)
            val tekrar = (n - 1) / 26 + 1
            return ('A' + (n - 1) % 26).toString().repeat(tekrar)
        }
    }
}
