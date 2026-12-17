package com.ekrancevirmen.pptxpdf

import org.w3c.dom.Element
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Renkler ARGB Int olarak tutulur (Android Color ile aynı düzen). */
object Renk {
    fun argb(a: Int, r: Int, g: Int, b: Int) =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    fun a(c: Int) = (c ushr 24) and 255
    fun r(c: Int) = (c shr 16) and 255
    fun g(c: Int) = (c shr 8) and 255
    fun b(c: Int) = c and 255
    fun saydamlik(c: Int, alfa: Double) = argb((a(c) * alfa).roundToInt(), r(c), g(c), b(c))

    const val SIYAH = 0xFF000000.toInt()
    const val BEYAZ = 0xFFFFFFFF.toInt()

    fun hex(s: String?): Int? {
        val t = s?.trim()?.removePrefix("#") ?: return null
        if (t.length != 6) return null
        return t.toIntOrNull(16)?.let { it or 0xFF000000.toInt() }
    }

    private val ONTANIMLI = mapOf(
        "black" to 0x000000, "white" to 0xFFFFFF, "red" to 0xFF0000, "green" to 0x008000, "blue" to 0x0000FF,
        "yellow" to 0xFFFF00, "cyan" to 0x00FFFF, "magenta" to 0xFF00FF, "gray" to 0x808080, "grey" to 0x808080,
        "darkGray" to 0xA9A9A9, "lightGray" to 0xD3D3D3, "orange" to 0xFFA500, "purple" to 0x800080,
        "navy" to 0x000080, "darkBlue" to 0x00008B, "darkRed" to 0x8B0000, "darkGreen" to 0x006400,
        "brown" to 0xA52A2A, "pink" to 0xFFC0CB, "silver" to 0xC0C0C0, "gold" to 0xFFD700,
        "lightBlue" to 0xADD8E6, "teal" to 0x008080, "maroon" to 0x800000, "olive" to 0x808000,
    )

    private val RENK_OGELERI = setOf("srgbClr", "schemeClr", "sysClr", "prstClr", "scrgbClr", "hslClr")

    /** Bir dolgu/çizgi öğesinin içindeki renk öğesini bulur (solidFill > srgbClr gibi). */
    fun renkOgesi(kap: Element): Element? = kap.cocuklar().firstOrNull { it.ad in RENK_OGELERI }

    /**
     * Renk öğesini çözer.
     * @param sema şema renk adı -> renk (bg1/tx1 eşlemesi uygulanmış olarak).
     * @param phClr stil matrisindeki "phClr" yer tutucusunun karşılığı.
     */
    fun coz(e: Element, sema: (String) -> Int?, phClr: Int? = null): Int? {
        val taban: Int = when (e.ad) {
            "srgbClr" -> hex(e.nitelik("val"))
            "schemeClr" -> {
                val v = e.nitelik("val") ?: return null
                if (v == "phClr") phClr else sema(v)
            }
            "sysClr" -> hex(e.nitelik("lastClr")) ?: when (e.nitelik("val")) {
                "window" -> BEYAZ; "windowText" -> SIYAH; else -> SIYAH
            }
            "prstClr" -> ONTANIMLI[e.nitelik("val")]?.let { it or 0xFF000000.toInt() }
            "scrgbClr" -> {
                fun k(n: String) = ((e.sayi(n) ?: 0.0) / 100000.0).let { dogrusaldanSrgb(it) }
                argb(255, k("r"), k("g"), k("b"))
            }
            "hslClr" -> {
                val h = (e.sayi("hue") ?: 0.0) / 60000.0
                val s = (e.sayi("sat") ?: 0.0) / 100000.0
                val l = (e.sayi("lum") ?: 0.0) / 100000.0
                hsldenRgb(h, s, l, 255)
            }
            else -> null
        } ?: return null
        return degistir(taban, e)
    }

    /** lumMod, tint, alpha gibi değiştiricileri sırayla uygular. */
    private fun degistir(renk: Int, e: Element): Int {
        var c = renk
        for (m in e.cocuklar()) {
            val v = (m.sayi("val") ?: 0.0) / 100000.0
            c = when (m.ad) {
                "alpha" -> argb((v * 255).roundToInt(), r(c), g(c), b(c))
                "alphaMod" -> argb((a(c) * v).roundToInt(), r(c), g(c), b(c))
                "alphaOff" -> argb(a(c) + (v * 255).roundToInt(), r(c), g(c), b(c))
                "lumMod", "lumOff", "satMod", "satOff", "hueMod", "hueOff", "lum", "sat", "hue" -> {
                    val hsl = rgbdenHsl(c)
                    when (m.ad) {
                        "lumMod" -> hsl[2] *= v
                        "lumOff" -> hsl[2] += v
                        "lum" -> hsl[2] = v
                        "satMod" -> hsl[1] *= v
                        "satOff" -> hsl[1] += v
                        "sat" -> hsl[1] = v
                        "hueMod" -> hsl[0] *= v
                        "hueOff" -> hsl[0] += (m.sayi("val") ?: 0.0) / 60000.0
                        "hue" -> hsl[0] = (m.sayi("val") ?: 0.0) / 60000.0
                    }
                    hsldenRgb(hsl[0], hsl[1].coerceIn(0.0, 1.0), hsl[2].coerceIn(0.0, 1.0), a(c))
                }
                "tint" -> kanallar(c) { k -> k * v + (1 - v) }
                "shade" -> kanallar(c) { k -> k * v }
                "comp" -> {
                    val hsl = rgbdenHsl(c)
                    hsldenRgb((hsl[0] + 180) % 360, hsl[1], hsl[2], a(c))
                }
                "inv" -> argb(a(c), 255 - r(c), 255 - g(c), 255 - b(c))
                "gray" -> {
                    val y = (0.299 * r(c) + 0.587 * g(c) + 0.114 * b(c)).roundToInt()
                    argb(a(c), y, y, y)
                }
                else -> c
            }
        }
        return c
    }

    /** Doğrusal ışık uzayında kanal işlemi (Office tint/shade böyle hesaplar). */
    private fun kanallar(c: Int, f: (Double) -> Double): Int {
        fun k(x: Int) = dogrusaldanSrgb(f(srgbdenDogrusal(x / 255.0)).coerceIn(0.0, 1.0))
        return argb(a(c), k(r(c)), k(g(c)), k(b(c)))
    }

    private fun srgbdenDogrusal(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun dogrusaldanSrgb(c: Double): Int {
        val v = if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055
        return (v.coerceIn(0.0, 1.0) * 255).roundToInt()
    }

    /** [ton(0-360), doygunluk(0-1), parlaklık(0-1)] */
    fun rgbdenHsl(c: Int): DoubleArray {
        val r = r(c) / 255.0; val g = g(c) / 255.0; val b = b(c) / 255.0
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        val l = (mx + mn) / 2
        if (mx == mn) return doubleArrayOf(0.0, 0.0, l)
        val d = mx - mn
        val s = if (l > 0.5) d / (2 - mx - mn) else d / (mx + mn)
        val h = when (mx) {
            r -> ((g - b) / d + (if (g < b) 6 else 0))
            g -> ((b - r) / d + 2)
            else -> ((r - g) / d + 4)
        } * 60
        return doubleArrayOf(h, s, l)
    }

    fun hsldenRgb(h0: Double, s: Double, l: Double, alfa: Int): Int {
        val h = ((h0 % 360) + 360) % 360 / 360
        if (s == 0.0) {
            val v = (l * 255).roundToInt(); return argb(alfa, v, v, v)
        }
        val q = if (l < 0.5) l * (1 + s) else l + s - l * s
        val p = 2 * l - q
        fun t(x0: Double): Int {
            var x = x0
            if (x < 0) x += 1
            if (x > 1) x -= 1
            val v = when {
                x < 1.0 / 6 -> p + (q - p) * 6 * x
                x < 1.0 / 2 -> q
                x < 2.0 / 3 -> p + (q - p) * (2.0 / 3 - x) * 6
                else -> p
            }
            return (v * 255).roundToInt()
        }
        return argb(alfa, t(h + 1.0 / 3), t(h), t(h - 1.0 / 3))
    }
}
