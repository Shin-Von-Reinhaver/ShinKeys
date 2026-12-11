package com.shinvonreinhaver.keyboard.suggest

/** [replaceLen] = jumlah karakter sebelum kursor yang diganti saat saran dipilih. */
data class Suggestion(
    val text: String,
    val replaceLen: Int,
    val appendSpace: Boolean,
    val isEmail: Boolean,
    /** Teks yang ditampilkan bila berbeda dari yang diketik (mis. "Tempel: ..." untuk saran clipboard). */
    val display: String? = null
)
