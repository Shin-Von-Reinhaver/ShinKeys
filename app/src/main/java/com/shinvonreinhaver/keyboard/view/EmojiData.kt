package com.shinvonreinhaver.keyboard.view

object EmojiData {
    private fun list(s: String) = s.trim().split(" ").filter { it.isNotEmpty() }

    val categories: List<Pair<String, List<String>>> = listOf(
        "\uD83D\uDE00" to list("😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥳 😏 😒 😞 😔 😟 😕 🙁 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 🤫 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕"),
        "\uD83D\uDC4B" to list("👍 👎 👌 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 🖐️ 🖖 👋 🤝 🙏 ✍️ 💪 👏 🙌 👐 🤲 🫶 💅 🙋 🙆 🙅 🤷 🤦 💁"),
        "\uD83D\uDC36" to list("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🐢 🐍 🦎 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐘 🦒 🌸 🌹 🌻 🌲 🌴 🌵 🍀 🍁"),
        "\uD83C\uDF54" to list("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥕 🌽 🌶️ 🥔 🍞 🥐 🧀 🍳 🥞 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🌯 🍜 🍝 🍣 🍤 🍙 🍚 🍛 🍢 🍡 🍦 🍰 🎂 🍫 🍩 🍪 🍿 ☕ 🍵 🥤 🍺 🍻"),
        "\u26BD" to list("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥊 🎯 ⛳ 🎣 🎮 🕹️ 🎲 🎰 🎳 🎨 🎬 🎤 🎧 🎸 🎹 🥁 🎻 🏆 🥇 🥈 🥉 🏅 🚗 🚕 🚌 🏍️ 🚲 ✈️ 🚀 🚢 🏠 🏝️ ⛰️ 🌋"),
        "\uD83D\uDCA1" to list("⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💾 📷 📹 🎥 📞 ☎️ 📺 📻 ⏰ 🔋 🔌 💡 🔦 🕯️ 💸 💵 💰 💳 💎 🔧 🔨 ⚙️ 🔒 🔑 🧰 💊 📦 ✉️ 📧 📝 📁 📅 📌 📎 ✂️ 🔍 🔔 🎁 🎈 🎉"),
        "\u2764\uFE0F" to list("❤️ 🧡 💛 💚 💙 💜 🖤 🤍 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 ✨ ⭐ 🌟 💫 🔥 💥 💯 ✅ ❌ ❓ ❗ ⚠️ 🚫 ➕ ➖ ✔️ ➡️ ⬅️ ⬆️ ⬇️ 🔄 ♻️ ☮️ ☯️ © ® ™")
    )
}
