package com.dagbeyy.kurt;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.Random;

/** Canlı kurt: göz kırpar, kuyruk sallar, dokunuşları dinler. Hareket yokken hiç çizim yapmaz. */
@SuppressLint("ViewConstructor")
final class KurtGorunumu extends View {
    interface Dinleyici {
        void dokunuldu();
        void ciftDokunuldu();
        void basiliTutuldu();
        void suruklendi(float dx, float dy);
        void birakildi();
    }

    private static final int BOS = 0, KIRP = 1, SALLA = 2, KULAK = 3, SEVIN = 4, YE = 5;

    private final KurtCizer cizer = new KurtCizer();
    private final Random zar = new Random();
    private final Dinleyici dinleyici;
    private final GestureDetector algilayici;
    private final int esik;

    private int hareket = BOS;
    private long basladi;
    private long sure;
    private boolean uyuyor, ac, canli, tutuluyor;
    private float sonX, sonY, ilkX, ilkY;

    private final Runnable kare = this::ilerle;

    KurtGorunumu(Context ctx, Dinleyici dinleyici) {
        super(ctx);
        this.dinleyici = dinleyici;
        esik = ViewConfiguration.get(ctx).getScaledTouchSlop();
        algilayici = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) { performClick(); return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { KurtGorunumu.this.dinleyici.ciftDokunuldu(); return true; }
            @Override public void onLongPress(MotionEvent e) {
                if (!tutuluyor) KurtGorunumu.this.dinleyici.basiliTutuldu();
            }
        });
        setContentDescription("Kurt. Sevmek için dokun, sesle sormak için çift dokun, Claude'u açmak için basılı tut.");
    }

    @Override public boolean performClick() {
        super.performClick();
        dinleyici.dokunuldu();
        return true;
    }

    /** Ekran açıkken çalışır, kapanınca durur: pil harcamaz. */
    void canlandir(boolean acik) {
        canli = acik;
        removeCallbacks(kare);
        if (acik) post(kare);
    }

    void durum(boolean uyuyor, boolean ac) {
        if (this.uyuyor == uyuyor && this.ac == ac) return;
        this.uyuyor = uyuyor;
        this.ac = ac;
        canlandir(canli);
    }

    void giydir() {
        Seviye.giydir(getContext(), cizer);
        invalidate();
    }

    void sevin() { basla(SEVIN, 1500); }

    void ye() { basla(YE, 1700); }

    private void basla(int yeni, long ms) {
        hareket = yeni;
        basladi = SystemClock.uptimeMillis();
        sure = ms;
        canlandir(canli);
    }

    private void ilerle() {
        if (!canli) return;
        long simdi = SystemClock.uptimeMillis();
        float t = sure > 0 ? (simdi - basladi) / (float) sure : 1f;
        if (hareket != BOS && t >= 1f) hareket = BOS;

        cizer.yuz = tutuluyor ? KurtCizer.SASKIN : uyuyor ? KurtCizer.UYKU : ac ? KurtCizer.AC : KurtCizer.NORMAL;
        cizer.goz = 1f;
        cizer.kulak = uyuyor ? 0.5f : ac ? 0.6f : 1f;
        cizer.kuyruk = uyuyor ? 48f : ac ? 40f : 22f;
        cizer.zipla = 0f;
        cizer.efekt = -1f;
        cizer.nefes = 0f;

        long bekle = 33;
        if (hareket == BOS) {
            if (tutuluyor) {
                bekle = 200;
            } else if (uyuyor) {
                cizer.efektTuru = 2;
                cizer.efekt = (simdi % 4000) / 4000f;
                cizer.nefes = 0.5f + 0.5f * (float) Math.sin(simdi / 700.0);
                bekle = 110;
            } else {
                // Sıradaki küçük hareketi seç, o zamana kadar dur.
                int n = zar.nextInt(10);
                bekle = 1400 + zar.nextInt(3200);
                hareket = n < 5 ? KIRP : n < 8 ? SALLA : KULAK;
                sure = hareket == KIRP ? 220 : hareket == SALLA ? 1500 : 500;
                basladi = simdi + bekle;
            }
        } else if (t >= 0) {
            float dalga = (float) Math.sin(Math.PI * t);
            switch (hareket) {
                case KIRP:
                    cizer.goz = 1f - dalga;
                    break;
                case SALLA:
                    cizer.kuyruk += (float) Math.sin(t * Math.PI * 6) * 16f * dalga;
                    cizer.nefes = dalga;
                    break;
                case KULAK:
                    cizer.kulak = 1f - 0.45f * Math.abs((float) Math.sin(t * Math.PI * 2));
                    break;
                case SEVIN:
                    cizer.yuz = KurtCizer.MUTLU;
                    cizer.kulak = 1f;
                    cizer.kuyruk = 22f + (float) Math.sin(t * Math.PI * 10) * 18f;
                    cizer.zipla = t < 0.5f ? 5f * Math.abs((float) Math.sin(t * Math.PI * 4)) : 0f;
                    cizer.efektTuru = 0;
                    cizer.efekt = t;
                    break;
                case YE:
                    cizer.kulak = 1f;
                    cizer.yuz = t < 0.45f ? KurtCizer.SASKIN : KurtCizer.MUTLU;
                    cizer.efektTuru = 1;
                    cizer.efekt = t < 0.5f ? t * 2f : -1f;
                    cizer.nefes = t > 0.5f ? Math.abs((float) Math.sin(t * Math.PI * 8)) : 0f;
                    cizer.kuyruk = 22f + (float) Math.sin(t * Math.PI * 8) * 14f;
                    break;
                default:
                    break;
            }
        } else {
            bekle = Math.max(16, basladi - simdi);
        }
        invalidate();
        postDelayed(kare, bekle);
    }

    @Override protected void onDraw(Canvas c) {
        cizer.ciz(c, Math.min(getWidth(), getHeight()));
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                ilkX = sonX = e.getRawX();
                ilkY = sonY = e.getRawY();
                break;
            case MotionEvent.ACTION_MOVE:
                if (!tutuluyor && Math.hypot(e.getRawX() - ilkX, e.getRawY() - ilkY) > esik) {
                    tutuluyor = true;
                    hareket = BOS;
                    MotionEvent iptal = MotionEvent.obtain(e);
                    iptal.setAction(MotionEvent.ACTION_CANCEL);
                    algilayici.onTouchEvent(iptal);
                    iptal.recycle();
                    canlandir(canli);
                }
                if (tutuluyor) {
                    dinleyici.suruklendi(e.getRawX() - sonX, e.getRawY() - sonY);
                    sonX = e.getRawX();
                    sonY = e.getRawY();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (tutuluyor) {
                    tutuluyor = false;
                    canlandir(canli);
                    dinleyici.birakildi();
                    return true;
                }
                break;
            default:
                break;
        }
        if (!tutuluyor) algilayici.onTouchEvent(e);
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(kare);
        super.onDetachedFromWindow();
    }
}
