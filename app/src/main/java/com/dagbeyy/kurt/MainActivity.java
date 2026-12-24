package com.dagbeyy.kurt;

import android.Manifest;
import android.app.Activity;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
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
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.List;

/** Tek ekran: izni ver, kurdu çağır, boyunu ayarla. */
public final class MainActivity extends Activity {
    private static final int ZEMIN = 0xFFFFC94D, YAZI = 0xFF1B2433;

    private SharedPreferences kayit;
    private Button dugme;
    private TextView durum;
    private Button izinDugmesi;
    private Switch seslen;
    private View resim;
    private LinearLayout dolap;
    private LinearLayout hatirlatmalar;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        kayit = getSharedPreferences("kurt", MODE_PRIVATE);

        LinearLayout sutun = new LinearLayout(this);
        sutun.setOrientation(LinearLayout.VERTICAL);
        sutun.setGravity(Gravity.CENTER_HORIZONTAL);
        sutun.setPadding(dp(24), dp(24), dp(24), dp(32));

        View resim = new View(this) {
            private final KurtCizer cizer = new KurtCizer();
            @Override protected void onDraw(Canvas c) {
                Seviye.giydir(getContext(), cizer);
                cizer.ciz(c, getWidth());
            }
        };
        resim.setContentDescription("Kurdun şu anki hali");
        this.resim = resim;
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

        dolap = new LinearLayout(this);
        dolap.setOrientation(LinearLayout.VERTICAL);
        sutun.addView(dolap, genis(24));

        if (Build.VERSION.SDK_INT >= 33) {
            Button panel = new Button(this);
            panel.setAllCaps(false);
            panel.setText("Bildirim paneline düğme ekle");
            panel.setOnClickListener(v -> getSystemService(StatusBarManager.class).requestAddTileService(
                    new ComponentName(this, KurtKaresi.class), "Kurt", Icon.createWithResource(this, R.drawable.ic_bildirim), getMainExecutor(), sonuc -> {
                        if (sonuc == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) panel.setText("Düğme panelde zaten var");
                        else if (sonuc == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) panel.setText("Düğme eklendi");
                    }));
            sutun.addView(panel, genis(20));
        } else {
            sutun.addView(yazi("Bildirim panelini düzenleyip \"Kurt\" düğmesini eklersen kurdu oradan çağırabilirsin.", 14), genis(20));
        }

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

        seslen = new Switch(this);
        seslen.setText("\"Hey Barkan\" deyince gelsin");
        seslen.setTextColor(YAZI);
        seslen.setTextSize(16);
        seslen.setMinHeight(dp(48));
        seslen.setOnClickListener(v -> dinlemeyiSec(seslen.isChecked()));
        sutun.addView(seslen, genis(20));
        sutun.addView(yazi("Yalnızca ekran açıkken dinler, sesin telefondan çıkmaz. Yeşil mikrofon işareti görünür, pil biraz daha çok gider. "
                + "Kurt ekrandaysa aynı söz komut penceresini açar. Telefonu yeniden başlatınca uygulamayı bir kez aç.", 14), genis(2));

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
                + "\"yarın 9'da faturayı hatırlat\", \"hatırlatmalarım\", \"annemi ara\", \"internette kurt resmi ara\", \"YouTube'u aç\", \"pil kaç\", \"not al süt alınacak\", \"notlarımı oku\", \"Ankara'da hava nasıl\", \"12 çarpı 8 kaç\", \"Atatürk kimdir\", \"sesi kıs\", \"müziği durdur\". Gerisini Claude'a götürür.", 16), genis(16));
        izinDugmesi = new Button(this);
        izinDugmesi.setAllCaps(false);
        izinDugmesi.setText("Rehberden arama izni ver");
        izinDugmesi.setOnClickListener(v -> aramaIzni());
        sutun.addView(izinDugmesi, genis(12));
        hatirlatmalar = new LinearLayout(this);
        hatirlatmalar.setOrientation(LinearLayout.VERTICAL);
        sutun.addView(hatirlatmalar, genis(20));
        anahtarAlani(sutun);
        sutun.addView(yazi("Kurt ekranını okuyamaz. Komutları telefonun kendi ses tanıma penceresi yazıya çevirir. Hava için Open-Meteo'ya, bilgi için Vikipedi'ye bağlanır. Rehberin, notların ve hatırlatmaların telefondan çıkmaz.", 14), genis(16));

        ScrollView kaydir = new ScrollView(this);
        kaydir.setFillViewport(true);
        kaydir.setBackgroundColor(ZEMIN);
        kaydir.setFitsSystemWindows(true);
        kaydir.addView(sutun);
        setContentView(kaydir);
        if (b == null && getIntent().getBooleanExtra("izin", false)) aramaIzni();
        if (b == null) paneldenCagir(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (i.getBooleanExtra("izin", false)) aramaIzni();
        paneldenCagir(i);
    }

    private void paneldenCagir(Intent i) {
        if (i.getBooleanExtra("cagir", false) && Settings.canDrawOverlays(this) && !KurtServisi.calisiyor) cagir();
    }

    private void dolabiYaz() {
        int[] s = Seviye.durum(this);
        dolap.removeAllViews();
        TextView b = yazi("Seviye " + s[0] + "  (" + s[1] + "/" + s[2] + " deneyim)", 18);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        dolap.addView(b);
        ProgressBar cubuk = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        cubuk.setMax(s[2]);
        cubuk.setProgress(s[1]);
        dolap.addView(cubuk, genis(4));
        dolap.addView(yazi("Besle +10, hatırlatmada Yaptım'a bas +15, sesli komut +2, sev +1", 14), genis(4));
        LinearLayout satir = null;
        for (int i = 0; i < Seviye.ESYALAR.length; i++) {
            Seviye.Esya e = Seviye.ESYALAR[i];
            if (i % 2 == 0) {
                satir = new LinearLayout(this);
                dolap.addView(satir, genis(4));
            }
            boolean acik = s[0] >= e.seviye, takili = acik && Seviye.giyili(this, e.yer) == e.no;
            Button d = new Button(this);
            d.setAllCaps(false);
            d.setText(e.ad + "\n" + (takili ? "Takılı" : acik ? "Tak" : "Seviye " + e.seviye + " gerekli"));
            d.setEnabled(acik);
            d.setOnClickListener(v -> {
                Seviye.degistir(this, e);
                resim.invalidate();
                dolabiYaz();
                if (KurtServisi.calisiyor) startService(istek(KurtServisi.AYAR));
            });
            satir.addView(d, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }
    }

    private boolean izinli(String izin) {
        return checkSelfPermission(izin) == PackageManager.PERMISSION_GRANTED;
    }

    private void dinlemeyiSec(boolean acik) {
        if (acik && !Settings.canDrawOverlays(this)) {
            seslen.setChecked(false);
            bas();   // önce ekran üstü izni
            return;
        }
        if (acik && !izinli(Manifest.permission.RECORD_AUDIO)) {
            seslen.setChecked(false);
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 3);
            return;
        }
        kayit.edit().putBoolean("dinle", acik).apply();
        seslen.setChecked(acik);
        if (acik || KurtServisi.ayakta) KurtServisi.iste(this, istek(KurtServisi.DINLE));
    }

    private void aramaIzni() {
        requestPermissions(new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE}, 2);
    }

    @Override public void onRequestPermissionsResult(int istek, String[] izinler, int[] sonuc) {
        super.onRequestPermissionsResult(istek, izinler, sonuc);
        if (istek == 3 && sonuc.length > 0) {
            if (izinli(Manifest.permission.RECORD_AUDIO)) dinlemeyiSec(true);
            else if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
        // İki kez reddedildiyse Android artık sormaz: ayar sayfasını aç.
        if (istek == 2 && sonuc.length > 0 && !izinli(Manifest.permission.READ_CONTACTS)
                && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) && kayit.getBoolean("sorduk", false))
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        if (istek == 2 && sonuc.length > 0) kayit.edit().putBoolean("sorduk", true).apply();
        listele();
    }

    private void listele() {
        dolabiYaz();
        resim.invalidate();
        izinDugmesi.setVisibility(izinli(Manifest.permission.READ_CONTACTS) && izinli(Manifest.permission.CALL_PHONE) ? View.GONE : View.VISIBLE);
        hatirlatmalar.removeAllViews();
        List<Hatirlaticilar.Oge> l = Hatirlaticilar.liste(this);
        TextView b = yazi(l.isEmpty() ? "Hatırlatma yok" : "Hatırlatmalar", 18);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        hatirlatmalar.addView(b);
        for (Hatirlaticilar.Oge o : l) {
            LinearLayout satir = new LinearLayout(this);
            satir.setGravity(Gravity.CENTER_VERTICAL);
            satir.addView(yazi(o.metin + "\n" + Hatirlaticilar.ne(o.zaman, o.herGun), 16), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button sil = new Button(this);
            sil.setAllCaps(false);
            sil.setText("Sil");
            sil.setContentDescription("Sil: " + o.metin);
            sil.setOnClickListener(v -> {
                Hatirlaticilar.sil(this, o.no);
                listele();
            });
            satir.addView(sil);
            hatirlatmalar.addView(satir, genis(8));
        }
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
        listele();
        boolean dinle = kayit.getBoolean("dinle", false) && izinli(Manifest.permission.RECORD_AUDIO) && Settings.canDrawOverlays(this);
        seslen.setChecked(dinle);
        if (dinle && !KurtServisi.dinliyor) KurtServisi.iste(this, istek(KurtServisi.DINLE));   // yeniden başlatma sonrası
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
            startService(istek(KurtServisi.DUR));
            yenile(false);
        } else {
            cagir();
            yenile(true);
        }
    }

    private void cagir() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        KurtServisi.iste(this, istek(null));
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
