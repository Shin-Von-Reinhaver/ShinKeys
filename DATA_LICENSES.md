# Sumber data, lisensi, dan keterbatasan (kamus & model bahasa ShinKey)

File data ada di `app/src/main/assets/` dan dibuat ulang oleh `tools/build_lexicon.py`. Tidak ada data yang diambil
dari Gboard, Android, atau produk proprietary lain. Tidak ada model yang diunduh diam-diam: semua data ikut di dalam APK.

| File | Isi | Jumlah | Ukuran mentah |
|---|---|---|---|
| `lexicon_id.txt` | kata Indonesia + frekuensi (zipf×10) | 24.480 kata | 276 KB |
| `lexicon_en.txt` | kata Inggris + frekuensi (zipf×10) | 43.755 kata | 491 KB |
| `bigram_id.txt` | pasangan kata (kata sebelumnya, kata, jumlah) | 9.775 pasangan | 153 KB |
| `bigram_en.txt` | pasangan kata Inggris | 21.392 pasangan | 278 KB |

Total ±1,2 MB sebagai teks; APK memampatkannya (kamus Indonesia saja ±96 KB bila di-gzip).
Di memori kamus dimuat sekali per bahasa di thread latar, sebagai array kata terurut + array frekuensi
(pencarian awalan = pencarian biner), bukan dipindai ulang pada tiap ketukan.

## Sumber

1. **wordfreq 3.1.1** (Robyn Speer) untuk frekuensi kata (unigram), bahasa `id` dan `en`.
   Kode: Apache-2.0. Data: dapat didistribusikan ulang di bawah **CC BY-SA 4.0**, diturunkan dari sumber seperti
   Wikipedia, OpenSubtitles, Leeds Internet Corpus, ParaCrawl, Google Books Ngrams, dan SUBTLEX (untuk bahasa yang memakainya);
   daftar sumber per bahasa ada di dokumentasi wordfreq. Sitasi: Robyn Speer (2022), *rspeer/wordfreq v3.0.2*,
   Zenodo, doi:10.5281/zenodo.7199437. https://github.com/rspeer/wordfreq
2. **Universal Dependencies**, untuk hitungan bigram (hanya statistik pasangan kata, bukan teks kalimat):
   - UD Indonesian-GSD (CC BY-SA 4.0 untuk anotasi; teks asli disediakan Google "AS IS", tanpa klaim hak cipta dari Google).
     McDonald dkk. (2013), *Universal Dependency Annotation for Multilingual Parsing*, ACL.
   - UD Indonesian-CSUI (CC BY-SA 4.0). Lihat README repositorinya untuk sitasi.
   - UD English-EWT (CC BY-SA 4.0). Silveira dkk. (2014), *A Gold Standard Dependency Corpus for English*, LREC.
   https://universaldependencies.org
3. **`tools/extra_id.txt`**: daftar tulisan tangan proyek ini (hari, bulan, angka dalam kata, kata fungsi, bentuk percakapan),
   dilepas CC0. Hanya dipakai bila frekuensinya lebih tinggi dari data wordfreq.

## Lisensi file data

File `lexicon_*.txt` dan `bigram_*.txt` adalah turunan dari sumber CC BY-SA 4.0 sehingga **dilisensikan CC BY-SA 4.0**
dengan atribusi seperti di atas (https://creativecommons.org/licenses/by-sa/4.0/). Mengubah atau menyebarkan ulang file
data tersebut harus mempertahankan atribusi dan lisensi yang sama. Ini ringkasan praktis, bukan nasihat hukum.

## Penyaringan yang dilakukan

- Indonesia: hanya huruf a–z, tanpa 3 huruf sama berturut-turut, kata 1–2 huruf hanya dari daftar kecil (di, ke, se, ya, ia, ...),
  dan kata yang jelas lebih dominan sebagai kata Inggris dibuang (agar `all`, `out`, `card` tidak muncul sebagai saran Indonesia).
- Inggris: huruf a–z dengan satu apostrof (don't), kata 1–2 huruf hanya dari daftar kata Inggris yang valid.
- Bigram: hanya pasangan dengan jumlah ≥ 2, kedua kata ada di kamus, tanda baca pemutus rantai, `<s>` = awal kalimat.

## Cara memperbarui

```bash
pip install wordfreq==3.1.1
# letakkan file .conllu dari repo UniversalDependencies (id_gsd, id_csui, en_ewt) di satu folder
python3 tools/build_lexicon.py --corpus /folder/conllu --out app/src/main/assets
```bash
Tambah kosakata Indonesia sendiri di `tools/extra_id.txt` lalu jalankan ulang skrip.

## Morfologi Bahasa Indonesia

`IndonesianMorphology` mengenali bentuk berimbuhan (di-, ber-, ter-, meN-, peN-, per-, ke-an, -kan, -i, -an, -nya, -lah, dst.
dengan luluh k/p/t/s) HANYA untuk menahan koreksi otomatis pada bentuk turunan yang sah. Ia tidak membuat atau menyarankan kata baru.
Kata dasar harus ada di kamus dengan frekuensi cukup (zipf ≥ 3,5). Di korpus UD, dari 1.612 kata yang tidak ada di kamus
(bukan nama/angka), 318 dikenali sebagai bentuk turunan; sisanya umumnya kata serapan/teknis.

## Keterbatasan yang jujur

- Frekuensi berasal dari korpus web/subtitle/Wikipedia: ada nama, kata serapan, dan bentuk tidak baku yang ikut ranking.
  Ini bukan kamus baku seperti KBBI dan tidak lengkap untuk kata jarang atau slang baru.
- Model bigram dilatih dari korpus kecil (±130 ribu token Indonesia, ±250 ribu token Inggris); konteks hanya membantu untuk
  pasangan yang umum. **Trigram sengaja tidak dibuat**: korpus ini terlalu kecil sehingga trigram hanya menghafal kalimat.
- Kualitas swipe dan prediksi bergantung pada cakupan kosakata, frekuensi, konteks, dan pengujian pada jari serta perangkat nyata.
  ShinKey tidak setara Gboard.
