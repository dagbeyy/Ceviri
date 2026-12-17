package com.ekrancevirmen.pptxpdf

import android.app.Activity
import android.content.ClipData
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private companion object {
        const val SEC = 1
        const val KAYDET = 2
        val PPTX_TURLERI = arrayOf(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/vnd.openxmlformats-officedocument.presentationml.slideshow",
            "application/vnd.openxmlformats-officedocument.presentationml.template",
            "application/vnd.ms-powerpoint",
            "application/octet-stream",
            "application/zip",
        )
    }

    private val isci = Executors.newSingleThreadExecutor()
    @Volatile private var iptal = false
    private var calisiyor = false

    private lateinit var secButonu: Button
    private lateinit var iptalButonu: Button
    private lateinit var gizliKutusu: CheckBox
    private lateinit var ilerlemeCubugu: ProgressBar
    private lateinit var durum: TextView
    private lateinit var sonuclar: LinearLayout
    private var varsayilanRenk = 0
    private var kaydedilecek: File? = null

    private val prefs by lazy { getSharedPreferences("ayarlar", MODE_PRIVATE) }
    private val d by lazy { resources.displayMetrics.density }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = (20 * d).toInt()

        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(p, p * 2, p, p)
        }
        kok.addView(TextView(this).apply {
            text = "PPTX → PDF"; textSize = 28f; setTypeface(typeface, Typeface.BOLD)
        })
        kok.addView(TextView(this).apply {
            text = "PowerPoint sunumlarını telefonda, internetsiz PDF'e çevirir. Dosyan hiçbir yere gönderilmez."
            textSize = 15f; alpha = 0.8f
            setPadding(0, (8 * d).toInt(), 0, 0)
        })

        secButonu = Button(this).apply {
            text = "PowerPoint dosyası seç"; textSize = 17f
            setOnClickListener { dosyaSec() }
        }
        kok.addView(secButonu, LinearLayout.LayoutParams(MATCH_PARENT, (56 * d).toInt()).apply { topMargin = p * 2 })

        gizliKutusu = CheckBox(this).apply {
            text = "Gizli slaytları da ekle"; textSize = 15f
            isChecked = prefs.getBoolean("gizli", false)
            setOnCheckedChangeListener { _, b -> prefs.edit().putBoolean("gizli", b).apply() }
        }
        kok.addView(gizliKutusu, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = p / 2 })

        ilerlemeCubugu = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE; max = 100
        }
        kok.addView(ilerlemeCubugu, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = p })

        durum = TextView(this).apply { textSize = 14f; gravity = Gravity.CENTER; setPadding(0, p / 2, 0, 0) }
        varsayilanRenk = durum.currentTextColor
        kok.addView(durum)

        iptalButonu = Button(this).apply {
            text = "İptal"; visibility = View.GONE
            setOnClickListener { iptal = true; isEnabled = false }
        }
        kok.addView(iptalButonu, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL })

        sonuclar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        kok.addView(sonuclar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = p })

        kok.addView(TextView(this).apply {
            text = "İpuçları\n" +
                "• Dosya yöneticisinde ya da WhatsApp/Gmail'de bir .pptx dosyasına uzun basıp \"Paylaş\" → \"PPTX → PDF\" diyebilirsin.\n" +
                "• Birden fazla dosya seçebilirsin; her biri ayrı PDF olur.\n" +
                "• PDF'ler İndirilenler klasörüne kaydedilir.\n" +
                "• Eski .ppt biçimi desteklenmez; PowerPoint'te .pptx olarak kaydet.\n" +
                "• Animasyon, video ve 3B efektler PDF'e sabit görüntü olarak geçer."
            textSize = 14f; alpha = 0.7f
            setPadding(0, p * 2, 0, 0)
        })
        kok.addView(TextView(this).apply {
            text = "Sürüm " + try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "?" }
            textSize = 12f; alpha = 0.5f; gravity = Gravity.CENTER
            setPadding(0, p, 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(kok, MATCH_PARENT, WRAP_CONTENT) })
        eskileriTemizle()
        if (savedInstanceState == null) gelenDosyalar(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        gelenDosyalar(intent)
    }

    override fun onDestroy() {
        iptal = true
        isci.shutdown()
        super.onDestroy()
    }

    /** "Birlikte aç" ya da "Paylaş" ile gelen dosyalar. */
    private fun gelenDosyalar(intent: Intent?) {
        val uriler = ArrayList<Uri>()
        when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uriler.add(it) }
            Intent.ACTION_SEND -> @Suppress("DEPRECATION")
                (intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { uriler.add(it) }
            Intent.ACTION_SEND_MULTIPLE -> @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uriler.addAll(it) }
        }
        if (uriler.isNotEmpty()) baslat(uriler)
    }

    private fun dosyaSec() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, PPTX_TURLERI)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        try { startActivityForResult(i, SEC) } catch (_: ActivityNotFoundException) {
            mesaj("Dosya seçici açılamadı.", hata = true)
        }
    }

    @Deprecated("Activity API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            SEC -> {
                val uriler = ArrayList<Uri>()
                data.clipData?.let { c -> for (i in 0 until c.itemCount) uriler.add(c.getItemAt(i).uri) }
                if (uriler.isEmpty()) data.data?.let { uriler.add(it) }
                if (uriler.isNotEmpty()) baslat(uriler)
            }
            KAYDET -> {
                val hedef = data.data ?: return
                val f = kaydedilecek ?: return
                try {
                    contentResolver.openOutputStream(hedef)?.use { o -> f.inputStream().use { it.copyTo(o) } }
                    Toast.makeText(this, "Kaydedildi", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Kaydedilemedi: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ------------------------------------------------------------------ Dönüştürme

    private fun baslat(uriler: List<Uri>) {
        if (calisiyor) { Toast.makeText(this, "Önceki dönüştürme bitsin, sonra tekrar dene.", Toast.LENGTH_SHORT).show(); return }
        calisiyor = true; iptal = false
        secButonu.isEnabled = false
        iptalButonu.visibility = View.VISIBLE; iptalButonu.isEnabled = true
        ilerlemeCubugu.visibility = View.VISIBLE; ilerlemeCubugu.progress = 0
        val gizli = gizliKutusu.isChecked
        isci.execute {
            for ((no, uri) in uriler.withIndex()) {
                if (iptal) break
                val ad = dosyaAdi(uri)
                val onEk = if (uriler.size > 1) "(${no + 1}/${uriler.size}) " else ""
                runOnUiThread { mesaj("$onEk$ad açılıyor…") }
                tekDosya(uri, ad, gizli, onEk)
            }
            runOnUiThread {
                calisiyor = false
                secButonu.isEnabled = true
                iptalButonu.visibility = View.GONE
                ilerlemeCubugu.visibility = View.GONE
                if (iptal) mesaj("İptal edildi.")
            }
        }
    }

    private fun tekDosya(uri: Uri, ad: String, gizli: Boolean, onEk: String) {
        val girdi = File(cacheDir, "girdi.pptx")
        val pdfAdi = ad.replace(Regex("\\.(pptx|ppsx|potx|pptm|ppsm|ppt)$", RegexOption.IGNORE_CASE), "") + ".pdf"
        val cikti = File(PdfSaglayici.klasor(this), guvenliAd(pdfAdi))
        try {
            contentResolver.openInputStream(uri)?.use { i -> girdi.outputStream().use { i.copyTo(it) } }
                ?: throw IllegalStateException("Dosya okunamadı.")
            eskiBicimKontrolu(girdi)
            val rapor = Donusturucu(this).donustur(girdi, cikti, gizli, { iptal }) { i, n ->
                runOnUiThread {
                    ilerlemeCubugu.progress = minOf(100, i * 100 / n)
                    mesaj(if (i > n) "$onEk$ad\nPDF kaydediliyor…" else "$onEk$ad\nSlayt $i / $n çiziliyor…")
                }
            }
            val indirilen = indirilenlereKaydet(cikti)
            runOnUiThread {
                sonucEkle(cikti, rapor, indirilen)
                mesaj("$onEk✓ $pdfAdi hazır (${rapor.sayfa} sayfa)", basari = true)
            }
        } catch (e: Donusturucu.Iptal) {
            cikti.delete()
        } catch (e: OutOfMemoryError) {
            cikti.delete()
            runOnUiThread { mesaj("$ad: Telefonun belleği bu sunuma yetmedi.", hata = true) }
        } catch (e: Exception) {
            cikti.delete()
            val neden = when (e) {
                is java.util.zip.ZipException, is PptxOkuyucu.GecersizDosya ->
                    "Bu dosya .pptx biçiminde değil ya da bozuk."
                else -> e.message ?: e.javaClass.simpleName
            }
            runOnUiThread { mesaj("$ad: $neden", hata = true) }
        } finally {
            girdi.delete()
        }
    }

    /** Eski ikili .ppt ve şifreli .pptx dosyaları OLE kabıyla başlar. */
    private fun eskiBicimKontrolu(f: File) {
        val bas = ByteArray(4)
        f.inputStream().use { it.read(bas) }
        if (bas[0] == 0xD0.toByte() && bas[1] == 0xCF.toByte() && bas[2] == 0x11.toByte() && bas[3] == 0xE0.toByte()) {
            throw IllegalStateException("Bu dosya eski .ppt biçiminde ya da parola korumalı. " +
                "PowerPoint'te parolasız .pptx olarak kaydedip tekrar dene.")
        }
    }

    private fun guvenliAd(ad: String): String {
        val temiz = ad.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trimStart('.')
        return temiz.ifEmpty { "sunum.pdf" }
    }

    private fun dosyaAdi(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let { if (it.isNotBlank()) return it }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "sunum.pptx"
    }

    /** Android 10+: izin istemeden İndirilenler/PPTX PDF klasörüne kopyalar. */
    private fun indirilenlereKaydet(f: File): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val degerler = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/PPTX PDF")
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, degerler) ?: return false
            contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
            true
        } catch (_: Exception) { false }
    }

    // ------------------------------------------------------------------ Arayüz

    private fun mesaj(m: String, hata: Boolean = false, basari: Boolean = false) {
        durum.text = m
        durum.setTextColor(when { hata -> Color.parseColor("#E53935"); basari -> Color.parseColor("#43A047"); else -> varsayilanRenk })
    }

    private fun sonucEkle(pdf: File, rapor: Donusturucu.Rapor, indirilen: Boolean) {
        val p = (12 * d).toInt()
        val kart = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                cornerRadius = 12 * d
                setStroke((1 * d).toInt(), Color.argb(60, 128, 128, 128))
            }
        }
        onizleme(pdf)?.let { bmp ->
            kart.addView(ImageView(this).apply {
                setImageBitmap(bmp); adjustViewBounds = true
                setOnClickListener { ac(pdf) }
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        kart.addView(TextView(this).apply {
            text = pdf.name; textSize = 16f; setTypeface(typeface, Typeface.BOLD)
            setPadding(0, p / 2, 0, 0)
        })
        val bilgi = StringBuilder("${rapor.sayfa} sayfa · ${Formatter.formatShortFileSize(this, pdf.length())}")
        if (indirilen) bilgi.append("\nİndirilenler/PPTX PDF klasörüne kaydedildi.")
        if (rapor.kucultuldu) bilgi.append("\nFotoğraflar sıkıştırılarak dosya küçültüldü.")
        if (rapor.atlananGizli > 0) bilgi.append("\n${rapor.atlananGizli} gizli slayt eklenmedi.")
        if (rapor.uyarilar.isNotEmpty()) {
            bilgi.append("\nTam çizilemeyenler: " + rapor.uyarilar.entries.joinToString(", ") { "${it.key} (${it.value})" })
        }
        if (rapor.sorunluSlaytlar.isNotEmpty()) {
            bilgi.append("\nBazı öğeleri çizilemeyen slaytlar: " + rapor.sorunluSlaytlar.joinToString(", "))
        }
        kart.addView(TextView(this).apply { text = bilgi; textSize = 13f; alpha = 0.75f })

        val butonlar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun buton(t: String, f: () -> Unit) = butonlar.addView(Button(this).apply {
            text = t; setOnClickListener { f() }
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        buton("Aç") { ac(pdf) }
        buton("Paylaş") { paylas(pdf) }
        buton("Kaydet…") { farkliKaydet(pdf) }
        kart.addView(butonlar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = p / 2 })

        sonuclar.addView(kart, 0, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = p })
    }

    /** İlk sayfanın küçük resmi (PDF'in gerçekten açılabildiğini de gösterir). */
    private fun onizleme(pdf: File): Bitmap? = try {
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r ->
                r.openPage(0).use { s ->
                    val g = (resources.displayMetrics.widthPixels * 0.85).toInt().coerceAtMost(1200)
                    val h = (g.toDouble() * s.height / s.width).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(g, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    s.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    } catch (_: Exception) { null }

    private fun ac(pdf: File) {
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(PdfSaglayici.uri(this@MainActivity, pdf), "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivity(i) } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "PDF açabilecek bir uygulama yok. \"Paylaş\" ile gönderebilirsin.", Toast.LENGTH_LONG).show()
        }
    }

    private fun paylas(pdf: File) {
        val uri = PdfSaglayici.uri(this, pdf)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            // clipData ile verilen izin paylaşım menüsüne (önizleme) ve seçilen uygulamaya geçer
            clipData = ClipData.newRawUri(pdf.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(i, "PDF'i paylaş"))
    }

    private fun farkliKaydet(pdf: File) {
        kaydedilecek = pdf
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
            putExtra(Intent.EXTRA_TITLE, pdf.name)
        }
        try { startActivityForResult(i, KAYDET) } catch (_: ActivityNotFoundException) {}
    }

    /** Bir günden eski PDF kopyalarını uygulama içinden siler (İndirilenler'dekilere dokunmaz). */
    private fun eskileriTemizle() {
        val sinir = System.currentTimeMillis() - 24 * 3600 * 1000L
        PdfSaglayici.klasor(this).listFiles()?.forEach { if (it.lastModified() < sinir) it.delete() }
    }
}
