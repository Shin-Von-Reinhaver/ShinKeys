# ShinKey

ShinKey: keyboard Android (Kotlin, `InputMethodService`) bergaya Gboard/FUTO. Paket: `com.shinvonreinhaver.keyboard`.

## Fitur
- QWERTY, simbol (2 halaman), shift/caps lock, hapus tahan = ulang cepat, geser spasi untuk memindah kursor
- **Split**: dua belah kiri/kanan, huruf `g` dan `v` muncul di kedua sisi; otomatis di layar lebar
- **Simbol tahan**: simbol kecil di pojok tombol, tahan untuk mengetik tanpa pindah layar
- **Panel pengeditan teks**: panah, Pilih, Pilih semua, Salin, Potong, Tempel, awal/akhir baris, hapus (Salin/Potong redup bila tidak ada teks dipilih, Tempel redup bila clipboard kosong)
- Toolbar: emoji, clipboard, edit teks, terjemahan, split, ubah ukuran, mode penyamaran, undo/redo, pengaturan; item bisa disembunyikan dan toolbar bisa digeser bila tidak muat
- Riwayat clipboard (pin dengan tahan), emoji (tanpa GIF/stiker)
- Tema: Gelap, Terang, Ungu Malam, AMOLED, Kontras Tinggi, Biru Laut, Hijau Hutan, Mawar, Custom (editor warna hex) + foto latar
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
Kamus yang lebih kaya (mis. KBBI berlisensi terbuka bila ada), swipe dengan model yang dilatih dari gesture nyata, input suara offline, ikon vektor, mode melayang, popup huruf beraksen saat tombol ditahan, urutan toolbar yang bisa diatur.

## Versi 0.6.4 (sebelumnya 0.6.3): perbaikan input, baris bawah, clipboard, terjemah

- **Saran kata di tengah kata**: memilih saran saat kursor di tengah kata (`mema|jin`) kini mengganti seluruh kata (`memakan|`), bukan hanya bagian sebelum kursor. Saran yang sudah basi (kursor pindah, ada ketikan baru, teks terpilih) tidak diterapkan; menggeser kursor dengan mengetuk editor menyegarkan saran. Koreksi otomatis dan pembelajaran kata tidak berjalan di tengah kata.
- **Baris bawah**: spasi selalu tepat di tengah. Tombol bahasa dan emoji bisa disembunyikan, ditambah di kiri/kanan spasi, atau menggantikan koma/titik (Pengaturan, tombol bahasa dan emoji). Di kolom email/URL tombol `@` dan `/` dipertahankan.
- **Clipboard**: bagian Disematkan/Terbaru, hapus per klip, pratinjau klip panjang, "Hapus semua" meminta ketukan kedua. Tetap satu penyimpanan di perangkat.
- **Terjemah**: kini berupa strip di atas keyboard yang tetap terlihat, jadi teks sumber diedit dengan mengetik di editor (strip mengikuti perubahan teks). Pemilih bahasa berdaftar, tombol Salin; balasan lama diabaikan saat bahasa/teks berganti; "Pakai hasil" tidak menimpa teks yang sudah berubah. Tidak tersedia di kolom sandi.
- **Latar**: pengaturan "Kepekatan latar" (30-100%). Seberapa jelas isi aplikasi di belakang keyboard terlihat bergantung pada aplikasi dan perangkat.
- **Teks panjang**: pemeriksaan ada-tidaknya teks terpilih tidak lagi menyalin seluruh teks terpilih.

Status verifikasi: tes unit dan build APK dijalankan di CI; tampilan belum diverifikasi di perangkat fisik. Belum ada: pencarian bahasa/klip (panel menggantikan keyboard sehingga tidak ada tempat mengetik), dan pengukuran lag teks panjang di perangkat.

## Versi 0.6.2: tanda tangan debug tetap
APK debug kini ditandatangani keystore tetap di repo (`app/debug.keystore`, bukan rahasia), jadi setiap build dari CI bisa memperbarui build sebelumnya tanpa mencopot dulu. Sebelumnya tiap build CI memakai kunci acak berbeda, sehingga pembaruan ditolak Android. Pemasangan pertama dari versi lama (kunci acak) tetap perlu dicopot sekali.

## Versi 0.6.1: tampilan pengaturan gaya REX
Layar pengaturan memakai kartu bulat per baris di atas latar abu gelap, saklar Material 3 bercentang, tombol kembali bulat, chip ikon berwarna per kategori (7 ikon vektor baru), dan kolom pencarian di halaman utama. Ditambah 8 tema, serta susunan huruf Colemak DH, Workman, dan Norman. Belum diverifikasi di perangkat; hanya build dan tes lewat CI.

## Versi 0.6.0: pengaturan disederhanakan dan fitur ala SwiftKey/FUTO
**Tampilan pengaturan.** Layar pengaturan kini berupa satu halaman utama berisi kategori (Mengetik, Prediksi & saran, Tata letak & tombol, Tema, Toolbar & aksi, Papan klip, Emoji, Input suara, Suara & getar, Privasi & data, Tentang). Tiap kategori membuka halaman datar berisi baris judul + keterangan + saklar, tanpa kartu dan tanpa pratinjau di halaman utama. Baris yang bergantung pada pengaturan lain diredupkan. Pratinjau keyboard hanya ada di halaman Ubah ukuran dan Bentuk tombol.

**Mengetik.** Batalkan koreksi otomatis pada backspace, sisipan prediksi cepat, spasi setelah memilih saran, titik cepat, huruf besar otomatis, otomatis spasi setelah tanda baca, kontrol kursor (spasi), hapus cepat (geser dari tombol hapus ke kiri memilih kata, angkat jari untuk menghapus), hapus teks tempel sekaligus, input gerakan (spasi otomatis, sensitivitas), deteksi ketukan cerdas (memakai kamus untuk memilih huruf di perbatasan tombol), sembunyikan keyboard layar saat keyboard fisik terhubung.

**Tata letak & tombol.** Tombol panah (baris pendek di bawah keyboard, bisa ditahan untuk berulang), tata letak diperluas (panah kiri/kanan di samping spasi), tombol emoji khusus, karakter beraksen dan tanda baca (tahan huruf/titik/koma, geser ke pilihan, angkat jari untuk mengetik), pop-up tombol, teks tombol besar, durasi penekanan lama, tampilkan/sembunyikan toolbar dan bar saran, mode satu tangan.

**Prediksi & saran.** Jumlah saran 2 atau 3, prediksi emoji (kata kunci Indonesia dan Inggris di `assets/emoji_keywords.txt`), saran Tempel dari teks yang baru disalin, daftar kata terlarang, kamus pribadi, pintasan teks.

**Toolbar & aksi.** Tombol titik tiga membuka panel Semua aksi. Aksi bisa ditampilkan/disembunyikan dan diurutkan: emoji, pilih semua, papan klip, editor teks, terjemahan, urungkan, ulangi, salin, potong, tempel, pengetikan suara, keyboard terpisah, ubah ukuran, mode penyamaran, ganti tema, gaya teks (huruf Unicode tebal/miring/dll.), dan panah. Panah di bar saran menyembunyikan toolbar; ikon mikrofon di bar saran memulai pengetikan suara.

**Papan klip.** Riwayat, saran Tempel, jumlah klip yang disimpan, lama simpan dalam jam, simpan klip sensitif, klip yang disematkan di atas.

**Input suara.** Memakai `SpeechRecognizer` bawaan sistem (bukan model offline buatan sendiri). Izin `RECORD_AUDIO` hanya diminta saat mikrofon pertama kali diketuk lewat layar izin transparan; ShinKey tidak menyimpan atau mengirim audio sendiri. Butuh layanan pengenal suara di perangkat (mis. dari Google); bila tidak ada, tombol memberi tahu.

**Tema.** 32 tema (0.6.1 menambah Nord, Dracula, Sakura, Senja, Matcha, Lavender, Solarized Gelap, dan Aurora bergradien; semuanya lolos tes kontras yang sama). Sebelumnya 24 tema: ditambah Dinamis Otomatis/Gelap/Terang (warna sistem Android 12+, jatuh ke Gelap/Terang di versi lama), Material Gelap/Terang, Bunga Matahari, Salju, Abu Baja, Zamrud, Gulali, Laut Dalam Terang/Gelap, Gradien (latar gradien vertikal), Konstruksi, Mocha. Semua palet diuji memenuhi target kontras yang sama; warna dinamis dikoreksi otomatis lewat `Themes.fixup`.

**Belum ada / sengaja tidak dibuat.** Inline autofill, koreksi tata bahasa dan pencarian berbasis cloud, model bahasa transformer, menyimpan gambar/tangkapan layar di papan klip, font emoji kustom, pengetikan suara multimodal, pengaturan khusus bahasa Jepang, posisi angka di layar simbol, beberapa tema kustom sekaligus, drag-and-drop pada editor aksi (diganti tombol naik/turun), dan mode melayang.

## Pengaturan realtime (0.5.0)
Perubahan pengaturan langsung diterapkan ke keyboard yang sedang aktif, tanpa menutup-membuka keyboard atau memulai ulang aplikasi.
- **Jalur state**: `Prefs` (SharedPreferences) -> `Prefs.observe` -> `ChangeBatcher` (menggabungkan perubahan beruntun jadi satu pemrosesan) -> `SettingEffects` (menentukan apa yang perlu dilakukan: gambar ulang, bangun ulang panel, segarkan saran, hitung ulang kapital, atau tidak perlu apa pun karena nilai dibaca saat dipakai) -> `KeyboardService.applyAll()`.
- Layar pengaturan dan layanan keyboard berjalan di proses yang sama dan berbagi instance SharedPreferences, jadi satu pemantau cukup. Layar pengaturan juga memantau perubahan dari keyboard (tombol split, ganti bahasa) dan memperbarui kontrolnya.
- Setiap kunci pengaturan didaftarkan di `PrefKeys` dan **wajib** punya aturan di `SettingEffects`; tes gagal bila ada pengaturan baru yang lupa diberi aturan, sehingga tidak ada pengaturan yang diam-diam butuh restart.
- Cache yang diperbaiki: foto latar di-cache dengan kunci (waktu ubah berkas, ukuran, revisi `bg_rev`); `WordStore` kini satu instance bersama (sebelumnya keyboard dan pengaturan punya cache sendiri-sendiri sehingga "hapus kata yang dipelajari" bisa hidup lagi).
- Sentuhan yang sedang berlangsung tidak dibatalkan saat hanya gaya yang berubah (hanya bila susunan tombol berubah).
- Pengaturan baru mengikuti pola ini: tambahkan kunci di `PrefKeys`, properti di `Prefs`, aturan di `SettingEffects` dan `SettingsBackup.kinds`.

## Ukuran dan bentuk (0.5.0)
- Ukuran: tinggi tombol, lebar keyboard 60-100% dengan posisi kiri/tengah/kanan (mode satu tangan), jarak dari bawah layar, ukuran huruf tombol.
- Bentuk: preset Kotak/Membulat/Kapsul dan kelengkungan sudut bebas, jarak antartombol mendatar/menurun, bayangan bawah tombol, pratinjau tombol saat ditekan.
- Pratinjau langsung di layar pengaturan memakai `KeyboardView` dan `KeyboardSetup` yang sama dengan keyboard asli. Tombol **Ubah ukuran** di toolbar membuka mode ubah ukuran di atas keyboard aktif (tarik pegangan untuk tinggi, tombol untuk lebar dan posisi).
- Tinggi total tetap dibatasi sekitar 56% tinggi layar agar kolom teks terlihat.

## Fitur lain di 0.5.0
- Susunan huruf QWERTY, QWERTZ, AZERTY, Colemak, Colemak DH, Workman, Norman (simbol tahan mengikuti posisi tombol); kolom pencarian di halaman utama pengaturan.
- Mode penyamaran: tidak mempelajari kata, tidak menyimpan email, tidak mencatat clipboard.
- Kamus pribadi: cari, hapus, dan tambah kata yang dipelajari. Pintasan teks (ketik pintasan lalu spasi diganti teks panjang; Hapus membatalkan).
- Hapus otomatis riwayat clipboard (1 jam sampai 7 hari; yang disematkan dikecualikan).
- Cadangan pengaturan (ekspor/impor JSON dengan validasi tipe; kata, clipboard, email, foto latar tidak ikut), setel ulang pengaturan, hapus semua data pribadi.
- Kekuatan getar dan suara ketukan (bunyi bawaan sistem, mengikuti pengaturan Suara sentuh Android). Izin `VIBRATE` (izin biasa, tanpa dialog) hanya dipakai untuk kekuatan getar; pada "Ikuti sistem" izin tidak dipakai.
- Aksesibilitas: setiap tombol menjadi simpul TalkBack dengan nama Indonesia (mis. "huruf kapital A", "Hapus"); tema Kontras Tinggi; ukuran huruf tombol bisa diperbesar.

## Batasan yang diketahui
Belum diverifikasi di perangkat/emulator oleh pengembang fitur ini (hanya build dan tes lewat CI): gambar popup di baris atas (butuh `clipChildren=false` pada induk), geseran pegangan ubah ukuran, perilaku TalkBack, popup aksen, geser-hapus (memakai Ctrl+Shift+Kiri/Kanan sehingga bergantung pada aplikasi tujuan), pengetikan suara, tema dinamis, dan tampilan halaman pengaturan baru. Mohon dicoba di perangkat nyata dan laporkan bila ada yang janggal.

## Tampilan (0.4.0)
- Semua ikon antarmuka (toolbar, tombol shift/hapus/enter/globe, panah, tab, panel) adalah ikon buatan sendiri yang digambar dengan Canvas (`view/Icons.kt`), bukan emoji dan bukan glyph font, sehingga sama di semua perangkat. Emoji hanya muncul sebagai isi panel emoji untuk diketik; tab kategori emoji berupa teks.
- Toolbar ringkas berisi: Emoji, Clipboard, Edit teks, Terjemahan, Split, Urungkan, Ulangi, Pengaturan. Salin/Potong/Tempel/Pilih semua ada di panel Edit teks.
- Gaya tombol seragam (sudut, jarak, elevasi tipis, umpan balik tekan); tema Gelap, Terang, Ungu Malam, AMOLED dan Custom dengan kontras yang diuji (WCAG). Warna custom yang tidak terbaca dikoreksi otomatis.
- Pengaturan dikelompokkan dalam kartu dengan deskripsi Indonesia, mengikuti mode terang/gelap sistem.
- Hapus (backspace) membuang satu karakter utuh: emoji gabungan, bendera, warna kulit, keycap tidak lagi menyisakan fragmen. Koreksi otomatis tidak pernah menyentuh kata beraksen atau non-Latin.
- Data pengguna (kata yang dipelajari, clipboard, email) tidak ikut pencadangan otomatis Android.

## Tes
`gradle testDebugUnitTest` (lokal) atau tab Actions. Tes logika murni memakai kamus asli dari aset dan gesture sintetis. `RealtimeFlowTest` memakai Robolectric (mengunduh android-all saat pertama kali dijalankan) untuk menguji alur SharedPreferences -> pemantau, reset/impor, cache latar, dan penyimpanan bersama dengan Context Android sungguhan.
Angka akurasi dari gesture sintetis hanyalah pagar regresi, bukan jaminan pada jari nyata.
