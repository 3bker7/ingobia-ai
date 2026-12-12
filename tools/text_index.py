"""Build the text engine's assets from the shipped corpus.

Three files, all generated, never hand-edited:

  assets/words-sorted.tsv   the full lexicon, sorted by word, for validation by binary search only
  assets/hot-words.tsv      the words a candidate can be generated from (count >= HOT_MIN_COUNT), sorted
  assets/hot-index.tsv      delete-key -> hot word, one pair per line, sorted by key

The full lexicon is never used to generate a candidate: 16,215 words is a long tail, and a candidate drawn
from it is a word the app has no business putting in a sentence. It only answers "is this a real word".
"""

import sys

HOT_MIN_COUNT = 20
OUT_WORDS = 'assets/words-sorted.tsv'
OUT_HOT = 'assets/hot-words.tsv'
OUT_INDEX = 'assets/hot-index.tsv'


def main():
    words = []
    with open('assets/lexicon-words.tsv', encoding='utf-8') as f:
        for line in f:
            line = line.rstrip('\n')
            if not line:
                continue
            parts = line.split('\t')
            if len(parts) < 2:
                continue
            try:
                n = int(parts[1].strip())
            except ValueError:
                continue
            words.append((parts[0], n))

    words.sort(key=lambda w: w[0])
    with open(OUT_WORDS, 'w', encoding='utf-8') as f:
        for w, n in words:
            f.write('%s\t%d\n' % (w, n))

    hot = [(w, n) for w, n in words if n >= HOT_MIN_COUNT]
    with open(OUT_HOT, 'w', encoding='utf-8') as f:
        for w, n in hot:
            f.write('%s\t%d\n' % (w, n))

    pairs = []
    for w, _n in hot:
        for i in range(len(w)):
            pairs.append((w[:i] + w[i + 1:], w))
    pairs.sort()
    with open(OUT_INDEX, 'w', encoding='utf-8') as f:
        for k, w in pairs:
            f.write('%s\t%s\n' % (k, w))

    print('words=%d hot=%d index_pairs=%d hot_min=%d' % (len(words), len(hot), len(pairs), HOT_MIN_COUNT))
    if len(words) < 1000 or len(hot) < 100 or len(pairs) < 1000:
        print('the generated assets look wrong: refusing')
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
