"""
Ekran Çevirmen
--------------
Kısayola bas -> ekranda bir alan seç -> içindeki yazı okunur (OCR) -> çevrilir
-> çeviri seçtiğin alanın hemen yanında küçük bir pencerede çıkar.

Varsayılan kısayol: Ctrl+Shift+T
"""

import ctypes
import platform
import queue
import threading
import tkinter as tk
from tkinter import ttk

import mss
import pytesseract
from deep_translator import GoogleTranslator
from PIL import Image, ImageOps
from pynput import keyboard

# ---------------------------------------------------------------- Ayarlar
KISAYOL = "<ctrl>+<shift>+t"

# Windows'ta Tesseract PATH'te değilse yolunu buraya yaz:
# pytesseract.pytesseract.tesseract_cmd = r"C:\Program Files\Tesseract-OCR\tesseract.exe"

# OCR dilleri (Tesseract dil paketleri kurulu olmalı)
OCR_DILLERI = {
    "İngilizce": "eng",
    "Türkçe": "tur",
    "Almanca": "deu",
    "Fransızca": "fra",
    "İspanyolca": "spa",
    "Rusça": "rus",
    "Japonca": "jpn",
    "Korece": "kor",
    "Çince (Basit)": "chi_sim",
}

HEDEF_DILLER = {
    "Türkçe": "tr",
    "İngilizce": "en",
    "Almanca": "de",
    "Fransızca": "fr",
    "İspanyolca": "es",
    "Rusça": "ru",
    "Japonca": "ja",
    "Arapça": "ar",
}

# Windows'ta yüksek DPI ekranlarda koordinatlar kaymasın
if platform.system() == "Windows":
    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(2)
    except Exception:
        try:
            ctypes.windll.user32.SetProcessDPIAware()
        except Exception:
            pass


# ---------------------------------------------------------------- OCR + Çeviri
def goruntu_hazirla(img: Image.Image) -> Image.Image:
    """Tesseract'ın daha iyi okuması için: gri ton, büyütme, kontrast."""
    img = img.convert("L")
    w, h = img.size
    if h < 400:  # küçük yazıları büyüt
        olcek = 2 if h > 100 else 3
        img = img.resize((w * olcek, h * olcek), Image.LANCZOS)
    # Koyu arka plan + açık yazı ise ters çevir (oyunlar, dark mode)
    ortalama = sum(img.getdata()) / (img.width * img.height)
    if ortalama < 110:
        img = ImageOps.invert(img)
    return ImageOps.autocontrast(img)


def yazi_oku(img: Image.Image, dil_kodu: str) -> str:
    metin = pytesseract.image_to_string(goruntu_hazirla(img), lang=dil_kodu, config="--psm 6")
    # Satır sonlarında bölünmüş cümleleri birleştir, paragrafları koru
    paragraflar = [" ".join(p.split()) for p in metin.split("\n\n")]
    return "\n\n".join(p for p in paragraflar if p)


def cevir(metin: str, hedef: str) -> str:
    if not metin.strip():
        return ""
    return GoogleTranslator(source="auto", target=hedef).translate(metin[:4900])


def ekran_goruntusu(x1, y1, x2, y2) -> Image.Image:
    with mss.mss() as sct:
        shot = sct.grab({"left": x1, "top": y1, "width": x2 - x1, "height": y2 - y1})
        return Image.frombytes("RGB", shot.size, shot.bgra, "raw", "BGRX")


# ---------------------------------------------------------------- Alan seçici
class AlanSecici:
    """Tüm ekranı (tüm monitörleri) kaplayan yarı saydam katman; fareyle dikdörtgen çizilir."""

    def __init__(self, root, bitince):
        self.bitince = bitince
        with mss.mss() as sct:
            m = sct.monitors[0]  # tüm monitörlerin birleşimi
        self.ox, self.oy = m["left"], m["top"]

        self.win = tk.Toplevel(root)
        self.win.overrideredirect(True)
        self.win.geometry(f"{m['width']}x{m['height']}+{m['left']}+{m['top']}")
        self.win.attributes("-topmost", True)
        self.win.attributes("-alpha", 0.3)
        self.win.configure(bg="black", cursor="crosshair")

        self.canvas = tk.Canvas(self.win, bg="black", highlightthickness=0)
        self.canvas.pack(fill="both", expand=True)
        self.canvas.create_text(
            m["width"] // 2, 40, fill="white", font=("Segoe UI", 16, "bold"),
            text="Çevrilecek alanı sürükleyerek seç  •  Esc: iptal",
        )

        self.bas = None
        self.rect = None
        self.canvas.bind("<ButtonPress-1>", self._basla)
        self.canvas.bind("<B1-Motion>", self._surukle)
        self.canvas.bind("<ButtonRelease-1>", self._birak)
        self.win.bind("<Escape>", lambda e: self._kapat(None))
        self.win.after(50, self._odaklan)

    def _odaklan(self):
        self.win.lift()
        self.win.focus_force()
        self.win.grab_set()

    def _basla(self, e):
        self.bas = (e.x, e.y)
        self.rect = self.canvas.create_rectangle(e.x, e.y, e.x, e.y, outline="#00e5ff", width=2, fill="white")

    def _surukle(self, e):
        if self.rect:
            self.canvas.coords(self.rect, self.bas[0], self.bas[1], e.x, e.y)

    def _birak(self, e):
        if not self.bas:
            return
        x1, x2 = sorted((self.bas[0], e.x))
        y1, y2 = sorted((self.bas[1], e.y))
        if x2 - x1 < 8 or y2 - y1 < 8:
            self._kapat(None)
            return
        self._kapat((x1 + self.ox, y1 + self.oy, x2 + self.ox, y2 + self.oy))

    def _kapat(self, alan):
        self.win.grab_release()
        self.win.destroy()
        self.bitince(alan)


# ---------------------------------------------------------------- Sonuç penceresi
class SonucPenceresi:
    def __init__(self, root, alan):
        x1, y1, x2, y2 = alan
        self.win = tk.Toplevel(root)
        self.win.title("Çeviri")
        self.win.attributes("-topmost", True)
        self.win.configure(bg="#1e1e2e")

        genislik = max(360, min(640, x2 - x1))
        ekran_h = self.win.winfo_screenheight()
        # Seçilen alanın altına koy, yer yoksa üstüne
        y = y2 + 10 if y2 + 260 < ekran_h else max(0, y1 - 270)
        self.win.geometry(f"{genislik}x250+{x1}+{y}")

        self.durum = tk.Label(self.win, text="Okunuyor…", fg="#a6adc8", bg="#1e1e2e",
                              font=("Segoe UI", 9), anchor="w")
        self.durum.pack(fill="x", padx=10, pady=(8, 0))

        self.metin = tk.Text(self.win, wrap="word", bg="#1e1e2e", fg="#cdd6f4", bd=0,
                             font=("Segoe UI", 12), padx=10, pady=6, insertbackground="white")
        self.metin.pack(fill="both", expand=True)
        self.metin.tag_configure("orijinal", foreground="#7f849c", font=("Segoe UI", 9))

        alt = tk.Frame(self.win, bg="#1e1e2e")
        alt.pack(fill="x", padx=8, pady=6)
        ttk.Button(alt, text="Kopyala", command=self._kopyala).pack(side="left")
        ttk.Button(alt, text="Kapat (Esc)", command=self.win.destroy).pack(side="right")
        self.win.bind("<Escape>", lambda e: self.win.destroy())
        self.ceviri = ""

    def goster(self, orijinal, ceviri, hata=None):
        if not self.win.winfo_exists():
            return
        self.metin.delete("1.0", "end")
        if hata:
            self.durum.config(text="Hata")
            self.metin.insert("end", hata)
            return
        if not orijinal:
            self.durum.config(text="Yazı bulunamadı")
            self.metin.insert("end", "Seçilen alanda okunabilir yazı yok. Kaynak dili doğru seçtin mi?")
            return
        self.ceviri = ceviri
        self.durum.config(text="Çeviri")
        self.metin.insert("end", ceviri + "\n\n")
        self.metin.insert("end", orijinal, "orijinal")
        self.win.focus_force()

    def _kopyala(self):
        self.win.clipboard_clear()
        self.win.clipboard_append(self.ceviri)
        self.durum.config(text="Kopyalandı ✓")


# ---------------------------------------------------------------- Ana uygulama
class Uygulama:
    def __init__(self):
        self.root = tk.Tk()
        self.root.title("Ekran Çevirmen")
        self.root.geometry("320x190")
        self.root.resizable(False, False)
        self.istekler = queue.Queue()
        self.mesgul = False

        pad = {"padx": 12, "pady": 4}
        ttk.Label(self.root, text="Kaynak dil (OCR):").pack(anchor="w", **pad)
        self.kaynak = ttk.Combobox(self.root, values=list(OCR_DILLERI), state="readonly")
        self.kaynak.set("İngilizce")
        self.kaynak.pack(fill="x", padx=12)

        ttk.Label(self.root, text="Hedef dil:").pack(anchor="w", **pad)
        self.hedef = ttk.Combobox(self.root, values=list(HEDEF_DILLER), state="readonly")
        self.hedef.set("Türkçe")
        self.hedef.pack(fill="x", padx=12)

        ttk.Button(self.root, text="Alan seç ve çevir", command=self.alan_sec).pack(fill="x", padx=12, pady=10)
        ttk.Label(self.root, text="Kısayol: Ctrl + Shift + T", foreground="gray").pack()

        # Global kısayol ayrı thread'de çalışır; Tk'ya kuyruk üzerinden haber verir
        self.dinleyici = keyboard.GlobalHotKeys({KISAYOL: lambda: self.istekler.put("sec")})
        self.dinleyici.daemon = True
        self.dinleyici.start()
        self.root.after(100, self._kuyrugu_kontrol)

    def _kuyrugu_kontrol(self):
        try:
            while True:
                if self.istekler.get_nowait() == "sec":
                    self.alan_sec()
        except queue.Empty:
            pass
        self.root.after(100, self._kuyrugu_kontrol)

    def alan_sec(self):
        if self.mesgul:
            return
        self.mesgul = True
        AlanSecici(self.root, self._alan_secildi)

    def _alan_secildi(self, alan):
        self.mesgul = False
        if not alan:
            return
        # Seçim katmanı ekrandan tamamen kalksın diye kısa bekle, sonra görüntü al
        self.root.after(120, lambda: self._isle(alan))

    def _isle(self, alan):
        img = ekran_goruntusu(*alan)
        pencere = SonucPenceresi(self.root, alan)
        ocr_dil = OCR_DILLERI[self.kaynak.get()]
        hedef = HEDEF_DILLER[self.hedef.get()]

        def calis():
            try:
                orijinal = yazi_oku(img, ocr_dil)
                ceviri = cevir(orijinal, hedef)
                self.root.after(0, lambda: pencere.goster(orijinal, ceviri))
            except pytesseract.TesseractNotFoundError:
                msg = "Tesseract bulunamadı. README'deki kurulum adımlarına bak."
                self.root.after(0, lambda: pencere.goster("", "", hata=msg))
            except Exception as ex:
                msg = f"{type(ex).__name__}: {ex}"
                self.root.after(0, lambda: pencere.goster("", "", hata=msg))

        threading.Thread(target=calis, daemon=True).start()

    def calistir(self):
        self.root.mainloop()


if __name__ == "__main__":
    Uygulama().calistir()
