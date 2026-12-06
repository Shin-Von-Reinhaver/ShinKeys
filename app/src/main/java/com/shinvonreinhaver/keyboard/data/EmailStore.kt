package com.shinvonreinhaver.keyboard.data

import android.content.Context
import com.shinvonreinhaver.keyboard.suggest.EmailSuggester
import com.shinvonreinhaver.keyboard.suggest.SavedEmail

/** Daftar akun email milik pengguna; hanya disimpan lokal di perangkat. */
class EmailStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kbd_emails", Context.MODE_PRIVATE)

    fun all(): List<SavedEmail> {
        val raw = sp.getString("list", "") ?: ""
        return raw.lines().mapNotNull { line ->
            val parts = line.split('\t')
            val addr = parts.getOrNull(0)?.trim().orEmpty()
            if (addr.isEmpty()) null else SavedEmail(addr, parts.getOrNull(1)?.toIntOrNull() ?: 1)
        }.sortedByDescending { it.count }
    }

    private fun save(list: List<SavedEmail>) {
        sp.edit().putString("list", list.joinToString("\n") { "${it.address}\t${it.count}" }).apply()
    }

    /** Tambah email baru, atau naikkan hitungan pemakaian jika sudah ada. */
    fun bump(address: String, by: Int = 1): Boolean {
        val a = address.trim().lowercase()
        if (!EmailSuggester.isValid(a)) return false
        val list = all().toMutableList()
        val i = list.indexOfFirst { it.address == a }
        if (i >= 0) list[i] = list[i].copy(count = list[i].count + by) else list += SavedEmail(a, by)
        save(list.take(300))
        return true
    }

    fun remove(address: String) = save(all().filter { it.address != address })
    fun clear() = save(emptyList())
}
