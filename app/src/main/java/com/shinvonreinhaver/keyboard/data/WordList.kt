package com.shinvonreinhaver.keyboard.data

import android.content.Context

/** Daftar kata sederhana (huruf kecil, terurut). Dipakai untuk daftar kata terlarang. Murni (tanpa Android). */
class WordList(initial: Collection<String> = emptyList()) {
    private val set = java.util.TreeSet<String>(initial)

    val size: Int get() = set.size

    fun add(word: String): Boolean {
        val w = WordCounts.normalize(word) ?: return false
        if (set.size >= MAX && w !in set) return false
        set.add(w)
        return true
    }

    fun remove(word: String): Boolean = set.remove(word.trim().lowercase())
    fun contains(word: String): Boolean = set.contains(word.lowercase())

    fun list(query: String = "", limit: Int = 200): List<String> {
        val q = query.trim().lowercase()
        return set.filter { q.isEmpty() || it.contains(q) }.take(limit)
    }

    fun serialize(): String = set.joinToString("\n")

    companion object {
        const val MAX = 1000
        fun parse(raw: String): WordList = WordList(raw.lines().mapNotNull { WordCounts.normalize(it) })
    }
}

/**
 * Kata yang tidak boleh disarankan, dikoreksi menjadi, atau dihasilkan swipe ("Word Blacklist" di FUTO).
 * Satu instance per proses, dipakai bersama keyboard dan layar pengaturan.
 */
class BlacklistStore private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kbd_blacklist", Context.MODE_PRIVATE)
    private var data = WordList.parse(sp.getString("words", "") ?: "")

    fun contains(word: String): Boolean = data.contains(word)
    fun list(query: String = "", limit: Int = 200): List<String> = data.list(query, limit)
    val size: Int get() = data.size

    fun add(word: String): Boolean {
        val ok = data.add(word)
        if (ok) save()
        return ok
    }

    fun remove(word: String) {
        if (data.remove(word)) save()
    }

    fun clear() {
        data = WordList()
        save()
    }

    private fun save() = sp.edit().putString("words", data.serialize()).apply()

    companion object {
        @Volatile private var instance: BlacklistStore? = null

        fun of(context: Context): BlacklistStore = instance ?: synchronized(this) {
            instance ?: BlacklistStore(context.applicationContext).also { instance = it }
        }
    }
}
