# PPTX → PDF (Android)

PowerPoint sunumlarını (.pptx) **telefonda, internetsiz** PDF'e çevirir. Dosya hiçbir sunucuya gönderilmez.

- Her slayt bir PDF sayfası olur; yazılar seçilebilir/aranabilir kalır.
- Desteklenenler: tema renkleri ve yazı tipleri, asıl slayt/düzen kalıtımı, yer tutucular, madde işaretleri ve
  numaralandırma, otomatik sığdırma, 187 hazır şeklin hepsi ve özel çizimler, gradyan/resim dolgular,
  resimler (kırpma, saydamlık), gruplar, döndürme/aynalama, oklu çizgiler, tablolar (tablo stilleriyle),
  grafikler (sütun, çubuk, çizgi, alan, pasta, halka, nokta), SmartArt, gizli slaytlar.
- Calibri, Cambria, Arial, Times New Roman ve Courier New yerine **aynı harf genişliğine** sahip açık kaynak
  yazı tipleri (Carlito, Caladea, Liberation) uygulamayla gelir; satırlar PowerPoint'teki ile aynı yerden kırılır.
- Fotoğraflar JPEG olarak sıkıştırılır, PDF gereksiz büyümez.
- PDF'ler **İndirilenler/PPTX PDF** klasörüne kaydedilir (Android 10+); "Aç", "Paylaş", "Kaydet…" butonları var.
- Dosya yöneticisinde, WhatsApp'ta, Gmail'de bir .pptx'e "Paylaş" → **PPTX → PDF** de denebilir.
- Android 8.0 ve üzeri.

## Bilinen sınırlar

- Eski **.ppt** biçimi ve parolalı dosyalar açılmaz (PowerPoint'te .pptx olarak kaydedin).
- Gölge, parlama, 3B gibi efektler ve WordArt dönüşümleri çizilmez; animasyonlar ve videolar ilk kareyle kalır.
- EMF/WMF resimler (eski Office çizimleri) çizilmez.
- Grafiklerde eksen başlıkları, ikincil eksen ve birleşik grafikler basitleştirilir.
- Uygulamayla gelmeyen yazı tipleri benzerleriyle (Liberation Sans/Serif) değiştirilir.

## Yapı

- `../pptxcekirdek`: Android'e bağlı olmayan çekirdek — PPTX'i okuyup (zip + XML) çizime hazır modele
  çevirir (`PptxOkuyucu`), şekil formüllerini hesaplar (`SekilMotoru`), metni satırlara dizer (`MetinDizici`)
  ve slaytı soyut bir `Tuval`e çizer (`SlaytCizici`). Bilgisayarda test edilir.
- `pptxpdf`: Android uygulaması — `Tuval`in Canvas uygulaması (`AndroidTuval`), `PdfDocument` ile PDF üretimi
  ve küçültme (`Donusturucu`), arayüz (`MainActivity`).

## Derleme ve test

```
./gradlew :pptxcekirdek:test :pptxpdf:assembleDebug
```

APK: `pptxpdf/build/outputs/apk/debug/pptxpdf-debug.apk`. GitHub'a her gönderimde Actions da derler ve
`main` dalında "son-surum" sayfasına **PptxPdf.apk** olarak koyar.

Slaytları bilgisayarda PNG olarak görmek için: `./gradlew :pptxcekirdek:test -PresimKlasoru=/tmp/slaytlar`

## Lisanslar

- Yazı tipleri (`src/main/assets/fontlar`): SIL Open Font License 1.1 — bkz. `LISANSLAR.txt`.
- `src/main/assets/sekiller.xml`: ECMA-376 standardındaki hazır şekil tanımları (presetShapeDefinitions.xml).
