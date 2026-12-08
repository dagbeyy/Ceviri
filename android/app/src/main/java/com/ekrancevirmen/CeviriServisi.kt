package com.ekrancevirmen

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.input.InputManager
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.Log
import android.util.LruCache
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import com.ekrancevirmen.KaydirmaTakipcisi.Tur
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognizer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Canlı çeviri servisi.
 *
 *  - Ekran görüntüsünü MediaProjection ile sürekli alır.
 *  - Her yeni karede ekranın kaydırılıp kaydırılmadığını ölçer ([KaydirmaTakipcisi])
 *    ve çeviri kutularını yazıyla birlikte taşır.
 *  - Ekran durunca (ya da yerinde değişince) katmanı bir an gizleyip temiz kare alır,
 *    ML Kit ile okur, cihaz üzerinde çevirir ve orijinal yazının üstüne çizer.
 */
class CeviriServisi : Service() {

    companion object {
        const val EXTRA_SONUC_KODU = "sonucKodu"
        const val EXTRA_VERI = "veri"
        const val ACTION_DURDUR = "com.ekrancevirmen.DURDUR"
        private const val KANAL = "canli_ceviri"
        private const val BILDIRIM_ID = 1
        private const val TAG = "EkranCevirmen"

        /** Kaydırma bittikten sonra bu kadar sakin kalırsa yeni yazılar taranır. */
        private const val SAKIN_MS = 250L

        @Volatile var calisiyor = false
            private set
    }

    private lateinit var wm: WindowManager
    private var katmanWm: WindowManager? = null
    private var opakKatman = false

    private val ana = Handler(Looper.getMainLooper())
    private val arkaThread = HandlerThread("ekran-yakalama").apply { start() }
    private val arka = Handler(arkaThread.looper)
    private val isci = Executors.newSingleThreadExecutor()

    private var projeksiyon: MediaProjection? = null
    private var sanalEkran: VirtualDisplay? = null

    // ---- Sadece `arka` thread'inde erişilir
    private var okuyucu: ImageReader? = null
    private var sonKare: Image? = null
    private var sonKareZamani = 0L
    private var oncekiProfil: Profil? = null
    private val aktif = ArrayList<Bolge>()               // ekrandaki kutuların güncel yerleri
    private var nesil = 0
    private val eskiMaskeler = ArrayList<Pair<Bolge, Long>>() // yeni silinen kutular (bitiş zamanı)
    private var sonDy = 0
    private var hareketSayaci = 0

    // ---- Thread'ler arası
    /** 0: temiz, 1: yerinde küçük değişim, 2: kaydırma / yeni sayfa */
    @Volatile private var kirli = 2
    @Volatile private var sonHareket = 0L
    @Volatile private var balonAlani = Bolge(0, 0, 0, 0)
    @Volatile private var canli = false
    @Volatile private var modelHazir = false

    // ---- Ana thread
    private var genislik = 0
    private var yukseklik = 0
    private var dpi = 0
    private lateinit var katman: CeviriKatmani
    private lateinit var balon: TextView
    private lateinit var balonParams: WindowManager.LayoutParams
    private var mesgul = false
    private var sonTarama = 0L
    private var aralikMs = 1000L

    private lateinit var tanimayici: TextRecognizer
    private lateinit var cevirmen: Translator
    private var satirAyirici = " "
    private val onbellek = LruCache<String, String>(500)

    override fun onBind(intent: Intent?): IBinder? = null

    // ================================================================== Başlatma

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DURDUR) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (projeksiyon != null) return START_NOT_STICKY // zaten çalışıyor

        val sonucKodu = intent?.getIntExtra(EXTRA_SONUC_KODU, 0) ?: 0
        val veri: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_VERI, Intent::class.java)
        } else {
            @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_VERI)
        }

        // Android 14+: MediaProjection almadan ÖNCE ön plan servisi olmalıyız
        bildirimKanaliOlustur()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(BILDIRIM_ID, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(BILDIRIM_ID, bildirim())
        }

        if (veri == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val p = getSystemService(MediaProjectionManager::class.java).getMediaProjection(sonucKodu, veri)
        if (p == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        projeksiyon = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { ana.post { stopSelf() } } // kullanıcı sistemden durdurdu
        }, ana)

        calisiyor = true
        wm = getSystemService(WindowManager::class.java)
        ayarlariYukle()
        ekranOlculeriniAl()
        arka.post { yakalamayiKur() }
        balonuEkle()
        katmaniYerlestir()
        canliAyarla(true)
        return START_NOT_STICKY
    }

    private fun ayarlariYukle() {
        val prefs = getSharedPreferences("ayarlar", MODE_PRIVATE)
        val kaynak = Diller.kaynak(prefs.getString("kaynak", null))
        val hedef = Diller.hedef(prefs.getString("hedef", null))
        aralikMs = prefs.getLong("aralik", 1000L)

        tanimayici = Diller.tanimayici(kaynak.alfabe)
        satirAyirici = Diller.satirAyirici(kaynak.alfabe)
        cevirmen = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(kaynak.kod)
                .setTargetLanguage(hedef.kod)
                .build()
        )
        cevirmen.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener { modelHazir = true }
            .addOnFailureListener {
                Toast.makeText(this, "Dil paketi indirilemedi: ${it.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun ekranOlculeriniAl() {
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            genislik = b.width()
            yukseklik = b.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
            genislik = dm.widthPixels
            yukseklik = dm.heightPixels
        }
        dpi = resources.displayMetrics.densityDpi
    }

    /** `arka` thread'i. Ekran boyutu değişince (döndürme) yeniden çağrılır. */
    private fun yakalamayiKur() {
        val eski = okuyucu
        sonKare?.close()
        sonKare = null
        oncekiProfil = null

        val yeni = ImageReader.newInstance(genislik, yukseklik, PixelFormat.RGBA_8888, 3)
        yeni.setOnImageAvailableListener({ kareGeldi(it) }, arka)
        okuyucu = yeni

        val se = sanalEkran
        if (se == null) {
            // Android 14+: aynı izinle yalnızca bir kez createVirtualDisplay çağrılabilir
            sanalEkran = projeksiyon?.createVirtualDisplay(
                "EkranCevirmen", genislik, yukseklik, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                yeni.surface, null, arka
            )
        } else {
            se.resize(genislik, yukseklik, dpi)
            se.surface = yeni.surface
        }
        eski?.close()
        kutulariTemizle()
        kirli = 2
    }

    // ================================================================== Kare takibi (arka thread)

    private fun kareGeldi(r: ImageReader) {
        val img = try { r.acquireLatestImage() } catch (e: IllegalStateException) { null } ?: return
        if (r !== okuyucu) { img.close(); return }
        sonKare?.close()
        sonKare = img
        sonKareZamani = SystemClock.uptimeMillis()

        if (!canli) { oncekiProfil = null; return }
        try {
            kaydirmayiTakipEt(img)
        } catch (e: Exception) {
            Log.w(TAG, "Takip hatası", e)
            oncekiProfil = null
        }
    }

    private fun kaydirmayiTakipEt(img: Image) {
        val simdi = SystemClock.uptimeMillis()
        eskiMaskeler.removeAll { it.second < simdi }

        // Kendi kutularımızın üstünü maskele ki onların değişimi "ekran değişti" sayılmasın.
        // Ekrana çizim birkaç kare gecikebildiği için kaydırma hızıyla orantılı pay bırak.
        val pay = 12 + 3 * abs(sonDy)
        val maske = ArrayList<Bolge>(aktif.size + eskiMaskeler.size + 1)
        for (k in aktif) maske += k.genisletDikey(12, pay)
        for (m in eskiMaskeler) maske += m.first
        maske += balonAlani.genislet(16)

        val duzlem = img.planes[0]
        val profil = KaydirmaTakipcisi.profilCikar(
            duzlem.buffer, img.width, img.height, duzlem.rowStride, duzlem.pixelStride, maske
        )
        val onceki = oncekiProfil
        oncekiProfil = profil
        if (onceki == null) return

        val s = KaydirmaTakipcisi.karsilastir(onceki, profil, aktif)
        sonDy = if (s.tur == Tur.KAYDI) s.dy else 0
        when (s.tur) {
            Tur.AYNI -> Unit
            Tur.KUCUK_DEGISIM -> if (kirli == 0) kirli = 1
            Tur.KAYDI -> {
                hareketSayaci++
                sonHareket = simdi
                kirli = 2
                for (i in aktif.indices) if (s.hareketli[i]) aktif[i] = aktif[i].kaydir(s.dy)
                val n = nesil
                val kopya = ArrayList(aktif)
                ana.post { katman.konumlariGuncelle(n, kopya) }
            }
            Tur.SAHNE_DEGISTI -> {
                hareketSayaci++
                sonHareket = simdi
                kirli = 2
                kutulariTemizle()
            }
        }
    }

    /** `arka` thread'i. */
    private fun kutulariTemizle() {
        if (aktif.isEmpty()) return
        val bitis = SystemClock.uptimeMillis() + 600
        for (k in aktif) eskiMaskeler += k.genislet(12) to bitis
        aktif.clear()
        nesil++
        val n = nesil
        ana.post { if (::katman.isInitialized) katman.kutulariAyarla(n, emptyList()) }
    }

    // ================================================================== Katmanlar

    /**
     * Çeviri katmanını ekler. Erişilebilirlik servisi açıksa onun penceresini kullanır
     * (tam opak); değilse normal katman (%80 opak, Android 12+ kuralı).
     */
    private fun katmaniYerlestir() {
        val erisim = KatmanErisimServisi.ornek
        if (::katman.isInitialized) {
            if (opakKatman || erisim == null) return // zaten en iyi durumda
            runCatching { katmanWm?.removeView(katman) }
        } else {
            katman = CeviriKatmani(this)
        }

        val tip = if (erisim != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val kp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            tip,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            // Android 12+: normal katman 0.8'den opaksa alttaki uygulamaya dokunulamaz
            if (erisim == null && Build.VERSION.SDK_INT >= 31) {
                alpha = getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
            }
        }
        val hedefWm = (erisim ?: this).getSystemService(WindowManager::class.java)
        try {
            hedefWm.addView(katman, kp)
            katmanWm = hedefWm
            opakKatman = erisim != null
        } catch (e: Exception) {
            Log.w(TAG, "Katman eklenemedi", e)
            if (erisim != null) { // erişilebilirlik penceresi olmadıysa normal katmana dön
                kp.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                if (Build.VERSION.SDK_INT >= 31) {
                    kp.alpha = getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
                }
                wm.addView(katman, kp)
                katmanWm = wm
                opakKatman = false
            }
        }
        // Balon her zaman en üstte kalsın
        runCatching { wm.removeView(balon); wm.addView(balon, balonParams) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun balonuEkle() {
        val d = resources.displayMetrics.density
        // Yüzen balon: dokun = canlı çeviri aç/kapat, sürükle = taşı, uzun bas = kapat
        val boyut = (52 * d).toInt()
        balon = TextView(this).apply {
            text = "Ç"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke((2 * d).toInt(), Color.WHITE)
            }
            elevation = 6 * d
        }
        balonParams = WindowManager.LayoutParams(
            boyut, boyut,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = genislik - boyut - (8 * d).toInt()
            y = yukseklik / 3
        }

        var basX = 0f; var basY = 0f; var ilkX = 0; var ilkY = 0; var surukleniyor = false
        val uzunBasma = Runnable {
            if (!surukleniyor) {
                Toast.makeText(this, "Ekran Çevirmen kapatıldı", Toast.LENGTH_SHORT).show()
                stopSelf()
            }
        }
        balon.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    basX = e.rawX; basY = e.rawY
                    ilkX = balonParams.x; ilkY = balonParams.y
                    surukleniyor = false
                    ana.postDelayed(uzunBasma, 800)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - basX; val dy = e.rawY - basY
                    if (!surukleniyor && (abs(dx) > 10 * d || abs(dy) > 10 * d)) {
                        surukleniyor = true
                        ana.removeCallbacks(uzunBasma)
                    }
                    if (surukleniyor) {
                        balonParams.x = ilkX + dx.toInt()
                        balonParams.y = ilkY + dy.toInt()
                        wm.updateViewLayout(balon, balonParams)
                        balonAlaniniGuncelle()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    ana.removeCallbacks(uzunBasma)
                    if (surukleniyor) balonAlaniniGuncelle()
                    else if (e.action == MotionEvent.ACTION_UP &&
                        e.eventTime - e.downTime < 800) canliAyarla(!canli)
                }
            }
            true
        }
        wm.addView(balon, balonParams)
        balonAlaniniGuncelle()
    }

    private fun balonAlaniniGuncelle() {
        balon.post {
            val k = IntArray(2)
            balon.getLocationOnScreen(k)
            // Balonun içindeki "Ç" harfi OCR'a ve takibe karışmasın
            balonAlani = Bolge(k[0], k[1], k[0] + balon.width, k[1] + balon.height)
        }
    }

    private fun canliAyarla(acik: Boolean) {
        canli = acik
        (balon.background as GradientDrawable).setColor(
            if (acik) Color.parseColor("#E600B8D4") else Color.parseColor("#B3555555")
        )
        ana.removeCallbacks(dongu)
        if (acik) {
            katmaniYerlestir() // erişilebilirlik sonradan açıldıysa opak katmana geç
            kirli = 2
            sonHareket = 0
            ana.post(dongu)
        } else {
            arka.post { kutulariTemizle(); oncekiProfil = null }
        }
    }

    // ================================================================== Tarama

    /** Ana thread, 100 ms'de bir: tarama gerekiyor mu? */
    private val dongu = object : Runnable {
        override fun run() {
            if (!canli) return
            val simdi = SystemClock.uptimeMillis()
            val k = kirli
            val sakin = simdi - sonHareket > SAKIN_MS
            // Kaydırma/yeni sayfa: durur durmaz tara. Yerinde değişim: seçilen hızda tara.
            val vakitGeldi = k == 2 || simdi - sonTarama >= aralikMs
            if (!mesgul && modelHazir && k > 0 && sakin && vakitGeldi) taramaBaslat()
            ana.postDelayed(this, 100)
        }
    }

    /** Ana thread. Katmanı bir an gizler ki OCR kendi çevirimizi değil orijinal yazıyı görsün. */
    private fun taramaBaslat() {
        mesgul = true
        kirli = 0
        sonTarama = SystemClock.uptimeMillis()
        val gizlendi = katman.icerikVar()
        val gizlemeZamani = SystemClock.uptimeMillis()
        if (gizlendi) katman.visibility = View.INVISIBLE
        arka.postDelayed({ kareyiAl(gizlemeZamani, gizlendi, 0) }, if (gizlendi) 50 else 0)
    }

    /** `arka` thread'i. Katman gizlendikten sonra gelen ilk kareyi bekler. */
    private fun kareyiAl(gizlemeZamani: Long, temizKareGerekli: Boolean, deneme: Int) {
        val kare = sonKare
        val kareEski = temizKareGerekli && sonKareZamani <= gizlemeZamani + 30
        if (kare == null || kareEski) {
            if (deneme < 8) {
                arka.postDelayed({ kareyiAl(gizlemeZamani, temizKareGerekli, deneme + 1) }, 40)
                return
            }
            if (kare == null) {
                ana.post { katman.visibility = View.VISIBLE; mesgul = false }
                return
            }
        }
        val sayac = hareketSayaci
        val bmp = try { bitmapeCevir(kare) } catch (e: Exception) {
            Log.w(TAG, "Kare okunamadı", e); null
        }
        ana.post { katman.visibility = View.VISIBLE }
        if (bmp == null) { ana.post { mesgul = false }; return }
        isci.execute { analizEt(bmp, sayac) }
    }

    private fun bitmapeCevir(kare: Image): Bitmap {
        val duzlem = kare.planes[0]
        val tampon = duzlem.buffer.apply { rewind() }
        val pikselAdim = duzlem.pixelStride
        val satirDolgu = duzlem.rowStride - pikselAdim * kare.width
        val ham = Bitmap.createBitmap(kare.width + satirDolgu / pikselAdim, kare.height, Bitmap.Config.ARGB_8888)
        ham.copyPixelsFromBuffer(tampon)
        if (satirDolgu == 0) return ham
        return Bitmap.createBitmap(ham, 0, 0, kare.width, kare.height).also { ham.recycle() }
    }

    /** `isci` thread'i: OCR + çeviri + renk örnekleme. */
    private fun analizEt(bmp: Bitmap, sayac: Int) {
        val kutular = ArrayList<CeviriKatmani.Kutu>()
        try {
            val sonuc = Tasks.await(tanimayici.process(InputImage.fromBitmap(bmp, 0)), 10, TimeUnit.SECONDS)
            val balonA = balonAlani
            val balonR = Rect(balonA.sol, balonA.ust, balonA.sag, balonA.alt)
            for (blok in sonuc.textBlocks) {
                val alan = blok.boundingBox ?: continue
                if (Rect.intersects(alan, balonR)) continue
                val metin = blok.lines.joinToString(satirAyirici) { it.text }.trim()
                if (metin.length < 2 || metin.none { it.isLetter() }) continue

                val ceviri = onbellek.get(metin) ?: try {
                    Tasks.await(cevirmen.translate(metin), 5, TimeUnit.SECONDS)
                        .also { onbellek.put(metin, it) }
                } catch (e: Exception) {
                    Log.w(TAG, "Çeviri hatası", e); null
                } ?: continue

                // Zaten hedef dilde olan yazıların üstünü kapatma
                if (ceviri.equals(metin, ignoreCase = true)) continue

                val arkaRenk = arkaPlanRengi(bmp, alan)
                kutular += CeviriKatmani.Kutu(
                    alan = Bolge(alan.left, alan.top, alan.right, alan.bottom),
                    metin = ceviri,
                    arkaRenk = arkaRenk,
                    yaziRenk = if (parlaklik(arkaRenk) > 150) Color.rgb(20, 20, 20) else Color.WHITE,
                    satirSayisi = blok.lines.size,
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "OCR hatası", e)
        } finally {
            bmp.recycle()
        }

        arka.post {
            if (sayac != hareketSayaci) {
                // Biz okurken ekran kaydı: sonuçlar eski konumda, ekran durunca yeniden tara
                kirli = 2
                ana.post { mesgul = false }
                return@post
            }
            val bitis = SystemClock.uptimeMillis() + 600
            for (k in aktif) eskiMaskeler += k.genislet(12) to bitis
            aktif.clear()
            kutular.forEach { aktif += it.alan }
            nesil++
            val n = nesil
            ana.post {
                if (canli && calisiyor) katman.kutulariAyarla(n, kutular)
                mesgul = false
            }
        }
    }

    /** Yazı bloğunun hemen çevresinden örnek alıp baskın arka plan rengini bulur. */
    private fun arkaPlanRengi(bmp: Bitmap, r: Rect): Int {
        val ornekler = ArrayList<Int>()
        val x0 = (r.left - 4).coerceIn(0, bmp.width - 1)
        val x1 = (r.right + 3).coerceIn(0, bmp.width - 1)
        val y0 = (r.top - 4).coerceIn(0, bmp.height - 1)
        val y1 = (r.bottom + 3).coerceIn(0, bmp.height - 1)
        var x = x0
        while (x <= x1) { ornekler += bmp.getPixel(x, y0); ornekler += bmp.getPixel(x, y1); x += 6 }
        var y = y0
        while (y <= y1) { ornekler += bmp.getPixel(x0, y); ornekler += bmp.getPixel(x1, y); y += 6 }
        if (ornekler.isEmpty()) return Color.rgb(30, 30, 46)
        ornekler.sortBy { parlaklik(it) }
        return ornekler[ornekler.size / 2] or 0xFF000000.toInt() // ortanca renk, tam opak
    }

    private fun parlaklik(c: Int) = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000

    // ================================================================== Döndürme

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!calisiyor) return
        val eskiG = genislik; val eskiY = yukseklik
        ekranOlculeriniAl()
        if (eskiG != genislik || eskiY != yukseklik) {
            arka.post { yakalamayiKur() }
            balonParams.x = balonParams.x.coerceIn(0, (genislik - balon.width).coerceAtLeast(0))
            balonParams.y = balonParams.y.coerceIn(0, (yukseklik - balon.height).coerceAtLeast(0))
            wm.updateViewLayout(balon, balonParams)
            balonAlaniniGuncelle()
        }
    }

    // ================================================================== Bildirim

    private fun bildirimKanaliOlustur() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(KANAL, "Canlı çeviri", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun bildirim(): Notification {
        val durdur = PendingIntent.getService(
            this, 0,
            Intent(this, CeviriServisi::class.java).setAction(ACTION_DURDUR),
            PendingIntent.FLAG_IMMUTABLE
        )
        val ac = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle("Ekran Çevirmen çalışıyor")
            .setContentText("Balona dokun: canlı çeviri aç/kapat • Uzun bas: kapat")
            .setContentIntent(ac)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Durdur", durdur).build())
            .build()
    }

    // ================================================================== Kapatma

    override fun onDestroy() {
        calisiyor = false
        canli = false
        ana.removeCallbacksAndMessages(null)
        if (::katman.isInitialized) runCatching { katmanWm?.removeView(katman) }
        if (::balon.isInitialized) runCatching { wm.removeView(balon) }
        sanalEkran?.release()
        sanalEkran = null
        projeksiyon?.stop()
        projeksiyon = null
        arka.post {
            sonKare?.close(); sonKare = null
            okuyucu?.close(); okuyucu = null
            arkaThread.quitSafely()
        }
        isci.execute {
            if (::tanimayici.isInitialized) tanimayici.close()
            if (::cevirmen.isInitialized) cevirmen.close()
        }
        isci.shutdown()
        super.onDestroy()
    }
}
