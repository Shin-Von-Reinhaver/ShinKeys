package com.shinvonreinhaver.keyboard.layout

import com.shinvonreinhaver.keyboard.view.Icon

enum class FieldKind { NORMAL, EMAIL, URL }
enum class Layer { LETTERS, SYMBOLS1, SYMBOLS2 }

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

    fun letters(kind: FieldKind, numberRow: Boolean, enterIcon: Icon): Layout {
        val row1 = Row(
            listOf(
                c("q", "1"), c("w", "2"), c("e", "3"), c("r", "4"), c("t", "5"),
                c("y", "6"), c("u", "7"), c("i", "8"), c("o", "9"), c("p", "0")
            ), 0f, 5
        )
        val row2 = Row(
            listOf(
                c("a", "@"), c("s", "#"), c("d", "$"), c("f", "_"), c("g", "&", mirror = true),
                c("h", "-"), c("j", "+"), c("k", "("), c("l", ")")
            ), 0.5f, 5
        )
        val row3 = Row(
            listOf(
                Key("", KeyType.SHIFT, null, 1.5f, special = true, icon = Icon.SHIFT),
                c("z", "\\"), c("x", "%"), c("c", "*"), c("v", "\"", mirror = true),
                c("b", "'"), c("n", ":"), c("m", ";"),
                Key("", KeyType.BACKSPACE, null, 1.5f, special = true, icon = Icon.BACKSPACE)
            ), 0f, 5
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
