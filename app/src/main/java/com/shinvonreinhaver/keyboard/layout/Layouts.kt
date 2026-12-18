package com.shinvonreinhaver.keyboard.layout

import com.shinvonreinhaver.keyboard.view.Icon

enum class FieldKind { NORMAL, EMAIL, URL }
enum class Layer { LETTERS, SYMBOLS1, SYMBOLS2 }

/** Susunan huruf yang bisa dipilih. Indeks tersimpan di pengaturan; 0 = QWERTY (bawaan). */
object LetterArrangement {
    val names = listOf("QWERTY", "QWERTZ", "AZERTY", "Colemak", "Colemak DH", "Workman", "Norman")

    // tiga baris huruf; panjang baris boleh 9, 10, atau (baris 3) 6..7
    private val rows = listOf(
        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"),
        listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"),
        listOf("azertyuiop", "qsdfghjklm", "wxcvbn"),
        listOf("qwfpgjluy;", "arstdhneio", "zxcvbkm"),
        listOf("qwfpbjluy;", "arstgmneio", "zxcdvkh"),     // Colemak DH (matriks)
        listOf("qdrwbjfup;", "ashtgyneoi", "zxmcvkl"),     // Workman
        listOf("qwdfkjurl;", "asetgynioh", "zxcvbpm")      // Norman
    )

    val count: Int get() = rows.size

    fun rowsOf(index: Int): List<String> = rows[index.coerceIn(0, rows.size - 1)]
}

/** Tombol tambahan di tata letak: baris panah kecil, panah kiri/kanan di samping spasi, dan tombol emoji. */
data class LayoutExtras(
    val arrows: Boolean = false,
    val extended: Boolean = false,
    /** Lama: tombol emoji ditambahkan di kiri. Dipakai hanya bila [emojiPlace] tidak diberikan. */
    val emojiKey: Boolean = false,
    val langPlace: Int = QuickPlacement.LEFT,
    val emojiPlace: Int = if (emojiKey) QuickPlacement.LEFT else QuickPlacement.HIDDEN
)

object Layouts {

    private fun c(label: String, hint: String? = null, mirror: Boolean = false) =
        Key(label, KeyType.CHAR, hint, 1f, mirror)

    private fun digitsRow() = Row(
        "1234567890".map { c(it.toString()) }, 0f, 5
    )

    private const val ARROW_W = 0.85f

    /**
     * Baris bawah: [kiri] spasi [kanan]. Kiri = tombol lapisan, koma/@, emoji, bahasa, panah; kanan = panah,
     * tombol tambahan, titik, enter. Tombol bahasa/emoji bisa ditambah di kiri/kanan atau menggantikan koma/titik
     * ([LayoutExtras.langPlace], [LayoutExtras.emojiPlace]). Lebar kiri dan kanan diseimbangkan oleh [BottomRowBalance]
     * sehingga spasi selalu tepat di tengah baris.
     */
    private fun bottomRow(kind: FieldKind, enterIcon: Icon, layerKey: Key, extras: LayoutExtras = LayoutExtras()): Row {
        val punct = when (kind) {
            FieldKind.EMAIL -> c("@")
            FieldKind.URL -> c("/")
            else -> c(",")
        }
        val (rawLang, rawEmoji) = QuickPlacement.resolve(extras.langPlace, extras.emojiPlace)
        val langP = QuickPlacement.forField(rawLang, kind)
        val emojiP = QuickPlacement.forField(rawEmoji, kind)
        val lang = Key("", KeyType.GLOBE, null, 1f, special = true, icon = Icon.GLOBE)
        val emoji = Key("", KeyType.EMOJI, null, 1f, special = true, icon = Icon.EMOJI)

        val left = ArrayList<Key>()
        left += layerKey
        left += when {
            langP == QuickPlacement.REPLACE_COMMA -> lang
            emojiP == QuickPlacement.REPLACE_COMMA -> emoji
            else -> punct
        }
        if (emojiP == QuickPlacement.LEFT) left += emoji
        if (langP == QuickPlacement.LEFT) left += lang
        if (extras.extended) left += Key("", KeyType.ARROW_LEFT, null, ARROW_W, special = true, icon = Icon.ARROW_LEFT)

        val right = ArrayList<Key>()
        if (extras.extended) right += Key("", KeyType.ARROW_RIGHT, null, ARROW_W, special = true, icon = Icon.ARROW_RIGHT)
        if (emojiP == QuickPlacement.RIGHT) right += emoji
        if (langP == QuickPlacement.RIGHT) right += lang
        right += when {
            langP == QuickPlacement.REPLACE_PERIOD -> lang
            emojiP == QuickPlacement.REPLACE_PERIOD -> emoji
            else -> c(".")
        }
        right += Key("", KeyType.ENTER, null, 1.5f, special = true, icon = enterIcon)

        val bal = BottomRowBalance.balance(left.map { it.weight }, right.map { it.weight })
        val keys = ArrayList<Key>()
        left.forEachIndexed { i, k -> keys += k.copy(weight = bal.left[i]) }
        keys += Key(" ", KeyType.SPACE, null, bal.space)
        right.forEachIndexed { i, k -> keys += k.copy(weight = bal.right[i]) }
        return Row(keys)
    }

    /** Baris panah (atas, bawah, kiri, kanan) yang lebih pendek dari baris huruf, seperti di FUTO. */
    private fun arrowRow() = Row(
        listOf(
            Key("", KeyType.ARROW_UP, null, 1f, special = true, icon = Icon.ARROW_UP),
            Key("", KeyType.ARROW_DOWN, null, 1f, special = true, icon = Icon.ARROW_DOWN),
            Key("", KeyType.ARROW_LEFT, null, 1f, special = true, icon = Icon.ARROW_LEFT),
            Key("", KeyType.ARROW_RIGHT, null, 1f, special = true, icon = Icon.ARROW_RIGHT)
        ),
        0f, 2, com.shinvonreinhaver.keyboard.layout.KeyboardMetrics.ARROW_ROW_FACTOR
    )

    private fun withArrows(rows: List<Row>, extras: LayoutExtras): List<Row> = if (extras.arrows) rows + arrowRow() else rows

    // simbol kecil (tahan tombol) menurut POSISI tombol, supaya sama di semua susunan huruf
    private const val HINTS_ROW1 = "1234567890"
    private const val HINTS_ROW2 = "@#\$_&-+()/"
    private const val HINTS_ROW3 = "\\%*\"':;"

    fun letters(kind: FieldKind, numberRow: Boolean, enterIcon: Icon, arrangement: Int = 0, extras: LayoutExtras = LayoutExtras()): Layout {
        val r = LetterArrangement.rowsOf(arrangement)
        fun keys(chars: String, hints: String, mirrorAt: Int) = chars.mapIndexed { i, ch ->
            c(ch.toString(), hints.getOrNull(i)?.toString(), mirror = i == mirrorAt)
        }
        val row1 = Row(keys(r[0], HINTS_ROW1, -1), (10 - r[0].length) / 2f, 5)
        val row2 = Row(keys(r[1], HINTS_ROW2, 4), (10 - r[1].length) / 2f, 5)
        val row3 = Row(
            listOf(Key("", KeyType.SHIFT, null, 1.5f, special = true, icon = Icon.SHIFT)) +
                keys(r[2], HINTS_ROW3, 3) +
                listOf(Key("", KeyType.BACKSPACE, null, 1.5f, special = true, icon = Icon.BACKSPACE)),
            (10 - (r[2].length + 3)) / 2f, 5
        )
        val symKey = Key("?123", KeyType.SYMBOLS, null, 1.5f, special = true)
        val rows = mutableListOf<Row>()
        if (numberRow) rows += digitsRow()
        rows += row1; rows += row2; rows += row3
        rows += bottomRow(kind, enterIcon, symKey, extras)
        return Layout(withArrows(rows, extras))
    }

    fun symbols1(kind: FieldKind, enterIcon: Icon, extras: LayoutExtras = LayoutExtras()): Layout {
        val row1 = digitsRow()
        val row2 = Row("@#$%&-+()".map { c(it.toString()) }, 0f, 5)
        val row3 = Row(
            listOf(Key("=\\<", KeyType.SYMBOLS2, null, 1.5f, special = true)) +
                "*\"':;!?".map { c(it.toString()) } +
                listOf(Key("", KeyType.BACKSPACE, null, 1.5f, special = true, icon = Icon.BACKSPACE)),
            0f, 5
        )
        val abc = Key("ABC", KeyType.LETTERS, null, 1.5f, special = true)
        return Layout(withArrows(listOf(row1, row2, row3, bottomRow(kind, enterIcon, abc, extras)), extras))
    }

    fun symbols2(kind: FieldKind, enterIcon: Icon, extras: LayoutExtras = LayoutExtras()): Layout {
        val row1 = Row("~`|\u2022\u221A\u03C0\u00F7\u00D7\u00B6\u2206".map { c(it.toString()) }, 0f, 5)
        val row2 = Row("\u00A3\u00A2\u20AC\u00A5^\u00B0={}".map { c(it.toString()) }, 0f, 5)
        val row3 = Row(
            listOf(Key("?123", KeyType.SYMBOLS, null, 1.5f, special = true)) +
                "\\%\u00A9\u00AE\u2122\u2713[]".map { c(it.toString()) } +
                listOf(Key("", KeyType.BACKSPACE, null, 1.5f, special = true, icon = Icon.BACKSPACE)),
            0f, 5
        )
        val abc = Key("ABC", KeyType.LETTERS, null, 1.5f, special = true)
        return Layout(withArrows(listOf(row1, row2, row3, bottomRow(kind, enterIcon, abc, extras)), extras))
    }
}
