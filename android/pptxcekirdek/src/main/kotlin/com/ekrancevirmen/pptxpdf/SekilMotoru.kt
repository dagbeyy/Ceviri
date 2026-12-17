package com.ekrancevirmen.pptxpdf

import org.w3c.dom.Element
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * DrawingML şekil geometrisini (hazır şekiller ve custGeom) formülleriyle hesaplayıp yollara çevirir.
 * Hazır şekil tanımları ECMA-376'daki presetShapeDefinitions.xml'den gelir (assets/sekiller.xml).
 */
class SekilMotoru(tanimVerisi: ByteArray) {

    class Sonuc(val yollar: List<Yol>, val metinKutusu: Kutu)

    private val tanimlar: Map<String, Element> =
        Xml.oku(tanimVerisi).cocuklar().associateBy { it.ad }

    fun varMi(ad: String) = ad in tanimlar

    fun hesapla(geo: Geometri, g: Double, h: Double): Sonuc {
        val tanim: Element
        val ayarlar: Map<String, String>
        when (geo) {
            is Geometri.Hazir -> {
                tanim = tanimlar[geo.ad] ?: tanimlar.getValue("rect")
                ayarlar = geo.ayarlar
            }
            is Geometri.Ozel -> {
                tanim = geo.tanim
                ayarlar = emptyMap()
            }
        }
        return hesapla(tanim, ayarlar, g, h)
    }

    private fun hesapla(tanim: Element, ayarlar: Map<String, String>, g: Double, h: Double): Sonuc {
        val d = Degiskenler(g, h)
        // Ayar varsayılanları, sonra şeklin kendi ayarları, sonra kılavuzlar
        tanim.cocuk("avLst")?.cocuklar("gd")?.forEach { gd ->
            val ad = gd.nitelik("name") ?: return@forEach
            d.tanimla(ad, ayarlar[ad] ?: gd.nitelik("fmla") ?: "val 0")
        }
        for ((ad, f) in ayarlar) if (!d.tanimli(ad)) d.tanimla(ad, f)
        tanim.cocuk("gdLst")?.cocuklar("gd")?.forEach { gd ->
            d.tanimla(gd.nitelik("name") ?: return@forEach, gd.nitelik("fmla") ?: "val 0")
        }

        val yollar = ArrayList<Yol>()
        val pathLst = tanim.cocuk("pathLst")
        if (pathLst == null) {
            yollar.add(dikdortgen(g, h))
        } else for (p in pathLst.cocuklar("path")) {
            val pg = p.sayi("w")?.takeIf { it > 0 }
            val ph = p.sayi("h")?.takeIf { it > 0 }
            val sx = if (pg != null) g / pg else 1.0
            val sy = if (ph != null) h / ph else 1.0
            val komutlar = ArrayList<YolKomutu>()
            var cx = 0.0; var cy = 0.0 // gerçek (punto) mevcut nokta
            var bx = 0.0; var by = 0.0 // alt yolun başlangıcı
            fun nokta(pt: Element?): Pair<Double, Double> =
                (d.deger(pt?.nitelik("x")) * sx) to (d.deger(pt?.nitelik("y")) * sy)
            for (k in p.cocuklar()) when (k.ad) {
                "moveTo" -> {
                    val (x, y) = nokta(k.cocuk("pt"))
                    komutlar.add(YolKomutu.Git(x, y)); cx = x; cy = y; bx = x; by = y
                }
                "lnTo" -> {
                    val (x, y) = nokta(k.cocuk("pt"))
                    komutlar.add(YolKomutu.Cizgi(x, y)); cx = x; cy = y
                }
                "cubicBezTo" -> {
                    val pts = k.cocuklar("pt").map { nokta(it) }
                    if (pts.size == 3) {
                        komutlar.add(YolKomutu.Egri(pts[0].first, pts[0].second, pts[1].first, pts[1].second, pts[2].first, pts[2].second))
                        cx = pts[2].first; cy = pts[2].second
                    }
                }
                "quadBezTo" -> {
                    val pts = k.cocuklar("pt").map { nokta(it) }
                    if (pts.size == 2) {
                        val (qx, qy) = pts[0]; val (x, y) = pts[1]
                        komutlar.add(YolKomutu.Egri(cx + 2.0 / 3 * (qx - cx), cy + 2.0 / 3 * (qy - cy),
                            x + 2.0 / 3 * (qx - x), y + 2.0 / 3 * (qy - y), x, y))
                        cx = x; cy = y
                    }
                }
                "arcTo" -> {
                    val rx = d.deger(k.nitelik("wR")) * sx
                    val ry = d.deger(k.nitelik("hR")) * sy
                    val bas = d.deger(k.nitelik("stAng")) / 60000.0
                    val sup = d.deger(k.nitelik("swAng")) / 60000.0
                    val son = yay(komutlar, cx, cy, rx, ry, bas, sup)
                    cx = son.first; cy = son.second
                }
                "close" -> { komutlar.add(YolKomutu.Kapat); cx = bx; cy = by }
            }
            val dolgu = when (p.nitelik("fill")) { null -> "norm"; "none" -> null; else -> p.nitelik("fill") }
            val cizgili = p.mantik("stroke") != false
            yollar.add(Yol(komutlar, dolgu, cizgili))
        }

        val rect = tanim.cocuk("rect")
        val metinKutusu = if (rect == null) Kutu(0.0, 0.0, g, h) else {
            val l = d.deger(rect.nitelik("l")); val t = d.deger(rect.nitelik("t"))
            val r = d.deger(rect.nitelik("r")); val b = d.deger(rect.nitelik("b"))
            Kutu(l, t, max(0.0, r - l), max(0.0, b - t))
        }
        return Sonuc(yollar, metinKutusu)
    }

    companion object {
        fun dikdortgen(g: Double, h: Double) = Yol(listOf(
            YolKomutu.Git(0.0, 0.0), YolKomutu.Cizgi(g, 0.0), YolKomutu.Cizgi(g, h),
            YolKomutu.Cizgi(0.0, h), YolKomutu.Kapat))

        /**
         * DrawingML arcTo: açılar "görsel" açıdır (merkezden çıkan ışının açısı), elipsin parametrik
         * açısına çevrilir. Yay Bezier eğrileriyle yaklaşık çizilir. Bitiş noktasını döndürür.
         */
        fun yay(komutlar: MutableList<YolKomutu>, x0: Double, y0: Double, rx: Double, ry: Double,
                basDerece: Double, supurmeDerece: Double): Pair<Double, Double> {
            if (rx <= 0 || ry <= 0) return x0 to y0
            fun parametrik(derece: Double): Double {
                val a = derece * PI / 180
                return atan2(rx * sin(a), ry * cos(a))
            }
            val t1 = parametrik(basDerece)
            var dt: Double
            if (abs(supurmeDerece) >= 360) {
                dt = if (supurmeDerece > 0) 2 * PI else -2 * PI
            } else {
                dt = parametrik(basDerece + supurmeDerece) - t1
                if (supurmeDerece > 0 && dt < 0) dt += 2 * PI
                if (supurmeDerece < 0 && dt > 0) dt -= 2 * PI
                if (supurmeDerece == 0.0) dt = 0.0
            }
            val mx = x0 - rx * cos(t1)
            val my = y0 - ry * sin(t1)
            val parca = max(1, ceil(abs(dt) / (PI / 2) - 1e-9).toInt())
            val adim = dt / parca
            val k = 4.0 / 3 * tan(adim / 4)
            var t = t1
            var sx = x0; var sy = y0
            repeat(parca) {
                val t2 = t + adim
                val ex = mx + rx * cos(t2); val ey = my + ry * sin(t2)
                komutlar.add(YolKomutu.Egri(
                    sx - k * rx * sin(t), sy + k * ry * cos(t),
                    ex + k * rx * sin(t2), ey - k * ry * cos(t2),
                    ex, ey))
                sx = ex; sy = ey; t = t2
            }
            return sx to sy
        }
    }

    /** Şekil formülleri için değişken tablosu (ECMA-376 20.1.9.11). */
    private class Degiskenler(val g: Double, val h: Double) {
        private val tablo = HashMap<String, Double>()

        fun tanimli(ad: String) = ad in tablo

        fun tanimla(ad: String, formul: String) {
            tablo[ad] = try { hesapla(formul) } catch (_: Exception) { 0.0 }
        }

        fun deger(s: String?): Double {
            if (s == null) return 0.0
            s.toDoubleOrNull()?.let { return it }
            tablo[s]?.let { return it }
            return yerlesik(s) ?: 0.0
        }

        private fun yerlesik(s: String): Double? = when (s) {
            "w" -> g; "h" -> h
            "l", "t" -> 0.0
            "r" -> g; "b" -> h
            "hc" -> g / 2; "vc" -> h / 2
            "ss" -> min(g, h); "ls" -> max(g, h)
            "cd2" -> 10800000.0; "cd4" -> 5400000.0; "cd8" -> 2700000.0
            "3cd4" -> 16200000.0; "3cd8" -> 8100000.0; "5cd8" -> 13500000.0; "7cd8" -> 18900000.0
            else -> when {
                s.startsWith("ssd") -> s.substring(3).toDoubleOrNull()?.let { min(g, h) / it }
                s.startsWith("wd") -> s.substring(2).toDoubleOrNull()?.let { g / it }
                s.startsWith("hd") -> s.substring(2).toDoubleOrNull()?.let { h / it }
                else -> null
            }
        }

        private fun hesapla(formul: String): Double {
            val p = formul.trim().split(Regex("\\s+"))
            fun a(i: Int) = deger(p.getOrNull(i))
            fun aci(i: Int) = a(i) / 60000.0 * PI / 180
            fun aciya(r: Double) = r * 180 / PI * 60000.0
            return when (p[0]) {
                "val" -> a(1)
                "*/" -> if (a(3) == 0.0) 0.0 else a(1) * a(2) / a(3)
                "+-" -> a(1) + a(2) - a(3)
                "+/" -> if (a(3) == 0.0) 0.0 else (a(1) + a(2)) / a(3)
                "?:" -> if (a(1) > 0) a(2) else a(3)
                "abs" -> abs(a(1))
                "at2" -> aciya(atan2(a(2), a(1)))
                "cat2" -> a(1) * cos(atan2(a(3), a(2)))
                "sat2" -> a(1) * sin(atan2(a(3), a(2)))
                "cos" -> a(1) * cos(aci(2))
                "sin" -> a(1) * sin(aci(2))
                "tan" -> a(1) * tan(aci(2))
                "max" -> max(a(1), a(2))
                "min" -> min(a(1), a(2))
                "mod" -> sqrt(a(1) * a(1) + a(2) * a(2) + a(3) * a(3))
                "pin" -> { val lo = a(1); val v = a(2); val hi = a(3); if (v < lo) lo else if (v > hi) hi else v }
                "sqrt" -> sqrt(max(0.0, a(1)))
                else -> 0.0
            }
        }
    }
}
