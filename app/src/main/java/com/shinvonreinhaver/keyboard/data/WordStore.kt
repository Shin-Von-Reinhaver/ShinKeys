package com.shinvonreinhaver.keyboard.data

import android.content.Context

/** Kata yang dipelajari dari ketikan pengguna (per bahasa), disimpan lokal. */
class WordStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kbd_words", Context.MODE_PRIVATE)
    private val cache = HashMap<String, MutableMap<String, Int>>()
    private var dirty = 0

    fun get(lang: String): MutableMap<String, Int> = cache.getOrPut(lang) {
        val map = HashMap<String, Int>()
        (sp.getString("w_$lang", "") ?: "").lines().forEach { line ->
            val p = line.split('\t')
            if (p.size == 2) p[1].toIntOrNull()?.let { map[p[0]] = it }
        }
        map
    }

    fun learn(lang: String, word: String) {
        val m = get(lang)
        m[word] = (m[word] ?: 0) + 1
        if (m.size > 4500) {
            m.entries.sortedBy { it.value }.take(500).forEach { m.remove(it.key) }
        }
        if (++dirty >= 20) flush()
    }

    fun flush() {
        val ed = sp.edit()
        for ((lang, m) in cache) ed.putString("w_$lang", m.entries.joinToString("\n") { "${it.key}\t${it.value}" })
        ed.apply()
        dirty = 0
    }

    fun clearAll() {
        cache.clear()
        sp.edit().clear().apply()
    }
}
