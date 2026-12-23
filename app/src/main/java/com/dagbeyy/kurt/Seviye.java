package com.dagbeyy.kurt;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Deneyim, seviye ve kurdun eşyaları. */
final class Seviye {
    static final int SEV = 0, BESLE = 1, KOMUT = 2, HATIRLATMA = 3;
    /** Her tür için bir seferde kazanılan ve günde en çok kazanılabilen deneyim. */
    private static final int[] PUAN = {1, 10, 2, 15}, GUNLUK = {10, 60, 20, 75};

    static final int BAS = 0, YUZ = 1, ATKI = 2;

    static final class Esya {
        final String ad;
        final int seviye, yer, no;

        Esya(String ad, int seviye, int yer, int no) {
            this.ad = ad;
            this.seviye = seviye;
            this.yer = yer;
            this.no = no;
        }
    }

    static final Esya[] ESYALAR = {
            new Esya("Çiçek", 2, BAS, 1), new Esya("Bere", 4, BAS, 2), new Esya("Gözlük", 6, YUZ, 1),
            new Esya("Mavi atkı", 8, ATKI, 1), new Esya("Güneş gözlüğü", 10, YUZ, 2), new Esya("Taç", 13, BAS, 3)};

    private Seviye() { }

    private static SharedPreferences depo(Context c) {
        return c.getSharedPreferences("seviye", Context.MODE_PRIVATE);
    }

    static int gereken(int seviye) {
        return 30 + (seviye - 1) * 15;
    }

    /** {seviye, bu seviyedeki deneyim, sonraki seviye için gereken} */
    static int[] hesapla(int deneyim) {
        int s = 1;
        while (deneyim >= gereken(s)) deneyim -= gereken(s++);
        return new int[]{s, deneyim, gereken(s)};
    }

    static int[] durum(Context c) {
        return hesapla(depo(c).getInt("deneyim", 0));
    }

    /** Deneyim ekler. Seviye atlandıysa kurdun söyleyeceği cümleyi, yoksa null döndürür. */
    static String ekle(Context c, int tur) {
        SharedPreferences d = depo(c);
        Calendar t = Calendar.getInstance();
        int gun = t.get(Calendar.YEAR) * 1000 + t.get(Calendar.DAY_OF_YEAR);
        SharedPreferences.Editor y = d.edit();
        boolean yeniGun = d.getInt("gun", 0) != gun;
        if (yeniGun) {
            y.putInt("gun", gun);
            for (int i = 0; i < PUAN.length; i++) y.putInt("bugun" + i, 0);
        }
        int bugun = yeniGun ? 0 : d.getInt("bugun" + tur, 0);
        int kazanc = Math.max(0, Math.min(PUAN[tur], GUNLUK[tur] - bugun));
        int once = d.getInt("deneyim", 0), eski = hesapla(once)[0], yeni = hesapla(once + kazanc)[0];
        y.putInt("bugun" + tur, bugun + kazanc).putInt("deneyim", once + kazanc);
        String soz = null;
        if (yeni > eski) {
            soz = "Seviye " + yeni + " oldum!";
            for (Esya e : ESYALAR) {
                if (e.seviye > eski && e.seviye <= yeni) {
                    y.putInt("giyili" + e.yer, e.no);   // yeni eşyayı hemen takar
                    soz = "Seviye " + yeni + " oldum! Yeni eşyam: " + e.ad.toLowerCase(new java.util.Locale("tr", "TR")) + ".";
                }
            }
        }
        y.apply();
        return soz;
    }

    static int giyili(Context c, int yer) {
        return depo(c).getInt("giyili" + yer, 0);
    }

    /** Takılıysa çıkarır, değilse takar. */
    static void degistir(Context c, Esya e) {
        if (durum(c)[0] < e.seviye) return;
        depo(c).edit().putInt("giyili" + e.yer, giyili(c, e.yer) == e.no ? 0 : e.no).apply();
    }

    static void giydir(Context c, KurtCizer k) {
        k.bas = giyili(c, BAS);
        k.gozluk = giyili(c, YUZ);
        k.atkiNo = giyili(c, ATKI);
    }
}
