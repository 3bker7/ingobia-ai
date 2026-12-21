#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Real Egyptian speech from an open dataset, harvested the same way as the transcripts.

Main's instruction, 21 December: try the open corpora before walking YouTube video by video, and read the licence
first - anything whose licence is not clear is dropped. This pages the HuggingFace datasets server (no account, no
token), keeps only datasets whose card names a licence, and passes every row through the same filter as
tools/real_speech.py: a fragment that opens with a command verb, cut at a filler or another verb, five words at most,
labelled by that verb's own family.

Usage:
    python3 tools/hf_speech.py OUT.tsv DATASET[:SPLIT] ROWS [DATASET[:SPLIT] ROWS ...]

Every row written carries the dataset, the split, the video it came from and the licence, so a row can always be
traced back to where it was read and under which licence.
"""
import json
import sys
import urllib.request

sys.path.insert(0, "tools")
import real_speech as R  # noqa: E402  the same filter, the same verb table

API = "https://datasets-server.huggingface.co"
CARD = "https://huggingface.co/api/datasets/"
PAGE = 100


def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "IngobiaAI/8.37 (+https://3bker7.github.io/ingobia-ai/)"})
    with urllib.request.urlopen(req, timeout=45) as r:
        return json.loads(r.read().decode("utf-8", "ignore"))


def licence(dataset):
    try:
        d = get(CARD + dataset)
    except Exception:
        return ""
    card = d.get("cardData") or {}
    lic = card.get("license") or ""
    if isinstance(lic, list):
        lic = ",".join(lic)
    return (lic or "").strip()


def rows(dataset, split, count):
    out, offset = [], 0
    while len(out) < count:
        url = "%s/rows?dataset=%s&config=default&split=%s&offset=%d&length=%d" % (API, dataset, split, offset, PAGE)
        try:
            d = get(url)
        except Exception as e:
            print("  stop at offset %d: %s" % (offset, e))
            break
        got = d.get("rows") or []
        if not got:
            break
        for r in got:
            row = r.get("row") or {}
            text = row.get("text") or row.get("transcript") or row.get("sentence") or ""
            vid = row.get("video_id") or row.get("id") or row.get("audio_file") or ""
            if text:
                out.append((str(text), str(vid)))
        offset += len(got)
        if offset >= (d.get("num_rows_total") or 0):
            break
    return out[:count]


def main(argv):
    if len(argv) < 3:
        print(__doc__)
        return 2
    dest, pairs = argv[0], argv[1:]
    written, seen = [], set()
    sources = []
    for i in range(0, len(pairs) - 1, 2):
        spec, count = pairs[i], int(pairs[i + 1])
        dataset, _, split = spec.partition(":")
        split = split or "train"
        lic = licence(dataset)
        print("%s [%s]: licence %r" % (dataset, split, lic))
        if not lic or lic.lower() in ("other", "unknown"):
            print("  dropped: no clear licence")
            continue
        sources.append((dataset, split, lic))
        got = rows(dataset, split, count)
        print("  %d row(s) read" % len(got))
        for text, vid in got:
            found = []
            R.harvest(text, "%s:%s:%s" % (dataset, split, vid), found)
            for intent, sentence, url in found:
                if sentence in seen:
                    continue
                seen.add(sentence)
                written.append((intent, sentence, url, lic))
    header = ("# Real Egyptian speech, harvested from open datasets (HuggingFace), not generated.\n"
              "# Every row is a fragment of a transcript that is published openly, cut at a command verb, five words at\n"
              "# most, labelled by that verb's own family - a fragment whose verb does not decide is not here.\n"
              "# Licence read before use; a dataset whose card names no licence, or names it 'other', is dropped.\n")
    for dataset, split, lic in sources:
        header += "#   source: %s (%s) - licence %s\n" % (dataset, split, lic)
    header += "# Columns: kind \t intent \t sentence \t dataset:split:video (licence)\n"
    with open(dest, "w", encoding="utf-8") as f:
        f.write(header)
        for intent, sentence, url, lic in written:
            f.write("real\t%s\t%s\t%s (%s)\n" % (intent, sentence, url, lic))
    print("written: %s (%d rows)" % (dest, len(written)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
