#!/usr/bin/env bash
# Runs every test that can run without a phone. Run ./build.sh first: AppMatch needs the compiled app.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
JAR="$HOME/android-sdk/platforms/android-34/android.jar"
PURE="src/ai/ingobia/voice/ArabicText.java src/ai/ingobia/voice/Translit.java src/ai/ingobia/voice/Command.java src/ai/ingobia/voice/CommandParser.java src/ai/ingobia/voice/Echo.java src/ai/ingobia/voice/Gate.java src/ai/ingobia/voice/Pick.java src/ai/ingobia/voice/Names.java src/ai/ingobia/voice/Split.java src/ai/ingobia/voice/SplitPlan.java src/ai/ingobia/voice/LogMask.java src/ai/ingobia/voice/SendWords.java src/ai/ingobia/voice/NameSlot.java src/ai/ingobia/voice/ScreenCheck.java src/ai/ingobia/voice/AppMap.java src/ai/ingobia/voice/Lexicon.java src/ai/ingobia/voice/Launcher.java src/ai/ingobia/voice/Habits.java src/ai/ingobia/voice/Utilities.java src/ai/ingobia/voice/Calc.java src/ai/ingobia/voice/When.java src/ai/ingobia/voice/Notes.java src/ai/ingobia/voice/Notice.java src/ai/ingobia/voice/LogBook.java src/ai/ingobia/voice/LogCopy.java src/ai/ingobia/voice/Keys.java src/ai/ingobia/voice/Learned.java src/ai/ingobia/voice/Capture.java src/ai/ingobia/voice/Normalize.java src/ai/ingobia/voice/Explore.java src/ai/ingobia/voice/SafetyGate.java src/ai/ingobia/voice/RouteTap.java src/ai/ingobia/voice/Understanding.java src/ai/ingobia/voice/Ethics.java src/ai/ingobia/voice/EthicsRules.java src/ai/ingobia/voice/Hybrid.java src/ai/ingobia/voice/ChatIdentity.java src/ai/ingobia/voice/Revalidate.java src/ai/ingobia/voice/Chain.java src/ai/ingobia/voice/UxLog.java src/ai/ingobia/voice/Tier.java src/ai/ingobia/voice/StaticChecks.java src/ai/ingobia/voice/DecisionLine.java src/ai/ingobia/voice/Postcondition.java src/ai/ingobia/voice/KnowledgeBase.java src/ai/ingobia/voice/UpdateTrust.java src/ai/ingobia/voice/WatchList.java src/ai/ingobia/voice/Sensitive.java src/ai/ingobia/voice/ExecutionRecord.java src/ai/ingobia/voice/SendOnce.java src/ai/ingobia/voice/Budget.java src/ai/ingobia/voice/Resp.java src/ai/ingobia/voice/Exit.java src/ai/ingobia/voice/Perms.java src/ai/ingobia/voice/Token.java src/ai/ingobia/voice/Pace.java src/ai/ingobia/voice/Screen.java src/ai/ingobia/voice/Touch.java src/ai/ingobia/voice/Format.java src/ai/ingobia/voice/Guards.java src/ai/ingobia/voice/Targets.java src/ai/ingobia/voice/StatusProof.java src/ai/ingobia/voice/StatusSize.java src/ai/ingobia/voice/Retrieve.java src/ai/ingobia/voice/Stage.java src/ai/ingobia/voice/AppIds.java src/ai/ingobia/voice/Protect.java src/ai/ingobia/voice/AppNames.java src/ai/ingobia/voice/Compose.java src/ai/ingobia/voice/TrainedPath.java src/ai/ingobia/voice/IngobiaModel.java src/ai/ingobia/voice/Corrector.java src/ai/ingobia/voice/TextEngine.java src/ai/ingobia/voice/DeviceWords.java src/ai/ingobia/voice/Dest.java src/ai/ingobia/voice/RouteState.java src/ai/ingobia/voice/Explorer.java src/ai/ingobia/voice/Lesson.java src/ai/ingobia/voice/Dict.java src/ai/ingobia/voice/TreeGate.java src/ai/ingobia/voice/OemPath.java src/ai/ingobia/voice/Report.java src/ai/ingobia/voice/NameBook.java src/ai/ingobia/voice/SafeLog.java src/ai/ingobia/voice/Repair.java src/ai/ingobia/voice/Heard.java src/ai/ingobia/voice/Alive.java src/ai/ingobia/voice/Dial.java src/ai/ingobia/voice/Speech.java src/ai/ingobia/voice/Io.java src/ai/ingobia/voice/Timing.java src/ai/ingobia/voice/FirstRun.java src/ai/ingobia/voice/Abi.java src/ai/ingobia/voice/CloudApps.java src/ai/ingobia/voice/Device.java src/ai/ingobia/voice/Skel.java src/ai/ingobia/voice/Expect.java src/ai/ingobia/voice/RoutePlan.java src/ai/ingobia/voice/RouteRun.java src/ai/ingobia/voice/RoutePrompt.java src/ai/ingobia/voice/RouteGate.java src/ai/ingobia/voice/RouteSession.java src/ai/ingobia/voice/SearchAsk.java src/ai/ingobia/voice/Correction.java src/ai/ingobia/voice/Recipient.java src/ai/ingobia/voice/Typing.java src/ai/ingobia/voice/Ambiguity.java src/ai/ingobia/voice/Clock.java src/ai/ingobia/voice/TaskState.java src/ai/ingobia/voice/IntentModel.java src/ai/ingobia/voice/IntentRoute.java src/ai/ingobia/voice/Assist.java src/ai/ingobia/voice/Registry.java src/ai/ingobia/voice/Signature.java src/ai/ingobia/voice/MapBuild.java src/ai/ingobia/voice/Navigate.java src/ai/ingobia/voice/Paths.java src/ai/ingobia/voice/Walk.java src/ai/ingobia/voice/Plan.java src/ai/ingobia/voice/Pending.java src/ai/ingobia/voice/Route.java src/ai/ingobia/voice/Ask.java src/ai/ingobia/voice/Resume.java src/ai/ingobia/voice/Wav.java src/ai/ingobia/voice/Labels.java src/ai/ingobia/voice/Diagnostics.java src/ai/ingobia/voice/VoiceSession.java src/ai/ingobia/voice/Json.java src/ai/ingobia/voice/Pronounce.java src/ai/ingobia/voice/AppDictionary.java src/ai/ingobia/voice/Engine.java src/ai/ingobia/voice/EnginePick.java src/ai/ingobia/voice/PackRules.java src/ai/ingobia/voice/Action.java src/ai/ingobia/voice/Steps.java src/ai/ingobia/voice/Planner.java src/ai/ingobia/voice/Grammar.java src/ai/ingobia/voice/Words.java src/ai/ingobia/voice/Providers.java src/ai/ingobia/voice/Brain.java src/ai/ingobia/voice/Actions.java src/ai/ingobia/voice/Command.java"
rm -rf out-test
mkdir -p out-test
javac -encoding UTF-8 -d out-test $PURE test/PipelineTest.java test/Check.java test/WavTest.java test/LabelsTest.java test/SessionTest.java test/ParserTest.java test/ParserTest2.java test/ParserTest3.java test/AppDictTest.java test/FailureTest.java test/CloudTest.java test/BrainTest.java test/NamesTest.java test/PlanTest.java test/RouteTest.java test/GatewayTest.java test/StatusTest.java test/SplitTest.java test/PartsTest.java test/HeldOutTest.java test/NoticeTest.java test/LogCopyTest.java test/KeysTest.java test/LearnedTest.java test/NormalizeTest.java test/ExploreTest.java test/SafetyTest.java test/ExplorerTest.java test/LessonTest.java test/DictTest.java test/CorrectionTest.java test/RecipientTest.java test/TypingTest.java test/AmbiguityTest.java test/CoverageTest.java test/TreeGateTest.java test/OemPathTest.java test/ReportTest.java test/SafeLogTest.java test/RepairTest.java test/MangledTest.java test/HeardTest.java test/CompoundTest.java test/AliveTest.java test/DialTest.java test/OpenTest.java test/SendConfirmTest.java test/SpeechTest.java test/TimingTest.java test/FirstRunTest.java test/AbiTest.java test/CloudAppsTest.java test/CloudTextTest.java test/DeviceTest.java test/SkelTest.java test/RoutePlanTest.java test/RouteCloudTest.java test/SearchAskTest.java test/BreakTest.java test/ReviewTest.java test/UnderstandingTest.java test/ModelPortTest.java test/EthicsTest.java test/EthicsSets.java test/EthicsBoundaryTest.java test/DialectTest.java test/HybridTest.java test/GateFlagsTest.java test/ChatIdentityTest.java test/RevalidateTest.java test/RouteSessionTest.java test/ChainTest.java test/UxLogTest.java test/TierTest.java test/RouteStaticTest.java test/DecisionLineTest.java test/PostconditionTest.java test/KnowledgeBaseTest.java test/UpdateTrustTest.java test/SecScanTest.java test/ExecutionRecordTest.java test/CloudOffTest.java test/SendOnceTest.java test/ResponsivenessTest.java test/PermsTest.java test/TokenTest.java test/PaceTest.java test/TouchTest.java test/FormatTest.java test/PlanFileTest.java test/TapGateTest.java test/GuardsTest.java test/TargetsTest.java test/StatusProofTest.java test/StatusSizeTest.java test/RetrieveTest.java test/RouteStateTest.java test/TextTierTest.java test/StageTest.java test/AppIdsTest.java test/SplitRepair.java test/ProtectTest.java test/AppNamesTest.java test/DeclaredBudgetTest.java test/ComposeTest.java test/HisExamplesTest.java test/CalcTest.java test/ApiLevelTest.java test/DictRealTest.java
set +e
FAILS=0
run() {
  prog=$1; n=$2; shift 2
  out=$(java -Dfile.encoding=UTF-8 -cp out-test "$prog" "$@" 2>&1)
  code=$?
  echo "$out" | tail -n "$n"
  if [ "$code" -ne 0 ] || echo "$out" | grep -qE '^FAIL |^FAILED|[1-9][0-9]* FAILED|[1-9][0-9]* failed'; then
    echo "TEST FAILED: $prog (exit $code)"
    echo "$out" | grep -E '^FAIL |^FAILED|[1-9][0-9]* FAILED|[1-9][0-9]* failed' | head -20
    FAILS=$((FAILS + 1))
  fi
}
run PipelineTest 3
run Check 2
run WavTest 8
run LabelsTest 3
run SessionTest 3
run AppDictTest 4 .
run FailureTest 3
run CloudTest 2
run BrainTest 2
run NamesTest 4
run PlanTest 4
run RouteTest 3
run GatewayTest 3
run StatusTest 3
run SplitTest 3
run PartsTest 12
run HeldOutTest 6
run NoticeTest 6
run LogCopyTest 6
run KeysTest 6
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
run CloudAppsTest 8
run CloudTextTest 8
run DeviceTest 10
run SkelTest 8
run RoutePlanTest 8
run RouteCloudTest 8
run SearchAskTest 8
run ModelPortTest 10
run EthicsTest 6
run CalcTest 4
run UnderstandingTest 4
run ReviewTest 8
run BreakTest 20
run ApiLevelTest 8
run DictRealTest 6 assets/appdict.tsv
if [ -f /downloads/ingobia-public-*.zip ] 2>/dev/null || ls /downloads/ingobia-public-*.zip >/dev/null 2>&1; then
  javac --release 11 -encoding UTF-8 -d out-test test/SanitiseTest.java
  java -Dfile.encoding=UTF-8 -cp out-test SanitiseTest $(ls -t /downloads/ingobia-public-*.zip | head -1) | tail -3
else
  echo "SKIP SanitiseTest: no external bundle built yet"
fi
if [ -d build/classes ]; then
  javac -encoding UTF-8 -cp "$JAR:build/classes" -d out-test test/AppMatch.java
  java -Dfile.encoding=UTF-8 -cp "out-test:$JAR:build/classes" AppMatch | tail -3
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

if [ "$FAILS" -eq 0 ]; then
  echo "SUITE: PASS"
else
  echo "SUITE: FAIL ($FAILS test programs failed)"
  exit 1
fi
