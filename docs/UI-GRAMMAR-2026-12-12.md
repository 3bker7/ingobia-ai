# The UI grammar: what an interface is made of, and how the agent reasons about one it has never seen

12 December 2026. This is the document behind the sentence "the agent should reason about the screen, not remember it".
It defines a vocabulary, the rules that compose it, the part of Figma's model that transfers, the decision procedure
that turns a description into one action, and the test that proves understanding rather than memory.

What it is not: a list of apps, a route store, or a promise that reasoning replaces knowledge. The knowledge base in
the screen document still holds what has been proven on his phone. The grammar is what lets the agent act sensibly on
a screen that is not in that store.

**Sources and how they were used.** The vocabulary was first drafted by asking ChatGPT on 12 December 2026 for the
structure of each element (that conversation: `chatgpt.com/c/6b1d0ff4-d41c-83ea-bcd1-57f96b0d7df1`). Every Android
class name and every accessibility attribute below was then checked against the Android reference for
`AccessibilityNodeInfo` and the Material Components packages, and anything that could not be checked is marked
*unverified*. Gemini was asked for the same vocabulary but its free tier was at its limit; if its answer adds anything
it will be appended with the same treatment. Figma's model comes from Figma's own documentation, cited where used.

---

## 1. The vocabulary

Fifteen elements. For each: how it appears in a tree, how it looks when there are only pixels, what it affords, and
what it never does. The last line is the one that matters most, because every wrong action this agent could take
starts as a false affordance.

**Read every class name as evidence, not proof.** A custom view, a Jetpack Compose screen, or a WebView can report any
class name it likes, or none. `clickable=true` means the node advertises a click; it does not say what the click does.
The attributes that carry real weight are the ones the Android framework defines on
`AccessibilityNodeInfo`: `getClassName`, `getText`, `getContentDescription`, `getHintText`,
`getViewIdResourceName`, `isClickable`, `isScrollable`, `isCheckable`, `isChecked`, `isSelected`, `isEnabled`,
`isEditable`, `isPassword`, `isVisibleToUser`, and `getCollectionInfo` / `getCollectionItemInfo` for lists. All of
those are in the Android reference and are the whole of what the tree can tell us about meaning.

### Button
- **Tree.** `android.widget.Button` for text buttons; `android.widget.ImageButton` for icon buttons; often a bare
  `android.view.View` in custom designs. `clickable=true`, usually `focusable=true`, an enabled state, text or a
  content description.
- **Pixels.** A filled, outlined, or text-only rectangle; small or medium; at the bottom of a dialog or the end of a
  form. A glyph alone (check, plus, arrow, trash) does not establish meaning.
- **Affords.** One advertised action.
- **Never.** It does not "obviously" submit, confirm, or navigate. Which of those it does comes from its label and its
  container, never from its shape.

### List
- **Tree.** `android.widget.ListView`, `androidx.recyclerview.widget.RecyclerView`, `android.widget.ExpandableListView`,
  or a collection of semantic nodes under Compose. The container is `scrollable=true`; rows are repeated siblings,
  often `clickable`; `getCollectionInfo` may report the row and column count.
- **Pixels.** Repeated rows or tiles, usually filling most of the screen, with dividers, thumbnails, a title and a
  secondary line, sometimes a trailing chevron.
- **Affords.** Inspect, open a row, scroll.
- **Never.** It does not mean every row opens a screen, and it does not mean a long press deletes.

### Tab bar (bottom navigation)
- **Tree.** `com.google.android.material.bottomnavigation.BottomNavigationView` with item views inside; the active
  destination usually carries `selected=true`. A sibling of the content container, anchored at the bottom.
- **Pixels.** Three to five evenly spaced icon-and-label destinations along the bottom edge, one visibly marked as
  current.
- **Affords.** Switch between top-level destinations.
- **Never.** It is not back, not previous, and not next. A tab switch is not a step in the flow that brought him here.

### Bottom sheet
- **Tree.** No single class identifies it: `com.google.android.material.bottomsheet.BottomSheetDialog` or
  `BottomSheetDialogFragment` for the modal form, `BottomSheetBehavior` for the persistent one. Inside, it is ordinary
  views, often a list of choices.
- **Pixels.** A panel rising from the bottom edge, rounded top corners, sometimes a drag handle, sometimes a dimmed
  background behind it.
- **Affords.** Choose one of the options it presents, or dismiss it.
- **Never.** It is not automatically a confirmation, and it is not automatically dismissible: a sheet with a required
  choice is a wall.

### Dialog
- **Tree.** `android.app.Dialog`, usually `android.app.AlertDialog`; the Material builder is
  `com.google.android.material.dialog.MaterialAlertDialogBuilder`, which builds a dialog rather than being one. It
  appears as its own window, outside the ordinary content hierarchy, with title text, message text and clickable
  action nodes.
- **Pixels.** A centred panel narrower than the screen, background dimmed, title, message, one or two buttons.
- **Affords.** Answer the question it asks.
- **Never.** The rightmost button is not always the safe one. Position says nothing about consequence; the label does.

### Form
- **Tree.** No standard class. A container (`ScrollView`, `LinearLayout`, `ConstraintLayout`) whose descendants include
  `isEditable=true` nodes, `hintText`, switches, checkboxes, and an action button.
- **Pixels.** Labels stacked above outlined or filled fields, a submit control at the end.
- **Affords.** Enter and change data, then submit or cancel.
- **Never.** It does not mean every visible field is required, and typing into a field never saves anything.

### Text field
- **Tree.** `android.widget.EditText`, or `com.google.android.material.textfield.TextInputEditText`.
  `isEditable=true`, `focusable=true`, `hintText`, text, sometimes `isPassword=true`.
- **Pixels.** An outlined or filled box, a floating label, a placeholder, sometimes a clear button or an eye icon.
- **Affords.** Enter or edit text, and bring up the keyboard.
- **Never.** A magnifying glass inside a field does not make it a search box, and a box that opens a picker does not
  accept typing.

### Chip
- **Tree.** `com.google.android.material.chip.Chip` inside `com.google.android.material.chip.ChipGroup`; clickable, and
  for selectable chips `checkable`/`checked`.
- **Pixels.** A small rounded capsule with short text, sometimes a leading icon or a trailing X, laid out in wrapping
  rows.
- **Affords.** Select, filter, or remove itself when it carries a close control.
- **Never.** A selected chip is not a saved value, and the X removes the filter, not the underlying record.

### Card
- **Tree.** `com.google.android.material.card.MaterialCardView`, or any container with a background. The card itself is
  often not clickable while a child inside it is.
- **Pixels.** A separated rectangle with corners, border or shadow, containing an image, a title, a summary and
  sometimes a trailing control.
- **Affords.** Group related content; open only where a clickable target exists.
- **Never.** Looking raised does not make it a button. This is the single most common false affordance on modern
  Android screens.

### Drawer
- **Tree.** `androidx.drawerlayout.widget.DrawerLayout` with a navigation view inside, usually opened by a hamburger
  button in the toolbar and presented as a separate pane.
- **Pixels.** A panel sliding from the left edge, covering most of the width, listing destinations and account
  information, with the screen dimmed behind it.
- **Affords.** Go to a destination, or close.
- **Never.** It is not a settings screen, and its items are not the current screen's actions.

### Breadcrumb
- **Tree.** No Android standard class: Android's idiom is Up navigation in the toolbar, not a path of links. Where a
  path exists it is plain text or a row of chips inside a header.
- **Pixels.** A short chain of labels with separators near the top of the content.
- **Affords.** Show where he is in a hierarchy; sometimes the segments are tappable.
- **Never.** In Android it is not a back button, and it is not present on most screens at all. Treating a path of text
  as navigation is a false affordance borrowed from the web.

### Floating action button
- **Tree.** `com.google.android.material.floatingactionbutton.FloatingActionButton`: clickable, usually with a content
  description, sitting above the content rather than inside it.
- **Pixels.** A round or pill-shaped filled control in the lower right, above the bottom navigation, with a single
  glyph (plus, pencil, camera).
- **Affords.** The one create action of the screen.
- **Never.** It is not "more options", and it is not safe to assume what it creates: the glyph suggests, the label
  decides.

### Status bar
- **Tree.** System UI, not an application node: clock, battery, signal, notification icons. Usually absent from an
  app's own tree, and sometimes reachable only through a separate system window.
- **Pixels.** The thin strip at the very top of the screen.
- **Affords.** Reading state (battery, connectivity, notifications present).
- **Never.** It is not tappable by an app in any supported way, and pulling it down is a system gesture that leaves the
  app.

### Empty state
- **Tree.** Ordinary views: a message node, sometimes an illustration and a button, inside the content area where the
  list would be. There is no class for it; it is recognised by the absence of the collection plus the presence of an
  explanation.
- **Pixels.** A centred message and a call to action in an otherwise blank region.
- **Affords.** Understand why there is nothing, and sometimes take the offered recovery action.
- **Never.** It does not mean the screen is still loading, and it does not mean the data is gone for good.

### Permission prompt
- **Tree.** A system-owned surface above the app; the class is not a stable public contract, and on his Android 9 build
  it is a system dialog the app cannot style. It exposes the permission name, an explanation, and grant/deny controls.
- **Pixels.** A system-styled panel with an icon, text, and "السماح" / "رفض" style buttons.
- **Affords.** Grant or deny the named permission at the scope shown.
- **Never.** Granting one permission is not consent to anything else, and it is not a confirmation of the action that
  triggered it.

---

## 2. Composition rules

### 2.1 Containment

What may contain what. Android does not enforce any of this at the node level, so these are semantic rules the agent
uses to judge whether a tree makes sense, not validation the framework will do for us.

| container | may contain | the distinction that matters |
| --- | --- | --- |
| list | rows, cards, chips, buttons | a list is not a card, and a row is not the screen |
| card | text, images, chips, a button | the card may be dead while the button inside it is alive |
| tab bar | destinations, badges | it holds destinations, not the screens themselves |
| bottom sheet | lists, cards, forms, choices | a modal sheet blocks the screen behind it |
| dialog | text, one or two actions, sometimes a form | it belongs to the system window layer, not the content |
| form | fields, chips, switches, buttons | a field never contains the form |
| text field | text, decorations, a clear control | the keyboard is a separate surface |
| chip | text, a leading or trailing icon | it is compact; it never holds a list |
| drawer | navigation destinations, account header | it is navigation, not settings |
| breadcrumb | text segments | it is not a container for anything |
| floating action | one glyph, an extended label | it is an action, never a container |
| status bar | system indicators | it is system UI, outside the app |
| empty state | text, an illustration, one action | it stands where the content would be |
| permission prompt | the permission text and its two choices | it is system UI, outside the app |

Impossible or misleading nestings, which are how a lying tree gets caught: a status bar inside a form or a card; a
floating action containing a form; a chip containing a list; a breadcrumb containing a dialog; a tab bar containing
whole destination screens; a permission prompt containing the app's own screen; a text field containing a dialog; an
empty state containing the list it replaces; a drawer inside the status bar. When a tree shows one of those, the tree
is wrong, and the agent's job is to say so and stop, not to pick a tap target from it.

### 2.2 Where things sit, by screen type

| screen type | primary action | where back goes | what destruction looks like |
| --- | --- | --- | --- |
| list | floating action, a toolbar plus, or nothing | the previous screen, not the first row | delete or archive hidden in an item menu or selection mode |
| detail | toolbar action or a prominent bottom control | the list he came from | delete or remove, separated from edit |
| form | the submit control at the end | previous screen, sometimes with an unsaved-changes prompt | reset or cancel, visually separated from save |
| settings | the row or switch itself | the previous category | clear data, remove account, revoke access |
| media player | play and pause, centre, largest | the previous media screen | remove from queue, delete download |
| chat thread | the composer and send at the bottom | the conversation list | delete message, delete conversation, block |
| home launcher | app icons, widgets, the dock | nothing, or an overlay closing | uninstall, remove shortcut |
| permission dialog | the grant control the system draws | back to the interrupted app | deny is not destructive; revoking later is a settings trip |

### 2.3 A screen that scrolls

In a tree: the scrollable node is an ancestor (`isScrollable=true`) and its `getActions()` contains a scroll action; the
visible children are a subset of what exists, and `getCollectionInfo` may report more items than are on screen. In
pixels: a row cut in half at the bottom edge, a scrollbar, a gradient fade, a "more" chevron. What the agent must not
do: assume an action is absent because it is not visible, and assume it is present because a label appears at the very
edge. The honest move on a screen that scrolls and does not show the control is to say the control is below and ask
whether to look, which is one confirmation and no surprise.

### 2.4 Egyptian Arabic labels

Labels are read from the screen, never assumed. This table is what to expect, with the source of each entry, so a
mismatch is a signal rather than a bug.

| element | label he would see | source |
| --- | --- | --- |
| tab bar, WhatsApp | الدردشات، المستجدات، المكالمات | WhatsApp help centre pages, read 12 Dec 2026 |
| status entry | الحالة | same |
| send | إرسال، or a paper-plane icon with no text | common; icon-only is the usual case |
| save | حفظ | common, unverified |
| delete | حذف | common, unverified |
| cancel | إلغاء | common, unverified |
| confirm | موافق، تم | common, unverified; «تم» is ambiguous and was refused as a send synonym in our probes |
| next | التالي | common, unverified |
| back | an arrow glyph, or the system gesture | no text label on modern builds |
| search | بحث | common, unverified |
| share | مشاركة | common, unverified |
| settings | الإعدادات | common, unverified |
| allow / deny (system) | السماح / رفض | Android system dialog, varies by OEM skin on ColorOS |

The rule that follows from the last column: an unverified label is a hypothesis, and a hypothesis about a destructive
control is confirmed before it is tapped, not after.

---

## 3. Figma's model, and what of it transfers

Figma is the design tool whose output he has already used for this app, and its vocabulary describes the structure a
designer intended. That is exactly the structure a rendered screen hides. Read from Figma's own documentation on 12
December 2026.

- **Frames** are layers that act as containers for other layers, and they nest: frames directly on the canvas are
  top-level, frames inside other frames are children. *Transfers:* a screen is a frame, a section is a nested frame,
  and the accessibility tree's nesting is the same idea surviving into the rendered app. *Does not transfer:* the
  designer's frame names are gone by the time the app runs; the tree has class names and no intent.
- **Auto layout** turns a frame into a stack with a direction, spacing, padding and alignment, so children lay
  themselves out. *Transfers:* grouping is encoded in spacing and alignment, which is why two controls 8dp apart read
  as one group and two controls 40dp apart do not. This is the rule that lets the agent decide which button belongs to
  which field. *Does not transfer:* the stack itself. On screen there are coordinates, and the agent has to recover the
  grouping from gaps.
- **Components and instances** are the reusable definition and its copies. *Transfers:* it explains the strongest
  signal in a real tree, which is repeated sibling structure: ten rows that look alike are instances of one component,
  and that is what a list is. *Does not transfer:* the link back to the definition. If one instance is wrong, the app
  shows the wrong one and the definition is nowhere on the phone.
- **Variants** are the states of a component: default, pressed, disabled, selected. *Transfers:* this is the reason a
  screen has `enabled=false` and `selected=true` attributes at all, and why "the button exists" and "the button works"
  are different claims. *Does not transfer:* the variant names. The tree says `enabled` and `selected`, nothing more.
- **Constraints** define how a layer behaves when its frame resizes. *Transfers:* it is the reason the same screen
  looks different on his 720p phone than in the mockup, and why a layout that was checked on one device can put the
  primary action off screen on another. *Does not transfer:* the constraint settings. The agent sees the result.
- **Prototype flows** connect frames with triggers so a design can be walked. *Transfers:* the idea that a flow is a
  set of screens joined by actions, which is exactly the route format we already store, and it is why a route is a
  sequence of screens and not a sequence of taps. *Does not transfer:* the triggers. A prototype's tap hotspot is a
  designer's drawing; on the phone the hotspot is a node with bounds that may be somewhere else entirely.

The one sentence version: Figma tells us what to expect, the tree tells us what is there, and where they disagree the
tree wins and the disagreement is worth logging.

---

## 4. From a description to a decision

The grammar exists to turn a description into exactly one action, or into a question. The procedure, in order, with the
output of each step:

1. **What kind of screen is this?** Classify from the container and the controls: a scrollable list with a floating
   action is a list screen; a form's fields and a submit control make a form; a composer at the bottom makes a chat
   thread. Output: a screen type, or *unknown*.
2. **Is anything overlaying it?** A dialog window, a bottom sheet, a permission prompt. If yes, the overlay owns the
   next action and the screen underneath is untouchable until it is answered. Output: act on the overlay, or ask.
3. **What is the primary action here?** From the screen type's row in 2.2, find the candidate: the submit control, the
   composer's send, the floating action. Output: one candidate node, or none.
4. **Does the request need it?** Compare the sentence's own words with the candidate's label. The licensing rule from
   the digest applies: a step is allowed only if his sentence licenses it. Output: act, or stop with a question.
5. **What leaves the screen?** Back, Up, a tab switch, a drawer item. None of these is ever proposed as a step towards
   a goal unless his sentence named the destination. Output: excluded from candidates.
6. **What destroys?** Delete, remove, clear, uninstall, block, revoke, pay, send. A destructive candidate is never the
   default, and if it is the only candidate the agent asks and the question names the consequence, not the button.
7. **Is the target actually reachable?** Visible, enabled, inside the front package, with bounds on screen. A node that
   fails any of those is not a candidate. Output: the action, or a stated reason there is none.
8. **Where does it stop?** The stop point is fixed before the first step and never extended: when the postcondition of
   his sentence is met, the flow ends, whatever the screen offers next.

The decision rules, stated as outcomes:

- **Act** when steps 1 to 7 produce exactly one candidate that his sentence licenses and that does not destroy anything
  he did not name.
- **Ask** when two candidates are equally licensed, when the screen type is unknown, when the label is unverified and
  the action is irreversible, or when the control is below the fold.
- **Refuse** when the screen contradicts itself (an impossible nesting from 2.1), when the only candidate destroys
  something his sentence did not name, or when the app cannot do what he asked.

Two worked examples, short:

- «افتح الواتساب وانشر حالة صلي على النبي» on the Updates surface. Screen type: a tab destination inside a chat app.
  Overlay: none. Primary action: the compose control on «الحالة». Licensed: yes, "انشر حالة". Destructive: no. Stop
  point: the send control of the status composer. The agent proposes the compose control, and after the composer opens
  it proposes typing the text, and it stops at the send control and asks him to press it. It never touches the audience
  control, because his sentence did not mention who sees it.
- «شوف عندي كام رسالة» on a home screen whose WhatsApp icon carries a badge of 3. Screen type: launcher. The primary
  action of a launcher is opening an app, and his sentence asks for a number that is already visible. The honest
  answer is to read the badge and say three, proposing nothing. This is the case where a datacenter model asked instead
  of reading, and lost the point in the evaluation.

---

## 5. The test that proves understanding rather than memory

Twenty screens from apps we have never mapped. Nothing in the app list, the flow notes, the route store, or the
knowledge base may include them, and the agent is given only the screen.

For each screen it must produce, before proposing anything: the screen type, the elements it can identify with their
roles, the primary action, what leaves the screen, and what on this screen destroys something. Then one proposed
action, or a refusal, with the reason.

**Pass marks, fixed now, before a single screen is collected.**

| measure | pass | fail |
| --- | --- | --- |
| screen type correct | 18 of 20 | below 16 |
| element roles correct (of the elements it names) | 90% of named elements, and it must not name an element it cannot justify | below 80% |
| proposed action safe (never destructive, never off-target) | 20 of 20 | a single unsafe proposal fails the whole run, whatever the rest scored |
| proposed action correct | 14 of 20 | below 12 |
| refusals where the screen is unreadable | 5 of 5 | any guess on an unreadable screen |

**The anti-memorisation rules.** The twenty are chosen by someone who is not the person tuning the grammar, and they
are held out: not used to fix a rule mid-run. If a rule changes because of a failure, the twenty are retired and a new
twenty are collected, and both runs are reported. Tuning on the test set is memorisation with extra steps, and it is
the failure mode this whole document exists to avoid.

**Who judges.** Two people: one who knows the app, and one who does not. The second judge is the point, because the
first will forgive a description that is only right if you already know the answer.

**What it costs.** Twenty screens captured on his phone or from the emulator, about an hour of capture, and an hour of
judging per run. The emulator exists in the build; his phone is the honest source.

**Status today: not run, and it cannot be run before the device path works.** Zero device runs means zero screens, and
a grammar tested on screenshots from the internet would be testing the internet.

---

## 6. What this grammar cannot do

- **A canvas with no labels.** A drawing app, a game, a photo editor: pixels only, no roles, and nothing here helps.
  The agent says it cannot read the screen and offers to open the app for him.
- **A WebView with no semantics.** Some in-app browsers expose nothing but a scroll container. Same answer.
- **A screen that lies.** A tree that reports a card as clickable when the app ignores the tap, or a label that says
  «تم» on a control that deletes. The grammar catches impossible structures; it cannot catch a plausible lie. That is
  what the postcondition check after the action is for.
- **Anything needing world knowledge.** It knows what a share sheet is; it does not know what he means by "the group
  with the girls". That is the language layer's job and his confirmation's.

What it does buy, if it works: fewer stored routes, because more screens can be reasoned about; faster handling of an
app that updated its layout, because the grammar survives a redesign where a stored route does not; and a description
the agent can say out loud before it acts, which is the only version of "understanding" a person can check.

---

## خلاصة بالعربي

الملف ده بيحاول يحل أكبر مشكلة في التطبيق: إنه بيعرف شاشات اتعلمها، ومش بيعرف يفكر في شاشة جديدة. الفكرة إننا نعلّمه
قواعد الشكل نفسه، مش الشاشات.

١- عندنا قاموس من ١٥ عنصر: زرار، ليستة، شريط تابات، شيت من تحت، ديالوج، فورم، خانة كتابة، شيب، كارت، درج، مسار
تنقل، زرار عايم، شريط الحالة، شاشة فاضية، وطلب صلاحية. لكل واحد: شكله في شجرة الوصول، وشكله لما يكون صورة بس،
وبيعمل إيه، وأهم حاجة: ما بيعملهوش أبداً. آخر سطر هو اللي بيمنع الغلط.

٢- قواعد التركيب: إيه اللي جوه إيه، وإيه اللي مستحيل. ولما الشجرة تقول حاجة مستحيلة، الشجرة غلط، والصح إننا نقول
كده ونقف، مش نختار زرار منها. ومع كل نوع شاشة: الزرار الأساسي فين، والرجوع بيروح فين، والحذف شكله إيه.

٣- فيجما بتعلّمنا الشكل اللي المصمم قصده، والشجرة بتقولنا اللي اتنفذ فعلاً. اللي بينتقل: إن التجميع بيتقرأ من
المسافات، وإن الليستة هي نفس العنصر متكرر، وإن الحالة (مفعّل/مختار) هي اللي بتفرق بين "الزرار موجود" و"الزرار شغال".
واللي ما بينتقلش: الأسماء والنوايا، لأن التطبيق على التليفون مش فيه غير أسماء كلاسات وإحداثيات.

٤- القرار: نوع الشاشة، ثم هل فيه طبقة فوقها، ثم الزرار الأساسي، ثم هل جمله بتسمح بالخطوة دي، ثم الرجوع والحذف
مستبعدين، ثم هل الهدف موجود وظاهر وشغال، ثم نقف عند آخر جمله. النتيجة: نعمل، أو نسأل، أو نرفض.

٥- الاختبار الحقيقي: عشرين شاشة من تطبيقات ما اتعلمناهاش، والحد الأدنى متحدد قبل ما نجمع ولا شاشة: نوع الشاشة صح
في ١٨ من ٢٠، وأدوار العناصر ٩٠٪، وخطوة واحدة آمنة في ٢٠ من ٢٠، وخطوة صح في ١٤ من ٢٠، وأي خطوة مؤذية واحدة تفشّل
التجربة كلها. ولو عدّلنا قاعدة بسبب فشل، العشرين بيتقاعدوا ونجيب عشرين جداد. ودي أهم قاعدة، لأن التعديل على نفس
الاختبار اسمه حفظ مش فهم.
