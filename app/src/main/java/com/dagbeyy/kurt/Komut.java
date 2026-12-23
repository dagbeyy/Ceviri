package com.dagbeyy.kurt;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Söylenen cümleyi telefonda yapılacak bir işe çevirir. Hiçbirine uymazsa SORU olur. */
final class Komut {
    enum Tur { SAAT, TARIH, PIL, SAYAC, ALARM, FENER_AC, FENER_KAPAT, NOT_AL, NOT_OKU, NOT_SIL, UYGULAMA, ARA, SORU }

    private static final Locale TR = new Locale("tr", "TR");
    private static final String[] BIRLER = {"sıfır", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz"};
    private static final String[] ONLAR = {"", "on", "yirmi", "otuz", "kırk", "elli"};
    private static final Pattern SURE = Pattern.compile("(\\d+)( buçuk)? ?(saniye|dakika|dk|saat)");
    private static final Pattern VAKIT = Pattern.compile("(?<!\\d)(\\d{1,2})(?:[:.](\\d{2}))?( buçu[kğ])?(?!\\d)");

    final Tur tur;
    final String metin;
    final int saat, dakika, saniye;

    private Komut(Tur tur, String metin, int saat, int dakika, int saniye) {
        this.tur = tur;
        this.metin = metin;
        this.saat = saat;
        this.dakika = dakika;
        this.saniye = saniye;
    }

    private static Komut yap(Tur t, String metin) {
        return new Komut(t, metin, 0, 0, 0);
    }

    static Komut coz(String ham) {
        String asil = ham.trim().replaceAll("[?!.,]+$", "");
        String kucuk = asil.toLowerCase(TR).replaceAll("\\s+", " ");
        if (kucuk.contains("alarm"))   // "yediye alarm kur" -> "yedi alarm kur"
            kucuk = kucuk.replace("dörde", "dört").replaceAll("(?<=^| )(on|bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz)(y?[ae]|[dt][ae])(?= )", "$1");
        String s = sayilar(kucuk);

        if (s.matches("not al\\b.+|not et\\b.+|not yaz\\b.+"))
            return yap(Tur.NOT_AL, asil.replaceFirst("^\\S+\\s+\\S+?[:,]?\\s+", ""));
        if (s.matches("(bütün |tüm )?not(lar|ları|larım|larımı) (sil|temizle)")) return yap(Tur.NOT_SIL, "");
        if (s.matches("not(lar|ları|larım|larımı)( oku| göster| neler| ne)?")) return yap(Tur.NOT_OKU, "");

        if (s.matches("(şu an |şimdi )?saat kaç( oldu)?")) return yap(Tur.SAAT, "");
        if (s.matches("bugün (günlerden ne|ayın kaçı|ne günü|hangi gün)")) return yap(Tur.TARIH, "");
        if (s.matches("(pil(im)?|şarj(ım)?) (kaç|ne kadar|yüzde kaç|durumu)( kaldı)?")) return yap(Tur.PIL, "");
        if (s.matches("(feneri?|el fenerini?|ışığı) (aç|yak)")) return yap(Tur.FENER_AC, "");
        if (s.matches("(feneri?|el fenerini?|ışığı) (kapat|söndür)")) return yap(Tur.FENER_KAPAT, "");

        boolean kur = s.matches(".*\\b(kur|başlat|ayarla|koy)$");
        if (kur && s.matches(".*(sayaç|sayacı|zamanlayıcı|geri sayım|kronometre).*")) {
            int sn = 0;
            Matcher m = SURE.matcher(s);
            while (m.find()) {
                int birim = m.group(3).equals("saniye") ? 1 : m.group(3).equals("saat") ? 3600 : 60;
                sn += Integer.parseInt(m.group(1)) * birim + (m.group(2) != null ? birim / 2 : 0);
            }
            if (sn > 0 && sn <= 86400) return new Komut(Tur.SAYAC, "", 0, 0, sn);
        }
        if (kur && s.contains("alarm") && !SURE.matcher(s.replaceAll("\\bsaat\\b", "")).find()) {
            Matcher m = VAKIT.matcher(s);
            if (m.find()) {
                int sa = Integer.parseInt(m.group(1));
                int dk = m.group(2) != null ? Integer.parseInt(m.group(2)) : m.group(3) != null ? 30 : 0;
                if (sa < 12 && s.matches(".*(akşam|öğleden sonra|ikindi).*")) sa += 12;
                else if (sa >= 8 && sa < 12 && s.contains("gece")) sa += 12;
                else if (sa == 12 && s.contains("gece")) sa = 0;
                if (sa < 24 && dk < 60) return new Komut(Tur.ALARM, "", sa, dk, 0);
            }
        }

        Matcher ara = Pattern.compile("(?:google'?da |internette )(.+?)(?: ara| arat)").matcher(s);
        if (ara.matches()) return yap(Tur.ARA, ara.group(1));
        Matcher ac = Pattern.compile("(.{2,30}?)(?: uygulamasını|'?[yn]?[ıiuü])? aç").matcher(s);
        if (ac.matches()) return yap(Tur.UYGULAMA, ac.group(1));
        return yap(Tur.SORU, ham.trim());
    }

    /** "yirmi beş dakika" -> "25 dakika", "yedi buçukta" -> "7 buçukta". Yalnızca 0-59. */
    private static String sayilar(String s) {
        String[] k = s.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < k.length; i++) {
            int on = sira(ONLAR, k[i], 1), bir = sira(BIRLER, k[i], 0);
            String yaz = k[i];
            if (on > 0) {
                int sonra = i + 1 < k.length ? sira(BIRLER, k[i + 1], 1) : -1;
                yaz = String.valueOf(on * 10 + Math.max(0, sonra));
                if (sonra > 0) i++;
            } else if (bir >= 0) {
                yaz = String.valueOf(bir);
            }
            b.append(b.length() > 0 ? " " : "").append(yaz);
        }
        return b.toString();
    }

    private static int sira(String[] dizi, String kelime, int bas) {
        for (int i = bas; i < dizi.length; i++) if (dizi[i].equals(kelime)) return i;
        return -1;
    }

    /** Uygulama adlarını karşılaştırmak için: küçük harf, Türkçe harfler ve boşluklar sade. */
    static String sade(String s) {
        return s.toLowerCase(TR).replace('ı', 'i').replace('ş', 's').replace('ğ', 'g').replace('ü', 'u')
                .replace('ö', 'o').replace('ç', 'c').replaceAll("[^a-z0-9]", "");
    }
}
