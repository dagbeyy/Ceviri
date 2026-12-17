# Ekran Çevirmen

> Bu depoda ayrıca bir Android **PPTX → PDF** çevirici var: [android/pptxpdf](android/pptxpdf/README.md)

Ekranda bir alan seç → yazıyı okusun (OCR) → çevirsin → çeviriyi alanın yanında göstersin.
Oyun, video altyazısı, resim içindeki yazı, kopyalanamayan metinler için birebir.

## Kurulum

1. **Python 3.9+** kur.
2. **Tesseract OCR** kur:
   - Windows: https://github.com/UB-Mannheim/tesseract/wiki — kurarken "Additional language data" kısmından istediğin dilleri (Türkçe, Japonca vs.) işaretle.
     PATH'e eklemediysen `ekran_cevirmen.py` içindeki `tesseract_cmd` satırının yorumunu kaldır.
   - macOS: `brew install tesseract tesseract-lang`
   - Linux: `sudo apt install tesseract-ocr tesseract-ocr-tur tesseract-ocr-eng`
3. Paketler:
   ```
   pip install -r requirements.txt
   ```

## Kullanım

```
python ekran_cevirmen.py
```

- **Ctrl + Shift + T** (ya da penceredeki buton) → fareyle alanı sürükle → çeviri çıkar.
- Kaynak dil = ekrandaki yazının dili (OCR için gerekli), hedef dil = çeviri dili.
- Çeviri penceresinde **Kopyala** ve **Esc** ile kapatma var.

## Notlar
- Çeviri Google Translate üzerinden (deep-translator), API anahtarı gerekmez, internet lazım.
- macOS'ta Terminal/Python'a *Ekran Kaydı* ve *Erişilebilirlik* izni vermen gerekir.
- Linux'ta global kısayol X11'de çalışır; Wayland'da butonu kullan.
