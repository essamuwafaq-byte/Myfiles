package com.yegorkapomidorka.headswap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicLatinTest {

    @Test
    fun streetsFromBaghdad() {
        assertEquals("Saha Mislun", ArabicLatin.latinize("ساحة ميسلون"))
        assertEquals("Shar al-Jam", ArabicLatin.latinize("شارع الجامع"))
        assertEquals("Baghdad", ArabicLatin.latinize("بغداد"))
    }

    @Test
    fun digitsAndMixedText() {
        assertEquals("Shar 14 Ramdan", ArabicLatin.latinize("شارع ١٤ رمضان"))
        assertEquals("Lana Del Rey - Baghdad", ArabicLatin.latinize("Lana Del Rey - بغداد"))
    }

    @Test
    fun nonArabicUntouched() {
        for (s in listOf("Crazy For You", "ул. Октябрьская", "长安街", "")) {
            assertFalse(ArabicLatin.hasArabic(s))
            assertEquals(s, ArabicLatin.latinize(s))
        }
    }

    @Test
    fun outputIsAscii() {
        val r = ArabicLatin.latinize("طريق المطار الدولي، بغداد")
        assertTrue(r, r.all { it.code < 128 })
    }
}
