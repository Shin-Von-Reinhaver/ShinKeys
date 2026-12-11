package com.shinvonreinhaver.keyboard.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ClipItem(val text: String, val pinned: Boolean, val time: Long)

class ClipboardStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("kbd_clip", Context.MODE_PRIVATE)
    private val prefs = Prefs(context)

    fun items(): List<ClipItem> {
        val out = ArrayList<ClipItem>()
        try {
            val arr = JSONArray(sp.getString("items", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out += ClipItem(o.getString("t"), o.optBoolean("p", false), o.optLong("ts", 0L))
            }
        } catch (_: Exception) {
        }
        // hapus otomatis sesuai pengaturan lama simpan (berlaku langsung, juga saat panel dibuka)
        val kept = ClipPolicy.prune(out, System.currentTimeMillis(), prefs.clipRetention)
        if (kept.size < out.size) save(kept)
        return if (prefs.clipPinnedTop) kept.sortedWith(compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.time })
        else kept.sortedByDescending { it.time }
    }

    private fun save(list: List<ClipItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("t", it.text).put("p", it.pinned).put("ts", it.time)) }
        sp.edit().putString("items", arr.toString()).apply()
    }

    fun add(text: String) {
        if (text.isBlank() || text.length > 5000) return
        val list = items().toMutableList()
        val old = list.firstOrNull { it.text == text }
        list.removeAll { it.text == text }
        list += ClipItem(text, old?.pinned ?: false, System.currentTimeMillis())
        val pinned = list.filter { it.pinned }
        val rest = list.filter { !it.pinned }.sortedByDescending { it.time }.take(prefs.clipMax)
        save(pinned + rest)
    }

    fun togglePin(text: String) = save(items().map { if (it.text == text) it.copy(pinned = !it.pinned) else it })
    fun remove(text: String) = save(items().filter { it.text != text })
    fun clearUnpinned() = save(items().filter { it.pinned })
    fun clearAll() = save(emptyList())
}
