package com.shinvonreinhaver.keyboard.lexicon

/**
 * Pengenal bentuk turunan Bahasa Indonesia berbasis kaidah. Fungsinya HANYA mengenali bahwa sebuah kata
 * kemungkinan besar bentuk turunan sah dari kata dasar yang ada di kamus, supaya tidak dikoreksi otomatis.
 * Tidak dipakai untuk membuat kata baru atau menyarankan kata rekaan.
 *
 * Ditangani: partikel/klitik (-lah, -kah, -pun, -nya, -ku, -mu), akhiran (-kan, -i, -an),
 * awalan di-, ke- (hanya bersama -an), se-, ber-/be-, ter-/te-, per-, meN-, peN- (luluh k/p/t/s dipulihkan),
 * serta dua awalan bertumpuk (mis. diperbaiki, mempertahankan).
 * Tidak ditangani: reduplikasi, awalan serapan, kasus khusus seperti belajar/pelajar.
 * Keterbatasan: bentuk yang sah menurut kaidah tetapi tidak lazim (mis. "membuku") bisa dianggap valid;
 * karena hanya dipakai untuk MENAHAN koreksi, kesalahannya jatuh ke sisi aman.
 */
object IndonesianMorphology {

    private val particles = listOf("lah", "kah", "pun", "nya", "ku", "mu")
    private val suffixes = listOf("kan", "an", "i")
    private const val VOWELS = "aiueo"
    private val secondPrefixes = setOf("per", "ber", "ter", "ke", "se")

    /** Kata dasar hasil penguraian [word] yang diterima [isRoot], atau null bila tidak bisa diurai. */
    fun rootOf(word: String, isRoot: (String) -> Boolean): String? {
        val w = word.lowercase()
        if (w.length < 5 || !w.all { it in 'a'..'z' }) return null

        val bases = ArrayList<String>()
        bases += w
        var cur = listOf(w)
        repeat(2) {
            val nxt = ArrayList<String>()
            for (s in cur) for (p in particles) if (s.length - p.length >= 4 && s.endsWith(p)) nxt += s.dropLast(p.length)
            bases += nxt
            cur = nxt
        }
        for (b in bases) {
            val stems = ArrayList<Pair<String, Boolean>>()
            stems += b to false
            for (s in suffixes) if (b.length - s.length >= 4 && b.endsWith(s)) stems += b.dropLast(s.length) to true
            for ((stem, hasSuffix) in stems) {
                if ((b != w || hasSuffix) && isRoot(stem)) return stem             // kata dasar + akhiran/klitik saja
                for ((r1, p1) in stripPrefix(stem)) {
                    if (p1 == "ke" && !hasSuffix) continue
                    if (isRoot(r1)) return r1
                    for ((r2, p2) in stripPrefix(r1)) {
                        if (p2 in secondPrefixes && p2 != "ke" && isRoot(r2)) return r2
                    }
                }
            }
        }
        return null
    }

    /** Kemungkinan (batang tanpa awalan, jenis awalan) untuk [s]; hanya batang berpanjang >= 3. */
    internal fun stripPrefix(s: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        fun add(root: String, p: String) { if (root.length >= 3) out += root to p }

        if (s.startsWith("di")) add(s.substring(2), "di")
        if (s.startsWith("ke")) add(s.substring(2), "ke")
        if (s.startsWith("se")) add(s.substring(2), "se")
        if (s.startsWith("per")) add(s.substring(3), "per")

        if (s.startsWith("ber")) {
            add(s.substring(3), "ber")
            add(s.substring(2), "ber")                    // ber + r.. -> be + r.. (berenang = be + renang)
        }
        if (s.startsWith("be") && s.length > 5 && s[2] != 'r' && s[3] == 'e' && s[4] == 'r') {
            add(s.substring(2), "ber")                    // bekerja = be + kerja (suku pertama berakhir -er)
        }
        if (s.startsWith("ter")) {
            add(s.substring(3), "ter")
            add(s.substring(2), "ter")                    // ter + r.. -> te + r.. (terasa = te + rasa)
        }

        for (pre in listOf("me", "pe")) {
            if (!s.startsWith(pre)) continue
            val r = s.substring(2)
            if (r.length < 4) continue
            when {
                r.startsWith("ng") -> {
                    if (r.startsWith("nge")) add(r.substring(3), pre)                 // menge- + kata dasar satu suku
                    val rest = r.substring(2)
                    if (rest[0] in VOWELS + "gh") add(rest, pre)                      // mengambil, menggali, menghitung
                    if (rest[0] in VOWELS) add("k$rest", pre)                         // mengirim -> kirim
                }
                r.startsWith("ny") -> {
                    add(r, pre)                                                       // menyanyi
                    if (r[2] in VOWELS) add("s" + r.substring(2), pre)                // menyapu -> sapu
                }
                r.startsWith("m") -> {
                    val rest = r.substring(1)
                    if (rest[0] in "bfv") add(rest, pre)                              // membeli
                    if (rest.startsWith("per")) add(rest, pre)                        // memperbaiki
                    if (rest[0] in VOWELS) add("p$rest", pre)                         // memakai -> pakai
                    add(r, pre)                                                       // memasak (akar berawalan m)
                }
                r.startsWith("n") -> {
                    val rest = r.substring(1)
                    if (rest[0] in "dcjz") add(rest, pre)                             // mendatang
                    if (rest[0] in VOWELS) add("t$rest", pre)                         // menulis -> tulis
                    add(r, pre)                                                       // menanam (akar berawalan n)
                }
                r[0] in "lrwy" -> add(r, pre)                                         // melihat, merasa, mewarnai
            }
        }
        return out
    }
}
