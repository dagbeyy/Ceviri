package com.ekrancevirmen.pptxpdf

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Çözülmüş slayt modelini bir Tuval'e çizer. */
class SlaytCizici(private val t: Tuval, private val motor: SekilMotoru) {

    private val metin = MetinDizici(t)
    private val grafik = GrafikCizici(t, metin)

    /** Çizilemeyen öğe sayısı (son çizilen slayt için). */
    var hatalar = 0
        private set

    /** Hata ayıklama için: çizilemeyen öğenin nedeni. */
    var hataDinleyici: ((Throwable) -> Unit)? = null

    fun ciz(slayt: Slayt, genislik: Double, yukseklik: Double) {
        hatalar = 0
        val tum = Kutu(0.0, 0.0, genislik, yukseklik)
        t.doldur(Yollar.dikdortgen(tum), Dolgu.Duz(Renk.BEYAZ), tum)
        slayt.arkaplan?.let { dolgu(SekilMotoru.dikdortgen(genislik, yukseklik), it, tum) }
        for (o in slayt.ogeler) oge(o) { it }
    }

    /** harita: grup içindeki öğelerin kutusunu slayt koordinatlarına çevirir. */
    private fun oge(o: Oge, harita: (Kutu) -> Kutu) {
        t.kaydet()
        try {
            when (o) {
                is SekilOge -> sekil(o, harita)
                is GrupOge -> grup(o, harita)
                is TabloOge -> tablo(o, harita)
                is GrafikOge -> {
                    val k = harita(o.donusum.kutu)
                    yerlestir(k, o.donusum, false)
                    grafik.ciz(o, Kutu(0.0, 0.0, k.g, k.h))
                }
            }
        } catch (e: Exception) {
            hatalar++; hataDinleyici?.invoke(e)
        } catch (e: OutOfMemoryError) {
            hatalar++; hataDinleyici?.invoke(e)
        } finally {
            t.geriYukle()
        }
    }

    /** Tuvali öğenin sol üst köşesine taşır, döndürür ve aynalar. Sonra (0,0)-(g,h) yerel koordinattır. */
    private fun yerlestir(k: Kutu, d: Donusum, aynala: Boolean) {
        t.tasi(k.x + k.g / 2, k.y + k.h / 2)
        if (d.donus != 0.0) t.dondur(d.donus)
        if (aynala && (d.yatayAyna || d.dikeyAyna)) t.olcekle(if (d.yatayAyna) -1.0 else 1.0, if (d.dikeyAyna) -1.0 else 1.0)
        t.tasi(-k.g / 2, -k.h / 2)
    }

    private fun sekil(o: SekilOge, harita: (Kutu) -> Kutu) {
        val k = harita(o.donusum.kutu)
        val g = max(k.g, 0.0); val h = max(k.h, 0.0)
        val sonuc = motor.hesapla(o.geometri, g, h)
        val yerel = Kutu(0.0, 0.0, g, h)

        t.kaydet()
        yerlestir(k, o.donusum, true)
        o.dolgu?.let { d -> for (y in sonuc.yollar) if (y.dolgu != null) dolgu(y, d, yerel) }
        o.cizgi?.let { c ->
            for (y in sonuc.yollar) if (y.cizgili) {
                t.ciz(y, c)
                okUclari(y, c)
            }
        }
        t.geriYukle()

        val m = o.metin ?: return
        if (m.paragraflar.all { it.parcalar.isEmpty() }) return
        t.kaydet()
        // Yazı aynalanmaz; dikey aynalamada PowerPoint yazıyı ters çevirir
        yerlestir(k, Donusum(o.donusum.kutu, o.donusum.donus + if (o.donusum.dikeyAyna) 180.0 else 0.0), false)
        metin.ciz(m, o.metinKutusu ?: sonuc.metinKutusu)
        t.geriYukle()
    }

    private fun dolgu(y: Yol, d: Dolgu, kutu: Kutu) {
        when (d) {
            is Dolgu.Resim -> {
                t.kaydet()
                t.kirp(y)
                val k = d.kirpma
                val gw = 1 - k.sol - k.sag; val gh = 1 - k.ust - k.alt
                if (gw > 0 && gh > 0) {
                    val tamG = kutu.g / gw; val tamH = kutu.h / gh
                    val hedef = Kutu(kutu.x - k.sol * tamG, kutu.y - k.ust * tamH, tamG, tamH)
                    t.resim(d.resim, hedef, d.saydamlik)
                }
                t.geriYukle()
            }
            is Dolgu.Duz -> t.doldur(y, Dolgu.Duz(golgele(d.renk, y.dolgu)), kutu)
            is Dolgu.Gradyan -> {
                if (y.dolgu == "norm" || y.dolgu == null) t.doldur(y, d, kutu)
                else t.doldur(y, Dolgu.Gradyan(d.duraklar.map { it.first to golgele(it.second, y.dolgu) }, d.aci, d.dairesel), kutu)
            }
        }
    }

    /** Küp, silindir gibi şekillerin gölgeli yüzleri. */
    private fun golgele(renk: Int, mod: String?): Int {
        val f = when (mod) { "darken" -> 0.6; "darkenLess" -> 0.8; "lighten" -> -0.6; "lightenLess" -> -0.8; else -> return renk }
        fun k(x: Int) = if (f > 0) (x * f).toInt() else (x + (255 - x) * (1 + f)).toInt()
        return Renk.argb(Renk.a(renk), k(Renk.r(renk)), k(Renk.g(renk)), k(Renk.b(renk)))
    }

    private fun okUclari(y: Yol, c: Cizgi) {
        if (c.basUcu == OkUcu.YOK && c.sonUcu == OkUcu.YOK) return
        if (y.komutlar.any { it is YolKomutu.Kapat }) return
        val noktalar = ArrayList<DoubleArray>()
        for (k in y.komutlar) when (k) {
            is YolKomutu.Git -> noktalar.add(doubleArrayOf(k.x, k.y))
            is YolKomutu.Cizgi -> noktalar.add(doubleArrayOf(k.x, k.y))
            is YolKomutu.Egri -> { noktalar.add(doubleArrayOf(k.x1, k.y1)); noktalar.add(doubleArrayOf(k.x2, k.y2)); noktalar.add(doubleArrayOf(k.x, k.y)) }
            YolKomutu.Kapat -> {}
        }
        if (noktalar.size < 2) return
        fun uc(tur: OkUcu, uc: DoubleArray, onceki: DoubleArray) {
            if (tur == OkUcu.YOK) return
            val a = atan2(uc[1] - onceki[1], uc[0] - onceki[0])
            val boy = max(c.kalinlik * 3, 4.5)
            val en = boy / 2
            fun n(ileri: Double, yan: Double) = doubleArrayOf(
                uc[0] - ileri * cos(a) - yan * sin(a), uc[1] - ileri * sin(a) + yan * cos(a))
            val yol = when (tur) {
                OkUcu.OVAL -> Yollar.elips(Kutu(uc[0] - en, uc[1] - en, boy, boy))
                OkUcu.ELMAS -> {
                    val p1 = n(-en, 0.0); val p2 = n(0.0, en); val p3 = n(en, 0.0); val p4 = n(0.0, -en)
                    Yol(listOf(YolKomutu.Git(p1[0], p1[1]), YolKomutu.Cizgi(p2[0], p2[1]), YolKomutu.Cizgi(p3[0], p3[1]),
                        YolKomutu.Cizgi(p4[0], p4[1]), YolKomutu.Kapat))
                }
                else -> {
                    val p1 = n(boy, en); val p2 = n(boy, -en)
                    Yol(listOf(YolKomutu.Git(uc[0], uc[1]), YolKomutu.Cizgi(p1[0], p1[1]), YolKomutu.Cizgi(p2[0], p2[1]), YolKomutu.Kapat))
                }
            }
            t.doldur(yol, Dolgu.Duz(c.renk), Kutu(uc[0] - boy, uc[1] - boy, boy * 2, boy * 2))
        }
        uc(c.sonUcu, noktalar.last(), noktalar.lastOrNull { !it.contentEquals(noktalar.last()) } ?: noktalar[0])
        uc(c.basUcu, noktalar.first(), noktalar.firstOrNull { !it.contentEquals(noktalar.first()) } ?: noktalar[1])
    }

    private fun grup(o: GrupOge, harita: (Kutu) -> Kutu) {
        val k = harita(o.donusum.kutu)
        val ck = o.cocukKutu
        // Grubu kendi merkezinde döndür/aynala; çocukların kutularını grup kutusuna eşle (yazı ölçeklenmez)
        yerlestir(k, o.donusum, true)
        val sx = if (ck.g > 0) k.g / ck.g else 1.0
        val sy = if (ck.h > 0) k.h / ck.h else 1.0
        val ic: (Kutu) -> Kutu = { c -> Kutu((c.x - ck.x) * sx, (c.y - ck.y) * sy, c.g * sx, c.h * sy) }
        for (c in o.ogeler) oge(c, ic)
    }

    private fun tablo(o: TabloOge, harita: (Kutu) -> Kutu) {
        val k = harita(o.donusum.kutu)
        yerlestir(k, o.donusum, false)
        val n = o.sutunlar.size
        if (n == 0 || o.satirlar.isEmpty()) return
        val xler = DoubleArray(n + 1)
        for (i in 0 until n) xler[i + 1] = xler[i] + o.sutunlar[i]

        // Satırlar, içindeki yazıya göre büyür
        val yukseklikler = o.satirlar.map { it.yukseklik }.toDoubleArray()
        for ((r, satir) in o.satirlar.withIndex()) for ((c, h) in satir.hucreler.withIndex()) {
            if (h.birlesmisDevami || h.dikeyBirlesim > 1 || c >= n) continue
            val m = h.metin ?: continue
            val g = xler[minOf(n, c + h.yatayBirlesim)] - xler[c]
            yukseklikler[r] = max(yukseklikler[r], metin.yukseklik(m, g))
        }
        val yler = DoubleArray(o.satirlar.size + 1)
        for (i in yukseklikler.indices) yler[i + 1] = yler[i] + yukseklikler[i]

        fun hucreKutusu(r: Int, c: Int, h: Hucre): Kutu {
            val c2 = minOf(n, c + h.yatayBirlesim); val r2 = minOf(o.satirlar.size, r + h.dikeyBirlesim)
            return Kutu(xler[c], yler[r], xler[c2] - xler[c], yler[r2] - yler[r])
        }
        // Dolgular ve yazılar
        for ((r, satir) in o.satirlar.withIndex()) for ((c, h) in satir.hucreler.withIndex()) {
            if (h.birlesmisDevami || c >= n) continue
            val hk = hucreKutusu(r, c, h)
            h.dolgu?.let { dolgu(Yollar.dikdortgen(hk), it, hk) }
            h.metin?.let { metin.ciz(it, hk) }
        }
        // Kenarlıklar en üstte
        for ((r, satir) in o.satirlar.withIndex()) for ((c, h) in satir.hucreler.withIndex()) {
            if (h.birlesmisDevami || c >= n) continue
            val hk = hucreKutusu(r, c, h)
            h.ust?.let { t.ciz(Yollar.cizgi(hk.x, hk.y, hk.sag, hk.y), it) }
            h.alt?.let { t.ciz(Yollar.cizgi(hk.x, hk.alt, hk.sag, hk.alt), it) }
            h.sol?.let { t.ciz(Yollar.cizgi(hk.x, hk.y, hk.x, hk.alt), it) }
            h.sag?.let { t.ciz(Yollar.cizgi(hk.sag, hk.y, hk.sag, hk.alt), it) }
        }
    }
}
