# Code review — plan row 28

Outside reader: Gemini, in the session already used on this project, 14 December 2026 (the DeepSeek session on the
same browser was signed out, so the review went to the second reader). It was given `docs/CODE-REVIEW-PACKAGE.md`, the
three tap-decision files, and the first sixty lines of the dead-method list. Its reply follows verbatim; our
verification is underneath.

## What we checked in the tree

- **Its second finding holds.** `SafetyGate.java:167` compares packages with `expectedPkg.equals(foregroundPkg)`: no
  trim, no case folding. And the two files use two different codes for the same refusal - `WRONG_PACKAGE` in
  `SafetyGate.java:167` and `Explorer.java:77`, `WRONG_APP` in `RouteTap`.
- **Its sixth finding holds.** `RouteTap.refused("")` falls through to «وقفت قبل ما أدوس: الحاجة دي مش حاجة آمنة
  للخطة» - a refusal sentence for a code that means nothing was refused. That is a wrong answer waiting for a caller
  that passes the empty string, and it is fixed in the same commit as this document.
- **Its third and fourth findings are documentation, and they hold.** `SafetyGate.mayPress` is described as "the whole
  gate" while it does not carry the money or moving checks that `RouteTap.decide` now carries; the four-argument
  `refuse` still applies the explorer's closed vocabulary although its comment says it does not.
- **Its fifth and seventh are naming.** `RouteTap.decide` returns a refusal code, not a decision; `TapAsk.choices`
  returns view ids where a person reads labels. Both are recorded; renaming a method that the plan's rows reference by
  name is a change to make deliberately, not in the last minutes of a window.

---

Gemini
New chat
Library
Images
Scheduled
Daily brief
More
Notebooks
New notebook
Ingobia AI - Egyptian Arabic intents (sourced)
WhatsApp route shapes (Android)
Messenger and Telegram route shapes (Android)
All notebooks
All
Antigravity SDK & Ollama
برومت نظام مطعم
تشغيل n8n محلياً
Ingobia AI Review
Noor Al-Shaab Economy Launch Audit
تشخيص مشاكل مشروع نور الشعب
قراءة أشعة الأسنان
Missing Test Evaluation
Android Apps Lists
قوالب مسارات التطبيقات
خطط مسارات تطبيقات أندرويد
Android Assistant Architecture
Intent Model Refactoring
Android Voice Agent Architecture
Ingobia AI Review
Ingobia AI Review
Voice Assistant Architecture
Android Cloud Code Review
Voice App Review
Vosk Android Migration
Ingobia Code Review
Voice Engine Review
ثغرات حماية تابلت الوزارة
تقرير فحص اللعبة
تحليل تدفق n8n
الفرق بين الهوست والاستضافة
Ahmed Nasr
Conversation with Gemini
You said Plan row 28, a code review of an Android app called Ingobia AI. The package below says what is measu…

Plan row 28, a code review of an Android app called Ingobia AI. The package below says what is measured and what is asked. The three files it names follow the package. Answer with numbered findings - file and line, what it costs the user, the smallest change - and say plainly where the package or the files do not match each other.




--- BEGIN PACKAGE ---




# Package for plan row 28: the full code review




The tree is 257 Java files and 40,071 lines under `src/`. No outside reader can hold that in a chat, so this review is

scoped by measurement rather than by taste: what the tree says about itself, and the two questions that have already

produced real defects in this project.




## What the tree measures




| what | count |

|---|---|

| files / lines under `src/` | 257 / 40,071 |

| tests in the suite | 9 programs, ~180 checks plus the per-test lines |

| public static methods never called outside their own file | 152 |

| ... of those, not called by any test either | 56 |

| `TODO` / `FIXME` | 0 |




The 152 are listed in `docs/code-review-dead-methods.txt`, one per line with the class, the method and how many tests

touch it. That list is the starting point, not the verdict: a method can be reached by reflection or by a callback, and

saying so is part of the review.




## The two questions this review is for




**1. Rules implemented twice.** This project has now been bitten twice by a rule that existed in two places: the safety

gate in `Touch` that the live path never called (plan row 120), and a word list that sat in the tree while the app

never loaded it. The question is which rules are stated in more than one place *today*, and which of the copies is the

one that runs. The three supplied files - `SafetyGate`, `RouteTap`, `TapAsk` - are the tap-decision surface, and the

review should say whether they overlap, and where.




**2. Names that lie.** A method whose name promises one thing and does another is how a green test stops meaning

anything. The review should name any it finds in the supplied files, with the line.




## What is supplied




`SafetyGate.java`, `RouteTap.java`, `TapAsk.java`, the dead-method list, and the two audit documents that already

describe the rest of the tree (`docs/SECURITY-AUDIT.md`, `docs/SECURITY-AUDIT-2.md`). Not the whole 40,000 lines: a

review that cannot finish is not a review.




## What is asked




Numbered findings. For each: the file and line, what it costs him (a wrong action, a wrong answer, or a maintenance

trap), and the smallest change. Where the supplied files are correct, one line saying so. Where this package's numbers

or claims do not match the code, say that plainly - the last review in this project was misled by a claim of mine, and

the correction was worth more than the finding.




--- END PACKAGE ---




===== src/ai/ingobia/voice/SafetyGate.java =====

package ai.ingobia.voice;




/**

* The one question that decides whether the explorer may touch a node: is this a safe, reversible move?

*

* This gate is deliberately independent of the intent classifier and of the destination scoring. Nothing

* else in the app can widen it, and no score can talk it into a yes: the classifier may only choose among

* the nodes the gate has already allowed.

*

* It reduces risk. It does not prove that an unknown control is harmless, and the code says so here so

* nobody later reads a `true` as a guarantee.

*/

public final class SafetyGate {




/** Read-only, reversible navigation, uncertain side effect, destructive or externally visible. */

public static final int R0 = 0, R1 = 1, R2 = 2, R3 = 3;




/** The navigation score a node must reach before it may be pressed. A starting constant, not evidence. */

public static final int NAV_MIN = 85;




private SafetyGate() { }




/** One candidate node, as the accessibility tree describes it. */

public static final class Node {

public String id = "";

public String label = "";

public String desc = "";

public String cls = "";

public boolean visible = true;

public boolean enabled = true;

public boolean clickable;

public boolean editable;

public boolean checkable;

public boolean dismissable; // a dialog's own button: pressing it answers something

public boolean inForm; // an ancestor is a form

public boolean inConfirm; // an ancestor or a sibling says this is a confirmation

public boolean destructiveContext;// an ancestor or sibling is destructive

public int navScore;

public int groupIndex = -1; // position inside a repeated bottom group, -1 when not in one




public Node clickable(String id, String label, String desc) {

this.clickable = true;

this.id = id == null ? "" : id;

this.label = label == null ? "" : label;

this.desc = desc == null ? "" : desc;

return this;

}

}







// ---------------------------------------------------------------------------------------------------

// The context a single node cannot tell you about itself. Four rules in risk() depend on where the node

// sits: a dialog's own button answers something, a field in a form is not navigation, a confirmation is

// not a screen to walk through, and a row that deletes something is not a row to press. Until now these

// four flags were declared and never assigned, so those four rules never fired. They are filled here,

// from the text and the classes of the ancestors and the siblings, in plain Java that a test can drive.

// ---------------------------------------------------------------------------------------------------




/** Words that make the screen around a node a question rather than a place. */

public static final String[] CONFIRM_WORDS = {"تأكيد", "تاكيد", "متأكد", "متاكد", "هل انت", "أكيد"};




/** Words that say pressing this row would destroy something. Short on purpose: a false yes stops a walk. */

public static final String[] DESTRUCTIVE_WORDS = {"حذف", "امسح", "مسح", "إزالة", "ازالة", "حظر",

"delete", "remove", "block", "erase"};




/** The classes that make the screen around a node a form. */

public static final String[] FORM_CLASSES = {"EditText", "TextInputLayout", "AutoCompleteTextView",

"SearchView", "Form"};




/** The short answers a dialog's own button carries. */

public static final String[] DIALOG_ANSWERS = {"موافق", "إلغاء", "الغاء", "نعم", "لا", "تمام", "تم", "أوكي",

"اوكي", "ok", "cancel", "yes", "no", "done", "allow", "deny"};




/**

* Fill the four context flags from what the tree says around the node. Pure: strings in, flags out, so a

* test can hand it the text of a real screen and hold the gate to it.

*

* Conservative on purpose: every flag it sets stops a press, and a wrong flag costs a walk that stops

* with a sentence, so it only fires on a word it knows.

*/

public static void context(Node n, String ancestorText, String siblingText, String ancestorClasses) {

if (n == null) return;

String around = NameSlot.norm(Normalize.of(((ancestorText == null ? "" : ancestorText) + " "

+ (siblingText == null ? "" : siblingText)).toLowerCase(java.util.Locale.ROOT)));

String classes = ancestorClasses == null ? "" : ancestorClasses;

String own = NameSlot.norm(Normalize.of((n.label + " " + n.desc).toLowerCase(java.util.Locale.ROOT)));




boolean dialog = classes.indexOf("Dialog") >= 0 || classes.indexOf("Popup") >= 0;

boolean form = false;

for (int i = 0; i < FORM_CLASSES.length; i++) {

if (classes.indexOf(FORM_CLASSES[i]) >= 0) { form = true; break; }

}

n.inForm = form;

if (dialog) {

// inside a dialog, a clickable short answer is that dialog's own button, and a dialog that asks a

// question is a confirmation: neither is a step of a walk

n.dismissable = n.clickable && isOne(own, DIALOG_ANSWERS);

for (int i = 0; i < CONFIRM_WORDS.length; i++) {

if (around.indexOf(NameSlot.norm(Normalize.of(CONFIRM_WORDS[i]))) >= 0) { n.inConfirm = true; break; }

}

}

for (int i = 0; i < DESTRUCTIVE_WORDS.length; i++) {

String w = NameSlot.norm(Normalize.of(DESTRUCTIVE_WORDS[i]));

if (around.indexOf(w) >= 0 || own.indexOf(w) >= 0) { n.destructiveContext = true; break; }

}

}




/** True when the whole of the text is one of these words, not a piece of a longer one. */

static boolean isOne(String text, String[] words) {

if (text == null) return false;

String t = text.trim();

for (int i = 0; i < words.length; i++) {

if (t.equals(NameSlot.norm(Normalize.of(words[i].toLowerCase(java.util.Locale.ROOT))))) return true;

}

return false;

}




/** The safety class of a node. R2 and R3 are never tapped, whatever any score says. */

public static int risk(Node n) {

if (n == null) return R3;

String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));

if (n.dismissable || n.inConfirm) return R3;

if (Explore.forbidden(words)) return R3;

if (n.editable || n.checkable || n.inForm) return R2;

if (words.length() == 0 && (n.id == null || n.id.length() == 0)) return R2; // an unidentified control

if (n.destructiveContext) return R2;

if (!n.clickable) return R0;

return Explore.mayPress("CLICK", n.label) ? R1 : R2;

}




/**

* The pre-tap gate: one boolean, every condition required. Returns "" when the press may happen, and

* a stable English code when it may not, so a refusal is explainable in the log.

*/

public static String refuse(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {

return refuse(expectedPkg, foregroundPkg, systemWindow, n, true);

}




/**

* The same gate for a tap a person has already approved on a confirmation screen. The risk class still

* decides everything it decided before; the navigation score does not, because that score is how the

* explorer chooses a destination for itself, and a route does not choose: he did.

*/

public static String refuseConfirmed(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {

return refuse(expectedPkg, foregroundPkg, systemWindow, n, false);

}




/**

* The safety class of a node a route wants to press. The closed vocabulary of the explorer is not

* applied here: that vocabulary exists because the explorer picks by itself. A route is held to what

* must never be pressed by anyone - a destructive, confirming, editing, switching or unidentified

* control - and to nothing narrower.

*/

public static int riskConfirmed(Node n) {

if (n == null) return R3;

String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));

if (n.dismissable || n.inConfirm) return R3;

if (Explore.forbidden(words)) return R3;

if (n.editable || n.checkable || n.inForm) return R2;

if (words.length() == 0 && (n.id == null || n.id.length() == 0)) return R2;

if (n.destructiveContext) return R2;

if (!n.clickable) return R0;

return R1;

}




private static String refuse(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n, boolean needNav) {

if (expectedPkg == null || foregroundPkg == null || !expectedPkg.equals(foregroundPkg)) return "WRONG_PACKAGE";

if (systemWindow) return "SYSTEM_WINDOW";

if (n == null) return "NO_NODE";

if (!n.visible) return "NOT_VISIBLE";

if (!n.enabled) return "NOT_ENABLED";

if (!n.clickable) return "NOT_CLICKABLE";

if (n.editable) return "EDITABLE";

if (n.checkable) return "CHECKABLE";

if (n.dismissable) return "DISMISSABLE";

if (n.inForm) return "IN_FORM";

if (n.inConfirm) return "IN_CONFIRMATION";

if (n.destructiveContext) return "DESTRUCTIVE_CONTEXT";

int risk = needNav ? risk(n) : riskConfirmed(n);

if (risk >= R2) return risk == R3 ? "RISK_R3" : "RISK_R2";

if (needNav && n.navScore < NAV_MIN) return "LOW_NAV_SCORE";

return "";

}




/** The whole gate as one boolean. */

public static boolean mayPress(String expectedPkg, String foregroundPkg, boolean systemWindow, Node n) {

return refuse(expectedPkg, foregroundPkg, systemWindow, n).length() == 0;

}

}




===== src/ai/ingobia/voice/RouteTap.java =====

package ai.ingobia.voice;




/**

* The gate a route's tap passes at the moment it happens, in one pure place so it can be tested without a

* phone.

*

* The explorer chooses what to press by itself, so it is limited to a closed vocabulary of navigation words.

* A route is different: he has already approved the exact target, and the confirmation screen prints it. So

* the rule here is not "is this a word I know" but "is this the app the plan was approved for, and is this a

* control that navigates rather than one that decides, edits, switches, cancels or destroys".

*

* This is a reduction of risk, not a proof: it cannot know what an unknown app's button does.

*/

public final class RouteTap {




/** The roles a route may press. A field, a switch, a dialog's own button and an unknown icon are not here. */

static final String[] NAV_ROLES = {"button", "text", "list", "image", "group", "scroll"};




/** Words that mean the tap would answer something or back out of it: never a navigation step. */

static final String[] DENY = {"الغاء", "cancel", "dismiss", "close", "اقفل"};




private RouteTap() { }




/** "" when the tap may happen; otherwise a short code, which refused() turns into his sentence. */

public static String decide(String expectedPkg, String foregroundPkg, String role, SafetyGate.Node n) {

return decide(expectedPkg, foregroundPkg, role, n, false);

}




/**

* The same gate, with the screen's own movement as an input.

*

* <p>{@code moving} is true when the screen changed since the step before. A tap is planned against the screen the

* plan was approved on, so a screen that moved means the element that was approved is not the element that would

* be pressed. The live path had no such check at all (plan row 120): the reference rule had it, and the rule that

* runs did not.

*/

public static String decide(String expectedPkg, String foregroundPkg, String role, SafetyGate.Node n,

boolean moving) {

if (expectedPkg == null || expectedPkg.trim().length() == 0) return "NO_PACKAGE";

String fg = foregroundPkg == null ? "" : foregroundPkg.trim();

// an app that cannot be read is not the app the plan named: refusing is the only honest answer

if (fg.length() == 0) return "NO_PACKAGE";

if (!fg.equalsIgnoreCase(expectedPkg.trim())) return "WRONG_APP";

// a screen that holds money is not a place a route tap belongs, whoever it is addressed to: the live path had

// no money rule at all, only the floating button and the spoken sentence did (plan row 120)

if (Sensitive.is(fg)) return "MONEY_APP";

if (moving) return "MOVING_SCREEN";

if (n == null) return "NO_NODE";

String r = role == null ? "" : role.trim();

boolean nav = false;

for (int i = 0; i < NAV_ROLES.length; i++) if (NAV_ROLES[i].equals(r)) nav = true;

if (!nav) return "NOT_NAVIGATION";

String words = NameSlot.norm(Normalize.of((n.label + " " + n.desc + " " + n.id).toLowerCase(java.util.Locale.ROOT)));

for (int i = 0; i < DENY.length; i++) {

String d = NameSlot.norm(Normalize.of(DENY[i])).toLowerCase(java.util.Locale.ROOT);

if (d.length() > 0 && words.contains(d)) return "NOT_NAVIGATION";

}

String why = SafetyGate.refuseConfirmed(expectedPkg.trim(), fg, false, n);

return why.length() == 0 ? "" : why;

}




/** What he is told when a route's tap was refused. A stop, never a silent skip. */

public static String refused(String code) {

if ("MONEY_APP".equals(code)) return "البرنامج اللي قدامي فيه فلوس — مش هدوس فيه";

if ("MOVING_SCREEN".equals(code)) return "الشاشة بتتحرك — هستنى لحد ما تثبت وبعدين أدوس";

if ("WRONG_APP".equals(code)) return "البرنامج اللي قدامي اتغير — وقفت";

if ("NOT_NAVIGATION".equals(code)) return "الخطة عايزة تدوس على حاجة مش تنقّل — وقفت";

if ("NO_PACKAGE".equals(code)) return "مش قادر أتأكد من البرنامج اللي قدامي — وقفت";

return "وقفت قبل ما أدوس: الحاجة دي مش حاجة آمنة للخطة";

}

}




===== src/ai/ingobia/voice/TapAsk.java =====

package ai.ingobia.voice;




import java.util.ArrayList;

import java.util.List;




/**

* What to do when the screen does not name the control exactly.

*

* <p>The route path resolves a step through the map, which matches an exact normalised label and nothing else.

* That is the proven path and it does not change. The five rules in {@link Match} are more forgiving, and letting

* them choose would widen what a tap may land on: a near match, an id match, a description that contains the word.

* On this phone a wrong tap is a message to the wrong person, so the rules never choose.

*

* <p>They propose. One proposal is a question with one control and its id, and it is pressed only on his word.

* Two or more is a question with the choices, and nothing is pressed. That keeps the property the map path has:

* a tap lands on something the app can name exactly, or on something he named himself.

*

* <p>This class is the decision and nothing else. It holds no Android types, so the property can be tested

* without a phone, which is the only way a rule about pressing can be proved before it presses.

*/

public final class TapAsk {




/** Nothing to press and nothing to ask: the screen does not offer the control. */

public static final int NONE = 0;

/** Exactly one candidate: ask him, naming it. A press is needed before anything happens. */

public static final int ONE = 1;

/** More than one: ask which, and never choose. */

public static final int MANY = 2;




public final int kind;

public final Match.Node one; // set when kind is ONE

public final Match.Node a, b; // the first two when kind is MANY

public final String said; // his sentence, or "" when there is nothing to say




private TapAsk(int kind, Match.Node one, Match.Node a, Match.Node b, String said) {

this.kind = kind;

this.one = one;

this.a = a;

this.b = b;

this.said = said;

}




/**

* The question for a label the map could not resolve exactly.

*

* <p>{@code exactFound} is what the map path answered: when it found the control, this class has no opinion and

* returns NONE with no sentence, because the caller is about to do what it always did.

*/

public static TapAsk decide(boolean exactFound, List<Match.Node> nodes, String want) {

if (exactFound) return new TapAsk(NONE, null, null, null, "");

String w = want == null ? "" : want.trim();

if (w.length() == 0) return new TapAsk(NONE, null, null, null, "");

Match.Pick p = Match.pick(nodes, w);

if (p == null) return new TapAsk(NONE, null, null, null, "مش لاقي «" + w + "» على الشاشة دي");

if (p.found()) {

return new TapAsk(ONE, p.one, null, null,

"مش لاقي «" + w + "» بالظبط، بس فيه زرار قريب منه. أدوس عليه؟");

}

if (p.tie()) {

return new TapAsk(MANY, null, p.a, p.b, "فيه أكتر من حاجة تشبه «" + w + "». أنهي واحد؟");

}

return new TapAsk(NONE, null, null, null, "مش لاقي «" + w + "» على الشاشة دي");

}




/** True only when he has to be asked before anything is pressed. */

public boolean asks() {

return kind == ONE || kind == MANY;

}




/** The id of the single proposal, or "" when there is nothing to name. */

public String proposedId() {

return one == null ? "" : one.viewId;

}




/** The choices, in the order they are offered. */

public List<String> choices() {

List<String> out = new ArrayList<String>();

if (a != null) out.add(a.viewId.length() > 0 ? a.viewId : a.text);

if (b != null) out.add(b.viewId.length() > 0 ? b.viewId : b.text);

return out;

}

}




===== the dead-method list =====

Actions toCommand tests=3

Alive givingUp tests=1

Alive lastStopAt tests=0

Alive lastStopCode tests=1

Alive restarts tests=1

Apps setChosenEngine tests=0

Ask putAt tests=2

AskRule needsAsk tests=4

Brain capabilities tests=0

Brain prompt tests=2

Brain verbs tests=2

Budget ceiling tests=0

Budget declaredKind tests=0

Budget saidTooLong tests=1

Budget sameStepWithoutNews tests=4

Budget withinStep tests=2

Capture shot tests=6

CaptureService captureNow tests=0

Clock human tests=0

CodeWait journalLine tests=1

Crash onCleanExit tests=0

Dest className tests=3

Diagnostics unwatch tests=0

Diagnostics watch tests=0

Dict mayDriveAction tests=11

Dict mayHint tests=2

Dict openedLine tests=2

DigitFind looksLikeNumber tests=4

Digits isIndic tests=0

Digits isWestern tests=0

Digits toIndic tests=3

Echo reject tests=2

ExecutionRecord create tests=7

ExecutionRecord create tests=7

ExecutionRecord duplicateRisk tests=5

ExecutionRecord lastFor tests=0

ExecutionRecord saidWhy tests=3

FirstRun doneCount tests=2

FirstRun packFirst tests=6

Gate accepts tests=10

Hybrid fired tests=4

IntentRoute routable tests=2

Later onMain tests=0

Lesson stateName tests=4

Lessons book tests=0

Lessons charging tests=0

Live foreground tests=3

Media youTubeSearch tests=0

Mistake ranked tests=0

Mistake reachOf tests=5

Mistake tally tests=0

NameSlot isVocabulary tests=0

Names sim tests=0

Normalize aliasCount tests=1

Notice attached tests=2

Notice failLine tests=2

Notice resultLine tests=1

Notice runningLine tests=10

OemPath forNeed tests=5

Pace afterStep tests=1

Gemini said
Mismatches Between the Package and the Supplied Files

Missing audit documents: The package lists docs/SECURITY-AUDIT.md and docs/SECURITY-AUDIT-2.md under What is supplied, but neither file is included in the package.

Dead-method list omits the three reviewed classes: None of SafetyGate, RouteTap, or TapAsk (or their methods) appear in the dead-method list, so test coverage and external call counts for these three files cannot be verified from the list.

Duplicate entry in the dead-method list: ExecutionRecord create appears twice with tests=7 (ExecutionRecord create tests=7), indicating either a duplicate row in the report or two overloaded create methods sharing the same count.

Unconfirmed zero-test and single-test methods: Several methods in the dead-method list have tests=0 (for example Alive.lastStopAt, Apps.setChosenEngine, Brain.capabilities, Budget.ceiling, CaptureService.captureNow, Clock.human, Crash.onCleanExit, Later.onMain, Media.youTubeSearch, NameSlot.isVocabulary) without proof of whether they are dead code, reflection targets, or framework/callback entry points.

Where the Supplied Files Are Correct

SafetyGate.context (SafetyGate.java:81-106) cleanly normalizes ancestor, sibling, and node text/classes and populates inForm, dismissable, inConfirm, and destructiveContext without Android framework dependencies.

RouteTap.decide (RouteTap.java:39-47) properly rejects blank/missing package names (NO_PACKAGE), mismatched foreground packages (WRONG_APP), sensitive/money apps (MONEY_APP), and moving screens (MOVING_SCREEN) before touching a node.

TapAsk.decide (TapAsk.java:49-63) returns NONE with an empty string when exactFound is true and avoids auto-pressing when multiple candidates tie (MANY).

Numbered Findings
1. Duplicate cancel/dismiss/destructive rules and inconsistent matching across SafetyGate and RouteTap

File and line: SafetyGate.java:63-64, 71-72, 97-105, 123, 158 and RouteTap.java:20, 53-58

What it costs the user: A wrong action or a blocked walk. RouteTap.DENY checks substring .contains(...) on any NAV_ROLES control even outside a dialog, while SafetyGate.isOne(...) checks whole-string equality inside dialogs, and SafetyGate.riskConfirmed(...) re-runs Explore.forbidden(words) after RouteTap already ran DENY. Divergent word lists and substring vs. exact matching cause inconsistent stops or unintended presses when labels contain or resemble deny/destructive terms.

Smallest change: Have RouteTap.decide delegate node safety/deny checks to SafetyGate instead of maintaining a separate DENY list with .contains(...), and keep SafetyGate's word lists as the single source of truth.

2. Package-comparison mismatch between SafetyGate.refuse and RouteTap.decide

File and line: SafetyGate.java:167 vs. RouteTap.java:40, 43

What it costs the user: A maintenance trap and inconsistent refusal behavior. RouteTap.decide trims and compares expectedPkg and foregroundPkg case-insensitively (equalsIgnoreCase), whereas SafetyGate.refuse uses case-sensitive equals without trimming and returns "WRONG_PACKAGE" instead of "WRONG_APP".

Smallest change: Normalize/trim and compare package names consistently in one helper and map "WRONG_PACKAGE" / "WRONG_APP" to a single code.

3. Lying name & Javadoc: SafetyGate.mayPress claims to be the whole gate and guarantee safety

File and line: SafetyGate.java:10-11, 185-188

What it costs the user: A maintenance trap or wrong action if callers treat mayPress as a complete safety check. Its Javadoc calls it "The whole gate as one boolean", yet it hardcodes needNav = true (via the 4-arg refuse at line 136) and omits moving and Sensitive.is(...) checks that RouteTap requires.

Smallest change: Rename or document mayPress specifically as "explorer pre-tap check without screen-motion or sensitive-app checks" and point callers needing full route checks to RouteTap.decide.

4. Lying Javadoc & behavior: SafetyGate.refuse (4-arg) vs. 5-arg refuse

File and line: SafetyGate.java:132, 135-137, 166-183

What it costs the user: A maintenance trap. The doc comment on line 132 describes "one boolean, every condition required", but the public method returns a String code and delegates to a private 5-arg method controlled by boolean needNav (and riskConfirmed at line 158 still calls Explore.forbidden(words) despite its comment claiming the explorer's closed vocabulary is not applied there).

Smallest change: Update the Javadoc on lines 132–134 and 149–152 to accurately state that it returns a refusal code String (empty when allowed) and still applies Explore.forbidden(words).

5. Lying name: RouteTap.decide returns a refusal code rather than a positive tap decision

File and line: RouteTap.java:25, 37-60

What it costs the user: A maintenance trap where a caller reading decide(...) as "approve/select target" misinterprets "" as a failure or a non-empty string as a target.

Smallest change: Rename decide(...) to refusalCode(...) (or checkTap(...)) and update its Javadoc to state that "" means allowed and any non-empty string is a refusal reason.

6. Lying name & fallback: RouteTap.refused(String code) returns a refusal sentence even when not refused

File and line: RouteTap.java:63-70

What it costs the user: A wrong answer / false refusal message if refused("") or an unknown code is passed when no refusal occurred.

Smallest change: Return "" when code == null || code.isEmpty() before returning the fallback refusal string.

7. Lying name: TapAsk.choices() returns viewId before text

File and line: TapAsk.java:76-81

What it costs the user: A wrong answer / confusing prompt if choices() is read aloud or shown to the user as human choices when viewId is a raw internal Android resource ID (such as com.example:id/btn_send) while text is the readable label.

Smallest change: Prefer a.text (falling back to a.viewId only when text is empty), or rename the method to choiceIds() if IDs are intended.

New




Auto

Gemini is AI and can make mistakes.

Upgrade