package com.shinvonreinhaver.keyboard.data

/**
 * Menggabungkan banyak perubahan pengaturan beruntun (mis. geser slider, atau "terapkan 4 warna sekaligus")
 * menjadi SATU pemrosesan pada giliran berikutnya. Murni Kotlin supaya bisa dites tanpa Android:
 * [post] menjadwalkan runnable (di aplikasi: Handler main thread).
 */
class ChangeBatcher(
    private val post: (Runnable) -> Unit,
    private val onBatch: (Set<String?>) -> Unit
) {
    private val pending = LinkedHashSet<String?>()
    private var scheduled = false
    private val flush = Runnable {
        scheduled = false
        val keys = LinkedHashSet(pending)
        pending.clear()
        if (keys.isNotEmpty()) onBatch(keys)
    }

    fun offer(key: String?) {
        pending.add(key)
        if (!scheduled) {
            scheduled = true
            post(flush)
        }
    }

    /** Buang perubahan yang belum diproses (dipakai saat layanan dihancurkan). */
    fun cancel() = pending.clear()
}
