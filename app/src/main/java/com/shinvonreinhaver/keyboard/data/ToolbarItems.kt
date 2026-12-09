package com.shinvonreinhaver.keyboard.data

/**
 * Item toolbar yang bisa ditampilkan atau disembunyikan. Yang disimpan adalah daftar item yang DISEMBUNYIKAN,
 * jadi item baru di versi berikutnya otomatis tampil. Item Pengaturan tidak bisa disembunyikan agar pengguna
 * selalu punya jalan kembali ke pengaturan dari keyboard. Murni (tanpa Android) supaya bisa dites.
 */
object ToolbarItems {
    class Def(val id: String, val label: String, val removable: Boolean = true)

    val all: List<Def> = listOf(
        Def("emoji", "Emoji"),
        Def("clipboard", "Riwayat clipboard"),
        Def("edit", "Pengeditan teks"),
        Def("translate", "Terjemahkan"),
        Def("split", "Keyboard terpisah"),
        Def("resize", "Ubah ukuran"),
        Def("incognito", "Mode penyamaran"),
        Def("undo", "Urungkan"),
        Def("redo", "Ulangi"),
        Def("settings", "Pengaturan", removable = false)
    )

    private fun hiddenSet(csv: String): Set<String> =
        csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** Id item yang tampil, berurutan seperti [all]. */
    fun visible(hiddenCsv: String): List<String> {
        val hidden = hiddenSet(hiddenCsv)
        return all.filter { !it.removable || it.id !in hidden }.map { it.id }
    }

    fun isVisible(hiddenCsv: String, id: String): Boolean = id in visible(hiddenCsv)

    /** CSV baru setelah item [id] ditampilkan/disembunyikan. Item yang tidak bisa dihapus diabaikan. */
    fun setVisible(hiddenCsv: String, id: String, visible: Boolean): String {
        val def = all.firstOrNull { it.id == id } ?: return hiddenCsv
        if (!def.removable) return hiddenCsv
        val hidden = hiddenSet(hiddenCsv).toMutableSet()
        if (visible) hidden.remove(id) else hidden.add(id)
        return all.map { it.id }.filter { it in hidden }.joinToString(",")
    }
}
