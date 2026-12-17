package com.ekrancevirmen.pptxpdf

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.LinearGradientPaint
import java.awt.MultipleGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.font.TextAttribute
import java.awt.geom.AffineTransform
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.io.File
import java.util.Stack
import javax.imageio.ImageIO
import kotlin.math.max

/** Testlerde slaytları PNG'ye çizmek için Tuval'in Java AWT uygulaması (Android'deki ile aynı yazı tipleri). */
class AwtTuval(private val g: Graphics2D, private val fontKlasoru: File) : Tuval {

    private val yigin = Stack<Pair<AffineTransform, java.awt.Shape?>>()

    init {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    }

    override fun kaydet() { yigin.push(g.transform to g.clip) }
    override fun geriYukle() { val (t, c) = yigin.pop(); g.transform = t; g.clip = c }
    override fun tasi(x: Double, y: Double) = g.translate(x, y)
    override fun dondur(derece: Double) = g.rotate(Math.toRadians(derece))
    override fun olcekle(sx: Double, sy: Double) = g.scale(sx, sy)
    override fun kirp(yol: Yol) = g.clip(sekil(yol))

    private fun sekil(y: Yol): Path2D.Double {
        val p = Path2D.Double()
        for (k in y.komutlar) when (k) {
            is YolKomutu.Git -> p.moveTo(k.x, k.y)
            is YolKomutu.Cizgi -> if (p.currentPoint == null) p.moveTo(k.x, k.y) else p.lineTo(k.x, k.y)
            is YolKomutu.Egri -> p.curveTo(k.x1, k.y1, k.x2, k.y2, k.x, k.y)
            YolKomutu.Kapat -> p.closePath()
        }
        return p
    }

    private fun renk(c: Int) = Color(Renk.r(c), Renk.g(c), Renk.b(c), Renk.a(c))

    override fun doldur(yol: Yol, dolgu: Dolgu, kutu: Kutu) {
        when (dolgu) {
            is Dolgu.Duz -> { if (Renk.a(dolgu.renk) == 0) return; g.paint = renk(dolgu.renk) }
            is Dolgu.Gradyan -> {
                val konum = FloatArray(dolgu.duraklar.size) { dolgu.duraklar[it].first.toFloat() }
                for (i in 1 until konum.size) if (konum[i] <= konum[i - 1]) konum[i] = minOf(1f, konum[i - 1] + 1e-4f)
                val renkler = dolgu.duraklar.map { renk(it.second) }.toTypedArray()
                g.paint = if (dolgu.dairesel) RadialGradientPaint(
                    Point2D.Double(kutu.x + kutu.g / 2, kutu.y + kutu.h / 2), max(1.0, Gradyanlar.yaricap(kutu)).toFloat(), konum, renkler)
                else {
                    val n = Gradyanlar.dogrusal(dolgu.aci, kutu)
                    LinearGradientPaint(Point2D.Double(n[0], n[1]), Point2D.Double(n[2] + 1e-3, n[3] + 1e-3), konum, renkler,
                        MultipleGradientPaint.CycleMethod.NO_CYCLE)
                }
            }
            is Dolgu.Resim -> return
        }
        g.fill(sekil(yol))
    }

    override fun ciz(yol: Yol, cizgi: Cizgi) {
        if (Renk.a(cizgi.renk) == 0) return
        g.paint = renk(cizgi.renk)
        g.stroke = BasicStroke(cizgi.kalinlik.toFloat(), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
            cizgi.kesikler?.map { it.toFloat() }?.toFloatArray(), 0f)
        g.draw(sekil(yol))
    }

    override fun resim(resim: ResimVerisi, hedef: Kutu, saydamlik: Double): Boolean {
        val veri = resim.veri() ?: return false
        val img = ImageIO.read(veri.inputStream()) ?: return false
        val eski = g.composite
        g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, saydamlik.toFloat())
        val t = AffineTransform(g.transform)
        g.translate(hedef.x, hedef.y)
        g.scale(hedef.g / img.width, hedef.h / img.height)
        g.drawImage(img, 0, 0, null)
        g.transform = t
        g.composite = eski
        return true
    }

    private val fontlar = HashMap<String, Font>()

    private fun font(stil: YaziStili): Font {
        val aile = YaziTipleri.aile(stil.aile)
        val dosya = YaziTipleri.dosyaAdi(aile, stil.kalin, stil.italik).substringAfter('/')
        val temel = fontlar.getOrPut(dosya) { Font.createFont(Font.TRUETYPE_FONT, File(fontKlasoru, dosya)) }
        val ozellikler = HashMap<TextAttribute, Any>()
        ozellikler[TextAttribute.SIZE] = stil.etkinBoyut.toFloat()
        if (stil.harfAraligi != 0.0) ozellikler[TextAttribute.TRACKING] = (stil.harfAraligi / stil.etkinBoyut).toFloat()
        var f = temel.deriveFont(ozellikler)
        if (stil.italik && !aile.italikVar) f = f.deriveFont(AffineTransform.getShearInstance(-0.2, 0.0))
        return f
    }

    override fun olcu(stil: YaziStili): YaziOlcusu {
        val m = font(stil).getLineMetrics("Ag", g.fontRenderContext)
        return YaziOlcusu(m.ascent.toDouble(), m.descent.toDouble())
    }

    override fun genislik(metin: String, stil: YaziStili): Double =
        font(stil).getStringBounds(metin, g.fontRenderContext).width

    override fun yazi(metin: String, x: Double, taban: Double, stil: YaziStili) {
        g.font = font(stil)
        g.paint = renk(stil.renk)
        g.drawString(metin, x.toFloat(), taban.toFloat())
    }
}
