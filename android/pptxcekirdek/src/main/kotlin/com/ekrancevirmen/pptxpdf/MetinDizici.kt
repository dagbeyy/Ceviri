package com.ekrancevirmen.pptxpdf

import kotlin.math.max

/** Metin gövdesini satırlara böler, yerleştirir ve çizer. */
class MetinDizici(private val t: Tuval) {

    private class Parcacik(val metin: String, val stil: YaziStili, var x: Double, val genislik: Double, val bosluk: Boolean)

    private class Satir(
        val parcaciklar: MutableList<Parcacik>,
        var genislik: Double,
        val baslangic: Double, // kutunun solundan
        val kullanilabilir: Double, // satır kırma sınırı (sarmasız kutuda sonsuz)
        val hizaAlani: Double,      // hizalama için genişlik
        var yukselme: Double = 0.0,
        var alcalma: Double = 0.0,
        var yukseklik: Double = 0.0,
        var taban: Double = 0.0, // paragrafın üstünden
        var son: Boolean = false,
    )

    private class Dizgi(val paragraf: Paragraf, val satirlar: List<Satir>, val ust: Double, val yukseklik: Double,
                        val madde: Madde?, val maddeX: Double, val maddeStil: YaziStili?)

    /** Kutunun içine metni çizer. Kutu: metin alanı (iç boşluklar düşülmeden). */
    fun ciz(m: MetinGovdesi, kutu0: Kutu) {
        t.kaydet()
        var kutu = kutu0
        if (m.dikey != 0) {
            if (m.dikey == 90) { t.tasi(kutu0.sag, kutu0.y); t.dondur(90.0) }
            else { t.tasi(kutu0.x, kutu0.alt); t.dondur(-90.0) }
            kutu = Kutu(0.0, 0.0, kutu0.h, kutu0.g)
        }
        val alanG = max(1.0, kutu.g - m.sol - m.sag)
        val alanH = kutu.h - m.ust - m.alt

        var olcek = m.yaziOlcegi
        var azaltma = m.satirAzaltma
        var sonuc = diz(m, alanG, olcek, azaltma)
        if (m.sigdir) {
            var deneme = 0
            while (sonuc.second > alanH + 0.5 && olcek > 0.3 && deneme < 20) {
                olcek *= 0.92
                azaltma = minOf(0.2, azaltma + 0.02)
                sonuc = diz(m, alanG, olcek, azaltma)
                deneme++
            }
        }
        val (dizgiler, toplam) = sonuc
        val ustY = kutu.y + m.ust + when (m.dikeyHiza) {
            DikeyHiza.UST -> 0.0
            DikeyHiza.ORTA -> (alanH - toplam) / 2
            DikeyHiza.ALT -> alanH - toplam
        }
        var solX = kutu.x + m.sol
        if (m.ortalanmis) {
            // anchorCtr: metin bloğunun tamamı kutuda yatay ortalanır
            val enGenis = dizgiler.flatMap { it.satirlar }.maxOfOrNull { it.baslangic + it.genislik } ?: 0.0
            if (enGenis < alanG) solX += (alanG - enGenis) / 2
        }
        for (d in dizgiler) paragrafCiz(d, solX, ustY)
        t.geriYukle()
    }

    /** Metnin toplam yüksekliği (tablo satırlarını büyütmek için). */
    fun yukseklik(m: MetinGovdesi, genislik: Double): Double =
        diz(m, max(1.0, genislik - m.sol - m.sag), m.yaziOlcegi, m.satirAzaltma).second + m.ust + m.alt

    private fun olcekli(s: YaziStili, olcek: Double) =
        if (olcek == 1.0) s else s.copy(boyut = s.boyut * olcek, harfAraligi = s.harfAraligi * olcek)

    private fun aralik(a: Aralik, boyut: Double, olcek: Double): Double =
        a.punto?.let { it * olcek } ?: ((a.yuzde ?: 0.0) * boyut * 1.2)

    private fun diz(m: MetinGovdesi, genislik: Double, olcek: Double, azaltma: Double): Pair<List<Dizgi>, Double> {
        val sonuc = ArrayList<Dizgi>()
        var y = 0.0
        for ((i, p) in m.paragraflar.withIndex()) {
            val bos = olcekli(p.bosStil, olcek)
            val ilkStil = p.parcalar.firstOrNull { it.metin != "\n" }?.stil?.let { olcekli(it, olcek) } ?: bos
            val once = aralik(p.once, ilkStil.boyut, olcek)
            if (i > 0 || once > 0) y += once

            // Madde işareti ve girintiler
            val ilkBaslangic = max(0.0, p.solGirinti + p.ilkSatir)
            var maddeStil: YaziStili? = null
            var ilkMetinX = ilkBaslangic
            if (p.madde != null) {
                maddeStil = olcekli(p.madde.stil, olcek)
                val mg = if (p.madde.resim != null) maddeStil.boyut * 0.8 else t.genislik(p.madde.metin, maddeStil)
                ilkMetinX = if (p.solGirinti > ilkBaslangic + mg) p.solGirinti
                else ilkBaslangic + mg + maddeStil.boyut * 0.3
            }

            val satirlar = sat(p, olcek, genislik, ilkMetinX, p.solGirinti, m.sar)
            // Satır yükseklikleri
            var py = 0.0
            for (s in satirlar) {
                var yuk = 0.0; var alc = 0.0
                val stiller = if (s.parcaciklar.isEmpty()) listOf(bos) else s.parcaciklar.map { it.stil }
                for (st in stiller) {
                    val o = t.olcu(st.copy(taban = 0.0))
                    yuk = max(yuk, o.yukselme); alc = max(alc, o.alcalma)
                }
                if (maddeStil != null && s === satirlar.first()) {
                    val o = t.olcu(maddeStil); yuk = max(yuk, o.yukselme); alc = max(alc, o.alcalma)
                }
                s.yukselme = yuk; s.alcalma = alc
                val dogal = yuk + alc
                val la = p.satirAraligi
                s.yukseklik = if (la.punto != null) la.punto * olcek
                else dogal * max(0.1, (la.yuzde ?: 1.0) - azaltma)
                s.taban = py + s.yukseklik - alc
                py += s.yukseklik
            }
            satirlar.lastOrNull()?.son = true
            sonuc.add(Dizgi(p, satirlar, y, py, p.madde, ilkBaslangic, maddeStil))
            y += py
            val sonStil = p.parcalar.lastOrNull { it.metin != "\n" }?.stil?.let { olcekli(it, olcek) } ?: bos
            if (i < m.paragraflar.size - 1) y += aralik(p.sonra, sonStil.boyut, olcek)
        }
        return sonuc to y
    }

    /** Paragrafı kelimelere bölüp satırlara dağıtır. */
    private fun sat(p: Paragraf, olcek: Double, genislik: Double, ilkX: Double, digerX: Double, sar: Boolean): List<Satir> {
        val satirlar = ArrayList<Satir>()
        fun yeniSatir(): Satir {
            val bas = if (satirlar.isEmpty()) ilkX else digerX
            val s = Satir(ArrayList(), 0.0, bas, if (sar) max(1.0, genislik - bas) else Double.MAX_VALUE, max(1.0, genislik - bas))
            satirlar.add(s); return s
        }
        var s = yeniSatir()
        val bolucu = Regex("\\t|[ \\u00A0]+|[^ \\t\\u00A0]+")
        for (parca in p.parcalar) {
            val stil = olcekli(parca.stil, olcek)
            if (parca.metin == "\n") { s = yeniSatir(); continue }
            for (satirParcasi in parca.metin.split('\n', '\u000B').withIndex()) {
                if (satirParcasi.index > 0) s = yeniSatir()
                for (eslesme in bolucu.findAll(satirParcasi.value)) {
                    val k = eslesme.value
                    if (k == "\t") {
                        val x = s.baslangic + s.genislik
                        val sonraki = p.sekmeler.firstOrNull { it > x + 0.5 }
                            ?: ((Math.floor(x / p.varsayilanSekme) + 1) * p.varsayilanSekme)
                        val g = sonraki - x
                        s.parcaciklar.add(Parcacik("", stil, s.genislik, g, true))
                        s.genislik += g
                        continue
                    }
                    val bosluk = k.isBlank()
                    var g = t.genislik(k, stil)
                    if (!bosluk && s.genislik + g > s.kullanilabilir && s.parcaciklar.any { !it.bosluk }) {
                        sondakiBosluklariAt(s)
                        s = yeniSatir()
                    }
                    if (bosluk && s.parcaciklar.isEmpty() && satirlar.size > 1) continue // satır başı boşluğu
                    if (!bosluk && g > s.kullanilabilir) {
                        // Satıra sığmayan uzun kelime: harf harf böl
                        var kalan = k
                        while (kalan.isNotEmpty()) {
                            var n = kalan.length
                            while (n > 1 && s.genislik + t.genislik(kalan.substring(0, n), stil) > s.kullanilabilir) n--
                            val parcaMetni = kalan.substring(0, n)
                            val pg = t.genislik(parcaMetni, stil)
                            s.parcaciklar.add(Parcacik(parcaMetni, stil, s.genislik, pg, false))
                            s.genislik += pg
                            kalan = kalan.substring(n)
                            if (kalan.isNotEmpty()) s = yeniSatir()
                        }
                        continue
                    }
                    s.parcaciklar.add(Parcacik(k, stil, s.genislik, g, bosluk))
                    s.genislik += g
                }
            }
        }
        for (x in satirlar) sondakiBosluklariAt(x)
        return satirlar
    }

    private fun sondakiBosluklariAt(s: Satir) {
        while (s.parcaciklar.isNotEmpty() && s.parcaciklar.last().bosluk && s.parcaciklar.last().metin.isNotEmpty()) {
            s.genislik -= s.parcaciklar.removeAt(s.parcaciklar.size - 1).genislik
        }
    }

    private fun paragrafCiz(d: Dizgi, solX: Double, ustY: Double) {
        val p = d.paragraf
        val py = ustY + d.ust
        for ((i, s) in d.satirlar.withIndex()) {
            val alan = s.hizaAlani
            val kayma = when (p.hiza) {
                YatayHiza.ORTA -> (alan - s.genislik) / 2
                YatayHiza.SAG -> alan - s.genislik
                else -> 0.0
            }
            // İki yana yaslama: son satır hariç boşlukları genişlet
            var ekBosluk = 0.0
            if (p.hiza == YatayHiza.IKI_YANA && !s.son && s.kullanilabilir != Double.MAX_VALUE) {
                val n = s.parcaciklar.count { it.bosluk && it.metin.isNotEmpty() }
                if (n > 0) ekBosluk = (alan - s.genislik) / n
            }
            val taban = py + s.taban
            if (i == 0 && d.madde != null && d.maddeStil != null) {
                val mx = solX + d.maddeX + (if (p.hiza == YatayHiza.SOL || p.hiza == YatayHiza.IKI_YANA) 0.0 else kayma)
                val r = d.madde.resim
                if (r != null) {
                    val b = d.maddeStil.boyut * 0.8
                    t.resim(r, Kutu(mx, taban - b, b, b), 1.0)
                } else t.yazi(d.madde.metin, mx, taban, d.maddeStil)
            }
            var ek = 0.0
            for (pc in s.parcaciklar) {
                val x = solX + s.baslangic + kayma + pc.x + ek
                if (pc.bosluk) {
                    if (pc.metin.isNotEmpty()) ek += ekBosluk
                    pc.stil.vurgu?.let { v -> vurguCiz(x, taban, pc.genislik + ekBosluk, pc.stil, v) }
                    if (pc.stil.altiCizili) cizgiCiz(x, taban + pc.stil.etkinBoyut * 0.1, pc.genislik + ekBosluk, pc.stil)
                    continue
                }
                pc.stil.vurgu?.let { v -> vurguCiz(x, taban, pc.genislik, pc.stil, v) }
                val kayik = taban - pc.stil.taban * pc.stil.boyut
                if (Renk.a(pc.stil.renk) > 0) t.yazi(pc.metin, x, kayik, pc.stil)
                if (pc.stil.altiCizili) cizgiCiz(x, kayik + pc.stil.etkinBoyut * 0.1, pc.genislik, pc.stil)
                if (pc.stil.ustuCizili) cizgiCiz(x, kayik - pc.stil.etkinBoyut * 0.28, pc.genislik, pc.stil)
            }
        }
    }

    private fun vurguCiz(x: Double, taban: Double, g: Double, stil: YaziStili, renk: Int) {
        val o = t.olcu(stil)
        val k = Kutu(x, taban - o.yukselme, g, o.yukselme + o.alcalma)
        t.doldur(Yollar.dikdortgen(k), Dolgu.Duz(renk), k)
    }

    private fun cizgiCiz(x: Double, y: Double, g: Double, stil: YaziStili) {
        val kalinlik = max(0.5, stil.etkinBoyut * 0.06)
        val k = Kutu(x, y - kalinlik / 2, g, kalinlik)
        t.doldur(Yollar.dikdortgen(k), Dolgu.Duz(stil.renk), k)
    }
}
