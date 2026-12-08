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
 * Canlı çeviri servisi:
 *  1. MediaProjection ile ekran görüntüsünü sürekli alır.
 *  2. Ekran değiştiğinde çeviri katmanını bir an gizleyip temiz kare yakalar.
 *  3. ML Kit ile yazıyı okur, cihaz üzerinde çevirir.
 *  4. Çeviriyi orijinal yazının tam üstüne çizer.
 */
class CeviriServisi : Service() {

    companion object {
        const val EXTRA_SONUC_KODU = "sonucKodu"
        const val EXTRA_VERI = "veri"
        const val ACTION_DURDUR = "com.ekrancevirmen.DURDUR"
        private const val KANAL = "canli_ceviri"
        private const val BILDIRIM_ID = 1
        private const val TAG = "EkranCevirmen"

        /** Kendi katmanımızın değişiminden sonra gelen kareleri bu süre "ekran değişti" saymayız. */
        private const val KENDI_DEGISIM_PAYI_MS = 400L

        @Volatile var calisiyor = false
            private set
    }

    private lateinit var wm: WindowManager
    private val ana = Handler(Looper.getMainLooper())
    private val arkaThread = HandlerThread("ekran-yakalama").apply { start() }
    private val arka = Handler(arkaThread.looper)
    private val isci = Executors.newSingleThreadExecutor()

    private var projeksiyon: MediaProjection? = null
    private var sanalEkran: VirtualDisplay? = null

    // --- Sadece `arka` thread'inde erişilir
    private var okuyucu: ImageReader? = null
    private var sonKare: Image? = null
    private var sonKareZamani = 0L

    @Volatile private var sonKatmanDegisimi = 0L
    @Volatile private var ekranDegisti = true
    @Volatile private var balonAlani = Rect()

    private var genislik = 0
    private var yukseklik = 0
    private var dpi = 0

    private lateinit var katman: CeviriKatmani
    private lateinit var balon: TextView
    private lateinit var balonParams: WindowManager.LayoutParams

    private var canli = false
    private var mesgul = false
    @Volatile private var modelHazir = false
    private var aralikMs = 1000L

    private lateinit var tanimayici: TextRecognizer
    private lateinit var cevirmen: Translator
    private var satirAyirici = " "
    private val onbellek = LruCache<String, String>(500)

    override fun onBind(intent: Intent?): IBinder? = null

    // ------------------------------------------------------------------ Başlatma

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

        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(sonucKodu, veri)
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
        katmanlariEkle()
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

    /** `arka` thread'inde çalışır. Ekran boyutu değişince (döndürme) yeniden çağrılır. */
    private fun yakalamayiKur() {
        val eski = okuyucu
        sonKare?.close()
        sonKare = null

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
        ekranDegisti = true
    }

    private fun kareGeldi(r: ImageReader) {
        val img = try { r.acquireLatestImage() } catch (e: IllegalStateException) { null } ?: return
        if (r !== okuyucu) { img.close(); return }
        sonKare?.close()
        sonKare = img
        sonKareZamani = SystemClock.uptimeMillis()
        // Bizim katmanımız değişmediği halde yeni kare geldiyse altındaki ekran değişmiştir
        if (sonKareZamani - sonKatmanDegisimi > KENDI_DEGISIM_PAYI_MS) ekranDegisti = true
    }

    // ------------------------------------------------------------------ Katmanlar

    @SuppressLint("ClickableViewAccessibility")
    private fun katmanlariEkle() {
        val d = resources.displayMetrics.density

        // 1) Çeviri katmanı: tam ekran, dokunmaları alttaki uygulamaya geçirir
        katman = CeviriKatmani(this)
        val kp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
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
            // Android 12+: başka uygulamanın üstündeki pencere 0.8'den opaksa dokunmalar engellenir
            if (Build.VERSION.SDK_INT >= 31) {
                alpha = getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
            }
        }
        wm.addView(katman, kp)

        // 2) Yüzen balon: dokun = canlı çeviri aç/kapat, sürükle = taşı, uzun bas = kapat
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
                        sonKatmanDegisimi = SystemClock.uptimeMillis()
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
            // Balonun içindeki "Ç" harfini OCR okumasın diye bu alan yok sayılır
            balonAlani = Rect(k[0], k[1], k[0] + balon.width, k[1] + balon.height)
        }
    }

    private fun canliAyarla(acik: Boolean) {
        canli = acik
        (balon.background as GradientDrawable).setColor(
            if (acik) Color.parseColor("#E600B8D4") else Color.parseColor("#B3555555")
        )
        sonKatmanDegisimi = SystemClock.uptimeMillis()
        ana.removeCallbacks(dongu)
        if (acik) {
            ekranDegisti = true
            ana.post(dongu)
        } else {
            katman.guncelle(emptyList())
        }
    }

    // ------------------------------------------------------------------ Canlı döngü

    private val dongu = object : Runnable {
        override fun run() {
            if (!canli) return
            if (!mesgul && modelHazir && ekranDegisti) taramaBaslat()
            ana.postDelayed(this, aralikMs)
        }
    }

    /** Ana thread. Katmanı bir an gizler ki OCR kendi çevirimizi değil orijinal yazıyı görsün. */
    private fun taramaBaslat() {
        mesgul = true
        ekranDegisti = false
        val gizlendi = katman.icerikVar()
        val gizlemeZamani = SystemClock.uptimeMillis()
        if (gizlendi) {
            katman.visibility = View.INVISIBLE
            sonKatmanDegisimi = gizlemeZamani
        }
        arka.postDelayed({ kareyiAl(gizlemeZamani, gizlendi, 0) }, if (gizlendi) 100 else 0)
    }

    /** `arka` thread'i. Katman gizlendikten sonra gelen ilk kareyi bekler. */
    private fun kareyiAl(gizlemeZamani: Long, temizKareGerekli: Boolean, deneme: Int) {
        val kare = sonKare
        val kareEski = temizKareGerekli && sonKareZamani <= gizlemeZamani + 30
        if (kare == null || kareEski) {
            if (deneme < 8) {
                arka.postDelayed({ kareyiAl(gizlemeZamani, temizKareGerekli, deneme + 1) }, 50)
                return
            }
            if (kare == null) {
                ana.post { katmaniGoster(); mesgul = false }
                return
            }
        }
        val bmp = try { bitmapeCevir(kare) } catch (e: Exception) {
            Log.w(TAG, "Kare okunamadı", e); null
        }
        ana.post { katmaniGoster() }
        if (bmp == null) { ana.post { mesgul = false }; return }
        isci.execute { analizEt(bmp) }
    }

    private fun katmaniGoster() {
        if (katman.visibility != View.VISIBLE) {
            katman.visibility = View.VISIBLE
            sonKatmanDegisimi = SystemClock.uptimeMillis()
        }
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

    /** `isci` thread'i: OCR + çeviri. */
    private fun analizEt(bmp: Bitmap) {
        val kutular = mutableListOf<CeviriKatmani.Kutu>()
        try {
            val sonuc = Tasks.await(tanimayici.process(InputImage.fromBitmap(bmp, 0)), 10, TimeUnit.SECONDS)
            val balonA = balonAlani
            for (blok in sonuc.textBlocks) {
                val alan = blok.boundingBox ?: continue
                if (Rect.intersects(alan, balonA)) continue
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
                kutular += CeviriKatmani.Kutu(alan, ceviri)
            }
        } catch (e: Exception) {
            Log.w(TAG, "OCR hatası", e)
        } finally {
            bmp.recycle()
        }
        ana.post {
            if (canli && calisiyor) {
                katman.guncelle(kutular)
                sonKatmanDegisimi = SystemClock.uptimeMillis()
            }
            mesgul = false
        }
    }

    // ------------------------------------------------------------------ Döndürme

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!calisiyor) return
        val eskiG = genislik; val eskiY = yukseklik
        ekranOlculeriniAl()
        if (eskiG != genislik || eskiY != yukseklik) {
            katman.guncelle(emptyList())
            arka.post { yakalamayiKur() }
            balonParams.x = balonParams.x.coerceIn(0, genislik - balon.width)
            balonParams.y = balonParams.y.coerceIn(0, yukseklik - balon.height)
            wm.updateViewLayout(balon, balonParams)
            balonAlaniniGuncelle()
        }
    }

    // ------------------------------------------------------------------ Bildirim

    private fun bildirimKanaliOlustur() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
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

    // ------------------------------------------------------------------ Kapatma

    override fun onDestroy() {
        calisiyor = false
        canli = false
        ana.removeCallbacksAndMessages(null)
        if (::katman.isInitialized) runCatching { wm.removeView(katman) }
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
