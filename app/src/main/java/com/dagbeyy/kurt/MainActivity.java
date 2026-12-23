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
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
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

        Switch sesli = new Switch(this);
        sesli.setText("Cevapları sesli okusun");
        sesli.setTextColor(YAZI);
        sesli.setTextSize(16);
        sesli.setMinHeight(dp(48));
        sesli.setChecked(kayit.getBoolean("sesli", true));
        sesli.setOnCheckedChangeListener((d, acik) -> kayit.edit().putBoolean("sesli", acik).apply());
        sutun.addView(sesli, genis(4));

        sutun.addView(yazi("Dokun: sev, acıktıysa besle\nÇift dokun: sesle sor\nBasılı tut: Claude'u aç\nSürükle: yerini değiştir", 16), genis(20));
        sutun.addView(yazi("Şunları kendi yapar: \"saat kaç\", \"10 dakika sayaç kur\", \"7 buçuğa alarm kur\", \"feneri aç\", "
                + "\"YouTube'u aç\", \"pil kaç\", \"not al süt alınacak\", \"notlarımı oku\", \"Ankara'da hava nasıl\", \"12 çarpı 8 kaç\", \"Atatürk kimdir\", \"sesi kıs\", \"müziği durdur\". Gerisini Claude'a götürür.", 16), genis(16));
        anahtarAlani(sutun);
        sutun.addView(yazi("Kurt ekranını okuyamaz. Mikrofonu yalnızca çift dokununca, telefonun kendi ses tanıma penceresi açar. Hava için Open-Meteo'ya, bilgi için Vikipedi'ye bağlanır.", 14), genis(16));

        ScrollView kaydir = new ScrollView(this);
        kaydir.setFillViewport(true);
        kaydir.setBackgroundColor(ZEMIN);
        kaydir.setFitsSystemWindows(true);
        kaydir.addView(sutun);
        setContentView(kaydir);
    }

    /** İsteğe bağlı: anahtar varsa cevap kurdun balonunda çıkar. Yalnızca bu telefonda durur. */
    private void anahtarAlani(LinearLayout sutun) {
        SharedPreferences gizli = getSharedPreferences("gizli", MODE_PRIVATE);
        TextView bilgi = yazi("", 14);
        EditText alan = new EditText(this);
        alan.setHint("API anahtarı (isteğe bağlı)");
        alan.setTextColor(YAZI);
        alan.setSingleLine(true);
        alan.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        alan.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        Button kaydet = new Button(this);
        kaydet.setAllCaps(false);
        Runnable goster = () -> {
            boolean var = !gizli.getString("anahtar", "").isEmpty();
            bilgi.setText(var ? "Anahtar kayıtlı: sorular Anthropic'e gider, cevap balonda çıkar. Kullanım API bakiyenden düşer."
                    : "Anahtar yoksa sorun Claude uygulamasına taşınır ve planınla çalışır. Kendi Claude API anahtarını girersen cevap balonda çıkar; bu ayrıca ücretlidir.");
            kaydet.setText(var ? "Anahtarı sil" : "Anahtarı kaydet");
            alan.setVisibility(var ? View.GONE : View.VISIBLE);
        };
        kaydet.setOnClickListener(v -> {
            boolean var = !gizli.getString("anahtar", "").isEmpty();
            String yeni = alan.getText().toString().replaceAll("\\s", "");
            if (!var && !yeni.matches("[\\x21-\\x7E]{20,300}")) {
                alan.setError("Bu bir API anahtarına benzemiyor");
                return;
            }
            gizli.edit().putString("anahtar", var ? "" : yeni).apply();
            alan.setText("");
            goster.run();
        });
        goster.run();
        sutun.addView(bilgi, genis(20));
        sutun.addView(alan, genis(4));
        sutun.addView(kaydet, genis(4));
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
