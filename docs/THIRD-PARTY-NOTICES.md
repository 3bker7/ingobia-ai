# Third-party notices

The app ships one thing it did not make: the Arabic OCR model, downloaded on his say-so rather than bundled.

## tesseract-ocr/tessdata_fast — `ara.traineddata`

- Source: https://github.com/tesseract-ocr/tessdata_fast (`ara.traineddata`, the fast integer LSTM model for Arabic)
- Licence: Apache License 2.0. The full text ships with this notice as `docs/THIRD-PARTY-APACHE-2.0.txt`, and it is the
  licence file from that repository, not a paraphrase.
- Copyright: the Tesseract OCR project authors. The repository's own `LICENSE` carries the Apache 2.0 text and names no
  individual holder, so this notice does not invent one.
- What the app does with it: downloads it when he asks for picture reading, and refuses to use a download whose size or
  SHA-256 is not the one pinned in `PictureRead.java` (`MODEL_SHA256`, `MODEL_BYTES`).

Apache 2.0 section 4 requires that a redistribution carry the licence and preserve notices. Shipping the licence text
with the app is the part that was missing until now; an attribution line inside the app itself is still to do, and is
listed as such in plan row 27's result.

## Everything else in `assets/`

The lexicons, bigram tables, app dictionary, held-out and coverage sets, the digit net and its JSON were produced in
this project. Their provenance is recorded by hash in `test/AssetProvenanceTest`, which fails if a shipped model file
changes without the record changing with it.

## The app's own licence

There is no `LICENSE` file for the app's own code. That is a decision for the owner, not for this repository to make:
without one, the code is all rights reserved by default, which is a legal position rather than an oversight. It is
recorded here so that nobody adds a licence on his behalf.
