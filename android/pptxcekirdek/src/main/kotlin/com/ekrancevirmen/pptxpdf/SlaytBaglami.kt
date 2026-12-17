package com.ekrancevirmen.pptxpdf

import com.ekrancevirmen.pptxpdf.PptxOkuyucu.Companion.EMU
import com.ekrancevirmen.pptxpdf.PptxOkuyucu.XmlParcasi
import org.w3c.dom.Element

/** Tek bir slaytı okurken gereken her şey: tema, renk eşlemesi, düzen ve asıl slayt. */
class SlaytBaglami(
    val okuyucu: PptxOkuyucu,
    val tema: Tema,
    val renk: RenkCozucu,
    val slaytNo: Int,
    val slayt: XmlParcasi,
    val duzen: XmlParcasi?,
    val asil: XmlParcasi?,
) {
    enum class Seviye { SLAYT, DUZEN, ASIL }

    class YerTutucu(val tur: String?, val idx: String?) {
        /** Asıl slayttaki karşılığını bulmak için sadeleştirilmiş tür. */
        val anaTur: String
            get() = when (tur) {
                "title", "ctrTitle" -> "title"
                "dt", "ftr", "sldNum", "hdr" -> tur
                else -> "body"
            }
    }

    companion object {
        /** "Açıkça dolgusuz" işareti (null = belirtilmemiş, kalıtımla bulunur). */
        val DOLGU_YOK = Dolgu.Duz(0)
        val CIZGI_YOK = Cizgi(0, 0.0)

        fun emu(e: Element?, ad: String): Double? = e?.sayi(ad)?.let { it / EMU }

        /** "50000" (binde yüz) ya da katı OOXML'deki "50%" biçimi. */
        fun oran(s: String?): Double? {
            if (s == null) return null
            val t = s.trim()
            return if (t.endsWith("%")) t.dropLast(1).toDoubleOrNull()?.div(100)
            else t.toDoubleOrNull()?.div(100000)
        }

        fun yerTutucu(e: Element): YerTutucu? {
            val nv = e.cocuklar().firstOrNull { it.ad.startsWith("nv") } ?: return null
            val ph = nv.yol("nvPr", "ph") ?: return null
            return YerTutucu(ph.nitelik("type"), ph.nitelik("idx"))
        }
    }

    internal val metin = MetinOkuyucu(this)
    private val phOnbellek = HashMap<String, List<Pair<YerTutucu, Element>>>()

    private fun yerTutucular(p: XmlParcasi): List<Pair<YerTutucu, Element>> = phOnbellek.getOrPut(p.ad) {
        p.kok.yol("cSld", "spTree")?.cocuklar()?.mapNotNull { e -> yerTutucu(e)?.let { it to e } } ?: emptyList()
    }

    /** Slayttaki yer tutucunun düzendeki karşılığı: önce numara (idx), sonra tür. */
    private fun duzendekiPh(ph: YerTutucu): Element? {
        val liste = duzen?.let { yerTutucular(it) } ?: return null
        if (ph.idx != null) liste.firstOrNull { it.first.idx == ph.idx }?.let { return it.second }
        if (ph.tur != null) liste.firstOrNull { it.first.tur == ph.tur }?.let { return it.second }
        return liste.firstOrNull { it.first.anaTur == ph.anaTur && ph.idx == null }?.second
    }

    /** Düzendeki (ya da slayttaki) yer tutucunun asıl slayttaki karşılığı: türe göre. */
    private fun asildakiPh(ph: YerTutucu): Element? {
        val liste = asil?.let { yerTutucular(it) } ?: return null
        return liste.firstOrNull { it.first.tur == ph.tur && ph.tur != null }?.second
            ?: liste.firstOrNull { it.first.anaTur == ph.anaTur }?.second
    }

    // ------------------------------------------------------------------ Arka plan

    /** null = bu parçada arka plan yok (bir üst seviyeye bak). */
    fun arkaplan(p: XmlParcasi): Dolgu? {
        val bg = p.kok.yol("cSld", "bg") ?: return null
        bg.cocuk("bgPr")?.let { return dolgu(it, p) ?: DOLGU_YOK }
        bg.cocuk("bgRef")?.let { return temaDolgusu(it, p) ?: DOLGU_YOK }
        return null
    }

    // ------------------------------------------------------------------ Şekil ağacı

    fun agac(p: XmlParcasi, seviye: Seviye): List<Oge> {
        val agac = p.kok.yol("cSld", "spTree") ?: return emptyList()
        return ogeler(agac, p, seviye, null)
    }

    private fun ogeler(kap: Element, p: XmlParcasi, seviye: Seviye, grupDolgusu: Dolgu?): List<Oge> {
        val sonuc = ArrayList<Oge>()
        for (e in kap.cocuklar()) {
            try {
                sonuc += oge(e, p, seviye, grupDolgusu)
            } catch (ex: Exception) {
                okuyucu.uyar("Okunamayan öğe")
            }
        }
        return sonuc
    }

    private fun oge(e: Element, p: XmlParcasi, seviye: Seviye, grupDolgusu: Dolgu?): List<Oge> {
        if (e.ad == "AlternateContent") {
            for (secenek in e.cocuklar("Choice") + e.cocuklar("Fallback")) {
                val l = ogeler(secenek, p, seviye, grupDolgusu)
                if (l.isNotEmpty()) return l
            }
            return emptyList()
        }
        if (e.ad !in setOf("sp", "pic", "cxnSp", "grpSp", "graphicFrame", "contentPart")) return emptyList()
        val nv = e.cocuklar().firstOrNull { it.ad.startsWith("nv") }
        if (nv?.cocuk("cNvPr")?.mantik("hidden") == true) return emptyList()

        val ph = yerTutucu(e)
        // Düzen ve asıl slayttaki yer tutucular ("Başlık eklemek için tıklayın") çizilmez
        if (ph != null && seviye != Seviye.SLAYT) return emptyList()

        // Kalıtım zinciri: slayttaki öğe -> düzendeki karşılığı -> asıl slayttaki karşılığı
        val zincir = ArrayList<Element>().apply { add(e) }
        if (ph != null) {
            val d = duzendekiPh(ph)
            d?.let { zincir.add(it) }
            val asilPh = asildakiPh(d?.let { yerTutucu(it) }?.let { YerTutucu(it.tur ?: ph.tur, it.idx) } ?: ph)
            asilPh?.let { zincir.add(it) }
        }

        return when (e.ad) {
            "grpSp" -> listOfNotNull(grup(e, p, seviye, grupDolgusu))
            "graphicFrame" -> listOfNotNull(cerceve(e, p, zincir))
            "pic" -> listOfNotNull(resimOgesi(e, p, zincir))
            "contentPart" -> { okuyucu.uyar("Mürekkep çizimi"); emptyList() }
            else -> listOfNotNull(sekil(e, p, zincir, ph, grupDolgusu))
        }
    }

    private fun donusum(xfrm: Element?): Donusum? {
        xfrm ?: return null
        val off = xfrm.cocuk("off"); val ext = xfrm.cocuk("ext")
        if (off == null && ext == null) return null
        return Donusum(
            Kutu(emu(off, "x") ?: 0.0, emu(off, "y") ?: 0.0, emu(ext, "cx") ?: 0.0, emu(ext, "cy") ?: 0.0),
            (xfrm.sayi("rot") ?: 0.0) / 60000.0,
            xfrm.mantik("flipH") == true,
            xfrm.mantik("flipV") == true,
        )
    }

    private fun spPr(e: Element) = e.cocuk("spPr")

    private fun zincirDonusumu(zincir: List<Element>): Donusum? =
        zincir.firstNotNullOfOrNull { z -> donusum(spPr(z)?.cocuk("xfrm") ?: z.cocuk("xfrm")) }

    private fun geometri(zincir: List<Element>): Geometri {
        for (z in zincir) {
            val s = spPr(z) ?: continue
            s.cocuk("prstGeom")?.let { g ->
                val ayarlar = g.cocuk("avLst")?.cocuklar("gd")?.associate {
                    (it.nitelik("name") ?: "") to (it.nitelik("fmla") ?: "val 0")
                } ?: emptyMap()
                return Geometri.Hazir(g.nitelik("prst") ?: "rect", ayarlar)
            }
            s.cocuk("custGeom")?.let { return Geometri.Ozel(it) }
        }
        return Geometri.Hazir("rect", emptyMap())
    }

    private fun stil(zincir: List<Element>): Element? = zincir.firstNotNullOfOrNull { it.cocuk("style") }

    /** Dolgu: önce kendi spPr'si, sonra kalıtım, en son tema stil göndermesi (fillRef). */
    private fun sekilDolgusu(zincir: List<Element>, p: XmlParcasi, grupDolgusu: Dolgu?): Dolgu? {
        for (z in zincir) spPr(z)?.let { dolgu(it, p, grupDolgusu = grupDolgusu) }?.let { return it.gercek() }
        return stil(zincir)?.cocuk("fillRef")?.let { temaDolgusu(it, p) }?.gercek()
    }

    private fun sekilCizgisi(zincir: List<Element>): Cizgi? {
        val ln = zincir.firstNotNullOfOrNull { spPr(it)?.cocuk("ln") }
        return cizgi(ln, stil(zincir)?.cocuk("lnRef"))
    }

    private fun Dolgu.gercek(): Dolgu? = if (this === DOLGU_YOK) null else this

    private fun sekil(e: Element, p: XmlParcasi, zincir: List<Element>, ph: YerTutucu?, grupDolgusu: Dolgu?): Oge? {
        val d = zincirDonusumu(zincir) ?: return null
        val dolgu = sekilDolgusu(zincir, p, grupDolgusu)
        val cizgi = sekilCizgisi(zincir)
        val metin = e.cocuk("txBody")?.let { metin.govde(it, zincir, ph, stil(zincir), p) }
        // SmartArt çizimlerinde metin kutusu ayrı verilir
        val metinKutusu = donusum(e.cocuk("txXfrm"))?.kutu?.let {
            Kutu(it.x - d.kutu.x, it.y - d.kutu.y, it.g, it.h)
        }
        if (dolgu == null && cizgi == null && (metin == null || metin.paragraflar.all { it.parcalar.isEmpty() })) return null
        return SekilOge(d, geometri(zincir), dolgu, cizgi, metin, metinKutusu)
    }

    private fun resimOgesi(e: Element, p: XmlParcasi, zincir: List<Element>): Oge? {
        val d = zincirDonusumu(zincir) ?: return null
        val blipFill = e.cocuk("blipFill")
        val dolgu = blipFill?.let { resimDolgusu(it, p) }
        val cizgi = sekilCizgisi(zincir)
        if (dolgu == null && cizgi == null) return null
        return SekilOge(d, geometri(zincir), dolgu, cizgi, null)
    }

    private fun grup(e: Element, p: XmlParcasi, seviye: Seviye, ustGrupDolgusu: Dolgu?): Oge? {
        val gp = e.cocuk("grpSpPr")
        val xfrm = gp?.cocuk("xfrm")
        val d = donusum(xfrm) ?: Donusum(Kutu(0.0, 0.0, 0.0, 0.0))
        val chOff = xfrm?.cocuk("chOff"); val chExt = xfrm?.cocuk("chExt")
        val cocukKutu = Kutu(emu(chOff, "x") ?: d.kutu.x, emu(chOff, "y") ?: d.kutu.y,
            emu(chExt, "cx") ?: d.kutu.g, emu(chExt, "cy") ?: d.kutu.h)
        val grupDolgusu = gp?.let { dolgu(it, p, grupDolgusu = ustGrupDolgusu) } ?: ustGrupDolgusu
        val ic = ogeler(e, p, seviye, grupDolgusu)
        if (ic.isEmpty()) return null
        return GrupOge(d, cocukKutu, ic)
    }

    private fun cerceve(e: Element, p: XmlParcasi, zincir: List<Element>): Oge? {
        val d = zincirDonusumu(zincir) ?: return null
        val veri = e.yol("graphic", "graphicData") ?: return null
        val uri = veri.nitelik("uri") ?: ""
        return when {
            uri.endsWith("/table") -> veri.cocuk("tbl")?.let { TabloOkuyucu(this, p).tablo(it, d) }
            uri.endsWith("/diagram") -> smartArt(veri, p, d)
            uri.endsWith("/chart") -> {
                val parca = veri.cocuk("chart")?.iliski("id")?.let { p.hedef(it) }
                val grafik = parca?.let { okuyucu.parca(it) }?.let { GrafikOkuyucu(this, it).oku(d) }
                if (grafik == null) okuyucu.uyar("Grafik")
                grafik
            }
            else -> {
                // OLE nesnesi vb.: içindeki önizleme resmi
                val pic = veri.bul("pic")
                val dolgu = pic?.cocuk("blipFill")?.let { resimDolgusu(it, p) }
                if (dolgu == null) { okuyucu.uyar("Gömülü nesne"); null }
                else SekilOge(d, Geometri.Hazir("rect", emptyMap()), dolgu, null, null)
            }
        }
    }

    /** SmartArt: PowerPoint'in kaydettiği hazır çizim (drawing) parçası kullanılır. */
    private fun smartArt(veri: Element, p: XmlParcasi, d: Donusum): Oge? {
        val relIds = veri.cocuk("relIds") ?: return null
        val veriParcasi = p.hedef(relIds.iliski("dm"))?.let { okuyucu.parca(it) }
        val cizimAdi = veriParcasi?.kok?.bul("dataModelExt")?.nitelik("relId")?.let { p.hedef(it) }
            ?: p.iliskiler.values.firstOrNull { it.tur.endsWith("/diagramDrawing") }?.hedef
        val cizim = cizimAdi?.let { okuyucu.parca(it) }
        val agac = cizim?.kok?.cocuk("spTree")
        if (cizim == null || agac == null) { okuyucu.uyar("SmartArt"); return null }
        val ic = ogeler(agac, cizim, Seviye.SLAYT, null)
        if (ic.isEmpty()) return null
        return GrupOge(d, Kutu(0.0, 0.0, d.kutu.g, d.kutu.h), ic)
    }

    // ------------------------------------------------------------------ Dolgu ve çizgi

    /** Kap öğesindeki dolgu. null = belirtilmemiş, DOLGU_YOK = açıkça dolgusuz. */
    fun dolgu(kap: Element, p: XmlParcasi, phClr: Int? = null, grupDolgusu: Dolgu? = null): Dolgu? {
        for (c in kap.cocuklar()) dolguOgesi(c, p, phClr, grupDolgusu)?.let { return it }
        return null
    }

    fun dolguOgesi(c: Element, p: XmlParcasi, phClr: Int? = null, grupDolgusu: Dolgu? = null): Dolgu? = when (c.ad) {
        "noFill" -> DOLGU_YOK
        "solidFill" -> renk.kaptan(c, phClr)?.let { Dolgu.Duz(it) } ?: DOLGU_YOK
        "gradFill" -> gradyan(c, phClr)
        "blipFill" -> resimDolgusu(c, p) ?: DOLGU_YOK
        "pattFill" -> {
            val on = renk.kaptan(c.cocuk("fgClr"), phClr) ?: Renk.SIYAH
            val ar = renk.kaptan(c.cocuk("bgClr"), phClr) ?: Renk.BEYAZ
            val oranStr = Regex("pct(\\d+)").find(c.nitelik("prst") ?: "")?.groupValues?.get(1)
            val t = (oranStr?.toDoubleOrNull() ?: 50.0) / 100
            Dolgu.Duz(Renk.argb(255,
                (Renk.r(on) * t + Renk.r(ar) * (1 - t)).toInt(),
                (Renk.g(on) * t + Renk.g(ar) * (1 - t)).toInt(),
                (Renk.b(on) * t + Renk.b(ar) * (1 - t)).toInt()))
        }
        "grpFill" -> grupDolgusu ?: DOLGU_YOK
        else -> null
    }

    private fun gradyan(c: Element, phClr: Int?): Dolgu? {
        val duraklar = c.cocuk("gsLst")?.cocuklar("gs")?.mapNotNull { gs ->
            val r = renk.kaptan(gs, phClr) ?: return@mapNotNull null
            (oran(gs.nitelik("pos")) ?: 0.0) to r
        }?.sortedBy { it.first } ?: return DOLGU_YOK
        if (duraklar.isEmpty()) return DOLGU_YOK
        if (duraklar.size == 1) return Dolgu.Duz(duraklar[0].second)
        val lin = c.cocuk("lin")
        val yol = c.cocuk("path")
        return Dolgu.Gradyan(duraklar, (lin?.sayi("ang") ?: 0.0) / 60000.0, lin == null && yol != null)
    }

    fun resimDolgusu(blipFill: Element, p: XmlParcasi): Dolgu.Resim? {
        val blip = blipFill.cocuk("blip") ?: return null
        val resim = okuyucu.resim(p, blip.iliski("embed")) ?: return null
        val src = blipFill.cocuk("srcRect")
        val kirpma = Kirpma(oran(src?.nitelik("l")) ?: 0.0, oran(src?.nitelik("t")) ?: 0.0,
            oran(src?.nitelik("r")) ?: 0.0, oran(src?.nitelik("b")) ?: 0.0)
        val saydamlik = blip.cocuk("alphaModFix")?.nitelik("amt")?.let { oran(it) } ?: 1.0
        return Dolgu.Resim(resim, kirpma, saydamlik, blipFill.cocuk("tile") != null)
    }

    /** fillRef / bgRef: tema stil listesinden, phClr yerine gönderme rengi konarak. */
    fun temaDolgusu(ref: Element, p: XmlParcasi): Dolgu? {
        val idx = ref.sayi("idx")?.toInt() ?: return null
        if (idx == 0) return DOLGU_YOK
        val phClr = renk.kaptan(ref)
        val oge = if (idx >= 1001) tema.arkaplanStilleri.getOrNull(idx - 1001)
        else tema.dolguStilleri.getOrNull(idx - 1)
        return oge?.let { dolguOgesi(it, p, phClr) } ?: phClr?.let { Dolgu.Duz(it) }
    }

    fun cizgi(ln: Element?, lnRef: Element?): Cizgi? {
        val idx = lnRef?.sayi("idx")?.toInt() ?: 0
        val phClr = lnRef?.let { renk.kaptan(it) }
        val temaLn = if (idx > 0) tema.cizgiStilleri.getOrNull(idx - 1) else null
        if (ln == null && temaLn == null) return null
        if (ln?.cocuk("noFill") != null) return null

        fun lnRengi(l: Element?, ph: Int?): Int? {
            l ?: return null
            l.cocuk("solidFill")?.let { return renk.kaptan(it, ph) }
            l.cocuk("gradFill")?.cocuk("gsLst")?.cocuk("gs")?.let { return renk.kaptan(it, ph) }
            return null
        }
        val r = lnRengi(ln, phClr) ?: (if (temaLn?.cocuk("noFill") != null) null else lnRengi(temaLn, phClr))
            ?: return null
        val kalinlik = (ln?.sayi("w") ?: temaLn?.sayi("w") ?: 9525.0) / EMU
        val kesik = (ln?.cocuk("prstDash") ?: temaLn?.cocuk("prstDash"))?.nitelik("val")
        val w = kalinlik.coerceAtLeast(0.5)
        val desen = when (kesik) {
            "dot", "sysDot" -> doubleArrayOf(1.0, 1.0)
            "dash" -> doubleArrayOf(4.0, 3.0)
            "lgDash" -> doubleArrayOf(8.0, 3.0)
            "dashDot" -> doubleArrayOf(4.0, 3.0, 1.0, 3.0)
            "lgDashDot" -> doubleArrayOf(8.0, 3.0, 1.0, 3.0)
            "lgDashDotDot" -> doubleArrayOf(8.0, 3.0, 1.0, 3.0, 1.0, 3.0)
            "sysDash" -> doubleArrayOf(3.0, 1.0)
            "sysDashDot" -> doubleArrayOf(3.0, 1.0, 1.0, 1.0)
            "sysDashDotDot" -> doubleArrayOf(3.0, 1.0, 1.0, 1.0, 1.0, 1.0)
            else -> null
        }?.map { it * w }?.toDoubleArray()
        fun uc(ad: String) = when ((ln?.cocuk(ad) ?: temaLn?.cocuk(ad))?.nitelik("type")) {
            "triangle" -> OkUcu.UCGEN
            "arrow", "stealth" -> OkUcu.OK
            "oval" -> OkUcu.OVAL
            "diamond" -> OkUcu.ELMAS
            else -> OkUcu.YOK
        }
        return Cizgi(r, kalinlik, desen, uc("headEnd"), uc("tailEnd"))
    }
}
