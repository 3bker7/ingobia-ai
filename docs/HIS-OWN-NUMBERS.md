# His own data, in two columns

Row 32, measured 14 December 2026 by `test/HisOwnTest.java` on the shipped assets, off the phone.

The reason this document exists: one figure is not an answer. There are two questions and they are not the same number.

- **We help him** — his command is understood, his app name is found, his own misspelling is fixed.
- **We hurt him** — a sentence he said correctly comes back changed.

A high help figure with a hurt figure above zero is worse than a lower help figure with none, because the hurt is the one he cannot see. The app quietly edits what he said, and nothing on the screen tells him.

So the hurt column is asserted at zero in the suite. The help column is printed, by kind, and never averaged.

## The table

| Kind | Measure | Result |
| --- | --- | --- |
| **We hurt him** | his 65 correct sentences, changed | **0 of 65** |
| | his real messages marked "must be left alone", changed | **0 of 2** |
| **We help him** | his commands, the pipeline as it runs (parser first, model only when the parser does not) | **172 of 172** understood |
| | his commands, trained model (one switch away) | **164 of 172** understood |
| | app names he would say, resolved to a package | **34 of 34** |
| | his own misspellings, fixed to the app he meant | **7 of 8** (1 known gap) |

The pipeline understands all 172. The trained model alone understands 164 of them: CALL 43/44, SEND 26/27, OPEN 30/32, SEARCH 16/17, CALC 4/5, TIMER 3/4, CALENDAR 4/5, and 7/7 on STATUS, TORCH, ALARM, REMIND, NOTE and VOLUME.

## What the two columns say together

The pipeline understands all 172 commands the app teaches and damages nothing he said correctly. The trained model understands 164 and damages nothing either. On his own material the rules are ahead of the model, which is worth knowing before anyone makes the model the default.

Two gaps were found on the first run of this measurement, and both were fixed rather than written down as numbers:

- **«يوتيوب» on its own**, taught as OPEN: the parser returned nothing. A bare app name with no verb is how a person asks for an app, and the name was already in the table. The parser now asks the app-name table when nothing else matched (`CommandParser.bareAppName`), and `test/BareAppTest.java` walks **every** single-word app name in the shipped table rather than the one that was noticed: 24 of 24 open when said alone, and with no table loaded a bare name stays unknown instead of guessing.
- **«شغل النور»**, taught as TORCH: the parser claimed it as OPEN before the capability table was consulted, so it would have looked for an app called النور. `parseOpen` now checks `Utilities.capability` first, which is what the intent path did all along.

The one misspelling not fixed is **«واص ب»** for واتساب, marked in the data as a known gap: it needs a phonetic key index, which the engine does not have. It is printed on every run so it cannot be forgotten, and it is not counted as fixed.

## What these numbers are not

- They are not accuracy on the language. They are accuracy on **his** material: his sentences, his app names, his misspellings. That is the point of the row.
- The command set is the app's own teaching set, 172 phrases, which is the closest thing in the tree to how he talks but is not his speech. `docs/EXTERNAL-COMPARE-2026-12-14.md` carries the one measurement taken on sentences written in his dialect: **8 of 40 came out as meant, 32 of 40 with no damage.** Both of those are the numbers to quote, and neither is "accuracy".
- The hurt column covers the corrector. A command understood as the wrong intent is a hurt of a different kind, and it is measured by the per-intent misses above: 1 of 172 for the rules, 8 of 172 for the model.

## How to reproduce

    ./build.sh --no-native
    ./test/run.sh            # HisOwnTest runs inside the suite

`test/HisOwnTest.java` loads the same assets the phone loads, the same untrusted list, and the same app-name tables, and prints the table above. The assertions are the hurt column at zero and the set sizes, not the help figures: a help figure that drops is a fact to look at, not a red suite that everyone learns to ignore.
