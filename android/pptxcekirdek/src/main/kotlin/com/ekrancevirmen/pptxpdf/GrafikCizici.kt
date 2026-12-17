package com.ekrancevirmen.pptxpdf

import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Basit grafik çizimi: sütun/çubuk, çizgi, alan, pasta, halka, nokta. */
class GrafikCizici(private val t: Tuval, private val metin: MetinDizici) {

    private val izgaraRengi = 0xFFD9D9D9.toInt()

    fun ciz(g: GrafikOge, kutu: Kutu) {
        g.arkaplan?.let { t.doldur(Yollar.dikdortgen(kutu), it, kutu) }
        g.cerceve?.let { t.ciz(Yollar.dikdortgen(kutu), it) }
        val yazi = YaziStili(g.yaziBoyutu, g.aile, renk = g.yaziRengi)
        val bosluk = g.yaziBoyutu * 0.8
        var alan = Kutu(kutu.x + bosluk, kutu.y + bosluk, kutu.g - 2 * bosluk, kutu.h - 2 * bosluk)

        // Başlık
        g.baslik?.takeIf { it.isNotBlank() }?.let { b ->
            val st = yazi.copy(boyut = g.yaziBoyutu * 1.4, renk = g.yaziRengi)
            val o = t.olcu(st)
            val w = t.genislik(b, st)
            t.yazi(b, alan.x + (alan.g - w) / 2, alan.y + o.yukselme, st)
            val h = o.yukselme + o.alcalma + bosluk
            alan = Kutu(alan.x, alan.y + h, alan.g, alan.h - h)
        }

        // Gösterge
        val daire = g.tur == GrafikTuru.PASTA || g.tur == GrafikTuru.HALKA
        val girdiler: List<Pair<String, Int>> = if (daire) {
            val s = g.seriler.firstOrNull()
            g.kategoriler.mapIndexed { i, k -> k to (s?.noktaRenkleri?.get(i) ?: s?.renk ?: Renk.SIYAH) }
        } else g.seriler.map { it.ad to it.renk }
        if (g.gostergeKonumu != null && girdiler.isNotEmpty()) alan = gosterge(g, girdiler, alan, yazi)

        if (daire) daire(g, alan, yazi) else eksenli(g, alan, yazi)
    }

    private fun gosterge(g: GrafikOge, girdiler: List<Pair<String, Int>>, alan: Kutu, yazi: YaziStili): Kutu {
        val o = t.olcu(yazi)
        val satirH = (o.yukselme + o.alcalma) * 1.3
        val kare = g.yaziBoyutu * 0.7
        val ara = g.yaziBoyutu * 0.4
        fun girdiCiz(x: Double, y: Double, ad: String, renk: Int) {
            val k = Kutu(x, y + (satirH - kare) / 2, kare, kare)
            t.doldur(Yollar.dikdortgen(k), Dolgu.Duz(renk), k)
            t.yazi(ad, x + kare + ara, y + (satirH + o.yukselme - o.alcalma) / 2, yazi)
        }
        return when (g.gostergeKonumu) {
            "r", "l", "tr" -> {
                val gen = girdiler.maxOf { t.genislik(it.first, yazi) } + kare + ara * 3
                val topH = satirH * girdiler.size
                val x = if (g.gostergeKonumu == "l") alan.x else alan.sag - gen + ara
                var y = alan.y + max(0.0, (alan.h - topH) / 2)
                for ((ad, r) in girdiler) { girdiCiz(x, y, ad, r); y += satirH }
                if (g.gostergeKonumu == "l") Kutu(alan.x + gen, alan.y, alan.g - gen, alan.h)
                else Kutu(alan.x, alan.y, alan.g - gen, alan.h)
            }
            else -> { // alt ya da üst: yan yana
                val genler = girdiler.map { t.genislik(it.first, yazi) + kare + ara * 3 }
                val top = genler.sum()
                var x = alan.x + max(0.0, (alan.g - top) / 2)
                val y = if (g.gostergeKonumu == "t") alan.y else alan.alt - satirH
                for ((i, gi) in girdiler.withIndex()) { girdiCiz(x, y, gi.first, gi.second); x += genler[i] }
                if (g.gostergeKonumu == "t") Kutu(alan.x, alan.y + satirH * 1.3, alan.g, alan.h - satirH * 1.3)
                else Kutu(alan.x, alan.y, alan.g, alan.h - satirH * 1.3)
            }
        }
    }

    private fun bicim(v: Double, yuzde: Boolean): String {
        if (yuzde) return NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }.format(v)
        val f = NumberFormat.getNumberInstance()
        f.maximumFractionDigits = if (abs(v) >= 100) 0 else 2
        return f.format(v)
    }

    private fun daire(g: GrafikOge, alan: Kutu, yazi: YaziStili) {
        val s = g.seriler.firstOrNull() ?: return
        val degerler = s.degerler.map { max(0.0, it ?: 0.0) }
        val toplam = degerler.sum()
        if (toplam <= 0) return
        val r = min(alan.g, alan.h) / 2
        val mx = alan.x + alan.g / 2; val my = alan.y + alan.h / 2
        var aci = -90.0
        val etiketler = ArrayList<Triple<String, Double, Double>>()
        for ((i, v) in degerler.withIndex()) {
            if (v <= 0) continue
            val sup = v / toplam * 360
            val komutlar = ArrayList<YolKomutu>()
            komutlar.add(YolKomutu.Git(mx, my))
            val bx = mx + r * kotlin.math.cos(Math.toRadians(aci))
            val by = my + r * kotlin.math.sin(Math.toRadians(aci))
            komutlar.add(YolKomutu.Cizgi(bx, by))
            SekilMotoru.yay(komutlar, bx, by, r, r, aci, sup)
            komutlar.add(YolKomutu.Kapat)
            val renk = s.noktaRenkleri[i] ?: s.renk
            val yol = Yol(komutlar)
            t.doldur(yol, Dolgu.Duz(renk), alan)
            t.ciz(yol, Cizgi(Renk.BEYAZ, 0.75))
            if (g.degerEtiketi || g.yuzdeEtiketi) {
                val orta = Math.toRadians(aci + sup / 2)
                val er = if (g.tur == GrafikTuru.HALKA) r * 0.75 else r * 0.65
                val e = if (g.yuzdeEtiketi) bicim(v / toplam, true) else bicim(v, false)
                etiketler.add(Triple(e, mx + er * kotlin.math.cos(orta), my + er * kotlin.math.sin(orta)))
            }
            aci += sup
        }
        if (g.tur == GrafikTuru.HALKA) {
            val ic = r * 0.5
            val k = Kutu(mx - ic, my - ic, ic * 2, ic * 2)
            t.doldur(Yollar.elips(k), g.arkaplan ?: Dolgu.Duz(Renk.BEYAZ), k)
        }
        val st = yazi.copy(renk = Renk.BEYAZ, kalin = true)
        val o = t.olcu(st)
        for ((e, x, y) in etiketler) t.yazi(e, x - t.genislik(e, st) / 2, y + (o.yukselme - o.alcalma) / 2, st)
    }

    private fun eksenli(g: GrafikOge, alan: Kutu, yazi: YaziStili) {
        val n = g.kategoriler.size
        if (n == 0 || g.seriler.isEmpty()) return
        val yigili = g.yigin == "stacked" || g.yigin == "percentStacked"
        val yuzde = g.yigin == "percentStacked"
        val cubuk = g.tur == GrafikTuru.CUBUK

        // Değer aralığı
        val toplamlar = DoubleArray(n) { i -> g.seriler.sumOf { abs(it.degerler.getOrNull(i) ?: 0.0) } }
        var enAz = 0.0; var enCok = 0.0
        if (yuzde) enCok = 1.0
        else if (yigili) {
            for (i in 0 until n) {
                var art = 0.0; var eks = 0.0
                for (s in g.seriler) { val v = s.degerler.getOrNull(i) ?: 0.0; if (v >= 0) art += v else eks += v }
                enCok = max(enCok, art); enAz = min(enAz, eks)
            }
        } else for (s in g.seriler) for (v in s.degerler) if (v != null) { enCok = max(enCok, v); enAz = min(enAz, v) }
        if (enCok == enAz) enCok = enAz + 1
        val adim = guzelAdim((enCok - enAz) / 6)
        val ust = ceil(enCok / adim - 1e-9) * adim
        val alt = floor(enAz / adim + 1e-9) * adim
        val yuzdeBicim = yuzde || (g.sayiBicimi?.contains("%") == true)

        val o = t.olcu(yazi)
        val yaziH = o.yukselme + o.alcalma
        val degerEtiketleri = generateSequence(alt) { it + adim }.takeWhile { it <= ust + adim / 2 }.toList()
        val kategoriGen = g.kategoriler.maxOf { t.genislik(it, yazi) }
        val degerGen = degerEtiketleri.maxOf { t.genislik(bicim(it, yuzdeBicim), yazi) }

        val solPay = (if (cubuk) kategoriGen else degerGen) + yazi.boyut * 0.6
        val altPay = yaziH * 1.4
        val cizim = Kutu(alan.x + solPay, alan.y + yaziH / 2, max(1.0, alan.g - solPay - yaziH / 2), max(1.0, alan.h - altPay - yaziH / 2))

        // Değeri ekrana çevir
        fun konum(v: Double): Double = if (cubuk) cizim.x + (v - alt) / (ust - alt) * cizim.g
        else cizim.alt - (v - alt) / (ust - alt) * cizim.h

        // Izgara ve değer etiketleri
        for (v in degerEtiketleri) {
            val p = konum(v)
            val e = bicim(v, yuzdeBicim)
            if (cubuk) {
                if (g.izgara) t.ciz(Yollar.cizgi(p, cizim.y, p, cizim.alt), Cizgi(izgaraRengi, 0.75))
                t.yazi(e, p - t.genislik(e, yazi) / 2, cizim.alt + o.yukselme + yaziH * 0.3, yazi)
            } else {
                if (g.izgara) t.ciz(Yollar.cizgi(cizim.x, p, cizim.sag, p), Cizgi(izgaraRengi, 0.75))
                t.yazi(e, cizim.x - yazi.boyut * 0.4 - t.genislik(e, yazi), p + (o.yukselme - o.alcalma) / 2, yazi)
            }
        }
        // Kategori ekseni ve etiketleri
        val bant = (if (cubuk) cizim.h else cizim.g) / n
        val sifir = konum(max(alt, min(0.0, ust)))
        if (cubuk) t.ciz(Yollar.cizgi(sifir, cizim.y, sifir, cizim.alt), Cizgi(izgaraRengi, 0.75))
        else t.ciz(Yollar.cizgi(cizim.x, sifir, cizim.sag, sifir), Cizgi(izgaraRengi, 0.75))
        val adimEtiket = max(1, ceil((kategoriGen + yazi.boyut) / bant).toInt().takeIf { !cubuk } ?: 1)
        for ((i, k) in g.kategoriler.withIndex()) {
            if (i % adimEtiket != 0) continue
            if (cubuk) {
                // Çubuk grafikte ilk kategori en altta
                val y = cizim.alt - bant * (i + 0.5)
                t.yazi(k, cizim.x - yazi.boyut * 0.4 - t.genislik(k, yazi), y + (o.yukselme - o.alcalma) / 2, yazi)
            } else {
                val x = cizim.x + bant * (i + 0.5)
                t.yazi(k, x - t.genislik(k, yazi) / 2, cizim.alt + o.yukselme + yaziH * 0.3, yazi)
            }
        }

        fun deger(s: Seri, i: Int): Double {
            val v = s.degerler.getOrNull(i) ?: 0.0
            return if (yuzde) (if (toplamlar[i] == 0.0) 0.0 else v / toplamlar[i]) else v
        }

        when (g.tur) {
            GrafikTuru.SUTUN, GrafikTuru.CUBUK -> {
                val grupG = bant / 1.5 * (if (yigili) 1.0 else 1.0)
                val sayi = if (yigili) 1 else g.seriler.size
                val cubukG = grupG / sayi
                val artik = DoubleArray(n); val eksik = DoubleArray(n)
                for ((si, s) in g.seriler.withIndex()) for (i in 0 until n) {
                    val v = deger(s, i)
                    if (s.degerler.getOrNull(i) == null) continue
                    val bas: Double; val son: Double
                    if (yigili) {
                        if (v >= 0) { bas = artik[i]; artik[i] += v; son = artik[i] } else { bas = eksik[i]; eksik[i] += v; son = eksik[i] }
                    } else { bas = 0.0; son = v }
                    val p1 = konum(bas); val p2 = konum(son)
                    val bantBas = if (cubuk) cizim.alt - bant * (i + 1) else cizim.x + bant * i
                    val ofset = (bant - grupG) / 2 + (if (yigili) 0 else si) * cubukG
                    val k = if (cubuk) Kutu(min(p1, p2), bantBas + bant - ofset - cubukG, abs(p2 - p1), cubukG)
                    else Kutu(bantBas + ofset, min(p1, p2), cubukG, abs(p2 - p1))
                    val renk = s.noktaRenkleri[i] ?: s.renk
                    t.doldur(Yollar.dikdortgen(k), Dolgu.Duz(renk), k)
                    if (g.degerEtiketi) {
                        val e = bicim(s.degerler[i] ?: 0.0, g.sayiBicimi?.contains("%") == true)
                        val w = t.genislik(e, yazi)
                        if (cubuk) t.yazi(e, k.sag + 2, k.y + k.h / 2 + (o.yukselme - o.alcalma) / 2, yazi)
                        else t.yazi(e, k.x + (k.g - w) / 2, k.y - o.alcalma - 1, yazi)
                    }
                }
            }
            GrafikTuru.CIZGI, GrafikTuru.ALAN, GrafikTuru.NOKTA -> {
                val birikim = DoubleArray(n)
                val alanlar = ArrayList<Pair<Yol, Int>>()
                val cizgiler = ArrayList<Triple<List<DoubleArray>, Int, Boolean>>()
                for (s in g.seriler) {
                    val noktalar = ArrayList<DoubleArray>()
                    val tabanlar = ArrayList<DoubleArray>()
                    for (i in 0 until n) {
                        if (s.degerler.getOrNull(i) == null && g.tur != GrafikTuru.ALAN) continue
                        val oncesi = if (yigili) birikim[i] else 0.0
                        val v = deger(s, i) + oncesi
                        if (yigili) birikim[i] = v
                        val x = cizim.x + bant * (i + 0.5)
                        noktalar.add(doubleArrayOf(x, konum(v)))
                        tabanlar.add(doubleArrayOf(x, konum(oncesi)))
                    }
                    if (noktalar.isEmpty()) continue
                    if (g.tur == GrafikTuru.ALAN) {
                        val k = ArrayList<YolKomutu>()
                        k.add(YolKomutu.Git(noktalar[0][0], noktalar[0][1]))
                        for (p in noktalar.drop(1)) k.add(YolKomutu.Cizgi(p[0], p[1]))
                        for (p in tabanlar.asReversed()) k.add(YolKomutu.Cizgi(p[0], p[1]))
                        k.add(YolKomutu.Kapat)
                        alanlar.add(Yol(k) to s.renk)
                    } else cizgiler.add(Triple(noktalar, s.renk, s.yumusak))
                }
                for ((y, r) in alanlar) t.doldur(y, Dolgu.Duz(r), cizim)
                for ((noktalar, r, yumusak) in cizgiler) {
                    if (g.tur == GrafikTuru.CIZGI && noktalar.size > 1) {
                        val k = ArrayList<YolKomutu>()
                        k.add(YolKomutu.Git(noktalar[0][0], noktalar[0][1]))
                        for (j in 1 until noktalar.size) {
                            val p = noktalar[j]
                            if (!yumusak) { k.add(YolKomutu.Cizgi(p[0], p[1])); continue }
                            // Catmull-Rom eğrisi
                            val p0 = noktalar[maxOf(0, j - 2)]; val p1 = noktalar[j - 1]; val p3 = noktalar[minOf(noktalar.size - 1, j + 1)]
                            k.add(YolKomutu.Egri(p1[0] + (p[0] - p0[0]) / 6, p1[1] + (p[1] - p0[1]) / 6,
                                p[0] - (p3[0] - p1[0]) / 6, p[1] - (p3[1] - p1[1]) / 6, p[0], p[1]))
                        }
                        t.ciz(Yol(k, dolgu = null), Cizgi(r, 2.25))
                    }
                    val yc = 2.5
                    for (p in noktalar) {
                        val kk = Kutu(p[0] - yc, p[1] - yc, yc * 2, yc * 2)
                        t.doldur(Yollar.elips(kk), Dolgu.Duz(r), kk)
                    }
                }
            }
            else -> {}
        }
    }

    private fun guzelAdim(ham: Double): Double {
        if (ham <= 0) return 1.0
        val us = 10.0.pow(floor(log10(ham)))
        val k = ham / us
        return us * when { k <= 1 -> 1.0; k <= 2 -> 2.0; k <= 2.5 -> 2.5; k <= 5 -> 5.0; else -> 10.0 }
    }
}
