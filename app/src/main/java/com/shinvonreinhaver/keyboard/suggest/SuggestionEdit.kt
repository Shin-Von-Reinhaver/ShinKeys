package com.shinvonreinhaver.keyboard.suggest

/**
 * Akses teks editor yang dibutuhkan untuk menerapkan saran. Di layanan dibungkus `InputConnection`;
 * di tes diganti editor simulasi, sehingga logika yang sama yang diuji dan dijalankan.
 */
interface EditTarget {
    fun textBefore(n: Int): String
    fun textAfter(n: Int): String
    fun hasSelection(): Boolean
    fun finishComposing()
    fun beginBatch()
    fun endBatch()
    fun deleteAround(before: Int, after: Int)
    fun commit(text: String)
}

/** Kata tepat di sekitar kursor: [prefix] di sebelum kursor, [suffix] di sesudah kursor (huruf dan apostrof). */
class WordContext(before: String, after: String) {
    val prefix: String = BEFORE.find(before)?.value ?: ""
    val suffix: String = AFTER.find(after)?.value ?: ""

    /** Kursor berada di tengah kata (ada huruf di kedua sisi). */
    val insideWord: Boolean get() = prefix.isNotEmpty() && suffix.isNotEmpty()

    private companion object {
        val BEFORE = Regex("[\\p{L}']+$")
        val AFTER = Regex("^[\\p{L}']+")
    }
}

object SuggestionEdit {
    /**
     * Ubah kandidat kata menjadi [Suggestion] untuk kata di sekitar kursor. Di tengah kata, seluruh kata
     * (awalan + sisa di sesudah kursor) diganti dan tidak ada spasi tambahan; di awal kata, kandidat hanya disisipkan.
     */
    fun wordSuggestions(ctx: WordContext, candidates: List<String>, capitalizeFirst: Boolean): List<Suggestion> {
        val replaceAfter = if (ctx.prefix.isNotEmpty()) ctx.suffix.length else 0
        return candidates.map {
            Suggestion(
                text = if (capitalizeFirst) it.replaceFirstChar { c -> c.uppercase() } else it,
                replaceLen = ctx.prefix.length,
                appendSpace = replaceAfter == 0,
                isEmail = false,
                replaceAfter = replaceAfter,
                expectBefore = ctx.prefix,
                expectAfter = ctx.suffix.take(replaceAfter)
            )
        }
    }

    /** Jumlah karakter sesudah kursor yang dibaca untuk mengetahui sisa kata. Kata lebih panjang dari ini tidak disarankan. */
    const val AFTER_WINDOW = 48

    /** Apakah editor masih sama dengan saat saran dibuat (teks di sekitar kursor, dan tidak ada teks terpilih bila ada yang diganti). */
    fun isCurrent(t: EditTarget, s: Suggestion): Boolean {
        val replacing = s.replaceLen > 0 || s.replaceAfter > 0
        if (replacing && t.hasSelection()) return false
        s.expectBefore?.let { if (t.textBefore(s.replaceLen) != it) return false }
        s.expectAfter?.let { if (t.textAfter(s.replaceAfter) != it) return false }
        return true
    }

    /**
     * Terapkan [s]: ganti seluruh rentang kata (sebelum dan sesudah kursor), kursor berakhir tepat setelah teks baru.
     * Mengembalikan false tanpa mengubah apa pun bila saran sudah basi.
     */
    fun apply(t: EditTarget, s: Suggestion, allowTrailingSpace: Boolean): Boolean {
        if (!isCurrent(t, s)) return false
        val trailing = if (s.appendSpace && allowTrailingSpace && needsSpace(t, s)) " " else ""
        t.finishComposing()
        t.beginBatch()
        try {
            if (s.replaceLen > 0 || s.replaceAfter > 0) t.deleteAround(s.replaceLen, s.replaceAfter)
            t.commit(s.text + trailing)
        } finally {
            t.endBatch()
        }
        return true
    }

    /** Spasi hanya perlu bila teks berikutnya langsung huruf/angka atau tidak ada; spasi/tanda baca yang sudah ada tidak digandakan. */
    private fun needsSpace(t: EditTarget, s: Suggestion): Boolean {
        val next = t.textAfter(s.replaceAfter + 1).getOrNull(s.replaceAfter) ?: return true
        return next.isLetterOrDigit()
    }
}
