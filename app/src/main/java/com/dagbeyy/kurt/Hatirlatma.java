package com.dagbeyy.kurt;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "yarın 9'da faturayı hatırlat" cümlesinden zamanı ve metni çıkarır. zaman 0 ise ne zaman olduğu söylenmemiştir. */
final class Hatirlatma {
    private static final Locale TR = new Locale("tr", "TR");
    private static final String BAS = "(?<![\\p{L}\\d])", SON = "(?![\\p{L}\\d])", EK = "(?:['’]?\\p{L}+)?";
    private static final String[] AYLAR = {"ocak", "şubat", "mart", "nisan", "mayıs", "haziran", "temmuz", "ağustos", "eylül", "ekim", "kasım", "aralık"};
    private static final String[] GUNLER = {"pazartesi", "salı", "çarşamba", "perşembe", "cumartesi", "cuma", "pazar"};
    private static final int[] GUN_NO = {Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.SATURDAY, Calendar.FRIDAY, Calendar.SUNDAY};
    private static final Pattern SURE = Pattern.compile(BAS + "(\\d+|yarım)( buçuk)? ?(saniye|dakika|dk|saat|gün|hafta) sonra" + EK + SON);
    private static final Pattern SURE_ON = Pattern.compile(BAS + "(\\d+) ?saat (?=\\d+ ?(?:dakika|dk) sonra)");
    private static final Pattern TARIH = Pattern.compile(BAS + "(\\d{1,2}) (" + String.join("|", AYLAR) + ")" + EK + SON);
    private static final Pattern GECE = Pattern.compile(BAS + "(?:saat )?(\\d{1,2})(?:['’]?y?[ıiuü])? (çeyrek|\\d{1,2}) geç\\p{L}*");
    private static final Pattern KALA = Pattern.compile(BAS + "(?:saat )?(\\d{1,2})(?:['’ ]?y?[ae])? (çeyrek|\\d{1,2}) (?:kala|var)" + SON);
    private static final Pattern VAKIT = Pattern.compile(BAS + "(saat )?(\\d{1,2})(?:[:.](\\d{2})| (\\d{2})(?=[ '’]*(?:[dt][ae]|y?[ae])" + SON + ")|( buçu[kğ]))?([ '’]*(?:[dt][ae]|y?[ae]))?" + SON);

    long zaman;
    boolean herGun, saatVarsayildi;
    String metin = "";

    /** s: küçük harfli, sayıları rakama çevrilmiş cümle. */
    static Hatirlatma coz(String s, long simdi) {
        Hatirlatma h = new Hatirlatma();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(simdi);
        boolean gunVar = false, saatVar = false, goreli = false;

        Matcher m = SURE_ON.matcher(s);
        if (m.find()) {
            c.add(Calendar.HOUR_OF_DAY, Integer.parseInt(m.group(1)));
            s = m.replaceFirst("");
        }
        m = SURE.matcher(s);
        if (m.find()) {
            String birim = m.group(3);
            double n = (m.group(1).equals("yarım") ? 0.5 : Integer.parseInt(m.group(1))) + (m.group(2) != null ? 0.5 : 0);
            if (birim.equals("gün") || birim.equals("hafta")) {
                c.add(Calendar.DAY_OF_MONTH, (int) Math.round(n * (birim.equals("hafta") ? 7 : 1)));
                gunVar = true;
            } else {
                c.add(Calendar.SECOND, (int) (n * (birim.equals("saniye") ? 1 : birim.equals("saat") ? 3600 : 60)));
                goreli = true;
            }
            s = sil(s, m);
        }

        if (s.matches(".*" + BAS + "her (gün|sabah|akşam|gece)" + SON + ".*")) {
            h.herGun = true;
            s = s.replaceFirst(BAS + "her gün" + SON, " ").replaceFirst(BAS + "her (?=sabah|akşam|gece)", " ");
        }
        m = TARIH.matcher(s);
        if (m.find()) {
            int ay = 0;
            while (!AYLAR[ay].equals(m.group(2))) ay++;
            int gun = Integer.parseInt(m.group(1)), bugun = c.get(Calendar.MONTH) * 100 + c.get(Calendar.DAY_OF_MONTH);
            if (gun >= 1 && gun <= 31) {
                c.set(Calendar.DAY_OF_MONTH, 1);
                if (ay * 100 + gun < bugun) c.add(Calendar.YEAR, 1);
                c.set(Calendar.MONTH, ay);
                c.set(Calendar.DAY_OF_MONTH, Math.min(gun, c.getActualMaximum(Calendar.DAY_OF_MONTH)));
                gunVar = true;
                s = sil(s, m);
            }
        }
        Object[][] sozler = {{"öbür gün|yarından sonra", 2}, {"yarın", 1}, {"bugün|bu(?= akşam| gece| sabah)", 0}, {"haftaya", 7}};
        for (Object[] z : sozler) {
            m = Pattern.compile(BAS + "(?:" + z[0] + ")(?:ki)?" + SON).matcher(s);
            if (!gunVar && m.find()) {
                // "haftaya salı": gelecek haftanın salısı aşağıda bulunur
                c.add(Calendar.DAY_OF_MONTH, (Integer) z[1]);
                gunVar = true;
                s = sil(s, m);
                if ((Integer) z[1] == 7) {
                    int g = gunBul(s);
                    if (g >= 0) {
                        while (c.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) c.add(Calendar.DAY_OF_MONTH, -1);
                        while (c.get(Calendar.DAY_OF_WEEK) != GUN_NO[g]) c.add(Calendar.DAY_OF_MONTH, 1);
                        s = gunSil(s, g);
                    }
                }
            }
        }
        boolean haftaGunu = false;
        int g = gunVar ? -1 : gunBul(s);
        if (g >= 0) {
            while (c.get(Calendar.DAY_OF_WEEK) != GUN_NO[g]) c.add(Calendar.DAY_OF_MONTH, 1);
            gunVar = haftaGunu = true;
            s = gunSil(s, g);
        }

        int sa = -1, dk = 0;
        if (!goreli) {
            Matcher ge = GECE.matcher(s), ka = KALA.matcher(s), v = VAKIT.matcher(s);
            if (ge.find()) {
                sa = Integer.parseInt(ge.group(1));
                dk = dakika(ge.group(2));
                s = sil(s, ge);
            } else if (ka.find()) {
                sa = (Integer.parseInt(ka.group(1)) + 23) % 24;
                dk = 60 - dakika(ka.group(2));
                s = sil(s, ka);
            } else while (v.find()) {
                // "2 ekmek" saat değildir: "saat", ek, dakika ya da buçuk aranır
                if (v.group(1) == null && v.group(3) == null && v.group(4) == null && v.group(5) == null && v.group(6) == null) continue;
                sa = Integer.parseInt(v.group(2));
                dk = v.group(3) != null ? Integer.parseInt(v.group(3)) : v.group(4) != null ? Integer.parseInt(v.group(4)) : v.group(5) != null ? 30 : 0;
                s = sil(s, v);
                break;
            }
            if (sa > 23 || dk < 0 || dk > 59) sa = -1;
        }
        String vakit = "";
        m = Pattern.compile(BAS + "(sabah|öğleden sonra|öğleden önce|öğlen|öğleyin|öğle|ikindi|akşam|gece)(?:leyin|a|e|ı|i)?" + SON).matcher(s);
        if (!goreli && m.find()) {
            vakit = m.group(1);
            s = sil(s, m);
        }
        if (sa >= 0) {
            saatVar = true;
            boolean belirsiz = vakit.isEmpty() && sa >= 1 && sa <= 11;
            if (sa < 12 && (vakit.equals("akşam") || vakit.equals("ikindi") || vakit.equals("öğleden sonra"))) sa += 12;
            else if (sa <= 5 && vakit.startsWith("öğle") && !vakit.endsWith("önce")) sa += 12;
            else if (vakit.equals("gece") && sa >= 8 && sa < 12) sa += 12;
            else if (vakit.equals("gece") && sa == 12) sa = 0;
            else if (belirsiz && (gunVar || h.herGun) && sa <= 6) sa += 12;        // "yarın 3'te" öğleden sonradır
            else if (belirsiz && !gunVar && !h.herGun) {                         // sıradaki 9: sabahki geçtiyse akşamki
                saatKur(c, sa, dk);
                if (c.getTimeInMillis() <= simdi) sa += 12;
            }
        } else if (!goreli && (gunVar || !vakit.isEmpty() || h.herGun)) {
            sa = vakit.equals("akşam") ? 20 : vakit.equals("gece") ? 22 : vakit.equals("ikindi") || vakit.equals("öğleden sonra") ? 15 : vakit.startsWith("öğle") ? 12 : 9;
            h.saatVarsayildi = true;
            saatVar = true;
        }
        if (saatVar) {
            saatKur(c, sa, dk);
            if (c.getTimeInMillis() <= simdi) c.add(Calendar.DAY_OF_MONTH, haftaGunu ? 7 : 1);
        }
        if (goreli || saatVar) h.zaman = c.getTimeInMillis();

        // Geriye kalan, hatırlatılacak şeydir.
        boolean diye = s.matches(".*" + BAS + "diye" + SON + ".*");
        s = s.replaceAll(BAS + "(?:hatırlat\\p{L}*|bana|beni|lütfen|diye|ekle|kur|oluştur|için|saat)" + SON, " ").replaceAll("^[\\s,;:'’]+|[\\s,;:'’]+$", "").replaceAll("\\s+", " ");
        if (!s.isEmpty()) {
            boolean ek = !diye && s.matches(".*[ıiuü]$");
            h.metin = s.substring(0, 1).toUpperCase(TR) + s.substring(1) + (ek ? " unutma" : "");
        }
        return h;
    }

    private static int dakika(String s) {
        return s.equals("çeyrek") ? 15 : Integer.parseInt(s);
    }

    private static void saatKur(Calendar c, int sa, int dk) {
        c.set(Calendar.HOUR_OF_DAY, sa);
        c.set(Calendar.MINUTE, dk);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
    }

    private static int gunBul(String s) {
        for (int i = 0; i < GUNLER.length; i++) if (gun(i).matcher(s).find()) return i;
        return -1;
    }

    private static Pattern gun(int i) {
        return Pattern.compile(BAS + GUNLER[i] + "(?:ye|ya|a|yı|yi|sı)?(?: gün[üe]+)?" + SON);
    }

    private static String gunSil(String s, int i) {
        return gun(i).matcher(s).replaceFirst(" ");
    }

    private static String sil(String s, Matcher m) {
        return s.substring(0, m.start()) + " " + s.substring(m.end());
    }
}
