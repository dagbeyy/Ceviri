# Ekran Çevirmen (Android)

Herhangi bir uygulamada (oyun, Instagram, manga, video) ekrandaki yazıyı **canlı** olarak okur,
çevirir ve çeviriyi orijinal yazının **tam üstüne** yazar.

- Yazı okuma ve çeviri **telefonda** yapılır (Google ML Kit). Dil paketi bir kez indikten sonra internet gerekmez.
- Ekranın kenarında yüzen bir balon var:
  - **Dokun:** canlı çeviri aç/kapat (mavi = açık)
  - **Sürükle:** taşı
  - **Uzun bas:** uygulamayı kapat
- **Kaydırınca çeviriler yazıyla birlikte kayar.** Ekran durunca yeni gelen yazılar taranır.
  Sabit başlık ve alt menüdeki çeviriler yerinde kalır.
- Çeviri kutuları orijinal arka plan renginde çizilir, sayfanın bir parçası gibi durur.
- Ekran değişmediği sürece tekrar taramaz, pil dostu.
- Okunabilen diller: Latin alfabeli diller (İngilizce, Almanca, Fransızca…), Japonca, Korece, Çince, Hintçe.
  Hedef: Türkçe, İngilizce, Rusça, Arapça ve daha fazlası.
- Android 8.0 ve üzeri gerekir.

## APK'yı derleme

1. [Android Studio](https://developer.android.com/studio) kur.
2. `android` klasörünü Android Studio ile aç (*Open*), senkronizasyonun bitmesini bekle.
3. Menü: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. APK: `app/build/outputs/apk/debug/app-debug.apk`

Komut satırından: `./gradlew assembleDebug` (Android SDK kurulu ve `ANDROID_HOME` tanımlı olmalı).

## Telefona kurma

APK'yı telefona at, aç ve "Bilinmeyen kaynaklardan yüklemeye izin ver"i onayla.
Ya da USB hata ayıklama açıkken: `adb install app-debug.apk`

## İlk çalıştırma

1. Ekrandaki yazının dilini ve çeviri dilini seç, **Canlı çeviriyi başlat**'a bas.
2. "Diğer uygulamaların üzerinde göster" iznini ver, geri gel, tekrar bas.
3. Ekran paylaşımında **Tüm ekran**'ı seç (tek uygulama seçersen koordinatlar kayabilir).
4. Çevirmek istediğin uygulamayı aç.

### Tam opak kutular (önerilen)
Android 12+ normal katmanları %80 opaklıkla sınırlıyor, alttaki yazı hafifçe görünür.
Uygulamadaki **Erişilebilirlik ayarlarını aç** butonuna bas → *Ekran Çevirmen – opak çeviri katmanı* → Aç.
Gri görünüyorsa: Ayarlar → Uygulamalar → Ekran Çevirmen → ⋮ → *Kısıtlı ayarlara izin ver*.
Bu servis ekrandaki içeriği okumaz, sadece kutuları opak çizmek için kullanılır.

## Bilinen sınırlar

- Taranırken çeviri katmanı ~0.1 sn kaybolur (temiz görüntü almak için). Kaydırma sırasında tarama
  yapılmaz, sadece ekran durunca; ama video gibi yerinde değişen ekranlarda hafif yanıp sönme olur.
- Sadece dikey kaydırma takip edilir; yatay kayan alanlarda (karuseller) çeviri, ekran durunca yenilenir.
- Kiril (Rusça) ve Arap alfabesi **okunamaz** (ML Kit desteklemiyor), ama bu dillere çevrilebilir.
