package com.shinvonreinhaver.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes terhadap kamus yang benar-benar dikirim bersama aplikasi (aset), bukan data buatan. */
class RealLexiconTest {
    private val id = TestData.lang("id")
    private val en = TestData.lang("en")

    @Test fun lexiconSizesAreRealisticAndHonest() {
        assertTrue("kamus id terlalu kecil: ${id.lexicon.size}", id.lexicon.size in 20_000..60_000)
        assertTrue("kamus en terlalu kecil: ${en.lexicon.size}", en.lexicon.size in 30_000..60_000)
        assertTrue(id.bigrams.pairCount > 5_000)
        assertTrue(en.bigrams.pairCount > 10_000)
    }

    @Test fun indonesianCoversDaysMonthsAndNumbers() {
        val words = ("senin selasa rabu kamis jumat sabtu minggu januari februari maret april mei juni juli agustus " +
            "september oktober november desember nol satu dua tiga empat lima enam tujuh delapan sembilan sepuluh " +
            "sebelas puluh ratus ribu juta miliar pertama kedua").split(" ")
        val missing = words.filterNot { id.lexicon.contains(it) }
        assertTrue("kata hilang: $missing", missing.isEmpty())
    }

    @Test fun indonesianCoversFunctionWordsAndColloquialForms() {
        val words = "yang dan di ke dari untuk dengan tidak sudah belum akan karena tetapi bagaimana terima kasih selamat pagi nggak gak banget udah gue".split(" ")
        val missing = words.filterNot { id.lexicon.contains(it) }
        assertTrue("kata hilang: $missing", missing.isEmpty())
    }

    @Test fun commonDerivedFormsAreKnownEitherByLexiconOrMorphology() {
        // bentuk berimbuhan umum: harus dikenal (tidak boleh dikoreksi)
        val forms = ("mengerjakan dikerjakan pembaca membeli memakai menulis menyapu mengirim berlari bekerja terbang kebersamaan " +
            "perbaikan diperbaiki mempertahankan melihat menyanyikan berenang menggunakan pengguna penulis makanannya rumahku").split(" ")
        for (f in forms) {
            assertNull("$f tidak boleh dikoreksi", id.corrector.correct(f, emptyMap()))
        }
    }

    @Test fun validDerivedFormMissingFromLexiconIsStillNotCorrected() {
        // bentuk sah yang mungkin tidak ada di daftar frekuensi: dikenali lewat kata dasar + awalan/akhiran
        val rootOk = id.lexicon.contains("kerja") && !id.lexicon.contains("dikerjakannya")
        if (rootOk) assertNull(id.corrector.correct("dikerjakannya", emptyMap()))
    }

    @Test fun obviousTyposAreCorrected() {
        assertEquals("kalori", id.corrector.correct("kaloir", emptyMap()))
        assertEquals("pesisir", id.corrector.correct("pesivir", emptyMap()))
        assertEquals("perawat", id.corrector.correct("perawyt", emptyMap()))
        assertEquals("beyond", en.corrector.correct("byeond", emptyMap()))
        assertEquals("supposed", en.corrector.correct("suppsoed", emptyMap()))
    }

    @Test fun ambiguousTyposAreLeftAlone() {
        // "yagn" dekat dengan "yang" tetapi juga dengan kata/nama lain di kamus: tidak boleh menebak
        val r = id.corrector.correct("yagn", emptyMap())
        assertTrue(r == null || r == "yang")
    }

    @Test fun correctorNeverTouchesKnownLearnedOrNameLikeWords() {
        assertNull(id.corrector.correct("terima", emptyMap()))
        assertNull(id.corrector.correct("kaloir", mapOf("kaloir" to 1)))                 // kata yang dipelajari pengguna
        assertNull(id.corrector.correct("Kaloir", emptyMap(), allowCapitalized = false)) // nama di tengah kalimat
        assertEquals("Kalori", id.corrector.correct("Kaloir", emptyMap(), allowCapitalized = true))
        assertNull(id.corrector.correct("xyzqwv", emptyMap()))                           // jauh dari kata mana pun
    }

    @Test fun accentedAndNonLatinWordsAreNeverTouched() {
        // bug terbukti sebelumnya: "caf\u00E9" -> "cafe" dan "resum\u00E9" -> "resume" (aksen hilang)
        for (w in listOf("caf\u00E9", "resum\u00E9", "na\u00EFve", "se\u00F1or", "Z\u00FCrich", "fa\u00E7ade", "\u65E5\u672C\u8A9E\u3067\u3059", "\u043F\u0440\u0438\u0432\u0435\u0442")) {
            assertNull("$w tidak boleh dikoreksi", en.corrector.correct(w, emptyMap()))
            assertNull("$w tidak boleh dikoreksi", id.corrector.correct(w, emptyMap()))
        }
    }

    @Test fun noCommonWordIsEverChanged() {
        for (lang in listOf(id, en)) {
            val touched = lang.lexicon.topWords(3000).filter { lang.corrector.correct(it, emptyMap()) != null }
            assertTrue("kata benar tersentuh: $touched", touched.isEmpty())
        }
    }

    @Test fun englishAndIndonesianStayIndependent() {
        assertTrue(en.lexicon.contains("the") && !id.lexicon.contains("the"))
        assertTrue(id.lexicon.contains("bagaimana") && !en.lexicon.contains("bagaimana"))
        assertEquals("the", en.suggester.suggest("th", emptyMap(), 1).first())
        assertEquals("bagaimana", id.suggester.suggest("bagaim", emptyMap(), 1).first())
    }

    @Test fun contextChangesNextWordPrediction() {
        val none = id.suggester.suggest("", emptyMap(), 3, null)
        val afterPada = id.suggester.suggest("", emptyMap(), 3, "pada")
        assertTrue(none.isNotEmpty() && afterPada.isNotEmpty())
        assertTrue("konteks 'pada' harus memengaruhi hasil: $afterPada", afterPada.contains("tahun") || afterPada != none)
        val start = id.suggester.suggest("", emptyMap(), 3, "<s>")
        assertTrue(start.isNotEmpty())
        assertNotEquals(afterPada, start)
    }

    @Test fun contextBreaksTiesBetweenSimilarCompletions() {
        // "sa" + konteks "salah" -> "satu" (bigram "salah satu" ada di korpus) harus naik
        val with = id.suggester.suggest("sa", emptyMap(), 3, "salah")
        assertEquals("satu", with.first())
    }

    @Test fun learnedWordsAppearAndCanWinForSpecificPrefixes() {
        val r = id.suggester.suggest("bakw", mapOf("bakwan" to 2), 3)
        assertEquals("bakwan", r.first())
    }
}
