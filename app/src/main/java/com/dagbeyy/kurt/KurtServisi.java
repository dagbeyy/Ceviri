package com.dagbeyy.kurt;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Random;

/** Kurdu diğer uygulamaların üstünde tutar. Ekranı okumaz; internete yalnızca Asistan bir soru için çıkar. */
public final class KurtServisi extends Service implements KurtGorunumu.Dinleyici {
    static final String DUR = "com.dagbeyy.kurt.DUR", AYAR = "com.dagbeyy.kurt.AYAR", SORU = "com.dagbeyy.kurt.SORU", HATIRLAT = "com.dagbeyy.kurt.HATIRLAT", YAPTIM = "com.dagbeyy.kurt.YAPTIM", DINLE = "com.dagbeyy.kurt.DINLE";
    static final int EN_KUCUK = 48, EN_BUYUK = 128, NORMAL_BOY = 76;
    /** calisiyor: kurt ekranda. ayakta: servis açık. dinliyor: "Hey Barkan" bekleniyor. */
    static volatile boolean calisiyor, ayakta, dinliyor;

    private static final String KANAL = "kurt";
    private static final long OGUN = 4 * 60 * 60 * 1000L;   // bir öğün 4 saat tok tutar
    private static final String[] SEVGI = {"Hihi!", "Bir daha!", "Tam orası…", "Seni seviyorum!", "Auuuu!"};
    private static final String[] SOHBET = {"Naber?", "Su içtin mi?", "Biraz esnesek mi?", "Bugün iyi gidiyorsun!",
            "Kar yağsa keşke.", "Ne yapıyoruz?", "Auuuu!", "Gözlerini biraz dinlendir."};
    private static final String[] ACLIK = {"Karnım gurulduyor…", "Bir kemik olsa…", "Dokun da besle beni!"};

    private final Handler el = new Handler(Looper.getMainLooper());
    private final Random zar = new Random();
    private WindowManager pencere;
    private SharedPreferences kayit;
    private KurtGorunumu kurt;
    private WindowManager.LayoutParams yer;
    private TextView balon;
    private WindowManager.LayoutParams balonYeri;
    private ValueAnimator kayma;
    private Asistan asistan;
    private Dinleyen dinleyen;
    private boolean onde, mikrofonda, ekranAcik, sesPenceresi;
    private long sonSeslenme;
    private final Runnable sesBitti = () -> {
        sesPenceresi = false;
        dinlemeyiYurut();
    };

    private final Runnable balonuKapat = this::balonuKaldir;
    private final Runnable dakika = new Runnable() {
        @Override public void run() {
            durumuYenile();
            el.postDelayed(this, 60_000);
        }
    };
    private final Runnable laf = new Runnable() {
        @Override public void run() {
            if (kayit.getBoolean("konus", true) && !uykuda() && balon == null) soyle(sec(acMi() ? ACLIK : SOHBET));
            el.postDelayed(this, (12 + zar.nextInt(14)) * 60_000L);
        }
    };
    private final BroadcastReceiver ekran = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            ekranDegisti(!Intent.ACTION_SCREEN_OFF.equals(i.getAction()));
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        pencere = getSystemService(WindowManager.class);
        kayit = getSharedPreferences("kurt", MODE_PRIVATE);
        ekranAcik = getSystemService(PowerManager.class).isInteractive();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(ekran, f);
        ayakta = true;
    }

    /** Kurdu çağırır, gönderir ya da ona iş verir. Servis çalışıyorsa startService yeter. */
    static void iste(Context c, Intent i) {
        if (ayakta) c.startService(i);
        else c.startForegroundService(i);
    }

    private boolean dinlemeIstendi() {
        return kayit.getBoolean("dinle", false) && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    @Override public int onStartCommand(Intent istek, int bayrak, int no) {
        String is = istek == null ? null : istek.getAction();
        boolean izinVar = Settings.canDrawOverlays(this);
        if (DUR.equals(is)) kayit.edit().putBoolean("acik", false).apply();
        if (!onePlanaGec(izinVar && dinlemeIstendi())) return START_NOT_STICKY;
        if (DUR.equals(is) || !izinVar) gizle();
        else if (kurt == null) {
            // Kendi kendine yeniden başladıysa (istek yok) yalnızca ekrandayken kapanan kurt geri gelir.
            if (istek == null ? kayit.getBoolean("acik", false) : is == null) goster("Merhaba! Buradayım.");
        } else if (AYAR.equals(is)) boyutla();
        else if (SORU.equals(is)) duyuldu(istek.getStringExtra("soru"), istek.getStringExtra("hata"));
        else if (YAPTIM.equals(is)) {
            String soz = istek.getStringExtra("soz");
            kurt.giydir();
            kurt.sevin();
            soyle(soz == null ? "Aferin sana!" : soz, 4500);
        } else if (HATIRLAT.equals(is)) {
            kayit.edit().putLong("uyandi", System.currentTimeMillis()).apply();
            durumuYenile();
            asistan.cevap(istek.getStringExtra("metin"));
        }
        dinlemeyiYurut();
        if (kurt == null && !mikrofonda) {
            stopSelf();
            return START_NOT_STICKY;
        }
        bildirimiYenile();
        return START_STICKY;
    }

    private Notification bildirim() {
        NotificationManager yonetici = getSystemService(NotificationManager.class);
        NotificationChannel kanal = new NotificationChannel(KANAL, "Kurt ekranda", NotificationManager.IMPORTANCE_LOW);
        kanal.setShowBadge(false);
        yonetici.createNotificationChannel(kanal);
        PendingIntent ac = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, KANAL)
                .setSmallIcon(R.drawable.ic_bildirim)
                .setContentTitle(kurt != null || !mikrofonda ? "Kurt ekranda" : "Kurt seni bekliyor")
                .setContentText(mikrofonda ? "\"Hey Barkan\" sözünü dinliyor" : "Ayarlar için dokun")
                .setContentIntent(ac)
                .setOngoing(true);
        if (kurt != null) {
            PendingIntent dur = PendingIntent.getService(this, 1, new Intent(this, KurtServisi.class).setAction(DUR), PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(null, "Kurdu gönder", dur).build());
        } else {
            PendingIntent gel = PendingIntent.getService(this, 2, new Intent(this, KurtServisi.class), PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(null, "Kurdu çağır", gel).build());
        }
        return b.build();
    }

    private void bildirimiYenile() {
        getSystemService(NotificationManager.class).notify(1, bildirim());
        TileService.requestListeningState(this, new ComponentName(this, KurtKaresi.class));
    }

    /** Mikrofon türü yalnızca gerektiğinde ve bir kez istenir: Android bunu ancak uygulama öndeyken verir. */
    private boolean onePlanaGec(boolean mik) {
        if (onde && mik == mikrofonda) return true;
        boolean eski = mikrofonda;
        try {
            mikrofonda = mik;
            basla(mik);
        } catch (RuntimeException izinYok) {
            mikrofonda = false;
            if (onde && !eski) return true;
            try {
                basla(false);
            } catch (RuntimeException hicOlmadi) {
                stopSelf();
                return false;
            }
        }
        onde = true;
        return true;
    }

    private void basla(boolean mik) {
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE | (mik ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE : 0));
        else startForeground(1, bildirim());
    }

    // HEY BARKAN

    private void dinlemeyiYurut() {
        boolean yurusun = mikrofonda && ekranAcik && !sesPenceresi;
        if (dinleyen == null && yurusun) {
            dinleyen = new Dinleyen(this, new Dinleyen.Duyan() {
                @Override public void duydu() { seslendi(); }
                @Override public void bozuldu() {
                    kayit.edit().putBoolean("dinle", false).apply();
                    if (kurt != null) soyle("Bu telefonda seni dinleyemiyorum.");
                    if (ayakta) startService(new Intent(KurtServisi.this, KurtServisi.class).setAction(DINLE));
                }
            });
        }
        if (dinleyen != null) {
            if (mikrofonda) dinleyen.ayarla(yurusun);
            else {
                dinleyen.kapat();
                dinleyen = null;
            }
        }
        dinliyor = mikrofonda;
    }

    private void seslendi() {
        long simdi = SystemClock.elapsedRealtime();
        if (!ayakta || !mikrofonda || sesPenceresi || simdi - sonSeslenme < 3000) return;
        sonSeslenme = simdi;
        kayit.edit().putLong("uyandi", System.currentTimeMillis()).apply();
        if (kurt == null) {
            goster("Geldim! Komut için çift dokun.");
            bildirimiYenile();
        } else {
            ciftDokunuldu();   // zaten ekrandaysa dinlemeye geçer
        }
    }

    private void gizle() {
        el.removeCallbacksAndMessages(null);
        sesPenceresi = false;
        if (kayma != null) kayma.cancel();
        balonuKaldir();
        if (kurt != null) {
            pencere.removeView(kurt);
            kurt = null;
        }
        if (asistan != null) asistan.kapat();
        asistan = null;
        calisiyor = false;
    }

    private void goster(String selam) {
        int b = boy();
        Point e = ekranBoyu();
        yer = param(b, b);
        yer.x = kayit.getBoolean("sagda", true) ? e.x - b : 0;
        yer.y = Math.round(kayit.getFloat("yukseklik", 0.55f) * Math.max(1, e.y - b));
        kurt = new KurtGorunumu(this, this);
        kurt.giydir();
        try {
            pencere.addView(kurt, yer);
        } catch (RuntimeException hata) {   // izin tam o anda geri alınmış olabilir
            kurt = null;
            return;
        }
        calisiyor = true;
        asistan = new Asistan(this, (soz, bekle) -> {
            soyle(soz, bekle ? 60_000 : Math.max(3500, 1500 + soz.length() * 75L));
            if (kurt != null && !bekle) kurt.sevin();
        });
        kayit.edit().putBoolean("acik", true).apply();
        if (!kayit.contains("yemek")) kayit.edit().putLong("yemek", System.currentTimeMillis()).apply();
        ekranDegisti(getSystemService(PowerManager.class).isInteractive());
        el.postDelayed(() -> soyle(uykuda() ? "Zzz… hoş buldum…" : selam), 500);
    }

    private WindowManager.LayoutParams param(int en, int boy) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(en, boy,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        return p;
    }

    /** Pencerelerin kullanabildiği alan: durum ve gezinme çubukları hariç. */
    private Point ekranBoyu() {
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowMetrics m = pencere.getMaximumWindowMetrics();
            android.graphics.Insets i = m.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Rect r = m.getBounds();
            return new Point(r.width() - i.left - i.right, r.height() - i.top - i.bottom);
        }
        Point p = new Point();
        pencere.getDefaultDisplay().getSize(p);
        return p;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private int boy() {
        return dp(Math.max(EN_KUCUK, Math.min(EN_BUYUK, kayit.getInt("boy", NORMAL_BOY))));
    }

    private boolean uykuda() {
        int saat = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return (saat >= 23 || saat < 7) && System.currentTimeMillis() - kayit.getLong("uyandi", 0) > 5 * 60_000L;
    }

    private boolean acMi() {
        return System.currentTimeMillis() - kayit.getLong("yemek", System.currentTimeMillis()) > OGUN;
    }

    private void durumuYenile() {
        if (kurt != null) kurt.durum(uykuda(), acMi());
    }

    private void ekranDegisti(boolean acik) {
        ekranAcik = acik;
        dinlemeyiYurut();
        if (kurt == null) return;
        el.removeCallbacks(dakika);
        el.removeCallbacks(laf);
        kurt.canlandir(acik);
        if (acik) {
            el.post(dakika);
            el.postDelayed(laf, (4 + zar.nextInt(8)) * 60_000L);
        } else {
            balonuKaldir();
        }
    }

    // DOKUNUŞLAR

    @Override public void dokunuldu() {
        if (acMi()) {
            besle();
            return;
        }
        boolean uyuyordu = uykuda();
        if (uyuyordu) kayit.edit().putLong("uyandi", System.currentTimeMillis()).apply();
        durumuYenile();
        kurt.sevin();
        soyle(uyuyordu ? "Hı? Uyandım…" : sec(SEVGI));
        kazan(Seviye.SEV, 1800);
    }

    /** Deneyim ekler; seviye atlandıysa öbür söz bittikten sonra kutlar. */
    private void kazan(int tur, long bekle) {
        String soz = Seviye.ekle(this, tur);
        if (soz == null) return;
        el.postDelayed(() -> {
            if (kurt == null) return;
            kurt.giydir();
            kurt.sevin();
            soyle(soz, 5000);
        }, bekle);
    }

    private void besle() {
        long simdi = System.currentTimeMillis();
        kayit.edit().putLong("uyandi", simdi).putLong("yemek", simdi).apply();
        durumuYenile();
        kurt.ye();
        soyle("Ham ham! Kemik!");
        kazan(Seviye.BESLE, 2600);
    }

    @Override public void ciftDokunuldu() {
        kayit.edit().putLong("uyandi", System.currentTimeMillis()).apply();
        durumuYenile();
        asistan.sus();
        balonuKaldir();
        sesPenceresi = true;   // mikrofonu ses tanıma penceresine bırak
        dinlemeyiYurut();
        el.removeCallbacks(sesBitti);
        el.postDelayed(sesBitti, 25_000);
        startActivity(new Intent(this, SesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    private void duyuldu(String soru, String hata) {
        el.removeCallbacks(sesBitti);
        sesBitti.run();
        if (soru != null && !soru.trim().isEmpty()) {
            asistan.sor(soru);
            kazan(Seviye.KOMUT, 6000);
        } else if (hata != null) soyle(hata);
    }

    @Override public void basiliTutuldu() {
        kurt.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        Intent claude = getPackageManager().getLaunchIntentForPackage("com.anthropic.claude");
        if (claude == null) claude = new Intent(Intent.ACTION_VIEW, Uri.parse("https://claude.ai/new"));
        claude.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(claude);
            soyle("Claude'a gidiyoruz!");
        } catch (ActivityNotFoundException yok) {
            soyle("Claude'u bulamadım.");
        }
    }

    @Override public void suruklendi(float dx, float dy) {
        if (kayma != null) kayma.cancel();
        balonuKaldir();
        yer.x += Math.round(dx);
        yer.y += Math.round(dy);
        sinirla();
        pencere.updateViewLayout(kurt, yer);
    }

    @Override public void birakildi() {
        kenaraGit();
    }

    private void sinirla() {
        Point e = ekranBoyu();
        yer.x = Math.max(0, Math.min(e.x - yer.width, yer.x));
        yer.y = Math.max(0, Math.min(e.y - yer.height, yer.y));
    }

    private void kenaraGit() {
        Point e = ekranBoyu();
        boolean sagda = yer.x + yer.width / 2 > e.x / 2;
        kayit.edit().putBoolean("sagda", sagda).putFloat("yukseklik", yer.y / (float) Math.max(1, e.y - yer.height)).apply();
        kayma = ValueAnimator.ofInt(yer.x, sagda ? e.x - yer.width : 0);
        kayma.setDuration(320);
        kayma.setInterpolator(new OvershootInterpolator(0.8f));
        kayma.addUpdateListener(a -> {
            if (kurt == null) return;
            yer.x = (int) a.getAnimatedValue();
            pencere.updateViewLayout(kurt, yer);
        });
        kayma.start();
    }

    private void boyutla() {
        yer.width = yer.height = boy();
        balonuKaldir();
        yerlestir();
        kurt.giydir();
        durumuYenile();
    }

    private void yerlestir() {
        Point e = ekranBoyu();
        if (kayma != null) kayma.cancel();
        yer.x = kayit.getBoolean("sagda", true) ? e.x - yer.width : 0;
        yer.y = Math.round(kayit.getFloat("yukseklik", 0.55f) * Math.max(1, e.y - yer.height));
        pencere.updateViewLayout(kurt, yer);
    }

    @Override public void onConfigurationChanged(Configuration yeni) {
        super.onConfigurationChanged(yeni);
        if (kurt != null) {
            balonuKaldir();
            yerlestir();
        }
    }

    // KONUŞMA BALONU

    private String sec(String[] sozler) {
        return sozler[zar.nextInt(sozler.length)];
    }

    private void soyle(String soz) {
        soyle(soz, 3200);
    }

    private void soyle(String soz, long ms) {
        if (kurt == null) return;
        balonuKaldir();
        TextView t = new TextView(this);
        t.setText(soz);
        t.setTextColor(0xFF141C29);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setPadding(dp(12), dp(7), dp(12), dp(7));
        t.setMaxWidth(dp(250));
        t.setMaxLines(16);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        GradientDrawable zemin = new GradientDrawable();
        zemin.setColor(0xFFFFFFFF);
        zemin.setCornerRadius(dp(16));
        zemin.setStroke(dp(1), 0x335F748C);
        t.setBackground(zemin);
        t.setOnClickListener(v -> {
            asistan.sus();
            balonuKaldir();
        });   // altındaki uygulamayı uzun süre kapatmasın
        t.measure(View.MeasureSpec.makeMeasureSpec(dp(250), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED);
        int en = t.getMeasuredWidth(), yuk = t.getMeasuredHeight();
        Point e = ekranBoyu();
        balonYeri = param(en, yuk);
        boolean sagda = yer.x + yer.width / 2 > e.x / 2;
        balonYeri.x = Math.max(0, Math.min(e.x - en, sagda ? yer.x + yer.width - en - dp(4) : yer.x + dp(4)));
        balonYeri.y = yer.y >= yuk + dp(4) ? yer.y - yuk - dp(2) : yer.y + yer.height + dp(2);
        try {
            pencere.addView(t, balonYeri);
            balon = t;
            t.setAlpha(0f);
            t.animate().alpha(1f).setDuration(150);
            el.postDelayed(balonuKapat, ms);
        } catch (RuntimeException hata) {
            balon = null;
        }
    }

    private void balonuKaldir() {
        el.removeCallbacks(balonuKapat);
        if (balon != null) {
            pencere.removeView(balon);
            balon = null;
        }
    }

    @Override public void onDestroy() {
        ayakta = false;
        gizle();
        if (dinleyen != null) dinleyen.kapat();
        dinleyen = null;
        dinliyor = false;
        unregisterReceiver(ekran);
        TileService.requestListeningState(this, new ComponentName(this, KurtKaresi.class));
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) {
        return null;
    }
}
