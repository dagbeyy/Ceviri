package com.dagbeyy.kurt;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;

import java.util.ArrayList;

/** Görünmez ekran: telefonun kendi ses tanıma penceresini açar ve duyulanı kurda iletir. */
public final class SesActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) return;
        Intent dinle = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Kurt seni dinliyor");
        try {
            startActivityForResult(dinle, 1);
        } catch (ActivityNotFoundException yok) {
            bitir(null, "Telefonda ses tanıma bulamadım. Google uygulaması kapalı olabilir.");
        }
    }

    @Override protected void onActivityResult(int istek, int sonuc, Intent veri) {
        super.onActivityResult(istek, sonuc, veri);
        ArrayList<String> s = veri == null ? null : veri.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (sonuc == RESULT_OK && s != null && !s.isEmpty()) bitir(s.get(0), null);
        else bitir(null, "Duyamadım, tekrar çift dokun.");
    }

    private void bitir(String soru, String hata) {
        if (KurtServisi.calisiyor)
            startService(new Intent(this, KurtServisi.class).setAction(KurtServisi.SORU).putExtra("soru", soru).putExtra("hata", hata));
        finish();
        overridePendingTransition(0, 0);
    }
}
