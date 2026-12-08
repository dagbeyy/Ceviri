package com.ekrancevirmen

import java.io.BufferedReader

/**
 * Deyimleri çeviriden önce düz anlamlarıyla değiştirir: telefondaki çevirmen deyimleri
 * kelimesi kelimesine çeviriyor ("piece of cake" → "pasta parçası"). Anlam aynı dilde
 * (İngilizce) yazıldığı için hedef dil ne olursa olsun işe yarar.
 *
 * Android'den bağımsızdır (birim testleri gerçek listeyle çalışır).
 */
class Deyimler private constructor(private val kurallar: List<Pair<Regex, String>>) {

    companion object {
        /** Satır biçimi: "deyim|anlam", sonunda $ olan deyim sadece söz sonunda geçerse. '#' yorum. */
        fun oku(okuyucu: BufferedReader): Deyimler {
            val liste = ArrayList<Triple<String, Boolean, String>>()
            okuyucu.forEachLine { satir ->
                val t = satir.trim()
                if (t.isEmpty() || t.startsWith("#")) return@forEachLine
                val i = t.indexOf('|')
                if (i <= 0) return@forEachLine
                var deyim = t.substring(0, i).trim().lowercase()
                val sonda = deyim.endsWith("$")
                if (sonda) deyim = deyim.dropLast(1).trim()
                if (deyim.isNotEmpty()) liste += Triple(deyim, sonda, t.substring(i + 1).trim())
            }
            // Uzun deyimler önce ("what the hell", "the hell"dan önce)
            liste.sortByDescending { it.first.length }
            return Deyimler(liste.map { (deyim, sonda, anlam) -> desen(deyim, sonda) to anlam })
        }

        private fun desen(deyim: String, sonda: Boolean): Regex {
            val govde = deyim.split(Regex("\\s+")).joinToString("\\s+") { kelime ->
                // ' ve ’ aynı sayılsın, - ile boşluk da
                kelime.map { c ->
                    when (c) {
                        '\'' -> "['’]"
                        '-' -> "[-\\s]"
                        else -> Regex.escape(c.toString())
                    }
                }.joinToString("")
            }
            val son = if (sonda) "(?=\\s*(?:[.!?,…~]|$))" else "(?![\\p{L}'’])"
            return Regex("(?<![\\p{L}'’])$govde$son", RegexOption.IGNORE_CASE)
        }
    }

    fun ac(metin: String): String {
        var t = metin
        for ((desen, anlam) in kurallar) {
            if (!desen.containsMatchIn(t)) continue
            t = desen.replace(t) { m ->
                if (anlam.isNotEmpty() && m.value.first().isUpperCase()) anlam.replaceFirstChar { it.uppercase() } else anlam
            }
        }
        return t.replace(Regex("\\s{2,}"), " ").replace(Regex("\\s+([,.!?])"), "$1").trim()
    }
}
