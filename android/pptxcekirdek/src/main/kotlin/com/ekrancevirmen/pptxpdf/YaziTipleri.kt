package com.ekrancevirmen.pptxpdf

/**
 * Office yazı tiplerini, uygulamayla gelen ölçü-uyumlu açık kaynak yazı tiplerine eşler.
 * Carlito = Calibri, Caladea = Cambria, Liberation = Arial / Times New Roman / Courier New ile aynı harf genişlikleri.
 * Böylece satırlar PowerPoint'teki ile aynı yerden kırılır.
 */
object YaziTipleri {
    enum class Aile(val dosya: String, val italikVar: Boolean = true) {
        CARLITO("Carlito"), CALADEA("Caladea"), SANS("LiberationSans"), SERIF("LiberationSerif"),
        MONO("LiberationMono", italikVar = false),
    }

    private val onbellek = HashMap<String, Aile>()

    fun aile(ad: String): Aile = onbellek.getOrPut(ad) {
        val a = ad.lowercase()
        when {
            a.startsWith("calibri") || a == "carlito" || a.startsWith("aptos") -> Aile.CARLITO
            a.startsWith("cambria") || a == "caladea" -> Aile.CALADEA
            a.contains("courier") || a.contains("consolas") || a.contains("mono") || a.contains("lucida console") -> Aile.MONO
            a.contains("times") || a.contains("georgia") || a.contains("garamond") || a.contains("palatino") ||
                a.contains("book antiqua") || a.contains("bookman") || a.contains("century schoolbook") ||
                a.contains("constantia") || a.contains("baskerville") || a.contains("didot") ||
                (a.contains("serif") && !a.contains("sans")) -> Aile.SERIF
            else -> Aile.SANS
        }
    }

    fun dosyaAdi(aile: Aile, kalin: Boolean, italik: Boolean): String {
        val stil = when {
            kalin && italik && aile.italikVar -> "BoldItalic"
            kalin -> "Bold"
            italik && aile.italikVar -> "Italic"
            else -> "Regular"
        }
        return "fontlar/${aile.dosya}-$stil.ttf"
    }
}
