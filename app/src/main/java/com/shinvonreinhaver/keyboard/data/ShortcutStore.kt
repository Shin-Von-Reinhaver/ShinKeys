package com.shinvonreinhaver.keyboard.data

import android.content.Context

/** Penyimpanan [TextShortcuts]. Satu instance per proses, dipakai bersama keyboard dan layar pengaturan. */
class ShortcutStore private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kbd_shortcuts", Context.MODE_PRIVATE)
    private var data = TextShortcuts.parse(sp.getString("list", "") ?: "")

    fun lookup(word: String): String? = data.lookup(word)
    fun all(): List<Pair<String, String>> = data.all()
    val size: Int get() = data.size

    fun put(key: String, expansion: String): Boolean {
        val ok = data.put(key, expansion)
        if (ok) save()
        return ok
    }

    fun remove(key: String) {
        if (data.remove(key)) save()
    }

    fun clear() {
        data = TextShortcuts()
        save()
    }

    private fun save() = sp.edit().putString("list", data.serialize()).apply()

    companion object {
        @Volatile private var instance: ShortcutStore? = null

        fun of(context: Context): ShortcutStore = instance ?: synchronized(this) {
            instance ?: ShortcutStore(context.applicationContext).also { instance = it }
        }
    }
}
