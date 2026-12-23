package com.dagbeyy.kurt;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Söylenen cümleyi telefonda yapılacak bir işe çevirir. Hiçbirine uymazsa SORU olur. */
final class Komut {
    enum Tur { SAAT, TARIH, PIL, SAYAC, SAYAC_EKSIK, ALARM, ALARM_EKSIK, ALARMLAR, FENER_AC, FENER_KAPAT, NOT_AL, NOT_OKU, NOT_SIL, HATIRLAT, HATIRLATMALAR, HATIRLATMA_SIL, UYGULAMA, ARA, KISI, SEVIYE, HESAP, HAVA, BILGI, SES, MUZIK, SORU }

    private static final Locale TR = new Locale("tr", "TR");
    private static final String[] BIRLER = {"sıfır", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz"};
    private static final String[] ONLAR = {"", "on", "yirmi", "otuz", "kırk", "elli"};
    private static final Pattern SURE = Pattern.compile("(\\d+)( buçuk)? ?(saniye|dakika|dk|saat)");
    private static final Pattern VAKIT = Pattern.compile("(?<!\\d)(\\d{1,2})(?:[:. ](\\d{2}))?( buçu[kğ])?(?!\\d)");
    private static final Pattern GECE = Pattern.compile("(\\d{1,2})(?:'?y?[ıiuü])? (çeyrek|\\d{1,2}) geç");
    private static final Pattern KALA = Pattern.compile("(\\d{1,2})(?:'?y?[ae])? (çeyrek|\\d{1,2}) (?:kala|var)");
    private static final Pattern NAZIK = Pattern.compile("(kur|aç|kapat|sil|oku|ara|yak|söndür|başlat|ayarla|göster|uyandır|hatırlat|durdur|duraklat|kıs|yükselt|azalt|arttır|artır|çal|geç|ekle)"
            + "(?:(?:[aeıiuü]?r|y?[ae]bilir) ?m[ıiuü]s[ıiuü]n|s[ae]n[ae]|[ıiuü]n)$");

    final Tur tur;
    final String metin;
    final int saat, dakika, saniye;
    boolean gunVar;   // "yarın", "pazartesi": saat uygulamasına gün verilemiyor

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
        String asil = ham.trim().replaceAll("[?!.,]+$", "")
                .replaceFirst("(?iu)^(?:(?:hey|kurt(?! (?:resm|resim|video|foto|köpe|belgesel|nedir|kim))|lütfen|bana|benim için|hadi|şimdi)[ ,]+)+", "")
                .replaceFirst("(?iu)(?:[ ,]+(?:lütfen|hadi|tamam mı|olur mu))+$", "");
        String kucuk = NAZIK.matcher(asil.toLowerCase(TR).replaceAll("\\s+", " ")).replaceFirst("$1");
        boolean soruMu = kucuk.matches(".*(nasıl|neden|niye|nedir|ne demek).*");
        boolean alarm = !soruMu && kucuk.matches(".*(alarm|uyandır).*");
        boolean sayac = !soruMu && kucuk.matches(".*(sayaç|sayac|zamanlayıcı|geri sayım|süre tut|kronometre).*");
        boolean hat = !soruMu && kucuk.contains("hatırlat");
        if (hat) {
            kucuk = kucuk.replaceAll("dörd[eü]", "dört").replaceAll("(?<=^| )(on|yirmi|otuz|kırk|elli|bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz)(?:[dt][ae]|y?[ae])(?= |$)", "$1 de")
                    .replaceAll("(?<=^| )(on|yirmi|bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz)y?[ıiuü](?= (?:çeyrek|on|beş|yirmi|\\d+) geç)", "$1");
            if (kucuk.matches("(bütün |tüm )?hatırlat(ma|ıcı)(lar|ları|larım|larımı) (sil|temizle|iptal et)")) return yap(Tur.HATIRLATMA_SIL, "hepsi");
            if (kucuk.matches("(son )?hatırlat(ma|ıcı)y[ıi] (sil|iptal et)")) return yap(Tur.HATIRLATMA_SIL, "son");
            if (kucuk.matches("hatırlat(ma|ıcı)(lar|ları|larım|larımı)( oku| göster| neler| ne)?")) return yap(Tur.HATIRLATMALAR, "");
            return yap(Tur.HATIRLAT, sayilar(kucuk));
        }
        if (alarm)   // "yediye alarm kur" -> "yedi alarm kur"
            kucuk = kucuk.replaceAll("dörd[eü]", "dört").replaceAll("(?<=^| )(on|yirmi|otuz|kırk|elli|bir|iki|üç|dört|beş|altı|yedi|sekiz|dokuz)(y?[aeıiuü]|[dt][ae])(?= |$)", "$1");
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

        if (alarm || sayac) {
            boolean boz = s.matches(".*(iptal|kapat|kaldır|\\bsil).*");
            if (boz) return yap(Tur.ALARMLAR, "");
            int sn = 0;
            Matcher m = SURE.matcher(s);
            while (m.find()) {
                int birim = m.group(3).equals("saniye") ? 1 : m.group(3).equals("saat") ? 3600 : 60;
                sn += Integer.parseInt(m.group(1)) * birim + (m.group(2) != null ? birim / 2 : 0);
            }
            if (s.matches(".*\\byarım saat.*")) sn += 1800;
            // "10 dakika sonra uyandır" da sayaçtır
            if (sn > 0 && sn <= 86400 && (sayac || s.contains("sonra") || !s.matches(".*\\d saat.*")))
                return new Komut(Tur.SAYAC, "", 0, 0, sn);
            if (sayac && !alarm) return yap(Tur.SAYAC_EKSIK, "");
            Komut k = vakit(s);
            if (k != null) return k;
            if (s.matches(".*(alarmlar|göster|\\baç$|var mı|hangi).*")) return yap(Tur.ALARMLAR, "");
            return yap(Tur.ALARM_EKSIK, "");
        }

        if (s.matches("(seviyen|seviyem|kurdun seviyesi) (kaç|ne)( oldu)?|kaçıncı seviye(sin|desin|deyim|yim)?")) return yap(Tur.SEVIYE, "");
        if (s.matches("sesi (aç|yükselt|arttır|artır)|ses(i)? biraz (aç|yükselt)")) return yap(Tur.SES, "+");
        if (s.matches("sesi (biraz )?(kıs|azalt|düşür)")) return yap(Tur.SES, "-");
        if (s.matches("sesi kapat")) return yap(Tur.SES, "0");
        if (s.matches("(müziği|müzik|şarkıyı|şarkı) (durdur|duraklat|kapat)")) return yap(Tur.MUZIK, "dur");
        if (s.matches("(müziği|müzik|şarkıyı|şarkı) (başlat|çal|aç|devam ettir)")) return yap(Tur.MUZIK, "cal");
        if (s.matches("(sonraki|sıradaki) (şarkı|müzik).*|şarkıyı geç")) return yap(Tur.MUZIK, "ileri");
        if (s.matches("önceki (şarkı|müzik).*")) return yap(Tur.MUZIK, "geri");

        String hesap = hesapla(s);
        if (hesap != null) return yap(Tur.HESAP, hesap);
        if (!soruMu && s.matches(".*\\bhava\\b.*(nasıl|durumu|derece|olacak).*|.*yağmur (yağacak|var|yağıyor) m[ıi].*") || s.matches(".*\\bhava nasıl.*|hava durumu.*")) {
            String yer = s.replaceAll("(?<=^| )(bugün|yarın|şu an|şimdi|dışarıda|dışarda)(?= |$)", "").trim().replaceFirst(" ?(hava|yağmur)( |$).*$", "").trim();
            Komut h = yap(Tur.HAVA, yer.replaceFirst("['’].*$", ""));
            h.gunVar = s.contains("yarın");
            return h;
        }
        Matcher bilgi = Pattern.compile("(?iu)(.{2,60}?) (?:kimdir|kim|nedir|hakkında bilgi(?: ver)?)").matcher(asil);
        if (bilgi.matches() && !bilgi.group(1).toLowerCase(TR).matches("sen|ben|bu|o|şu|adın|.*\\b(benim|senin|en)\\b.*"))
            return yap(Tur.BILGI, bilgi.group(1));

        Matcher ara = Pattern.compile("(?:google['’]?d[ae]n? |internett?en? |internette )(.+?)(?: diye)?(?: ara| arat)").matcher(s);
        if (ara.matches()) return yap(Tur.ARA, ara.group(1));
        Matcher kisi = Pattern.compile("(?iu)(.{2,60}?)(?: diye)?(?: telefonla)? (?:ara|arar mısın|arasana|arayabilir misin)").matcher(asil);
        if (kisi.matches()) return yap(Tur.KISI, kisi.group(1));
        Matcher ac = Pattern.compile("(.{2,30}?)(?: uygulamasını|'?[yn]?[ıiuü])? aç").matcher(s);
        if (ac.matches()) return yap(Tur.UYGULAMA, ac.group(1));
        return yap(Tur.SORU, ham.trim());
    }

    /** "12 çarpı 8 kaç", "150'nin yüzde 20'si". İşlem yoksa null. */
    private static String hesapla(String s) {
        String i = s.replaceFirst("( eder| yapar)?( kaç| ne kadar)?( eder| yapar)?$", "");
        Matcher y = Pattern.compile("(\\d+(?:,\\d+)?)(?:['’]?n?[ıiuü]n) (?:yüzde |%)(\\d+(?:,\\d+)?)(?:['’]?s?[ıiuü])?").matcher(i);
        if (y.matches()) return yazSayi(sayi(y.group(1)) * sayi(y.group(2)) / 100);
        i = i.replaceAll(" ?(artı|\\+) ?", "+").replaceAll(" ?(eksi|−|-) ?", "-").replaceAll(" ?(çarpı|kere|[x×*]) ?", "*").replaceAll(" ?(bölü|[÷/]) ?", "/");
        if (!i.matches("\\d+(,\\d+)?([-+*/]\\d+(,\\d+)?)+")) return null;
        double toplam = 0;
        for (Matcher terim = Pattern.compile("([-+]?)([\\d,*/]+)").matcher(i); terim.find(); ) {
            double d = 1;
            Matcher c = Pattern.compile("([*/]?)([\\d,]+)").matcher(terim.group(2));
            while (c.find()) {
                double n = sayi(c.group(2));
                if (c.group(1).equals("/")) {
                    if (n == 0) return "Sıfıra bölünmez";
                    d /= n;
                } else d *= n;
            }
            toplam += terim.group(1).equals("-") ? -d : d;
        }
        return yazSayi(toplam);
    }

    private static double sayi(String s) {
        return Double.parseDouble(s.replace(',', '.'));
    }

    private static String yazSayi(double d) {
        java.text.NumberFormat f = java.text.NumberFormat.getInstance(TR);
        f.setMaximumFractionDigits(4);
        return f.format(d);
    }

    private static Komut vakit(String s) {
        int sa, dk;
        Matcher g = GECE.matcher(s), k = KALA.matcher(s), v = VAKIT.matcher(s);
        if (g.find()) {
            sa = Integer.parseInt(g.group(1));
            dk = g.group(2).equals("çeyrek") ? 15 : Integer.parseInt(g.group(2));
        } else if (k.find()) {
            sa = (Integer.parseInt(k.group(1)) + 23) % 24;
            dk = 60 - (k.group(2).equals("çeyrek") ? 15 : Integer.parseInt(k.group(2)));
        } else if (v.find()) {
            sa = Integer.parseInt(v.group(1));
            dk = v.group(2) != null ? Integer.parseInt(v.group(2)) : v.group(3) != null ? 30 : 0;
        } else {
            return null;
        }
        if (sa < 12 && s.matches(".*(akşam|öğleden sonra|ikindi).*")) sa += 12;
        else if (sa <= 5 && s.contains("öğle")) sa += 12;
        else if (sa >= 8 && sa < 12 && s.contains("gece")) sa += 12;
        else if (sa == 12 && s.contains("gece")) sa = 0;
        if (sa > 23 || dk < 0 || dk > 59) return null;
        Komut c = new Komut(Tur.ALARM, "", sa, dk, 0);
        c.gunVar = s.matches(".*(yarın|pazartesi|salı|çarşamba|perşembe|cuma|cumartesi|pazar|haftaya|her gün|hafta içi|hafta sonu).*");
        return c;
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
