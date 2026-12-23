package com.dagbeyy.kurt;

import android.Manifest;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.ContactsContract;
import android.speech.tts.TextToSpeech;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Kurdun asistan tarafı: telefondaki işleri yapar, soruları Claude'a götürür, cevabı okur. */
final class Asistan {
    interface Agiz { void soyle(String soz, boolean bekle); }

    private static final Locale TR = new Locale("tr", "TR");
    private static final String CLAUDE = "com.anthropic.claude";
    private static final String MODEL = "claude-haiku-5-5";

    private final Context ctx;
    private final Agiz agiz;
    private final SharedPreferences kayit;
    private final Handler el = new Handler(Looper.getMainLooper());
    private final ExecutorService isci = Executors.newSingleThreadExecutor();
    private final List<String[]> gecmis = new ArrayList<>();   // {rol, metin}, yalnızca bellekte
    private TextToSpeech ses;
    private boolean sesHazir, kapandi;
    private int sira;
    private Intent aranacak;
    private final Runnable arama = () -> {
        if (!ac(aranacak)) cevap("Aramayı başlatamadım.");
    };

    Asistan(Context ctx, Agiz agiz) {
        this.ctx = ctx;
        this.agiz = agiz;
        kayit = ctx.getSharedPreferences("kurt", Context.MODE_PRIVATE);
        ses = new TextToSpeech(ctx, durum -> el.post(() -> {
            if (kapandi || ses == null || durum != TextToSpeech.SUCCESS) return;
            sesHazir = ses.setLanguage(TR) >= TextToSpeech.LANG_AVAILABLE;
            ses.setPitch(1.25f);
        }));
    }

    void sus() {
        el.removeCallbacks(arama);
        if (sesHazir) ses.stop();
    }

    void kapat() {
        kapandi = true;
        isci.shutdownNow();
        if (ses != null) ses.shutdown();
        ses = null;
        sesHazir = false;
    }

    void cevap(String soz) {
        agiz.soyle(soz, false);
        if (sesHazir && kayit.getBoolean("sesli", true)) ses.speak(soz, TextToSpeech.QUEUE_FLUSH, null, "kurt");
    }

    void sor(String soru) {
        sus();
        sira++;
        Komut k = Komut.coz(soru);
        switch (k.tur) {
            case SAAT: cevap("Saat " + bicim("HH:mm")); break;
            case TARIH: cevap("Bugün " + bicim("d MMMM EEEE")); break;
            case PIL:
                cevap("Pil yüzde " + ctx.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY));
                break;
            case SAYAC:
                if (ac(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, k.saniye).putExtra(AlarmClock.EXTRA_SKIP_UI, true)))
                    cevap(sure(k.saniye) + " için sayaç başlatıyorum.");
                else cevap("Saat uygulamasını açamadım.");
                break;
            case ALARM:
                // Doğrudan kurulur. Gün söylendiyse saat uygulaması açılır, çünkü günü yalnızca kullanıcı seçebilir.
                if (ac(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, k.saat).putExtra(AlarmClock.EXTRA_MINUTES, k.dakika).putExtra(AlarmClock.EXTRA_SKIP_UI, !k.gunVar)))
                    cevap(String.format(TR, k.gunVar ? "%02d:%02d alarmını açtım. Günü ben seçemiyorum, sen seç." : "Alarmı %02d:%02d için kuruyorum.", k.saat, k.dakika));
                else cevap("Saat uygulamasını açamadım.");
                break;
            case ALARM_EKSIK: cevap("Saat kaça kurayım? Çift dokunup \"yedi buçuğa alarm kur\" de."); break;
            case SAYAC_EKSIK: cevap("Kaç dakika? Çift dokunup \"10 dakika sayaç kur\" de."); break;
            case ALARMLAR:
                cevap(ac(new Intent(AlarmClock.ACTION_SHOW_ALARMS)) ? "Saat uygulamasını açtım, oradan değiştirebilirsin." : "Saat uygulamasını açamadım.");
                break;
            case FENER_AC: fener(true); break;
            case FENER_KAPAT: fener(false); break;
            case NOT_AL: notEkle(k.metin); break;
            case NOT_OKU:
                String n = kayit.getString("notlar", "");
                cevap(n.isEmpty() ? "Hiç notun yok." : "Notların:\n" + n);
                break;
            case NOT_SIL:
                kayit.edit().remove("notlar").apply();
                cevap("Notları sildim.");
                break;
            case ARA:
                webAra(k.metin);
                break;
            case HATIRLAT: hatirlat(k.metin); break;
            case HATIRLATMALAR:
                List<Hatirlaticilar.Oge> l = Hatirlaticilar.liste(ctx);
                StringBuilder b = new StringBuilder(l.isEmpty() ? "Hiç hatırlatman yok." : "");
                for (int i = 0; i < Math.min(5, l.size()); i++)
                    b.append(i > 0 ? "\n" : "").append(Hatirlaticilar.ne(l.get(i).zaman, l.get(i).herGun)).append(": ").append(l.get(i).metin);
                if (l.size() > 5) b.append("\nve ").append(l.size() - 5).append(" tane daha");
                cevap(b.toString());
                break;
            case HATIRLATMA_SIL:
                List<Hatirlaticilar.Oge> h = Hatirlaticilar.liste(ctx);
                if (h.isEmpty()) {
                    cevap("Silecek hatırlatma yok.");
                } else if (k.metin.equals("hepsi")) {
                    for (Hatirlaticilar.Oge o : h) Hatirlaticilar.sil(ctx, o.no);
                    cevap(h.size() + " hatırlatmayı sildim.");
                } else {
                    Hatirlaticilar.Oge son = h.get(0);
                    for (Hatirlaticilar.Oge o : h) if (o.no > son.no) son = o;
                    Hatirlaticilar.sil(ctx, son.no);
                    cevap("Sildim: " + son.metin);
                }
                break;
            case KISI: kisiAra(k.metin); break;
            case SEVIYE:
                int[] sv = Seviye.durum(ctx);
                cevap("Seviye " + sv[0] + ". Sonrakine " + (sv[2] - sv[1]) + " deneyim kaldı.");
                break;
            case HESAP: cevap(k.metin); break;
            case SES:
                AudioManager a = ctx.getSystemService(AudioManager.class);
                int yon = k.metin.equals("+") ? AudioManager.ADJUST_RAISE : k.metin.equals("-") ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_MUTE;
                for (int i = 0; i < (yon == AudioManager.ADJUST_MUTE ? 1 : 2); i++) a.adjustStreamVolume(AudioManager.STREAM_MUSIC, yon, AudioManager.FLAG_SHOW_UI);
                agiz.soyle("Tamam!", false);
                break;
            case MUZIK:
                int tus = k.metin.equals("dur") ? KeyEvent.KEYCODE_MEDIA_PAUSE : k.metin.equals("cal") ? KeyEvent.KEYCODE_MEDIA_PLAY
                        : k.metin.equals("ileri") ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS;
                AudioManager m = ctx.getSystemService(AudioManager.class);
                m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, tus));
                m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, tus));
                agiz.soyle("Tamam!", false);
                break;
            case HAVA: hava(k.metin, k.gunVar); break;
            case BILGI:
                if (anahtar().isEmpty()) bilgi(k.metin, soru);
                else claude(soru);
                break;
            case UYGULAMA:
                Intent u = uygulama(k.metin);
                if (u != null && ac(u)) agiz.soyle("Açıyorum!", false);
                else claude(soru);
                break;
            default: claude(soru);
        }
    }

    private String bicim(String kalip) {
        return new SimpleDateFormat(kalip, TR).format(new Date());
    }

    private static String sure(int sn) {
        String s = (sn >= 3600 ? sn / 3600 + " saat " : "") + (sn % 3600 >= 60 ? sn % 3600 / 60 + " dakika " : "") + (sn % 60 > 0 ? sn % 60 + " saniye" : "");
        return s.trim();
    }

    private boolean ac(Intent i) {
        try {
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException yok) {
            return false;
        }
    }

    private void fener(boolean acik) {
        CameraManager k = ctx.getSystemService(CameraManager.class);
        try {
            for (String id : k.getCameraIdList()) {
                if (Boolean.TRUE.equals(k.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    k.setTorchMode(id, acik);
                    cevap(acik ? "Fener açık." : "Fener kapalı.");
                    return;
                }
            }
            cevap("Bu telefonda fener bulamadım.");
        } catch (CameraAccessException | IllegalArgumentException hata) {
            cevap("Fenere ulaşamadım, kamera kullanımda olabilir.");
        }
    }

    private void notEkle(String metin) {
        String eski = kayit.getString("notlar", "");
        String[] satir = eski.isEmpty() ? new String[0] : eski.split("\n");
        if (satir.length >= 20) {
            cevap("Not defterim dolu. \"Notları sil\" dersen yer açarım.");
            return;
        }
        kayit.edit().putString("notlar", (eski.isEmpty() ? "" : eski + "\n") + "• " + metin.replace('\n', ' ')).apply();
        cevap("Not aldım: " + metin);
    }

    private Intent uygulama(String ad) {
        PackageManager pm = ctx.getPackageManager();
        String aranan = Komut.sade(ad);
        if (aranan.length() < 2) return null;
        ResolveInfo en = null;
        int puan = 0;
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String e = Komut.sade(r.loadLabel(pm).toString());
            int p = e.equals(aranan) ? 3 : e.startsWith(aranan) ? 2 : aranan.length() >= 4 && e.contains(aranan) ? 1 : 0;
            if (p > puan) { puan = p; en = r; }
        }
        return en == null ? null : pm.getLaunchIntentForPackage(en.activityInfo.packageName);
    }

    private void hatirlat(String s) {
        Hatirlatma h = Hatirlatma.coz(s, System.currentTimeMillis());
        if (h.zaman == 0) {
            cevap("Ne zaman hatırlatayım? \"Yarın 9'da faturayı hatırlat\" gibi söyle.");
            return;
        }
        String metin = h.metin.isEmpty() ? "Vakit geldi!" : h.metin;
        Hatirlaticilar.ekle(ctx, h.zaman, metin, h.herGun);
        String soz = "Tamam, " + Hatirlaticilar.ne(h.zaman, h.herGun) + ": " + metin;
        if (!ctx.getSystemService(NotificationManager.class).areNotificationsEnabled()) soz += ". Bildirim iznim kapalı, açmazsan kaçırabilirsin.";
        cevap(soz);
    }

    // ARAMA

    private void kisiAra(String soylenen) {
        String rakam = soylenen.replaceFirst("['’]\\p{L}+$", "").replaceAll("[\\s()-]", "");
        if (rakam.matches("\\+?\\d{3,15}")) {
            // Söylenen numara yanlış duyulmuş olabilir: arama tuşuna kullanıcı basar.
            if (ac(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", rakam, null)))) agiz.soyle("Numara doğruysa ara tuşuna bas.", false);
            else cevap("Telefon uygulamasını açamadım.");
            return;
        }
        String sade = soylenen.replaceFirst("['’]\\p{L}+$", "");
        List<String> adlar = new ArrayList<>();
        adlar.add(Komut.sade(sade));
        boolean ekli = !sade.equals(soylenen);
        if (!ekli && sade.matches("(?iu).*[ıiuü]$")) {
            ekli = true;
            if (sade.matches("(?iu).*[aeıioöuü]y[ıiuü]$")) adlar.add(Komut.sade(sade.substring(0, sade.length() - 2)));
            adlar.add(Komut.sade(sade.substring(0, sade.length() - 1)));
        }
        String sonAd = adlar.get(adlar.size() - 1);
        if (sonAd.endsWith("m") && sonAd.length() > 3) adlar.add(sonAd.substring(0, sonAd.length() - 1));   // "annem" -> "anne"

        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            if (!ekli || sade.split(" ").length > 3) {
                webAra(soylenen);
                return;
            }
            ac(new Intent(ctx, MainActivity.class).putExtra("izin", true));
            cevap("Önce rehber iznini ver, sonra tekrar söyle.");
            return;
        }
        for (String ad : adlar) {
            Map<String, String[]> bulunan = rehber(ad);   // kişi no -> {ad, numara}
            if (bulunan.isEmpty()) continue;
            if (bulunan.size() > 1) {
                StringBuilder b = new StringBuilder("Hangisi? ");
                int n = 0;
                for (String[] k : bulunan.values()) if (n++ < 4) b.append(n > 1 ? ", " : "").append(k[0]);
                cevap(b + ". Tam adıyla söyle.");
                return;
            }
            String[] k = bulunan.values().iterator().next();
            Uri u = Uri.fromParts("tel", k[1], null);
            if (ctx.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                if (ac(new Intent(Intent.ACTION_DIAL, u))) agiz.soyle(k[0] + " hazır, ara tuşuna bas.", false);
                return;
            }
            aranacak = new Intent(Intent.ACTION_CALL, u);
            cevap(k[0] + " aranıyor. Vazgeçmek için balona dokun.");
            el.postDelayed(arama, 4000);
            return;
        }
        if (!sade.equals(soylenen) || ekli && !sade.contains(" ")) cevap("Rehberde " + sade + " diye birini bulamadım.");
        else webAra(soylenen);
    }

    /** Tam ad eşleşmesi varsa yalnızca onlar, yoksa bir kelimesi bu adla başlayanlar. */
    private Map<String, String[]> rehber(String ad) {
        Map<String, String[]> tam = new LinkedHashMap<>(), kismi = new LinkedHashMap<>();
        Map<String, Integer> puanlar = new HashMap<>();
        if (ad.length() < 2) return tam;
        String[] sutun = {ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY};
        try (Cursor c = ctx.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, sutun, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String isim = c.getString(1), no = c.getString(2);
                if (isim == null || no == null) continue;
                boolean esit = Komut.sade(isim).equals(ad), icinde = false;
                String[] kelime = isim.trim().split("\\s+");
                for (int i = 0; i < kelime.length && !icinde; i++) {
                    String birikim = "";
                    for (int j = i; j < kelime.length && !icinde; j++) icinde = (birikim += Komut.sade(kelime[j])).equals(ad);
                }
                if (!esit && !icinde) continue;
                String id = c.getString(0);
                int puan = c.getInt(4) != 0 ? 2 : c.getInt(3) == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE ? 1 : 0;
                Integer eski = puanlar.get(id);
                if (eski != null && eski >= puan) continue;
                puanlar.put(id, puan);
                (esit ? tam : kismi).put(id, new String[]{isim, no});
            }
        } catch (RuntimeException hata) {
            return new LinkedHashMap<>();
        }
        return tam.isEmpty() ? kismi : tam;
    }

    private void webAra(String metin) {
        if (ac(new Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", metin))) agiz.soyle("Arıyorum: " + metin, false);
        else cevap("Arama yapacak uygulama bulamadım.");
    }

    // İNTERNETTEN ÜCRETSİZ BİLGİ

    private interface Is { String yap() throws IOException, JSONException; }

    /** İşi arka planda yapar. Sonuç null ise yedek çalışır. */
    private void arkada(Is is, Runnable yedek) {
        agiz.soyle("Bakıyorum…", true);
        int benim = sira;
        isci.execute(() -> {
            String s;
            try {
                s = is.yap();
            } catch (IOException e) {
                s = "İnternete ulaşamadım.";
            } catch (JSONException e) {
                s = null;
            }
            String sonuc = s;
            el.post(() -> {
                if (kapandi || benim != sira) return;
                if (sonuc == null) yedek.run();
                else cevap(sonuc);
            });
        });
    }

    private static JSONObject getir(String adres) throws IOException, JSONException {
        HttpURLConnection c = (HttpURLConnection) new URL(adres).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "KurtAsistan/1.0 (https://github.com/dagbeyy/Ceviri)");
            if (c.getResponseCode() != 200) throw new IOException("kod " + c.getResponseCode());
            return new JSONObject(oku(c.getInputStream()));
        } finally {
            c.disconnect();
        }
    }

    private static String kodla(String s) throws IOException {
        return URLEncoder.encode(s, "UTF-8");
    }

    private void hava(String soylenen, boolean yarin) {
        String yer = soylenen.isEmpty() ? kayit.getString("sehir", "") : soylenen;
        if (yer.isEmpty()) {
            cevap("Hangi şehir? \"Ankara'da hava nasıl\" de, sonra aklımda tutarım.");
            return;
        }
        arkada(() -> {
            JSONObject sehir = sehirBul(yer);
            String kisa = yer.replaceFirst("[dt][ae]$", "");   // "ankarada" -> "ankara"
            if (sehir == null && !kisa.equals(yer)) sehir = sehirBul(kisa);
            if (sehir == null) return yer + " diye bir yer bulamadım.";
            String ad = sehir.getString("name");
            kayit.edit().putString("sehir", ad).apply();
            JSONObject v = getir("https://api.open-meteo.com/v1/forecast?latitude=" + sehir.getDouble("latitude") + "&longitude=" + sehir.getDouble("longitude")
                    + "&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=2");
            JSONObject g = v.getJSONObject("daily");
            int n = yarin ? 1 : 0;
            String aralik = "en düşük " + g.getJSONArray("temperature_2m_min").getLong(n) + ", en yüksek " + g.getJSONArray("temperature_2m_max").getLong(n) + " derece";
            String yagis = ", yağış ihtimali yüzde " + g.getJSONArray("precipitation_probability_max").optInt(n) + ".";
            if (yarin) return ad + " yarın " + gok(g.getJSONArray("weather_code").getInt(1)) + ", " + aralik + yagis;
            JSONObject s = v.getJSONObject("current");
            return ad + " şu an " + Math.round(s.getDouble("temperature_2m")) + " derece, " + gok(s.getInt("weather_code")) + ". Bugün " + aralik + yagis;
        }, () -> cevap("Hava durumunu okuyamadım."));
    }

    private static JSONObject sehirBul(String ad) throws IOException, JSONException {
        JSONArray l = getir("https://geocoding-api.open-meteo.com/v1/search?count=1&language=tr&name=" + kodla(ad)).optJSONArray("results");
        return l == null || l.length() == 0 ? null : l.getJSONObject(0);
    }

    private static String gok(int k) {
        return k == 0 ? "açık" : k <= 2 ? "az bulutlu" : k == 3 ? "kapalı" : k <= 48 ? "sisli" : k <= 57 ? "çiseli" : k <= 67 ? "yağmurlu"
                : k <= 77 ? "karlı" : k <= 82 ? "sağanak yağışlı" : k <= 86 ? "kar sağanaklı" : "gök gürültülü";
    }

    private void bilgi(String konu, String soru) {
        arkada(() -> {
            JSONObject q = getir("https://tr.wikipedia.org/w/api.php?action=query&format=json&generator=search&gsrlimit=1&prop=extracts&exintro=1&explaintext=1&exsentences=2&gsrsearch="
                    + kodla(konu)).optJSONObject("query");
            if (q == null) return null;
            JSONObject sayfalar = q.getJSONObject("pages");
            String m = sayfalar.getJSONObject(sayfalar.keys().next()).optString("extract").replaceAll("\\s+", " ").trim();
            if (m.length() < 20) return null;
            return "Vikipedi'ye göre: " + (m.length() > 420 ? m.substring(0, m.lastIndexOf(' ', 420)) + "…" : m);
        }, () -> claude(soru));
    }

    // CLAUDE

    private String anahtar() {
        return ctx.getSharedPreferences("gizli", Context.MODE_PRIVATE).getString("anahtar", "");
    }

    private void claude(String soru) {
        String anahtar = anahtar();
        if (anahtar.isEmpty()) uygulamayaGotur(soru);
        else dogrudanSor(soru, anahtar);
    }

    /** Anahtar yoksa soru, planı zaten kapsayan Claude uygulamasına yazılı olarak taşınır. */
    private void uygulamayaGotur(String soru) {
        Intent paylas = new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(CLAUDE).putExtra(Intent.EXTRA_TEXT, soru);
        if (ac(paylas)) {
            agiz.soyle("Claude'a götürdüm!", false);
            return;
        }
        Intent uyg = ctx.getPackageManager().getLaunchIntentForPackage(CLAUDE);
        if (uyg == null) {
            cevap("Claude uygulamasını bulamadım.");
            return;
        }
        ctx.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Soru", soru));
        if (ac(uyg)) agiz.soyle("Soruyu kopyaladım, Claude'a yapıştır.", false);
    }

    private void dogrudanSor(String soru, String anahtar) {
        agiz.soyle("Düşünüyorum…", true);
        int benim = sira;
        gecmis.add(new String[]{"user", soru});
        while (gecmis.size() > 9) { gecmis.remove(0); gecmis.remove(0); }
        List<String[]> kopya = new ArrayList<>(gecmis);
        isci.execute(() -> {
            String metin = null, hata = null;
            try {
                metin = istek(kopya, anahtar);
                if (metin.isEmpty()) hata = "Buna cevap veremedim.";
            } catch (Sorun s) {
                hata = s.getMessage();
            } catch (IOException e) {
                hata = "İnternete ulaşamadım.";
            } catch (JSONException e) {
                hata = "Cevabı anlayamadım.";
            }
            String m = metin, h = hata;
            el.post(() -> {
                if (kapandi) return;
                if (h == null) gecmis.add(new String[]{"assistant", m});
                else gecmis.clear();
                if (benim == sira) cevap(h == null ? m : h);
            });
        });
    }

    private static final class Sorun extends Exception {
        Sorun(String m) { super(m); }
    }

    private String istek(List<String[]> sozler, String anahtar) throws IOException, JSONException, Sorun {
        JSONArray m = new JSONArray();
        for (String[] s : sozler) {
            // İptal edilen sorulardan sonra roller art arda aynı kalabilir: birleştir.
            JSONObject son = m.length() > 0 ? m.getJSONObject(m.length() - 1) : null;
            if (son != null && son.getString("role").equals(s[0])) son.put("content", son.getString("content") + "\n" + s[1]);
            else m.put(new JSONObject().put("role", s[0]).put("content", s[1]));
        }
        String sistem = "Sen telefonun kenarında duran sevimli bir kurtsun ve kişisel asistansın. Cevapların bir baloncukta görünür ve sesli okunur: "
                + "en fazla 3 kısa cümle, düz metin, liste ve emoji yok. Kullanıcının dilinde cevap ver. İnternete bakamazsın: haber, fiyat, hava gibi değişen "
                + "şeylerde bunu söyle. Mesaj atamaz, arama yapamaz ve ayar değiştiremezsin; yapmış gibi davranma. Birinin tehlikede olduğunu anlarsan önce 112'yi aramasını söyle. "
                + "Sorulursa: cevaplarını Claude adlı yapay zekâ yazar. Şu an: " + bicim("d MMMM yyyy EEEE HH:mm") + ".";
        byte[] govde = new JSONObject().put("model", MODEL).put("max_tokens", 600).put("system", sistem).put("messages", m)
                .toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(45000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json");
            c.setRequestProperty("anthropic-version", "2023-06-01");
            c.setRequestProperty("x-api-key", anahtar);
            try (OutputStream o = c.getOutputStream()) { o.write(govde); }
            int kod = c.getResponseCode();
            if (kod == 401 || kod == 403) throw new Sorun("API anahtarı kabul edilmedi. Kurt uygulamasından kontrol et.");
            if (kod == 429) throw new Sorun("Sınıra takıldık, biraz sonra tekrar sor.");
            if (kod == 400 || kod == 402) throw new Sorun("İstek kabul edilmedi. API bakiyen bitmiş olabilir.");
            if (kod != 200) throw new Sorun("Claude şu an cevap veremiyor (" + kod + ").");
            JSONArray parca = new JSONObject(oku(c.getInputStream())).getJSONArray("content");
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < parca.length(); i++)
                if ("text".equals(parca.getJSONObject(i).optString("type"))) b.append(parca.getJSONObject(i).getString("text"));
            return b.toString().trim();
        } finally {
            c.disconnect();
        }
    }

    private static String oku(InputStream g) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] t = new byte[8192];
        for (int n; (n = g.read(t)) > 0; ) b.write(t, 0, n);
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }
}
