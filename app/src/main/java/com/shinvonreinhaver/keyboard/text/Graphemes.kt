package com.shinvonreinhaver.keyboard.text

/**
 * Panjang (dalam satuan UTF-16) yang harus dihapus oleh satu kali tekan Hapus, mengikuti perilaku bawaan Android:
 *  - urutan emoji dihapus utuh: ZWJ (keluarga, profesi), pengubah warna kulit, VS16, keycap, bendera
 *    (pasangan regional indicator), dan bendera tag (mis. Inggris);
 *  - tanda gabung non-emoji (aksen U+0301 dll.) dihapus sendirian, sehingga huruf dasarnya tetap;
 *  - CRLF dihapus bersama;
 *  - selain itu satu code point (pasangan surrogate tidak pernah terbelah).
 * ZWJ pada aksara non-emoji (mis. Devanagari) tidak dianggap bagian urutan emoji.
 */
object Graphemes {
    private const val ZWJ = 0x200D
    private const val VS16 = 0xFE0F
    private const val VS15 = 0xFE0E
    private const val KEYCAP = 0x20E3

    private fun isVS(cp: Int) = cp == VS16 || cp == VS15
    private fun isModifier(cp: Int) = cp in 0x1F3FB..0x1F3FF
    private fun isTag(cp: Int) = cp in 0xE0020..0xE007F
    private fun isRegional(cp: Int) = cp in 0x1F1E6..0x1F1FF
    private fun isKeycapBase(cp: Int) = cp == '#'.code || cp == '*'.code || cp in '0'.code..'9'.code

    private fun isEmojiBase(cp: Int) = cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2300..0x23FF ||
        cp in 0x2B00..0x2BFF || cp in 0x2190..0x21FF || cp in 0x2900..0x297F || cp in 0x25A0..0x25FF ||
        cp == 0xA9 || cp == 0xAE || cp == 0x203C || cp == 0x2049 || cp == 0x2122 || cp == 0x2139 ||
        cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299

    /** Awal satu elemen emoji yang berakhir di [end] (eksklusif), atau -1 bila bukan emoji. */
    private fun elementStart(cps: IntArray, end: Int): Int {
        var p = end
        if (p > 0 && isTag(cps[p - 1])) {                       // bendera tag: 1F3F4 + tag + E007F
            while (p > 0 && isTag(cps[p - 1])) p--
            return if (p > 0 && cps[p - 1] == 0x1F3F4) p - 1 else -1
        }
        if (p > 0 && isVS(cps[p - 1])) p--
        if (p > 0 && cps[p - 1] == KEYCAP) {                    // keycap: [0-9#*] VS16? 20E3
            p--
            if (p > 0 && isVS(cps[p - 1])) p--
            return if (p > 0 && isKeycapBase(cps[p - 1])) p - 1 else -1
        }
        if (p > 0 && isModifier(cps[p - 1])) p--
        if (p > 0 && isVS(cps[p - 1]) && p == end) p--
        if (p == 0) return -1
        return if (isEmojiBase(cps[p - 1])) p - 1 else -1
    }

    fun backspaceLength(before: CharSequence): Int {
        if (before.isEmpty()) return 0
        // ambil ekor teks; jangan mulai di tengah pasangan surrogate
        var from = maxOf(0, before.length - 64)
        if (from > 0 && Character.isLowSurrogate(before[from])) from++
        val s = before.subSequence(from, before.length).toString()
        val cps = s.codePoints().toArray()
        val n = cps.size
        if (n == 0) return 0
        val last = cps[n - 1]

        if (last == '\n'.code && n >= 2 && cps[n - 2] == '\r'.code) return 2

        if (isRegional(last)) {
            var run = 0
            while (run < n && isRegional(cps[n - 1 - run])) run++
            return if (run >= 2 && run % 2 == 0) 4 else 2        // sepasang = satu bendera
        }

        var start = elementStart(cps, n)
        if (start >= 0) {
            while (start >= 2 && cps[start - 1] == ZWJ) {
                val prev = elementStart(cps, start - 1)
                if (prev < 0) break
                start = prev
            }
            var units = 0
            for (i in start until n) units += Character.charCount(cps[i])
            return units
        }
        return Character.charCount(last)
    }
}
