package com.ekrancevirmen.pptxpdf

/*
 * Çizime hazır, çözülmüş slayt modeli. Bütün ölçüler punto (1/72 inç) cinsinden.
 * Kalıtım (slayt -> düzen -> asıl slayt -> tema) okuyucuda çözülür; çizici sadece bunu çizer.
 */

class Sunum(val genislik: Double, val yukseklik: Double, val slaytlar: List<Slayt>)

class Slayt(val no: Int, val gizli: Boolean, val arkaplan: Dolgu?, val ogeler: List<Oge>)

/** g = genişlik, h = yükseklik */
class Kutu(val x: Double, val y: Double, val g: Double, val h: Double) {
    val sag get() = x + g
    val alt get() = y + h
}

/** Öğenin yerleşimi: kutu, derece cinsinden dönüş ve aynalama. */
class Donusum(val kutu: Kutu, val donus: Double = 0.0, val yatayAyna: Boolean = false, val dikeyAyna: Boolean = false)

sealed class Dolgu {
    class Duz(val renk: Int) : Dolgu()
    class Gradyan(
        val duraklar: List<Pair<Double, Int>>, // konum (0-1), renk
        val aci: Double,                        // derece, 0 = soldan sağa
        val dairesel: Boolean,
    ) : Dolgu()
    class Resim(val resim: ResimVerisi, val kirpma: Kirpma, val saydamlik: Double, val doseme: Boolean) : Dolgu()
}

/** Resim baytları ve tekrar kullanım için zip içindeki adı. */
class ResimVerisi(val ad: String, val veri: () -> ByteArray?)

/** Kenarlardan kırpma oranları (0-1). Negatif değer resmi küçültür. */
class Kirpma(val sol: Double = 0.0, val ust: Double = 0.0, val sag: Double = 0.0, val alt: Double = 0.0) {
    val bos get() = sol == 0.0 && ust == 0.0 && sag == 0.0 && alt == 0.0
}

enum class OkUcu { YOK, UCGEN, OK, OVAL, ELMAS }

class Cizgi(
    val renk: Int,
    val kalinlik: Double,
    val kesikler: DoubleArray? = null, // kalınlığa göre değil, punto cinsinden
    val basUcu: OkUcu = OkUcu.YOK,
    val sonUcu: OkUcu = OkUcu.YOK,
)

/**
 * Mutlak (öğe kutusuna göre punto) yol komutları.
 * dolgu: null = dolgusuz, "norm" = normal, "darken"/"darkenLess"/"lighten"/"lightenLess" = gölgeli.
 */
class Yol(val komutlar: List<YolKomutu>, val dolgu: String? = "norm", val cizgili: Boolean = true)

sealed class YolKomutu {
    class Git(val x: Double, val y: Double) : YolKomutu()
    class Cizgi(val x: Double, val y: Double) : YolKomutu()
    class Egri(val x1: Double, val y1: Double, val x2: Double, val y2: Double, val x: Double, val y: Double) : YolKomutu()
    object Kapat : YolKomutu()
}

/** Hazır şekil adı + ayar değerleri (avLst formülleri) ya da custGeom öğesi. Çizimde SekilMotoru hesaplar. */
sealed class Geometri {
    class Hazir(val ad: String, val ayarlar: Map<String, String>) : Geometri()
    class Ozel(val tanim: org.w3c.dom.Element) : Geometri()
}

sealed class Oge {
    abstract val donusum: Donusum
}

class SekilOge(
    override val donusum: Donusum,
    val geometri: Geometri,
    val dolgu: Dolgu?,
    val cizgi: Cizgi?,
    val metin: MetinGovdesi?,
    /** Metin kutusu (txXfrm gibi) farklıysa; yoksa şeklin kendi kutusu. */
    val metinKutusu: Kutu? = null,
) : Oge()

class GrupOge(
    override val donusum: Donusum,
    val cocukKutu: Kutu, // chOff/chExt
    val ogeler: List<Oge>,
) : Oge()

class TabloOge(
    override val donusum: Donusum,
    val sutunlar: List<Double>,
    val satirlar: List<TabloSatiri>,
) : Oge()

class TabloSatiri(val yukseklik: Double, val hucreler: List<Hucre>)

class Hucre(
    val metin: MetinGovdesi?,
    val dolgu: Dolgu?,
    val sol: Cizgi?, val ust: Cizgi?, val sag: Cizgi?, val alt: Cizgi?,
    val yatayBirlesim: Int = 1, val dikeyBirlesim: Int = 1,
    val birlesmisDevami: Boolean = false, // hMerge/vMerge: başka hücrenin parçası
)

enum class DikeyHiza { UST, ORTA, ALT }
enum class YatayHiza { SOL, ORTA, SAG, IKI_YANA }

class MetinGovdesi(
    val paragraflar: List<Paragraf>,
    val sol: Double, val ust: Double, val sag: Double, val alt: Double,
    val dikeyHiza: DikeyHiza,
    val sar: Boolean,
    val yaziOlcegi: Double,     // normAutofit fontScale (0-1)
    val satirAzaltma: Double,   // normAutofit lnSpcReduction (0-1)
    val sigdir: Boolean,        // normAutofit var: taşarsa küçült
    val dikey: Int,             // 0 yatay, 90 aşağı doğru, 270 yukarı doğru
    val ortalanmis: Boolean = false, // anchorCtr
)

class Aralik(val yuzde: Double? = null, val punto: Double? = null)

class Madde(val metin: String, val stil: YaziStili, val resim: ResimVerisi? = null)

class Paragraf(
    val parcalar: List<Parca>,
    val hiza: YatayHiza,
    val solGirinti: Double,
    val ilkSatir: Double,  // indent (genelde madde için negatif)
    val satirAraligi: Aralik,
    val once: Aralik,
    val sonra: Aralik,
    val madde: Madde?,
    val bosStil: YaziStili, // boş paragrafın yüksekliği için
    val sekmeler: List<Double> = emptyList(),
    val varsayilanSekme: Double = 72.0,
)

class Parca(val metin: String, val stil: YaziStili)

data class YaziStili(
    val boyut: Double,
    val aile: String,
    val kalin: Boolean = false,
    val italik: Boolean = false,
    val altiCizili: Boolean = false,
    val ustuCizili: Boolean = false,
    val renk: Int = Renk.SIYAH,
    val harfAraligi: Double = 0.0, // punto
    val taban: Double = 0.0,       // üst/alt simge: yazı boyutuna oranı (+ yukarı)
    val vurgu: Int? = null,        // highlight arka planı
) {
    /** Çizimde kullanılacak gerçek boyut (simgelerde küçülür). */
    val etkinBoyut get() = if (taban != 0.0) boyut * 2 / 3 else boyut
}

enum class GrafikTuru { SUTUN, CUBUK, CIZGI, ALAN, PASTA, HALKA, NOKTA }

class Seri(val ad: String, val degerler: List<Double?>, val renk: Int, val noktaRenkleri: Map<Int, Int>, val yumusak: Boolean = false)

class GrafikOge(
    override val donusum: Donusum,
    val tur: GrafikTuru,
    val yigin: String,              // clustered, stacked, percentStacked, standard
    val kategoriler: List<String>,
    val seriler: List<Seri>,
    val baslik: String?,
    val gostergeKonumu: String?,    // r, b, t, l ya da null (yok)
    val degerEtiketi: Boolean,
    val yuzdeEtiketi: Boolean,
    val izgara: Boolean,
    val sayiBicimi: String?,
    val yaziBoyutu: Double,
    val yaziRengi: Int,
    val arkaplan: Dolgu?,
    val cerceve: Cizgi?,
    val aile: String,
) : Oge()
