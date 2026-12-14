# Ingobia AI — the documents

Every document here is dated and answers one question. Start at this page: one line per file, so a person
can find the thing they need without reading everything.

The repo is the memory. A change that matters gets a line in the right file in the same commit as the
change, not later.

| document | what it answers |
| --- | --- |
| [INGOBIA-BRAIN-AR.md](INGOBIA-BRAIN-AR.md) | الذاكرة: إيه اللي بيتسجل في كل خطوة، وإزاي بيتجمع في سلسلة فيكتور، وإزاي الـRAG بيشتغل على كل سلسلة. |
| [AUDIT-2026-12-12.md](AUDIT-2026-12-12.md) | The external audit of 5.33: all seventeen findings, and how each one was closed, with the test that holds it. |
| [MODEL-2026-12-12.md](MODEL-2026-12-12.md) | The trained command model: what it is, the port, the measured numbers, and the three switches that keep it off. |
| [ROUTES-2026-12-12.md](ROUTES-2026-12-12.md) | What we know about routes inside apps, and the stopping rule: a plan ends where his sentence ends. |
| [SIZE-2026-12-12.md](SIZE-2026-12-12.md) | Two packs chosen at run time, the compression candidates with what each costs, the Android 9 floor, and what is measured and what is not. |
| [DEVICE-2026-12-12.md](DEVICE-2026-12-12.md) | The phone this is built for: Oppo A1k, Android 9, ColorOS, and which numbers elsewhere are optimistic because they were reasoned against a faster phone. |
| [DECISIONS-2026-12-12.md](DECISIONS-2026-12-12.md) | The owner's decisions and the reason for each, in his words where they exist. |
| [OPEN-PROBLEMS-2026-12-12.md](OPEN-PROBLEMS-2026-12-12.md) | What is still unsolved, wrong, or waiting on a phone. |
| [LICENCES.md](LICENCES.md) | Every external thing we ship or call: name, URL, licence, and exactly what we took. |
| [model-reports/MODEL-REPORT.md](model-reports/MODEL-REPORT.md) | The model agent's own report, committed as it wrote it. |
| [model-reports/ROUTE-KNOWLEDGE.md](model-reports/ROUTE-KNOWLEDGE.md) | The model agent's route knowledge, committed as it wrote it. |
| [model-reports/eval-3axis-scored.tsv](model-reports/eval-3axis-scored.tsv) | The scored three-axis comparison against ChatGPT and Gemini: indicative, not a benchmark — 23 items, one run each, and the caveat travels with the file. |
| [model-reports/FINAL-SUMMARY.md](model-reports/FINAL-SUMMARY.md) | The model agent's own account of everything it built: the numbers, the numbers it does not trust, the licence fail list, and how to reproduce it. |
| [AGENT-DIGEST-2026-12-12.md](AGENT-DIGEST-2026-12-12.md) | The survey agent's digest: what the open Android agent projects teach, and the eight rules we build ourselves. |
| [AGENT-METHODS-2026-12-12.md](AGENT-METHODS-2026-12-12.md) | The ten agent patterns, which we run, which we refuse and why, and the experiments a new one must pass first. |
| [AGENT-RESEARCH-2026-12-12.md](AGENT-RESEARCH-2026-12-12.md) | Twenty-four papers: what each measured, what it needed, and what survives a phone, no network, 200 MB and Egyptian Arabic. |
| [MODEL-PRINCIPLES-2026-12-12.md](MODEL-PRINCIPLES-2026-12-12.md) | How the model is built and judged, including two admissions about our own work: we split by row rather than by template family, and the pinned 77/80 is now a validation set, not a test set. |
| [APP-LIST-2026-12-12.md](APP-LIST-2026-12-12.md) | The grounded app rankings: 171 rows, 157 verified packages, with the method stated. |
| [AGENT-SCREEN-2026-12-12.md](AGENT-SCREEN-2026-12-12.md) | The screen-reading design: proximity refusal, container filtering, the knowledge base with its numbers and states, coverage without a catalogue, the OCR pass marks fixed in advance, and dynamic routes. |
| [LEARNING-LOOP-2026-12-12.md](LEARNING-LOOP-2026-12-12.md) | The learning loop: what a change is allowed to move, and the three first changes in order. |
| [CYCLES.md](CYCLES.md) | Every change with the number it had to move, before and after, starting from the measured baseline of 2026-12-12. |
| [FLOW-NOTES-2026-12-12.md](FLOW-NOTES-2026-12-12.md) | The flow notes: how the app finds its way on a screen it has never seen, and the rules a note may not break. |
| [DEVICE-CHECKS.md](DEVICE-CHECKS.md) | The working list: 32 checks in four groups, with what each asserts, what to feed it, and what passing and failing look like. S1-S9 run today with no device. |
| [ROUTES-UNVERIFIED-2026-12-12.md](ROUTES-UNVERIFIED-2026-12-12.md) | Candidate routes from the model agent, all marked unverified: a candidate becomes a stored route only after a run whose every expectation was met. |
| [UI-GRAMMAR-2026-12-12.md](UI-GRAMMAR-2026-12-12.md) | The screen design: fifteen elements with what each affords and never does, the composition rules, the eight-step reasoning from a screen to one action, and the act/ask/refuse conditions. |
| [REASONING-FORMAT-2026-12-12.md](REASONING-FORMAT-2026-12-12.md) | Ten ordered steps with stop conditions and budgets, and the budget split: the first three inside the 120 ms language layer, everything after his press may take seconds. |
| [TERMINOLOGY-2026-12-12.md](TERMINOLOGY-2026-12-12.md) | What a word on a screen means: a term is never mapped by itself, a term that differs between two apps is flagged rather than resolved, and Back is the example that proves it. |
| [SETTINGS-CONTROL-2026-12-12.md](SETTINGS-CONTROL-2026-12-12.md) | How each phone setting is changed: an API where one exists, a panel where none does, and the constraints-first decision that has no best-available fallback. |
| [AGENT-REPORT-AR.md](AGENT-REPORT-AR.md) | The build history in Arabic, written for the owner. |
| [FAILURE-MODES-AR.md](FAILURE-MODES-AR.md) | How each part of the app can fail, in Arabic. |
| [GRAMMAR-MEASUREMENT-AR.md](GRAMMAR-MEASUREMENT-AR.md) | What the grammar parser was measured on, in Arabic. |
| [LAYERS-AR.md](LAYERS-AR.md) | The layers of the pipeline, in Arabic. |
| [PACK-AR.md](PACK-AR.md) | The offline Arabic pack: how it downloads, resumes and verifies. |
| [TEST-REPORT-AR.md](TEST-REPORT-AR.md) | What the test suite covers, in Arabic. |
| [JOURNAL-AR.md](JOURNAL-AR.md) | The running journal. |
| [vosk-plan.md](vosk-plan.md) | The plan for the offline recogniser. |

## The two reports that are not ours

`model-reports/` holds the model agent's reports. They are committed as it wrote them, not edited into our
voice: if a number in them disagrees with a number here, the disagreement is real and belongs in
OPEN-PROBLEMS, not in a silent edit.
