package com.dagbeyy.kurt;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Kurdu çizer. Bütün ölçüler 120 x 120'lik bir kare içindir; gorunum bunu istediği boya büyütür. */
final class KurtCizer {
    static final int NORMAL = 0, MUTLU = 1, UYKU = 2, AC = 3, SASKIN = 4;

    private static final int KURK = 0xFF9FB2C6, KOYU = 0xFF5F748C, KAR = 0xFFF6F9FC, GECE = 0xFF141C29,
            PEMBE = 0xFFF3A6A0, ATKI = 0xFFE8483F, ATKI_KOYU = 0xFFB92F2A, KALP = 0xFFFF5C7A, DIL = 0xFFFF7B7B;

    /** O anki poz. Görünüm bu alanları değiştirip yeniden çizdirir. */
    int yuz = NORMAL;
    float goz = 1f;        // 1 açık, 0 kapalı
    float kuyruk = 20f;    // derece: 0 yukarı, 60 yana
    float kulak = 1f;      // 1 dik, 0 yana yatık
    float nefes = 0f;      // 0..1
    float zipla = 0f;      // birim olarak yukarı
    float efekt = -1f;     // 0..1 arası kalp, kemik ya da z akar; -1 yok
    int bas = 0;           // 1 çiçek, 2 bere, 3 taç
    int gozluk = 0;        // 1 gözlük, 2 güneş gözlüğü
    int atkiNo = 0;        // 1 mavi
    int efektTuru = 0;     // 0 kalp, 1 kemik, 2 z

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path yol = new Path();
    private final RectF r = new RectF();

    void ciz(Canvas c, float boy) {
        c.save();
        c.scale(boy / 120f, boy / 120f);

        golge(c);
        c.translate(0, -zipla);
        kuyrukCiz(c);
        c.save();
        c.scale(1f, 1f + nefes * 0.025f, 60, 118);
        govde(c);
        c.restore();
        c.save();
        c.translate(0, -nefes * 1.4f);
        kulakCiz(c, -1);
        kulakCiz(c, 1);
        kafa(c);
        yuzCiz(c);
        gozlukCiz(c);
        basCiz(c);
        c.restore();
        atki(c);
        if (efekt >= 0) efektCiz(c);
        c.restore();
    }

    private void golge(Canvas c) {
        float k = 1f - Math.min(0.5f, zipla / 30f);
        oval(c, 60 - 32 * k, 113, 64 * k, 6, 0x33000000);
    }

    private void kuyrukCiz(Canvas c) {
        c.save();
        c.rotate(kuyruk, 82, 110);
        yol.reset();
        yol.moveTo(82, 112);
        yol.quadTo(66, 92, 82, 70);
        yol.quadTo(100, 92, 82, 112);
        yol.close();
        dolu(c, KOYU);
        yol.reset();
        yol.moveTo(75.5f, 82);
        yol.quadTo(77, 76, 82, 70);
        yol.quadTo(88, 77, 90, 84);
        yol.quadTo(83, 79, 75.5f, 82);
        yol.close();
        dolu(c, KAR);
        c.restore();
    }

    private void govde(Canvas c) {
        yol.reset();
        yol.moveTo(35, 116);
        yol.quadTo(31, 76, 60, 74);
        yol.quadTo(89, 76, 85, 116);
        yol.close();
        dolu(c, KURK);
        yol.reset();
        yol.moveTo(47, 88);
        yol.lineTo(60, 110);
        yol.lineTo(73, 88);
        yol.close();
        dolu(c, KAR);
        yuvarlak(c, 38, 106, 20, 11, 5.5f, KAR);
        yuvarlak(c, 62, 106, 20, 11, 5.5f, KAR);
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++)
            yuvarlak(c, 44 + i * 24 + j * 6, 112, 1.4f, 4, 0.7f, 0xFFC3CEDA);
    }

    private void kulakCiz(Canvas c, int k) {
        float ac = 12 * (1 - kulak), uc = 25 - 20 * kulak;
        ucgen(c, 60 + k * 12, 34, 60 + k * (34 + ac), uc, 60 + k * 43, 50, KOYU);
        ucgen(c, 60 + k * 20, 34, 60 + k * (32.5f + ac), uc + 9, 60 + k * 38, 44, PEMBE);
    }

    private void kafa(Canvas c) {
        yol.reset();
        yol.moveTo(60, 23);
        yol.cubicTo(80, 23, 92, 33, 95, 49);
        yol.lineTo(107, 61);
        yol.lineTo(96, 64);
        yol.lineTo(101, 74);
        yol.lineTo(87, 76);
        yol.cubicTo(79, 87, 70, 92, 60, 92);
        yol.cubicTo(50, 92, 41, 87, 33, 76);
        yol.lineTo(19, 74);
        yol.lineTo(24, 64);
        yol.lineTo(13, 61);
        yol.lineTo(25, 49);
        yol.cubicTo(28, 33, 40, 23, 60, 23);
        yol.close();
        dolu(c, KURK);
        yol.reset();
        yol.moveTo(60, 49);
        yol.cubicTo(66, 39, 84, 40, 87, 55);
        yol.cubicTo(87, 71, 75, 89, 60, 89);
        yol.cubicTo(45, 89, 33, 71, 33, 55);
        yol.cubicTo(36, 40, 54, 39, 60, 49);
        yol.close();
        dolu(c, KAR);
    }

    private void yuzCiz(Canvas c) {
        oval(c, 31, 65, 10, 6.5f, PEMBE);
        oval(c, 79, 65, 10, 6.5f, PEMBE);
        for (int k = -1; k <= 1; k += 2) gozCiz(c, 60 + k * 14.5f);
        oval(c, 54, 58.5f, 12, 8, GECE);
        oval(c, 56, 59.7f, 4, 2, 0x88FFFFFF);

        if (yuz == MUTLU) {
            yol.reset();
            yol.moveTo(52, 69);
            yol.quadTo(60, 72, 68, 69);
            yol.quadTo(68, 81, 60, 81);
            yol.quadTo(52, 81, 52, 69);
            yol.close();
            dolu(c, GECE);
            oval(c, 56, 75, 8, 5, DIL);
        } else if (yuz == UYKU || yuz == SASKIN) {
            oval(c, 57, 71, 6, yuz == SASKIN ? 7 : 4.5f, GECE);
        } else {
            float yon = yuz == AC ? -4 : 4, y = yuz == AC ? 75 : 70;
            yol.reset();
            yol.moveTo(52.5f, y);
            yol.quadTo(56, y + yon, 60, y);
            yol.quadTo(64, y + yon, 67.5f, y);
            cizgi(c, GECE, 2.3f);
        }
    }

    private void gozCiz(Canvas c, float x) {
        if (yuz == UYKU || yuz == MUTLU || goz < 0.15f) {
            float egim = yuz == MUTLU ? -6 : 5, y = yuz == MUTLU ? 58 : 56;
            yol.reset();
            yol.moveTo(x - 5.5f, y);
            yol.quadTo(x, y + egim, x + 5.5f, y);
            cizgi(c, GECE, 2.6f);
            return;
        }
        float h = 11.5f * goz;
        oval(c, x - 4.6f, 56 - h / 2, 9.2f, h, GECE);
        if (goz > 0.6f) {
            oval(c, x - 0.4f, 51.6f, 3.4f, 3.6f, 0xFFFFFFFF);
            oval(c, x - 2.6f, 57, 1.8f, 1.8f, 0xCCFFFFFF);
        }
    }

    private void gozlukCiz(Canvas c) {
        if (gozluk == 0) return;
        boolean gunes = gozluk == 2;
        for (int k = -1; k <= 1; k += 2) {
            float x = 60 + k * 14.5f;
            if (gunes) {
                yuvarlak(c, x - 10.5f, 48, 21, 15, 6, 0xFF141C29);
                yuvarlak(c, x - 7, 50.5f, 6, 3, 1.5f, 0x66FFFFFF);
            } else {
                yol.reset();
                yol.moveTo(x - 10, 56);
                yol.cubicTo(x - 10, 43, x + 10, 43, x + 10, 56);
                yol.cubicTo(x + 10, 69, x - 10, 69, x - 10, 56);
                yol.close();
                cizgi(c, 0xFF8A4B2A, 2.4f);
            }
            yol.reset();
            yol.moveTo(60 + k * 24.5f, 54);
            yol.lineTo(60 + k * 34, 51);
            cizgi(c, gunes ? 0xFF141C29 : 0xFF8A4B2A, 2.4f);
        }
        yol.reset();
        yol.moveTo(55.5f, 54);
        yol.quadTo(60, 51, 64.5f, 54);
        cizgi(c, gunes ? 0xFF141C29 : 0xFF8A4B2A, 2.4f);
    }

    private void basCiz(Canvas c) {
        if (bas == 1) {
            for (int i = 0; i < 5; i++) {
                double a = Math.PI * 2 * i / 5 - Math.PI / 2;
                oval(c, 80 + 6.2f * (float) Math.cos(a) - 4.6f, 32 + 6.2f * (float) Math.sin(a) - 4.6f, 9.2f, 9.2f, 0xFFFF8FB3);
            }
            oval(c, 76.2f, 28.2f, 7.6f, 7.6f, 0xFFFFD23F);
        } else if (bas == 2) {
            yol.reset();
            yol.moveTo(33, 40);
            yol.cubicTo(34, 20, 46, 12, 60, 12);
            yol.cubicTo(74, 12, 86, 20, 87, 40);
            yol.close();
            dolu(c, 0xFF17607A);
            yol.reset();
            yol.moveTo(30, 37);
            yol.quadTo(60, 25, 90, 37);
            yol.lineTo(91, 46);
            yol.quadTo(60, 33, 29, 46);
            yol.close();
            dolu(c, 0xFFF6F9FC);
            oval(c, 54, 5.5f, 12, 12, 0xFFF6F9FC);
        } else if (bas == 3) {
            yol.reset();
            yol.moveTo(42, 31);
            yol.lineTo(38, 9);
            yol.lineTo(50, 18);
            yol.lineTo(60, 5);
            yol.lineTo(70, 18);
            yol.lineTo(82, 9);
            yol.lineTo(78, 31);
            yol.quadTo(60, 24, 42, 31);
            yol.close();
            dolu(c, 0xFFFFD23F);
            cizgi(c, 0xFFC98309, 1.8f);
            oval(c, 57, 17, 6, 6, 0xFFE8483F);
        }
    }

    private void atki(Canvas c) {
        yol.reset();
        yol.moveTo(64, 91);
        yol.lineTo(76, 88);
        yol.lineTo(79, 106);
        yol.lineTo(68, 108);
        yol.close();
        dolu(c, atkiNo == 1 ? 0xFF1F5FA8 : ATKI_KOYU);
        yol.reset();
        yol.moveTo(37, 84);
        yol.quadTo(60, 97, 83, 84);
        yol.lineTo(85, 91);
        yol.quadTo(60, 105, 35, 91);
        yol.close();
        dolu(c, atkiNo == 1 ? 0xFF3B8DE0 : ATKI);
    }

    private void efektCiz(Canvas c) {
        float saydam = efekt < 0.7f ? 1f : (1f - efekt) / 0.3f;
        int a = Math.max(0, Math.min(255, (int) (saydam * 255)));
        if (efektTuru == 0) {
            kalp(c, 98, 34 - efekt * 18, 7, a);
            kalp(c, 109, 46 - efekt * 14, 4.5f, a);
        } else if (efektTuru == 1) {
            float y = 30 + efekt * 40;
            c.save();
            c.rotate(-35, 60, y);
            int beyaz = (a << 24) | 0xFFFFFF, kenar = (a << 24) | 0x5F748C;
            kemik(c, 60, y, 1.25f, kenar);
            kemik(c, 60, y, 0f, beyaz);
            c.restore();
        } else {
            for (int i = 0; i < 2; i++) {
                float t = (efekt + i * 0.5f) % 1f, b = 5 + t * 5, x = 96 + t * 10, y = 34 - t * 22;
                yol.reset();
                yol.moveTo(x, y);
                yol.lineTo(x + b, y);
                yol.lineTo(x, y + b);
                yol.lineTo(x + b, y + b);
                int s = (int) (255 * Math.sin(Math.PI * t));
                cizgi(c, (s << 24) | 0x33465E, 4.4f);
                cizgi(c, (s << 24) | 0xFFFFFF, 2.2f);
            }
        }
    }

    private void kemik(Canvas c, float x, float y, float pay, int renk) {
        yuvarlak(c, x - 9 - pay, y - 2.5f - pay, 18 + 2 * pay, 5 + 2 * pay, 2, renk);
        for (int k = -1; k <= 1; k += 2) for (int m = -1; m <= 1; m += 2)
            oval(c, x + k * 10 - 3.8f - pay, y + m * 3 - 3.8f - pay, 7.6f + 2 * pay, 7.6f + 2 * pay, renk);
    }

    private void kalp(Canvas c, float x, float y, float b, int a) {
        yol.reset();
        yol.moveTo(x, y + b);
        yol.cubicTo(x - b * 1.7f, y - b * 0.2f, x - b * 0.8f, y - b * 1.3f, x, y - b * 0.35f);
        yol.cubicTo(x + b * 0.8f, y - b * 1.3f, x + b * 1.7f, y - b * 0.2f, x, y + b);
        yol.close();
        dolu(c, (a << 24) | (KALP & 0xFFFFFF));
    }

    private void dolu(Canvas c, int renk) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(renk);
        c.drawPath(yol, p);
    }

    private void cizgi(Canvas c, int renk, float kalinlik) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(kalinlik);
        p.setColor(renk);
        c.drawPath(yol, p);
    }

    private void oval(Canvas c, float x, float y, float w, float h, int renk) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(renk);
        r.set(x, y, x + w, y + h);
        c.drawOval(r, p);
    }

    private void yuvarlak(Canvas c, float x, float y, float w, float h, float kose, int renk) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(renk);
        r.set(x, y, x + w, y + h);
        c.drawRoundRect(r, kose, kose, p);
    }

    private void ucgen(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3, int renk) {
        yol.reset();
        yol.moveTo(x1, y1);
        yol.lineTo(x2, y2);
        yol.lineTo(x3, y3);
        yol.close();
        dolu(c, renk);
    }
}
