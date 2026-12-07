#!/usr/bin/env python3
"""
Membangun aset kamus ShinKey (app/src/main/assets):
  lexicon_id.txt, lexicon_en.txt   -> kata<TAB>zipf*10   (diurutkan dari yang paling sering)
  bigram_id.txt,  bigram_en.txt    -> kata_sebelumnya<SPASI>kata<SPASI>jumlah  ("<s>" = awal kalimat)

Sumber (lihat DATA_LICENSES.md):
  - wordfreq 3.1.1 (Robyn Speer), kode Apache-2.0, data CC BY-SA 4.0      -> frekuensi kata (unigram)
  - UD Indonesian-GSD, UD Indonesian-CSUI, UD English-EWT, CC BY-SA 4.0   -> hitungan bigram
  - tools/extra_id.txt (ditulis proyek ini, CC0)                         -> hari, bulan, angka, kata fungsi

Pemakaian:
  pip install wordfreq==3.1.1
  # taruh file *.conllu dari repo UniversalDependencies di folder CORPUS_DIR (lihat di bawah)
  python3 tools/build_lexicon.py --corpus /path/ke/conllu --out app/src/main/assets
"""
import argparse, collections, os, re
from wordfreq import top_n_list, zipf_frequency

ID_TWO = {"di", "ke", "se", "ya", "ia", "ku", "mu", "si", "ah", "oh", "eh", "ga", "ni", "tu", "lu", "lo", "gw", "yo"}
EN_TWO = set("am an as at be by do go he hi if in is it me my no of oh ok on or so to up us we ah ax ex ox pi".split())
EN_ONE = {"a", "i"}


def read_extra(path):
    out = {}
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        w, z = line.split("\t")
        out[w] = max(out.get(w, 0), int(z))
    return out


def build_id(extra):
    words = {}
    for w in top_n_list("id", 40000):
        if not re.fullmatch(r"[a-z]+", w) or len(w) > 22 or re.search(r"(.)\1\1", w):
            continue
        if len(w) == 1 or (len(w) == 2 and w not in ID_TWO):
            continue
        zi, ze = zipf_frequency(w, "id"), zipf_frequency(w, "en")
        if ze > zi and w not in extra:      # dominan Inggris: bukan kosakata Indonesia
            continue
        words[w] = round(zi * 10)
    for w, z in extra.items():
        words[w] = max(words.get(w, 0), z)
    return words


def build_en():
    words = {}
    for w in top_n_list("en", 45000):
        if not re.fullmatch(r"[a-z]+(?:'[a-z]+)?", w) or len(w) > 22 or re.search(r"(.)\1\1", w):
            continue
        if len(w) == 1 and w not in EN_ONE:
            continue
        if len(w) == 2 and w not in EN_TWO:
            continue
        words[w] = round(zipf_frequency(w, "en") * 10)
    return words


def sentences(conllu_paths):
    for p in conllu_paths:
        sent, skip_to = [], 0
        for line in open(p, encoding="utf-8"):
            line = line.rstrip("\n")
            if not line:
                if sent:
                    yield sent
                sent, skip_to = [], 0
                continue
            if line.startswith("#"):
                continue
            c = line.split("\t")
            idx = c[0]
            if "." in idx:
                continue
            if "-" in idx:                      # token multikata: pakai bentuk permukaan, lewati bagiannya
                skip_to = int(idx.split("-")[1])
                sent.append((c[1].lower(), c[3]))
                continue
            if skip_to and int(idx) <= skip_to:
                continue
            sent.append((c[1].lower(), c[3]))
        if sent:
            yield sent


def bigrams(conllu_paths, vocab, min_count=2):
    cnt = collections.Counter()
    for s in sentences(conllu_paths):
        prev = "<s>"
        for form, upos in s:
            if upos in ("PUNCT", "SYM", "X") or not re.fullmatch(r"[a-z]+(?:'[a-z]+)?", form):
                # tanda baca penutup kalimat = batas kalimat, lainnya memutus rantai
                prev = "<s>" if form in (".", "!", "?") else None
                continue
            if form not in vocab:
                prev = None
                continue
            if prev is not None:
                cnt[(prev, form)] += 1
            prev = form
    return [(a, b, n) for (a, b), n in cnt.items() if n >= min_count]


def write_lex(path, words):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        for w, z in sorted(words.items(), key=lambda kv: (-kv[1], kv[0])):
            f.write(f"{w}\t{z}\n")


def write_bi(path, rows):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        for a, b, n in sorted(rows, key=lambda r: (-r[2], r[0], r[1])):
            f.write(f"{a} {b} {n}\n")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--corpus", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--extra", default=os.path.join(os.path.dirname(__file__), "extra_id.txt"))
    a = ap.parse_args()
    cp = lambda n: os.path.join(a.corpus, n)

    lid = build_id(read_extra(a.extra))
    len_ = build_en()
    write_lex(os.path.join(a.out, "lexicon_id.txt"), lid)
    write_lex(os.path.join(a.out, "lexicon_en.txt"), len_)

    id_files = [cp(f) for f in ("id_gsd-ud-train.conllu", "id_gsd-ud-dev.conllu", "id_gsd-ud-test.conllu",
                                "id_csui-ud-train.conllu", "id_csui-ud-test.conllu")]
    en_files = [cp(f) for f in ("en_ewt-ud-train.conllu", "en_ewt-ud-dev.conllu", "en_ewt-ud-test.conllu")]
    bid = bigrams(id_files, lid)
    ben = bigrams(en_files, len_)
    write_bi(os.path.join(a.out, "bigram_id.txt"), bid)
    write_bi(os.path.join(a.out, "bigram_en.txt"), ben)
    print("lexicon id/en:", len(lid), len(len_), " bigram id/en:", len(bid), len(ben))
