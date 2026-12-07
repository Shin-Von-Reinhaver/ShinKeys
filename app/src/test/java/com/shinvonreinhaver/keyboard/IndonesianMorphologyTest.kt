package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.lexicon.IndonesianMorphology
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IndonesianMorphologyTest {
    private val roots = setOf(
        "kerja", "baca", "beli", "pakai", "tulis", "sapu", "kirim", "lari", "terbang", "bersama", "baik",
        "tahan", "lihat", "nyanyi", "renang", "guna", "makan", "rumah", "ambil", "datang", "rasa", "hitung", "buku"
    )
    private fun root(w: String) = IndonesianMorphology.rootOf(w) { it in roots }

    @Test fun prefixesWithNasalAssimilation() {
        assertEquals("kerja", root("mengerjakan"))   // meng + (k)erja + kan
        assertEquals("baca", root("pembaca"))
        assertEquals("beli", root("membeli"))
        assertEquals("pakai", root("memakai"))       // mem + (p)akai
        assertEquals("tulis", root("menulis"))       // men + (t)ulis
        assertEquals("sapu", root("menyapu"))        // meny + (s)apu
        assertEquals("kirim", root("mengirim"))
        assertEquals("ambil", root("mengambil"))
        assertEquals("datang", root("mendatang"))
        assertEquals("lihat", root("melihat"))
        assertEquals("hitung", root("menghitung"))
    }

    @Test fun otherPrefixesAndCircumfixes() {
        assertEquals("lari", root("berlari"))
        assertEquals("kerja", root("bekerja"))
        assertEquals("renang", root("berenang"))
        assertEquals("rasa", root("terasa"))
        assertEquals("bersama", root("kebersamaan"))
        assertEquals("tulis", root("penulis"))
    }

    @Test fun stackedPrefixes() {
        assertEquals("baik", root("diperbaiki"))
        assertEquals("tahan", root("mempertahankan"))
    }

    @Test fun enclitics() {
        assertEquals("makan", root("makanannya"))
        assertEquals("rumah", root("rumahku"))
        assertEquals("buku", root("bukunya"))
    }

    @Test fun doesNotInventForms() {
        assertNull(root("xyzabc"))
        assertNull(root("mengxyzkan"))
        assertNull(root("berqwert"))
        assertNull(root("dibcdfg"))
    }

    @Test fun keWithoutAnIsNotAccepted() {
        assertNull(root("kebaca"))
    }

    @Test fun nonLettersAndShortWordsAreRejected() {
        assertNull(root("di-baca"))
        assertNull(root("dibaca1"))
        assertNull(root("dian"))
    }
}
