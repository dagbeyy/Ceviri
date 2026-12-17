package com.ekrancevirmen.pptxpdf

import org.w3c.dom.Element
import org.w3c.dom.Node
import javax.xml.parsers.DocumentBuilderFactory

/** DOM yardımcıları. Ad alanı önekleri (a:, p:, dsp:…) dosyadan dosyaya değişebildiği için yerel adla çalışırız. */
object Xml {
    private val fabrika = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
        try { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) } catch (_: Exception) {}
    }

    fun oku(veri: ByteArray): Element =
        synchronized(fabrika) { fabrika.newDocumentBuilder() }.parse(veri.inputStream()).documentElement
}

val Element.ad: String get() = localName ?: nodeName.substringAfter(':')

fun Element.cocuklar(): List<Element> {
    val l = ArrayList<Element>()
    var n: Node? = firstChild
    while (n != null) {
        if (n is Element) l.add(n)
        n = n.nextSibling
    }
    return l
}

fun Element.cocuklar(ad: String): List<Element> = cocuklar().filter { it.ad == ad }

fun Element.cocuk(ad: String): Element? {
    var n: Node? = firstChild
    while (n != null) {
        if (n is Element && n.ad == ad) return n
        n = n.nextSibling
    }
    return null
}

/** a/b/c yolunu izler. */
fun Element.yol(vararg adlar: String): Element? {
    var e: Element = this
    for (a in adlar) e = e.cocuk(a) ?: return null
    return e
}

/** Ad alanından bağımsız nitelik okuma ("r:embed" için yerel ad "embed"). */
fun Element.nitelik(ad: String): String? {
    if (hasAttribute(ad)) return getAttribute(ad)
    val ns = attributes
    for (i in 0 until ns.length) {
        val a = ns.item(i)
        val yerel = a.localName ?: a.nodeName.substringAfter(':')
        if (yerel == ad) return a.nodeValue
    }
    return null
}

fun Element.sayi(ad: String): Double? = nitelik(ad)?.toDoubleOrNull()
fun Element.uzun(ad: String): Long? = nitelik(ad)?.trim()?.toLongOrNull()

fun Element.mantik(ad: String): Boolean? = when (nitelik(ad)) {
    "1", "true", "on" -> true
    "0", "false", "off" -> false
    else -> null
}

/** Alt ağaçta yerel adı eşleşen ilk öğe (derinlik öncelikli). */
fun Element.bul(ad: String): Element? {
    for (c in cocuklar()) {
        if (c.ad == ad) return c
        c.bul(ad)?.let { return it }
    }
    return null
}

private const val ILISKI_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

/** r:id, r:embed gibi ilişki nitelikleri (aynı adlı ad alansız nitelikle karışmasın diye). */
fun Element.iliski(ad: String): String? {
    if (hasAttributeNS(ILISKI_NS, ad)) return getAttributeNS(ILISKI_NS, ad)
    val ns = attributes
    for (i in 0 until ns.length) {
        val a = ns.item(i)
        if (a.namespaceURI != null && a.namespaceURI != ILISKI_NS && a.namespaceURI.contains("relationships") &&
            (a.localName ?: "") == ad) return a.nodeValue
    }
    return null
}
