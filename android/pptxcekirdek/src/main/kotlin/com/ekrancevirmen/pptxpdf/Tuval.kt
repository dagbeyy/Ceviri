package com.ekrancevirmen.pptxpdf

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Çizim yüzeyi. Android'de Canvas (PDF sayfası), testlerde Java AWT ile uygulanır.
 * Bütün birimler punto.
 */
interface Tuval {
    fun kaydet()
    fun geriYukle()
    fun tasi(x: Double, y: Double)
    fun dondur(derece: Double)
    fun olcekle(sx: Double, sy: Double)
    fun kirp(yol: Yol)

    /** Düz renk ya da gradyanla doldurur; gradyan kutuya göre yerleşir. */
    fun doldur(yol: Yol, dolgu: Dolgu, kutu: Kutu)
    fun ciz(yol: Yol, cizgi: Cizgi)

    /** Resmin tamamını hedef kutuya gerer. Çözülemezse false. */
    fun resim(resim: ResimVerisi, hedef: Kutu, saydamlik: Double): Boolean

    fun olcu(stil: YaziStili): YaziOlcusu
    fun genislik(metin: String, stil: YaziStili): Double
    fun yazi(metin: String, x: Double, taban: Double, stil: YaziStili)
}

class YaziOlcusu(val yukselme: Double, val alcalma: Double)

object Gradyanlar {
    /** Doğrusal gradyanın başlangıç ve bitiş noktaları (x1, y1, x2, y2). */
    fun dogrusal(aci: Double, k: Kutu): DoubleArray {
        val r = Math.toRadians(aci)
        val dx = cos(r); val dy = sin(r)
        val yari = (abs(k.g * dx) + abs(k.h * dy)) / 2
        val mx = k.x + k.g / 2; val my = k.y + k.h / 2
        return doubleArrayOf(mx - dx * yari, my - dy * yari, mx + dx * yari, my + dy * yari)
    }

    fun yaricap(k: Kutu) = hypot(k.g, k.h) / 2
}

/** Yollar için yardımcılar. */
object Yollar {
    fun dikdortgen(k: Kutu) = Yol(listOf(
        YolKomutu.Git(k.x, k.y), YolKomutu.Cizgi(k.sag, k.y), YolKomutu.Cizgi(k.sag, k.alt),
        YolKomutu.Cizgi(k.x, k.alt), YolKomutu.Kapat))

    fun cizgi(x1: Double, y1: Double, x2: Double, y2: Double) =
        Yol(listOf(YolKomutu.Git(x1, y1), YolKomutu.Cizgi(x2, y2)), dolgu = null)

    fun elips(k: Kutu): Yol {
        val l = ArrayList<YolKomutu>()
        l.add(YolKomutu.Git(k.sag, k.y + k.h / 2))
        SekilMotoru.yay(l, k.sag, k.y + k.h / 2, k.g / 2, k.h / 2, 0.0, 360.0)
        l.add(YolKomutu.Kapat)
        return Yol(l)
    }
}
