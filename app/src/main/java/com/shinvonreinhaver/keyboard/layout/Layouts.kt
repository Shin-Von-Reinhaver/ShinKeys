package com.shinvonreinhaver.keyboard.layout

import com.shinvonreinhaver.keyboard.view.Icon

enum class FieldKind { NORMAL, EMAIL, URL }
enum class Layer { LETTERS, SYMBOLS1, SYMBOLS2 }

/** Susunan huruf yang bisa dipilih. Indeks tersimpan di pengaturan; 0 = QWERTY (bawaan). */
object LetterArrangement {
    val names = listOf("QWERTY", "QWERTZ", "AZERTY", "Colemak")

    // tiga baris huruf; panjang baris boleh 9, 10, atau (baris 3) 6..7
    private val rows = listOf(
        listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"),
        listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"),
        listOf("azertyuiop", "qsdfghjklm", "wxcvbn"),
        listOf("qwfpgjluy;", "arstdhneio", "zxcvbkm")
    )

    val count: Int get() = rows.size

    fun rowsOf(index: Int): List<String> = rows[index.coerceIn(0, rows.size - 1)]
}

object Layouts {

    private fun c(label: String, hint: String? = null, mirror: Boolean = false) =
        Key(label, KeyType.CHAR, hint, 1f, mirror)

    private fun digitsRow() = Row(
        "1234567890".map { c(it.toString()) }, 0f, 5
    )

    private fun bottomRow(kind: FieldKind, enterIcon: Icon, layerKey: Key): Row {
        val left = when (kind) {
            FieldKind.EMAIL -> c("@")
            FieldKind.URL -> c("/")
            else -> c(",")
        }
        return Row(
            listOf(
                layerKey,
                left,
                Key("", KeyType.GLOBE, null, 1f, special = true, icon = Icon.GLOBE),
                Key(" ", KeyType.SPACE, null, 4f),
                c("."),
                Key("", KeyType.ENTER, null, 1.5f, special = true, icon = enterIcon)
            )
        )
    }

    // simbol kecil (tahan tombol) menurut POSISI tombol, supaya sama di semua susunan huruf
    private const val HINTS_ROW1 = "1234567890"
    private const val HINTS_ROW2 = "@#\$_&-+()/"
    private const val HINTS_ROW3 = "\\%*\"':;"

    fun letters(kind: FieldKind, numberRow: Boolean, enterIcon: Icon, arrangement: Int = 0): Layout {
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
        rows += bottomRow(kind, enterIcon, symKey)
        return Layout(rows)
    }

    fun symbols1(kind: FieldKind, enterIcon: Icon): Layout {
        val row1 = digitsRow()
        val row2 = Row("@#$%&-+()".map { c(it.toString()) }, 0f, 5)
        val row3 = Row(
            listOf(Key("=\\<", KeyType.SYMBOLS2, null, 1.5f, special = true)) +
                "*\"':;!?".map { c(it.toString()) } +
                listOf(Key("", KeyType.BACKSPACE, null, 1.5f, special = true, icon = Icon.BACKSPACE)),
            0f, 5
        )
        val abc = Key("ABC", KeyType.LETTERS, null, 1.5f, special = true)
        return Layout(listOf(row1, row2, row3, bottomRow(kind, enterIcon, abc)))
    }

    fun symbols2(kind: FieldKind, enterIcon: Icon): Layout {
        val row1 = Row("~`|\u2022\u221A\u03C0\u00F7\u00D7\u00B6\u2206".map { c(it.toString()) }, 0f, 5)
        val row2 = Row("\u00A3\u00A2\u20AC\u00A5^\u00B0={}".map { c(it.toString()) }, 0f, 5)
        val row3 = Row(
            listOf(Key("?123", KeyType.SYMBOLS, null, 1.5f, special = true)) +
                "\\%\u00A9\u00AE\u2122\u2713[]".map { c(it.toString()) } +
                listOf(Key("", KeyType.BACKSPACE, null, 1.5f, special = true, icon = Icon.BACKSPACE)),
            0f, 5
        )
        val abc = Key("ABC", KeyType.LETTERS, null, 1.5f, special = true)
        return Layout(listOf(row1, row2, row3, bottomRow(kind, enterIcon, abc)))
    }
}
