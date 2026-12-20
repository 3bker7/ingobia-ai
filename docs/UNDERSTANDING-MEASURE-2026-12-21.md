# Understanding: measurement change, 21 December 2026 (Cairo)

The 46 original sentences and their intent labels did not change. `UnderstandingTest` now runs them through the shared `ShippedPath` desktop simulation used by the release regression checks. It does not run Android actions or check that an action reached the phone. The clock is fixed to 19 December 2026, 15:00 Cairo. The split against the same reference files helps describe the sample; none of the rows is a fresh blind test.

The current report shows the recognized intent and the resulting response route separately. A recognized reminder can ask for its time. A recognized torch request can be blocked because the user attached a condition. Neither is a completed device action. An unresolved intent is not scored right based on a guess about why the app asked.

## Historical snapshot, frozen

Source: release 8.21 (commit `794a0e2`), suite segment 2 log, 21 December 2026 at 01:17 Cairo. The former test used its own shorter path and had different scoring. These numbers are recorded for history, not used as a baseline for a percentage improvement against the unified test.

| Former category | Rows | Right | Wrong | Asked | Silent |
|---|---:|---:|---:|---:|---:|
| Phrase | 27 | 21 | 1 | 5 | 0 |
| Ambiguous | 9 | 0 | 0 | 9 | 0 |
| Composed | 10 | 7 | 1 | 2 | 0 |
| Found in reference text | 8 | 6 | 0 | 2 | 0 |
| Not found in reference text | 38 | 22 | 2 | 14 | 0 |
| Composed, not found in reference text | 9 | 6 | 1 | 2 | 0 |

The former test labeled `ما تنساني أروح للدكتور` as a note and `شغل الكشاف لما أخرج` as app opening. It printed 75% for the 8 reference rows and 57% for the other 38 rows. Those labels and percentages are retired, not silently replaced in past reports.
