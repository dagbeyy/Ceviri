package com.ekrancevirmen

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub'daki son sürümü kontrol eder, APK'yı uygulama içinde indirir ve kurucuyu açar.
 * (Android, dışarıdan kurulan uygulamalarda son "Güncelle" onayını her zaman kullanıcıya sorar.)
 */
class Guncelleme(private val etkinlik: Activity) {

    companion object {
        private const val ADRES = "https://github.com/dagbeyy/Ceviri/releases/latest/download/"
    }

    private val ana = Handler(Looper.getMainLooper())

    fun mevcutSurum(): Long {
        val p = etkinlik.packageManager.getPackageInfo(etkinlik.packageName, 0)
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
    }

    /** Arka planda yeni sürüm numarasını sorar; varsa [sonuc] ana thread'de çağrılır. */
    fun kontrolEt(sonuc: (Long?) -> Unit) {
        Thread {
            val yeni = try {
                baglan(ADRES + "surum.txt").inputStream.bufferedReader().use { it.readText().trim().toLong() }
            } catch (e: Exception) { null }
            ana.post { sonuc(yeni?.takeIf { it > mevcutSurum() }) }
        }.start()
    }

    /** İndirir ([ilerleme] 0-100), bitince kurucuyu açar. Hata olursa [hata]. */
    fun indirVeKur(ilerleme: (Int) -> Unit, hata: (String) -> Unit) {
        if (Build.VERSION.SDK_INT >= 26 && !etkinlik.packageManager.canRequestPackageInstalls()) {
            hata("Önce \"Bu kaynaktan yüklemeye izin ver\"i aç, sonra geri gelip tekrar Güncelle'ye bas.")
            etkinlik.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${etkinlik.packageName}"))
            )
            return
        }
        Thread {
            try {
                val klasor = File(etkinlik.cacheDir, "guncelleme").apply { mkdirs() }
                val dosya = File(klasor, "EkranCevirmen.apk")
                val b = baglan(ADRES + "EkranCevirmen.apk")
                val toplam = b.contentLengthLong
                var inen = 0L
                var sonYuzde = -1
                b.inputStream.use { girdi ->
                    dosya.outputStream().use { cikti ->
                        val tampon = ByteArray(64 * 1024)
                        while (true) {
                            val n = girdi.read(tampon)
                            if (n < 0) break
                            cikti.write(tampon, 0, n)
                            inen += n
                            if (toplam > 0) {
                                val y = (inen * 100 / toplam).toInt()
                                if (y != sonYuzde) { sonYuzde = y; ana.post { ilerleme(y) } }
                            }
                        }
                    }
                }
                ana.post { kur(dosya) }
            } catch (e: Exception) {
                ana.post { hata("İndirilemedi: ${e.message}") }
            }
        }.start()
    }

    private fun kur(dosya: File) {
        val uri = FileProvider.getUriForFile(etkinlik, etkinlik.packageName + ".dosyalar", dosya)
        etkinlik.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun baglan(adres: String): HttpURLConnection {
        var url = URL(adres)
        // GitHub başka bir alan adına yönlendirir; elle takip et
        repeat(5) {
            val b = url.openConnection() as HttpURLConnection
            b.instanceFollowRedirects = false
            b.connectTimeout = 15_000
            b.readTimeout = 30_000
            b.setRequestProperty("Cache-Control", "no-cache")
            val kod = b.responseCode
            if (kod in 300..399) {
                val yer = b.getHeaderField("Location") ?: throw IllegalStateException("Yönlendirme yok")
                b.disconnect()
                url = URL(url, yer)
            } else if (kod == 200) {
                return b
            } else {
                b.disconnect()
                throw IllegalStateException("Sunucu hatası $kod")
            }
        }
        throw IllegalStateException("Çok fazla yönlendirme")
    }
}
