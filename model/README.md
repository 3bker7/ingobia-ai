# The trained command model

Everything here is the model agent's work, shipped as it was handed over. The app runs the Java port in
`src/ai/ingobia/voice/IngobiaModel.java`, which reproduces the Python to the digit; the Python is the source
of truth and is kept so the port can be re-checked rather than trusted.

| file | what it is |
| --- | --- |
| `ingobia_model.py` | The source of truth: `norm()`, `h()`, `token_buckets()`, `feats()` and the score. Any question about what the phone should compute is answered here. |
| `final_run.py` | The training run and the export block that writes `model.bin`. |
| `gen.py` | How the training corpus was generated. |
| `correct.py` | The corrector's Python, which `Corrector.java` ports. |
| `MODEL-REPORT.md` | The model agent's report: what it measured and where it wins. |
| `ROUTE-KNOWLEDGE.md` | What it learned about routes, kept for the route work. |

The shipped artefacts are next to the app's other assets, not in this folder:

* `assets/model.bin` — 596,095 bytes, the exported int8 table. Header `INGB`, then the bucket exponent, the
  class count, `MAXF` and one zero byte; then per class a float32 scale, an int32 count, that many int32
  buckets and that many int8 weights, all little-endian. The bucket exponent is 18, so 262,144 buckets, and
  the class order is `LABELS` in `ingobia_model.py`.
* `assets/lexicon-words.tsv` and `assets/bigrams.tsv` — the corrector's two data files (16,215 words, 15,181
  pairs). Named `lexicon-words.tsv` so it is never confused with the app's own `assets/lexicon.tsv`.

The classifier is off by default (`trained_on`) and the corrector is off by default (`correct_on`). Both are
on the developer screen only. When the classifier is on and its confidence is under the threshold, or the
answer took longer than the budget, or the phone reports a severe thermal state, the rules answer instead and
the log line says which path answered, how long it took and what the model's score was.
