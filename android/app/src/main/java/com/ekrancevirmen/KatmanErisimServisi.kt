package com.ekrancevirmen

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Sadece tam opak çeviri katmanı açabilmek için var.
 *
 * Android 12+ normal "diğer uygulamaların üstünde" pencereleri en fazla %80 opak
 * yapmaya izin veriyor (yoksa alttaki uygulamaya dokunulamıyor). Erişilebilirlik
 * katmanı ise güvenilir sayılıyor: tam opak olabiliyor ve dokunmaları yine geçiriyor.
 *
 * Bu servis ekrandaki içeriği OKUMAZ, hiçbir olayı işlemez.
 */
class KatmanErisimServisi : AccessibilityService() {

    companion object {
        @Volatile var ornek: KatmanErisimServisi? = null
            private set
    }

    override fun onServiceConnected() {
        ornek = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        ornek = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        ornek = null
        super.onDestroy()
    }
}
