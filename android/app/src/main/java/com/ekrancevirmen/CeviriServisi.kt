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
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognizer
import java.util.Locale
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

        /** Ekran görüntüsü en fazla bu genişlikte alınır (hız ve pil için). */
        /**
         * Ekran görüntüsünün KISA kenarı bu kadar piksele indirilir. Daha düşükte kalın ya da
         * süslü yazı tiplerinin harfleri birbirine yapışıyor ve OCR saçma okuyordu.
         */
        private const val YAKALAMA_KISA_KENAR = 1080
        /** OCR'ın bir satırdan emin olma oranı bunun altındaysa satır çevrilmez (saçma çeviri yerine orijinal kalır). */
        private const val MIN_GUVEN = 0.3f
        /** İki kaydırma ölçümü arasında en az bu kadar süre (saniyede ~40 ölçüm). */
        private const val TAKIP_ARALIK_MS = 12L

        /** Kaydırma bittikten sonra bu kadar sakin kalırsa yeni yazılar taranır. */
        private const val SAKIN_MS = 100L
        private const val ALTYAZI_ARALIK_MS = 250L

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
    @Volatile private var sabitKaldi = false
    private val aktifRenk = ArrayList<Int>()            // kutuların arka plan renkleri
    private val aktifMetin = ArrayList<String>()        // kutuların orijinal (kaynak) metinleri
    private var sonTakipZamani = 0L
    private var sonIslenenKare: Image? = null
    private var takipBekliyor = false

    // ---- Thread'ler arası
    /** 0: temiz, 1: yerinde küçük değişim, 2: kaydırma / yeni sayfa */
    @Volatile private var kirli = 2
    @Volatile private var sonHareket = 0L
    @Volatile private var balonAlani = Bolge(0, 0, 0, 0)
    @Volatile private var canli = false
    @Volatile private var modelHazir = false
    /**
     * Kutular (güvenli pencere) ekran görüntüsünde siyah görünüyor mu?
     * true: kutular kayarken görünür kalır, takipçi siyah alanları atlar.
     * false/null (bilinmiyor): yedek mod — kaydırırken kutular gizlenir, durunca yeni yerinde görünür.
     */
    @Volatile private var guvenliMod: Boolean? = null
    @Volatile private var kutularGorunur = true
    @Volatile private var kutuGosterimZamani = 0L

    // Ekran görüntüsü ekrandan küçük alınır. aktif, maskeler, takip: YAKALAMA koordinatında.
    // Katmana verilirken ekran koordinatına çevrilir.
    @Volatile private var yakalamaG = 0
    @Volatile private var yakalamaY = 0
    @Volatile private var olcek = 1f   // ekran / yakalama

    // ---- Ana thread
    private var genislik = 0
    private var yukseklik = 0
    private var dpi = 0
    private lateinit var katman: CeviriKatmani
    private lateinit var balon: TextView
    private lateinit var balonParams: WindowManager.LayoutParams
    private var mesgul = false
    /** Kullanıcı bir kutuya dokundu: çeviriler kısa süre gizli, orijinal görünüyor. */
    private var duraklatildi = false
    /** Yedek mod: kaydırma sırasında kutular gizli. */
    private var gizliKaydirma = false
    private var ipucuGosterildi = false
    private var sonTarama = 0L
    private var aralikMs = 1000L

    private lateinit var tanimayici: TextRecognizer
    private lateinit var cevirmen: Translator
    private var satirAyirici = " "
    private var hedefDil: Locale = Locale.ROOT
    private var kaynakDil: Locale = Locale.ROOT
    /** İngilizce kaynak için yazım düzeltici (sözlük açılışta arka planda yüklenir). */
    @Volatile private var duzeltici: YazimDuzeltici? = null
    /** İngilizce deyimler: çeviriden önce düz anlamıyla değiştirilir. */
    @Volatile private var deyimler: Deyimler? = null
    private val onbellek = LruCache<String, String>(3000)
    /** Çeviriler telefona kaydedilir: uygulama kapanıp açılsa da tekrar çevrilmez. */
    private var onbellekDosyasi: java.io.File? = null
    private var onbellekDegisti = false
    private var sonKayit = 0L
    /** Altyazı modu: sadece ekranın alt kısmı çevrilir. */
    @Volatile private var altyaziModu = false

    // Son başarılı taramadan beri yeniden okunması gereken satır aralıkları (yakalama koordinatı).
    // Artımlı taramada sadece bu şerit okunur (ekranın tamamı yerine): çok daha hızlı.
    // Sadece `arka` thread'i.
    private val kirliSeritler = ArrayList<IntArray>()
    /** Kirli şeritlerin toplam yüksekliği (ana thread de okur; listeye dokunmadan). */
    @Volatile private var kirliSeritToplam = 0
    /** Ana thread: son tam (bütün ekran) taramanın zamanı. */
    private var sonTamTarama = 0L
    /** Kaydırmadan sonra kutular yerinde mi diye bir tam okuma gerekiyor (arka yazar, ana okur). */
    @Volatile private var dogrulamaGerekli = false
    /** Ana thread: bir sonraki tarama bütün ekranı (kutular gizli) okusun. */
    private var tamIste = false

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
        katman = CeviriKatmani(this, wm) { orijinaliGoster() }
        katman.yaziOlcegi = getSharedPreferences("ayarlar", MODE_PRIVATE).getFloat("yazi_olcegi", 1f)
        katman.uzunBasildi = { bilgiGoster(it) }
        canliAyarla(true)
        return START_NOT_STICKY
    }

    private fun ayarlariYukle() {
        val prefs = getSharedPreferences("ayarlar", MODE_PRIVATE)
        val kaynak = Diller.kaynak(prefs.getString("kaynak", null))
        val hedef = Diller.hedef(prefs.getString("hedef", null))
        aralikMs = prefs.getLong("aralik_ms", 600L)

        tanimayici = Diller.tanimayici(kaynak.alfabe)
        satirAyirici = Diller.satirAyirici(kaynak.alfabe)
        altyaziModu = prefs.getString("alan", "tum") == "alt"
        val dosya = java.io.File(filesDir, "onbellek6_${kaynak.kod}_${hedef.kod}.tsv")
        onbellekDosyasi = dosya
        isci.execute {
            // Eski sürüm önbellekleri (hatalı çeviriler içerebilir) silinsin
            filesDir.listFiles()?.filter { it.name.startsWith("onbellek") && !it.name.startsWith("onbellek6_") }
                ?.forEach { it.delete() }
            onbellegiYukle(dosya)
        }
        duzeltici = null
        deyimler = null
        if (kaynak.kod == "en") isci.execute {
            deyimler = try {
                assets.open("deyimler_en.txt").bufferedReader().use { Deyimler.oku(it) }
            } catch (e: Exception) { Log.w(TAG, "Deyimler okunamadı", e); null }
            duzeltici = try {
                assets.open("sozluk_en.txt").bufferedReader().use { YazimDuzeltici.oku(it) }
            } catch (e: Exception) { Log.w(TAG, "Sözlük okunamadı", e); null }
        }
        hedefDil = Locale.forLanguageTag(hedef.kod)
        kaynakDil = Locale.forLanguageTag(kaynak.kod)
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
        val kisa = minOf(genislik, yukseklik)
        val o = if (kisa > YAKALAMA_KISA_KENAR) kisa / YAKALAMA_KISA_KENAR.toFloat() else 1f
        yakalamaG = (genislik / o).toInt()
        yakalamaY = (yukseklik / o).toInt()
        olcek = o
    }

    private fun ekrana(b: Bolge): Bolge {
        val o = olcek
        return Bolge((b.sol * o).toInt(), (b.ust * o).toInt(), (b.sag * o).toInt(), (b.alt * o).toInt())
    }

    /** `arka` thread'i. Ekran boyutu değişince (döndürme) yeniden çağrılır. */
    private fun yakalamayiKur() {
        val eski = okuyucu
        sonKare?.close()
        sonKare = null
        oncekiProfil = null

        val yeni = ImageReader.newInstance(yakalamaG, yakalamaY, PixelFormat.RGBA_8888, 3)
        yeni.setOnImageAvailableListener({ kareGeldi(it) }, arka)
        okuyucu = yeni

        val se = sanalEkran
        if (se == null) {
            // Android 14+: aynı izinle yalnızca bir kez createVirtualDisplay çağrılabilir
            sanalEkran = projeksiyon?.createVirtualDisplay(
                "EkranCevirmen", yakalamaG, yakalamaY, (dpi / olcek).toInt(),
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                yeni.surface, null, arka
            )
        } else {
            se.resize(yakalamaG, yakalamaY, (dpi / olcek).toInt())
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
        // Çok sık ölçme (telefonu yorar). Atlanan kare kaybolmasın diye biraz sonra son kareyi işle.
        if (sonKareZamani - sonTakipZamani < TAKIP_ARALIK_MS) {
            if (!takipBekliyor) {
                takipBekliyor = true
                arka.postDelayed(bekleyenTakip, TAKIP_ARALIK_MS)
            }
            return
        }
        takipEt(img)
    }

    private val bekleyenTakip = Runnable {
        takipBekliyor = false
        val k = sonKare
        if (canli && k != null && k !== sonIslenenKare) takipEt(k)
    }

    private fun takipEt(img: Image) {
        sonIslenenKare = img
        sonTakipZamani = SystemClock.uptimeMillis()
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
        // Kutular hız tahminiyle yazıyla aynı yerde çizildiği için küçük bir pay yeterli.
        // (Pay büyük olursa hızlı kaydırmada tüm ekran maskelenir ve takip kopar.)
        // Güvenli modda kutular karede siyah göründüğü için kendiliğinden atlanır, maske gerekmez.
        val pay = 8 + abs(sonDy)
        val maske = ArrayList<Bolge>(aktif.size + eskiMaskeler.size + 1)
        if (guvenliMod != true && kutularGorunur) for (k in aktif) maske += k.genisletDikey(8, pay)
        for (m in eskiMaskeler) maske += m.first
        maske += balonAlani.genislet(16)
        if (altyaziModu) maske += Bolge(0, 0, img.width, altyaziUst(img.height))

        val duzlem = img.planes[0]
        val profil = KaydirmaTakipcisi.profilCikar(
            duzlem.buffer, img.width, img.height, duzlem.rowStride, duzlem.pixelStride, maske
        )
        val onceki = oncekiProfil
        oncekiProfil = profil
        if (onceki == null) return

        val s = KaydirmaTakipcisi.karsilastir(onceki, profil, aktif, sonDy)
        if (altyaziModu) {
            // Videoda "kaydırma" yok: her değişim sadece yeniden okuma sebebi
            sonDy = 0
            if (s.tur != Tur.AYNI && kirli == 0) kirli = 1
            return
        }
        // Yedek modda kutularımız ekran görüntüsünde görünür: az önce kutu eklediysek/gizlediysek
        // ya da gösterdiysek oluşan küçük farklar bizden kaynaklıdır, yeniden tarama sebebi değil.
        // (Yoksa çok yazılı ekranda tara → göster → "değişti" → tara döngüsü: sürekli yanıp sönme.)
        val kendiDegisimimiz = guvenliMod != true && ::katman.isInitialized &&
            simdi - katman.sonDegisim < 250
        sonDy = if (s.tur == Tur.KAYDI) s.dy else 0
        when (s.tur) {
            Tur.AYNI -> Unit
            Tur.KUCUK_DEGISIM -> if (!kendiDegisimimiz) {
                if (kirli == 0) kirli = 1
                // Sadece değişen satırları yeniden oku (bütün ekranı değil): çok daha hızlı
                // (bol paylı: balonun/paragrafın tamamı okunsun, yarım cümle çevrilmesin)
                if (s.degisenUst >= 0) seritEkle(s.degisenUst - img.height / 10, s.degisenAlt + img.height / 10)
                else seritEkle(0, img.height)
                bayatlariSil(s.bayat, simdi)
            }
            Tur.KAYDI -> {
                if (guvenliMod == true && aktif.isNotEmpty()) dogrulamaGerekli = true
                seritleriKaydir(s.dy, img.height)
                hareketSayaci++
                sonHareket = simdi
                kirli = 2
                if (guvenliMod != true && kutularGorunur && aktif.isNotEmpty()) {
                    // Yedek mod: kutuları kaydırma bitene kadar gizle. Gizlenme birkaç kare
                    // sürebileceği için bu arada eski yerlerini geniş maskele.
                    val bitis = simdi + 300
                    for (k in aktif) eskiMaskeler += k.genisletDikey(8, 8 + 3 * abs(s.dy)) to bitis
                    ana.post {
                        if (!gizliKaydirma) { gizliKaydirma = true; kutulariGoster(false) }
                    }
                }
                for (i in aktif.indices) if (s.hareketli[i]) aktif[i] = aktif[i].kaydir(s.dy)
                // Sayfa kayarken yerinde kalan kutu varsa (başlık/menü olabilir, ama yanlış da olabilir)
                // kaydırma bitince her şeyi baştan doğrula
                if (s.hareketli.any { !it }) sabitKaldi = true
                val n = nesil
                val kopya = aktif.map { ekrana(it) }
                val hareketli = s.hareketli
                val dy = (s.dy * olcek).toInt()
                ana.post { katman.konumlariGuncelle(n, kopya, hareketli, dy, simdi) }
                if (!kendiDegisimimiz) bayatlariSil(s.bayat, simdi)
            }
            Tur.SAHNE_DEGISTI, Tur.BILINMIYOR -> {
                hareketSayaci++
                sonHareket = simdi
                kirli = 2
                kutulariTemizle()
            }
        }
    }

    /**
     * `arka` thread'i. Çevresindeki yazı değişen kutuları HEMEN kaldır (yeni tarama beklenmez),
     * ve yeni yazıları çevirmek için hızlı bir tarama iste.
     */
    private fun bayatlariSil(bayat: BooleanArray, simdi: Long) {
        if (bayat.size != aktif.size || bayat.none { it }) return
        val bitis = simdi + 600
        val kalan = ArrayList<Bolge>()
        val kalanRenk = ArrayList<Int>()
        val kalanMetin = ArrayList<String>()
        for (i in aktif.indices) {
            if (bayat[i]) { eskiMaskeler += aktif[i].genislet(12) to bitis; seritEkle(aktif[i].ust - 16, aktif[i].alt + 16) }
            else { kalan += aktif[i]; kalanRenk += aktifRenk[i]; kalanMetin += aktifMetin.getOrElse(i) { "" } }
        }
        aktif.clear(); aktif += kalan
        aktifRenk.clear(); aktifRenk += kalanRenk
        aktifMetin.clear(); aktifMetin += kalanMetin
        val eski = nesil
        nesil++
        val yeni = nesil
        val sil = bayat.copyOf()
        ana.post { katman.kutulariSil(eski, yeni, sil) }
        hareketSayaci++   // yoldaki tarama sonuçları artık eski
        kirli = 2
        sonHareket = simdi
    }

    /** `arka` thread'i. */
    private fun kutulariTemizle() {
        if (aktif.isEmpty()) return
        val bitis = SystemClock.uptimeMillis() + 600
        for (k in aktif) eskiMaskeler += k.genislet(12) to bitis
        aktif.clear()
        aktifRenk.clear()
        aktifMetin.clear()
        nesil++
        val n = nesil
        ana.post { if (::katman.isInitialized) katman.kutulariAyarla(n, emptyList()) }
    }

    // ================================================================== Katmanlar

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
                    else if (e.action == MotionEvent.ACTION_UP && e.eventTime - e.downTime < 800) {
                        // Çift dokunma: çevirili ekran görüntüsü. Tek dokunma: canlı çeviri aç/kapat.
                        if (tekDokunmaBekliyor) {
                            ana.removeCallbacks(tekDokunma)
                            tekDokunmaBekliyor = false
                            ekranGoruntusuAl()
                        } else {
                            tekDokunmaBekliyor = true
                            ana.postDelayed(tekDokunma, 280)
                        }
                    }
                }
            }
            true
        }
        wm.addView(balon, balonParams)
        balonAlaniniGuncelle()
    }

    private var tekDokunmaBekliyor = false
    private val tekDokunma = Runnable { tekDokunmaBekliyor = false; canliAyarla(!canli) }

    /**
     * Çeviri kutuları güvenli pencere olduğu için telefonun kendi ekran görüntüsü engellenir.
     * Bunun yerine: son kareyi al, kutuları üstüne kendimiz çiz, galeriye kaydet.
     */
    private fun ekranGoruntusuAl() {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Ekran görüntüsü için Android 10 veya üstü gerekli", Toast.LENGTH_SHORT).show()
            return
        }
        arka.post {
            val kare = sonKare ?: return@post
            val ham = try { bitmapeCevir(kare) } catch (e: Exception) { null } ?: return@post
            ana.post {
                val sonuc = try {
                    val tam = Bitmap.createScaledBitmap(ham, genislik, yukseklik, true)
                    if (tam != ham) ham.recycle()
                    val tuval = android.graphics.Canvas(tam)
                    katman.ciz(tuval)
                    // Bilgi penceresi de güvenli pencere: karede siyah, kendimiz çizelim
                    bilgiPenceresi?.let { b ->
                        if (b.isAttachedToWindow) {
                            val k = IntArray(2)
                            b.getLocationOnScreen(k)
                            tuval.save(); tuval.translate(k[0].toFloat(), k[1].toFloat()); b.draw(tuval); tuval.restore()
                        }
                    }
                    tam
                } catch (e: Exception) {
                    Log.w(TAG, "Ekran görüntüsü çizilemedi", e); null
                }
                if (sonuc != null) isci.execute { galeriyeKaydet(sonuc) }
            }
        }
    }

    /** `isci` thread'i. Resimler › EkranCevirmen klasörüne kaydeder (Android 10+, izin gerekmez). */
    private fun galeriyeKaydet(bmp: Bitmap) {
        val ad = "ceviri_" + java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date()) + ".jpg"
        val tamam = try {
            val degerler = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, ad)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/EkranCevirmen")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, degerler)
                ?: throw IllegalStateException("Kayıt açılamadı")
            contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Ekran görüntüsü kaydedilemedi", e); false
        } finally {
            bmp.recycle()
        }
        ana.post {
            Toast.makeText(
                this,
                if (tamam) "Ekran görüntüsü kaydedildi (Galeri › EkranCevirmen)" else "Ekran görüntüsü kaydedilemedi",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun balonAlaniniGuncelle() {
        balon.post {
            val k = IntArray(2)
            balon.getLocationOnScreen(k)
            // Balonun içindeki "Ç" harfi OCR'a ve takibe karışmasın
            val o = olcek // yakalama koordinatına çevir
            balonAlani = Bolge(
                (k[0] / o).toInt(), (k[1] / o).toInt(),
                ((k[0] + balon.width) / o).toInt(), ((k[1] + balon.height) / o).toInt()
            )
        }
    }

    private fun canliAyarla(acik: Boolean) {
        canli = acik
        (balon.background as GradientDrawable).setColor(
            if (acik) Color.parseColor("#E600B8D4") else Color.parseColor("#B3555555")
        )
        ana.removeCallbacks(dongu)
        if (acik) {
            gizliKaydirma = false
            kutulariGoster(true)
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
            // Altyazı modunda kutular altyazıyı örtmediği için gizlemeden sık sık okunabilir
            val aralik = if (altyaziModu) ALTYAZI_ARALIK_MS else aralikMs
            // Kaydırma bittikten bir süre sonra bütün ekranı bir kez baştan oku: takip yanılıp
            // yanlış yerde bıraktığı kutular düzelir, altlarında kalan yazılar da çevrilir
            if (dogrulamaGerekli && k == 0 && !mesgul && !altyaziModu && simdi - sonHareket > 1000) {
                dogrulamaGerekli = false
                tamIste = true
                kirli = 1
            }
            val vakitGeldi = kirli == 2 || simdi - sonTarama >= aralik || tamIste
            if (!mesgul && !duraklatildi && modelHazir && kirli > 0 && sakin && vakitGeldi) taramaBaslat()
            ana.postDelayed(this, 50)
        }
    }

    /** Ana thread. Katmanı bir an gizler ki OCR kendi çevirimizi değil orijinal yazıyı görsün. */
    private fun taramaBaslat() {
        mesgul = true
        val k = kirli
        kirli = 0
        sonTarama = SystemClock.uptimeMillis()
        // Altyazı modunda çeviri altyazının ÜSTÜNDE durur, orijinali örtmez: gizlemeye gerek yok
        val icerik = katman.icerikVar() && kutularGorunur && !altyaziModu
        // Güvenli modda kutular ekran görüntüsünde siyah görünür, OCR onları okuyamaz.
        // Kaydırmadan sonra sadece YENİ gelen yazıları oku: kutuları gizlemeye gerek yok,
        // hem yanıp sönme olmaz hem de beklemeden hemen taranır.
        // Yerinde küçük değişimde de (örn. yeni mesaj, açılan menü) sadece değişen şerit okunur.
        val yakH = yakalamaY.takeIf { it > 0 } ?: Int.MAX_VALUE
        val toplam = kirliSeritToplam
        val kucukSerit = toplam in 1 until (yakH.toLong() * 6 / 10)
        // Ara sıra (ve kaydırma bitince bir kez) bütün ekran okunur ki yanlış yerde kalan kutular
        // düzelsin. Kutular GİZLENMEDEN (yanıp sönme olmasın): siyah kutunun dışına taşan ya da
        // başka yerde görünen yazı, kutunun yanlış yerde olduğunu gösterir.
        val tumEkran = tamIste || (k == 1 && sonTarama - sonTamTarama > 4000)
        val artimli = icerik && guvenliMod == true && !sabitKaldi && (k == 2 || kucukSerit || tamIste)
        tamIste = false
        if (tumEkran || !artimli) sonTamTarama = sonTarama
        if (!artimli) sabitKaldi = false
        val gizlendi = icerik && !artimli
        val gizlemeZamani = SystemClock.uptimeMillis()
        if (gizlendi) kutulariGoster(false)
        arka.postDelayed({ kareyiAl(gizlemeZamani, gizlendi, 0, artimli, artimli && tumEkran) }, if (gizlendi) 50 else 0)
    }

    /** `arka` thread'i. Katman gizlendikten sonra gelen ilk kareyi bekler. */
    private fun kareyiAl(
        gizlemeZamani: Long, temizKareGerekli: Boolean, deneme: Int, artimli: Boolean = false, tumEkran: Boolean = false,
    ) {
        val kare = sonKare
        val kareEski = temizKareGerekli && sonKareZamani <= gizlemeZamani + 50
        if (kare == null || kareEski) {
            if (deneme < 20) {
                arka.postDelayed({ kareyiAl(gizlemeZamani, temizKareGerekli, deneme + 1, artimli, tumEkran) }, 16)
                return
            }
            if (kare == null) {
                ana.post { gizliKaydirma = false; kutulariGoster(!duraklatildi); mesgul = false }
                return
            }
        }
        val sayac = hareketSayaci
        val bmp = try { bitmapeCevir(kare) } catch (e: Exception) {
            Log.w(TAG, "Kare okunamadı", e); null
        }
        // Temiz kare alındı: kutuları (yedek modda kaydırmadan sonra takip edilen yeni yerlerinde) göster
        ana.post { gizliKaydirma = false; kutulariGoster(!duraklatildi) }
        if (bmp == null) { ana.post { mesgul = false }; return }
        // Artımlı taramada mevcut kutuların yerleri: o alanlardaki yazı zaten çevrili
        val mevcut = if (artimli) aktif.map { Rect(it.sol, it.ust, it.sag, it.alt) } else null
        val mevcutNesil = nesil
        // Okunacak satırlar: artımlıda sadece kirli şerit, altyazı modunda ekranın altı
        var y0 = 0
        var y1 = bmp.height
        if (artimli && !tumEkran && kirliSeritler.isNotEmpty()) {
            y0 = (kirliSeritler.minOf { it[0] } - 24).coerceAtLeast(0)
            y1 = (kirliSeritler.maxOf { it[1] } + 24).coerceAtMost(bmp.height)
            // Sınır bir yazı satırının ortasından geçmesin (yarım satır okunup atlanıyordu):
            // en yakın boş (düz renk) satır aralığına kaydır
            if (y0 > 0) y0 = sakinSatir(bmp, y0, -1)
            if (y1 < bmp.height) y1 = sakinSatir(bmp, y1, +1)
            if (y1 - y0 > bmp.height * 7 / 10) { y0 = 0; y1 = bmp.height }
        }
        if (altyaziModu) y0 = maxOf(y0, altyaziUst(bmp.height))
        if (y1 - y0 < 16) { y0 = 0; y1 = bmp.height }
        val serit = intArrayOf(y0, y1)
        // Altyazı modunda kendi kutularımızı okumayalım
        val atla = if (altyaziModu) aktif.map { Rect(it.sol, it.ust, it.sag, it.alt) } else null
        val mevcutRenk = if (artimli) aktifRenk.toList() else null
        val mevcutMetin = if (artimli) aktifMetin.toList() else null
        isci.execute { analizEt(bmp, sayac, mevcut, mevcutNesil, serit, atla, mevcutRenk, mevcutMetin) }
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

    /** Bir taramanın sonuçları parça parça ekrana gönderilirken ortak durum. */
    private class Yayin(var beklenenNesil: Int) {
        @Volatile var iptal = false
        /** Artımlı taramada yanlış yerde kaldığı anlaşılan mevcut kutular (silinecek). */
        var celisen: BooleanArray? = null
        var ilkYapildi = false
        var ilkUygulandi = false
    }

    /** `isci` thread'i: OCR + çeviri + renk örnekleme. */
    private fun analizEt(
        bmp: Bitmap, sayac: Int, mevcut: List<Rect>?, mevcutNesil: Int, serit: IntArray, atla: List<Rect>?,
        mevcutRenk: List<Int>? = null, mevcutMetin: List<String>? = null,
    ) {
        val altyazi = atla != null
        val yayin = Yayin(mevcutNesil)
        var kutular = ArrayList<CeviriKatmani.Kutu>()   // ekran koordinatında (katman için)
        var alanlar = ArrayList<Bolge>()                // yakalama koordinatında (takip için)
        var kaynaklar = ArrayList<String>()             // orijinal metinler
        try {
            val (y0, y1) = serit[0] to serit[1]
            if (mevcut != null && mevcutRenk != null) {
                // Mevcut kutular hâlâ yazının üstünde mi? Kutunun hemen çevresi, kutu konduğu
                // andakiyle aynı renkte olmalı. Değilse kutu kaymış/takılı kalmış: sil.
                for (i in mevcut.indices) {
                    val renk = mevcutRenk.getOrNull(i) ?: continue
                    val simdi = arkaPlanRengi(bmp, mevcut[i], mevcut) ?: continue
                    val fark = abs(Color.red(renk) - Color.red(simdi)) + abs(Color.green(renk) - Color.green(simdi)) +
                        abs(Color.blue(renk) - Color.blue(simdi))
                    if (fark > 110) {
                        val c = yayin.celisen ?: BooleanArray(mevcut.size).also { yayin.celisen = it }
                        c[i] = true
                    }
                }
            }
            val kirpik = y0 > 0 || y1 < bmp.height
            val girdi = if (kirpik) Bitmap.createBitmap(bmp, 0, y0, bmp.width, y1 - y0) else bmp
            val sonuc = try {
                Tasks.await(tanimayici.process(InputImage.fromBitmap(girdi, 0)), 10, TimeUnit.SECONDS)
            } finally {
                if (kirpik) girdi.recycle()
            }
            val balonA = balonAlani
            val balonR = Rect(balonA.sol, balonA.ust, balonA.sag, balonA.alt)
            // Önce bütün blokları topla, önbellekte olmayanların hepsini AYNI ANDA çeviriye gönder
            var yenidenOkumaHakki = 3   // tarama başına (her biri ~0.1 sn); sonuçlar hafızada
            class Aday(val alan: Rect, val metin: String, val satir: Int, val satirlar: List<String>, val ham: String)
            val bloklar = ArrayList<Paragraf>()
            for (blok in sonuc.textBlocks) {
                val alan = Rect(blok.boundingBox ?: continue)
                alan.offset(0, y0)
                // Şeridin iç kenarına değen blok yarım okunmuş olabilir: atla
                if ((y0 > 0 && alan.top <= y0 + 3) || (y1 < bmp.height && alan.bottom >= y1 - 3)) continue
                if (atla != null && atla.any { Rect.intersects(genis(it), alan) }) continue
                if (Rect.intersects(alan, balonR)) continue
                if (mevcut != null) {
                    // Mevcut kutular karede siyah: altındaki yazı okunamaz. Bir blok kutuyla
                    // örtüşüyor ama büyük kısmı DIŞARIDA kalıyorsa kutu yazıdan kaymış (yanlış
                    // yerde takılı kalmış) demektir: o kutuyu sil, bloğu yeniden çevir.
                    val ortusen = mevcut.indices.filter { Rect.intersects(genis(mevcut[it]), alan) }
                    if (ortusen.isNotEmpty()) {
                        val alanA = alan.width().toLong() * alan.height()
                        var icerde = 0L
                        for (i in ortusen) {
                            val k = Rect(mevcut[i])
                            if (k.intersect(alan)) icerde += k.width().toLong() * k.height()
                        }
                        if (icerde == 0L || alanA <= 0 || icerde * 100 >= alanA * 65) continue
                        val c = yayin.celisen ?: BooleanArray(mevcut.size).also { yayin.celisen = it }
                        for (i in ortusen) c[i] = true
                    }
                }
                // Eğik yazı (logo, süs) kutuya oturmaz ve genelde yanlış okunur
                // Çok eğik yazı (logo, süs) kutuya oturmaz; manga balonlarındaki hafif eğim sorun değil
                if (blok.lines.any { abs(it.angle) > 30f }) continue
                // Okuma motoru emin değilse (küçük, eğik, el yazısı): bölgeyi büyütüp düzleştirip
                // tekrar okut; daha emin okuma çıkarsa onu kullan
                var kaynakSatirlar: List<Text.Line> = blok.lines
                var yenidenOkundu = false
                val ilkGuven = blok.lines.map { it.confidence }.average()
                if (ilkGuven < 0.75) {
                    // Aynı blok daha önce yeniden okunduysa sonucu hafızadan al (her taramada
                    // tekrar okumak hem yavaşlatıyor hem kaydırmayı takıltıyordu)
                    val anahtar = blok.text
                    val hafizada = synchronized(yenidenOkunanlar) { yenidenOkunanlar.containsKey(anahtar) }
                    val yeni: List<Text.Line>? = if (hafizada) {
                        synchronized(yenidenOkunanlar) { yenidenOkunanlar[anahtar] }
                    } else if (yenidenOkumaHakki > 0) {
                        yenidenOkumaHakki--
                        val aci = blok.lines.map { it.angle }.average().toFloat()
                        yenidenOku(bmp, alan, aci)
                            ?.takeIf { it.isNotEmpty() && it.map { l -> l.confidence }.average() > ilkGuven + 0.05 }
                            .also { sonuc -> synchronized(yenidenOkunanlar) { yenidenOkunanlar[anahtar] = sonuc } }
                    } else null
                    if (yeni != null) {
                        kaynakSatirlar = yeni
                        yenidenOkundu = true
                    }
                }
                // Emin olunmayan satırları at; bloğun çoğu şüpheliyse hiç çevirme
                // Satırı düzelt; güveni düşük olsa bile düzeltilmiş hali gerçek kelimelere
                // benziyorsa tut (bulanık manga yazısında ilk satır böyle düşüyordu)
                val duzeltilmis = kaynakSatirlar.filter { it.text.isNotBlank() }.map { it to duzelt(yazimiDuzelt(it)) }
                val tutulan = duzeltilmis.filter { (l, d) -> l.confidence >= MIN_GUVEN || kelimeyeBenziyor(d) }
                val iyi = tutulan.map { it.first }
                if (iyi.isEmpty() || iyi.size * 2 < kaynakSatirlar.size) continue
                // Çizgi roman/manga fontlarında güven düşük çıkar ama okuma doğrudur. Düşük güvende
                // kelimelere bak: gerçek kelimelere benziyorsa çevir, karmaşıksa atla.
                val satirlar = tutulan.map { it.second }.toMutableList()
                val hamSatirlar = iyi.map { it.text }
                val ortGuven = iyi.map { it.confidence }.average()
                if (ortGuven < 0.65 && !kelimeyeBenziyor(satirlar.joinToString(" "))) continue
                if (iyi.size == kaynakSatirlar.size || yenidenOkundu) {
                    bloklar += Paragraf(alan, satirlar, hamSatirlar.toMutableList())
                } else {
                    // Sadece iyi satırların alanını kapla
                    val r0 = Rect(iyi[0].boundingBox ?: alan)
                    for (l in iyi) l.boundingBox?.let { r0.union(it) }
                    r0.offset(0, y0)
                    bloklar += Paragraf(r0, satirlar, hamSatirlar.toMutableList())
                }
            }
            val adaylar = ArrayList<Aday>()
            for (p in paragraflaraBirlestir(bloklar, gevsek = altyazi)) {
                val metin = satirlariBirlestir(p.satirlar).trim()
                if (metin.length < 2 || metin.none { it.isLetter() }) continue
                adaylar += Aday(p.alan, metin, p.satirlar.size, p.satirlar.toList(), p.ham.joinToString(" / "))
            }
            // Aynı uzun cümle hem eski bir kutuda hem başka yerde okunduysa eski kutu takılı kalmış
            if (mevcut != null && mevcutMetin != null) {
                for (a in adaylar) {
                    if (a.metin.length < 12) continue
                    for (j in mevcutMetin.indices) {
                        if (mevcutMetin[j] != a.metin || Rect.intersects(mevcut[j], a.alan)) continue
                        val c = yayin.celisen ?: BooleanArray(mevcut.size).also { yayin.celisen = it }
                        c[j] = true
                    }
                }
            }
            // Önbellektekiler (anında hazır) önce, sonra yukarıdan aşağıya
            adaylar.sortWith(compareBy({ onbellek.get(it.metin) == null }, { it.alan.top }))
            val gorevler = adaylar.associate { a ->
                a.metin to (if (onbellek.get(a.metin) == null) cevirmen.translate(cevrilecek(a.metin)) else null)
            }

            // Çok yazı varsa hepsinin bitmesini bekleme: hazır olanları parça parça göster
            var sonYayin = SystemClock.uptimeMillis()
            for (aday in adaylar) {
                if (yayin.iptal) break
                val alan = aday.alan
                val metin = aday.metin
                var ceviri = onbellek.get(metin) ?: try {
                    gorevler[metin]?.let { Tasks.await(it, 8, TimeUnit.SECONDS) }
                        ?.also { onbellek.put(metin, it); onbellekDegisti = true }
                } catch (e: Exception) {
                    Log.w(TAG, "Çeviri hatası", e); null
                }
                if (ceviri != null) ceviri = eksikseParcalaCevir(metin, ceviri, aday.satirlar)
                if (ceviri != null && !ceviri.equals(metin, ignoreCase = true)) {
                    // (Zaten hedef dilde olan yazıların üstünü kapatma)
                    if (altyazi) {
                        // Altyazı: çeviri orijinalin hemen üstünde, koyu şerit üzerinde ortalı
                        val b = altyaziKutusu(alan, bmp.width)
                        alanlar += b
                        kaynaklar += metin
                        kutular += CeviriKatmani.Kutu(
                            alan = ekrana(b),
                            metin = buyukKucukUyarla(metin, ceviri),
                            arkaRenk = Color.rgb(18, 18, 18),
                            yaziRenk = Color.WHITE,
                            satirSayisi = aday.satir,
                            ortala = true,
                            kaynak = metin, ham = aday.ham, cevrilen = cevrilecek(metin),
                        )
                    } else {
                        val arkaRenk = arkaPlanRengi(bmp, alan)
                        val yaziRenk = yaziRengi(bmp, alan, arkaRenk)
                        val b = Bolge(alan.left, alan.top, alan.right, alan.bottom)
                        alanlar += b
                        kaynaklar += metin
                        kutular += CeviriKatmani.Kutu(
                            alan = ekrana(b),
                            metin = buyukKucukUyarla(metin, ceviri),
                            arkaRenk = arkaRenk,
                            yaziRenk = yaziRenk,
                            satirSayisi = aday.satir,
                            kaynak = metin, ham = aday.ham, cevrilen = cevrilecek(metin),
                        )
                    }
                }
                val simdi = SystemClock.uptimeMillis()
                if (!altyazi && kutular.isNotEmpty() && simdi - sonYayin >= 300) {
                    yayinla(yayin, sayac, mevcut != null, kutular, alanlar, kaynaklar, son = false)
                    kutular = ArrayList(); alanlar = ArrayList(); kaynaklar = ArrayList()
                    sonYayin = simdi
                }
            }
        } catch (e: Exception) {
            // Örn. yazı tanıma modeli Google Play Hizmetleri'nden henüz inmedi: mevcut
            // çevirileri silme, biraz sonra tekrar dene
            Log.w(TAG, "OCR hatası", e)
            if (kutular.isEmpty() && !yayin.ilkYapildi) {
                yayin.iptal = true
                kirli = maxOf(kirli, 1)
            }
        } finally {
            bmp.recycle()
        }
        yayinla(yayin, sayac, mevcut != null, kutular, alanlar, kaynaklar, son = true)
        if (onbellekDegisti && SystemClock.uptimeMillis() - sonKayit > 10_000) onbellegiKaydet()
    }

    /** Yeniden okunan blokların sonucu (ilk okumanın metni → daha iyi okuma, ya da null = işe yaramadı). */
    private val yenidenOkunanlar = object : LinkedHashMap<String, List<Text.Line>?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Text.Line>?>) = size > 200
    }

    /**
     * `isci` thread'i. Bir bloğu kenar payıyla kesip 2 kat büyütür, eğikse düzleştirir ve
     * yeniden okutur. Küçük ve eğik el yazısında okuma belirgin şekilde iyileşiyor.
     */
    private fun yenidenOku(bmp: Bitmap, alan: Rect, aci: Float): List<Text.Line>? {
        val pay = alan.height() / 4 + 8
        val k = Rect(alan.left - pay, alan.top - pay, alan.right + pay, alan.bottom + pay)
        if (!k.intersect(0, 0, bmp.width, bmp.height) || k.width() < 8 || k.height() < 8) return null
        // Zaten büyük yazıyı büyütme (yavaşlatır, faydası yok)
        val olcek = if (k.height() > 400) 1f else 2f
        val m = android.graphics.Matrix().apply {
            postScale(olcek, olcek)
            if (abs(aci) > 3f) postRotate(-aci)
        }
        return try {
            val parca = Bitmap.createBitmap(bmp, k.left, k.top, k.width(), k.height(), m, true)
            try {
                Tasks.await(tanimayici.process(InputImage.fromBitmap(parca, 0)), 3, TimeUnit.SECONDS)
                    .textBlocks.flatMap { it.lines }
                    .filter { it.text.isNotBlank() }
                    .sortedBy { it.boundingBox?.top ?: 0 }
            } finally {
                parca.recycle()
            }
        } catch (e: Exception) {
            null
        }
    }

    /** OCR bloğu (yakalama koordinatı) ve satırları; paragraf birleştirmede büyür. */
    private class Paragraf(
        var alan: Rect, val satirlar: MutableList<String>, val ham: MutableList<String> = ArrayList(),
    )

    /**
     * ML Kit bazen aynı paragrafı/cümleyi iki bloğa böler; yarım cümle yanlış çevrilir.
     * Alt alta, aynı hizada, aynı yazı boyutunda ve cümlesi bitmemiş blokları birleştirir.
     */
    private fun paragraflaraBirlestir(girdi: List<Paragraf>, gevsek: Boolean): List<Paragraf> {
        val sirali = ayniSatirdakileriBirlestir(girdi).sortedBy { it.alan.top }
        val sonuc = ArrayList<Paragraf>()
        for (b in sirali) {
            if (b.satirlar.isEmpty()) continue
            val bH = b.alan.height().toFloat() / b.satirlar.size
            val hedef = sonuc.lastOrNull { p ->
                val pH = p.alan.height().toFloat() / p.satirlar.size
                val ortusme = minOf(p.alan.right, b.alan.right) - maxOf(p.alan.left, b.alan.left)
                val darOlan = minOf(p.alan.width(), b.alan.width())
                val bosluk = b.alan.top - p.alan.bottom
                val son = p.satirlar.last().trimEnd()
                val ilk = b.satirlar.first().trimStart()
                val cumleBitmedi = son.isNotEmpty() && son.last() !in ".!?:;。！？…\"”»)"
                val kucukHarfle = ilk.firstOrNull()?.isLowerCase() == true
                ortusme > darOlan / 2 && bosluk >= -4 && bosluk <= maxOf(pH, bH) * 0.9f &&
                    bH / pH in 0.75f..1.33f && (cumleBitmedi || kucukHarfle || gevsek)
            }
            if (hedef != null) {
                hedef.alan.union(b.alan)
                hedef.satirlar += b.satirlar
                hedef.ham += b.ham
            } else {
                sonuc += Paragraf(Rect(b.alan), b.satirlar.toMutableList(), b.ham.toMutableList())
            }
        }
        return sonuc
    }

    /**
     * Yazı tipi/kalınlık değişen yerlerde (bir kelime kalın, link, farklı font) OCR aynı satırı
     * ayrı bloklara bölebiliyor; parçalar ayrı ayrı çevrilince anlamsızlaşıyor. Aynı satırda
     * yan yana duran tek satırlık blokları soldan sağa birleştir.
     */
    private fun ayniSatirdakileriBirlestir(bloklar: List<Paragraf>): List<Paragraf> {
        val sonuc = ArrayList<Paragraf>()
        for (b in bloklar.sortedBy { it.alan.left }) {
            val h = sonuc.firstOrNull { p ->
                if (p.satirlar.size != 1 || b.satirlar.size != 1) return@firstOrNull false
                val dikeyOrtusme = minOf(p.alan.bottom, b.alan.bottom) - maxOf(p.alan.top, b.alan.top)
                val enKisa = minOf(p.alan.height(), b.alan.height())
                val bosluk = b.alan.left - p.alan.right
                dikeyOrtusme > enKisa * 0.6f && bosluk >= -4 && bosluk <= maxOf(p.alan.height(), b.alan.height()) * 1.5f
            }
            if (h != null) {
                h.alan.union(b.alan)
                h.satirlar[0] = h.satirlar[0] + (if (satirAyirici.isEmpty()) "" else " ") + b.satirlar[0]
                if (h.ham.isNotEmpty() && b.ham.isNotEmpty()) h.ham[0] = h.ham[0] + " " + b.ham[0]
            } else sonuc += Paragraf(Rect(b.alan), b.satirlar.toMutableList(), b.ham.toMutableList())
        }
        return sonuc
    }

    /**
     * Kalın/süslü yazıda OCR'ın sık yaptığı hatalar: kelime içinde | yerine l, harflerin
     * arasına giren 0/1 gibi. Sadece harflerle çevrili olanları düzeltir, sayılara dokunmaz.
     */
    private fun duzelt(t: String): String {
        if (satirAyirici.isEmpty()) return t
        val sb = StringBuilder(t)
        for (i in 1 until sb.length - 1) {
            val o = sb[i - 1]; val c = sb[i]; val s = sb[i + 1]
            if (!o.isLetter() || !s.isLetter()) continue
            val kucuk = o.isLowerCase() && s.isLowerCase()
            when (c) {
                '|' -> sb[i] = 'l'
                '0' -> sb[i] = if (kucuk) 'o' else 'O'
                '1' -> if (kucuk) sb[i] = 'l'
                '5' -> if (kucuk) sb[i] = 's'
            }
        }
        // Kelime başındaki | çoğunlukla I'dır
        return sb.toString().replace(Regex("(?<![\\p{L}\\d])\\|(?=\\p{L})"), "I").replace(Regex("\\s{2,}"), " ")
    }

    /** Çevirmene gidecek hali: büyük harfler düzeltilmiş, deyimler açılmış. */
    private fun cevrilecek(metin: String): String {
        val c = cumleDuzeni(metin)
        return deyimler?.ac(c) ?: c
    }

    /** Parçalı çevirisi denenmiş metinler (her seferinde tekrar denenmesin). */
    private val parcaliDenendi = HashSet<String>()

    /**
     * Telefondaki çevirmen yarım kalmış/uzun cümlelerde bazen kelimeleri atlıyor
     * ("THEN HUMANS SLEW DRAGONS, USHERING IN THE" → "Sonra insanlar ejderhalar").
     * Çeviri orijinale göre çok kısaysa satırları ayrı ayrı çevirip birleştir; daha uzunsa onu kullan.
     * `isci` thread'i.
     */
    private fun eksikseParcalaCevir(metin: String, ceviri: String, satirlar: List<String>): String {
        if (satirlar.size < 2 || satirAyirici.isEmpty()) return ceviri
        // Sadece YARIM kalmış cümlelerde: tam cümlede çeviri kısa olabilir (Türkçe eklemeli bir dil,
        // "We've subdued the player who was on a rampage" → 5 kelime). Satır satır çevirmek
        // tam cümleyi bozuyordu ("Biz bastırdık oyuncu olan oyuncu bir öfke üzerinde").
        val son = metin.trimEnd().lastOrNull { !it.isWhitespace() && it != '"' && it != '”' && it != ')' }
        if (son == '.' || son == '!' || son == '?' || son == '…') return ceviri
        val kaynakK = metin.split(' ').count { k -> k.any { it.isLetter() } }
        val ceviriK = ceviri.split(' ').count { k -> k.any { it.isLetter() } }
        if (kaynakK < 5 || ceviriK * 100 >= kaynakK * 45) return ceviri
        synchronized(parcaliDenendi) { if (!parcaliDenendi.add(metin)) return ceviri }
        return try {
            val parcalar = satirlar.map { cevrilecek(it.trim()) }.filter { it.isNotEmpty() }
                .map { cevirmen.translate(it) }
                .map { Tasks.await(it, 4, TimeUnit.SECONDS).trim() }
            val birlesik = parcalar.joinToString(" ")
            val yeniK = birlesik.split(' ').count { k -> k.any { it.isLetter() } }
            if (yeniK > ceviriK) {
                onbellek.put(metin, birlesik); onbellekDegisti = true
                birlesik
            } else ceviri
        } catch (e: Exception) {
            ceviri
        }
    }

    /**
     * OCR satırını kelime kelime düzeltir. Okuma motorunun emin olmadığı kelimelerde daha
     * cesur düzeltme yapılır ("FCHTTNG" → "FIGHTING"), emin olduklarında sadece harf karışıklığı.
     */
    private fun yazimiDuzelt(satir: Text.Line): String {
        val d = duzeltici ?: return satir.text
        if (satir.elements.isEmpty()) return d.noktalama(d.duzelt(satir.text, satir.confidence < 0.9f))
        return d.noktalama(satir.elements.joinToString(" ") { e -> d.duzelt(e.text, e.confidence < 0.85f) })
    }

    /**
     * Düşük güvenli okumanın anlamlı olup olmadığını kabaca anlar (Latin alfabesi): kelimelerin
     * çoğu sadece harften oluşmalı ve sesli harf içermeli. "Tlie 1s wh@t" gibi çöpleri eler.
     */
    private fun kelimeyeBenziyor(metin: String): Boolean {
        if (satirAyirici.isEmpty()) return true   // Çince/Japonca: bu kontrol uygulanamaz
        val kelimeler = metin.split(Regex("\\s+"))
            .map { it.trim { c -> !c.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
        if (kelimeler.isEmpty()) return false
        val sesli = "aeiouyäöüıiéèêáàâóòôúùûíìîãõåæøAEIOUYÄÖÜIİÉÈÊÁÀÂÓÒÔÚÙÛÍÌÎÃÕÅÆØ"
        val iyi = kelimeler.count { k ->
            k.all { it.isLetter() || it == '\'' || it == '’' || it == '-' } &&
                (k.length <= 2 || k.any { it in sesli })
        }
        return iyi * 100 >= kelimeler.size * 75
    }

    /**
     * Tamamı BÜYÜK harfli metin (manga, başlık) çevirmeni şaşırtıyor: kelimeleri kısaltma ya da
     * özel isim sanıyor. Çeviriden önce normal cümle düzenine çevir ("IS THAT..." → "Is that...");
     * çeviri sonra [buyukKucukUyarla] ile tekrar büyük harfe çevrilir.
     */
    private fun cumleDuzeni(metin: String): String {
        val harfler = metin.filter { it.isLetter() }
        if (harfler.length < 4 || !buyukHarfli(harfler) || satirAyirici.isEmpty()) return metin
        val kucuk = metin.lowercase(kaynakDil)
        val sb = StringBuilder(kucuk.length)
        var cumleBasi = true
        for (c in kucuk) {
            if (cumleBasi && c.isLetter()) { sb.append(c.uppercase(kaynakDil)); cumleBasi = false; continue }
            sb.append(c)
            if (c == '.' || c == '!' || c == '?' || c == '…') cumleBasi = true
        }
        var sonuc = sb.toString()
        // İngilizcede tek başına "i" her zaman büyük
        if (kaynakDil.language == "en") sonuc = sonuc.replace(Regex("\\bi\\b"), "I")
        return sonuc
    }

    /** Altyazının hemen üstünde, en az ekranın yarısı genişliğinde, ortalanmış şerit. */
    private fun altyaziKutusu(alan: Rect, ekranG: Int): Bolge {
        val gen = maxOf(alan.width(), ekranG / 2).coerceAtMost(ekranG)
        val sol = (alan.centerX() - gen / 2).coerceIn(0, ekranG - gen)
        val yuk = (alan.height() * 1.1f).toInt().coerceAtLeast(12)
        val alt = alan.top - 3
        return Bolge(sol, (alt - yuk).coerceAtLeast(0), sol + gen, alt)
    }

    private var altyaziMetinleri: List<String> = emptyList()
    private var altyaziBos = 0

    /**
     * [y]'den [yon] yönünde (−1 yukarı, +1 aşağı) en fazla ~200 px giderek yazı içermeyen
     * (5 satır boyunca düz renk) ilk yeri bulur. Bulamazsa o kadar ileri gider.
     */
    private fun sakinSatir(bmp: Bitmap, y: Int, yon: Int): Int {
        val adimX = maxOf(1, bmp.width / 160)
        var art = 0
        var yy = y.coerceIn(0, bmp.height - 1)
        val son = (y + yon * 200).coerceIn(0, bmp.height - 1)
        while (yy != son) {
            var enAz = 255
            var enCok = 0
            var x = 0
            while (x < bmp.width) {
                val p = parlaklik(bmp.getPixel(x, yy))
                if (p < enAz) enAz = p
                if (p > enCok) enCok = p
                x += adimX
            }
            if (enCok - enAz < 28) { if (++art >= 5) return yy - yon * 2 } else art = 0
            yy += yon
        }
        return son
    }

    /** Altyazı modunda çevrilen alanın üst sınırı (ekranın alt %38'i). */
    private fun altyaziUst(h: Int) = h * 62 / 100

    /** `arka` thread'i. */
    private fun seritEkle(ust: Int, alt: Int) {
        val y = yakalamaY.takeIf { it > 0 } ?: Int.MAX_VALUE
        val a = ust.coerceAtLeast(0)
        val b = alt.coerceAtMost(y)
        if (b <= a) return
        kirliSeritler += intArrayOf(a, b)
        // Örtüşenleri birleştir ki liste büyümesin
        kirliSeritler.sortBy { it[0] }
        val birlesik = ArrayList<IntArray>()
        for (s in kirliSeritler) {
            val son = birlesik.lastOrNull()
            if (son != null && s[0] <= son[1]) son[1] = maxOf(son[1], s[1]) else birlesik += s.copyOf()
        }
        kirliSeritler.clear(); kirliSeritler += birlesik
        kirliSeritToplam = birlesik.sumOf { it[1] - it[0] }
    }

    /** `arka` thread'i. Sayfa dy kaydı: eski şeritler de kayar, kenardan yeni bir şerit girer. */
    private fun seritleriKaydir(dy: Int, h: Int) {
        val eski = kirliSeritler.map { intArrayOf(it[0] + dy, it[1] + dy) }
        kirliSeritler.clear()
        kirliSeritToplam = 0
        for (s in eski) seritEkle(s[0], s[1])
        // Sabit alt menü/üst başlık olabileceği için kenardan biraz daha geniş bir şerit
        val pay = h / 5 + 32
        if (dy < 0) seritEkle(h + dy - pay, h) else if (dy > 0) seritEkle(0, dy + pay)
    }

    /** `isci` thread'i. */
    private fun onbellegiYukle(dosya: java.io.File) {
        try {
            if (!dosya.exists()) return
            dosya.forEachLine(Charsets.UTF_8) { satir ->
                val i = satir.indexOf('\t')
                if (i > 0) onbellek.put(satir.substring(0, i), satir.substring(i + 1))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Önbellek okunamadı", e)
        }
    }

    /** `isci` thread'i. En eskiden en yeniye yazılır ki yüklerken sıra korunsun. */
    private fun onbellegiKaydet() {
        val dosya = onbellekDosyasi ?: return
        onbellekDegisti = false
        sonKayit = SystemClock.uptimeMillis()
        try {
            val gecici = java.io.File(dosya.path + ".tmp")
            gecici.bufferedWriter(Charsets.UTF_8).use { w ->
                for ((k, v) in onbellek.snapshot()) {
                    if (k.any { it == '\t' || it == '\n' } || v.any { it == '\t' || it == '\n' }) continue
                    w.write(k); w.write("\t"); w.write(v); w.write("\n")
                }
            }
            gecici.renameTo(dosya)
        } catch (e: Exception) {
            Log.w(TAG, "Önbellek kaydedilemedi", e)
        }
    }

    /**
     * `isci` thread'i çağırır, iş `arka` thread'inde yapılır. Taramanın ilk parçası (artımlı
     * değilse) eski kutuların yerini alır; sonraki parçalar mevcutlara eklenir.
     */
    private fun yayinla(
        y: Yayin, sayac: Int, artimli: Boolean,
        kutular: List<CeviriKatmani.Kutu>, alanlar: List<Bolge>, kaynaklar: List<String>, son: Boolean,
    ) {
        val degistir = !artimli && !y.ilkYapildi
        val sil = if (artimli && !y.ilkYapildi) y.celisen else null
        y.ilkYapildi = true
        arka.post {
            val gecersiz = sayac != hareketSayaci || (!degistir && y.beklenenNesil != nesil)
            if (y.iptal || gecersiz) {
                // Biz okurken ekran değişti: sonuçlar eski, ekran durunca yeniden tara
                if (!y.iptal) kirli = 2
                y.iptal = true
                if (son) ana.post { mesgul = false }
                return@post
            }
            if (altyaziModu && degistir) {
                // Aynı altyazı hâlâ ekrandaysa hiçbir şeye dokunma (yanıp sönme olmasın).
                // Altyazı kaybolduysa bir okuma daha bekle (OCR bir karede kaçırmış olabilir).
                val metinler = kutular.map { it.metin }
                val ayni = metinler == altyaziMetinleri
                val bekle = metinler.isEmpty() && altyaziBos++ < 1
                if (ayni || bekle) {
                    if (son) ana.post { mesgul = false }
                    return@post
                }
                altyaziBos = 0
                altyaziMetinleri = metinler
            }
            var eski = nesil
            if (!y.ilkUygulandi) {
                // Bu tarama ekranın güncel halini okudu: okunması gereken şerit kalmadı
                y.ilkUygulandi = true
                kirliSeritler.clear()
                kirliSeritToplam = 0
            }
            if (sil != null && sil.size == aktif.size && sil.any { it }) {
                for (i in aktif.indices) if (sil[i]) seritEkle(aktif[i].ust - 16, aktif[i].alt + 16)
                val kalan = aktif.indices.filter { !sil[it] }
                val kalanAlan = kalan.map { aktif[it] }
                val kalanRenk = kalan.map { aktifRenk[it] }
                val kalanMetin = kalan.map { aktifMetin.getOrElse(it) { "" } }
                aktif.clear(); aktif += kalanAlan
                aktifRenk.clear(); aktifRenk += kalanRenk
                aktifMetin.clear(); aktifMetin += kalanMetin
                val e = eski
                nesil++
                val ara = nesil
                ana.post { if (canli && calisiyor) katman.kutulariSil(e, ara, sil) }
                eski = ara
                kirli = 2   // kutunun altından çıkan yazı da çevrilsin
            }
            if (degistir) {
                val bitis = SystemClock.uptimeMillis() + 600
                for (k in aktif) eskiMaskeler += k.genislet(12) to bitis
                aktif.clear()
                aktifRenk.clear()
                aktifMetin.clear()
            }
            aktif += alanlar
            kutular.forEach { aktifRenk += it.arkaRenk }
            aktifMetin += kaynaklar
            nesil++
            val n = nesil
            y.beklenenNesil = n
            ana.post {
                if (canli && calisiyor) {
                    if (degistir) {
                        katman.kutulariAyarla(n, kutular)
                        if (kutularGorunur) kutuGosterimZamani = SystemClock.uptimeMillis()
                    } else {
                        katman.kutuEkle(eski, n, kutular)
                    }
                }
                if (son) mesgul = false
            }
            if (guvenliMod == null && kutular.isNotEmpty()) arka.postDelayed({ guvenlikKontrol(n, 0) }, 400)
        }
    }

    /**
     * `arka` thread'i. Kutular ekrandayken alınan karede kutuların içi tam siyah mı?
     * Evet ise bu telefonda güvenli pencere hilesi çalışıyor: kutular kayarken görünür kalabilir.
     */
    private fun guvenlikKontrol(n: Int, deneme: Int) {
        if (guvenliMod != null || n != nesil || aktif.isEmpty()) return
        val kare = sonKare
        // Kutular ekrana geldikten SONRA alınmış bir kare lazım (kutuların eklenmesi zaten yeni kare üretir)
        if (kare == null || !kutularGorunur || kutuGosterimZamani == 0L || sonKareZamani <= kutuGosterimZamani) {
            if (deneme < 10) arka.postDelayed({ guvenlikKontrol(n, deneme + 1) }, 250)
            return
        }
        val d = kare.planes[0]
        val tampon = d.buffer
        var siyah = 0
        var toplam = 0
        for (i in aktif.indices) {
            if (toplam >= 54) break
            if (parlaklik(aktifRenk[i]) < 40) continue // kutu zaten koyu renkse karar verdirmez
            val k = aktif[i]
            for (fx in 1..3) for (fy in 1..3) {
                val x = k.sol + (k.sag - k.sol) * fx / 4
                val y = k.ust + (k.alt - k.ust) * fy / 4
                if (x !in 0 until kare.width || y !in 0 until kare.height) continue
                val j = y * d.rowStride + x * d.pixelStride
                val r = tampon.get(j).toInt() and 0xFF
                val g = tampon.get(j + 1).toInt() and 0xFF
                val b = tampon.get(j + 2).toInt() and 0xFF
                toplam++
                if ((r or g or b) == 0) siyah++
            }
        }
        if (toplam < 9) return // sonraki çeviride tekrar dene
        val oran = siyah.toDouble() / toplam
        guvenliMod = when {
            oran >= 0.7 -> true
            oran <= 0.2 -> false
            else -> null
        }
        Log.i(TAG, "Güvenli mod: $guvenliMod (siyah oranı $oran)")
    }

    /** Ana thread. */
    private fun kutulariGoster(g: Boolean) {
        val onceki = kutularGorunur
        kutularGorunur = g
        katman.gorunurYap(g)
        if (g && !onceki) kutuGosterimZamani = SystemClock.uptimeMillis()
    }

    /** Yazı bloğunun hemen çevresinden örnek alıp baskın arka plan rengini bulur. */
    private fun arkaPlanRengi(bmp: Bitmap, r: Rect): Int =
        arkaPlanRengi(bmp, r, null) ?: Color.rgb(30, 30, 46)

    /**
     * Kutunun hemen çevresinden ortanca renk. Tam siyah pikseller (güvenli moddaki kutularımız)
     * ve [haric] alanlarının içi sayılmaz. Yeterli örnek yoksa null.
     */
    private fun arkaPlanRengi(bmp: Bitmap, r: Rect, haric: List<Rect>?): Int? {
        val ham = ArrayList<Int>()
        val ornekler = ArrayList<Int>()
        val x0 = (r.left - 4).coerceIn(0, bmp.width - 1)
        val x1 = (r.right + 3).coerceIn(0, bmp.width - 1)
        val y0 = (r.top - 4).coerceIn(0, bmp.height - 1)
        val y1 = (r.bottom + 3).coerceIn(0, bmp.height - 1)
        var x = x0
        fun al(px: Int, py: Int) {
            if (haric != null && haric.any { it.contains(px, py) }) return
            ham += bmp.getPixel(px, py)
        }
        while (x <= x1) { al(x, y0); al(x, y1); x += 6 }
        var y = y0
        while (y <= y1) { al(x0, y); al(x1, y); y += 6 }
        for (c in ham) if ((c and 0xFFFFFF) != 0) ornekler += c
        // Gerçekten siyah zeminse siyah dön; çoğu siyahsa (kutularımız) güvenilmez
        if (ornekler.size * 2 < ham.size) {
            return if (haric == null && ham.isNotEmpty()) Color.BLACK else null
        }
        if (ornekler.size < 8) return if (haric == null && ornekler.isNotEmpty()) ornekler[ornekler.size / 2] or 0xFF000000.toInt() else null
        ornekler.sortBy { parlaklik(it) }
        return ornekler[ornekler.size / 2] or 0xFF000000.toInt() // ortanca renk, tam opak
    }

    /**
     * Orijinal yazının rengini bulur: kutunun içinde arka plandan en çok ayrışan pikseller.
     * Yeterince okunaklı değilse siyah/beyaz.
     */
    private fun yaziRengi(bmp: Bitmap, r: Rect, arka: Int): Int {
        val yedek = if (parlaklik(arka) > 150) Color.rgb(20, 20, 20) else Color.WHITE
        val x0 = r.left.coerceIn(0, bmp.width - 1)
        val x1 = r.right.coerceIn(0, bmp.width - 1)
        val y0 = r.top.coerceIn(0, bmp.height - 1)
        val y1 = r.bottom.coerceIn(0, bmp.height - 1)
        if (x1 <= x0 || y1 <= y0) return yedek
        val adimX = ((x1 - x0) / 40).coerceAtLeast(1)
        val adimY = ((y1 - y0) / 12).coerceAtLeast(1)
        val ar = Color.red(arka); val ag = Color.green(arka); val ab = Color.blue(arka)
        val adaylar = ArrayList<Pair<Int, Int>>()   // (uzaklık, renk)
        var y = y0
        while (y <= y1) {
            var x = x0
            while (x <= x1) {
                val c = bmp.getPixel(x, y)
                val u = abs(Color.red(c) - ar) + abs(Color.green(c) - ag) + abs(Color.blue(c) - ab)
                if (u > 90) adaylar += u to c
                x += adimX
            }
            y += adimY
        }
        if (adaylar.size < 6) return yedek
        // Kenar yumuşatma piksellerini at: en uzak %30'un ortalaması
        adaylar.sortByDescending { it.first }
        val ust = adaylar.subList(0, (adaylar.size * 3 / 10).coerceAtLeast(3))
        var rr = 0; var gg = 0; var bb = 0
        for ((_, c) in ust) { rr += Color.red(c); gg += Color.green(c); bb += Color.blue(c) }
        val renk = Color.rgb(rr / ust.size, gg / ust.size, bb / ust.size)
        return if (abs(parlaklik(renk) - parlaklik(arka)) < 90) yedek else renk
    }

    /** OCR satırlarını birleştirir; satır sonunda bölünmüş kelimeleri ("çevi-\nri") tekrar birleştirir. */
    private fun satirlariBirlestir(satirlar: List<String>): String {
        if (satirAyirici.isEmpty()) return satirlar.joinToString("")
        val sb = StringBuilder()
        for (s in satirlar) {
            val t = s.trim()
            if (t.isEmpty()) continue
            if (sb.length >= 2 && sb.last() == '-' && sb[sb.length - 2].isLetter() && t.first().isLowerCase()) {
                sb.setLength(sb.length - 1)
            } else if (sb.isNotEmpty()) sb.append(satirAyirici)
            sb.append(t)
        }
        return sb.toString()
    }

    /** Orijinal tamamen BÜYÜK harfse çeviri de öyle; büyük harfle başlıyorsa çeviri de. */
    /**
     * Harflerin (neredeyse) hepsi büyük mü? Okuma motoru büyük harfli yazıda bazen tek bir harfi
     * küçük okuyor ("wE'VE SUBDUED..."): yine de büyük harfli metin say.
     */
    private fun buyukHarfli(harfler: String): Boolean {
        val buyuk = harfler.count { it.isUpperCase() }
        val kucuk = harfler.count { it.isLowerCase() }
        return buyuk >= 3 && (kucuk == 0 || (kucuk <= 2 && buyuk * 100 >= (buyuk + kucuk) * 88))
    }

    private fun buyukKucukUyarla(orijinal: String, ceviri: String): String {
        val harfler = orijinal.filter { it.isLetter() }
        if (harfler.length >= 3 && buyukHarfli(harfler)) return ceviri.uppercase(hedefDil)
        val ilk = orijinal.firstOrNull { it.isLetter() }
        val i = ceviri.indexOfFirst { it.isLetter() }
        if (ilk != null && ilk.isUpperCase() && i >= 0 && ceviri[i].isLowerCase()) {
            return ceviri.substring(0, i) + ceviri.substring(i, i + 1).uppercase(hedefDil) + ceviri.substring(i + 1)
        }
        return ceviri
    }

    private fun genis(r: Rect) = Rect(r.left - 6, r.top - 6, r.right + 6, r.bottom + 6)

    private fun parlaklik(c: Int) = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000

    /** Bir kutuya dokunuldu: 3 sn çevirileri gizle ki alttaki butona basılabilsin. */
    private fun orijinaliGoster() {
        if (!ipucuGosterildi) {
            ipucuGosterildi = true
            Toast.makeText(this, "Orijinal yazı 3 saniye gösteriliyor", Toast.LENGTH_SHORT).show()
        }
        duraklatildi = true
        kutulariGoster(false)
        ana.removeCallbacks(devamEt)
        ana.postDelayed(devamEt, 3000)
    }

    private var bilgiPenceresi: TextView? = null
    private val bilgiyiKapat = Runnable {
        bilgiPenceresi?.let { runCatching { wm.removeView(it) } }
        bilgiPenceresi = null
    }

    /** Uzun basılan kutunun orijinal metnini ekranın üstünde gösterir (dokununca kapanır). */
    private fun bilgiGoster(k: CeviriKatmani.Kutu) {
        // Uzun basmadan önceki kısa dokunma gizlemesi olduysa geri al
        ana.removeCallbacks(devamEt)
        if (duraklatildi) devamEt.run()
        bilgiyiKapat.run()
        val d = resources.displayMetrics.density
        val metin = buildString {
            append("Orijinal: ").append(k.kaynak.ifEmpty { "?" })
            if (k.ham.isNotEmpty() && k.ham.replace(" / ", " ") != k.kaynak) append("\n\nOkunan (ham): ").append(k.ham)
            if (k.cevrilen.isNotEmpty() && k.cevrilen != k.kaynak) append("\n\nÇevirmene giden: ").append(k.cevrilen)
            append("\n\nÇeviri: ").append(k.metin)
        }
        val tv = TextView(this).apply {
            text = metin
            textSize = 15f
            setTextColor(Color.WHITE)
            setTextIsSelectable(false)
            val pd = (14 * d).toInt()
            setPadding(pd, pd, pd, pd)
            background = GradientDrawable().apply {
                setColor(Color.argb(240, 25, 25, 32)); cornerRadius = 12 * d
            }
            setOnClickListener { bilgiyiKapat.run() }
        }
        val pr = WindowManager.LayoutParams(
            (genislik * 0.92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                // Kendi ekran okumamızda görünmesin (yoksa bu yazılar da çevriliyordu)
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (60 * d).toInt()
        }
        try {
            wm.addView(tv, pr)
            bilgiPenceresi = tv
            ana.removeCallbacks(bilgiyiKapat)
            ana.postDelayed(bilgiyiKapat, 10_000)
        } catch (e: Exception) {
            Log.w(TAG, "Bilgi gösterilemedi", e)
        }
    }

    private val devamEt = Runnable {
        duraklatildi = false
        if (!mesgul && !gizliKaydirma) kutulariGoster(true)
        kirli = 2 // bu arada ekran değişmiş olabilir
    }

    // ================================================================== Döndürme

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!calisiyor) return
        val eskiG = genislik; val eskiY = yukseklik
        ekranOlculeriniAl()
        if (eskiG != genislik || eskiY != yukseklik) {
            katman.kalibrasyonuSifirla()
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
        bilgiyiKapat.run()
        if (::katman.isInitialized) katman.kaldir()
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
            if (onbellekDegisti) onbellegiKaydet()
            if (::tanimayici.isInitialized) tanimayici.close()
            if (::cevirmen.isInitialized) cevirmen.close()
        }
        isci.shutdown()
        super.onDestroy()
    }
}
