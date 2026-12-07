package com.shinvonreinhaver.keyboard.view

object EmojiData {
    private fun list(s: String) = s.trim().split(" ").filter { it.isNotEmpty() }

    val categories: List<Pair<String, List<String>>> = listOf(
        "Wajah" to list("😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥳 😏 😒 😞 😔 😟 😕 🙁 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 🤫 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕"),
        "Isyarat" to list("👍 👎 👌 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 🖐️ 🖖 👋 🤝 🙏 ✍️ 💪 👏 🙌 👐 🤲 🫶 💅 🙋 🙆 🙅 🤷 🤦 💁"),
        "Hewan" to list("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🐢 🐍 🦎 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐘 🦒 🌸 🌹 🌻 🌲 🌴 🌵 🍀 🍁"),
        "Makanan" to list("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥕 🌽 🌶️ 🥔 🍞 🥐 🧀 🍳 🥞 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🌯 🍜 🍝 🍣 🍤 🍙 🍚 🍛 🍢 🍡 🍦 🍰 🎂 🍫 🍩 🍪 🍿 ☕ 🍵 🥤 🍺 🍻"),
        "Aktivitas" to list("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥊 🎯 ⛳ 🎣 🎮 🕹️ 🎲 🎰 🎳 🎨 🎬 🎤 🎧 🎸 🎹 🥁 🎻 🏆 🥇 🥈 🥉 🏅 🚗 🚕 🚌 🏍️ 🚲 ✈️ 🚀 🚢 🏠 🏝️ ⛰️ 🌋"),
        "Objek" to list("⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💾 📷 📹 🎥 📞 ☎️ 📺 📻 ⏰ 🔋 🔌 💡 🔦 🕯️ 💸 💵 💰 💳 💎 🔧 🔨 ⚙️ 🔒 🔑 🧰 💊 📦 ✉️ 📧 📝 📁 📅 📌 📎 ✂️ 🔍 🔔 🎁 🎈 🎉"),
        "Simbol" to list("❤️ 🧡 💛 💚 💙 💜 🖤 🤍 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 ✨ ⭐ 🌟 💫 🔥 💥 💯 ✅ ❌ ❓ ❗ ⚠️ 🚫 ➕ ➖ ✔️ ➡️ ⬅️ ⬆️ ⬇️ 🔄 ♻️ ☮️ ☯️ © ® ™")
    )
}
