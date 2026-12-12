#!/usr/bin/env bash
# Runs every test that can run without a phone. Run ./build.sh first: AppMatch needs the compiled app.
set -e
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
JAR="$HOME/android-sdk/platforms/android-34/android.jar"
PURE="src/ai/ingobia/voice/ArabicText.java src/ai/ingobia/voice/Translit.java src/ai/ingobia/voice/Command.java src/ai/ingobia/voice/CommandParser.java src/ai/ingobia/voice/Echo.java src/ai/ingobia/voice/Gate.java src/ai/ingobia/voice/Pick.java src/ai/ingobia/voice/Names.java src/ai/ingobia/voice/Split.java src/ai/ingobia/voice/SplitPlan.java src/ai/ingobia/voice/LogMask.java src/ai/ingobia/voice/SendWords.java src/ai/ingobia/voice/NameSlot.java src/ai/ingobia/voice/ScreenCheck.java src/ai/ingobia/voice/AppMap.java src/ai/ingobia/voice/Lexicon.java src/ai/ingobia/voice/Launcher.java src/ai/ingobia/voice/Habits.java src/ai/ingobia/voice/Utilities.java src/ai/ingobia/voice/Calc.java src/ai/ingobia/voice/When.java src/ai/ingobia/voice/Notes.java src/ai/ingobia/voice/Notice.java src/ai/ingobia/voice/LogBook.java src/ai/ingobia/voice/LogCopy.java src/ai/ingobia/voice/Keys.java src/ai/ingobia/voice/Learned.java src/ai/ingobia/voice/Capture.java src/ai/ingobia/voice/Normalize.java src/ai/ingobia/voice/Explore.java src/ai/ingobia/voice/SafetyGate.java src/ai/ingobia/voice/RouteTap.java src/ai/ingobia/voice/Understanding.java src/ai/ingobia/voice/Ethics.java src/ai/ingobia/voice/TrainedPath.java src/ai/ingobia/voice/IngobiaModel.java src/ai/ingobia/voice/Corrector.java src/ai/ingobia/voice/DeviceWords.java src/ai/ingobia/voice/Dest.java src/ai/ingobia/voice/RouteState.java src/ai/ingobia/voice/Explorer.java src/ai/ingobia/voice/Lesson.java src/ai/ingobia/voice/Dict.java src/ai/ingobia/voice/TreeGate.java src/ai/ingobia/voice/OemPath.java src/ai/ingobia/voice/Report.java src/ai/ingobia/voice/NameBook.java src/ai/ingobia/voice/SafeLog.java src/ai/ingobia/voice/Repair.java src/ai/ingobia/voice/Heard.java src/ai/ingobia/voice/Alive.java src/ai/ingobia/voice/Dial.java src/ai/ingobia/voice/Speech.java src/ai/ingobia/voice/Io.java src/ai/ingobia/voice/Timing.java src/ai/ingobia/voice/FirstRun.java src/ai/ingobia/voice/Abi.java src/ai/ingobia/voice/CloudApps.java src/ai/ingobia/voice/Device.java src/ai/ingobia/voice/Skel.java src/ai/ingobia/voice/Expect.java src/ai/ingobia/voice/RoutePlan.java src/ai/ingobia/voice/RouteRun.java src/ai/ingobia/voice/RoutePrompt.java src/ai/ingobia/voice/RouteGate.java src/ai/ingobia/voice/RouteSession.java src/ai/ingobia/voice/SearchAsk.java src/ai/ingobia/voice/Correction.java src/ai/ingobia/voice/Recipient.java src/ai/ingobia/voice/Typing.java src/ai/ingobia/voice/Ambiguity.java src/ai/ingobia/voice/Clock.java src/ai/ingobia/voice/TaskState.java src/ai/ingobia/voice/IntentModel.java src/ai/ingobia/voice/IntentRoute.java src/ai/ingobia/voice/Assist.java src/ai/ingobia/voice/Registry.java src/ai/ingobia/voice/Signature.java src/ai/ingobia/voice/MapBuild.java src/ai/ingobia/voice/Navigate.java src/ai/ingobia/voice/Paths.java src/ai/ingobia/voice/Walk.java src/ai/ingobia/voice/Plan.java src/ai/ingobia/voice/Pending.java src/ai/ingobia/voice/Route.java src/ai/ingobia/voice/Ask.java src/ai/ingobia/voice/Resume.java src/ai/ingobia/voice/Wav.java src/ai/ingobia/voice/Labels.java src/ai/ingobia/voice/Diagnostics.java src/ai/ingobia/voice/VoiceSession.java src/ai/ingobia/voice/Json.java src/ai/ingobia/voice/Pronounce.java src/ai/ingobia/voice/AppDictionary.java src/ai/ingobia/voice/Engine.java src/ai/ingobia/voice/EnginePick.java src/ai/ingobia/voice/PackRules.java src/ai/ingobia/voice/Action.java src/ai/ingobia/voice/Steps.java src/ai/ingobia/voice/Planner.java src/ai/ingobia/voice/Grammar.java src/ai/ingobia/voice/Words.java src/ai/ingobia/voice/Providers.java src/ai/ingobia/voice/Brain.java src/ai/ingobia/voice/Actions.java src/ai/ingobia/voice/Command.java"
rm -rf out-test
mkdir -p out-test
javac -encoding UTF-8 -d out-test $PURE test/PipelineTest.java test/Check.java test/WavTest.java test/LabelsTest.java test/SessionTest.java test/ParserTest.java test/ParserTest2.java test/ParserTest3.java test/AppDictTest.java test/FailureTest.java test/CloudTest.java test/BrainTest.java test/NamesTest.java test/PlanTest.java test/RouteTest.java test/GatewayTest.java test/StatusTest.java test/SplitTest.java test/PartsTest.java test/HeldOutTest.java test/NoticeTest.java test/LogCopyTest.java test/KeysTest.java test/LearnedTest.java test/NormalizeTest.java test/ExploreTest.java test/SafetyTest.java test/ExplorerTest.java test/LessonTest.java test/DictTest.java test/CorrectionTest.java test/RecipientTest.java test/TypingTest.java test/AmbiguityTest.java test/CoverageTest.java test/TreeGateTest.java test/OemPathTest.java test/ReportTest.java test/SafeLogTest.java test/RepairTest.java test/MangledTest.java test/HeardTest.java test/CompoundTest.java test/AliveTest.java test/DialTest.java test/OpenTest.java test/SendConfirmTest.java test/SpeechTest.java test/TimingTest.java test/FirstRunTest.java test/AbiTest.java test/CloudAppsTest.java test/CloudTextTest.java test/DeviceTest.java test/SkelTest.java test/RoutePlanTest.java test/RouteCloudTest.java test/SearchAskTest.java test/BreakTest.java test/ReviewTest.java test/UnderstandingTest.java test/ModelPortTest.java test/EthicsTest.java test/CalcTest.java test/ApiLevelTest.java test/DictRealTest.java
java -Dfile.encoding=UTF-8 -cp out-test PipelineTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test Check | tail -2
java -Dfile.encoding=UTF-8 -cp out-test WavTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test LabelsTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test SessionTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test AppDictTest . | tail -4
java -Dfile.encoding=UTF-8 -cp out-test FailureTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test CloudTest | tail -2
java -Dfile.encoding=UTF-8 -cp out-test BrainTest | tail -2
java -Dfile.encoding=UTF-8 -cp out-test NamesTest | tail -4
java -Dfile.encoding=UTF-8 -cp out-test PlanTest | tail -4
java -Dfile.encoding=UTF-8 -cp out-test RouteTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test GatewayTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test StatusTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test SplitTest | tail -3
java -Dfile.encoding=UTF-8 -cp out-test PartsTest | tail -12
java -Dfile.encoding=UTF-8 -cp out-test HeldOutTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test NoticeTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test LogCopyTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test KeysTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test LearnedTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test NormalizeTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test ExploreTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test SafetyTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test ExplorerTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test LessonTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test DictTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test CorrectionTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test RecipientTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test TypingTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test AmbiguityTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test CoverageTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test TreeGateTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test OemPathTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test ReportTest | tail -40
java -Dfile.encoding=UTF-8 -cp out-test SafeLogTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test RepairTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test MangledTest | tail -10
java -Dfile.encoding=UTF-8 -cp out-test HeardTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test CompoundTest | tail -10
java -Dfile.encoding=UTF-8 -cp out-test AliveTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test DialTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test OpenTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test SendConfirmTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test SpeechTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test TimingTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test FirstRunTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test AbiTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test CloudAppsTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test CloudTextTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test DeviceTest | tail -10
java -Dfile.encoding=UTF-8 -cp out-test SkelTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test RoutePlanTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test RouteCloudTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test SearchAskTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test ModelPortTest | tail -10
java -Dfile.encoding=UTF-8 -cp out-test EthicsTest | tail -6
java -Dfile.encoding=UTF-8 -cp out-test CalcTest | tail -4
java -Dfile.encoding=UTF-8 -cp out-test UnderstandingTest | tail -4
java -Dfile.encoding=UTF-8 -cp out-test ReviewTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test BreakTest | tail -20
java -Dfile.encoding=UTF-8 -cp out-test ApiLevelTest | tail -8
java -Dfile.encoding=UTF-8 -cp out-test DictRealTest assets/appdict.tsv | tail -6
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
