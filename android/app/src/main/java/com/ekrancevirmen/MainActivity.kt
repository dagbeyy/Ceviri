package com.ekrancevirmen

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class MainActivity : Activity() {

    private companion object {
        const val IZIN_EKRAN = 10
        val BOYUTLAR = listOf("Küçük" to 0.85f, "Normal" to 1f, "Büyük" to 1.25f)
        val ALANLAR = listOf("Tüm ekran" to "tum", "Altyazı (video/dizi)" to "alt")
        val ARALIKLAR = listOf("Hızlı (0.3 sn)" to 300L, "Normal (0.6 sn)" to 600L, "Pil dostu (1.5 sn)" to 1500L)
    }

    private lateinit var kaynakSecici: Spinner
    private lateinit var hedefSecici: Spinner
    private lateinit var aralikSecici: Spinner
    private lateinit var alanSecici: Spinner
    private lateinit var boyutSecici: Spinner
    private lateinit var guncelleButonu: Button
    private val guncelleme by lazy { Guncelleme(this) }
    private var indiriliyor = false
    private lateinit var baslatButonu: Button
    private lateinit var durum: TextView
    private var varsayilanRenk = 0

    private val prefs by lazy { getSharedPreferences("ayarlar", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val p = (20 * d).toInt()

        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(p, p * 2, p, p)
        }
        fun baslik(t: String) = TextView(this).apply {
            text = t; textSize = 14f; setTypeface(typeface, Typeface.BOLD)
            setPadding(0, p, 0, (6 * d).toInt())
        }

        kok.addView(TextView(this).apply {
            text = "Ekran Çevirmen"; textSize = 28f; setTypeface(typeface, Typeface.BOLD)
        })
        kok.addView(TextView(this).apply {
            text = "Herhangi bir uygulamada (oyun, Instagram, manga…) ekrandaki yazıyı canlı olarak " +
                "çevirip tam üstüne yazar. Çeviri telefonda yapılır, dil paketi indikten sonra internet gerekmez."
            textSize = 15f; alpha = 0.8f
            setPadding(0, (8 * d).toInt(), 0, 0)
        })

        kok.addView(baslik("Ekrandaki yazının dili"))
        kaynakSecici = secici(Diller.kaynaklar.map { it.ad })
        kaynakSecici.setSelection(Diller.kaynaklar.indexOf(Diller.kaynak(prefs.getString("kaynak", null))))
        kok.addView(kaynakSecici)

        kok.addView(baslik("Çevrilecek dil"))
        hedefSecici = secici(Diller.hedefler.map { it.ad })
        hedefSecici.setSelection(Diller.hedefler.indexOf(Diller.hedef(prefs.getString("hedef", null))))
        kok.addView(hedefSecici)

        kok.addView(baslik("Tarama hızı"))
        aralikSecici = secici(ARALIKLAR.map { it.first })
        aralikSecici.setSelection(ARALIKLAR.indexOfFirst { it.second == prefs.getLong("aralik_ms", 600L) }.coerceAtLeast(0))
        kok.addView(aralikSecici)

        kok.addView(baslik("Çevrilecek alan"))
        alanSecici = secici(ALANLAR.map { it.first })
        alanSecici.setSelection(ALANLAR.indexOfFirst { it.second == prefs.getString("alan", "tum") }.coerceAtLeast(0))
        kok.addView(alanSecici)

        kok.addView(baslik("Yazı boyutu"))
        boyutSecici = secici(BOYUTLAR.map { it.first })
        boyutSecici.setSelection(BOYUTLAR.indexOfFirst { it.second == prefs.getFloat("yazi_olcegi", 1f) }.coerceAtLeast(1))
        kok.addView(boyutSecici)

        baslatButonu = Button(this).apply {
            textSize = 17f
            setOnClickListener { if (CeviriServisi.calisiyor) durdur() else baslat() }
        }
        kok.addView(baslatButonu, LinearLayout.LayoutParams(MATCH_PARENT, (56 * d).toInt()).apply {
            topMargin = p * 2
        })

        durum = TextView(this).apply {
            textSize = 14f; gravity = Gravity.CENTER
            setPadding(0, p, 0, 0)
        }
        varsayilanRenk = durum.currentTextColor
        kok.addView(durum)

        guncelleButonu = Button(this).apply {
            textSize = 15f
            visibility = android.view.View.GONE
            setOnClickListener { guncellemeyiIndir() }
        }
        kok.addView(guncelleButonu, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = p
        })
        kok.addView(TextView(this).apply {
            text = "Sürüm " + guncelleme.mevcutSurum()
            textSize = 12f; alpha = 0.5f; gravity = Gravity.CENTER
            setPadding(0, (6 * d).toInt(), 0, 0)
        })

        kok.addView(TextView(this).apply {
            text = "Nasıl kullanılır?\n" +
                "• Başlat'a bas, ekran paylaşımında \"Tüm ekran\"ı seç.\n" +
                "• Çevirmek istediğin uygulamayı aç; ekranın kenarında yuvarlak bir balon çıkar.\n" +
                "• Balona dokun: canlı çeviri açılır/kapanır (mavi = açık).\n" +
                "• Bir çeviri kutusuna dokunursan çeviriler 3 saniye gizlenir; alttaki butona basabilirsin.\n" +
                "• Video/dizi izlerken \"Altyazı\" alanını seç: çeviri, orijinal altyazının hemen üstünde hızlıca gösterilir.\n" +
                "• Balonu sürükleyerek taşıyabilirsin. Uzun basarsan uygulama kapanır."
            textSize = 14f; alpha = 0.75f
            setPadding(0, p * 2, 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(kok, MATCH_PARENT, WRAP_CONTENT) })
    }

    override fun onResume() {
        super.onResume()
        arayuzuGuncelle()
        if (!indiriliyor) guncelleme.kontrolEt { yeni ->
            if (yeni == null) { guncelleButonu.visibility = android.view.View.GONE; return@kontrolEt }
            guncelleButonu.visibility = android.view.View.VISIBLE
            guncelleButonu.isEnabled = true
            guncelleButonu.text = "Yeni sürüm var ($yeni) – Güncelle"
        }
    }

    private fun guncellemeyiIndir() {
        indiriliyor = true
        guncelleButonu.isEnabled = false
        guncelleButonu.text = "İndiriliyor…"
        guncelleme.indirVeKur(
            ilerleme = { y ->
                guncelleButonu.text = if (y >= 100) "Kurulum açılıyor…" else "İndiriliyor… %$y"
                if (y >= 100) { indiriliyor = false; guncelleButonu.isEnabled = true }
            },
            hata = { m ->
                indiriliyor = false
                guncelleButonu.isEnabled = true
                guncelleButonu.text = "Tekrar dene – Güncelle"
                durum.text = m
            },
        )
    }

    private fun secici(ogeler: List<String>) = Spinner(this).apply {
        adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, ogeler)
    }

    private fun arayuzuGuncelle(mesaj: String? = null) {
        val acik = CeviriServisi.calisiyor
        baslatButonu.text = if (acik) "Durdur" else "Canlı çeviriyi başlat"
        baslatButonu.isEnabled = true
        durum.setTextColor(if (acik) Color.parseColor("#00B8D4") else varsayilanRenk)
        durum.text = mesaj ?: if (acik) "Çalışıyor ✓ Balona dokunarak açıp kapatabilirsin." else ""
    }

    private fun durdur() {
        startService(Intent(this, CeviriServisi::class.java).setAction(CeviriServisi.ACTION_DURDUR))
        durum.postDelayed({ arayuzuGuncelle() }, 300)
    }

    private fun baslat() {
        val kaynak = Diller.kaynaklar[kaynakSecici.selectedItemPosition]
        val hedef = Diller.hedefler[hedefSecici.selectedItemPosition]
        if (kaynak.kod == hedef.kod) {
            arayuzuGuncelle("Kaynak ve hedef dil aynı olamaz.")
            return
        }
        prefs.edit()
            .putString("kaynak", kaynak.kod)
            .putString("hedef", hedef.kod)
            .putLong("aralik_ms", ARALIKLAR[aralikSecici.selectedItemPosition].second)
            .putString("alan", ALANLAR[alanSecici.selectedItemPosition].second)
            .putFloat("yazi_olcegi", BOYUTLAR[boyutSecici.selectedItemPosition].second)
            .apply()

        // 1) Diğer uygulamaların üstünde gösterme izni
        if (!Settings.canDrawOverlays(this)) {
            arayuzuGuncelle("Listeden \"Ekran Çevirmen\"i bul, izni aç ve geri gelip tekrar Başlat'a bas.")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        // 2) Bildirim izni (Android 13+); reddedilse de çalışır
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        // 3) Dil paketini indir (ilk seferde ~30 MB), sonra ekran paylaşım izni iste
        baslatButonu.isEnabled = false
        arayuzuGuncelle("Dil paketi hazırlanıyor… (ilk seferde biraz sürebilir)")
        val cevirmen = Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(kaynak.kod).setTargetLanguage(hedef.kod).build()
        )
        cevirmen.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener {
                cevirmen.close()
                arayuzuGuncelle("Ekran paylaşımında \"Tüm ekran\"ı seç.")
                val mpm = getSystemService(MediaProjectionManager::class.java)
                @Suppress("DEPRECATION")
                startActivityForResult(mpm.createScreenCaptureIntent(), IZIN_EKRAN)
            }
            .addOnFailureListener {
                cevirmen.close()
                arayuzuGuncelle("Dil paketi indirilemedi. İnternet bağlantını kontrol et.\n(${it.message})")
            }
    }

    @Deprecated("Activity API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != IZIN_EKRAN) return
        if (resultCode != RESULT_OK || data == null) {
            arayuzuGuncelle("Ekran paylaşımına izin verilmedi.")
            return
        }
        startForegroundService(
            Intent(this, CeviriServisi::class.java)
                .putExtra(CeviriServisi.EXTRA_SONUC_KODU, resultCode)
                .putExtra(CeviriServisi.EXTRA_VERI, data)
        )
        arayuzuGuncelle("Başladı! Şimdi çevirmek istediğin uygulamayı aç.")
        // Kullanıcıyı ana ekrana gönder ki hemen istediği uygulamayı açsın
        durum.postDelayed({ moveTaskToBack(true) }, 800)
    }
}
