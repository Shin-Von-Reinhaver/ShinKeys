package com.shinvonreinhaver.keyboard.suggest

/**
 * [replaceLen] = jumlah karakter sebelum kursor yang diganti saat saran dipilih.
 * [replaceAfter] = jumlah karakter sesudah kursor yang ikut diganti (sisa kata bila kursor di tengah kata).
 * [expectBefore]/[expectAfter] = teks yang diperkirakan masih ada di sekitar kursor saat saran dipilih;
 * bila editor sudah berubah (ketikan baru, kursor dipindah) saran dianggap basi dan tidak diterapkan.
 */
data class Suggestion(
    val text: String,
    val replaceLen: Int,
    val appendSpace: Boolean,
    val isEmail: Boolean,
    /** Teks yang ditampilkan bila berbeda dari yang diketik (mis. "Tempel: ..." untuk saran clipboard). */
    val display: String? = null,
    val replaceAfter: Int = 0,
    val expectBefore: String? = null,
    val expectAfter: String? = null
)
