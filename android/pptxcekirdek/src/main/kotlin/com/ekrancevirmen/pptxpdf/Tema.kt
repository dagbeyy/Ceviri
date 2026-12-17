package com.ekrancevirmen.pptxpdf

import org.w3c.dom.Element

/** theme1.xml: renk şeması, yazı tipleri ve stil matrisi. */
class Tema(kok: Element?) {
    val renkler: Map<String, Int>
    val baslikYazisi: String
    val govdeYazisi: String
    val dolguStilleri: List<Element>
    val cizgiStilleri: List<Element>
    val arkaplanStilleri: List<Element>

    init {
        val ogeler = kok?.cocuk("themeElements")
        val r = HashMap<String, Int>()
        ogeler?.cocuk("clrScheme")?.cocuklar()?.forEach { c ->
            Renk.renkOgesi(c)?.let { e -> Renk.coz(e, { null })?.let { r[c.ad] = it } }
        }
        // Eksikse Office varsayılanları
        val varsayilan = mapOf(
            "dk1" to 0x000000, "lt1" to 0xFFFFFF, "dk2" to 0x44546A, "lt2" to 0xE7E6E6,
            "accent1" to 0x4472C4, "accent2" to 0xED7D31, "accent3" to 0xA5A5A5, "accent4" to 0xFFC000,
            "accent5" to 0x5B9BD5, "accent6" to 0x70AD47, "hlink" to 0x0563C1, "folHlink" to 0x954F72,
        )
        for ((k, v) in varsayilan) if (k !in r) r[k] = v or 0xFF000000.toInt()
        renkler = r

        val yazi = ogeler?.cocuk("fontScheme")
        baslikYazisi = yazi?.yol("majorFont", "latin")?.nitelik("typeface")?.takeIf { it.isNotBlank() } ?: "Calibri Light"
        govdeYazisi = yazi?.yol("minorFont", "latin")?.nitelik("typeface")?.takeIf { it.isNotBlank() } ?: "Calibri"

        val fmt = ogeler?.cocuk("fmtScheme")
        dolguStilleri = fmt?.cocuk("fillStyleLst")?.cocuklar() ?: emptyList()
        cizgiStilleri = fmt?.cocuk("lnStyleLst")?.cocuklar() ?: emptyList()
        arkaplanStilleri = fmt?.cocuk("bgFillStyleLst")?.cocuklar() ?: emptyList()
    }

    /** "+mj-lt" / "+mn-lt" gibi tema yazı tipi göndermelerini çözer. */
    fun yaziTipi(ad: String?): String? = when {
        ad == null || ad.isBlank() -> null
        ad.startsWith("+mj") -> baslikYazisi
        ad.startsWith("+mn") -> govdeYazisi
        else -> ad
    }
}

/** Renk eşlemesi (bg1 -> lt1 gibi) ile tema renklerini birleştirir. */
class RenkCozucu(private val tema: Tema, private val esleme: Map<String, String>) {
    fun sema(ad: String): Int? {
        val hedef = esleme[ad] ?: when (ad) {
            "bg1" -> "lt1"; "tx1" -> "dk1"; "bg2" -> "lt2"; "tx2" -> "dk2"; else -> ad
        }
        return tema.renkler[hedef]
    }

    fun coz(e: Element?, phClr: Int? = null): Int? = e?.let { Renk.coz(it, ::sema, phClr) }

    /** Kap öğesinin (solidFill, buClr…) içindeki rengi çözer. */
    fun kaptan(kap: Element?, phClr: Int? = null): Int? = kap?.let { Renk.renkOgesi(it) }?.let { coz(it, phClr) }

    companion object {
        fun esleme(e: Element?): Map<String, String> {
            if (e == null) return emptyMap()
            val m = HashMap<String, String>()
            val ns = e.attributes
            for (i in 0 until ns.length) {
                val a = ns.item(i)
                m[a.localName ?: a.nodeName] = a.nodeValue
            }
            return m
        }
    }
}
