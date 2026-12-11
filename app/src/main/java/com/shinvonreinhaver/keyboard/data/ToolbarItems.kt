package com.shinvonreinhaver.keyboard.data

/**
 * Aksi toolbar: tampil/sembunyi dan urutannya bisa diatur ("Edit aksi" di FUTO). Yang disimpan adalah daftar
 * aksi yang DISEMBUNYIKAN dan urutan (CSV), jadi aksi baru di versi berikutnya otomatis muncul. Aksi Pengaturan
 * tidak bisa disembunyikan agar pengguna selalu punya jalan kembali ke pengaturan. Murni (tanpa Android).
 */
object ToolbarItems {
    class Def(val id: String, val label: String, val removable: Boolean = true)

    val all: List<Def> = listOf(
        Def("emoji", "Emoji"),
        Def("selectall", "Pilih semua"),
        Def("clipboard", "Papan klip"),
        Def("edit", "Editor teks"),
        Def("translate", "Terjemahkan"),
        Def("undo", "Urungkan"),
        Def("redo", "Ulangi"),
        Def("copy", "Salin"),
        Def("cut", "Potong"),
        Def("paste", "Tempel"),
        Def("voice", "Pengetikan suara"),
        Def("split", "Keyboard terpisah"),
        Def("resize", "Ubah ukuran"),
        Def("incognito", "Mode penyamaran"),
        Def("theme", "Ganti tema"),
        Def("wordstyle", "Gaya teks"),
        Def("left", "Panah kiri"),
        Def("right", "Panah kanan"),
        Def("up", "Panah atas"),
        Def("down", "Panah bawah"),
        Def("settings", "Pengaturan", removable = false)
    )

    /** Bawaan: yang jarang dipakai tersedia lewat tombol "Semua aksi" dan bisa ditambahkan di pengaturan. */
    const val DEFAULT_HIDDEN = "voice,theme,wordstyle,left,right,up,down"

    private fun csv(s: String): List<String> = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    /** Semua aksi menurut urutan pengguna; aksi yang belum ada di urutan menyusul sesuai daftar utama. */
    fun ordered(orderCsv: String): List<Def> {
        val byId = all.associateBy { it.id }
        val out = ArrayList<Def>()
        for (id in csv(orderCsv)) byId[id]?.let { if (it !in out) out += it }
        for (d in all) if (d !in out) out += d
        return out
    }

    /** Id aksi yang tampil di toolbar, berurutan. */
    fun visible(orderCsv: String, hiddenCsv: String): List<String> {
        val hidden = csv(hiddenCsv).toSet()
        return ordered(orderCsv).filter { !it.removable || it.id !in hidden }.map { it.id }
    }

    fun isVisible(hiddenCsv: String, id: String): Boolean {
        val def = all.firstOrNull { it.id == id } ?: return false
        return !def.removable || id !in csv(hiddenCsv).toSet()
    }

    /** CSV tersembunyi yang baru setelah aksi [id] ditampilkan/disembunyikan. Aksi yang tidak bisa dihapus diabaikan. */
    fun setVisible(hiddenCsv: String, id: String, visible: Boolean): String {
        val def = all.firstOrNull { it.id == id } ?: return hiddenCsv
        if (!def.removable) return hiddenCsv
        val hidden = csv(hiddenCsv).toMutableSet()
        if (visible) hidden.remove(id) else hidden.add(id)
        return all.map { it.id }.filter { it in hidden }.joinToString(",")
    }

    /** CSV urutan baru setelah aksi [id] digeser [delta] posisi (negatif = naik). */
    fun move(orderCsv: String, id: String, delta: Int): String {
        val ids = ordered(orderCsv).map { it.id }.toMutableList()
        val i = ids.indexOf(id)
        if (i < 0) return orderCsv
        val j = (i + delta).coerceIn(0, ids.size - 1)
        if (i != j) { val t = ids[i]; ids[i] = ids[j]; ids[j] = t }
        return ids.joinToString(",")
    }
}
