# Kurt

Ekranın kenarında, diğer uygulamaların üstünde duran küçük bir kurt (Android 8 ve üstü).

- Dokun: sev, acıktıysa besle. Çift dokun: sesle sor. Basılı tut: Claude uygulamasını aç. Sürükle: yerini değiştir.
- Saat, tarih, pil, sayaç, alarm, fener, uygulama açma, not, hesap, ses, müzik ve Google araması telefonda yapılır (`Komut.java`).
- Hatırlatmaları kendi tutar (`Hatirlaticilar.java`), telefon yeniden açılınca yeniden kurar. "Annemi ara" deyince rehberden bulup arar.
- Besledikçe, sevdikçe, komut verdikçe ve hatırlatmalara "Yaptım" dedikçe deneyim kazanır; seviye atladıkça eşya açılır (`Seviye.java`).
- Bildirim panelindeki Kurt düğmesi kurdu çağırır ya da gönderir (`KurtKaresi.java`).
- "Hey Barkan" deyince gelir (isteğe bağlı): sherpa-onnx ile telefonda, internetsiz ve yalnızca ekran açıkken dinler (`Dinleyen.java`).
- Hava durumu Open-Meteo'dan, "kimdir / nedir" cevapları Vikipedi'den gelir.
- Diğer sorular Claude uygulamasına taşınır. İsteğe bağlı API anahtarı girilirse cevap balonda çıkar; anahtar yalnızca telefonda durur.
- 4 saatte bir acıkır, 23.00 ile 07.00 arasında uyur. Ekran kapanınca durur. Ekranı okumaz.

`kurt` dalına her gönderimde GitHub Actions APK'yı derler ve `kurt-apk` sürümüne koyar.
