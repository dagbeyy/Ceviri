# İsimleri karıştırma: hata kayıtları okunaklı kalsın
-dontobfuscate
# Kendi kodumuz (manifest'teki sınıflar zaten korunur, yine de garanti olsun)
-keep class com.ekrancevirmen.** { *; }
