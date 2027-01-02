#!/usr/bin/env bash
# Runs every test that can run without a phone. Run ./build.sh first: AppMatch needs the compiled app.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
JAR="$HOME/android-sdk/platforms/android-34/android.jar"
PURE="src/ai/ingobia/voice/Numbers.java src/ai/ingobia/voice/Player.java src/ai/ingobia/voice/Step.java src/ai/ingobia/voice/Ladder.java src/ai/ingobia/voice/Secrets.java src/ai/ingobia/voice/Proof.java src/ai/ingobia/voice/Run.java src/ai/ingobia/voice/Sheet.java src/ai/ingobia/voice/Mic.java src/ai/ingobia/voice/Negation.java src/ai/ingobia/voice/Lead.java src/ai/ingobia/voice/Waw.java src/ai/ingobia/voice/Confirm.java src/ai/ingobia/voice/Coverage.java src/ai/ingobia/voice/Cover.java src/ai/ingobia/voice/Walk.java src/ai/ingobia/voice/Find.java src/ai/ingobia/voice/Memory.java src/ai/ingobia/voice/MemoryFile.java src/ai/ingobia/voice/Sources.java src/ai/ingobia/voice/Stuck.java src/ai/ingobia/voice/Target.java src/ai/ingobia/voice/ScreenMap.java src/ai/ingobia/voice/ScreenNames.java src/ai/ingobia/voice/Talk.java src/ai/ingobia/voice/Cannot.java src/ai/ingobia/voice/Wish.java src/ai/ingobia/voice/Better.java src/ai/ingobia/voice/Inside.java src/ai/ingobia/voice/InsideMap.java src/ai/ingobia/voice/Yes.java src/ai/ingobia/voice/Teach.java src/ai/ingobia/voice/Shape.java src/ai/ingobia/voice/ArabicText.java src/ai/ingobia/voice/Translit.java src/ai/ingobia/voice/Command.java src/ai/ingobia/voice/CommandParser.java src/ai/ingobia/voice/Echo.java src/ai/ingobia/voice/Gate.java src/ai/ingobia/voice/Pick.java src/ai/ingobia/voice/Names.java src/ai/ingobia/voice/Kin.java src/ai/ingobia/voice/KinStore.java src/ai/ingobia/voice/Split.java src/ai/ingobia/voice/SplitPlan.java src/ai/ingobia/voice/LogMask.java src/ai/ingobia/voice/SendWords.java src/ai/ingobia/voice/NameSlot.java src/ai/ingobia/voice/ScreenCheck.java src/ai/ingobia/voice/AppMap.java src/ai/ingobia/voice/Lexicon.java src/ai/ingobia/voice/Launcher.java src/ai/ingobia/voice/Habits.java src/ai/ingobia/voice/Utilities.java src/ai/ingobia/voice/Calc.java src/ai/ingobia/voice/UpdateAsk.java src/ai/ingobia/voice/When.java src/ai/ingobia/voice/Notes.java src/ai/ingobia/voice/Notice.java src/ai/ingobia/voice/LogBook.java src/ai/ingobia/voice/LogCopy.java src/ai/ingobia/voice/Learned.java src/ai/ingobia/voice/Capture.java src/ai/ingobia/voice/GiveUp.java src/ai/ingobia/voice/Ear.java src/ai/ingobia/voice/Normalize.java src/ai/ingobia/voice/Explore.java src/ai/ingobia/voice/SafetyGate.java src/ai/ingobia/voice/RouteTap.java src/ai/ingobia/voice/Understanding.java src/ai/ingobia/voice/Ethics.java src/ai/ingobia/voice/EthicsRules.java src/ai/ingobia/voice/Hybrid.java src/ai/ingobia/voice/ChatIdentity.java src/ai/ingobia/voice/Revalidate.java src/ai/ingobia/voice/Chain.java src/ai/ingobia/voice/UxLog.java src/ai/ingobia/voice/Tier.java src/ai/ingobia/voice/StaticChecks.java src/ai/ingobia/voice/DecisionLine.java src/ai/ingobia/voice/Postcondition.java src/ai/ingobia/voice/KnowledgeBase.java src/ai/ingobia/voice/UpdateTrust.java src/ai/ingobia/voice/WatchList.java src/ai/ingobia/voice/Sensitive.java src/ai/ingobia/voice/ExecutionRecord.java src/ai/ingobia/voice/SendOnce.java src/ai/ingobia/voice/Budget.java src/ai/ingobia/voice/Resp.java src/ai/ingobia/voice/Exit.java src/ai/ingobia/voice/Perms.java src/ai/ingobia/voice/Token.java src/ai/ingobia/voice/Pace.java src/ai/ingobia/voice/Screen.java src/ai/ingobia/voice/Touch.java src/ai/ingobia/voice/Sections.java src/ai/ingobia/voice/AppSections.java src/ai/ingobia/voice/SectionPath.java src/ai/ingobia/voice/SectionWalk.java src/ai/ingobia/voice/RecordSay.java src/ai/ingobia/voice/RouteStore.java src/ai/ingobia/voice/RouteRecorder.java src/ai/ingobia/voice/RecordGate.java src/ai/ingobia/voice/Dues.java src/ai/ingobia/voice/BillPay.java src/ai/ingobia/voice/RecordFix.java src/ai/ingobia/voice/Records.java src/ai/ingobia/voice/RecordEdit.java src/ai/ingobia/voice/RecordRow.java src/ai/ingobia/voice/RecordFile.java src/ai/ingobia/voice/RecordExport.java src/ai/ingobia/voice/BillText.java src/ai/ingobia/voice/ScreenText.java src/ai/ingobia/voice/ReadScreen.java src/ai/ingobia/voice/PictureRead.java src/ai/ingobia/voice/Digits.java src/ai/ingobia/voice/DigitNet.java src/ai/ingobia/voice/DigitLine.java src/ai/ingobia/voice/DigitBind.java src/ai/ingobia/voice/WriteAhead.java src/ai/ingobia/voice/TapOnce.java src/ai/ingobia/voice/CodeWait.java src/ai/ingobia/voice/RouteKey.java src/ai/ingobia/voice/RouteTree.java src/ai/ingobia/voice/DigitFind.java src/ai/ingobia/voice/Elder.java src/ai/ingobia/voice/ElderFeed.java src/ai/ingobia/voice/Match.java src/ai/ingobia/voice/MicSay.java src/ai/ingobia/voice/WakeRename.java src/ai/ingobia/voice/FixPair.java src/ai/ingobia/voice/FixLog.java src/ai/ingobia/voice/Line.java src/ai/ingobia/voice/AskRule.java src/ai/ingobia/voice/CodeAsk.java src/ai/ingobia/voice/RoleWords.java src/ai/ingobia/voice/MoneyGuard.java src/ai/ingobia/voice/Reading.java src/ai/ingobia/voice/Wide.java src/ai/ingobia/voice/Format.java src/ai/ingobia/voice/Guards.java src/ai/ingobia/voice/Targets.java src/ai/ingobia/voice/SendGate.java src/ai/ingobia/voice/Untrusted.java src/ai/ingobia/voice/Inflection.java src/ai/ingobia/voice/StatusProof.java src/ai/ingobia/voice/StatusSize.java src/ai/ingobia/voice/Retrieve.java src/ai/ingobia/voice/Stage.java src/ai/ingobia/voice/AppIds.java src/ai/ingobia/voice/Protect.java src/ai/ingobia/voice/AppNames.java src/ai/ingobia/voice/Compose.java src/ai/ingobia/voice/TrainedPath.java src/ai/ingobia/voice/IngobiaModel.java src/ai/ingobia/voice/Corrector.java src/ai/ingobia/voice/SkelBuild.java src/ai/ingobia/voice/RouteExec.java src/ai/ingobia/voice/TapAsk.java src/ai/ingobia/voice/MeasureMode.java src/ai/ingobia/voice/TurnMark.java src/ai/ingobia/voice/MemoryLine.java src/debug/ai/ingobia/voice/CorpusRun.java src/ai/ingobia/voice/Template.java src/ai/ingobia/voice/TemplateWalk.java src/ai/ingobia/voice/TextEngine.java src/ai/ingobia/voice/DeviceWords.java src/ai/ingobia/voice/Dest.java src/ai/ingobia/voice/RouteState.java src/ai/ingobia/voice/Explorer.java src/ai/ingobia/voice/Lesson.java src/ai/ingobia/voice/Dict.java src/ai/ingobia/voice/TreeGate.java src/ai/ingobia/voice/OemPath.java src/ai/ingobia/voice/Report.java src/ai/ingobia/voice/NameBook.java src/ai/ingobia/voice/SafeLog.java src/ai/ingobia/voice/Repair.java src/ai/ingobia/voice/Heard.java src/ai/ingobia/voice/Alive.java src/ai/ingobia/voice/Dial.java src/ai/ingobia/voice/Speech.java src/ai/ingobia/voice/SettingsSafe.java src/ai/ingobia/voice/AppTerms.java src/ai/ingobia/voice/ScreenShape.java src/ai/ingobia/voice/Learners.java src/ai/ingobia/voice/Io.java src/ai/ingobia/voice/Timing.java src/ai/ingobia/voice/FirstRun.java src/ai/ingobia/voice/Abi.java src/ai/ingobia/voice/Device.java src/ai/ingobia/voice/Skel.java src/ai/ingobia/voice/Expect.java src/ai/ingobia/voice/RoutePlan.java src/ai/ingobia/voice/RouteRun.java src/ai/ingobia/voice/RoutePrompt.java src/ai/ingobia/voice/RouteGate.java src/ai/ingobia/voice/RouteSession.java src/ai/ingobia/voice/SearchAsk.java src/ai/ingobia/voice/Correction.java src/ai/ingobia/voice/Recipient.java src/ai/ingobia/voice/Typing.java src/ai/ingobia/voice/Ambiguity.java src/ai/ingobia/voice/Clock.java src/ai/ingobia/voice/TaskState.java src/ai/ingobia/voice/IntentModel.java src/ai/ingobia/voice/IntentRoute.java src/ai/ingobia/voice/Assist.java src/ai/ingobia/voice/Registry.java src/ai/ingobia/voice/Signature.java src/ai/ingobia/voice/MapBuild.java src/ai/ingobia/voice/Navigate.java src/ai/ingobia/voice/LocalStep.java src/ai/ingobia/voice/LocalRoute.java src/ai/ingobia/voice/Paths.java src/ai/ingobia/voice/Walker.java src/ai/ingobia/voice/Prep.java src/ai/ingobia/voice/WordMatch.java src/ai/ingobia/voice/Words.java src/ai/ingobia/voice/BrainStep.java src/ai/ingobia/voice/BrainLog.java src/ai/ingobia/voice/Deep.java src/ai/ingobia/voice/Hand.java src/ai/ingobia/voice/Entry.java src/ai/ingobia/voice/KnownApps.java src/ai/ingobia/voice/Limits.java src/ai/ingobia/voice/Pages.java src/ai/ingobia/voice/Loop.java src/ai/ingobia/voice/WebHand.java src/ai/ingobia/voice/PhoneReport.java src/ai/ingobia/voice/DeadEnds.java src/ai/ingobia/voice/Links.java src/ai/ingobia/voice/LinkStore.java src/ai/ingobia/voice/Browsing.java src/ai/ingobia/voice/Plan.java src/ai/ingobia/voice/Pending.java src/ai/ingobia/voice/Route.java src/ai/ingobia/voice/Attempts.java src/ai/ingobia/voice/VerbFix.java src/ai/ingobia/voice/Ask.java src/ai/ingobia/voice/Resume.java src/ai/ingobia/voice/Wav.java src/ai/ingobia/voice/Labels.java src/ai/ingobia/voice/Diagnostics.java src/ai/ingobia/voice/VoiceSession.java src/ai/ingobia/voice/Json.java src/ai/ingobia/voice/Pronounce.java src/ai/ingobia/voice/AppDictionary.java src/ai/ingobia/voice/Engine.java src/ai/ingobia/voice/EnginePick.java src/ai/ingobia/voice/PackRules.java src/ai/ingobia/voice/Action.java src/ai/ingobia/voice/Steps.java src/ai/ingobia/voice/Planner.java src/ai/ingobia/voice/Grammar.java src/ai/ingobia/voice/Brain.java src/ai/ingobia/voice/Actions.java src/ai/ingobia/voice/Vague.java src/ai/ingobia/voice/Strip.java src/ai/ingobia/voice/PostWalk.java src/ai/ingobia/voice/Needs.java src/ai/ingobia/voice/Signal.java src/ai/ingobia/voice/Glue.java src/ai/ingobia/voice/Silent.java src/ai/ingobia/voice/Sections2.java src/ai/ingobia/voice/StepProof.java src/ai/ingobia/voice/PageView.java src/ai/ingobia/voice/StepPlan.java src/ai/ingobia/voice/Tour.java src/ai/ingobia/voice/PageText.java src/ai/ingobia/voice/RuntimeDictionary.java src/ai/ingobia/voice/Say.java src/ai/ingobia/voice/SpeechGate.java src/ai/ingobia/voice/Whisper.java src/ai/ingobia/voice/HomePlan.java src/ai/ingobia/voice/AiSettingsPlan.java src/ai/ingobia/voice/ListeningPlan.java src/ai/ingobia/voice/EnterPlan.java src/ai/ingobia/voice/WakeName.java src/ai/ingobia/voice/Delta.java src/ai/ingobia/voice/PatchPick.java src/ai/ingobia/voice/SpendChat.java src/ai/ingobia/voice/StatusGuard.java src/ai/ingobia/voice/ProfileTarget.java src/ai/ingobia/voice/AppTable.java src/ai/ingobia/voice/AppPkg.java src/ai/ingobia/voice/ProfileTap.java src/ai/ingobia/voice/UpdateNotice.java src/ai/ingobia/voice/PersonAsk.java src/ai/ingobia/voice/Facts.java src/ai/ingobia/voice/Html.java src/ai/ingobia/voice/AskWhen.java src/ai/ingobia/voice/Tail.java src/ai/ingobia/voice/LeadVerb.java src/ai/ingobia/voice/Section.java src/ai/ingobia/voice/NextTime.java src/ai/ingobia/voice/LaterGate.java src/ai/ingobia/voice/VerbForm.java src/ai/ingobia/voice/Close.java src/ai/ingobia/voice/StateAsk.java src/ai/ingobia/voice/Capability.java src/ai/ingobia/voice/ReasonHour.java src/ai/ingobia/voice/Volume.java src/ai/ingobia/voice/Addressed.java src/ai/ingobia/voice/SendAsk.java src/ai/ingobia/voice/LaterOpen.java src/ai/ingobia/voice/NearDay.java src/ai/ingobia/voice/ContactsSay.java src/ai/ingobia/voice/EmergencySay.java src/ai/ingobia/voice/DisplaySay.java src/ai/ingobia/voice/SelfCheck.java src/ai/ingobia/voice/Stages.java src/ai/ingobia/voice/Wait.java src/ai/ingobia/voice/AppAsk.java src/ai/ingobia/voice/PathAsk.java src/ai/ingobia/voice/BareState.java src/ai/ingobia/voice/StateQ.java src/ai/ingobia/voice/Goal.java src/ai/ingobia/voice/DidYouMean.java src/ai/ingobia/voice/HisWords.java src/ai/ingobia/voice/Describes.java src/ai/ingobia/voice/Ref.java src/ai/ingobia/voice/Reply.java src/ai/ingobia/voice/SelfFix.java src/ai/ingobia/voice/TimeInName.java src/ai/ingobia/voice/Body.java src/ai/ingobia/voice/Photo.java src/ai/ingobia/voice/Schedule.java src/ai/ingobia/voice/CloseApp.java src/ai/ingobia/voice/Roles.java src/ai/ingobia/voice/ReadOut.java src/ai/ingobia/voice/TakeAway.java src/ai/ingobia/voice/Reminders.java src/ai/ingobia/voice/ReminderFile.java src/ai/ingobia/voice/Every.java src/ai/ingobia/voice/AskTime.java src/ai/ingobia/voice/Repeat.java src/ai/ingobia/voice/CommandWords.java src/ai/ingobia/voice/PronounTarget.java src/ai/ingobia/voice/ClockQ.java src/ai/ingobia/voice/Undo.java src/ai/ingobia/voice/Shot.java src/ai/ingobia/voice/LockNow.java src/ai/ingobia/voice/Setting.java src/ai/ingobia/voice/NoSwitch.java src/ai/ingobia/voice/WordFix.java src/ai/ingobia/voice/Consent.java src/ai/ingobia/voice/Length.java src/ai/ingobia/voice/AssistAsk.java src/ai/ingobia/voice/TwoPeople.java src/ai/ingobia/voice/CallAsk.java src/ai/ingobia/voice/ShapePick.java src/ai/ingobia/voice/Ink.java src/ai/ingobia/voice/Countdown.java src/ai/ingobia/voice/LastPlan.java src/ai/ingobia/voice/FontPlan.java src/ai/ingobia/voice/Tally.java"
# Every test file must be compiled and run. A test that exists but never runs is a green that means nothing:
# WideTest sat outside this script once while the suite reported PASS, and the defect it was written for shipped.
# THE APP ITSELF MUST BUILD. Until 17 December this suite compiled the pure files and the path mirror, so
# ListeningService could fail to compile while the suite said PASS - and every "SUITE: PASS" of that day was a
# weaker proof than it looked. This compiles every file the app ships, with the app's own classpath.
# the build token class is generated by build.sh into build/gen; a tree that has never been built still compiles,
# with the placeholder value that refuses every measurement ask
if [ ! -f build/gen/ai/ingobia/voice/BuildToken.java ]; then mkdir -p build/gen/ai/ingobia/voice && printf 'package ai.ingobia.voice;\npublic final class BuildToken {\n    private BuildToken() { }\n    public static final String VALUE = "unset";\n}\n' > build/gen/ai/ingobia/voice/BuildToken.java; fi
APPC="$JAR:app-libs/vosk-classes.jar:app-libs/jna-classes.jar:app-libs/tess-classes.jar"
# the suite is a measurement build: it compiles src/debug (the door) and not the release stub, exactly like DEBUG=1
APP_SRC="$(find src -name '*.java' ! -path 'src/ai/ingobia/voice/MeasureDoor.java' ! -path 'src/debug/*'; find src/debug -name '*.java'; if [ -d build/gen ]; then find build/gen -name '*.java'; fi)"
if ! javac --release 11 -encoding UTF-8 -nowarn -classpath "$APPC" -d /tmp/app-build-check $APP_SRC 2>/tmp/app-build.log; then
  echo 'FAIL the app does not build. The first errors:'
  head -20 /tmp/app-build.log
  exit 1
fi
echo 'build: every file the app ships compiles with the app own classpath'
python3 tools/app_files.py || exit 1
# THE CORPUS IS FROZEN BY ITS BYTES (main, 27 December): a number is only comparable with the corpus it was measured
# on, and a row count that stayed the same says nothing about the rows. Any change here has to be logged in PLAN.md
# with the numbers before and after, then written with `python3 tools/corpus_freeze.py --write`.
python3 tools/corpus_freeze.py || { echo 'the corpus does not match its frozen fingerprint'; exit 1; }
# THE ARCHIVE STEP IS REHEARSED ON A THROWAWAY SITE (main, 27 December): three publishes in one day left the release
# before them without a file. A step that is only described in a comment is not a step.
python3 tools/archive_release.py --rehearse || { echo 'the release does not archive itself'; exit 1; }
# the harness and the APK must compile the same code: a number measured on a computer is worth nothing if the
# computer compiled different files from the ones that ship (his rule, 15 December)
python3 tools/pure_check.py || { echo 'the harness and the APK are not compiling the same code'; exit 1; }
# THE BINARY MUST BE THIS TREE'S BINARY (26 December): 466 shipped a build made from a tree where Home.java was
# still release-465's, and every gate was green, because nothing compared the binary to the source it claims to
# be built from. The checker's own logic is checked here, so a check that cannot separate is not a check.
python3 tools/apk_proof.py --self-check || { echo 'the APK proof cannot tell a literal from a comment'; exit 1; }
python3 tools/corpus_check.py
# WHICH CORPUS THIS RUN IS MEASURING (main, 23 December): frozen as v1, checked against its own sha, printed so a
# number can never be read as belonging to a different held-out set than the one it came from.
python3 tools/corpus_version.py || exit 1
# DOES THE GENERATOR STILL MAKE THE FROZEN CORPUS (main, 23 December): regenerate into a temp directory and
# compare rows. His corrections live in the generator now, so a regeneration cannot quietly undo one.
python3 tools/corpus_drift.py || exit 1
# THE RECORDER'S CONDITIONS (main, 23 December): open only while recording, the status path untouched, failure
# closed, a step cap. A condition in a comment is not a condition.
python3 tools/recorder_gate.py || exit 1
python3 - <<'LONGSTEP'
import glob, sys
# A STEP THAT CAN WAIT LONGER THAN THE WATCHDOG'S SHORT CAP MUST SAY SO (main, 22 December). A page that answers in
# 25 seconds is work, not a hang, and a watchdog that cut it off would tell him «مسمعتش» while the app was busy.
# So every class that opens a connection declares itself long, and this check fails the build if one does not.
missing = []
for f in sorted(glob.glob('src/**/*.java', recursive=True)):
    src = open(f, encoding='utf-8').read()
    if 'openConnection' in src and 'TurnMark.beginLong' not in src:
        missing.append(f)
if missing:
    print('FAIL these classes open a connection and never declare the step long:')
    for m in missing: print('  ' + m)
    sys.exit(1)
print('long steps: every class that opens a connection declares itself long')
LONGSTEP
python3 - <<'PYFACTS'
import sys
sys.path.insert(0, 'tools')
from reread_facts import facts_in
# The measurement side and the app's own reader must read a turn's facts the same way. 8.93 glued the facts onto the
# status word and only the app's reader was kept in step, so the Python reader wrote down five rows that spoke as
# silence (22 December). Same three shapes here as in test/CorpusRunTest.
cases = [
    ("STAGE \u00b7 GATE_0|CMD \u00b7 UNKNOWN|SILENT \u00b7 KEPT_R0S1", "R0S1"),
    ("STAGE \u00b7 GATE_0|SILENT \u00b7 KEPT \u00b7 R0S1", "R0S1"),
    ("STAGE \u00b7 GATE_0|SILENT \u00b7 DROPPED_R1S0", "R1S0"),
    ("STAGE \u00b7 GATE_0|SILENT \u00b7 KEPT", ""),
    ("STAGE \u00b7 GATE_0|CMD \u00b7 UNKNOWN", ""),
    # a row with a retry holds two turns and two facts lines; the row's answer is the last turn (rows 540, 542, 545)
    ("STAGE \u00b7 GATE_0|SILENT \u00b7 KEPT \u00b7 R1S1|STAGE \u00b7 SAID_IN|STAGE \u00b7 GATE_0|MODEL \u00b7 REMIND|SILENT \u00b7 KEPT \u00b7 R0S1", "R0S1"),
]
bad = [(line, want, facts_in(line)) for line, want in cases if facts_in(line) != want]
if bad:
    print('FAIL the measurement reader does not read the facts the app writes:')
    for line, want, got in bad:
        print('  want %r got %r  <- %s' % (want, got, line))
    sys.exit(1)
print('facts: the measurement reader reads both shapes the app writes, and reads no facts where there are none')
PYFACTS
# a decision attributed to the owner with no message id is a false attribution, and two shipped that way (8.26,
# decision-1077). This check is the thing that stops the third one.
python3 tools/claim_check.py || { echo "a decision is attributed to the owner with no message id"; exit 1; }
python3 - <<'PYCHECK'
import glob, os, re, sys
here = os.path.dirname(os.path.abspath('test/run.sh'))
script = open('test/run.sh', encoding='utf-8').read()
runs = set(re.findall(r'^run ([A-Za-z0-9_]+)', script, re.M))
missing = []
marked = []
for f in sorted(glob.glob('test/*.java')):
    src = open(f, encoding='utf-8').read()
    if 'public static void main' not in src:
        continue
    name = os.path.basename(f)[:-5]
    if name not in runs:
        if '// not a suite test: ' in src:
            marked.append(name)
            continue
        missing.append(name)
if missing:
    print('FAIL: these test files have a main and are not run by this script:')
    for m in missing:
        print('  ' + m)
    print('Add them to the run list, or delete them. A test nobody runs is not a test.')
    sys.exit(1)
print('discovery: every test file with a main is in the run list, or says why it is not')
print('  not in the suite, by their own note: ' + (', '.join(marked) if marked else 'none'))
PYCHECK

# The training reads the sentences the app itself teaches (IntentModel.SEED and COVERAGE) out of the app's own
# source. That file was missing for every training run in this repo and the loader skipped it in silence, so the
# model learned from the generator alone and lost the sentences the app already teaches.
python3 - <<'PYTAUGHT'
import os, subprocess, sys, tempfile
sys.path.insert(0, 'tools')
import app_taught as A
rows = A.tables()
if len(rows) < 100:
    print('FAIL the app teaches only %d sentences, expected the SEED and COVERAGE tables' % len(rows))
    sys.exit(1)
labels = {l for l, _ in rows}
for must in ('CALL', 'OPEN', 'ALARM', 'SEND'):
    if must not in labels:
        print('FAIL the app\'s taught sentences have no %s row' % must)
        sys.exit(1)
tmp = os.path.join(tempfile.mkdtemp(), 'app_taught.tsv')
subprocess.run([sys.executable, 'tools/app_taught.py', '--out', tmp], check=True, capture_output=True)
n = sum(1 for line in open(tmp, encoding='utf-8') if '\t' in line)
if n < 100:
    print('FAIL tools/app_taught.py wrote %d rows' % n)
    sys.exit(1)
print('taught: the app\'s own tables give %d sentences in %d labels, written and read back' % (len(rows), len(labels)))
PYTAUGHT

# The model the phone loads is read by position with IngobiaModel.LABELS: a file with a different class count
# renames the last classes. tools/model_compare.py reads the phone's own list for exactly this reason.
python3 - <<'PYMODEL'
import os, sys
sys.path.insert(0, 'tools'); sys.path.insert(0, 'model')
import model_compare as mc
import ingobia_model as M
labels = mc.phone_labels()
if len(labels) != 16:
    print('FAIL the measure reads %d labels from IngobiaModel.java, the app has 16' % len(labels))
    sys.exit(1)
if labels[:len(M.LABELS)] != list(M.LABELS):
    print('FAIL the training label order is not the app\'s order: %s vs %s' % (M.LABELS, labels))
    sys.exit(1)
print('model: the measure reads the app\'s %d labels in the app\'s order, and the training list is its first %d'
      % (len(labels), len(M.LABELS)))
PYMODEL

# The gate has to be able to read the key it compares. aapt2 has no `certificates` subcommand, and for every
# release up to 6.18 the gate printed a skip and compared nothing: a check that reports and never checks.
python3 - <<'PYGATE'
import re, sys
sys.path.insert(0, 'tools')
import patch_gate as g
digest, tool = g.cert_of('ingobia-ai.apk')
if not digest or not re.fullmatch(r'[0-9a-f]{64}', digest):
    # a runner has no key and builds with --no-sign, so there is nothing to read there. That is said out loud, not
    # skipped in silence, and the key is still compared on the machine that signs the release (22 December: the ci
    # job was red on every push for this, which is a check nobody can read).
    if g.unsigned('ingobia-ai.apk'):
        print('gate: this APK is unsigned (a --no-sign build and no key on this machine), so there is no signing key '
              'to read here; the key is compared on the release machine')
    else:
        print('FAIL the gate cannot read the signing key of the APK in this repo: %s' % tool)
        sys.exit(1)
# and a file that is not an APK is not "unsigned" either: it is unreadable, and that is still a failure
if g.unsigned('README.md'):
    print('FAIL the gate calls a file that is not an APK "unsigned", so a broken read would look like a missing key')
    sys.exit(1)
none, why = g.cert_of('README.md')
if none is not None:
    print('FAIL the gate claims a signing key for a file that is not an APK')
    sys.exit(1)
if not why:
    print('FAIL the gate cannot say why it found no key, so a broken check would look like a missing one')
    sys.exit(1)
inside = g.aapt('ingobia-ai.apk')
if inside.get('versionCode') is None or not inside.get('versionName'):
    print('FAIL the gate cannot read the version inside the APK in this repo (tool: %s)' % g.packaging_tool())
    sys.exit(1)
# the number that is announced has to be the number the file carries. Main found the published file saying 369
# inside while version.json said 370 (21 December, and the third time a number and the file disagreed), so this is
# a failure now, not a line in the log.
import json as _json
want = _json.load(open('version.json', encoding='utf-8'))
if str(inside.get('versionCode')) != str(want.get('versionCode')) \
        or str(inside.get('versionName')) != str(want.get('versionName')):
    print('FAIL the file says %s (%s) inside it and version.json says %s (%s): what is announced must be what the'
          ' file carries' % (inside.get('versionName'), inside.get('versionCode'),
                             want.get('versionName'), want.get('versionCode')))
    sys.exit(1)
# and every release needs a patch from the release before it, or a phone on that release downloads the whole file
# and finds itself on the same number, which is the update complaint itself
prev = want.get('previous') or []
if prev:
    before = prev[0].rsplit('/', 1)[-1].replace('ingobia-ai-', '').replace('.apk', '')
    have = [p.get('fromName') for p in (want.get('patches') or [])]
    if before not in have:
        print('FAIL version.json has no patch from %s, the release before this one (patches start at %s)'
              % (before, have[0] if have else 'none'))
        sys.exit(1)
# every patch has to produce the published file, and the file on disk has to be the one the manifest names. The old
# check compared each patch with the version it came from and missed 43 patches whose result was an older build that
# version.json announced as if it were the new one (main found it on the live site, 21 December, twice in one hour).
import hashlib as _hash
_sha = want.get('sha256') or ''
for _p in (want.get('patches') or []):
    if _p.get('resultSha256') != _sha:
        print('FAIL the patch from %s produces %s, and the published file is %s: the patch would install a different'
              ' build and announce it as this one' % (_p.get('fromName'), str(_p.get('resultSha256'))[:12], _sha[:12]))
        sys.exit(1)
    _f = 'patches/%s-%s.bin' % (_p.get('fromCode'), want.get('versionCode'))
    try:
        _b = open(_f, 'rb').read()
    except FileNotFoundError:
        # THE CODE BRANCH KEEPS NO PATCH FILE: the site is published from its own branch, so a runner has no
        # patches/ at all. The patch is still checked here - against the published file itself - and the line says
        # which of the two it read, because "not in the tree" used to be a failure on every push (22 December).
        _b = None
        try:
            import urllib.request as _u
            _b = _u.urlopen(_p.get('url'), timeout=60).read()
            print('patch from %s: not in the tree, read from the site (%d bytes)' % (_p.get('fromName'), len(_b)))
        except Exception as _e:
            print('patch from %s: not in the tree and the site could not be read here (%s); the patch files are'
                  ' checked on the release machine, which builds them' % (_p.get('fromName'), _e.__class__.__name__))
            continue
    if _hash.sha256(_b).hexdigest() != _p.get('sha256'):
        print('FAIL %s is not the file version.json describes (stale patch on disk)' % _f)
        sys.exit(1)
    if len(_b) != _p.get('size'):
        print('FAIL %s is %d bytes and version.json says %s' % (_f, len(_b), _p.get('size')))
        sys.exit(1)
page = open('index.html', encoding='utf-8').read()
if g.headings_without_content(page) or g.hanging_labels(page):
    print('FAIL the page in this repo has a title or a label with nothing under it: %s %s'
          % (g.headings_without_content(page), g.hanging_labels(page)))
    sys.exit(1)
bad_title = '<div><h2>عنوان فاضي</h2></div><div><h2>عنوان</h2><ul><li>حاجة</li></ul></div>'
if g.headings_without_content(bad_title) != ['عنوان فاضي']:
    print('FAIL the gate does not see a title with nothing under it')
    sys.exit(1)
bad_label = '<ul><li>السماع من غير نت. <b>لسه متجربش على تليفون</b>.</li></ul>'
if g.hanging_labels(bad_label) != ['لسه متجربش على تليفون']:
    print('FAIL the gate does not see a bold label hanging at the end of a sentence')
    sys.exit(1)
if not g.signing_candidates():
    print('FAIL the gate has no signing tool to try at all')
    sys.exit(1)
# the summary has to survive the unsigned case too: it read digest[:16] and tool, and on a runner with no key both
# are None, so the check crashed with a TypeError after doing its work (ci, 22 December)
print('gate: the signing key is read from the APK itself with %s (%s...), a file that is not an APK yields no key,'
      ' the version inside the APK reads %s (%s) with %s, and a title or a label with nothing under it is seen'
      % (tool or 'no key on this machine', (digest or '')[:16] or 'unsigned',
         inside['versionName'], inside['versionCode'], g.packaging_tool()))
PYGATE

rm -rf out-test
mkdir -p out-test
# every test file that belongs to the suite: the probes say why they do not, and they are left out here because
# they need things the suite does not have (a live endpoint, a model bundle, the compiled app)
SUITE_TESTS=$(grep -L '^// not a suite test: ' test/*.java)
javac --release 11 -encoding UTF-8 -d out-test $PURE $(find test/stub -name '*.java') test/ShippedPath.java $SUITE_TESTS
# THE COMMIT out-test IS (main, 31 December): the same stamp build/classes carries, because the suite and the gate both
# read classes and a number must name the commit it came from. Dirty tree = no commit, and the gate says so.
python3 tools/build_stamp.py --write out-test
# The probes are left out of the suite, but a probe a script drives must still compile: picture-e2e.sh runs
# PictureE2E from the image, and while this line was missing the script died on a missing class and the suite
# said PASS anyway.
if [ -f test/PictureE2E.java ]; then
  javac -encoding UTF-8 -cp out-test -d out-test test/PictureE2E.java
fi
set +e
FAILS=0
# Two optional bounds so the suite can be run in two halves on a machine that cannot hold it in one go: TEST_SKIP
# skips that many programs, TEST_ONLY stops after that many. Unset means every program runs, which is what the build
# and the release gate use.
SKIP="${TEST_SKIP:-0}"
ONLY="${TEST_ONLY:-0}"
RAN=0
run() {
  prog=$1; n=$2; shift 2
  if [ "$SKIP" -gt 0 ]; then SKIP=$((SKIP - 1)); return 0; fi
  if [ "$ONLY" -gt 0 ] && [ "$RAN" -ge "$ONLY" ]; then return 0; fi
  RAN=$((RAN + 1))
  # the phone is in Cairo, and a number that moves with the machine's clock is not a number: on the CI runner
  # (UTC) every hour came out two hours late and AskQuestionTest read 10:00 where the app sets 08:00. The time
  # zone is pinned here, next to the fixed instant the tests already pin (found 21 December, reading the ci
  # annotations of a red run).
  out=$(java -Dfile.encoding=UTF-8 -Duser.timezone=Africa/Cairo -cp out-test "$prog" "$@" 2>&1)
  code=$?
  echo "$out" | tail -n "$n"
  if [ "$code" -ne 0 ] || echo "$out" | grep -qE '^FAIL |^FAILED|[1-9][0-9]* FAILED|[1-9][0-9]* failed'; then
    echo "TEST FAILED: $prog (exit $code)"
    echo "$out" | grep -E '^FAIL |^FAILED|[1-9][0-9]* FAILED|[1-9][0-9]* failed' | head -20
    FAILS=$((FAILS + 1))
  fi
}
# A CLASS OLDER THAN ITS SOURCE FAILS THE RUN (main, 31 December): a stale Clock.class in out-test made a test report a
# defect that was not in the code, and the same hole can hide a green that is not there. It runs before the first test.
python3 tools/stale_classes.py || { echo 'SUITE: FAIL (a class in out-test is older than its source: the run would measure old code)'; exit 1; }

run PipelineTest 3
run Check 2
run WavTest 8
run LabelsTest 3
run SessionTest 3
run AppDictTest 4 .
run FailureTest 3
run BrainTest 2
run NamesTest 4
run PlanTest 4
run RouteTest 3
run StatusTest 3
run SplitTest 3
run PartsTest 12
run HeldOutTest 6
run NoticeTest 6
run LogCopyTest 6
run LearnedTest 6
run NormalizeTest 6
run ExploreTest 6
run SafetyTest 6
run ExplorerTest 6
run LessonTest 6
run DictTest 6
run CorrectionTest 6
run RecipientTest 6
run TypingTest 6
run AmbiguityTest 6
run CoverageTest 8
run TreeGateTest 6
run OemPathTest 6
run ReportTest 40
run SafeLogTest 6
run RepairTest 8
run MangledTest 10
run HeardTest 6
run CompoundTest 10
run AliveTest 6
run DialTest 6
run OpenTest 8
run SendConfirmTest 6
run SpeechTest 6
run TimingTest 6
run FirstRunTest 6
run AbiTest 6
run PrevArchiveTest 6
run GiveUpTest 6
run EarTest 6
run EarWireTest 6
run CloudTextTest 8
run DeviceTest 10
run SkelTest 8
run RoutePlanTest 8
run RouteCloudTest 8
run SearchAskTest 8
run ModelPortTest 10
run EthicsTest 6
run CalcTest 4
run LengthFaultTest 3
run TallyTest 3
run DidYouMeanTest 3
run HisWordsTest 3
run SayTest 60
run NeedsTest 60
run ElderDoorTest 60
run DeviceRunTest 60
run CorpusRunTest 60
run UnicodeScriptTest 60
run PatternFlagsTest 60
run LogTextTest 60
run ReleaseTest 60
run SectionsTest 60
run GatesTest 60
run MapPlanTest 60
run CapabilityTest 60
run VolumeTest 60
run SearchInTest 60
run BareNameTest 60
run StagesTest 60
run SpokenCalcTest 60
run CorrectorVerbTest 120
run StateFamilyTest 60
run StateQTest 60
run GoalTest 60
run RecipientRuleTest 60
run PronounContextTest 60
run OpenReadTest 60
run TwoPeopleTest 60
run ConsentTest 60
run AppAskTest 60
run InsideAskTest 60
run SaidCleanTest 120
run WaitTest 60
run NoSleepTest 60
run AskEchoTest 120
run AssistAskTest 60
run CalendarClockRuleTest 60
run WordFixTest 60
run SettingTest 60
run NoSwitchTest 60
run LockTest 60
run ShotTest 60
run UndoTest 60
run PhotoTest 60
run ScheduleTest 60
run RoleTest 60
run AskQuestionTest 60
run ReadOutTest 60
run GreetingTest 60
run DetailTest 60
run StatusAskTest 60
run VolumeStateTest 60
run RecipientStateTest 60
run SendTimeTest 60
run RemindAskTest 60
run ReasonFormTest 60
run ZeroLengthTest 60
run HourQuestionDigitsTest 60
run PassedTodayBothPathsTest 60
run BareWeekdayTest 60
run HourlyRepeatTest 60
run DayOfMonthQuestionTest 60
run MonthAwayLineTest 60
run RepeatNoHourTest 60
run ReminderSubjectTest 60
run PrayerBothPathsTest 60
run TimerNameTest 60
run TimeWordSpellingTest 60
run MessageBodyTest 60
run BareHourTest 60
run CoverFoldTest 60
run PronounCallTest 60
run AppTableTest 60
run AppTableNamesTest 60
run ClockQTest 60
run CallsTest 60
run AppWordTest 60
run EngineHeapTest 120
run StepProofTest 60
run PageViewTest 60
run StepPlanTest 60
run TourTest 60
run PageTextTest 60
run NavLinkTest 60
run DangerWordsTest 60
run WalkerTest 60
run PrepTest 60
run WordMatchTest 60
run KeptNamesTest 60
run BrainLogTest 60
run DeepTest 60
run MemoryTest 60
run FindTest 60
run MapReadTest 60
run WalkTest 60
run CoverTest 60
run CoverageTest 60
run ConfirmTest 60
run WawTest 60
run AppCloseTest 90
run VerbFormsTest 90
# «تنبيه» is a reminder, and «حط» alone does not make an appointment (23 December: the two external sets each had
# exactly one wrong class left, and it was this one)
run ReminderNounTest 90
run MicTest 60
run LeadTest 90
run RelativeTimeTest 60
run SheetTest 60
run RunTest 60
run ProofTest 60
run SecretsTest 60
run LadderTest 60
run StepTest 60
run PlayerTest 60
run NumbersTest 60
run LoopTest 60
run WalkTest 60
run PhoneReportTest 60
run DeadEndsTest 60
run IntentVerbTest 60
run LimitsTest 60
run TorchTest 60
run WhenEventTest 60
run TimeMomentTest 60
run AttemptsTest 60
run VerbFixTest 60
run FrameTest 60
run LightTest 60
run SeeTest 60
run EndToEndTest 120
run LinksTest 60
run LinkStoreTest 60
run BrowsingTest 60
run ReplayTest 60
run MoneyTest 60
run SignalTest 60
run LaterGateTest 60
run StatusBodyTest 60
run UnderstandingTest 90
run ReviewTest 8
run BreakTest 20
run ApiLevelTest 8
run DictRealTest 6 assets/appdict.tsv
if [ -f /downloads/ingobia-public-*.zip ] 2>/dev/null || ls /downloads/ingobia-public-*.zip >/dev/null 2>&1; then
  javac --release 11 -encoding UTF-8 -d out-test test/SanitiseTest.java
  java -Dfile.encoding=UTF-8 -Duser.timezone=Africa/Cairo -cp out-test SanitiseTest $(ls -t /downloads/ingobia-public-*.zip | head -1) | tail -3
else
  echo "SKIP SanitiseTest: no external bundle built yet"
fi
if [ -d build/classes ]; then
  javac -encoding UTF-8 -cp "$JAR:build/classes" -d out-test test/AppMatch.java
  java -Dfile.encoding=UTF-8 -Duser.timezone=Africa/Cairo -cp "out-test:$JAR:build/classes" AppMatch | tail -3
else
  echo "SKIP AppMatch: run ./build.sh first"
fi

run EthicsBoundaryTest 4
run DialectTest 10
run HybridTest 6
run GateFlagsTest 6
run ChatIdentityTest 6
run RevalidateTest 6
run RouteSessionTest 6
run ChainTest 6
run UxLogTest 6
run TierTest 6
run RouteStaticTest 6
run DecisionLineTest 6
run PostconditionTest 6
run KnowledgeBaseTest 6
run UpdateTrustTest 6
run SecScanTest 6
run ExecutionRecordTest 6
run CloudOffTest 6
run SendOnceTest 6
run ResponsivenessTest 6
run PermsTest 6
run TokenTest 6
run PaceTest 6
run TouchTest 6
run WideTest 6
run ReadingTest 6
run SectionsTest 6
run FormatTest 6
run PlanFileTest 6
run TapGateTest 6
run GuardsTest 6
run TargetsTest 6
run StatusProofTest 6
run StatusSizeTest 6
run RetrieveTest 6
run RouteStateTest 6
run TextTierTest 6
run StageTest 3
run AppIdsTest 3
run SplitRepair 6
run ProtectTest 4
run AppNamesTest 4
run DeclaredBudgetTest 4
run ComposeTest 4
run HisExamplesTest 4
run CorpusTest 40
run RecordsTest 8
run OfflineTest 8
run BrainsTest 4
run DiagLineTest 3
run LocalPlanTest 4
run LocalStepTest 4
run LocalRouteTest 4
run RecordEditTest 4
run RecordExportTest 4
run SharePathTest 4
run ScreenTextTest 4
run PictureReadTest 4
run DigitsTest 4
run DigitLineTest 14
run DigitBindTest 8
run WriteAheadTest 6
run WriteAheadSendTest 6
run TapOnceTest 6
run CodeWaitTest 17
run RouteKeyTest 30
run RouteTreeTest 13
run DigitFindTest 14
run ElderTest 30
run TaughtPhrasesTest 8
run MatchTest 6
run AskRuleTest 34
run CodeAskTest 4
run AppResolveTest 4
run RoleWordsTest 4
run MoneyGuardTest 4
# The picture end to end is a shell script because its only input is a PNG on disk. Its exit code counts here:
# a NOT RUN line is loud on purpose, and a crash is a failure, not a quiet line in the middle of a green run.
bash test/picture-e2e.sh 2>&1 | tail -5
if [ "${PIPESTATUS[0]}" -ne 0 ]; then
  echo "TEST FAILED: picture-e2e.sh"
  FAILS=$((FAILS + 1))
fi
run BillTextTest 4
run RecordsPathTest 4
run ExportContractTest 4
run ReceiptJoinTest 4
run MainThreadTest 21
run AffixTest 10
run TemplateTest 2
run SendGateTest 4
run UntrustedTest 10
run QuestionTest 14
run InflectionTest 14
run HisSpellingTest 17

run MeasurePlanTest 7
run TapAskTest 16
run MeasureWiringTest 12
run LiveGateTest 10
run TrailKeepTest 8
run SafeLogTest 12
run RouteTapMoneyTest 8
run AssetProvenanceTest 10
run ThirdPartyNoticeTest 8
run HisCorrectTest 2
run KinTest 2
run KinStoreTest 2
run PronounTest 2
run HisMessagesTest 2
run HisOwnTest 40
run BareAppTest 6
run VagueTest 60
run CannotTest 60
run AskWhenTest 60
run TailTest 60
run LeadVerbTest 60
run SectionTest 60
run WishTest 60
run BetterTest 60
run CorrectorPathTest 60
run LineTest 6
run UpdateRetryTest 6
run FixLogTest 6
run WakeRenameTest 6
run MicSayTest 6
run InsideTest 60
run InsideMapTest 60
run YesTest 60
run TeachTest 60
run ShapeTest 60
run TalkTest 60
run ScreenNamesTest 60
run ScreenMapTest 60
run TargetTest 60
run StuckTest 60
run SourcesTest 60
run MemoryTest 60
run StripTest 60
run PostWalkTest 60
run HeldoutTest 60
run HomePlanTest 60
run AiSettingsPlanTest 60
run ListeningPlanTest 60
run EnterPlanTest 60
run ShapePickTest 60
run ConfirmWaitTest 60
run InkTest 60
run CountdownTest 60
run LastPlanTest 60
run TouchTest 60
run FontPlanTest 60
run WakeNameTest 60
run DeltaTest 60
run PatchPickTest 60
run SpendChatTest 60
run ExpenseAskTest 60
run RecordFixTest 60
run ExpenseLoopTest 60
run BillPayTest 60
run OwedAskTest 60
run InstallmentDayTest 60
run DuesTest 60
run CalmHomeTest 60
run BackToAppTest 60
run IdleTest 60
run StatusGuardTest 60
run AppNameTest 60
run StatusWordsTest 60
run ProfileTapTest 60
run UpdateNoticeTest 60
run UpdateWordsTest 60
run DestPlacesTest 60
run PersonAskTest 60
run FactsTest 60
run WalkAnswerTest 60
run HtmlTest 60
run MicGateTest 60
run CannotTest 60
run AskWhenTest 60
run TailTest 60
run LeadVerbTest 60
run SectionTest 60
run SettingsSafeTest 3
run PartNameTest 2
run AppTermsTest 2
run ScreenShapeTest 2
run LearnersTest 2
run PostTest 2
run AliveQuietTest 9
run SectionLetterTest 60
run SectionsLoadTest 60
run NameBoundaryTest 60
run AlarmPartTest 60
run CloseAppTest 60
run UpdateAskTest 60
run DurationTest 60
run CapabilitySweepTest 60
run NotesSweepTest 60
run ReadListTest 60
run WeekdaySweepTest 60
run DayOfMonthTest 60
run CalcLeadTest 60
run NegationTest 60
run DayPartTest 60
run WakeVerbTest 60
run AppVerbSweepTest 60
run PlaceSweepTest 60
run CancelSweepTest 60
run ReminderAlarmIdentityTest 60
run CorrectorMeaningTest 60
run TimerSweepTest 60
# the app follows the phone's clock, not Cairo: the suite pins its own zone, and this is the one place the
# zone is moved (UTC and Tokyo) to prove the pin hides nothing (found 21 December, asked by the parent)
run AddressedTest 60
run SendAskTest 60
run LaterOpenTest 60
run SendChannelTest 60
run ContactsSayTest 60
run EmergencySayTest 60
run DisplaySayTest 60
run WiringTest 60
run NearDayTest 60
run ExpenseParseTest 60
run SpendChatFlowTest 60
run SelfCheckTest 60
run MemoryAppendTest 6
run WatchdogTest 6
run PatchSizeTest 60
run ZoneTest 9
run RoleCallTest 60
run AppSectionsTest 60
run SectionPathTest 60
run SectionWalkTest 60
run RecordSayTest 60
run RouteStoreTest 60
run RecorderLoopTest 60
run RecordGateTest 60

# THE VERDICT IS THE LAST THING IN THE FILE. Until 22 December this block sat in the middle, and every `run` line
# below it - WiringTest among them - ran after the suite had already printed PASS: a failing test that the verdict
# never counted, which is the same "green that means nothing" the top of this file warns about. WiringTest was red
# on 8.92 while the suite said PASS, and that is how it was found.
# THE COUNT IS PART OF THE VERDICT (main, 31 December): the suite was 411/411 for a day while run.sh declared 413,
# because the list of programs was read from a copy that had been taken before two tests were added - a green that was
# two tests short, and the worst kind, because a failing test shows itself and a missing one does not. Two different
# numbers is a failure, not a warning. TEST_ONLY and TEST_SKIP deliberately run fewer, so the count is checked only
# when neither is set.
DECLARED=$(grep -c '^run ' "$0")
if [ "${TEST_ONLY:-0}" = "0" ] && [ "${TEST_SKIP:-0}" = "0" ] && [ "$RAN" -ne "$DECLARED" ]; then
  echo "SUITE: FAIL ($RAN test programs ran, $DECLARED are declared in run.sh - a test that never ran is a green that means nothing)"
  exit 1
fi
echo "count: $RAN test programs ran, $DECLARED declared in run.sh"
if [ "$FAILS" -eq 0 ]; then
  echo "SUITE: PASS"
else
  echo "SUITE: FAIL ($FAILS test programs failed)"
  exit 1
fi

# THE REPO AND THE SITE MUST AGREE (main, 23 December): what a phone installs is decided by the manifest, and a
# repo that says something else is a repo nobody could have shipped.
# IT RUNS AFTER THE VERDICT, ON PURPOSE (main, 26 December: "التحقق بعد النشر تحقق مش إذن"). A new version's
# version.json cannot match the site until it is published, so while this check sat above the tests every segment of
# a prepared release was red before a single test ran - and a gate that is always red is a gate nobody reads, which is
# how 466 was published with one. The tests above are the gate before publishing; this line is the check after it,
# and it still fails the run.
python3 tools/manifest_sync.py || {
  echo 'POST-PUBLISH: the repo and the site disagree about what a phone would install. This is the check after'
  echo 'publishing, not a permission to publish: the tests above are the gate, this line is the delivery proof.'
  exit 1
}
