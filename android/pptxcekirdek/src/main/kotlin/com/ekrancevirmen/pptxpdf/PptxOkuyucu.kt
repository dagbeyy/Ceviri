package com.ekrancevirmen.pptxpdf

import org.w3c.dom.Element
import java.io.Closeable
import java.io.File
import java.util.zip.ZipFile

/**
 * PPTX dosyasını (zip + XML) okuyup çizime hazır slayt modeline çevirir.
 * Slaytlar tek tek okunur; böylece büyük sunumlarda bellek dolmaz ve bir slayttaki hata ötekileri bozmaz.
 */
class PptxOkuyucu(dosya: File) : Closeable {

    class Iliski(val hedef: String, val tur: String, val harici: Boolean)

    /** Bir XML parçası (slayt, düzen, asıl slayt…) ve ilişkileri. */
    class XmlParcasi(val ad: String, val kok: Element, val iliskiler: Map<String, Iliski>) {
        fun hedef(id: String?): String? = id?.let { iliskiler[it] }?.takeIf { !it.harici }?.hedef
    }

    private class SlaytBilgisi(val ad: String, val gizli: Boolean)

    private val zip = ZipFile(dosya)
    private val xmlOnbellek = HashMap<String, Element?>()
    private val parcaOnbellek = HashMap<String, XmlParcasi?>()
    private val temaOnbellek = HashMap<String, Tema>()

    /** Desteklenmeyen öğeler ("grafik", "EMF resim"…) ve sayıları. */
    val uyarilar = LinkedHashMap<String, Int>()
    internal fun uyar(neden: String) { uyarilar[neden] = (uyarilar[neden] ?: 0) + 1 }

    val genislik: Double
    val yukseklik: Double
    private val slaytlar: List<SlaytBilgisi>
    private val sunumParcasi: XmlParcasi
    internal val varsayilanMetinStili: Element?
    internal val tabloStilleri: Map<String, Element>

    init {
        val sunumAdi = iliskiler("").values.firstOrNull { it.tur.endsWith("/officeDocument") }?.hedef
            ?: "ppt/presentation.xml"
        sunumParcasi = parca(sunumAdi) ?: throw GecersizDosya()
        val sz = sunumParcasi.kok.cocuk("sldSz")
        genislik = (sz?.sayi("cx") ?: 9144000.0) / EMU
        yukseklik = (sz?.sayi("cy") ?: 6858000.0) / EMU
        slaytlar = sunumParcasi.kok.cocuk("sldIdLst")?.cocuklar("sldId")?.mapNotNull { s ->
            val ad = sunumParcasi.hedef(s.iliski("id")) ?: return@mapNotNull null
            val kok = xml(ad) ?: return@mapNotNull null
            SlaytBilgisi(ad, kok.mantik("show") == false)
        } ?: emptyList()
        varsayilanMetinStili = sunumParcasi.kok.cocuk("defaultTextStyle")
        tabloStilleri = sunumParcasi.iliskiler.values.firstOrNull { it.tur.endsWith("/tableStyles") }
            ?.let { xml(it.hedef) }?.cocuklar("tblStyle")
            ?.associateBy { it.nitelik("styleId") ?: "" } ?: emptyMap()
    }

    class GecersizDosya : Exception("Bu dosya bir PowerPoint (.pptx) sunumu değil.")

    val slaytSayisi get() = slaytlar.size
    fun gizliMi(i: Int) = slaytlar[i].gizli

    override fun close() = zip.close()

    // ------------------------------------------------------------------ Zip ve ilişkiler

    fun bayt(ad: String): ByteArray? {
        val e = zip.getEntry(ad) ?: return null
        return synchronized(zip) { zip.getInputStream(e).use { it.readBytes() } }
    }

    fun xml(ad: String): Element? = xmlOnbellek.getOrPut(ad) {
        bayt(ad)?.let { try { Xml.oku(it) } catch (_: Exception) { null } }
    }

    fun iliskiler(parcaAdi: String): Map<String, Iliski> {
        val klasor = parcaAdi.substringBeforeLast('/', "")
        val dosya = parcaAdi.substringAfterLast('/')
        val relsAdi = (if (klasor.isEmpty()) "" else "$klasor/") + "_rels/$dosya.rels"
        val kok = xml(relsAdi) ?: return emptyMap()
        return kok.cocuklar("Relationship").associate { r ->
            val harici = r.nitelik("TargetMode") == "External"
            val hedef = r.nitelik("Target") ?: ""
            (r.nitelik("Id") ?: "") to Iliski(if (harici) hedef else yolCoz(klasor, hedef), r.nitelik("Type") ?: "", harici)
        }
    }

    private fun yolCoz(klasor: String, hedef: String): String {
        val parcalar = ArrayList<String>()
        val tam = if (hedef.startsWith("/")) hedef.substring(1) else if (klasor.isEmpty()) hedef else "$klasor/$hedef"
        for (p in tam.split('/')) when (p) {
            "", "." -> {}
            ".." -> if (parcalar.isNotEmpty()) parcalar.removeAt(parcalar.size - 1)
            else -> parcalar.add(p)
        }
        return parcalar.joinToString("/")
    }

    fun parca(ad: String): XmlParcasi? = parcaOnbellek.getOrPut(ad) {
        xml(ad)?.let { XmlParcasi(ad, it, iliskiler(ad)) }
    }

    private fun iliskiliParca(p: XmlParcasi, turSonu: String): XmlParcasi? =
        p.iliskiler.values.firstOrNull { it.tur.endsWith(turSonu) && !it.harici }?.let { parca(it.hedef) }

    private fun tema(asil: XmlParcasi): Tema {
        val ad = asil.iliskiler.values.firstOrNull { it.tur.endsWith("/theme") }?.hedef ?: ""
        return temaOnbellek.getOrPut(ad) { Tema(xml(ad)) }
    }

    fun resim(p: XmlParcasi, id: String?): ResimVerisi? {
        val ad = p.hedef(id) ?: return null
        val uzanti = ad.substringAfterLast('.').lowercase()
        if (uzanti in setOf("emf", "wmf", "tif", "tiff", "svg", "wdp", "jxr")) {
            // SVG için PowerPoint ayrıca PNG koyar, o kullanılır; bu uzantılar Android'de çözülemez
            uyar("Desteklenmeyen resim (${uzanti.uppercase()})")
            return null
        }
        return ResimVerisi(ad) { bayt(ad) }
    }

    // ------------------------------------------------------------------ Slayt

    fun slayt(i: Int): Slayt {
        val bilgi = slaytlar[i]
        val slayt = parca(bilgi.ad) ?: return Slayt(i + 1, bilgi.gizli, null, emptyList())
        val duzen = iliskiliParca(slayt, "/slideLayout")
        val asil = duzen?.let { iliskiliParca(it, "/slideMaster") }
        val tema = asil?.let { tema(it) } ?: Tema(null)

        var esleme = RenkCozucu.esleme(asil?.kok?.cocuk("clrMap"))
        for (p in listOf(duzen, slayt)) {
            p?.kok?.yol("clrMapOvr", "overrideClrMapping")?.let { esleme = RenkCozucu.esleme(it) }
        }
        val b = SlaytBaglami(this, tema, RenkCozucu(tema, esleme), i + 1, slayt, duzen, asil)

        val arkaplan = listOfNotNull(slayt, duzen, asil).firstNotNullOfOrNull { b.arkaplan(it) }
            ?.let { if (it === SlaytBaglami.DOLGU_YOK) null else it }

        val ogeler = ArrayList<Oge>()
        val ustSekiller = slayt.kok.mantik("showMasterSp") != false
        if (ustSekiller && duzen?.kok?.mantik("showMasterSp") != false && asil != null) {
            ogeler += b.agac(asil, SlaytBaglami.Seviye.ASIL)
        }
        if (ustSekiller && duzen != null) ogeler += b.agac(duzen, SlaytBaglami.Seviye.DUZEN)
        ogeler += b.agac(slayt, SlaytBaglami.Seviye.SLAYT)
        // Slaytın XML'i bir daha gerekmez; büyük sunumlarda bellek şişmesin
        xmlOnbellek.remove(bilgi.ad); parcaOnbellek.remove(bilgi.ad)
        return Slayt(i + 1, bilgi.gizli, arkaplan, ogeler)
    }

    companion object {
        const val EMU = 12700.0
    }
}
