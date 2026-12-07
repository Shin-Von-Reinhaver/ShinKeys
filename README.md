# ShinKey

ShinKey: keyboard Android (Kotlin, `InputMethodService`) bergaya Gboard/FUTO. Paket: `com.shinvonreinhaver.keyboard`.

## Fitur
- QWERTY, simbol (2 halaman), shift/caps lock, hapus tahan = ulang cepat, geser spasi untuk memindah kursor
- **Split**: dua belah kiri/kanan, huruf `g` dan `v` muncul di kedua sisi; otomatis di layar lebar
- **Simbol tahan**: simbol kecil di pojok tombol, tahan untuk mengetik tanpa pindah layar
- **Panel pengeditan teks**: panah, Pilih, Pilih semua, Salin, Potong, Tempel, awal/akhir baris, hapus (Salin/Potong redup bila tidak ada teks dipilih, Tempel redup bila clipboard kosong)
- Toolbar: emoji, split, clipboard, edit teks, undo/redo, salin/potong/tempel, pengaturan
- Riwayat clipboard (pin dengan tahan), emoji (tanpa GIF/stiker)
- Tema: Gelap, Terang, Ungu Malam, AMOLED, Custom + foto latar
- **Swipe typing**: geser jari melewati huruf. Lintasan dipetakan ke posisi tombol aktual (split, landscape, ukuran tombol), kandidat dicari di kamus
  dan diperingkat dengan bentuk lintasan + frekuensi + kata sebelumnya + kata yang kamu pelajari. Kata terbaik dimasukkan sekali, 2 alternatif muncul di bar saran,
  Hapus tepat setelahnya menghapus seluruh kata. Jejak ringan hanya selama gesture; lintasan tidak disimpan. Nonaktif di kolom sandi/email/URL; bisa dimatikan di pengaturan.
- **Kamus dan model bahasa**: ±24 ribu kata Indonesia dan ±44 ribu kata Inggris dengan frekuensi, plus bigram (konteks kata sebelumnya). Sumber, lisensi (CC BY-SA 4.0), ukuran, cara memperbarui, dan keterbatasan: lihat [DATA_LICENSES.md](DATA_LICENSES.md).
- Saran kata: pelengkap awalan dan prediksi kata berikutnya (unigram + bigram + kata yang dipelajari secara lokal), ID/EN, ganti bahasa dengan tombol globe
- **Koreksi otomatis konservatif**: hanya memperbaiki salah ketik kecil (jarak 1 huruf) pada kata yang ada di kamus dan kandidatnya tunggal; kata tak dikenal dibiarkan. Satu kali Hapus tepat setelah koreksi mengembalikan kata asli. Mengenali bentuk berimbuhan Indonesia yang sah (tidak dikoreksi), tidak menyentuh kata yang dipelajari, nama di tengah kalimat, atau kandidat ambigu. Bisa dimatikan di pengaturan.
- **Terjemahan** (tombol globe di toolbar): ML Kit on-device, teks tidak dikirim ke server. Butuh internet hanya untuk mengunduh model bahasa sekali (sekitar 30 MB per bahasa). Menerjemahkan teks terpilih, atau seluruh isi kolom bila tidak ada yang dipilih.
- **Saran akun email** ala Gmail: ketik huruf awal, akun lengkap muncul; `nama@` melengkapi domain; tidak belajar di kolom sandi

## Build APK
Push ke `main`, buka tab **Actions** > **Build APK**, unduh artifact `...-debug-apk`.
Lokal: `gradle assembleDebug` (JDK 17, Gradle 8.9+).

## Pasang
Buka aplikasi > "Aktifkan keyboard" > "Pilih keyboard".

## Berikutnya
Kamus yang lebih kaya (mis. KBBI berlisensi terbuka bila ada), swipe dengan model yang dilatih dari gesture nyata, input suara offline, ikon vektor, mode melayang/satu tangan.

## Tampilan (0.4.0)
- Semua ikon antarmuka (toolbar, tombol shift/hapus/enter/globe, panah, tab, panel) adalah ikon buatan sendiri yang digambar dengan Canvas (`view/Icons.kt`), bukan emoji dan bukan glyph font, sehingga sama di semua perangkat. Emoji hanya muncul sebagai isi panel emoji untuk diketik; tab kategori emoji berupa teks.
- Toolbar ringkas berisi: Emoji, Clipboard, Edit teks, Terjemahan, Split, Urungkan, Ulangi, Pengaturan. Salin/Potong/Tempel/Pilih semua ada di panel Edit teks.
- Gaya tombol seragam (sudut, jarak, elevasi tipis, umpan balik tekan); tema Gelap, Terang, Ungu Malam, AMOLED dan Custom dengan kontras yang diuji (WCAG). Warna custom yang tidak terbaca dikoreksi otomatis.
- Pengaturan dikelompokkan dalam kartu dengan deskripsi Indonesia, mengikuti mode terang/gelap sistem.
- Hapus (backspace) membuang satu karakter utuh: emoji gabungan, bendera, warna kulit, keycap tidak lagi menyisakan fragmen. Koreksi otomatis tidak pernah menyentuh kata beraksen atau non-Latin.
- Data pengguna (kata yang dipelajari, clipboard, email) tidak ikut pencadangan otomatis Android.

## Tes
`gradle testDebugUnitTest` (lokal) atau tab Actions. Tes memakai kamus asli dari aset dan gesture sintetis; tidak butuh internet.
Angka akurasi dari gesture sintetis hanyalah pagar regresi, bukan jaminan pada jari nyata.
