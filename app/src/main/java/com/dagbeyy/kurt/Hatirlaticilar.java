package com.dagbeyy.kurt;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Hatırlatıcıları telefonda saklar, vakti gelince bildirir. Kurt ekranda değilken de çalışır. */
public final class Hatirlaticilar extends BroadcastReceiver {
    static final class Oge {
        int no;
        long zaman;
        String metin;
        boolean herGun;
    }

    private static final String CAL = "com.dagbeyy.kurt.CAL", ERTELE = "com.dagbeyy.kurt.ERTELE", YAPTIM = "com.dagbeyy.kurt.HATIRLATMA_YAPILDI", KANAL = "hatirlatma";

    static List<Oge> liste(Context c) {
        List<Oge> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(depo(c).getString("liste", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Oge o = new Oge();
                o.no = j.getInt("no");
                o.zaman = j.getLong("zaman");
                o.metin = j.getString("metin");
                o.herGun = j.optBoolean("herGun");
                l.add(o);
            }
        } catch (JSONException bozuk) {
            return new ArrayList<>();
        }
        l.sort((x, y) -> Long.compare(x.zaman, y.zaman));
        return l;
    }

    static void ekle(Context c, long zaman, String metin, boolean herGun) {
        Oge o = new Oge();
        o.no = depo(c).getInt("sayac", 100) + 1;
        o.zaman = zaman;
        o.metin = metin;
        o.herGun = herGun;
        List<Oge> l = liste(c);
        l.add(o);
        depo(c).edit().putInt("sayac", o.no).apply();
        yaz(c, l);
        kur(c, o);
    }

    static void sil(Context c, int no) {
        List<Oge> l = liste(c);
        l.removeIf(o -> o.no == no);
        yaz(c, l);
        c.getSystemService(AlarmManager.class).cancel(calan(c, no));
    }

    static String ne(long zaman, boolean herGun) {
        Locale tr = new Locale("tr", "TR");
        Calendar b = Calendar.getInstance(), z = Calendar.getInstance();
        z.setTimeInMillis(zaman);
        String saat = new SimpleDateFormat("HH:mm", tr).format(new Date(zaman));
        if (herGun) return "her gün " + saat;
        if (ayniGun(b, z)) return "bugün " + saat;
        b.add(Calendar.DAY_OF_MONTH, 1);
        if (ayniGun(b, z)) return "yarın " + saat;
        return new SimpleDateFormat("d MMMM EEEE HH:mm", tr).format(new Date(zaman));
    }

    private static boolean ayniGun(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private static SharedPreferences depo(Context c) {
        return c.getSharedPreferences("hatirlatma", Context.MODE_PRIVATE);
    }

    private static void yaz(Context c, List<Oge> l) {
        JSONArray a = new JSONArray();
        try {
            for (Oge o : l) a.put(new JSONObject().put("no", o.no).put("zaman", o.zaman).put("metin", o.metin).put("herGun", o.herGun));
        } catch (JSONException olmaz) {
            throw new IllegalStateException(olmaz);
        }
        depo(c).edit().putString("liste", a.toString()).commit();
    }

    private static PendingIntent calan(Context c, int no) {
        return PendingIntent.getBroadcast(c, no, new Intent(c, Hatirlaticilar.class).setAction(CAL).putExtra("no", no),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void kur(Context c, Oge o) {
        AlarmManager a = c.getSystemService(AlarmManager.class);
        PendingIntent p = calan(c, o.no);
        if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms()) {
            PendingIntent ac = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            a.setAlarmClock(new AlarmManager.AlarmClockInfo(o.zaman, ac), p);
        } else {
            a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, o.zaman, p);
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        String is = i.getAction();
        if (CAL.equals(is)) {
            cal(c, i.getIntExtra("no", 0));
        } else if (ERTELE.equals(is)) {
            c.getSystemService(NotificationManager.class).cancel(i.getIntExtra("no", 0));
            ekle(c, System.currentTimeMillis() + 10 * 60_000L, i.getStringExtra("metin"), false);
        } else if (YAPTIM.equals(is)) {
            c.getSystemService(NotificationManager.class).cancel(i.getIntExtra("no", 0));
            kurdaSoyle(c, KurtServisi.YAPTIM, "soz", Seviye.ekle(c, Seviye.HATIRLATMA));
        } else {   // telefon yeniden açıldı, saat değişti ya da uygulama güncellendi
            for (Oge o : liste(c)) kur(c, o);
        }
    }

    private static void cal(Context c, int no) {
        Oge o = null;
        for (Oge x : liste(c)) if (x.no == no) o = x;
        if (o == null) return;
        if (o.zaman > System.currentTimeMillis() + 60_000L) {   // saat geri alınmış
            kur(c, o);
            return;
        }
        List<Oge> l = liste(c);
        l.removeIf(x -> x.no == no);
        if (o.herGun) {
            Calendar s = Calendar.getInstance();
            s.setTimeInMillis(o.zaman);
            while (s.getTimeInMillis() <= System.currentTimeMillis()) s.add(Calendar.DAY_OF_MONTH, 1);
            Oge y = new Oge();
            y.no = no;
            y.metin = o.metin;
            y.herGun = true;
            y.zaman = s.getTimeInMillis();
            l.add(y);
            kur(c, y);
        }
        yaz(c, l);

        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel k = new NotificationChannel(KANAL, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH);
        k.enableVibration(true);
        m.createNotificationChannel(k);
        PendingIntent ertele = PendingIntent.getBroadcast(c, no, new Intent(c, Hatirlaticilar.class).setAction(ERTELE).putExtra("no", no).putExtra("metin", o.metin),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent yaptim = PendingIntent.getBroadcast(c, no, new Intent(c, Hatirlaticilar.class).setAction(YAPTIM).putExtra("no", no),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        m.notify(no, new Notification.Builder(c, KANAL)
                .setSmallIcon(R.drawable.ic_bildirim)
                .setContentTitle(o.metin)
                .setContentText("Kurt hatırlatıyor")
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(new Notification.Action.Builder(null, "Yaptım", yaptim).build())
                .addAction(new Notification.Action.Builder(null, "10 dakika ertele", ertele).build())
                .build());
        kurdaSoyle(c, KurtServisi.HATIRLAT, "metin", o.metin);
    }

    private static void kurdaSoyle(Context c, String is, String ad, String deger) {
        if (!KurtServisi.calisiyor) return;
        try {
            c.startService(new Intent(c, KurtServisi.class).setAction(is).putExtra(ad, deger));
        } catch (IllegalStateException arkaplanda) {
            // Kurt konuşamadı, bildirim yine de yerinde.
        }
    }
}
