package com.ekrancevirmen

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class YazimDuzelticiTest {

    private val d by lazy {
        YazimDuzeltici.oku(File("src/main/assets/sozluk_en.txt").bufferedReader())
    }

    @Test fun mangaFontuHatalari() {
        assertEquals("THIS", d.duzelt("THLS"))
        assertEquals("FIGHTING", d.duzelt("FCHTTNG"))
        assertEquals("ATTENTION", d.duzelt("ATTTONTTON"))
    }

    @Test fun ekrandakiCumle() {
        assertEquals(
            "ATTENTION, PLAYERS! THIS IS A WARNING! STOP FIGHTING IMMEDIATELY!",
            d.noktalama(d.duzelt("ATTTONTTON, PLAYERS / THLS IS A WARNING! STOP FCHTTNG IMMEDIATELY!")),
        )
    }

    @Test fun dogruKelimelereDokunulmaz() {
        val s = "Is that what matters right now?! I don't think so, it's fine."
        assertEquals(s, d.duzelt(s))
    }

    @Test fun rakamlaraVeKisaKelimelereDokunulmaz() {
        assertEquals("Level 42 HP 300", d.duzelt("Level 42 HP 300"))
    }

    @Test fun eminOlunanOkumadaSadeceKucukDuzeltme() {
        assertEquals("THIS", d.duzelt("THLS", supheli = false))
        // Uzak düzeltme emin olunan okumada yapılmaz (özel isim olabilir)
        assertEquals("ATTTONTTON", d.duzelt("ATTTONTTON", supheli = false))
    }

    @Test fun ozelIsimlerVeKisaltmalarBozulmaz() {
        val s = "NARUTO AND SASUKE, LUFFY! DONT GO, HP IS LOW"
        assertEquals(s, d.duzelt(s))
    }

    @Test fun normalYaziyaCesurDuzeltmeYapilmaz() {
        val s = "How much does it pay? Why should we? It's not even theft, is it?"
        assertEquals(s, d.noktalama(d.duzelt(s)))
        // Küçük harfli el yazısında / gerçek eğik çizgi kalır, kısa kelimeye dokunulmaz
        assertEquals("Pa/", d.noktalama(d.duzelt("Pa/")))
        assertEquals("Ho much", d.duzelt("Ho much"))
    }

    @Test fun elYazisiKarisikliklari() {
        assertEquals("Why should we?", d.duzelt("Whu should we?"))
        assertEquals("It's not even theft, is it?", d.duzelt("It's not evev thert, is it?"))
    }

    @Test fun fVePKarisikligi() {
        assertEquals("FRONT", d.duzelt("PRONT"))
    }

    @Test fun oVeDKarisikligi() {
        assertEquals("KID IN FRONT OF YOU", d.duzelt("KIO IN FRONT OF YOU"))
    }

    @Test fun wVeJKarisikligi() {
        assertEquals("A FEW CONSTELLATIONS", d.duzelt("A FEJ CONSTELLATIONS"))
        assertEquals("A FEW CONSTELLATIONS", d.duzelt("A FEJ CONSTELLATIONS", supheli = false))
    }

    @Test fun kisaKelimedeGercekHarfDegismez() {
        assertEquals("FUCK", d.duzelt("FUCK"))
        assertEquals("FLUX", d.duzelt("FLUX"))
    }

    @Test fun buyukKucukHarfKorunur() {
        assertEquals("This", d.duzelt("Thls"))
        assertEquals("this", d.duzelt("thls"))
    }
}
