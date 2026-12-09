package com.ekrancevirmen

import java.io.BufferedReader
import kotlin.math.abs
import kotlin.math.min

/**
 * OCR'ın yanlış okuduğu kelimeleri sözlükteki en yakın kelimeyle düzeltir.
 *
 * Manga/çizgi roman fontlarında harfler sık karışır: I → T/L ("THIS" → "THLS"),
 * G → C ("FIGHTING" → "FCHTTNG"), I hiç okunmaz. Bu karışıklıklar ucuz, diğer değişiklikler
 * pahalı sayılarak (ağırlıklı düzenleme uzaklığı) en yakın sözlük kelimesi bulunur.
 * Sözlükte olan kelimelere ve rakam içerenlere dokunulmaz.
 *
 * Android'den bağımsızdır (birim testleri gerçek sözlükle çalışır).
 */
class YazimDuzeltici private constructor(
    /** kelime → sıklık sınıfı (0 = en yaygın) */
    private val sozluk: HashMap<String, Int>,
) {
    /** Uzunluk ve ilk harfe göre gruplanmış kelimeler: sadece ilgili gruplar taranır. */
    private val gruplar: Array<HashMap<Char, List<String>>>
    private val onbellek = object : LinkedHashMap<String, String?>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String?>) = size > 2000
    }

    init {
        val g = Array(EN_UZUN + 4) { HashMap<Char, ArrayList<String>>() }
        for (k in sozluk.keys) if (k.length < g.size) g[k.length].getOrPut(k[0]) { ArrayList() } += k
        // Yaygın kelimeler önce: eşitlikte yaygın olan kazansın
        gruplar = Array(g.size) { i ->
            HashMap<Char, List<String>>().apply { for ((c, l) in g[i]) put(c, l.sortedBy { sozluk[it] }) }
        }
    }

    companion object {
        private const val EN_UZUN = 24

        /** Satır başı '#' sıklık sınıfı başlatır, diğer satırlar küçük harfli kelime. */
        fun oku(okuyucu: BufferedReader): YazimDuzeltici {
            val s = HashMap<String, Int>(80_000)
            var sinif = 0
            okuyucu.forEachLine { satir ->
                when {
                    satir.isEmpty() -> Unit
                    satir[0] == '#' -> sinif = satir.substring(1).toIntOrNull() ?: sinif
                    else -> s.putIfAbsent(satir, sinif)
                }
            }
            return YazimDuzeltici(s)
        }

        fun kelimelerden(kelimeler: Map<String, Int>) = YazimDuzeltici(HashMap(kelimeler))

        /** OCR'ın birbirine karıştırdığı harf çiftleri (küçük harf). */
        private val KARISAN: Set<String> = listOf(
            "it", "il", "ij", "lt", "jl", "ir", "fi", "ft",
            "cg", "gq", "oq", "od", "ce", "fp", "uy", "nv", "fr", "mv", "mw", "hk",
            "uv", "nh", "mn", "rn", "vy", "sz", "bh", "pr", "ao", "jw",
        ).map { if (it[0] <= it[1]) it else "${it[1]}${it[0]}" }.toSet()   // her çift sıralı

        /** Bir harfle karışan harfler (kendisi dahil). */
        private val ESLER: Map<Char, CharArray> = ('a'..'z').associateWith { a ->
            ('a'..'z').filter { b -> karisir(a, b) }.toCharArray()
        }

        private fun karisir(a: Char, b: Char): Boolean {
            if (a == b) return true
            return (if (a < b) "$a$b" else "$b$a") in KARISAN
        }

        private fun degistirme(a: Char, b: Char) = when {
            a == b -> 0f
            karisir(a, b) -> 0.4f
            else -> 1.2f
        }

        /** Okunmayan/fazladan okunan harf: ince harfler (i, l, t) kolay kaybolur. */
        private fun eksikFazla(c: Char) = if (c == 'i' || c == 'l' || c == 't' || c == '\'') 0.5f else 1.1f
    }

    fun iceriyor(kelime: String) = sozluk.containsKey(kelime.lowercase())

    /**
     * Bir metindeki tüm kelimeleri gerekirse düzeltir.
     * @param supheli OCR bu metinden emin değilse true: daha cesur düzeltme yapılır.
     */
    fun duzelt(metin: String, supheli: Boolean = true): String =
        Regex("[\\p{L}'’]+").replace(metin) { m ->
            // Cesur düzeltme sadece TAMAMI BÜYÜK harfli kelimede (manga/çizgi roman fontu).
            // Normal ya da el yazısı stilindeki metinde sadece tek harf karışıklığı.
            val buyuk = m.value.count { it.isLetter() } >= 2 && m.value.none { it.isLowerCase() }
            kelimeyiDuzelt(m.value, supheli && buyuk)
        }

    /**
     * Satır düzeyinde noktalama: manga fontunda ünlem "/" ya da "|" okunuyor ("PLAYERS /").
     * Sadece büyük harfli satırda (normal yazıda / gerçek bir eğik çizgi olabilir).
     */
    fun noktalama(satir: String): String {
        val harfler = satir.filter { it.isLetter() }
        if (harfler.length < 3 || harfler.count { it.isUpperCase() } * 10 < harfler.length * 9) return satir
        return satir.replace(Regex("(?<=\\p{L})\\s?[/|](?=\\s|$)"), "!")
    }

    private fun kelimeyiDuzelt(kelime: String, supheli: Boolean): String {
        val kucuk = kelime.lowercase().replace('’', '\'')
        if (kucuk.length == 1) {
            // Tek başına T/L/J/l çoğunlukla "I"
            return if (kucuk[0] in "tlj" && kelime[0].isUpperCase() && supheli) "I" else kelime
        }
        if (!supheli && kucuk.length <= 2) {
            // Kısa, normal yazılı kelimeye dokunma (isim, kısaltma, el yazısı)
            return kelime
        }
        if (sozluk.containsKey(kucuk) || kucuk.length > EN_UZUN) return kelime
        // Kesme işaretli halleri: "DON'T" sözlükte, "PLAYER'S" → "player" + 's
        val kesme = kucuk.indexOf('\'')
        if (kesme > 0 && sozluk.containsKey(kucuk.substring(0, kesme))) return kelime
        val anahtar = if (supheli) kucuk else "!$kucuk"
        val aday = synchronized(onbellek) {
            if (onbellek.containsKey(anahtar)) onbellek[anahtar]
            else (if (supheli) enYakin(kucuk, true) else hizliAday(kucuk)).also { onbellek[anahtar] = it }
        } ?: return kelime
        return buyukKucukKoru(kelime, aday)
    }

    private fun buyukKucukKoru(orijinal: String, aday: String): String {
        val harfler = orijinal.filter { it.isLetter() }
        return when {
            harfler.length >= 2 && harfler.all { it.isUpperCase() } -> aday.uppercase()
            orijinal.first().isUpperCase() -> aday.replaceFirstChar { it.uppercase() }
            else -> aday
        }
    }

    /**
     * Okuma motoru kelimeden eminse: sadece tek harf karışıklığı ya da tek ince harf eksikliği
     * denenir (tüm sözlüğü taramadan, birkaç sözlük sorgusuyla).
     */
    private fun hizliAday(k: String): String? {
        if (k.length <= 2) return null
        var enIyi: String? = null
        fun dene(w: String) {
            val s = sozluk[w] ?: return
            if (enIyi == null || s < sozluk[enIyi!!]!!) enIyi = w
        }
        val sb = StringBuilder(k)
        for (i in k.indices) {
            val o = k[i]
            for (e in ESLER[o] ?: continue) {
                if (e == o) continue
                sb.setCharAt(i, e); dene(sb.toString())
            }
            sb.setCharAt(i, o)
        }
        for (i in 1..k.length) dene(k.substring(0, i) + "i" + k.substring(i))
        return enIyi
    }

    /** En yakın sözlük kelimesi; yeterince yakın yoksa null. */
    private fun enYakin(k: String, supheli: Boolean): String? {
        // Uzun kelimelerde daha çok hata kabul edilir. Emin olunan okumada sadece küçük düzeltme.
        // Kısa kelimelerde (HP, OK…) sadece harf karışıklığı düzeltilir.
        val esik = when {
            k.length <= 3 -> 0.45f
            // Kısa kelimede tek bir "gerçek" harf değişikliği bile başka kelime yapar (fuck → puck):
            // sadece karışan/ince harf düzeltmeleri
            k.length <= 5 -> if (supheli) 0.9f else 0.45f
            supheli -> maxOf(0.8f, k.length * 0.3f).coerceAtMost(3f)
            else -> 0.8f
        }
        var enIyi: String? = null
        var enIyiPuan = Float.MAX_VALUE
        var ikinciPuan = Float.MAX_VALUE
        val dMin = (k.length - 3).coerceAtLeast(2)
        val dMax = (k.length + 3).coerceAtMost(gruplar.size - 1)
        // OCR ilk harfi pek kaçırmaz: sadece ilk harfi uyuşan/karışan ya da ince harfle başlayan
        // kelimelere bak (Luffy ≠ fluffy; hem de çok daha hızlı)
        val ilkler = HashSet<Char>()
        ESLER[k[0]]?.let { for (c in it) ilkler += c }
        ilkler += k[0]; ilkler += 'i'; ilkler += 'l'; ilkler += 't'
        for (u in dMin..dMax) for (ilk in ilkler) {
            for (w in gruplar[u][ilk] ?: continue) {
                // Sıklık cezası: nadir kelimeler ancak belirgin şekilde daha yakınsa seçilir
                val ceza = sozluk[w]!! * 0.08f
                val sinir = min(esik, enIyiPuan) + 0.3f - ceza
                if (sinir <= 0f) continue
                val d = uzaklik(k, w, sinir) + ceza
                if (d < enIyiPuan) { ikinciPuan = enIyiPuan; enIyiPuan = d; enIyi = w }
                else if (d < ikinciPuan) ikinciPuan = d
            }
        }
        if (enIyi == null || enIyiPuan > esik) return null
        // İki aday neredeyse eşitse tahmin etme (yanlış düzeltme, düzeltmemekten kötü)
        if (ikinciPuan - enIyiPuan < 0.15f && abs(enIyi.length - k.length) > 0) return null
        return enIyi
    }

    /** Ağırlıklı düzenleme uzaklığı; [sinir]'i aşacağı anlaşılınca erken çıkar. */
    private fun uzaklik(a: String, b: String, sinir: Float): Float {
        val n = a.length
        val m = b.length
        var onceki = FloatArray(m + 1)
        var simdi = FloatArray(m + 1)
        for (j in 1..m) onceki[j] = onceki[j - 1] + eksikFazla(b[j - 1])
        for (i in 1..n) {
            simdi[0] = onceki[0] + eksikFazla(a[i - 1])
            var satirMin = simdi[0]
            for (j in 1..m) {
                val v = minOf(
                    onceki[j - 1] + degistirme(a[i - 1], b[j - 1]),
                    onceki[j] + eksikFazla(a[i - 1]),
                    simdi[j - 1] + eksikFazla(b[j - 1]),
                )
                simdi[j] = v
                if (v < satirMin) satirMin = v
            }
            if (satirMin > sinir) return Float.MAX_VALUE
            val g = onceki; onceki = simdi; simdi = g
        }
        return onceki[m]
    }
}
