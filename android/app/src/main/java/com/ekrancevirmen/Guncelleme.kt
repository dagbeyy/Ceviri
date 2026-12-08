package com.ekrancevirmen

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub'daki son sürümü kontrol eder. Güncellemeyi tarayıcı indirip kurar: uygulamanın
 * kendisinin "başka uygulama kurma" izni istemesi, telefonun güvenlik taramasında uygulamayı
 * "riskli" gösteriyordu.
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

    /** APK linkini tarayıcıda açar; tarayıcı indirir, bitince dokunup kurarsın. */
    fun indir() {
        etkinlik.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ADRES + "EkranCevirmen.apk")))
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
