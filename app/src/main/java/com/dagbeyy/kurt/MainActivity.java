package com.dagbeyy.kurt;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Tek ekran: izni ver, kurdu çağır, boyunu ayarla. */
public final class MainActivity extends Activity {
    private static final int ZEMIN = 0xFFFFC94D, YAZI = 0xFF1B2433;

    private SharedPreferences kayit;
    private Button dugme;
    private TextView durum;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        kayit = getSharedPreferences("kurt", MODE_PRIVATE);

        LinearLayout sutun = new LinearLayout(this);
        sutun.setOrientation(LinearLayout.VERTICAL);
        sutun.setGravity(Gravity.CENTER_HORIZONTAL);
        sutun.setPadding(dp(24), dp(24), dp(24), dp(32));

        View resim = new View(this) {
            private final KurtCizer cizer = new KurtCizer();
            @Override protected void onDraw(Canvas c) { cizer.ciz(c, getWidth()); }
        };
        sutun.addView(resim, new LinearLayout.LayoutParams(dp(180), dp(180)));

        TextView baslik = yazi("Kurt", 34);
        baslik.setTypeface(Typeface.DEFAULT_BOLD);
        baslik.setGravity(Gravity.CENTER);
        sutun.addView(baslik, genis(4));
        durum = yazi("", 16);
        durum.setGravity(Gravity.CENTER);
        sutun.addView(durum, genis(4));

        dugme = new Button(this);
        dugme.setAllCaps(false);
        dugme.setTextSize(18);
        dugme.setTextColor(0xFFFFFFFF);
        dugme.setMinHeight(dp(56));
        dugme.setStateListAnimator(null);
        GradientDrawable z = new GradientDrawable();
        z.setColor(YAZI);
        z.setCornerRadius(dp(28));
        dugme.setBackground(z);
        dugme.setOnClickListener(v -> bas());
        sutun.addView(dugme, genis(16));

        sutun.addView(yazi("Boyu", 16), genis(28));
        SeekBar cubuk = new SeekBar(this);
        cubuk.setContentDescription("Kurdun boyu");
        cubuk.setMax(KurtServisi.EN_BUYUK - KurtServisi.EN_KUCUK);
        cubuk.setProgress(kayit.getInt("boy", KurtServisi.NORMAL_BOY) - KurtServisi.EN_KUCUK);
        cubuk.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int deger, boolean kullanici) {
                if (!kullanici) return;
                kayit.edit().putInt("boy", KurtServisi.EN_KUCUK + deger).apply();
                if (KurtServisi.calisiyor) startService(istek(KurtServisi.AYAR));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        sutun.addView(cubuk, genis(8));

        Switch konus = new Switch(this);
        konus.setText("Arada kendi kendine konuşsun");
        konus.setTextColor(YAZI);
        konus.setTextSize(16);
        konus.setMinHeight(dp(48));
        konus.setChecked(kayit.getBoolean("konus", true));
        konus.setOnCheckedChangeListener((d, acik) -> kayit.edit().putBoolean("konus", acik).apply());
        sutun.addView(konus, genis(12));

        sutun.addView(yazi("Dokun: sev\nÇift dokun: kemik ver\nBasılı tut: Claude'u aç\nSürükle: yerini değiştir", 16), genis(20));
        sutun.addView(yazi("Kurt internete bağlanmaz ve ekranını okuyamaz.", 14), genis(16));

        ScrollView kaydir = new ScrollView(this);
        kaydir.setFillViewport(true);
        kaydir.setBackgroundColor(ZEMIN);
        kaydir.setFitsSystemWindows(true);
        kaydir.addView(sutun);
        setContentView(kaydir);
    }

    @Override protected void onResume() {
        super.onResume();
        if (kayit.getBoolean("bekliyor", false)) {   // izin ekranından dönüldü
            kayit.edit().putBoolean("bekliyor", false).apply();
            if (Settings.canDrawOverlays(this)) cagir();
        }
        yenile(KurtServisi.calisiyor);
    }

    private void yenile(boolean calisiyor) {
        boolean izin = Settings.canDrawOverlays(this);
        durum.setText(!izin ? "Önce ekran üstünde durma izni ver" : calisiyor ? "Kurt şu an ekranda" : "Kurt gelmeye hazır");
        dugme.setText(!izin ? "İzin ver" : calisiyor ? "Kurdu gönder" : "Kurdu çağır");
    }

    private void bas() {
        if (!Settings.canDrawOverlays(this)) {
            kayit.edit().putBoolean("bekliyor", true).apply();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else if (KurtServisi.calisiyor) {
            stopService(istek(null));
            kayit.edit().putBoolean("acik", false).apply();
            yenile(false);
        } else {
            cagir();
            yenile(true);
        }
    }

    private void cagir() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        startForegroundService(istek(null));
        dugme.postDelayed(() -> yenile(KurtServisi.calisiyor), 600);
    }

    private Intent istek(String is) {
        return new Intent(this, KurtServisi.class).setAction(is);
    }

    private TextView yazi(String metin, int boy) {
        TextView t = new TextView(this);
        t.setText(metin);
        t.setTextSize(boy);
        t.setTextColor(YAZI);
        t.setLineSpacing(0, 1.25f);
        return t;
    }

    private LinearLayout.LayoutParams genis(int ust) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(ust);
        return p;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
