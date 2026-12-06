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
- Saran kata (kamus bawaan kecil + belajar dari ketikan) ID/EN, ganti bahasa dengan tombol globe
- **Koreksi otomatis konservatif**: hanya memperbaiki salah ketik kecil (jarak 1 huruf) pada kata yang ada di kamus dan kandidatnya tunggal; kata tak dikenal dibiarkan. Satu kali Hapus tepat setelah koreksi mengembalikan kata asli. Bisa dimatikan di pengaturan. Terbatas oleh kamus bawaan yang masih kecil.
- **Terjemahan** (tombol globe di toolbar): ML Kit on-device, teks tidak dikirim ke server. Butuh internet hanya untuk mengunduh model bahasa sekali (sekitar 30 MB per bahasa). Menerjemahkan teks terpilih, atau seluruh isi kolom bila tidak ada yang dipilih.
- **Saran akun email** ala Gmail: ketik huruf awal, akun lengkap muncul; `nama@` melengkapi domain; tidak belajar di kolom sandi

## Build APK
Push ke `main`, buka tab **Actions** > **Build APK**, unduh artifact `...-debug-apk`.
Lokal: `gradle assembleDebug` (JDK 17, Gradle 8.9+).

## Pasang
Buka aplikasi > "Aktifkan keyboard" > "Pilih keyboard".

## Berikutnya
Kamus lengkap, swipe typing, input suara offline, ikon vektor, mode melayang/satu tangan.
