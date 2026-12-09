package com.shinvonreinhaver.keyboard.data

import android.content.Context

/**
 * Kata yang dipelajari dari ketikan pengguna (per bahasa), disimpan lokal.
 * Satu instance untuk seluruh proses ([of]) dipakai bersama oleh keyboard dan layar pengaturan, supaya
 * penghapusan atau penambahan di pengaturan tidak tertimpa cache lama milik keyboard.
 */
class WordStore private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kbd_words", Context.MODE_PRIVATE)
    private val cache = HashMap<String, WordCounts>()
    private var dirty = 0

    private fun counts(lang: String): WordCounts =
        cache.getOrPut(lang) { WordCounts.parse(sp.getString("w_$lang", "") ?: "") }

    /** Peta hidup (kata -> jumlah) untuk pemberi saran. */
    fun get(lang: String): MutableMap<String, Int> = counts(lang).asMap()

    fun learn(lang: String, word: String) {
        counts(lang).learn(word)
        if (++dirty >= 20) flush()
    }

    fun count(lang: String): Int = counts(lang).size
    fun list(lang: String, query: String = "", limit: Int = 200): List<Pair<String, Int>> = counts(lang).list(query, limit)

    fun add(lang: String, word: String): Boolean {
        val ok = counts(lang).add(word)
        if (ok) flush()
        return ok
    }

    fun remove(lang: String, word: String) {
        counts(lang).remove(word)
        flush()
    }

    fun flush() {
        val ed = sp.edit()
        for ((lang, c) in cache) ed.putString("w_$lang", c.serialize())
        ed.apply()
        dirty = 0
    }

    fun clearAll() {
        cache.clear()
        dirty = 0
        sp.edit().clear().apply()
    }

    companion object {
        @Volatile private var instance: WordStore? = null

        fun of(context: Context): WordStore = instance ?: synchronized(this) {
            instance ?: WordStore(context.applicationContext).also { instance = it }
        }
    }
}
