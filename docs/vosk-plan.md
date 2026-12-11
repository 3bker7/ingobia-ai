# Vosk as the primary engine — phase (أ)

Measured, not estimated. Numbers in the report to main.

## The pack (split for GitHub Pages: no single file over 90 MB)

Whole file: `vosk-model-small-ar-0.3.zip`
- bytes: 104,351,896
- sha256: `8696c91f39ec67a08c513845cfac26dbd4e81937be4fba25233e6c5435c18ca9`
- unpacked on the phone: 288 MB

Parts to host under `models/vosk/`:

| part | bytes | sha256 |
| --- | --- | --- |
| `part0` | 52,000,000 | `988815ee5e598608c2e603c6141ddbfb262f6611c4f773d7d5aa1ad8b134b675` |
| `part1` | 52,000,000 | `344ed6c16bb1c995a8b20f301eb9afc2ba30e906c05d08ac60a77df74e9f4850` |
| `part2` | 351,896 | (computed at build time) |

Reassembly is byte-identical to the whole file (checked with `cmp`).

## Steps

1. `Pack` gains a second download: parts fetched in order, each resumable on its own, one
   percentage for the whole thing, sha256 of the joined file checked before any unzip,
   then unzip into `filesDir/vosk/`. Not enough space → say so before starting.
2. `libvosk.so` (arm64 only) + the `org.vosk` classes from the AAR inside the APK.
3. `VoskEngine`: streaming `AudioRecord` → `Recognizer.AcceptWaveform`, stop on silence,
   hard ceiling; the recogniser is built with a JSON grammar.
4. `Dict`: command phrases + contact names (Arabic, Latin, Franco) + installed app names,
   rebuilt when contacts or apps change.
5. A name one or two letters from another name in the dictionary goes to «هو ده؟».
6. Words the model does not know («سبوتيفاي») are mapped to a known form or refused, and the
   refused word is logged.
7. Re-run the 30-command benchmark, the three silences and بابا/ماما.
