package com.shinvonreinhaver.keyboard.lexicon

import com.shinvonreinhaver.keyboard.suggest.AutoCorrector
import com.shinvonreinhaver.keyboard.suggest.WordSuggester
import com.shinvonreinhaver.keyboard.swipe.SwipeDecoder

/** Semua model satu bahasa, dibangun sekali dari aset lalu dipakai saran, koreksi otomatis, dan swipe. */
class LanguageData(val lang: String, val lexicon: Lexicon, val bigrams: BigramModel) {

    /** Kata dasar harus cukup umum dan minimal 3 huruf agar bentuk turunan tidak mudah "valid" secara kebetulan. */
    private fun isRoot(r: String) = r.length >= 3 && lexicon.zipf(r) >= ROOT_MIN_ZIPF

    val suggester = WordSuggester(lexicon, bigrams)
    val corrector = AutoCorrector(
        lexicon,
        isKnownForm = if (lang == "id") { w -> IndonesianMorphology.rootOf(w, ::isRoot) != null } else { _ -> false },
        minCandidateZipf = CANDIDATE_MIN_ZIPF
    )
    val decoder = SwipeDecoder(lexicon, bigrams)

    companion object {
        const val ROOT_MIN_ZIPF = 3.5
        const val CANDIDATE_MIN_ZIPF = 4.0

        fun fromLines(lang: String, lexiconLines: Sequence<String>, bigramLines: Sequence<String>) =
            LanguageData(lang, Lexicon.fromLines(lexiconLines), BigramModel.fromLines(bigramLines))
    }
}
