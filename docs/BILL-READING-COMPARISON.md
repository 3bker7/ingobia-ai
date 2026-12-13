# Which route reads a bill: the table, with its gaps named

13 December 2026. The question is not which engine wins; it is which route applies to which situation, and the
ladder in `BILL-READING-ROUTES.md` decides that at run time. This is what each route costs and what it can
actually read, with the numbers that were checked and the ones that were not.

## The table

| Route | Situation it serves | Reads Arabic printed text | Arabic-Indic digits ٠١٢٣٤٥٦٧٨٩ | Licence | Size on the phone | Works with no network | Speed |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1. Words already on the screen (accessibility walk, `ScreenText` → `BillText`) | the bill is open in an app or a page | yes, it is the app's own text, no recognition at all | yes, they are characters like any other | none needed, it is our code | 0 bytes | yes | milliseconds; the same walk the app already does before a tap |
| 2a. Google ML Kit Text Recognition v2 (on-device, bundled) | a photo or a screenshot | **no.** The published language list covers Latin, Chinese, Devanagari, Japanese and Korean; Arabic is not in it, supported, experimental or mapped | no | ML Kit terms | the bundled model adds several MB per script | yes | fast |
| 2b. Tesseract with `ara` (tessdata_fast), via a JNI wrapper | a photo of a printed bill | yes, that is what the `ara` model is for; accuracy on a photographed receipt is unmeasured here | unverified — the model's character set includes them, but whether they come out as ٠-٩ on his receipts has to be measured | Apache-2.0 (Tesseract and tessdata_fast) | `ara.traineddata` is 1,432,056 bytes; the wrapper's native libraries add a few MB per ABI (unmeasured) | yes | slower than ML Kit; a page takes noticeably longer than a screen read |
| 2c. Cloud OCR (Google Vision, Azure, an LLM vision call) | — | yes | yes | commercial | 0 bytes | **no** | fast |
| 3. Nothing readable | a blank or unreadable image | — | — | — | 0 | — | the amount comes from him |

## What the table decides

- Rung 1 stays the default and the fastest: when the words are already on the screen there is nothing to
  recognise, and the bill ladder already uses it.
- Rung 2 has one real on-device candidate for Arabic: Tesseract with `ara`. ML Kit is out on the language list,
  not on cost or speed. Cloud OCR is out on the rule that nothing leaves the phone.
- The size is affordable: `ara.traineddata` at 1.4 MB plus a wrapper's native libraries leaves the 9.5 MB app
  far inside the 200 MB ceiling, and the engine can be an optional download he chooses rather than something
  bundled.

## The gaps, named

1. **Arabic-Indic digits through Tesseract**: not measured. This is the number that decides whether the route
   works at all for Egyptian receipts, and it needs real receipts, not a benchmark image.
2. **Accuracy on a photographed receipt**: not measured. Printed bills with a clean layout are the easy case;
   a crumpled thermal receipt is the hard one, and the ladder's rung 3 exists because of it.
3. **Wrapper size per ABI**: not measured. `tess-two` and `Tesseract4Android` differ; whichever is chosen, the
   per-ABI number goes in this table before it ships.
4. **Speed on his phone**: unmeasured; no device run yet (row 49).

## What is not a candidate, and why

- Sending the picture to any service: the rule is that his money data stays on the phone.
- A model that needs the network at read time: same rule.
- Any engine that breaks the 200 MB ceiling as the default: it can exist as a download he chooses, never as
  something that makes the app too big to install.

## Next

Build rung 2 with Tesseract `ara` behind the same `BillText`, and measure gaps 1 and 2 on real receipts before
calling it done. Until then, a picture is rung 3: the app says it cannot read it and takes the amount from him.
