package com.shinvonreinhaver.keyboard.suggest

data class SavedEmail(val address: String, val count: Int)

/**
 * Saran akun email lengkap seperti kolom "Kepada" di Gmail:
 *  - mengetik beberapa huruf awal  -> akun tersimpan yang cocok muncul lengkap
 *  - mengetik "nama@"              -> domain (gmail.com, dst.) dilengkapi
 */
class EmailSuggester(private val domains: List<String> = DEFAULT_DOMAINS) {

    fun suggest(token: String, saved: List<SavedEmail>, emailField: Boolean, max: Int = 3): List<String> {
        val t = token.lowercase()
        val sorted = saved.sortedByDescending { it.count }
        val out = LinkedHashSet<String>()

        if (t.isEmpty()) {
            if (emailField) sorted.take(max).forEach { out += it.address }
            return out.toList()
        }

        val at = t.indexOf('@')
        if (at < 0) {
            if (!LOCAL.matches(t)) return emptyList()
            sorted.filter { it.address.startsWith(t) }.forEach { out += it.address }
            if (t.length >= 2) {
                sorted.filter { s -> segments(s.address).any { it.startsWith(t) } }.forEach { out += it.address }
            }
            if (emailField && t.length >= 2 && out.isEmpty()) {
                out += "$t@${allDomains(sorted).first()}"
            }
        } else {
            val local = t.substring(0, at)
            val dom = t.substring(at + 1)
            if (local.isEmpty() || !LOCAL.matches(local)) return emptyList()
            sorted.filter { it.address.startsWith(t) && it.address != t }.forEach { out += it.address }
            allDomains(sorted)
                .filter { it.startsWith(dom) && "$local@$it" != t }
                .forEach { out += "$local@$it" }
        }
        return out.take(max)
    }

    private fun allDomains(sorted: List<SavedEmail>): List<String> =
        (sorted.map { it.address.substringAfter('@') } + domains).distinct()

    private fun segments(address: String): List<String> =
        address.substringBefore('@').split(SEPARATORS)

    companion object {
        val DEFAULT_DOMAINS = listOf(
            "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "icloud.com",
            "proton.me", "yahoo.co.id", "live.com"
        )
        private val LOCAL = Regex("[a-z0-9._%+\\-]+")
        private val SEPARATORS = Regex("[._\\-+]")
        private val VALID = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

        fun isValid(address: String): Boolean = VALID.matches(address)
    }
}
