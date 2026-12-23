package com.dagbeyy.kurt;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Bildirim panelindeki düğme: dokununca kurt gelir, tekrar dokununca gider. */
public final class KurtKaresi extends TileService {
    @Override public void onStartListening() {
        goster(KurtServisi.calisiyor);
    }

    @Override public void onClick() {
        if (KurtServisi.calisiyor) {
            stopService(new Intent(this, KurtServisi.class));
            getSharedPreferences("kurt", MODE_PRIVATE).edit().putBoolean("acik", false).apply();
            goster(false);
        } else if (Settings.canDrawOverlays(this)) {
            try {
                startForegroundService(new Intent(this, KurtServisi.class));
                goster(true);
            } catch (IllegalStateException arkaplanda) {   // Android izin vermediyse uygulama üzerinden çağır
                uygulamayiAc();
            }
        } else {
            uygulamayiAc();
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private void uygulamayiAc() {
        Intent i = new Intent(this, MainActivity.class).putExtra("cagir", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34)
            startActivityAndCollapse(PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        else startActivityAndCollapse(i);
    }

    private void goster(boolean acik) {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(acik ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Kurt");
        if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(acik ? "Ekranda" : "Çağır");
        t.updateTile();
    }
}
