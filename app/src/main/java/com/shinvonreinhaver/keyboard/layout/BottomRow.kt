package com.shinvonreinhaver.keyboard.layout

/**
 * Penempatan tombol Bahasa dan Emoji di baris bawah. Tersimpan sebagai bilangan bulat di pengaturan.
 *  - [LEFT]/[RIGHT]: tombol ditambahkan di sisi kiri/kanan spasi (spasi mengecil).
 *  - [REPLACE_COMMA]/[REPLACE_PERIOD]: tombol menempati tempat koma/titik (jumlah tombol tidak bertambah, spasi tetap lebar).
 */
object QuickPlacement {
    const val HIDDEN = 0
    const val LEFT = 1
    const val RIGHT = 2
    const val REPLACE_COMMA = 3
    const val REPLACE_PERIOD = 4
    const val COUNT = 5

    val names = listOf(
        "Sembunyikan", "Tambah di kiri spasi", "Tambah di kanan spasi", "Ganti tombol koma", "Ganti tombol titik"
    )

    fun valid(p: Int) = p in 0 until COUNT

    private fun isReplace(p: Int) = p == REPLACE_COMMA || p == REPLACE_PERIOD

    /** Dua tombol tidak boleh mengganti tempat yang sama: bahasa dipertahankan, emoji dipindah ke kiri spasi. */
    fun resolve(lang: Int, emoji: Int): Pair<Int, Int> {
        val l = if (valid(lang)) lang else LEFT
        val e = if (valid(emoji)) emoji else HIDDEN
        return if (isReplace(l) && l == e) l to LEFT else l to e
    }

    /** Tempat koma tidak boleh diganti di kolom email/URL (tombol @ dan / dibutuhkan di sana): jadi tambahan di kiri. */
    fun forField(placement: Int, kind: FieldKind): Int =
        if (placement == REPLACE_COMMA && kind != FieldKind.NORMAL) LEFT else placement
}

/**
 * Menyeimbangkan baris bawah supaya spasi tepat di tengah baris, berapa pun tombol di kiri dan kanannya.
 * Lebar kedua sisi dibuat sama: sisi yang lebih ringan melebar, yang lebih berat menyempit, dengan lebar spasi
 * tetap sama seperti rancangan (sisa baris). Bila baris terlalu penuh, kedua sisi menyempit bersama
 * sehingga spasi tidak kurang dari [MIN_SPACE].
 */
object BottomRowBalance {
    const val TOTAL = 10f
    const val MIN_SPACE = 2f

    class Result(val left: List<Float>, val right: List<Float>, val space: Float)

    fun balance(left: List<Float>, right: List<Float>): Result {
        val l = left.sum()
        val r = right.sum()
        if (l <= 0f || r <= 0f) return Result(left, right, (TOTAL - l - r).coerceAtLeast(0f))
        var side = (l + r) / 2f
        if (side * 2f > TOTAL - MIN_SPACE) side = (TOTAL - MIN_SPACE) / 2f
        val fl = side / l
        val fr = side / r
        return Result(left.map { it * fl }, right.map { it * fr }, TOTAL - 2f * side)
    }
}
