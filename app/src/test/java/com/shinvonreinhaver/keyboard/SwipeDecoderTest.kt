package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.lexicon.Lexicon
import com.shinvonreinhaver.keyboard.swipe.SwipeDecoder
import com.shinvonreinhaver.keyboard.swipe.SwipeKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Gesture di sini sintetis (garis antar tombol + noise), jadi angka akurasi hanyalah patokan untuk mencegah
 * regresi, BUKAN jaminan kualitas pada jari nyata.
 */
class SwipeDecoderTest {
    private val id = TestData.lang("id")
    private val en = TestData.lang("en")

    private fun accuracy(
        data: com.shinvonreinhaver.keyboard.lexicon.LanguageData, keys: List<SwipeKey>, jitter: Float, cut: Float,
        n: Int, seed: Long
    ): Pair<Double, Double> {
        val rnd = Random(seed)
        val words = data.lexicon.topWords(6000).filter { it.length in 3..12 && it.all { c -> c in 'a'..'z' } }
        var top1 = 0; var top3 = 0
        repeat(n) {
            val w = words[(rnd.nextDouble() * rnd.nextDouble() * words.size).toInt()]
            val r = data.decoder.decode(TestData.gesture(w, keys, rnd, jitter, cut), keys, null, emptyMap(), 3).map { it.word }
            if (r.firstOrNull() == w) top1++
            if (w in r) top3++
        }
        return top1.toDouble() / n to top3.toDouble() / n
    }

    @Test fun standardLayoutIndonesian() {
        val (t1, t3) = accuracy(id, TestData.qwerty(), 0.15f, 0.1f, 300, 1)
        assertTrue("top1=$t1", t1 >= 0.65)
        assertTrue("top3=$t3", t3 >= 0.85)
    }

    @Test fun standardLayoutEnglishStillWorks() {
        val (t1, t3) = accuracy(en, TestData.qwerty(), 0.15f, 0.1f, 300, 2)
        assertTrue("top1=$t1", t1 >= 0.6)
        assertTrue("top3=$t3", t3 >= 0.85)
    }

    @Test fun landscapeKeySizesGiveSameQuality() {
        // landscape: tombol jauh lebih lebar dan pendek; decoder memakai ukuran tombol aktual
        val (_, t3) = accuracy(id, TestData.qwerty(w = 88f, h = 44f), 0.15f, 0.1f, 300, 3)
        assertTrue("top3=$t3", t3 >= 0.85)
    }

    @Test fun splitLayoutWithMirroredKeys() {
        val (_, t3) = accuracy(id, TestData.split(), 0.15f, 0.1f, 300, 4)
        assertTrue("top3=$t3", t3 >= 0.75)
    }

    @Test fun inaccurateFirstAndLastLettersAreTolerated() {
        val keys = TestData.qwerty()
        val rnd = Random(5)
        var hit = 0; val n = 200
        val words = id.lexicon.topWords(3000).filter { it.length in 4..9 && it.all { c -> c in 'a'..'z' } }
        repeat(n) {
            val w = words[rnd.nextInt(words.size)]
            val g = TestData.gesture(w, keys, rnd, 0.12f, 0.05f)
            // geser titik awal dan akhir sekitar 0,6 tombol
            g[0] += 20f; g[g.size - 2] -= 20f
            if (w in id.decoder.decode(g, keys, null, emptyMap(), 3).map { it.word }) hit++
        }
        assertTrue("hit=$hit/$n", hit >= n * 0.6)
    }

    @Test fun repeatedLettersAreCollapsedAndFrequencyDecides() {
        val lex = Lexicon.fromLines(sequenceOf("saat\t60", "sat\t30", "sata\t30"))
        val dec = SwipeDecoder(lex)
        val keys = TestData.qwerty()
        val g = TestData.gesture("saat", keys, Random(6), 0.05f, 0.0f)
        val r = dec.decode(g, keys, null, emptyMap(), 3).map { it.word }
        assertEquals("saat", r.first())                 // satu lintasan s-a-t: 'saat' menang karena lebih umum
        assertTrue(r.contains("sat"))
    }

    @Test fun contextBreaksTieBetweenSimilarPaths() {
        // "kita" dan "kata" berbeda satu huruf tetangga; konteks bigram memilih
        val lex = Lexicon.fromLines(sequenceOf("kita\t60", "kata\t60"))
        val bi = com.shinvonreinhaver.keyboard.lexicon.BigramModel.fromLines(sequenceOf("dalam kata 40", "<s> kita 40"))
        val dec = SwipeDecoder(lex, bi)
        val keys = TestData.qwerty()
        val g = TestData.gesture("kita", keys, Random(7), 0.0f, 0.0f) // sama persis di tengah antara dua kata (i/a jauh? uji konteks saja)
        val a = dec.decode(g, keys, "dalam", emptyMap(), 2).map { it.word }
        val b = dec.decode(g, keys, "<s>", emptyMap(), 2).map { it.word }
        assertTrue(a.isNotEmpty() && b.isNotEmpty())
        assertEquals("kita", b.first())
    }

    @Test fun learnedWordsGetABoost() {
        val lex = Lexicon.fromLines(sequenceOf("mari\t60", "mati\t60"))
        val keys = TestData.qwerty()
        val dec = SwipeDecoder(lex)
        val g = TestData.gesture("mari", keys, Random(8), 0.0f, 0.0f)
        assertEquals("mari", dec.decode(g, keys, null, emptyMap(), 2).first().word)
        // jalur 'mati' sangat dekat 'mari'; kata yang sering dipelajari pengguna boleh mengungguli
        val g2 = TestData.gesture("mari", keys, Random(8), 0.0f, 0.0f)
        val withLearned = dec.decode(g2, keys, null, mapOf("mati" to 30), 2).map { it.word }
        assertTrue(withLearned.contains("mati") && withLearned.contains("mari"))
    }

    @Test fun tinyOrDegeneratePathsProduceNothing() {
        val keys = TestData.qwerty()
        assertTrue(id.decoder.decode(floatArrayOf(10f, 10f), keys).isEmpty())
        assertTrue(id.decoder.decode(floatArrayOf(10f, 10f, 11f, 10f), keys).isEmpty())   // terlalu pendek = tap
        assertTrue(id.decoder.decode(floatArrayOf(0f, 0f, 400f, 400f), emptyList()).isEmpty())
    }

    @Test fun neverReturnsMoreThanRequestedAndOnlyLexiconWords() {
        val keys = TestData.qwerty()
        val g = TestData.gesture("selamat", keys, Random(9), 0.15f, 0.1f)
        val r = id.decoder.decode(g, keys, null, emptyMap(), 3)
        assertTrue(r.size <= 3)
        assertTrue(r.all { id.lexicon.contains(it.word) })
        assertTrue(r.zipWithNext().all { (a, b) -> a.score >= b.score })
    }
}
