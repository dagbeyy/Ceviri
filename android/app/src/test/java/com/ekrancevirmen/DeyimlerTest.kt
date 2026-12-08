package com.ekrancevirmen

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DeyimlerTest {

    private val d by lazy { Deyimler.oku(File("src/main/assets/deyimler_en.txt").bufferedReader()) }

    @Test fun basitDeyim() {
        assertEquals("This is very easy.", d.ac("This is a piece of cake."))
        assertEquals("He died yesterday.", d.ac("He kicked the bucket yesterday."))
    }

    @Test fun cumleBasindaBuyukHarf() {
        assertEquals("Very easy!", d.ac("Piece of cake!"))
    }

    @Test fun uzunDeyimOnce() {
        assertEquals("What is this?", d.ac("What the hell is this?"))
        assertEquals("Get out of here!", d.ac("Get the hell out of here!"))
    }

    @Test fun sondaOlanlarSadeceSondaDegisir() {
        assertEquals("Wait!", d.ac("Hold on!"))
        assertEquals("Hold on to the rope.", d.ac("Hold on to the rope."))
        assertEquals("Impossible!", d.ac("No way!"))
        assertEquals("There is no way to escape.", d.ac("There is no way to escape."))
    }

    @Test fun kelimeIcindeDegismez() {
        val s = "The deadline is close, call it in."
        assertEquals(s, d.ac(s))
    }

    @Test fun kesmeIsaretiCesitleri() {
        assertEquals("You are in serious trouble!", d.ac("You’re dead meat!"))
    }
}
