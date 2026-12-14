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
| **We help him** | his commands, rules engine (the shipped default) | **171 of 172** understood |
| | his commands, trained model (one switch away) | **164 of 172** understood |
| | app names he would say, resolved to a package | **34 of 34** |
| | his own misspellings, fixed to the app he meant | **7 of 8** (1 known gap) |

Per intent, rules then model: CALL 44/44 and 43/44, SEND 27/27 and 26/27, STATUS 7/7 and 7/7, OPEN 31/32 and 30/32, SEARCH 17/17 and 16/17, TORCH 8/8 and 8/8, CALC 5/5 and 4/5, ALARM 7/7 and 7/7, TIMER 4/4 and 3/4, REMIND 6/6 and 6/6, NOTE 6/6 and 6/6, CALENDAR 5/5 and 4/5, VOLUME 4/4 and 4/4.

## What the two columns say together

The rules engine understands 171 of the 172 commands the app teaches and damages nothing he said correctly. The trained model understands 164 and damages nothing either. On his own material the rules are ahead of the model, which is worth knowing before anyone makes the model the default.

The one command the rules miss is **«يوتيوب»** on its own, taught as OPEN: the parser returns nothing. It is a bare app name with no verb, which is how he would actually ask for an app, and the app has the name in its table. That is a real gap and it is one row, not a pattern.

The one misspelling not fixed is **«واص ب»** for واتساب, marked in the data as a known gap: it needs a phonetic key index, which the engine does not have. It is printed on every run so it cannot be forgotten, and it is not counted as fixed.

## What these numbers are not

- They are not accuracy on the language. They are accuracy on **his** material: his sentences, his app names, his misspellings. That is the point of the row.
- The command set is the app's own teaching set, 172 phrases, which is the closest thing in the tree to how he talks but is not his speech. `docs/EXTERNAL-COMPARE-2026-12-14.md` carries the one measurement taken on sentences written in his dialect: **8 of 40 came out as meant, 32 of 40 with no damage.** Both of those are the numbers to quote, and neither is "accuracy".
- The hurt column covers the corrector. A command understood as the wrong intent is a hurt of a different kind, and it is measured by the per-intent misses above: 1 of 172 for the rules, 8 of 172 for the model.

## How to reproduce

    ./build.sh --no-native
    ./test/run.sh            # HisOwnTest runs inside the suite

`test/HisOwnTest.java` loads the same assets the phone loads, the same untrusted list, and the same app-name tables, and prints the table above. The assertions are the hurt column at zero and the set sizes, not the help figures: a help figure that drops is a fact to look at, not a red suite that everyone learns to ignore.
