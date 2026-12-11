package com.shinvonreinhaver.keyboard.swipe

/**
 * "Smart key-hit detection": bila sentuhan jatuh di perbatasan dua huruf, pilih huruf yang masih bisa
 * melanjutkan kata menurut kamus. Murni (tanpa Android) supaya bisa dites.
 */
object SmartHit {
    class Candidate(val letter: Char, val distance: Float)

    /**
     * Huruf terdekat dipakai, kecuali bila huruf itu tidak bisa melanjutkan kata ([canContinue] false) sedangkan
     * huruf tetangga yang jaraknya selisih paling banyak [tolerance] dari yang terdekat bisa.
     */
    fun pick(candidates: List<Candidate>, tolerance: Float, canContinue: (Char) -> Boolean): Char? {
        if (candidates.isEmpty()) return null
        val sorted = candidates.sortedBy { it.distance }
        val nearest = sorted[0]
        if (canContinue(nearest.letter)) return nearest.letter
        val better = sorted.drop(1).firstOrNull { it.distance - nearest.distance <= tolerance && canContinue(it.letter) }
        return (better ?: nearest).letter
    }
}
