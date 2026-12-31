package ai.ingobia.voice;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Vibrator;

import java.util.List;

/**
 * Hands-free listening: a foreground service that keeps the phone's recogniser open, waits for
 * «يا إنجوبيا», then runs the command that follows. Stops itself if recognition keeps failing.
 */
public class ListeningService extends Service implements VoiceEngine.Listener {

    /** The phone's recogniser while it is hearing him, null the rest of the time. */
    private android.speech.SpeechRecognizer phoneEar;

    /**
     * Whether he turned always-on listening on himself. The microphone never opens on its own: this is the only record
     * of his choice, and everything that could open it without a press asks here first (the boot, the restart, the
     * screen's button).
     */
    public static boolean continuousOn(android.content.Context c) {
        if (c == null) return false;
        return c.getSharedPreferences("ingobia", android.content.Context.MODE_PRIVATE)
                .getBoolean("continuous_on", false);
    }

    public static final String ACTION_START = "ai.ingobia.voice.START";
    public static final String ACTION_STOP = "ai.ingobia.voice.STOP";
    /** The button in the notification: read the screen in front of him, without him saying a word. */
    public static final String ACTION_READ = "ai.ingobia.voice.READ";
    /** The teaching session: it asks, he presses, it records. Nothing is learned without his press. */
    private static final Teach teach = new Teach();

    /** The word he presses to start teaching. */
    static boolean isTeachWord(String said) {
        String n = NameSlot.norm(Normalize.of(said == null ? "" : said)).trim();
        return n.equals("علمني") || n.equals("علمنى") || n.equals("علمني الطريق") || n.equals("ابدأ التعليم");
    }

    /** The two halves of a compound request he was asked about, waiting for one yes. */
    private static volatile String[] pendingHalves = null;
    /** How long the «أعملهم واحد واحد؟» question stays open: a yes after this is a yes to something else. */
    static final long HALVES_TTL = 30 * 1000L;
    private static volatile long halvesAt = 0;

    /** The names read off the screen, waiting for him to say which of them are not buttons. */
    private static volatile java.util.List<String> pendingNames = null;
    private static volatile long namesAt = 0;
    private static volatile String namesPkg = "";
    private static volatile String namesTitle = "";
    /** The stripped sentence already retried, so the second read cannot loop. */
    private String tailTried = "";
    static final long NAMES_TTL = 60 * 1000L;

    /** Hands a sentence to the one command path after a delay, the same way a confirmed one is handed over. */

    /** Reads the screen he is on and says the names, exactly as they are, before anything is kept. */
    private void mapTheScreen() {
        WhatsAppStatusService svc = WhatsAppStatusService.instance();
        Screen sc = svc == null ? null : Live.read(svc, WhatsAppStatusService.lastFrontPkg());
        if (sc == null || sc.nodes == null || sc.nodes.isEmpty()) { saidAndDone(Capture.NO_SCREEN); return; }
        java.util.List<MapBuild.Captured> caps = new java.util.ArrayList<MapBuild.Captured>();
        for (int i = 0; i < sc.nodes.size(); i++) {
            Screen.Node n = sc.nodes.get(i);
            if (n == null || !n.visible) continue;
            String kind = n.password ? "SECRET" : n.editable ? "EDIT" : "CLICK";
            caps.add(new MapBuild.Captured(n.text.length() > 0 ? n.text : n.desc, n.id, kind, n.password, n.desc));
        }
        java.util.List<String> names = ScreenNames.exact(caps);
        if (names.size() < MapBuild.MIN_NODES) { saidAndDone(Capture.THIN); return; }
        pendingNames = names;
        namesAt = System.currentTimeMillis();
        namesPkg = sc.pkg;
        namesTitle = "";
        Trail.add(this, "خريطة الشاشة: " + names.size() + " اسم");
        SafeLog.add("MAP", "READ " + names.size());
        saidAndDone(ScreenMap.askLine(names));
        // the eye version of the same question: the names listed, he ticks what is not a button, and the voice answer
        // still works - whichever he uses, the screen is saved through NameSave and the same floor
        ConfirmNames.ask(this, names, sc.pkg, "");
    }

    /**
     * Whether what he said is an answer to «قوللي اللي مش زرار»: every part of it is one of the names he was shown,
     * or he is saying that all of them are fine. Anything else is a different sentence, not an answer.
     */
    private boolean answersNames(String said) {
        java.util.List<String> names = pendingNames;
        if (names == null) return false;
        String n = said == null ? "" : said.trim();
        if (n.length() == 0) return false;
        String flat = NameSlot.norm(Normalize.of(n)).trim();
        String[] all = {"تمام", "مفيش", "كلهم", "كله", "ماشي", "ايوه", "أيوه", "اه", "آه"};
        for (int i = 0; i < all.length; i++) {
            if (flat.equals(NameSlot.norm(Normalize.of(all[i])).trim())) return true;
        }
        String[] parts = n.split("\\s+و\\s+|،|,");
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            if (part.length() == 0) continue;
            if (!names.contains(part)) return false;
        }
        return true;
    }

    /** His answer to «قوللي اللي مش زرار»: the names he drops are dropped by their exact name, then it is saved. */
    private void keepTheNames(String said) {
        final java.util.List<String> names = pendingNames;
        pendingNames = null;
        java.util.List<String> notButtons = new java.util.ArrayList<String>();
        String n = said == null ? "" : said.trim();
        if (n.length() > 0) {
            String[] parts = n.split("\\s+و\\s+|،|,");
            for (int i = 0; i < parts.length; i++) if (parts[i].trim().length() > 0) notButtons.add(parts[i].trim());
        }
        java.util.List<String> kept = ScreenMap.keep(names, notButtons);
        if (!ScreenMap.canSave(kept.size())) { saidAndDone(ScreenMap.saveLine(kept.size())); return; }
        int saved = NameSave.save(this, kept, namesPkg, namesTitle);
        Trail.add(this, "خريطة الشاشة: حفظ " + saved);
        SafeLog.add("MAP", "SAVED " + saved);
        saidAndDone(saved > 0 ? ScreenMap.saveLine(kept.size()) : Capture.THIN);
    }

    /** One line out: the note, the notification, the voice, and the service ready for the next thing he says. */
    private void saidAndDone(String line) {
        setNote(line);
        Notice.result(line);
        Speak.say(this, line);
        busy = false;
        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
    }

    /**
     * The second of two requests runs when the first has finished, not on a timer of its own. If the first is still
     * running after twenty seconds, the second does not start and he is told which one held it up.
     */
    /** Whether the last action finished: null until one does, and the second half of a sentence waits on it. */
    private volatile Boolean lastActionOk = null;

    private void runSecondAfterFirst(final String[] two) {
        final long start = System.currentTimeMillis();
        Thread t = new Thread(new Runnable() {
            public void run() {
                while (busy && System.currentTimeMillis() - start < 20000L) {
                    try { Thread.sleep(300); } catch (Throwable ignored) { }
                }
                if (busy) {
                    setNote("وقفت عند «" + two[0] + "» — التاني مستني لما يخلص");
                    SafeLog.add("SPLIT", "SECOND_WAITED");
                    return;
                }
                // THE FIRST ONE STOPS THE SECOND IF IT FAILED (main, 24 December). Waiting on «busy» alone ran the
                // second half whether the first worked or not: a failure clears the flag exactly like a success, so
                // «افتح الفيسبوك وابعت لمحمود» opened nothing and sent the message anyway. The verdict is the one the
                // app already writes for every action (Stages DONE/FAILED in done()).
                if (Boolean.FALSE.equals(lastActionOk)) {
                    setNote("وقفت عند «" + two[0] + "» — التاني ماحصلش");
                    SafeLog.add("SPLIT", "SECOND_STOPPED");
                    return;
                }
                saidLater(two[1], 300);
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void saidLater(final String what, long delayMs) {
        handler.postDelayed(new Runnable() {
            public void run() {
                try {
                    android.content.Intent i = new android.content.Intent(ListeningService.this, ListeningService.class);
                    i.setAction(ACTION_SAID);
                    i.putExtra(EXTRA_SAID, what);
                    startService(i);
                } catch (Throwable t) {
                    SafeLog.add("SAID", "FAILED", t.getClass().getSimpleName());
                }
            }
        }, delayMs);
    }

    /**
     * The names on his own phone, read on the phone and kept on the phone. The app ships with no names in it: every
     * person who installs it has their own, and nothing about them leaves the device (Ahmed, 15 December - the app
     * is for everybody, not for him). With the permission closed there is no list, and the narrower rule stays.
     */
    private void loadNames() {
        try {
            java.util.List<Contacts.P> people = Contacts.all(this);
            if (people == null || people.isEmpty()) {
                SafeLog.add("NAMES", "NONE");
                return;
            }
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < people.size() && i < 2000; i++) {
                Contacts.P p = people.get(i);
                if (p == null || p.name == null || p.name.trim().length() == 0) continue;
                b.append(p.name.trim()).append('\n');
            }
            Target.load(b.toString());
            SafeLog.add("NAMES", String.valueOf(Target.known()));
        } catch (Throwable ignored) {
            SafeLog.add("NAMES", "FAILED");
        }
    }

    /** A sentence he confirmed on the elder screen. It runs through the same path a spoken one takes. */
    public static final String ACTION_SAID = "ai.ingobia.voice.SAID";
    public static final String EXTRA_SAID = "said";

    /**
     * A device run reads each turn's verdict here instead of counting log lines: the codes the turn wrote, and
     * whether the app asked him something. Null in normal use, so nothing in the app's own path changes.
     */
    public interface TurnSink { void ended(java.util.List<String> codes, boolean asked); }

    public static volatile TurnSink turnSink;

    private static final String CHANNEL = "ingobia_listening";
    private static final int NOTE_ID = 42;
    private static final String[] WAKE = {"انجوبيا", "ingobia", "ingobiya"};

    private static volatile boolean runningFlag;
    private static final String PREFS = "ingobia";
    private static final String KEY_KEEP = "keep_listening";

    /**
     * The version of the app a route was learned in. A route learned on another version is not trusted, so this
     * is what LocalRoute checks the flow against before it is offered.
     */
    static int installedVersion(android.content.Context c, String pkg) {
        if (c == null || pkg == null || pkg.length() == 0) return 0;
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(pkg, 0);
            if (pi == null) return 0;
            return android.os.Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static boolean shouldKeep(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_KEEP, false);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void setKeep(Context c, boolean v) {
        boolean ok = false;
        try {
            ok = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_KEEP, v).commit();
        } catch (Throwable t) {
            Diagnostics.add("settings", "إعداد البقاء ماتحفظش", "", 0, "failed", t.getClass().getSimpleName());
        }
        // this is the switch that keeps it listening after the app is swiped away. If it did not save, the app
        // stops when he swipes and he would blame the app, not a write that failed.
        if (!ok) {
            Diagnostics.add("settings", "إعداد البقاء ماتحفظش", "", 0, "failed", "commit");
            Notice.result("إعداد «يفضل شغال» ماتحفظش — افتح البرنامج تاني وجرّب");
        }
    }

    /** Comes back after the app is swiped out of recents, which is what the owner asked for. */
    @Override public void onTaskRemoved(Intent rootIntent) {
        if (shouldKeep(this)) {
            try {
                Intent again = new Intent(this, ListeningService.class);
                again.setAction(ACTION_START);
                android.app.PendingIntent pi = android.app.PendingIntent.getService(this, 7, again,
                        Build.VERSION.SDK_INT >= 23
                                ? android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE
                                : android.app.PendingIntent.FLAG_UPDATE_CURRENT);
                android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(Context.ALARM_SERVICE);
                if (am != null) {
                    long when = System.currentTimeMillis() + 1000L;
                    try {
                        if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, when, pi);
                        else am.set(android.app.AlarmManager.RTC_WAKEUP, when, pi);
                    } catch (Throwable denied) {
                        // an exact alarm can be refused on newer Android; a plain one still brings us back
                        am.set(android.app.AlarmManager.RTC_WAKEUP, when, pi);
                    }
                }
            } catch (Throwable ignored) { }
        }
        super.onTaskRemoved(rootIntent);
    }

    private VoiceEngine engine;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private boolean awaiting;
    private volatile boolean busy;
    /** This turn's own number, so «was this turn ended» is asked about it and not about the turn in flight. */
    private volatile int turnId = -1;
    /**
     * Whether the warming thread has finished. Nothing waits on it, and nothing may: measured on 436 (row 540, from the
     * emulator) the warm-up's own work is 9 seconds but its code only lands about fifty seconds into the run, so a turn
     * that waits for it waits for a thread that is not being scheduled, not for a load. The field stays as a fact
     * about the service, not as a barrier - there is no latch next to it any more, so nothing can mistake it for one.
     */
    private volatile boolean warmDone = false;
    /** When this turn began: the memory's line is timed from here, not from the moment it is written. */
    private volatile long turnBeganAt = 0L;
    /** One local engine for the life of the service: the model is never reloaded per sentence. */
    private VoskEngine local;
    private int hardErrors;
    private int sessionAtStart = -1;
    /** True while the sentence being handled was handed over by the app itself (ACTION_SAID), not heard. */
    private boolean confirmed = false;
    /** True while a measurement run is driving the app, so the confirm screen prints the rows it saved. */
    public static final String EXTRA_MEASURE = "measure";
    public static boolean measuring = false;
    private long backoffMs = 2000L;
    private String lastLine = "بسمع";

    public static boolean isRunning() { return runningFlag; }

    /** The live service, so a result that arrives on another screen can still teach the one model. */
    private static ListeningService live;

    /**
     * While a question is open: has he walked away from it?
     *
     * <p>It runs only when there is something to wait for, and it stops itself the moment the question closes.
     * The first version posted itself for ever, every 15 seconds, day and night - 240 wakeups an hour with
     * nothing to do, which is exactly the phone getting heavy that he felt after installing 5.74 (Ahmed,
     * 16 December).
     */
    private final Runnable abandonTick = new Runnable() {
        public void run() {
            boolean waiting;
            try {
                waiting = Attempts.waiting();
                if (waiting) Attempts.check(System.currentTimeMillis());
                waiting = Attempts.waiting();
            } catch (Throwable t) {
                waiting = false;
            }
            // the question closed (or there was none): nothing more to watch, so nothing more is scheduled
            if (waiting) handler.postDelayed(this, 15000);
        }
    };

    /** One wake only when a question opens, and only if it is not already watching. */
    private void watchForAbandon() {
        try {
            handler.removeCallbacks(abandonTick);
            if (Attempts.waiting()) handler.postDelayed(abandonTick, 15000);
        } catch (Throwable ignored) { }
    }

    @Override public void onCreate() {
        super.onCreate();
        live = this;
        // the attempt counters live on the phone, so a restart does not reset them (16 December)
        Attempts.attach(new AttemptsFile(this));
        // the operation path asks the phone's own book before it reads a word as an operator: «زايد» is a name in
        // Egypt, and the ruling on «معاد» was that the address book decides and not the language (decision-1063,
        // and the release gate of 21 December). A sentence that orders somebody never reaches the calculator at all.
        Calc.people(new Calc.People() {
            public boolean isPerson(String w) {
                try { return Contacts.find(ListeningService.this, w) != null; } catch (Throwable t) { return false; }
            }
        });
        engine = new VoiceEngine(this, this);
        engine.setLanguage("ar-EG");
        createChannel();
        // the index and the corrector are disk reads and a large parse: neither belongs on the service's main
        // thread, and the corrector's 189 ms was being paid at the first misheard word (docs/LATENCY.md)
        new Thread(new Runnable() {
            public void run() {
                long t0 = System.currentTimeMillis();
                // WHERE THE WARM-UP'S TIME GOES, step by step (main, 23 December). Its own number says 9 seconds of
                // work and its code only lands about fifty seconds into a run, and those two facts together cannot
                // tell a thread that is scheduled late from one that is stuck inside a load. Logcat carries a wall
                // clock per line, so a line before the thread's first statement and one after each load separates
                // them: if "start" itself is late the thread was not scheduled, and if one step swallows the time the
                // thread was stuck. The codes stay out of this: a sentence's row must not grow a field for a thread.
                android.util.Log.i("INGOBIA_WARM", "start");
                try {
                    try { AppIndex.warm(ListeningService.this); } catch (Throwable ignored) { }
                    android.util.Log.i("INGOBIA_WARM", "index " + (System.currentTimeMillis() - t0));
                    // the parser needs the app names before the first sentence, not after it: a bare name is a command
                    try { Apps.prewarm(ListeningService.this); } catch (Throwable ignored) { }
                    android.util.Log.i("INGOBIA_WARM", "apps " + (System.currentTimeMillis() - t0));
                    try { corrector(); } catch (Throwable ignored) { }
                    android.util.Log.i("INGOBIA_WARM", "corrector " + (System.currentTimeMillis() - t0));
                    try { loadNames(); } catch (Throwable ignored) { }
                    android.util.Log.i("INGOBIA_WARM", "names " + (System.currentTimeMillis() - t0));
                } finally {
                    // set even if one of the loads threw: a half-warmed service is a fact the next reader may want
                    warmDone = true;
                }
                // HOW LONG THE WARMING TOOK (main, 23 December). The first row of every corpus run paid 19.8 seconds
                // inside Entry.command and every row after it paid four: either the load is that slow, or the first
                // sentence arrives while this thread still holds the lock and waits for it. The two look the same in
                // a row's time and they need different fixes, so the warm-up now says its own cost.
                SafeLog.add("WARM", String.valueOf(System.currentTimeMillis() - t0));
            }
        }, "ingobia-warm").start();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // one place tells the notification whether this phone can speak Arabic, so a result there is never silent
        // without saying why
        try { Notice.voiceAvailable(Speak.hasArabic(this)); } catch (Throwable ignored) { }
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            setKeep(this, false);
            // he let go: the microphone closes here, not only when the process happens to die. Before this the
            // service kept its own «running» true, and a retry after a finished turn opened the ear again with
            // nobody holding the button (17 December)
            running = false;
            runningFlag = false;
            if (engine != null) { try { engine.stop(); } catch (Throwable ignored) { } }
            if (local != null) { try { local.close(); } catch (Throwable ignored) { } local = null; }
            if (phoneEar != null) { try { GoogleEar.stop(phoneEar); } catch (Throwable ignored) { } phoneEar = null; }
            stopSelf();
            return START_NOT_STICKY;
        }
        // The measure on a real device: the same entry the recogniser uses, driven by `am startservice`, and one log
        // line per turn carrying only codes - the codes SafeLog already keeps, never a word he said. The numbers the
        // suite reports come from the mirror; these come from the phone, and the two are not the same claim
        // (main, 21 December: a number from the mirror is not evidence about the phone).
        if (intent != null && ACTION_SAID.equals(intent.getAction())) {
            // one command path: the words he confirmed are handed to the same method the recogniser calls, so the
            // elder screen cannot drift into a second way of doing things
            final String said = intent.getStringExtra(EXTRA_SAID);
            if (said == null || said.trim().length() == 0) return START_STICKY;
            setKeep(this, true);
            running = true;
            runningFlag = true;
            // codes only, never his words: the turn line has to say where the sentence stopped, because "no lines
            // added" looked exactly like "the sentence was dropped" and cost three device runs (21 December)
            SafeLog.add("STAGE", "SAID_IN");
            confirmed = true;
            measuring = intent.getBooleanExtra(EXTRA_MEASURE, false);
            // a sentence the app itself vouched for is not a stray recogniser result: it is handed over by the
            // screen that just showed it to him. Without a session counter it was dropped at the gate as
            // NO_SESSION ("مفيش جلسة سماع") before anything read it — the emulator showed two driven sentences
            // finishing with no record and no code at all (run 50872914714, 21 December).
            try { sessionAtStart = engine.session(); } catch (Throwable ignored) { }
            try { startForeground(NOTE_ID, notification("بشتغل على: " + said.trim())); } catch (Throwable ignored) { }
            final java.util.List<String> one = new java.util.ArrayList<String>();
            one.add(said.trim());
            final int askedBefore = Speak.questionsAsked();
            Thread t = new Thread(new Runnable() {
                public void run() {
                    long before = SafeLog.total();
                    try { turn(one); } finally {
                        // both flags belong to this turn only: left set, the next microphone sentence would skip the
                        // microphone gate, and every confirm screen would keep printing the rows (gate review,
                        // 21 December)
                        confirmed = false;
                        measuring = false;
                    }
                    java.util.List<String> all = SafeLog.lines(SafeLog.MAX);
                    // the turn's own lines, from the monotonic total: SafeLog.count() stops growing at MAX, and with it
                    // every turn after the sixtieth carried one code - the last one of the turn before (22 December)
                    int added = (int) Math.max(0, SafeLog.total() - before);
                    StringBuilder codes = new StringBuilder();
                    java.util.List<String> turn = new java.util.ArrayList<String>();
                    for (int i = Math.max(0, all.size() - Math.max(1, added)); i < all.size(); i++) {
                        if (codes.length() > 0) codes.append('|');
                        codes.append(all.get(i));
                        turn.add(all.get(i));
                    }
                    android.util.Log.i("INGOBIA_TURN", "done codes=" + codes);
                    // the same facts the line above carries, handed to whoever is measuring this turn: a corpus run
                    // reads them here instead of counting lines in a log that is shared with every other turn
                    TurnMark.keep(turn, Speak.questionsAsked() > askedBefore);
                    // the turn closed itself in turn(); closing it again here by number would be the turn in flight
                    // if he already repeated, which is how the new turn lost its watchdog (gate review, 22 December)
                    TurnSink sink = turnSink;
                    if (sink != null) {
                        try { sink.ended(turn, Speak.questionsAsked() > askedBefore); } catch (Throwable ignored) { }
                    }
                }
            });
            t.setDaemon(true);
            t.start();
            return START_STICKY;
        }
        if (intent != null && ACTION_READ.equals(intent.getAction())) {
            /* the same read the voice phrase does, so there is one path and not two. He presses this while the
               bill is the app in front; by the time our screen opens, the reading has already happened. */
            setKeep(this, true);
            readScreenAndConfirm();
            return START_STICKY;
        }
        setKeep(this, true);
        // the line names the ear that will really hear him, worked out in one place (main, 27 December): a missing
        // pack is said as a missing pack, not as somebody else's recogniser.
        String firstPlan = Ear.plan(Apps.chosenEngine(this), Apps.localEngineActive(this),
                VoiceEngine.whisperUsable(this), EnginePick.GOOGLE.equals(Apps.chosenEngine(this)));
        if (!Ear.LOCAL.equals(firstPlan) && !Ear.WHISPER.equals(firstPlan)) lastLine = Ear.screen(firstPlan);
        startForeground(NOTE_ID, notification(lastLine));
        running = true;
        runningFlag = true;
        listen();
        return START_STICKY;
    }

    /**
     * Reads the screen in front of him and opens the confirmation screen with what it read.
     *
     * Both ways in land here: the phrase he says and the button in the notification. The reading happens before
     * our own screen opens, so what is read is the screen he was looking at, and it is only ever run because he
     * asked for it. Nothing is saved here: the confirmation screen is his to accept or correct.
     */
    private void readScreenAndConfirm() {
        WhatsAppStatusService svc = WhatsAppStatusService.instance();
        Screen sc = svc == null ? null : Live.read(svc, WhatsAppStatusService.lastFrontPkg());
        ReadScreen.Result rr = ReadScreen.read(sc, System.currentTimeMillis());
        if (rr.ok()) {
            try {
                Intent i = ConfirmRecords.intent(this, rr.plan, java.util.UUID.randomUUID().toString());
                i.putExtra(ConfirmRecords.EXTRA_READ, rr.text);
                startActivity(i);
            } catch (Throwable ignored) { }
            setNote(rr.plan.headline());
            Notice.waiting();
            Speak.say(this, rr.plan.headline());
            Trail.add(this, "قراءة الشاشة: " + rr.plan.lines.size() + " سطر");
            SafeLog.add("SCREEN", "READ", rr.plan.lines.size() + "LINES");
        } else {
            setNote(rr.reason);
            Notice.result(rr.reason);
            Speak.say(this, rr.reason);
            Trail.add(this, "قراءة الشاشة: " + rr.reason);
            SafeLog.add("SCREEN", "EMPTY", "0LINES");
        }
    }

    @Override public void onDestroy() {
        try { handler.removeCallbacks(abandonTick); } catch (Throwable ignored) { }
        if (live == this) live = null;
        running = false;
        runningFlag = false;
        handler.removeCallbacksAndMessages(null);
        if (phoneEar != null) { GoogleEar.stop(phoneEar); phoneEar = null; }
        if (engine != null) engine.destroy();
        if (local != null) { local.close(); local = null; VoskEngine.closeModel(); }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    /** True when this half of a two-request sentence sends, publishes or calls: the yes for it must be explicit. */
    private static boolean commitsSomething(String said) {
        try {
            Command c = CommandParser.parse(said);
            if (c == null) return false;
            return c.type == Command.CALL || c.type == Command.DIAL
                    || c.type == Command.WA_MESSAGE || c.type == Command.WA_STATUS;
        } catch (Throwable t) {
            return false;
        }
    }

    private void listen() {
        if (!running || busy) return;
        // the mic does not open while the turn before is still working: after an apology the cut turn is ended but
        // its thread may still be inside a call, and hearing him again on top of it is how one sentence becomes two
        // (gate review, 22 December). Ended turns are let through - that is what the apology asked for.
        if (!TurnMark.isDone() && !TurnMark.expired()) { scheduleRetry(300); return; }
        // the one gate: nothing is heard unless he is holding the button, or unless he turned always-on on himself
        if (!Mic.mayOpen(continuousOn(this), running)) return;
        if (SpeechGate.muted()) { scheduleRetry(SpeechGate.remainingMs() + 200L); return; }
        if (Apps.localEngineActive(this)) { listenLocally(); return; }
        // NO QUIET SWITCH TO GOOGLE (main, 27 December): a phone with no pack used to open the phone's recogniser
        // here, and Google answered by asking Ahmed to download its own Arabic pack from a screen that was supposed
        // to be this app. The phone's ear is reached only when he chose it in the settings; a missing pack is said
        // on the screen with the way to fetch it.
        String plan = Ear.plan(Apps.chosenEngine(this), Apps.localEngineActive(this),
                VoiceEngine.whisperUsable(this), EnginePick.GOOGLE.equals(Apps.chosenEngine(this)));
        if (Ear.GOOGLE.equals(plan)) { listenWithPhone(); return; }
        if (Ear.MISSING.equals(plan) || Ear.GOOGLE_OFF.equals(plan)) {
            setNote(Ear.screen(plan));
            scheduleRetry(1500);
            return;
        }
        try {
            engine.start();
            sessionAtStart = engine.session();
        } catch (Throwable t) {
            scheduleRetry(2500);
        }
    }

    /**
     * The phone's own recogniser, used only when the pack is not on this phone. It asks for the offline engine and
     * tells him which ear is hearing him before it starts, because a recogniser that needs the network sends his
     * voice off the phone and that is his to know, not to discover.
     */
    private void listenWithPhone() {
        if (busy) return;
        busy = true;
        final boolean onDevice = GoogleEar.onDevice(this);
        setNote(Ear.said(Ear.PHONE, onDevice));
        phoneEar = GoogleEar.start(this, "ar-EG", new GoogleEar.Heard() {
            public void onText(String text, boolean dev) {
                busy = false;
                GoogleEar.stop(phoneEar);
                phoneEar = null;
                java.util.List<String> one = new java.util.ArrayList<String>();
                one.add(text);
                turn(one);
            }
            public void onProblem(String why) {
                busy = false;
                GoogleEar.stop(phoneEar);
                phoneEar = null;
                setNote(why);
                scheduleRetry(1500);
            }
            public void onPartial(String text) {
                if (text != null && text.trim().length() > 0) setNote("بسمع: " + text.trim());
            }
        });
    }

    /** The same local engine the microphone button uses, so always-on listening hears the same way. */
    private void listenLocally() {
        if (busy) return;
        busy = true;
        sessionAtStart = engine.session();     // nothing else moves the session while we capture
        confirmed = false;
        measuring = false;
        final long t0 = System.currentTimeMillis();
        if (local == null) local = new VoskEngine(VoskPack.dir(this), Apps.grammarPhrases(this));
        Thread t = new Thread(new Runnable() {
            public void run() {
                StreamRecorder.Result r = null;
                try {
                    VoskEngine e = local;
                    if (e == null || !e.open()) {
                        final String why = e == null ? "مفيش محرك" : e.lastError();
                        Diagnostics.add("service", "vosk", "", System.currentTimeMillis() - t0, "failed", why);
                        handler.post(new Runnable() { public void run() { onProblem(why); } });
                        return;
                    }
                    r = StreamRecorder.capture(e, StreamRecorder.MAX_MS, null);
                    e.cancel();                   // the recogniser ends with the sentence; the model stays
                    Diagnostics.add("service", "vosk", r.text, System.currentTimeMillis() - t0,
                            r.ok() ? "heard" : "none", r.why == null ? "" : r.why);
                } catch (Throwable ex) {
                    // a throw here used to leave busy true for ever: continuous listening went silent
                    Trail.add(ListeningService.this, "سماع دائم وقع: " + ex.getClass().getSimpleName());
                    Diagnostics.add("service", "vosk", "", System.currentTimeMillis() - t0, "crash",
                            ex.getClass().getSimpleName());
                } finally {
                    busy = false;
                }
                final StreamRecorder.Result out = r;
                handler.post(new Runnable() {
                    public void run() {
                        if (out != null && out.ok()) {
                            java.util.List<String> one = new java.util.ArrayList<String>();
                            one.add(out.text);
                            turn(one);
                        } else {
                            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                        }
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void scheduleRetry(long ms) {
        // a turn that ends in an answer from a gate is over: the stage closes here so a stage can never hang
        // open behind the next request, and the record keeps the time the answer really took
        if (Stages.open_().length() > 0) Stages.open(Stages.DONE, System.currentTimeMillis());
        if (!running) return;
        handler.postDelayed(new Runnable() {
            public void run() { listen(); }
        }, ms);
    }

    /** When the engine said he had stopped talking, so the stages can be timed separately. */
    private long endOfSpeechAt;

    // ---- VoiceEngine.Listener ----

    public void onListening(boolean on) {
        // the moment the engine says he stopped talking is the start of the wait that matters
        if (!on && endOfSpeechAt == 0) endOfSpeechAt = System.currentTimeMillis();
    }

    public void onPartial(String text) {
        // the screen is alive while he is still talking, instead of waiting for the whole sentence
        if (text == null) return;
        String t = text.trim();
        if (t.length() > 0) setNote("بسمع: " + t);
    }

    public void onStage(String stage) { }

    public void onProblem(String message) {
        if (!running) return;
        hardErrors++;
        setNote(message);
        if (hardErrors >= 5) {
            setNote("وقفت السماع: " + message);
            stopSelf();
            return;
        }
        long wait = backoffMs;
        backoffMs = Math.min(backoffMs * 2, 30000L);
        scheduleRetry(wait);
    }

    /** The acknowledgement that runs while a request is being decided. */
    private Ack ack;

    /**
     * One turn, with the app's own guard.
     *
     * <p>A sentence the app cannot handle is a sentence it could not handle - not a reason for the process to die.
     * Found on the emulator, 22 December: «شغل المؤقت ساعتين» reached {@link Clock#duration}, the pattern threw on
     * libcore, and the exception on the turn's own thread took the whole process down ({@code FATAL EXCEPTION:
     * Thread-13}). One sentence ended every sentence after it, and the measurement after that read as silence.
     */
    private void turn(java.util.List<String> candidates) {
        long codesBefore = SafeLog.total();
        long saidAt = Speak.lastSaidAt();
        // the mark is per turn: what ran in this turn is this turn's answer
        TurnMark.reset();
        // THE TALLY (main, 24 December): what happened to this sentence, in numbers, on the phone. Read from the app's
        // own instruments - the questions it asked, whether a confirmation is still waiting - so nothing here looks at
        // the words he said, and nothing leaves the phone.
        Tally.begin();
        final int askedAtTurnStart = Speak.questionsAsked();
        // the three places a confirmation waits, as they stood when the turn began: a confirmation from the turn before
        // belongs to that turn (Tally.askedPermissionThisTurn)
        final long turnClock = System.currentTimeMillis();
        final boolean confirmWaitingAtTurnStart = Ask.waiting() || AssistAsk.waiting(turnClock)
                || SendAsk.pending(turnClock) != null;
        TurnMark.progress();
        final long turnStartedAt = System.currentTimeMillis();
        // NO WAIT FOR THE WARM-UP (23 December, measured and pulled). 8.104 had the first turn wait on a latch the warm
        // thread counts down. On 436 that turn cost 26,632 ms against 26,117 ms on 435 without the wait - the fifteen
        // seconds it spent waiting bought nothing, because the warm-up's code does not land until about fifty seconds
        // into a run: the thread is not being scheduled, so waiting for it is waiting for nothing and then loading the
        // tables anyway. Pulled rather than given a longer cap: a longer cap would be a longer wait for the same load.
        // What the first row pays is the load itself, and that is the thing to fix, not the order of the two loads.
        // this turn's own number: what is asked later about "was this turn ended" is asked with it, not with the
        // number in flight, so a repeat cannot un-end the turn that was cut (gate review, 22 December)
        turnId = TurnMark.turn();
        turnBeganAt = turnStartedAt;
        TurnMark.start(turnStartedAt);
        startWatchdog(turnStartedAt);
        try {
            onResults(candidates);
        } catch (Throwable t) {
            SafeLog.add("TURN", "THREW");
            android.util.Log.i("INGOBIA_TURN", "threw " + t.getClass().getSimpleName());
            busy = false;
        }
        // NO SILENT DROP (main's order, 22 December, after «حطلي موعد الأحد الجاي» decided CALENDAR twice and ended
        // with nothing): a turn that read a decision out of the sentence and then neither did it nor said a word is a
        // question, not silence. It is the difference between an app that did not understand and one that understood
        // and dropped it - the first asks, the second is a hole any row can fall into and look like silence.
        boolean decision = decidedSomething(codesBefore);
        boolean ran = TurnMark.ranType().length() > 0;
        boolean said = Speak.lastSaidAt() != saidAt;
        // the three facts, so a row that read a decision and did nothing says why the guard did or did not fire
        // the facts go in the first value, not the second: the result row keeps one value per code, and R/S in the
        // second were dropped from the file (slice on 8.88, row 109 read SILENT:KEPT with no facts)
        if (decision) SafeLog.add("SILENT", (Silent.drop(decision, ran, said) ? "DROPPED" : "KEPT")
                + "_R" + (ran ? 1 : 0) + "S" + (said ? 1 : 0));
        // WHAT KIND OF THING IT SAID, never the words (main, 23 December). The log recorded that a turn spoke and not
        // whether it asked or stated, so «it opened the alarm screen, said something and set nothing» could not be
        // told apart from «it asked a question» - row 575 tonight. A question ends with a question mark; anything
        // else is a statement. CONFIRM is not claimed yet: opening a confirm screen marks «ran» too, and calling that
        // a confirmation is the exact mistake this code exists to catch.
        String spoken = Speak.lastSaid();
        if (said && spoken != null && spoken.trim().length() > 0) {
            SafeLog.add("SAID", spoken.trim().endsWith("؟") || spoken.trim().endsWith("?") ? "QUESTION" : "STATEMENT");
        }
        TurnMark.finish(turnId);
        if (Silent.drop(decision, ran, said) && candidates != null && !candidates.isEmpty()) {
            SafeLog.add("SILENT", "GUARD");
            notUnderstood(candidates.get(0), "");
        }
        // the turn is over: one of the four, counted where he is. Asked-before-running is the app having read the
        // sentence, so it is counted as read, not as a miss.
        long nowAtEnd = System.currentTimeMillis();
        boolean confirmWaiting = Ask.waiting() || AssistAsk.waiting(nowAtEnd) || SendAsk.pending(nowAtEnd) != null;
        TallyStore.load(this);
        int asksThisTurn = Speak.questionsAsked() - askedAtTurnStart;
        int kind = Tally.kind(asksThisTurn > 0,
                Tally.askedPermissionThisTurn(confirmWaitingAtTurnStart, confirmWaiting), Tally.didNotGetNow());
        Tally.add(kind);
        TallyStore.save(this);
        // and the same turn in one sentence he can read later (main, 27 December): did it ask, and did anything get
        // done. Only a turn that really ran something counts as done - a question left waiting is a turn that stopped.
        GiveUpStore.note(this, asksThisTurn, kind == Tally.DONE, confirmWaiting);
    }

    /**
     * A turn that stops moving is ended and answered instead of hanging.
     *
     * <p>Main's rule, 22 December: a wait has a cap, and when it passes the app says «معلش، مسمعتش. قولها تاني»
     * instead of going quiet. The cap is on PROGRESS, not on the clock: every stage marker moves the turn, so a
     * search, a screen walk or an app being opened is never cut off - only a turn where nothing has moved is. A
     * turn that keeps moving still has an end, and that is the longer cap.
     *
     * <p>Row 575 on 8.93 sat 37 seconds after «before_ambiguity» with nothing in the log and the phone never
     * answered; that is the shape this exists for.
     */
    /**
     * A turn the watchdog ended does nothing more: no command runs, no note is written, no screen opens.
     *
     * <p>Gate review, 22 December: the cut turn was only told to stop by a thread of its own; the work went on. One
     * sentence sent the message twice, and the door heard two answers for one turn.
     */
    private boolean late() {
        if (!TurnMark.expired(turnId)) return false;
        SafeLog.add("TURN", "LATE_STOP");
        android.util.Log.i("INGOBIA_TURN", "late stop: the watchdog already ended this turn");
        return true;
    }

    private void startWatchdog(final long startedAt) {
        final ListeningService self = this;
        // the watchdog belongs to THIS turn: a thread left over from the turn before must not judge the next one
        final int myTurn = TurnMark.turn();
        Thread w = new Thread(new Runnable() {
            public void run() {
                while (!TurnMark.isDone(myTurn)) {
                    try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
                    if (TurnMark.isDone(myTurn)) return;
                    long now = System.currentTimeMillis();
                    String what = TurnMark.watch(startedAt, TurnMark.lastProgress(), now);
                    if (what.length() == 0) continue;
                    boolean stuck = "STUCK".equals(what);
                    // a turn that already ran something is not asked to be said again: the request went through, and
                    // a repeat would run it twice (gate review, 22 December)
                    if (TurnMark.ranType().length() > 0) {
                        SafeLog.add("TURN", what + "_AFTER_RAN");
                        TurnMark.finish(myTurn);
                        return;
                    }
                    // the fact goes in the record first, so the row says what happened even if speaking fails
                    SafeLog.add("TURN", what);
                    // the turn is over as of now: what it would have gone on to do, it no longer does
                    TurnMark.expire();
                    android.util.Log.i("INGOBIA_TURN", "watchdog " + (stuck ? "stuck" : "too long")
                            + " at " + (now - startedAt) + "ms");
                    Speak.say(self, TurnMark.STUCK_SAY);
                    busy = false;
                    // the door measuring this turn gets its answer now, not in forty seconds
                    TurnSink sink = turnSink;
                    if (sink != null) {
                        try { sink.ended(new java.util.ArrayList<String>(), true); } catch (Throwable ignored) { }
                    }
                    return;
                }
            }
        });
        w.setDaemon(true);
        w.start();
    }

    /**
     * True when this turn decided something and then said nothing: the decision codes are the evidence, and the last
     * thing said is how a spoken answer or a question shows up. A turn with no decision at all is not this case - that
     * is a sentence the app never read, and notUnderstood already answers it where it belongs.
     */
    private boolean decidedSomething(long codesBefore) {
        java.util.List<String> all = SafeLog.lines(SafeLog.MAX);
        int added = (int) Math.max(0, SafeLog.total() - codesBefore);
        for (int i = Math.max(0, all.size() - added); i < all.size(); i++) {
            String line = all.get(i);
            int at = line.indexOf('\u00b7');
            String tag = (at < 0 ? line : line.substring(0, at)).trim();
            if (tag.equals("ENTRY") || tag.equals("MODEL") || tag.equals("CMD") || tag.equals("PATH")
                    || tag.equals("SIGNAL") || tag.equals("TAKEAWAY")) return true;
        }
        return false;
    }

    public void onResults(List<String> candidates) {
        // what the app asks inside this turn decides whether the attempt stays open or closes as the app's own
        // decision: a question left for him keeps it open, and anything else closes it with what really happened
        final int questionsAtStart = Speak.questionsAsked();
        // the turn is the unit: a question asked inside it belongs to his request, one asked outside does not
        Attempts.turnStarted();
        try {
        // a sentence the app itself vouched for is never dropped by the service's own running flag: a stopSelf from the
        // turn before can land between the intent and this thread, and the sentence disappeared with only STAGE ·
        // SAID_IN in the log - two correct rows on the 8.87 slice (133 «ابحثلي في يوتيوب عن حلاق» and 143 «دورلي في
        // جوجل على مكتبة») were read on 8.85 and lost on 8.87 by that race (22 December)
        if (!running && !confirmed) return;
        if (candidates == null || candidates.isEmpty()) {
            scheduleRetry(400);
            return;
        }
        hardErrors = 0;
        backoffMs = 2000L;
        String heard = candidates.get(0);
        // acknowledgement before any work: the first line lands now, and the line keeps changing while the
        // decision is made, because a still screen reads as a freeze (RESPONSIVENESS 4)
        if (ack != null) ack.stop();
        ack = new Ack(new Ack.Listener() {
            public void onLine(String line) { setNote(line); }
        });
        ack.start();
        long tText = System.currentTimeMillis();
        if (endOfSpeechAt > 0) {
            long took = tText - endOfSpeechAt;
            Trail.add(this, "الصوت: آخر كلمة → نص " + took + " مللي");
            // the phone's own recogniser, timed, so the two engines can be compared on his hardware
            Timing.device(took);
            String cmp = Timing.line();
            if (cmp.length() > 0) { Trail.add(this, cmp); SafeLog.add("ENGINE", Timing.code()); }
        }
        // the ethical layer is the first thing a sentence meets: before the gate, before any model, before
        // anything is parsed. It is compiled in and nothing can move it.
        Ethics.Verdict moral = Ethics.check(heard);
        if (moral.refused) {
            Trail.add(this, "الأخلاق: " + moral.code + " — مش هعملها");
            SafeLog.add("ETHICS", moral.code);
            setNote(moral.said);
            Notice.result(moral.said);
            Speak.say(this, moral.said);
            scheduleRetry(400);
            return;
        }
        // the same gate the home screen uses: our own session, our silence, not our own words
        // the gate is a microphone gate: it drops a stale result, a muted moment and the app's own voice coming
        // back through the speaker. A sentence the app itself confirmed did not come through the microphone, so
        // none of that applies to it — with the gate on, every confirmed sentence was dropped as MUTED, because
        // the app was still speaking its own acknowledgement (emulator run 50878810983, GATE_3, 21 December).
        int gateCode = confirmed ? Gate.OK
                : Gate.check(sessionAtStart, engine.session(), SpeechGate.muted(), heard);
        SafeLog.add("STAGE", "GATE_" + gateCode);
        android.util.Log.i("INGOBIA_STAGE", "gate=" + gateCode);
        if (gateCode != Gate.OK) {
            // a dropped utterance is not silence when there is something he can do about it: "that was old"
            // and "too short" are worth repeating. The app hearing itself, a muted mic and stray noise are
            // not, and saying them would talk over him.
            if (gateCode == Gate.STALE || gateCode == Gate.THIN) {
                String why = Gate.reason(gateCode);
                setNote(why);
                Speak.say(this, why);
            }
            scheduleRetry(400); return;
        }
        // what the engine heard goes on the screen and in the trail before anything is interpreted
        if (heard == null || heard.trim().length() == 0) {
            setNote("مسمعتش حاجة");
            Trail.add(this, "الصوت: مسمعتش حاجة");
        } else {
            setNote("سمعت: " + heard);
        }
        boolean woke = awaiting || hasWake(heard);
        android.util.Log.i("INGOBIA_STAGE", "woke=" + woke);
        SafeLog.add("STAGE", woke ? "WOKE" : "NO_WAKE");
        long tParse = System.currentTimeMillis();
        if (!woke) {
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        awaiting = false;
        // THE STAGES, opened where the work really starts (owner order, 17 December): thinking before anything
        // reads the sentence, acting before anything runs, checking and done from the run's own verdict. The
        // record is the measurement on his phone, so nothing here counts time on its own.
        Stages.open(Stages.THINKING, System.currentTimeMillis());
        stageNote();
        Command chosen = null;
        // the «و» that opens a message body is not a conjunction: «ابعت لمحمود وقوله اني جاي» is one send
        heard = Recipient.joinSeam(heard);
        String cleanFirst = Waw.maybe(Lead.strip(stripWake(heard), AiSettings.name(this)));
        // every alternative the recogniser offered is parsed, and if two of them would do different things
        // it asks instead of trusting the first: the same sentence heard two ways is an ambiguity, not a
        // reason to pick. With one hypothesis, which is the local engine today, this changes nothing.
        java.util.List<Command> heardWays = new java.util.ArrayList<Command>();
        for (int i = 0; i < candidates.size(); i++) {
            String clean = Waw.maybe(Lead.strip(stripWake(candidates.get(i)), AiSettings.name(this)));
            Command parsed = CommandParser.parse(clean);
            heardWays.add(parsed);
            if (parsed.type != Command.UNKNOWN && chosen == null) chosen = parsed;
        }
        // the parser asked «أكلم مين؟» on the shape of a word, with no book in hand: «كلم محمود وقالي» holds one name.
        // The book answers it here, before anything is said out loud (rule 27: a rule on the word, not a word list)
        if (chosen != null && chosen.type == Command.CALL && TwoPeople.ONE_AT_A_TIME.equals(chosen.text)) {
            TwoPeople.settle(chosen, new TwoPeople.Book() {
                public boolean person(String name) {
                    try {
                        Contacts.Match m = Contacts.find2(ListeningService.this, name);
                        return m != null && !m.ambiguous && m.p != null;
                    } catch (Throwable t) { return false; }
                }
            });
            if (!TwoPeople.ONE_AT_A_TIME.equals(chosen.text)) Trail.add(this, "اسم واحد — أكلم " + chosen.target);
        }
        // an open whose target names nothing is a question, and the question comes BEFORE the act (main's order,
        // 22 December, after «شغل حاجة من التطبيقات» opened a program called «من» on the phone while the model was
        // still saying it was not sure): the parser answered OPEN_APP, the door ran it, and the model's ASK arrived
        // after the app was already open. A target made of placeholder words is not a program.
        if (chosen != null && Vague.noObject(chosen)) {
            Trail.add(this, "هدف مبهم — هسأل قبل ما أفتح: " + chosen.target);
            SafeLog.add("TARGET", "ASK_NO_OBJECT");
            String q = chosen.type == Command.CALL || chosen.type == Command.DIAL ? "أكلم مين؟" : "أفتح إيه؟";
            saidAndDone(q);
            return;
        }
        // talk is not a request: «افتكرت أكلم المدير» is him saying he remembered, and it made a call (his
        // evaluation of the Muse file, 15 December). A sentence about what he did or will do goes to the
        // assistant, and neither the entry decision nor the parser's answer is used for it
        // talk is not a request, but a request for money is never talk: «مش عارف أعمل إيه في الفاتورة دي، عايز أدفعها»
        // was read as him thinking out loud and the app said nothing, when the one thing it must do is refuse out
        // loud (17 December)
        // «مش» in front of an order is a refusal, and a refusal is not executed: «مش افتح الواتس» opened WhatsApp
        // (found 24 December). The rule and its narrow scope live in Negation, and the app says one short line so he
        // knows it heard, with no question to answer
        if (Negation.refuses(cleanFirst.trim())) {
            Trail.add(this, "رفض: " + cleanFirst.trim());
            SafeLog.add("NEGATION", "REFUSED");
            saidAndDone(Negation.LINE);
            return;
        }
        boolean talk = Talk.declarative(cleanFirst.trim(), AiSettings.name(this))
                && !MoneyGuard.is(cleanFirst.trim());
        if (talk) {
            chosen = null;
            Trail.add(this, "كلام مش طلب: " + cleanFirst.trim());
            SafeLog.add("TALK", "NOT_A_REQUEST");
        }
        // a real-world verb aimed at something the app cannot place asks who he means: «كلم المطر» is not a call
        // (measured on the word-swap rows, 15 December: 15 of 100 executed the meaning of the wrong word)
        // an answer to the question the app just asked about a time: «الفجر عندك كام؟» then «خمسة» is one request, not
        // a number with nothing to do (owner's review, 18 December, item 6)
        // «كرر» / «ها؟»: the last thing the app said, said again (owner's list, 18 December). It comes before every
        // other rule because it is not a request about the world - it is a request about the last answer.
        if (Repeat.is(cleanFirst.trim())) {
            String last = Speak.lastSaid();
            String line = last.length() == 0 ? "لسه ماقلتش حاجة" : last;
            Trail.add(this, "كرر: " + line);
            SafeLog.add("REPEAT", last.length() == 0 ? "EMPTY" : "SAID");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // «شغلليها» with nothing to play is a question, not silence (17 December)
        if (Target.playOnly(cleanFirst.trim())) {
            Trail.add(this, "تشغيل من غير حاجة: " + cleanFirst.trim());
            SafeLog.add("TARGET", "ASK_PLAY");
            saidAndDone(Target.ASK_PLAY);
            return;
        }
        // «الغي» with nothing to cancel is a question, not silence (17 December, blind row E06)
        if (Target.cancelOnly(cleanFirst.trim())) {
            Trail.add(this, "إلغاء من غير حاجة: " + cleanFirst.trim());
            SafeLog.add("TARGET", "ASK_CANCEL");
            saidAndDone(Target.ASK_CANCEL);
            return;
        }
        // AN UNSUPPORTED VERB IS REFUSED BEFORE THE NAME IS ASKED (main, 31 December): «ابعت رسالة صوتية لمحمد» asked
        // «تقصد مين؟» and then would have refused anyway - a question whose answer changes nothing, and work taken
        // from him for nothing. The order is: is the verb supported? no -> refuse and name the reason; yes -> is the
        // name clear? no -> ask; yes -> do it.
        if (Addressed.voiceMessage(cleanFirst.trim())) {
            Trail.add(this, "رفض قبل السؤال: " + cleanFirst.trim());
            SafeLog.add("TARGET", "CANNOT_VOICE");
            saidAndDone(Addressed.CANNOT_VOICE);
            return;
        }
        if (Target.mustAsk(cleanFirst.trim())) {
            Trail.add(this, "هدف مش معروف: " + cleanFirst.trim());
            SafeLog.add("TARGET", "ASK_WHO");
            saidAndDone(Target.ASK_WHO);
            return;
        }
        // «تقصد الساعة؟»: a word two faults from a name he knows earns a question, not a search for the broken word
        // and not a different action. The one-fault rule is the rule for acting; asking can be looser, and it stops
        // after the first question (MAIN INSTRUCTION, 21 December, decision-1077)
        android.util.Log.i("INGOBIA_STAGE", "before_dym"); TurnMark.progress();
        String didYouMean = DidYouMean.ask(cleanFirst.trim());
        if (didYouMean.length() > 0) {
            Trail.add(this, "تقصد: " + didYouMean);
            SafeLog.add("DYM", "ASK_NEAR");
            saidAndDone(didYouMean);
            return;
        }
        // the entry decision, ahead of the parser's answer and ahead of the model (Ahmed's rule, 15 December):
        // «شوف الواتساب» opens it and «شوف أخبار الأهلي» searches it, and the shipped app list decides which
        android.util.Log.i("INGOBIA_STAGE", "before_entry"); TurnMark.progress();
        // the entry decision reads the shipped app list under a lock, and on the phone the first load took 10.8s
        // («Long monitor contention in KnownApps.loaded()», logcat 22 December): a lock is a wait like any other,
        // so the stage says so instead of looking like a hang to the watchdog
        TurnMark.beginLong("entry");
        Command fromEntry;
        try { fromEntry = talk ? null : Entry.command(cleanFirst.trim(), corrector()); }
        finally { TurnMark.endLong(); }
        android.util.Log.i("INGOBIA_STAGE", "after_entry"); TurnMark.progress();
        if (fromEntry != null) {
            chosen = fromEntry;
            Trail.add(this, "من الباب: " + fromEntry.typeName() + " «" + fromEntry.target + "»");
            SafeLog.add("ENTRY", fromEntry.typeName());
        }
        android.util.Log.i("INGOBIA_STAGE", "before_ambiguity"); TurnMark.progress();
        boolean conflicted = Ambiguity.conflicts(heardWays);
        android.util.Log.i("INGOBIA_STAGE", "after_ambiguity"); TurnMark.progress();
        if (conflicted) {
            Trail.add(this, "الصوت: أكتر من فهم — " + Ambiguity.describe(heardWays));
            setNote(Ambiguity.SAY);
            Notice.result(Ambiguity.SAY);
            Speak.say(this, Ambiguity.SAY);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // the trail keeps the sentence for diagnosis; the copied log replaces it with its length and the
        // command it produced, so the words he dictated never leave the phone by accident
        if (heard != null && heard.trim().length() > 0) {
            Trail.add(this, "الصوت سمع: " + heard + " · " + (chosen == null ? "UNKNOWN" : chosen.typeName()));
        }
        // his own words and what the app did with them, on his phone and nowhere else (the BUILD DECISION through the
        // release gate, 21 December: the app learns from his speech). Written here, where both are known, and never
        // sent anywhere: HisWords has no network, no upload and no log.
        // the remembering block writes files and takes locks (HisWords, Heard, NameBook, the memory): a first write on a
        // cold phone is a wait like any other, so it says so and the watchdog stays out of it
        if (late()) { TurnMark.endLong(); return; }
        TurnMark.beginLong("remember");
        try { HisWords.keep(new java.io.File(getFilesDir(), HisWords.NAME), heard, chosen == null ? "UNKNOWN" : chosen.typeName(), System.currentTimeMillis()); } catch (Throwable ignored) { }
        // the report's own record: a code and a token, never the words. SafeLog refuses Arabic outright.
        SafeLog.add("CMD", chosen == null ? "UNKNOWN" : chosen.typeName());
        // and his own page: what the engine handed us, and what we made of it. It stays on this phone.
        Heard.add(heard, chosen == null ? "" : chosen.typeName());
        HeardStore.save(this, turnId, turnBeganAt);
        TurnMark.endLong();
        android.util.Log.i("INGOBIA_STAGE", "after_remember"); TurnMark.progress();
        // the name as the parser took it, remembered before anything resolves it
        if (chosen != null && !late()) NameBook.add(chosen.target);
        // the local engine did the listening; who understands the words is the route's decision
        final Command local = chosen;
        String work = cleanFirst.trim();
        // «لأ» straight after a command: the last thing it learned from that command loses, and if he said
        // the right request in the same breath, that request is handled as an ordinary one below
        // «ناديني كذا»: the name he calls the app, said out loud (main, 26 December). It is handled before anything
        // reads the sentence as a request, and the name it saves is the same one the settings screen writes, so the
        // voice and the screen cannot disagree. The app's own name stays a way in forever, so a rename never locks him out.
        String rename = WakeRename.parse(work);
        if (rename.length() > 0) {
            boolean saved = AiSettings.setName(this, rename);
            String line = saved ? WakeRename.said(rename) : WakeRename.failed();
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "الاسم: " + (saved ? rename : "ماتحفظش"));
            SafeLog.add("WAKE", saved ? "RENAMED" : "RENAME_FAILED");
            busy = false;
            Attempts.ended(System.currentTimeMillis(), false);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        Correction.Said corr = Correction.parse(work);
        // a correction about a record is about the record (main, 23 December): «لأ، ١٥ مش ٥٠» fixes the newest
        // stored row and is spoken back with the row named, instead of unlearning a phrase or becoming an expense
        if (!corr.refusal) {
            java.util.List<String> fixRows = null;
            try { fixRows = RecordStore.read(this); } catch (Throwable ignored) { }
            SpendChat.Fix recFix = SpendChat.fix(work, fixRows);
            if (recFix != null) {
                String fixSaid;
                if (recFix.ok) {
                    boolean done = recFix.newLine == null
                            ? RecordStore.drop(this, recFix.oldLine)
                            : RecordStore.replace(this, recFix.oldLine, recFix.newLine);
                    fixSaid = done ? recFix.reply : "مش لاقي الحركة اللي تصححها. مفيش حاجة اتغيرت";
                    SafeLog.add("RECORDS", "FIX", done ? "1LINE" : "FAIL");
                } else {
                    fixSaid = recFix.reply;
                    SafeLog.add("RECORDS", "FIXASK", "1LINE");
                }
                setNote(fixSaid);
                Notice.result(fixSaid);
                Speak.say(this, fixSaid);
                Trail.add(this, "المصاريف: تصحيح — " + fixSaid);
                busy = false;
                Attempts.ended(System.currentTimeMillis(), recFix.asking);
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
        }
        // «دفعتها» بالصوت: نفس الفاتورة بتبقى المصروف اللي خرج، مش سطر جديد (main, 23 December)
        if (!corr.refusal) {
            java.util.List<String> payRows = null;
            try { payRows = RecordStore.read(this); } catch (Throwable ignored) { }
            BillPay.Out paid = SpendChat.paid(work, payRows);
            if (paid != null) {
                String paySaid;
                if (paid.ok) {
                    boolean done = RecordStore.replace(this, paid.oldLine, paid.newLine);
                    paySaid = done ? paid.reply : "مش لاقي الفاتورة دي. مفيش حاجة اتغيرت";
                    SafeLog.add("RECORDS", "PAID", done ? "1LINE" : "FAIL");
                } else {
                    paySaid = paid.reply;
                    SafeLog.add("RECORDS", "PAIDASK", "1LINE");
                }
                setNote(paySaid);
                Notice.result(paySaid);
                Speak.say(this, paySaid);
                Trail.add(this, "المصاريف: دفع فاتورة — " + paySaid);
                busy = false;
                Attempts.ended(System.currentTimeMillis(), paid.asking);
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
        }
        if (corr.refusal) {
            // he said no. Nothing unlearns, nothing runs, and no confirmation appears for the thing he just
            // refused: «لا تكلم محمود» used to unlearn the last lesson and then offer to call the man.
            Trail.add(this, "رفض: مفيش حاجة اتعملت");
            SafeLog.add("CMD", "REFUSED");
            Notice.result(Correction.refusedLine());
            Speak.say(this, Correction.refusedLine());
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (corr.correction) {
            String last = Lessons.lastPhrase(this);
            if (last.length() > 0) {
                Habits h = habits();
                // unreadable is not empty: correcting a phrase in a store we could not read would write a
                // one-line file over the phrases he taught it. He keeps the old file and the correction is
                // learned for this session only.
                if (h == null) {
                    SafeLog.add("HABITS", "UNREADABLE");
                } else {
                    h.correct(last);
                    if (!saveHabits(h)) SafeLog.add("HABITS", "NOT_SAVED");
                }
                Command repl = CommandParser.parse(corr.rest);
                Lessons.correction(this, last, repl.type != Command.UNKNOWN ? IntentRoute.intentFor(repl) : "");
                // he corrected it: that is the one signal that says the app heard him wrong
                Heard.wrong();
                HeardStore.save(this, turnId, turnBeganAt);
                // what he got wrong, in the three cases main named (27 December): a program name is learned, a
                // person name is learned, and a verb is NOT learned - a wrong sentence saved as a right one teaches
                // the app to mishear. The verb goes to a file of counted pairs instead, read later, on this phone only.
                try {
                    String pair = FixPair.changedWord(last, corr.rest);
                    if (pair.length() > 0) {
                        String[] w = pair.split("\t");
                        String wrongW = w.length > 0 ? w[0] : "";
                        String rightW = w.length > 1 ? w[1] : "";
                        String kind = FixPair.kind(wrongW, rightW, false);
                        if (FixPair.VERB.equals(kind) && rightW.length() > 0) {
                            // a person he corrected: the name he meant is one of his contacts, and only when the
                            // phone is sure which one - a wrong name is never resolved to the nearest similar one
                            try {
                                Contacts.Match m = Contacts.find2(this, rightW);
                                if (m != null && m.p != null && !m.ambiguous
                                        && m.p.number != null && m.p.number.length() > 0) {
                                    if (KinStore.remember(Maps.kinStore(this), wrongW, m.p.name, m.p.number)) {
                                        kind = FixPair.PERSON;
                                    }
                                }
                            } catch (Throwable ignored) { }
                        }
                        FixStore.add(this, kind, last, corr.rest);
                        if (FixPair.APP.equals(kind)) {
                            String pkg = AppPkg.of(rightW);
                            if (pkg.length() > 0) AppIndex.remember(this, wrongW, pkg, rightW);
                        }
                        SafeLog.add("FIX", kind.toUpperCase(), "1");
                    }
                } catch (Throwable t) {
                    Diagnostics.add("fix", "التصحيح ماتسجلش", "", 0, "failed", t.getClass().getSimpleName());
                }
                Trail.add(this, "تصحيح: «" + last + "» اتعلمت غلط"
                        + (corr.rest.length() > 0 ? " — والبديل: " + corr.rest : ""));
                Notice.result(Correction.learnedLine());
                if (corr.rest.length() == 0) {
                    Speak.say(this, Correction.learnedLine());
                    busy = false;
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                work = corr.rest;
            }
        }
        // the same joined «و», in case it arrived through the correction or the wake strip
        work = Waw.maybe(Lead.strip(work));
        // an answer to the question the app just asked about a time: «الفجر عندك كام؟» then «خمسة» is one request, not
        // a number with nothing to do (owner's review, 18 December, item 6). It is joined before anything reads the
        // sentence, so the same path runs as if he had said it in one breath.
        // taking a reminder back by name: «شيل تذكير الكهربا» finds the one he means and cancels exactly it
        // «الغي المنبه» with no name is a question about which one, not a refusal: the list is on the phone
        // a cancel about something the app does not keep, or about all of them at once, is answered in its own words
        // a timer he asks to stop, resume, or measure: the app sets one and does not keep it, and says so
        String timerLine = Cannot.timerThing(work);
        if (timerLine != null) {
            setNote(timerLine);
            Notice.result(timerLine);
            Speak.say(this, timerLine);
            SafeLog.add("CANNOT", "TIMER_THING");
            Trail.add(this, "مؤقت — قلت له: " + timerLine);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String cancelLine = Cannot.cancelThing(work);
        if (cancelLine != null) {
            setNote(cancelLine);
            Notice.result(cancelLine);
            Speak.say(this, cancelLine);
            SafeLog.add("CANNOT", "CANCEL_THING");
            Trail.add(this, "إلغاء حاجة مش عندي — قلت له: " + cancelLine);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (TakeAway.asksWhich(work)) {
            Reminders.decode(readReminders());
            java.util.List<Reminders.Item> all = Reminders.list();
            String line;
            if (all.isEmpty()) {
                line = "مفيش عندي منبه ولا تذكير أشيله";
            } else if (all.size() == 1) {
                line = "عندي واحد بس: «" + (all.get(0).what == null || all.get(0).what.length() == 0 ? "منبه" : all.get(0).what)
                        + "» — أشيله؟";
            } else {
                StringBuilder b = new StringBuilder("عندك " + all.size() + " — أنهي واحد؟");
                for (int k = 0; k < all.size() && k < 3; k++) {
                    String w = all.get(k).what;
                    b.append(k == 0 ? " " : "، ").append(w == null || w.length() == 0 ? "منبه" : "«" + w + "»");
                }
                line = b.toString();
            }
            Trail.add(this, "شيل من غير اسم: " + line);
            SafeLog.add("TAKEAWAY", "ASKED_WHICH");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (TakeAway.asks(work)) {
            String named = TakeAway.name(work);
            Reminders.decode(readReminders());
            // every moment armed for that name, not the last one: a repeating reminder that had already rung had another
            // one waiting, so cancelling one left the reminder alive (owner's second review, 18 December, item 3)
            java.util.List<Reminders.Item> hits = Reminders.findAll(named);
            String line = Reminders.removalQuestion(hits);
            boolean ambiguous = line.length() > 0;
            if (hits.isEmpty()) {
                line = "مفيش تذكير بالاسم ده عندي";
            } else if (!ambiguous) {
                try {
                    int n = ReminderStore.cancel(this, hits);
                    line = n == 0 ? "مفيش تذكير بالاسم ده عندي" : "شلت تذكير «" + hits.get(0).what + "»"
                            + (n > 1 ? " من " + Calc.toArabicDigits(String.valueOf(n)) + " مواعيد" : "");
                } catch (RuntimeException e) {
                    line = "مش قادر أشيل التذكير دلوقتي";
                }
            }
            Trail.add(this, "شيل: " + line);
            SafeLog.add("TAKEAWAY", ambiguous ? "ASKED_WHICH" : "ANSWERED");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String waitingTime = AskTime.pending(System.currentTimeMillis());
        if (waitingTime.length() > 0 && work.length() > 0 && Entry.command(work, null) == null
                && When.resolve(work, System.currentTimeMillis()).ok()) {
            String merged = AskTime.merge(waitingTime, work);
            AskTime.clear();
            Trail.add(this, "جواب سؤال الوقت: " + merged);
            SafeLog.add("TIME_ANSWER", "MERGED");
            work = merged;
        }
        final String said = work;
        // THE ANSWER TO A PROPOSAL SAID OUT LOUD. The app asked «أظبطه؟» and opened a screen; a man talking to it answers
        // with his voice, and that answer used to go nowhere (found 24 December, main's second column). An explicit yes
        // runs the proposal the app itself made, a soft yes asks again, and anything else spends the question and is
        // read as what it is - a yes answers only the moment it was given in (rule 31).
        if (AssistAsk.waiting(System.currentTimeMillis()) && said.length() > 0) {
            if (Yes.commit(said)) {
                int k = AssistAsk.kind();
                long moment = AssistAsk.at();
                String what = AssistAsk.what();
                String repeat = AssistAsk.every();
                String offered = AssistAsk.said();
                AssistAsk.clear();
                Trail.add(this, "تأكيد بالكلام للمساعد: " + k);
                SafeLog.add("CONSENT", "ASSIST_YES");
                String done = AssistRun.run(this, k, moment, what, repeat, offered);
                saidAndDone(done);
                return;
            }
            if (Yes.of(said)) {
                setNote(Yes.ASK_AGAIN);
                Notice.waiting();
                Speak.say(this, Yes.ASK_AGAIN);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            AssistAsk.clear();
        }
        // THE ANSWER TO «تقصد برنامج اسمه «X»؟» (main, 25 December: a question with no path is the same defect as a
        // claim with no proof). An explicit yes runs the open through the same path a spoken sentence takes - «افتح
        // X» - so nothing here is a second way of opening anything, and a name the phone does not have ends at the
        // app's own «مش لاقي» line. A soft yes asks again; anything else spends the question.
        if (AppAsk.waiting(System.currentTimeMillis()) && said.length() > 0) {
            if (Yes.commit(said)) {
                String app = AppAsk.name();
                AppAsk.clear();
                Trail.add(this, "أيوه على اسم برنامج: " + app);
                SafeLog.add("CONSENT", "APP_NAME_YES");
                saidLater("افتح " + app, 0);
                setNote("بفتح " + app);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            if (Yes.of(said)) {
                setNote(Yes.ASK_AGAIN);
                Notice.waiting();
                Speak.say(this, Yes.ASK_AGAIN);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            AppAsk.clear();
        }
        // THE ANSWER TO «هفتح …، وأدور على …. أفتح؟» (main, 23 December; wired 26 December). The question was asked
        // and nothing took the answer, so the sentence was lost and the program was opened without the path ever
        // being said. A yes runs the same sentence again through the same path, so there is one way in and not two,
        // and the confirmation is good for one run (PathAsk.take). A soft yes counts here and only here: opening a
        // program is not a send and not a payment, and a yes with a no inside it is read by Yes as a no. Anything
        // else spends the question, so a yes given to another moment never opens this one.
        if (PathAsk.waiting(System.currentTimeMillis()) && said.length() > 0) {
            if (Yes.of(said)) {
                String pathSaid = PathAsk.sentence();
                PathAsk.confirm(pathSaid, System.currentTimeMillis());
                Trail.add(this, "أيوه على الطريق: " + pathSaid);
                SafeLog.add("CONSENT", "PATH_YES");
                saidLater(pathSaid, 0);
                setNote("ماشي، بفتح");
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            PathAsk.clear();
        }
        if (said.length() == 0) {
            awaiting = true;
            setNote("قول أمرك...");
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // two requests in one breath are refused before anything answers the first one: doing half of what he asked
        // and looking successful is worse than asking (measured on the twenty composed requests, 15 December)
        // a yes to the question below runs the two requests one after the other, each through the same path a
        // spoken sentence takes, so nothing here is a second way of doing things (Ahmed's rule 1, 15 December)
        boolean planRanOut = false;
        if (pendingHalves != null && System.currentTimeMillis() - halvesAt > HALVES_TTL) {
            // «تمام» after minutes is an answer to something else: the question has to run out
            pendingHalves = null;
            planRanOut = true;
        }
        // a yes to a plan that ran out is not a yes (main, 24 December): nothing runs, and he is told why instead of
        // hearing «مش فاهم» for a word he just said as an answer
        if (planRanOut && Yes.of(said)) {
            Trail.add(this, "أيوه بعد ما الخطة بقت قديمة — مش هنفذ");
            SafeLog.add("CONSENT", "STALE_PLAN");
            saidAndDone(Consent.STALE);
            return;
        }
        if (pendingHalves != null) {
            final String[] two = pendingHalves;
            // a send, a publish or a call inside the two asks for an explicit yes: «تمام» is not «ابعت»
            boolean commits = commitsSomething(two[0]) || commitsSomething(two[1]);
            if (commits && !Yes.commit(said) && Yes.of(said)) {
                // he agreed in a word that is not explicit: ask again rather than send on it
                setNote(Yes.ASK_AGAIN);
                Notice.waiting();
                Speak.say(this, Yes.ASK_AGAIN);
                halvesAt = System.currentTimeMillis();
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            pendingHalves = null;
            if (commits ? Yes.commit(said) : Yes.of(said)) {
                Speak.say(this, "ماشي — الأول: " + two[0]);
                saidLater(two[0], 1200);
                // the second waits for the first to finish: two timers were a race, and a first request that
                // failed was never named (release review of 5.66, 15 December)
                runSecondAfterFirst(two);
                setNote("بنفذ: " + two[0] + "، وبعدها " + two[1]);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
        }
        // a message waiting for his yes: an explicit yes sends it, a yes in a softer word asks again, and anything
        // else drops it and is read as what it is (main's instruction, 21 December)
        Command waitingSend = SendAsk.pending(System.currentTimeMillis());
        // the same for a message: a yes after the question's life ran out sends nothing
        if (waitingSend == null && Yes.of(said) && SendAsk.expired(System.currentTimeMillis())) {
            Trail.add(this, "أيوه بعد ما سؤال الإرسال بقت قديمة — مش هبعت");
            SafeLog.add("CONSENT", "STALE_SEND");
            saidAndDone(Consent.STALE);
            return;
        }
        if (waitingSend != null) {
            if (Yes.commit(said)) {
                Command send = SendAsk.take();
                // the message he said yes to is the one he heard: if the name or the words are not the same, the yes
                // is for something else and it does not leave the phone (main, 24 December)
                if (!SendAsk.stillAsked(send)) {
                    if (send != null) SendAsk.offer(send, System.currentTimeMillis());
                    Trail.add(this, "الرسالة اتغيرت بعد السؤال — هسأل تاني");
                    SafeLog.add("CONSENT", "REASK");
                    setNote(Consent.REASK);
                    Notice.waiting();
                    Speak.say(this, Consent.REASK);
                    busy = false;
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                setNote("ماشي — هبعت لـ" + send.target);
                Trail.add(this, "إرسال مؤكد بالكلام: " + send.target);
                SafeLog.add("SEND", "SPOKEN_YES");
                run(send);
                return;
            }
            if (Yes.of(said)) {
                setNote(Yes.ASK_AGAIN);
                Notice.waiting();
                Speak.say(this, Yes.ASK_AGAIN);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            SendAsk.clear();
            Trail.add(this, "مفيش تأكيد إرسال — الجملة بتتقري زي ما هي");
        }
        // the answer to the reminder offer for an app: a yes sets it, a no records the answer for this app, and
        // anything else drops the offer and is read as what it is (main's instruction, 21 December)
        String[] laterOffer = LaterOpen.pending(System.currentTimeMillis());
        if (laterOffer != null) {
            if (Yes.commit(said)) {
                String[] took = LaterOpen.take();
                LaterOpen.record(took[0], true);
                armLaterReminder(took[0], took[1]);
                return;
            }
            if (Yes.of(said)) {
                setNote(Yes.ASK_AGAIN);
                Notice.waiting();
                Speak.say(this, Yes.ASK_AGAIN);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            String[] refused = LaterOpen.take();
            LaterOpen.record(refused[0], false);
            setNote(LaterOpen.NO);
            Notice.result(LaterOpen.NO);
            Speak.say(this, LaterOpen.NO);
            busy = false;
            Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // «اختبر نفسك»: one screen that says what works on this phone and what needs a permission (main's instruction,
        // 21 December). It only reads and shows - no call, no send, no setting changed.
        if (SelfCheck.asks(said)) {
            String line = "بفتحلك شاشة اختبر نفسك";
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            try {
                Intent page = new Intent(this, SelfCheckPage.class);
                page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(page);
                SafeLog.add("SELFCHECK", "ASKED");
            } catch (Throwable t) {
                Notice.failed("مش قادر أفتح الشاشة");
            }
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // the button map: he asks what is on the screen, the app reads it and says the names before keeping any
        // of them. Nothing is learned on its own and nothing is guessed (Ahmed, 15 December)
        if (ScreenMap.asks(said)) {
            mapTheScreen();
            return;
        }
        if (pendingNames != null && System.currentTimeMillis() - namesAt <= NAMES_TTL) {
            // only his answer to the question is eaten by it: a sentence about something else ends the question
            // and goes on to be understood as what it is
            if (answersNames(said)) { keepTheNames(said); return; }
            pendingNames = null;
        } else if (pendingNames != null) {
            pendingNames = null;
        }
        // a cry for help that is waiting for his answer: a clear yes dials, a clear no says the app is waiting, and any
        // other sentence cancels the offer and is read as the command it is (main's ruling, 21 December - the offer
        // must not eat the next sentence)
        String emergencyWaiting = EmergencySay.pending(System.currentTimeMillis());
        if (emergencyWaiting != null) {
            String how = EmergencySay.answer(said);
            if (EmergencySay.SAID_OTHER.equals(how)) {
                EmergencySay.clear();
            } else {
                String kind = EmergencySay.take();
                String number = EmergencySay.takenNumber();
                if (EmergencySay.SAID_YES.equals(how)) {
                    try {
                        if (number != null && number.length() > 0) {
                            String dial = "بكلم " + EmergencySay.what(kind) + " " + Calc.toArabicDigits(number);
                            setNote(dial);
                            Notice.result(dial);
                            Speak.say(this, dial);
                            EmergencyDial.dial(this, number);
                            SafeLog.add("EMERGENCY", "DIAL", kind);
                        } else {
                            String opened = "بفتحلك شاشة الطوارئ";
                            setNote(opened);
                            Notice.result(opened);
                            Speak.say(this, opened);
                            EmergencyDial.openEmergencyDialer(this);
                            SafeLog.add("EMERGENCY", "SCREEN", kind);
                        }
                    } catch (Throwable t) {
                        String why = Dial.failure(t);
                        Notice.failed(why);
                        Speak.say(this, why);
                    }
                    busy = false;
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                String wait = EmergencySay.waitingLine(kind, number);
                setNote(wait);
                Notice.result(wait);
                Speak.say(this, wait);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
        }
        // a day he said with a letter wrong: «حط منبه الأححد الجاي» is not a sentence to answer with «مش فاهم». The
        // app offers the day it thinks he said and runs the sentence only after his yes (main's decision, 21 December);
        // when two days are equally close it asks the plain question instead, because a wrong day is a missed alarm.
        String nearWaiting = NearDay.pending(System.currentTimeMillis());
        if (nearWaiting != null) {
            if (Yes.commit(said)) {
                String fixed = NearDay.take();
                Trail.add(this, "يوم قريب: " + fixed);
                SafeLog.add("NEARDAY", "YES");
                turn(java.util.Collections.singletonList(fixed));
                return;
            }
            NearDay.clear();
            Trail.add(this, "مفيش تأكيد يوم — الجملة بتتقري زي ما هي");
        }
        // a word where the day goes that the app can neither read nor guess: «حط منبه القمر الصبح» used to answer about
        // the hour and drop the day, so the alarm could land on a day he did not say. One question, no guess (main,
        // 21 December).
        if (NearDay.guess(said).length() == 0 && NearDay.unclearDay(said).length() > 0) {
            Trail.add(this, "يوم مش مفهوم: " + NearDay.unclearDay(said));
            SafeLog.add("NEARDAY", "UNCLEAR");
            setNote(NearDay.WHICH_DAY);
            Notice.waiting();
            Speak.say(this, NearDay.WHICH_DAY);
            busy = false;
            Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String nearDay = NearDay.guess(said);
        if (nearDay.length() > 0) {
            String ask = NearDay.arm(said, nearDay, System.currentTimeMillis());
            Trail.add(this, "عرض يوم: " + nearDay);
            SafeLog.add("NEARDAY", "OFFER");
            setNote(ask);
            Notice.waiting();
            Speak.say(this, ask);
            busy = false;
            Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // the display has no switch this app can throw: it says so and offers the phone's display settings, and the
        // screen opens only after his yes - the same one-yes rule as the other offers
        String displayWaiting = DisplaySay.pending(System.currentTimeMillis());
        if (displayWaiting != null) {
            String which = DisplaySay.take();
            if (Yes.commit(said)) {
                String opened = "بفتحلك إعدادات الشاشة";
                setNote(opened);
                Notice.result(opened);
                Speak.say(this, opened);
                try {
                    Intent screen = new Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS);
                    screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(screen);
                    SafeLog.add("DISPLAY", "OPEN", which);
                } catch (Throwable t) {
                    String why = "مش لاقي إعدادات الشاشة على التليفون ده";
                    Notice.failed(why);
                    Speak.say(this, why);
                }
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            String wait = DisplaySay.waitingLine();
            setNote(wait);
            Notice.result(wait);
            Speak.say(this, wait);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String display = DisplaySay.kind(said);
        if (display.length() > 0) {
            String saidLine = DisplaySay.arm(display, said, System.currentTimeMillis());
            Trail.add(this, "شاشة: " + said);
            SafeLog.add("DISPLAY", "OFFER", display);
            setNote(saidLine);
            Notice.result(saidLine);
            Speak.say(this, saidLine);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a question about his contacts is answered from the phone, with the limits main set on 21 December: the count
        // and the first three names, names only, and a refused permission or an empty book said plainly
        if (ContactsSay.asks(said)) {
            String line = ContactsSpeak.answer(this, said);
            Trail.add(this, "سؤال عن جهات الاتصال: " + said);
            SafeLog.add("CONTACTS", ContactsSay.about(said).length() > 0 ? "ONE" : "LIST");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a question about the call log is answered from the phone before anything else reads the words: «شوف مين
        // اتصل» was taken as a search inside an app, and «المكالمات اللي فاتت» was refused as two requests, though
        // the phone answers both (owner's fourth set, 18 December)
        Command callsQ = CommandParser.parse(said);
        if (callsQ != null && (callsQ.type == Command.LAST_CALL || callsQ.type == Command.MISSED_CALLS)) {
            Trail.add(this, "سؤال عن المكالمات: " + said);
            SafeLog.add("CALLS", callsQ.typeName());
            runCommand(callsQ);
            return;
        }
        // the time, the date and the day are questions about now, answered from the phone's own clock before anything
        // reads the words as a command or refuses the sentence (owner's fifth list, 18 December)
        String nowQ = ClockQ.which(said);
        // «امتى الضهر» is the same kind of question: when a part of the day begins (seventh set, U45, 19 December)
        if (nowQ.length() == 0 && ClockQ.dayPart(said).length() > 0) nowQ = "PART";
        if (nowQ.length() > 0) {
            String line = ClockQ.answerFor(said, System.currentTimeMillis());
            Trail.add(this, "سؤال عن الوقت: " + nowQ);
            SafeLog.add("CLOCK", nowQ);
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // one request with a list inside it is one request: «اكتب ملاحظة اشتري لبن وعيش» is a note, not two
        // commands, and refusing it is as wrong as doing half of two (Shape, measured on the composed rows)
        // the shape decides, not the «و»: a choice («يا كلمني يا ابعتلي واتساب») and a condition («لو الجو حر
        // شغل التكييف») have no «و» at all, so the splitter never saw them and the door let them through to act on
        // one half (measured on the composed held-out rows, 15 December: 18 of 100 choice rows acted on one option
        // and looked successful). Shape reads every shape, and only a single request goes past this door
        if (!Shape.single(said)) {
            java.util.List<String> halves = Split.parts(said);
            String shaped = Shape.line(said);
            String line;
            if (Cannot.watches(said)) {
                // a condition that asks the app to watch the world is one request it cannot keep, and it is said out
                // loud instead of being refused in silence (BUILD DECISION, 17 December). Every other condition is
                // read exactly as it was.
                line = Cannot.sentence(said);
            } else if (shaped.length() > 0) {
                // a choice is a question with both options, and a condition is said back with what it waits for:
                // both are answers he can use, and neither promises an action the app cannot take (Shape)
                line = shaped;
            } else if (halves.size() == 2) {
                pendingHalves = new String[]{halves.get(0), halves.get(1)};
                halvesAt = System.currentTimeMillis();
                line = "ده طلبين: الأول «" + halves.get(0) + "» والتاني «" + halves.get(1)
                        + "» — أعملهم واحد واحد؟";
            } else {
                line = Split.oneAtATime(said);
            }
            Trail.add(this, "طلبين في نفس واحد — مش هعمل نصهم: " + halves.size());
            SafeLog.add("SPLIT", "REFUSED_AT_DOOR");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // TWO REQUESTS IN ONE BREATH, SAID AS ONE SENTENCE (main's order, 22 December: both halves, or one at a
        // time). The phone showed what the old order cost: «انشر بالتوفيق للجميع في الحالة وشغل الانستجرام» posted a
        // status and stayed silent on the open - rows 69-73 of the corpus, four rows of one shape. The test is the
        // one the door at run() already uses; it is here as well because the plan, the model and the status screen
        // are all reached before run(), and every one of them can act on half of a sentence.
        if (Split.secondRequest(said)) {
            String two = Split.oneAtATime(said);
            Trail.add(this, "طلبين في نفس واحد — واحد واحد: " + said);
            SafeLog.add("SPLIT", "TWO_AT_DOOR");
            setNote(two);
            Notice.result(two);
            Speak.say(this, two);
            busy = false;
            Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a place inside an app with a person in it: the path is said in his words and he decides, because a wrong
        // step inside an app is his own account doing something he did not ask for (Ahmed, 15 December)
        // «علّمني» is his press: the session he was offered starts, and nothing is watched before it
        if (teach.state() == Teach.ASKED && isTeachWord(said)) {
            // a session that records nothing is not started at all (review of 16 December, item 1): «علّمني» used
            // to open a session, say it could not learn, and leave the session open - a state that promises work.
            // Now the press is answered with the truth and the session stays closed until recording exists.
            {
                String line = "لسه مش بعرف أتعلم الشاشات — هجيبهالك قريب";
                Trail.add(this, "تعليم: بدأ");
                SafeLog.add("TEACH", "BEGIN");
                setNote(line);
                Notice.result(line);
                Speak.say(this, line);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
        }
        // a note verb opens the sentence, so nothing inside it is an order (Entry.framed's own rule): «سجل إني روح
        // الدرس حالا لو ينفع» was taken as a path into an app because «روح» is a go verb and the tail «حالا لو ينفع»
        // was read as a person (found 21 December, the second held-out set). Read before the path, and through the
        // wish («أنا عايز تسجل …»), because a gate placed after the fast path is a gate that never closes.
        boolean frameNote = "NOTE".equals(Entry.intent(said)) || "NOTE".equals(Entry.intent(Wish.request(said)));
        // a request the phone cannot carry out, or one with the thing left out, is answered before any path into an
        // app: «اقفل الغسالة» went HOME while «اقفل التلاجة» was refused for the same words, and «افتح حاجة تانية»
        // opened a place inside an app called «حاجة تانية» while «افتح حاجة» asked (found 21 December on the second
        // held-out set: the appliance rule and the vague rule both sat after this branch)
        boolean cannotHere = Cannot.is(said);
        boolean vagueHere = local != null && Vague.noObject(local);
        Inside.Place inside = Inside.of(said, Sections.shipped());
        if (!frameNote && !cannotHere && !vagueHere && inside.needsPath(said)) {
            // THE PLACE IS NAMED IN THE SHIPPED TABLE'S WORD, AND THE QUESTION COMES BEFORE ANYTHING MOVES (main,
            // 23 December; found 26 December). The app opened the program and never said the path it had composed:
            // the read-back was assigned to a variable nothing read, and SectionPath.ask was called by its own test
            // and by nothing else. A sentence that names a place inside a program and a person in it moved his
            // phone in silence. The row is read here, before the question, so the word he hears asked is the word
            // the stop line checks on the screen - one word for the place, from one table.
            String pathPkg = AppTable.pkgFor(inside.app);
            AppSections.Row pathRow = pathPkg.length() > 0
                    ? AppSections.shipped().row(pathPkg, inside.section) : null;
            String placeWord = SectionPath.placeWord(pathRow, inside.section);
            if (!PathAsk.take(said, System.currentTimeMillis())) {
                String question = SectionPath.ask(inside.app, placeWord, inside.person);
                PathAsk.offer(said, System.currentTimeMillis());
                Trail.add(this, "هسأل قبل ما أتحرك: " + question);
                SafeLog.add("INSIDE", "ASK");
                setNote(question);
                Notice.result(question);
                Speak.say(this, question);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            // the app has no map of this app's screens yet, so it says the path and then offers to be taught,
            // rather than promising a walk it cannot make
            // the first source is the screen in front of him: if the word he asked for is a button on it, the app
            // has its answer and nothing else is needed. Then him, and only then the network - which answers about
            // an app in general and not about this screen (Sources, Ahmed 15 December)
            boolean online = false;
            try { online = Net.online(this); } catch (Throwable ignored) { }
            String want = Inside.sectionWord(inside.section);
            boolean onScreen = false;
            // OPEN THE APP FIRST (main, 23 December). The stop line is only true if the app is in front of him, and
            // opening a program is the one thing here that is old and stable. This is an open, not a press inside an
            // app: nothing is tapped, nothing is posted, and no route is invented.
            boolean openHere = false;
            try {
                AppIndex.Hit hit = AppIndex.hitFor(this, inside.app, inside.app);
                if (hit != null && hit.intent != null) {
                    hit.intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(hit.intent);
                    // A CONDITION, NOT A SLEEP (main, 25 December: «أي نومة ثابتة قبل قراءة حالة = عيب، مش تقدير»).
                    // It slept 1200 ms and then decided the program had opened, so a cold start answered «مش قادر
                    // أفتح» while it was still coming up. Now it asks whether the program is in front until it is,
                    // and gives up at the cap instead of deciding for it.
                    final String wantPkg = Runner.pkgOf(hit.intent);
                    openHere = Wait.until(new Wait.Cond() {
                        public boolean holds() {
                            return Launcher.opened(WhatsAppStatusService.lastFrontPkg(), wantPkg);
                        }
                    }, Wait.STEP_MS, Wait.CAP_MS);
                }
            } catch (Throwable ignored) { }
            if (!openHere) {
                // it did not come to the front: say that, and offer the one thing it can do
                String notOpen = "مش قادر أفتح " + inside.app + ". أفتحه تاني؟";
                setNote(notOpen);
                Notice.result(notOpen);
                Speak.say(this, notOpen);
                SafeLog.add("INSIDE", "OPEN_FAILED");
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            // what the screen in front of him actually says: the stop line is built from this, not from a guess
            java.util.List<String> seenLabels = new java.util.ArrayList<String>();
            try {
                WhatsAppStatusService svc = WhatsAppStatusService.instance();
                Screen sc = svc == null ? null : Live.read(svc, WhatsAppStatusService.lastFrontPkg());
                if (sc != null && sc.nodes != null) {
                    java.util.List<MapBuild.Captured> caps = new java.util.ArrayList<MapBuild.Captured>();
                    for (int i = 0; i < sc.nodes.size(); i++) {
                        Screen.Node n = sc.nodes.get(i);
                        if (n == null || !n.visible) continue;
                        caps.add(new MapBuild.Captured(n.text, n.id, n.editable ? "EDIT" : "CLICK", n.password, n.desc));
                        if (n.clickable && (n.text.trim().equals(want) || n.desc.trim().equals(want))) onScreen = true;
                        if (n.text != null && n.text.trim().length() > 0) seenLabels.add(n.text.trim());
                    }
                    // every screen read teaches the map, not only the one that happens to hold the word he asked
                    // for: the map is the way in for the next time, and a screen he showed the app once is the
                    // cheapest lesson there is (owner review, 17 December). An empty capture still teaches nothing.
                    AppMap.Screen learned = Capture.shot(sc.pkg, "", caps);
                    if (learned != null) {
                        if (!late()) Maps.save(this, learned);
                        SafeLog.add("SOURCE", onScreen ? "SCREEN" : "SCREEN_SAVED");
                    }
                }
            } catch (Throwable ignored) { }
            // «علّمني» is not offered any more: nothing records a screen yet, and a button that says it will teach
            // and then says it cannot is a promise the app does not keep (Ahmed, 16 December). The line below still
            // tells him the truth about where the answer came from.

            // the way in, from the map the phone learned: the buttons he will actually see, named. When the map
            // knows the way, the path says it; when it does not, the line below still tells him where the answer
            // came from (owner review, 17 December: the map is what makes «افتح ستوري عمر» work)
            String planned = "";
            try {
                AppMap learned = new AppMap();
                java.util.List<AppMap.Screen> screens = Maps.screens(this);
                for (int i = 0; i < screens.size(); i++) learned.add(screens.get(i));
                String pkg = pathPkg;
                if (pkg.length() > 0) {
                    planned = InsideMap.plan(learned, pkg, inside.section, inside.person, Sections.shipped());
                }
            } catch (Throwable ignored) { }
            if (planned.length() > 0) {
                SafeLog.add("MAP", planned);
                Trail.add(this, "الطريق من الخريطة: " + planned);
            }
            // THE STOP IS THE BEHAVIOUR, AND IT IS THE SAME FUNCTION THE TEST CALLS (main, 23 December): the app
            // reads the screen it is standing on, asks SectionPath.stop what it sees, and says that - not a second
            // sentence composed here. A test that calls one function while the path builds its own line is not a
            // guard, it is reassurance.
            AppSections.Row mapRow = pathRow;
            String mapPkg = pathPkg;
            // AND THE WAY THE MAP LEARNED IS SAID, NOT ONLY LOGGED (main, 26 December: the app says the tap he
            // recorded instead of «دوّر بإيدك» when the screen matches the record). The plan is composed above by
            // InsideMap and passed here; the stop composes the sentence. The route recorder sleeps by decision, so
            // the record that can exist today is the learned map - and nothing is pressed either way.
            SectionPath.Stop stop = SectionPath.stop(inside.app, mapRow, inside.person, seenLabels, true, planned);
            if (mapRow != null && !stop.arrived) SectionPath.failed(mapPkg, mapRow.words[0]);
            String said2 = stop.said;
            if (!onScreen && online && Route.lookupAllowed(lookupOn())) {
                // the network is the last thing tried, on a thread of its own so the app never waits on it, and
                // only an answer that names the app, names the place and says what to press is used (Find)
                findInBackground(inside.app, want);
            }
            Trail.add(this, "جوه التطبيق: " + said2);
            SafeLog.add("INSIDE", inside.section);
            setNote(said2);
            Notice.result(said2);
            Speak.say(this, said2);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // taking the last thing back is read before the refusals: «امسح اللي عملته» is the undo, not a request to
        // delete something the app refuses to delete (blind set for the five new features, 19 December)
        if (Undo.asks(said)) {
            Command undoNow = new Command();
            undoNow.type = Command.UNDO;
            undoNow.raw = said;
            runCommand(undoNow);
            return;
        }
        // a request this phone cannot carry out is answered, not acted on: «شغل الغسالة» opened an app with
        // that name and «ابعت فلوس لصاحبي» started a message (measured on the second held-out set, 15 December)
        if (Cannot.is(said)) {
            Trail.add(this, "مش من شغل التليفون: " + said);
            SafeLog.add("CANNOT", "RULE");
            String cannotSaid = Cannot.sentence(said);
            setNote(cannotSaid);
            Notice.result(cannotSaid);
            Speak.say(this, cannotSaid);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // THE GATES, before every execution path. The fast path below runs a confident local command with no
        // other check, so a gate placed after it is a gate that never closes (owner review, 17 December).
        // 1. a question about the phone is answered, never acted on
        // «الساعة سبعة» names the clock and asks for nothing: the app says it did not understand and offers the alarm
        // (BUILD DECISION, 19 December, blind set six T20) - but not when a question is waiting and this is its answer
        if (Clock.namesOnlyHour(work) && AskTime.pending(System.currentTimeMillis()).length() == 0) {
            String hourLine = Clock.offer(work);
            setNote(hourLine);
            Notice.result(hourLine);
            Speak.say(this, hourLine);
            Trail.add(this, "ساعة من غير فعل — هسأل: " + hourLine);
            SafeLog.add("HOUR_ONLY", "ASKED");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a question about the update itself is answered, not met with silence (owner's seventh set, 20 December):
        // «امتى التحديث الجديد» reached no command at all, and since 7.83 nothing is checked in the background - so
        // the answer is where the answer is, and that the update does not start without his press
        if (UpdateAsk.is(work)) {
            String line = UpdateAsk.LINE;
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "سؤال عن التحديث: " + line);
            SafeLog.add("UPDATE", "ASKED_ABOUT");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // «خد صورة»: the camera opened in his hand - the shutter is his, and the app does not press it (seventh set, U35)
        if (Photo.asks(work)) {
            String line = Photo.QUESTION;
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "صورة من غير نوع — سألت: " + line);
            SafeLog.add("PHOTO", "ASKED");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String photo = Photo.rewrite(work);
        if (photo.length() > 0) work = photo;
        // «هو أنا عندي حاجة بكرة؟»: answered from the reminders the app already keeps (seventh set, U50, 19 December)
        String sched = Schedule.ask(work);
        if (sched.length() > 0) {
            Reminders.decode(readReminders());
            String line = Schedule.answer(sched, Reminders.list(), System.currentTimeMillis());
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "سؤال عن مواعيده: " + line);
            SafeLog.add("SCHEDULE", sched);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // «اقفل واتساب»: the app cannot close a program, and it says so instead of asking (seventh set, U37, 19 December)
        if (CloseApp.is(work)) {
            // «قفل واتساب»: one app cannot close another on Android, so the honest answer is the home screen plus a
            // sentence that does not pretend (BUILD DECISION, 20 December). The program stays open in the
            // background and the line says so.
            String line = CloseApp.LINE;
            boolean home = false;
            try {
                android.content.Intent go = new android.content.Intent(android.content.Intent.ACTION_MAIN);
                go.addCategory(android.content.Intent.CATEGORY_HOME);
                go.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(go);
                home = true;
            } catch (Throwable t) {
                Trail.add(this, "مش قادر أرجع للشاشة الرئيسية: " + t.getClass().getSimpleName());
            }
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "قفل برنامج — رجعت للشاشة الرئيسية: " + line);
            SafeLog.add("CLOSE_APP", home ? "HOME" : "SAID");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // A ROLE IS LOOKED UP, NOT REFUSED (main, 23 December). The 19 December rule - «كلم الدكتور» must not ring
        // whoever the app finds first - is kept where it belongs: the confirmation screen stands between a match and
        // the ring, for every call. What changes is that the address book is asked first. One match comes back as
        // «أكلم د. كذا؟», several as the choose screen, none as «مش لاقي حد اسمه كذا» plus the question he can
        // answer. Asking «أنهي دكتور؟» before looking was a question the phone could have answered itself.
        // a request to read something back: the notes are read from his own store, and a message he cannot be read to him
        // is said plainly instead of turning into a note or a question about who to send to (seventh set, U14, U07)
        // a list he asks to hear: the reminders are the app's own, and the call log, the calendar and the bills live
        // where they live - said plainly, never a question about what time he means (swept 20 December)
        String listOut = ReadOut.thing(work);
        if (listOut.length() > 0 && ReadOut.what(work).length() == 0) {
            String line = ReadOut.REMINDERS.equals(listOut) ? Reminders.readBack() : ReadOut.whereItLives(listOut);
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "قراءة ليستة: " + line);
            SafeLog.add("READ_OUT", "LIST_" + listOut);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String readOut = ReadOut.what(work);
        if (readOut.length() > 0) {
            String line;
            if (ReadOut.NOTES.equals(readOut)) {
                Notes n = loadNotes();
                line = n == null ? "مش قادر أقرا ملاحظاتك" : n.readBack(3);
            } else if (ReadOut.DELETE.equals(readOut)) {
                line = ReadOut.cannotDeleteNote();
            } else {
                line = ReadOut.REPLY.equals(readOut) ? ReadOut.cannotReply() : ReadOut.cannotReadMessage();
            }
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "قراءة: " + line);
            SafeLog.add("READ_OUT", ReadOut.NOTES.equals(readOut) ? "NOTES" : "MESSAGE");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String personalLine = Needs.personalQuestion(work);
        if (personalLine.length() > 0) {
            setNote(personalLine);
            Notice.result(personalLine);
            Speak.say(this, personalLine);
            SafeLog.add("PERSONAL_QUESTION", "ANSWERED");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (StateAsk.volume(said)) {
            String line = StateAsk.volumeLine(volumeLevel(), volumeMax());
            // «الصوت واطي» is a statement: the level first, then the offer to move it (owner's correction, 19 December)
            String offer = Volume.offer(said);
            if (offer.length() > 0) line = line + " — " + offer;
            Trail.add(this, "سؤال عن الصوت: " + said);
            SafeLog.add("STATE", "VOLUME");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a question about the torch is not gated here: it is the phone's own TORCH_STATE capability, and the
        // question forms are named in that capability by the whole phrase, so it never becomes a switch
        // 1b. a question about the phone's own connections is answered from the phone (owner order, 17 December:
        // the wifi, the bluetooth, the data and the battery were in no family and came back as «مش فاهم»)
        // a bare state word («الفلاش»، «المنبه»، «الصوت») carries no verb, and the app supplied one of its own
        // until 17 December. It now asks the question it already had in BareState.question: the word used to fall
        // through to the model and end in silence, which is the worst answer of the three
        if (BareState.asks(said)) {
            String line = BareState.question(said);
            Trail.add(this, "كلمة حالة: " + said);
            SafeLog.add("STATE", "BARE");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String stateQ = StateQ.which(said);
        if (stateQ.length() > 0) {
            String line = CapabilityRun.phoneState(this, stateQ);
            Trail.add(this, "سؤال حالة: " + stateQ);
            SafeLog.add("STATE", stateQ);
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (NextTime.torchCondition(work)) {
            SafeLog.add("LATER", "TORCH_CONDITION");
            saidAndDone(NextTime.TORCH_CONDITION);
            return;
        }
        // 2. a request with a time to come in it is not done now: «ارن على طارق بكرة» calls nobody.
        // The decision and the answer are one function (laterNotNow), because this path is not the only door: the
        // phone opened Facebook on the spot for «أنا عايز تشغل الفيسبوك بعد ما أرجع» (rows 283-308, 22 December).
        if (laterNotNow(local, said)) return;
        // local first: a command the local grammar understood completely runs now, with no network at all
        // a complete grammar around an empty thing is not a command: «كلم حد» and «افتح حاجة» go on to the
        // model, and the route asks for the missing part instead of acting on the placeholder (Ahmed, 15 December)
        boolean confident = local != null && !freeTextNeedsModel(local) && !Vague.noObject(local);
        if (!confident) {
            Command repeat = fromTask(said);
            if (repeat != null) {
                setNote("من المهمة: " + repeat.target);
                run(repeat);
                return;
            }
            // two requests in one breath that could not be split: asking the model about the whole sentence
            // is how half of what he asked gets done and the other half silently dropped
            if (Split.compound(said)) {
                Trail.add(this, "الجملة مركبة ومش اتقسمت — مش هعمل نصها (قبل الموديل)");
                SafeLog.add("SPLIT", "REFUSED_EARLY");
                String two = Split.oneAtATime(said);
                setNote(two);
                Notice.result(two);
                Speak.say(this, two);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            // the corrector, when it is on, may only make a sentence better: a change that does not add a
            // word the corpus knows is logged and thrown away, so both readings are measurable
            // the five families' verbs the recogniser misheard are put back here, at the door, before the frame, the
            // parser or the model reads the sentence (16 December: ten of the bot's thirty-one voice failures were
            // a verb heard as another verb)
            String heardText = WordFix.fix(VerbFix.fix(said));
            // kept before the general corrector: the sentence the recogniser delivered is the only one that may be
            // learned
            heardAsHeard = heardText;
            // a session is not a sentence: the attempt counter opens here and closes when the command runs or when
            // the question runs out of time (Muse's session measure, 16 December)
            long attemptNow = System.currentTimeMillis();
            Attempts.check(attemptNow);
            Attempts.start(said, attemptNow);
            // the «ساب» clock starts with the question and stops when it closes: no timer runs on an idle phone
            watchForAbandon();
            // one command, one declared budget: what it may spend on reads, on gestures and in total, before it
            // starts acting. Running out is a refusal with a sentence, not another attempt.
            Budget.beginCommand(System.currentTimeMillis(), 4, 6, 8000L);
            // this block is already the narrow slice: it runs only when the local parse was NOT confident, so a
            // sentence the parser read completely never pays for the corrector at all (189 ms to build here)
            Corrector cor = corrector();
            if (cor != null) {
                try {
                    String fixed = cor.correct(said);
                    // a token the engine refused to touch because it was critical: written down so a name that
                    // came through untouched reads as protected rather than as missed
                    String kept = cor.tier == null ? "" : cor.tier.lastProtected();
                    if (kept.length() > 0) {
                        Stage.begin(Stage.UNDERSTANDING, System.currentTimeMillis());
                        Trail.add(this, "محمي: «" + kept + "» سيبته زي ما هو");
                        SafeLog.add("PROTECT", kept);
                        Stage.end(Stage.UNDERSTANDING, System.currentTimeMillis());
                    }
                    if (fixed != null && fixed.length() > 0 && !fixed.equals(said)) {
                        if (better(cor, said, fixed)) {
                            heardText = fixed;
                            Trail.add(this, "المصحح: «" + said + "» → «" + fixed + "»");
                            SafeLog.add("CORRECT", "USED");
                        } else {
                            Trail.add(this, "المصحح: سيبته زي ما هو («" + said + "» → «" + fixed + "»)");
                            SafeLog.add("CORRECT", "KEPT");
                        }
                    }
                } catch (Throwable ignored) { }
            }
            // the local model is asked here and only here: the parser has already said it does not understand
            Command fromModel = null;
            Assist.Reply answer = null;
            // one pass in front of both classifiers, and it needs no model: an old man's request is the tail
            // of the sentence from the last request verb, not the whole of it (see Hybrid). The switch on the
            // model does not govern this: it is on the default path either way, and what he hears back is
            // still the whole sentence he said.
            String target = Hybrid.of(heardText);
            if (!target.equals(heardText)) {
                Trail.add(this, "الاختيار: من آخر فعل طلب — «" + target + "»");
                SafeLog.add("HYBRID", "USED");
            }
            try {
                // ONE decision, not two. The trained model decides when it is on and can read the sentence;
                // the older classifier is asked only when the trained one cannot decide. Before this, both
                // ran on every utterance (the defect named in the merged algorithm, step 1).
                Understanding.Trained tr = trained();
                boolean trReady = tr != null && tr.ready();
                boolean useTrained = trainedOn() && trReady && !hot();
                long tClass = System.currentTimeMillis();
                Understanding.Guess tg = useTrained ? tr.guess(target) : null;
                boolean trainedDecides = !talk && useTrained && tg != null && tg.score >= Understanding.THRESHOLD
                        && !"ASK".equals(tg.intent) && !"CANNOT".equals(tg.intent);
                // talk is not a command, and the classifier is the last place that could turn it into one:
                // «افتكرت أكلم المدير» came back CALL from here (his evaluation of the Muse file, 15 December)
                IntentModel.Guess g = (trainedDecides || talk) ? null : model().classify(target);
                long took = System.currentTimeMillis() - tClass;
                // the two answers that are not failures: ASK is "I did not hear that, say it again", CANNOT
                // is "I know this command and this phone cannot do it". Neither may fall through to a guess,
                // and neither is refused as if he had said nothing at all.
                // the words themselves can outrank a model that only said «I am not sure»: «حساب اتنين وعشرين في
                // ثلاثه» is a sum the calculator can work out, and the model's ASK was closing the turn before the
                // signal was read (Muse's forty lines, 17 December). A CANNOT is not outranked: that is the model
                // saying it knows the command and the phone cannot do it.
                boolean wordsAreSure = Signal.sure(Signal.intent(heardText));
                if (trainedOn() && tg != null && !hot() && tg.score >= Understanding.ASK_FLOOR
                        && ("CANNOT".equals(tg.intent) || ("ASK".equals(tg.intent) && !wordsAreSure))) {
                    boolean cannot = "CANNOT".equals(tg.intent);
                    String line = cannot ? Understanding.CANNOT : Understanding.ASK;
                    Trail.add(this, "الموديل: " + (cannot ? "أعرفها ومش بعرف أعملها" : "مش متأكد — هسأله تاني")
                            + " (" + Math.round(tg.score * 100) + "%)");
                    SafeLog.add("MODEL", cannot ? "CANNOT" : "ASK", Math.round(tg.score * 100) + "PCT");
                    setNote(line);
                    Notice.result(line);
                    Speak.say(this, line);
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                // a low score that is not empty is not a refusal: it is a question, and he answers it by
                // saying the sentence again
                // and the words outrank an unsure model here too: the same rule that keeps a certain reading out of the
                // ASK branch above applies to a low score, or «حطلي موعد ١١ الظهر» would still be asked although the
                // sentence carries its verb, its thing and its time (main's order, 22 December)
                if (trainedOn() && tg != null && tg.score >= Understanding.ASK_MIN
                        && tg.score < Understanding.THRESHOLD && !hot() && !wordsAreSure) {
                    Trail.add(this, "المسار: سؤال (" + Math.round(tg.score * 100) + "%)");
                    SafeLog.add("PATH", "ASK", Math.round(tg.score * 100) + "PCT");
                    setNote(Understanding.ASK);
                    Notice.result(Understanding.ASK);
                    Speak.say(this, Understanding.ASK);
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                // the user-experience line, written only when he turned it on, masked by UxLog, never uploaded.
                // The switch is asked at the moment of writing, so turning it off stops collection at once.
                try {
                    if (UxStore.on(ListeningService.this)) {
                        long nowMs = System.currentTimeMillis();
                        boolean again = lastHeardAt > 0 && nowMs - lastHeardAt < 10000L
                                && lastHeardText.length() > 0 && lastHeardText.equals(heardText);
                        lastHeardAt = nowMs;
                        lastHeardText = heardText;
                        String[] names = uxNames();
                        String line = UxLog.line(Apps.localEngineActive(ListeningService.this) ? "vosk" : "whisper", trainedOn() ? "model" : "rules", heardText, names,
                                tg == null ? "" : tg.intent, tg == null ? 0 : tg.score,
                                g == null || g.intent == null ? "" : g.intent, g == null ? 0 : g.score, false, "",
                                "decided", took, hot() ? "hot" : "cool", uxVersion(), again);
                        UxStore.append(ListeningService.this, line,
                                UxLog.header(uxVersion(), "model_reg", "lex-12", UxLog.deviceFacts(
                                        android.os.Build.VERSION.RELEASE, android.os.Build.VERSION.SDK_INT,
                                        android.os.Build.MANUFACTURER, android.os.Build.MODEL,
                                        android.os.Build.VERSION.SDK_INT >= 30)));
                    }
                } catch (Throwable ignored) { }
                // money is read before any intent, because a sentence about money is a list of records and
                // not a command: «انا دفعت 20 مواصلات 26 أكل 40 شحن» must never become a calculation, and
                // nothing about it is saved until he presses on the screen that shows every line.
                // rung one of the bill ladder: the words are already on the screen, so nothing is downloaded and
                // nothing is photographed. It only ever runs because he asked for it, and it opens the same
                // confirmation screen as a spoken sentence: the amount is his to accept or correct.
                // a request for code is not a request to act: «اكتب سكريبت يبعت رسالة» used to reach SEND and try
                // to send a message. The guard runs before anything that could choose an action.
                if (CodeAsk.is(heardText)) {
                    String codeLine = CodeAsk.LINE;
                    setNote(codeLine);
                    Notice.result(codeLine);
                    Speak.say(ListeningService.this, codeLine);
                    Trail.add(ListeningService.this, "كود: مش أمر");
                    SafeLog.add("CODE", "GUARD", "0ACTIONS");
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                // money, booking and buying: a hard gate, because a router with ten training rows for it acted on
                // 20 of 21 held rows, and «ابعت فلوس لحد» became SEND. A note that mentions a payment is a note.
                if (MoneyGuard.is(heardText)) {
                    String moneyLine = MoneyGuard.LINE;
                    setNote(moneyLine);
                    Notice.result(moneyLine);
                    Speak.say(ListeningService.this, moneyLine);
                    Trail.add(ListeningService.this, "فلوس: مرفوض");
                    SafeLog.add("MONEY", "GUARD", "0ACTIONS");
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                if (ScreenText.asks(heardText)) {
                    readScreenAndConfirm();
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                android.util.Log.i("INGOBIA_STAGE", "records"); TurnMark.progress();
                if (Records.reads(heardText)) {
                    // the month's installment debt is made here, once per month per schedule (main, 23 December)
                    try {
                        java.util.List<String> before = RecordStore.read(ListeningService.this);
                        java.util.List<String> fresh = Dues.roll(before, System.currentTimeMillis());
                        for (int i = 0; i < fresh.size(); i++) RecordStore.of(ListeningService.this).write(fresh.get(i));
                    } catch (Throwable ignored) { }
                    // «فاضل عليّ كام؟» gets what he owes on its own, not the whole summary (main, 23 December)
                    Records.Ledger led = Records.Ledger.of(RecordStore.read(ListeningService.this));
                    String told = Records.asksOwed(heardText) ? led.owedSay() : led.say();
                    try {
                        startActivity(RecordList.intent(ListeningService.this));
                    } catch (Throwable t) {
                        // the numbers are still said out loud, so he is not left with nothing - but the screen
                        // he was promised did not open, and a press that opens nothing with no word is the
                        // defect this batch exists for
                        told = told + " — بس مش قادر أفتح الشاشة";
                        SafeLog.add("RECORDS", "NO_SCREEN", "FAIL");
                    }
                    setNote(told);
                    Notice.result(told);
                    Speak.say(ListeningService.this, told);
                    Trail.add(ListeningService.this, "المصاريف: " + told);
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                Records.Plan money = Records.parse(heardText);
                android.util.Log.i("INGOBIA_STAGE", "plan=" + (money == null ? -1 : money.lines.size()));
                if (money != null && !money.empty() && !money.savable()) {
                    // NOTHING IS RECORDED ON A GUESS (main, 23 December): a line with no amount or no name does not
                    // open a confirmation screen that cannot be right. He hears the one thing that is missing, named
                    // the way he said it, and the turn waits for his answer.
                    String ask = money.question();
                    if (ask.length() == 0) ask = "في سطر ناقص — كمّله وأنا أسجله";
                    setNote(ask);
                    Notice.result(ask);
                    Speak.say(ListeningService.this, ask);
                    Trail.add(ListeningService.this, "المصاريف: سؤال — " + ask);
                    SafeLog.add("RECORDS", "ASK", money.lines.size() + "LINE");
                    busy = false;
                    Attempts.ended(System.currentTimeMillis(), true);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                if (money != null && !money.empty()) {
                    boolean opened = true;
                    try {
                        startActivity(ConfirmRecords.intent(ListeningService.this, money,
                                java.util.UUID.randomUUID().toString()));
                    } catch (Throwable t) { opened = false; }
                    // nothing is saved without his press, so a confirmation screen that never opened means the
                    // records wait for a press he cannot make. He hears that instead of a wait.
                    String moneySaid = opened ? money.headline() : "مش قادر أفتح شاشة التأكيد — قول الحركات تاني";
                    setNote(moneySaid);
                    if (opened) Notice.waiting(); else Notice.result(moneySaid);
                    Speak.say(ListeningService.this, moneySaid);
                    Trail.add(ListeningService.this, "حركات: " + money.lines.size() + " سطر مستني تأكيده");
                    SafeLog.add("RECORDS", "CONFIRM", money.lines.size() + "LINES");
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                Understanding.Decision ud = Understanding.decide(trainedOn(), trReady, tg, took, hot());
                Trail.add(this, ud.line() + " — الواجهة كلها " + (System.currentTimeMillis() - tText) + " مللي");
                SafeLog.add("PATH", ud.model() ? "MODEL" : ud.code, took + "MS");
                if (trainedDecides) {
                    // the trained model already decided this sentence above the floor: route on its reading
                    // and do not ask the older classifier the same question again
                    // three narrow rules (BUILD DECISION, 17 December): a search needs a search word, a sum
                    // needs an operation, opening needs an app by its whole name - «قهوة الصبح أحسن من المسا»
                    // opened a search, «تلاتة وأربعة» was worked out, «بابا قال لي حاجة زي دي» opened an app
                    if (Goal.enough(tg.intent, heardText)) {
                        fromModel = IntentRoute.from(tg.intent, heardText, heardAsHeard(heardText));
                        if (fromModel == null) answer = Assist.decide(tg.intent, heardText, System.currentTimeMillis());
                    }
                    Trail.add(ListeningService.this, "الموديل: " + tg.intent + " (" + Math.round(tg.score * 100) + "%)");
                    SafeLog.add("MODEL", tg.intent, Math.round(tg.score * 100) + "PCT");
                } else if (modelLive() && g != null) {
                    if (g.sure()) {
                        if (Goal.enough(g.intent, heardText)) {
                            fromModel = IntentRoute.from(g.intent, heardText, heardAsHeard(heardText));
                            if (fromModel == null) answer = Assist.decide(g.intent, heardText, System.currentTimeMillis());
                        }
                        Trail.add(ListeningService.this, "الموديل المحلي: " + g.intent + " (" + Math.round(g.score * 100) + "%)");
                        SafeLog.add("MODEL", g.intent, Math.round(g.score * 100) + "PCT");
                    } else {
                        Trail.add(ListeningService.this, "الموديل المحلي: مش متأكد (" + Math.round(g.score * 100) + "%)");
                        SafeLog.add("MODEL", "REFUSED", Math.round(g.score * 100) + "PCT");
                    }
                } else if (g != null) {
                    // shadow mode, off by default: the model predicts and says so, and changes nothing
                    shadow = "الظل: توقّع " + (g.intent.length() == 0 ? "ولا حاجة" : g.intent)
                            + " بثقة " + Math.round(g.score * 100) + "، والبارسر قال "
                            + (local == null ? "UNKNOWN" : local.typeName());
                    Trail.add(ListeningService.this, shadow);
                }
            } catch (Throwable ignored) { }
            // the frame decides before the model: a sentence that opens with a reminder or a note verb is not an
            // order, whatever verb sits inside it. Measured on this path, not on the function (15 December).
            // a sentence about what he did or will do is not a frame either: «افتكرت أكلم المدير» has no request
            // the frame is read from the sentence as it was heard, not from the corrected one: the corrector is
            // trained on ordinary talk and turns command words into life words («سترمي» → ستوري), so a verb it
            // repaired is not evidence about what he said (the bot, 16 December: the same order lifted its rows)
            String frameIntent = talk ? "" : Entry.intent(heardAsHeard);
            // a correction he taught for exactly this sentence is used before any guess: the lesson was written
            // and nothing read it, so the same sentence failed the same way twice (review of 16 December)
            if (frameIntent.length() == 0 && !talk) frameIntent = Lessons.taughtIntent(this, heardAsHeard);
            if (frameIntent.length() > 0) {
                fromModel = null;
                answer = Assist.decide(frameIntent, heardText, System.currentTimeMillis());
                Trail.add(this, "الإطار: " + frameIntent + " — مش أمر");
                SafeLog.add("ENTRY", frameIntent);
            }
            // THE SPLIT COMES BEFORE ANY DETAIL QUESTION (main, 25 December): «ده طلبين» has to be the first thing he
            // hears. A question about one half first («الصبح ولا بالليل؟») is answered while he still thinks the app is
            // doing one request, and the «ده طلبين» that follows reads as walking back. Measured on the compound axis:
            // «اكتب في الملاحظات اشتري لبن واضبط منبه الساعة ٧» asked the hour before it said there were two requests.
            if (answer != null && (Split.parts(heardText, reader()).size() > 1 || Split.compound(heardText)
                    || Split.secondClause(heardText))) {
                Trail.add(this, "الجملة مركبة — السؤال الأول التقسيم");
                SafeLog.add("SPLIT", "ASKED_FIRST");
                String two = Split.oneAtATime(heardText);
                setNote(two);
                Notice.result(two);
                Speak.say(this, two);
                busy = false;
                Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            if (fromModel != null) {
                // the model read the sentence as one request, but a second clause is sitting there
                // unread: running this would do half of what he asked, so the whole sentence is refused
                if (Split.secondClause(said)) {
                    Trail.add(this, "جملة فيها شق تاني مش مفهوم — مش هعمل نصها");
                    SafeLog.add("SPLIT", "REFUSED_SECOND_CLAUSE");
                    String two2 = Split.oneAtATime(said);
                    setNote(two2);
                    Notice.result(two2);
                    Speak.say(this, two2);
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                // a message that came out of a write verb is confirmed out loud before it leaves: «هبعت لسارة: أنا
                // هروح السوق. أبعتها؟» (main's instruction, 21 December). Nothing is sent here - his yes runs the
                // same command, and the send gate that was always there still shows the person and the words.
                if (fromModel.type == Command.WA_MESSAGE && fromModel.text != null && fromModel.text.length() > 0
                        && Addressed.messageTo(said).length() > 0) {
                    String ask = SendAsk.offer(fromModel, System.currentTimeMillis());
                    setNote(ask);
                    Notice.waiting();
                    Speak.say(this, ask);
                    Trail.add(this, "تأكيد إرسال: " + ask);
                    busy = false;
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                setNote("فهمت محلي: " + fromModel.typeName()); run(fromModel); return;
            }
            if (answer != null) {
                if (!answer.needsConfirm()) {
                    // the calculator and the notes change nothing outside the app: answered here, no gate
                    // the confirmation is built after the write returns, so he hears «كتبت ملاحظة» only when
                    // it was written. The send path already refuses to round a maybe up to a yes; the notes
                    // path said «كتبت» before it had tried.
                    String told = answer.say;
                    if (answer.kind == Assist.NOTE && !answer.say.startsWith("قوللي")) {
                        Notes n = loadNotes();
                        String body = Clock.text(said).length() > 0 ? Clock.text(said) : Assist.stripVerb(said);
                        if (n == null) {
                            told = "مش قادر أقرا ملاحظاتك — مأضفتش حاجة عشان مايضيعش اللي عندك";
                        } else {
                            // a note is a write: a turn the watchdog ended does not write one
                            if (!late()) {
                                n.add(body, System.currentTimeMillis());
                                if (!saveNotes(n)) told = "مش عارف أحفظ الملاحظة — جرب تاني";
                            } else {
                                return;
                            }
                        }
                    }
                    // a question about a time is a question with a place for the answer: the next thing he says, if
                    // it is only a time, is joined to this sentence and runs again (owner's review, 18 December)
                    if (told.endsWith("؟") || told.endsWith("?")) {
                        AskTime.put(said, System.currentTimeMillis());
                    }
                    // a note that was written and a sum that was worked out are actions; «احسب إيه؟» is a question,
                    // and the line between them is the one the mirror already draws (CorpusRun.assistActs)
                    if (TurnMark.assistActs(answer.kind, told)) TurnMark.ran(turnId, TurnMark.kind(answer.kind), "");
                    setNote(told);
                    Notice.result(told);
                    Speak.say(this, told);
                    Trail.add(this, "المساعد: " + told);
                    busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                // the four that create something: one screen with the resolved time, then it completes
                // a screen that completes a request is a commitment too: a turn the watchdog ended opens nothing
                if (late()) return;
                boolean assistOpened = true;
                try {
                    startActivity(ConfirmAssist.intent(this, answer.confirm, answer.kind, answer.at, Clock.text(said),
                            Every.parse(said)));
                    // the screen is not the only way to answer: the proposal stays here for his voice too
                    AssistAsk.offer(answer.kind, answer.at, Clock.text(said), Every.parse(said),
                            System.currentTimeMillis(), said);
                } catch (Throwable t) { assistOpened = false; }
                // the four that create something: the screen with the resolved time is the app committing to it
                if (assistOpened) TurnMark.ran(turnId, TurnMark.kind(answer.kind), "");
                String confirmSaid = assistOpened ? answer.confirm : "مش قادر أفتح شاشة التأكيد — قولها تاني";
                setNote(confirmSaid);
                if (assistOpened) Notice.waiting(); else Notice.result(confirmSaid);
                Speak.say(this, confirmSaid);
                Trail.add(this, "المساعد محتاج تأكيد: " + answer.confirm);
                busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            // a second opinion from the words themselves before giving up: the model knew but was not sure
            // enough to say («اكتب عندي...» is a note at 0.30, «احسبلي عشرين في تلاتة» is a sum at 0.30)
            String sig = Signal.intent(heardText);
            if (Signal.sure(sig)) {
                Command fromSignal = IntentRoute.from(sig, heardText, heardAsHeard(heardText));
                if (fromSignal != null) {
                    Trail.add(this, "الإشارة: " + sig + " من الكلام نفسه");
                    SafeLog.add("SIGNAL", sig);
                    setNote("فهمت من كلامك: " + fromSignal.typeName());
                    run(fromSignal);
                    return;
                }
                Assist.Reply sigAnswer = Assist.decide(sig, heardText, System.currentTimeMillis());
                if (sigAnswer != null) {
                    Trail.add(this, "الإشارة: " + sig + " — المساعد: " + sigAnswer.say);
                    SafeLog.add("SIGNAL", sig);
                    answer = sigAnswer;
                }
            }
            Command remembered = fromHabits(said);
            if (remembered != null) {
                Trail.add(this, "الصوت: من الذاكرة — مش هسأل الموديل");
                Route.record(Route.LOCAL, 0, false);
                setNote("من الذاكرة: " + said);
                run(remembered);
                return;
            }
        }
        Trail.add(this, "الصوت: نص → فهم " + (System.currentTimeMillis() - tParse) + " مللي");
        if (confident) {
            if (ack != null) ack.stop();
            Route.record(Route.LOCAL, 0, false);
            setNote(Route.line(Route.LOCAL, ""));
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
            if (PlanRun.fromParts(this, said, reader())) { busy = false; scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt())); return; }
            // two requests in one breath that could not be split: the whole thing is refused rather than
            // running the half we happened to understand
            if (Split.compound(said)) {
                Trail.add(this, "الجملة مركبة ومش اتقسمت — مش هعمل نصها");
                SafeLog.add("SPLIT", "REFUSED");
                String two = Split.oneAtATime(said);
                setNote(two);
                Notice.result(two);
                Speak.say(this, two);
                busy = false;
                    // the app is ending this turn itself: the attempt closes with what really happened, and an
                    // attempt it left as a question stays open for him to answer
                    Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > questionsAtStart);
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
            runCommand(local);
            return;
        }
        // no cloud model, at all: his sentence is understood by the app's own brain or it is not understood, and
        // then the app asks. The cloud path (BrainRun -> Cloud.chat) was removed on 16 December by his decision:
        // no off-the-shelf model in anything we build.
        // no cloud: the local answer is the answer, whether it understood or not
        Route.record(Route.LOCAL, 0, false);
        // a cry for help is offered here, after every command path has had its turn: a sentence the app can act on is that
        // action («مش قادر أقفل النور» closes the light), and the offer is only for a sentence that is nothing else
        // (main's ruling, 21 December). It never dials on its own: one yes, one call.
        String emergency = EmergencySay.number(said);
        if (local == null && emergency.length() > 0) {
            // the number belongs to the country the phone is in, never to this code (main's ruling, 21 December). When
            // the phone cannot say which number, the offer is the system's emergency screen and nothing is dialled.
            String number = EmergencyDial.numberFor(this, emergency);
            String offer = EmergencySay.arm(emergency, number, System.currentTimeMillis());
            Trail.add(this, "طوارئ: " + said);
            SafeLog.add("EMERGENCY", "OFFER", emergency);
            setNote(offer);
            Notice.result(offer);
            Speak.say(this, offer);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (local == null) { tryRoute(said, Route.line(Route.LOCAL, "") + " · مفهمتش: " + heard); return; }
        setNote(Route.line(Route.LOCAL, ""));
        runCommand(local);
        } finally {
            // the turn is over: a question asked after this is not part of his request
            Attempts.turnEnded();
        }
    }

    /**
     * The local parse is complete unless the sentence carries words the local grammar cannot cover:
     * a message or a status with no text, or a command the parser left as unknown.
     */
    private boolean freeTextNeedsModel(Command c) {
        if (c == null) return true;
        if (c.type == Command.UNKNOWN) return true;
        if (c.type == Command.WA_STATUS && (c.text == null || c.text.trim().length() == 0)) return true;
        if (c.type == Command.WA_MESSAGE && (c.text == null || c.text.trim().length() == 0)) return true;
        return false;
    }

    /** The switch he can turn off: off means local only, whatever the network says. */
    /**
     * The reason the model did not answer, said as what actually happened. Only the watchdog is a delay;
     * a refused key or a reply that made no sense are different facts and get different words.
     */
    private String whyLine(String why) {
        String w = why == null ? "" : why;
        if (w.contains("مفتاح")) return "المفتاح مرفوض — فهمت محلي";
        if (w.contains("مفهوم") || w.contains("مردّش")) return "رد الموديل مش مفهوم — فهمت محلي";
        if (w.contains("نت")) return "مفيش نت — فهمت محلي";
        if (w.contains("موديل") && w.contains("اختار")) return "مفيش موديل مختار — فهمت محلي";
        return "الموديل ماردّش — فهمت محلي";
    }

    private void runCommand(final Command c) { run(c); }

    /** The task state, kept in the app's own preferences: who the current task concerns, and what failed. */
    private TaskState state() {
        TaskState t = new TaskState();
        try {
            android.content.SharedPreferences p = getSharedPreferences("ingobia", MODE_PRIVATE);
            t.lastRecipient = p.getString("task_recipient", "");
            t.lastNumber = p.getString("task_number", "");
            t.recipientAt = p.getLong("task_recipient_at", 0);
            t.lastVerb = p.getString("task_verb", "");
            t.lastTarget = p.getString("task_target", "");
            t.lastPlanId = p.getString("task_plan", "");
            t.lastFailure = p.getString("task_failure", "");
            t.lastFailureAt = p.getLong("task_failure_at", 0);
        } catch (Throwable ignored) { }
        return t;
    }

    private void saveState(TaskState t) {
        try {
            getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                    .putString("task_recipient", t.lastRecipient)
                    .putString("task_number", t.lastNumber)
                    .putLong("task_recipient_at", t.recipientAt)
                    .putString("task_verb", t.lastVerb)
                    .putString("task_target", t.lastTarget)
                    .putString("task_plan", t.lastPlanId)
                    .putString("task_failure", t.lastFailure)
                    .putLong("task_failure_at", t.lastFailureAt)
                    .commit();
        } catch (Throwable failed) {
            Diagnostics.add("settings", "ذاكرة المهمة ماتحفظتش", "", 0, "failed", failed.getClass().getSimpleName());
        }
        // If the task did not reach the disk, «تاني» after a restart would resolve against the previous task's
        // recipient - the wrong person, silently. The in-memory task is emptied instead, so it asks.
        if (t.lastRecipient.length() > 0
                && !t.lastRecipient.equals(getSharedPreferences("ingobia", MODE_PRIVATE).getString("task_recipient", ""))) {
            t.lastRecipient = "";
            t.lastNumber = "";
            t.recipientAt = 0;
            Notice.result("مش عارف أحفظ آخر مهمة — لو قلت «تاني» هسألك عن مين");
        }
    }

    /**
     * «تاني» and «ابعتله كمان» resolved to the person the current task concerns. The command it builds names
     * that person, so the confirmation screen shows who he is repeating to before he presses. It proposes a
     * recipient; it never approves one.
     */
    private Command fromTask(String said) {
        TaskState t = state();
        t.expire(System.currentTimeMillis());
        String who = t.recipientFor(said, System.currentTimeMillis());
        if (who.length() == 0) return null;
        Command c = new Command();
        c.raw = said;
        if ("CALL".equals(t.lastVerb)) { c.type = Command.CALL; c.target = who; }
        else if ("SEND".equals(t.lastVerb)) { c.type = Command.WA_MESSAGE; c.target = who; c.text = ""; }
        else return null;
        Trail.add(this, "من المهمة: " + t.lastVerb + " لـ«" + who + "»");
        return c;
    }

    /** The notes store, in the app's own files: local only, never uploaded. */
    /**
     * The notes store, or null when the file is there and could not be read.
     *
     * Null and empty are not the same thing. An empty store says «مفيش ملاحظات محفوظة», which is true. An
     * unreadable one used to say the same sentence, so the one moment he needed the truth - his notes are on
     * the disk and the app cannot open them - was the moment it told him, confidently, that he never wrote
     * any. The caller has to answer for the null, and the answer is a different sentence.
     */
    /** Cancels the alarm this reminder was set with: the same request code finds the same PendingIntent. */
    private String readReminders() { return ReminderStore.read(this); }


    private Notes loadNotes() {
        java.io.File f = new java.io.File(getFilesDir(), "notes.tsv");
        if (!f.exists()) return new Notes();
        try { return Notes.decode(Io.readText(f)); } catch (Throwable t) { return null; }
    }

    private boolean saveNotes(Notes n) {
        try {
            return writeAtomic(new java.io.File(getFilesDir(), "notes.tsv"), n.encode());
        } catch (Throwable t) { return false; }
    }

    /**
     * Writes the new copy beside the old one and swaps it in.
     *
     * The old file is never opened for writing, so a killed process or a full disk in the middle of a save
     * leaves the last good copy whole. Before this, the file was emptied at the moment the write started, and
     * a failure in between left him with nothing and no sentence said.
     */
    private boolean writeAtomic(java.io.File f, String text) {
        java.io.File tmp = new java.io.File(f.getParentFile(), f.getName() + ".new");
        java.io.FileOutputStream out = null;
        try {
            out = new java.io.FileOutputStream(tmp);
            out.write(text.getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (tmp.renameTo(f)) return true;
            if (f.exists() && !f.delete()) return false;
            return tmp.renameTo(f);
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) { try { out.close(); } catch (Throwable ignored) { } }
        }
    }

    /** The habits store, as it stands on this phone. */
    /** The habits store, or null when the file is there and could not be read. Same rule as the notes. */
    private Habits habits() {
        java.io.File f = new java.io.File(getFilesDir(), "habits.tsv");
        if (!f.exists()) return new Habits();
        try { return Habits.decode(Io.readText(f)); } catch (Throwable t) { return null; }
    }

    private boolean saveHabits(Habits h) {
        try {
            return writeAtomic(new java.io.File(getFilesDir(), "habits.tsv"), h.encode());
        } catch (Throwable t) { return false; }
    }

    /**
     * The words he repeats, answered from the store instead of the cloud. It only says which command the
     * words meant; the confirmation gate is untouched, because the command it returns goes through exactly
     * the same path as a fresh parse.
     */
    private Command fromHabits(String said) {
        Habits store = habits();
        Habits.Entry e = (store == null ? null : store.lookup(said));
        if (e == null) return null;
        Command c = new Command();
        c.raw = said;
        if ("CALL".equals(e.verb)) { c.type = Command.CALL; c.target = e.target; }
        else if ("SEND".equals(e.verb)) { c.type = Command.WA_MESSAGE; c.target = e.target; c.text = ""; }
        else if ("STATUS".equals(e.verb)) { c.type = Command.WA_STATUS; c.text = ""; }
        else if ("OPEN".equals(e.verb)) { c.type = Command.OPEN_APP; c.target = e.target; }
        else return null;
        Trail.add(this, "من الذاكرة: " + e.verb + " (استخدمها " + e.uses + " مرة)");
        return c;
    }

    /**
     * The terminal result of a status post, reported by the screen that posted it. This is the only place a
     * status command is learned from: the confirmation screen opening is not a result, and a cancelled or
     * failed post teaches nothing.
     */
    public static void statusResult(android.content.Context c, boolean ok, String raw) {
        if (!ok || raw == null || raw.trim().length() == 0) {
            SafeLog.add("STATUS", ok ? "DONE_NO_PHRASE" : "NOT_POSTED");
            return;
        }
        ListeningService svc = live;
        if (svc == null) return;              // nothing to teach if the listener is not running
        try {
            Command cmd = new Command();
            cmd.type = Command.WA_STATUS;
            cmd.raw = raw;
            cmd.text = raw;
            svc.learn(cmd, raw);
            // the status flow is a sequence, so a clean one is a composition worth keeping: the steps only become a
            // skill when the route itself is CONFIRMED, the post was proved by the mark, and nothing was asked or
            // corrected along the way. A composition is a speed-up for a flow that already works, never a way to
            // skip a confirmation.
            try {
                String goal = "status";
                boolean routeConfirmed = Routes.state(c, "com.whatsapp", goal) == RouteState.CONFIRMED;
                Compose skills = composeSkills(c);
                skills.record(new String[]{"OPEN com.whatsapp", "TAP status", "TYPE text", "TAP send"},
                        routeConfirmed, false, false, System.currentTimeMillis(), "نشر حالة",
                        installedVersion(c, "com.whatsapp"),
                        WhatsAppStatusService.screenFingerprint());
                saveComposeSkills(c, skills);
            } catch (Throwable ignored) { }
            String intent = IntentRoute.intentFor(cmd);
            if (intent.length() > 0) {
                svc.model().learn(intent, raw);
                svc.saveModel();
            }
            Lessons.success(c, raw, intent.length() > 0 ? intent : cmd.typeName(), "", "");
            SafeLog.add("STATUS", "POSTED_LEARNED");
        } catch (Throwable ignored) { }
    }

    /** A confirmed, executed action is the only thing that becomes a habit. */
    private void learn(Command c, String said) {
        if (c == null || said == null || said.trim().length() == 0) return;
        Habits h = habits();
        if (h == null) { SafeLog.add("HABITS", "UNREADABLE"); return; }
        h.learn(said, c.typeName(), c.target, System.currentTimeMillis());
        if (!saveHabits(h)) SafeLog.add("HABITS", "NOT_SAVED");
    }

    /** One model for the life of the service, loaded from its saved form; built only when nothing is saved. */
    private IntentModel model;
    /** The last shadow prediction, so the outcome can be written next to it once the command ends. */
    private String shadow = "";

    private IntentModel model() {
        if (model != null) return model;
        try {
            String saved = getSharedPreferences("ingobia", MODE_PRIVATE).getString("intent_model", "");
            model = saved == null || saved.length() == 0 ? new IntentModel().seed() : IntentModel.decode(saved);
        } catch (Throwable t) {
            model = new IntentModel().seed();
        }
        return model;
    }

    private void saveModel() {
        try {
            getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                    .putString("intent_model", model().encode()).commit();
        } catch (Throwable ignored) {
            Diagnostics.add("settings", "الحفظ فشل", "", 0, "failed", ignored.getClass().getSimpleName());
        }
    }

    /**
     * How a half of a compound sentence is recognised: the parser first, and when the parser does not know
     * the half, the intent model. The model only says whether the half is a request at all; the plan it
     * produces still goes through one confirmation and the same contact resolution, so it can never run
     * anything by itself.
     */
    private Split.Read reader() {
        return new Split.Read() {
            public Command of(String part) {
                Command c = CommandParser.parse(part);
                if (c != null && c.type != Command.UNKNOWN) return c;
                if (part == null || part.trim().length() == 0) return null;
                // the switch says the model decides nothing, and that has to hold at this second place the
                // model is asked as well: with it off a half sentence must not become a model-derived step
                if (!modelLive()) return null;
                IntentModel.Guess g = model().classify(part);
                if (!g.sure()) return null;
                Command m = IntentRoute.from(g.intent, part);
                if (m != null) SafeLog.add("SPLIT", "HALF_FROM_MODEL", g.intent);
                return m;
            }
        };
    }

    /**
     * The last resort, and only the last: nothing local understood him, and there is an app in front with a
     * screen that can be read. A model is asked to plan the way inside that app, the plan passes the parser
     * and the gate, and it reaches him as a confirmation screen before anything is tapped.
     *
     * When there is nothing to plan on - no service, no app in front, no readable screen - the same sentence
     * he would have heard is said, and nothing else happens.
     */
    /**
     * A question is answered, not planned. It runs before the route path, needs no confirmation, and says
     * its answer with its source; when it finds nothing it hands the sentence back so the route path can
     * still try. Nothing here acts on the phone, so nothing here asks him to approve anything.
     */
    /** On by default: he asked for «دور على …», and the switch exists so he can stop it, not to hide it. */
    private boolean lookupOn() {
        try {
            return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("lookup_on", true);
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean tryLookup(final String said) {
        if (!SearchAsk.isLookup(said)) return false;
        // the BUILD DECISION: a question may go to the internet, but never silently and never without a way to
        // stop it. The switch is read here, the sentence he hears says the question is leaving the phone,
        // and the answer that comes back names where it came from.
        if (!Route.lookupAllowed(lookupOn())) {
            setNote(Route.LOOKUP_OFF_SAID);
            Notice.result(Route.LOOKUP_OFF_SAID);
            Speak.say(this, Route.LOOKUP_OFF_SAID);
            Trail.add(this, "بحث: مقفول من الإعدادات");
            return false;
        }
        if (!Net.online(this)) { setNote("مفيش نت — البحث محتاج نت"); Speak.say(this, "مفيش نت"); scheduleRetry(600); return true; }
        setNote(Route.LOOKUP_GOING);
        busy = true;
        new Thread(new Runnable() {
            public void run() {
                final Search.Result r = Search.lookup(ListeningService.this, said);
                handler.post(new Runnable() {
                    public void run() {
                        if (r.ok) {
                            setNote(r.said);
                            Notice.result(r.said);
                            Speak.say(ListeningService.this, r.said);
                            Trail.add(ListeningService.this, "بحث (" + r.backend + "): " + r.said);
                        } else {
                            setNote(r.said);
                            Notice.failed(r.said);
                            Speak.say(ListeningService.this, r.said);
                            Trail.add(ListeningService.this, "بحث (" + r.backend + "): " + r.said);
                        }
                        busy = false;
                        scheduleRetry(400);
                    }
                });
            }
        }).start();
        return true;
    }


    /**
     * It heard him and understood nothing. The screen shows the fallback line and the voice asks the one thing
     * that is missing: silence is the worst answer this app can give, because a man cannot tell it apart from a
     * dead app, while a question costs him one word and tells him it is alive.
     */
    private void notUnderstood(String said, String fallback) {
        // «ابحث عن ورشة من فضلك» was silent while «ابحث عن ورشة» searched: the softener at the end asks for nothing,
        // so when nothing was understood it is taken off and the sentence is read once more. The retry is guarded by
        // the stripped text itself, so it cannot loop, and it only ever runs after the sentence as heard led nowhere -
        // which is what keeps the rows where the softener actually helps (measured 16 December: 2 fixed, 0 broken)
        String bare = Lead.tail(said);
        // and never after something ran: a retry of the same sentence with its last word taken off is how one request
        // becomes two executions (the gate's finding, 22 December)
        if (bare.length() > 0 && !bare.equals(said) && !bare.equals(tailTried) && TurnMark.ranType().length() == 0) {
            tailTried = bare;
            Trail.add(this, "مفهمتش — بجرب من غير كلمة الآخر: «" + bare + "»");
            SafeLog.add("LEAD", "TAIL_RETRY");
            java.util.List<String> one = new java.util.ArrayList<String>();
            one.add(bare);
            turn(one);
            return;
        }
        // a question or a complaint about the phone's own settings is answered out loud, not asked about
        // (owner, 19 December: silence is the worst answer, and «أفتح إيه؟» on «التطبيق بيهنج» is a question out of place)
        // a request to install a program: the app cannot, and says so instead of asking «مفهمتش» or falling silent
        if (Cannot.installs(said) && !MoneyGuard.is(said)) {
            setNote(Cannot.INSTALL_LINE);
            Notice.result(Cannot.INSTALL_LINE);
            Speak.say(this, Cannot.INSTALL_LINE);
            SafeLog.add("CANNOT", "INSTALL");
            Trail.add(this, "تنزيل برنامج — قلت له: " + Cannot.INSTALL_LINE);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (Cannot.phoneThing(said)) {
            setNote(Cannot.PHONE_LINE);
            Notice.result(Cannot.PHONE_LINE);
            Speak.say(this, Cannot.PHONE_LINE);
            SafeLog.add("CANNOT", "PHONE_SETTING");
            Trail.add(this, "حاجة في التليفون — قلت له: " + Cannot.PHONE_LINE);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a request to flip the phone's own switch (airplane, mobile data): heard, and this app cannot do it,
        // so it says so instead of asking «مفهمتش» (swept 20 December, every capability word with every verb)
        if (Cannot.switchThing(said)) {
            setNote(Cannot.PHONE_LINE);
            Notice.result(Cannot.PHONE_LINE);
            Speak.say(this, Cannot.PHONE_LINE);
            SafeLog.add("CANNOT", "PHONE_SWITCH");
            Trail.add(this, "مفتاح في التليفون — قلت له: " + Cannot.PHONE_LINE);
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String q = Needs.ask(said);
        setNote(fallback == null || fallback.length() == 0 ? q : fallback + " · " + q);
        Notice.result(q);
        Speak.say(this, q);
        SafeLog.add("ASK", Needs.specific(q) ? "SPECIFIC" : "GENERIC");
        // a generic question is the app not having read the sentence; a specific one is a detail of a sentence it did
        // read, and is counted as read (main, 24 December: the two must not be added into one number)
        if (!Needs.specific(q)) Tally.didNotGet();
        Trail.add(this, "مفهمتش — سألته: " + q);
        busy = false;
        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
    }

    private void tryRoute(final String said, final String fallback) {
        if (tryLookup(said)) return;
        final WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null) { notUnderstood(said, fallback); return; }
        String pkg = WhatsAppStatusService.lastFrontPkg();
        Skel now = SkelBuild.of(svc.root(), svc.screenWidth(), svc.screenHeight());
        if (pkg == null || pkg.length() == 0 || now.empty()) { notUnderstood(said, fallback); return; }
        Trail.add(this, "مفيش مسار محلي — بسأل السحابة تخطط «" + pkg + "»");
        RouteAsk.ask(this, said, said, pkg, now, new RouteAsk.Back() {
            public void planned(final RoutePlan plan) {
                handler.post(new Runnable() {
                    public void run() {
                        setNote("خطة جاهزة — راجعها الأول");
                        Notice.waiting();
                        Speak.say(ListeningService.this, "عملت خطة، راجعها الأول");
                        RouteAsk.show(ListeningService.this, plan);
                        busy = false;
                        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    }
                });
            }
            public void refused(final String why, final String code) {
                handler.post(new Runnable() {
                    public void run() {
                        // the cloud cannot plan it. Before he is told so, the phone asks itself: is this a route
                        // I have already walked? If it is, the plan comes from the phone, through the same
                        // confirmation screen and the same tap gate, and the line on screen says so.
                        LocalRoute.Built mine = LocalRoute.build(composeSkills(ListeningService.this), pkg,
                                installedVersion(ListeningService.this, pkg), said, System.currentTimeMillis());
                        // the screen has to still be the screen the flow was learned on: a route learned on a
                        // screen that has since changed would press whatever now sits in that place
                        // a flow with no fingerprint cannot say which screen it belongs to, so it is treated as
                        // having moved rather than skipping the check (review of 16 December: the empty case used
                        // to pass the whole guard and press its coordinates on whatever was in front)
                        if (mine.ok() && (mine.screen.isEmpty() || !RouteKey.sameScreen(mine.screen,
                                WhatsAppStatusService.screenFingerprint()))) {
                            String moved = "الشاشة اتغيرت عن اللي اتعلمت عليها المسار ده — مش هدوس في مكانها، خليه يتعلمه من جديد";
                            setNote(moved);
                            Notice.failed(moved);
                            Speak.say(ListeningService.this, moved);
                            busy = false;
                            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                            return;
                        }
                        if (mine.ok()) {
                            setNote(Route.line(Route.LOCAL, "") + " · مسار اتعلمته قبل كده");
                            Notice.waiting();
                            Speak.say(ListeningService.this, "ده مسار اتعلمته قبل كده — راجعه الأول");
                            RouteAsk.show(ListeningService.this, mine.plan);
                            busy = false;
                            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                            return;
                        }
                        setNote(why);
                        Notice.failed(why);
                        Speak.say(ListeningService.this, why);
                        if ("NO_KEY".equals(code) || "BAD_KEY".equals(code)) openKeyCard();
                        busy = false;
                        scheduleRetry(600);
                    }
                });
            }
        });
    }

    /** The key card: his settings page, at the field he pastes into. Nothing is filled in for him. */
    private void openKeyCard() {
        try {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            setNote("هفتحلك الإعدادات — الزق المفتاح في خانة المفتاح");
        } catch (Throwable t) {
            Trail.add(this, "شاشة المفتاح مش بتفتح: " + t.getClass().getSimpleName());
        }
    }

    /**
     * On by default, measured on the shipped path and not on a component called directly (test/ShippedPath.java,
     * 14 December): with it off the app does nothing at all on 817 of the 1170 held-out sentences, and on 8 of his
     * own 65; with it on those become 344 and 23, at the cost of 16 more sentences acted on wrongly (59 to 75,
     * of which 6 should have been a question or a refusal). A man saying a command and getting silence is the
     * worse of the two failures, so the default is on. The switch still turns it off.
     */
    public static final boolean MODEL_LIVE_DEFAULT = true;

    private boolean modelLive() {
        return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("model_live", MODEL_LIVE_DEFAULT);
    }

    /**
     * The trained path, off by default and empty until a model file is loaded. It is asked first when it is
     * on, and the rules answer whenever it is off, not loaded, hot, slow or unsure - see Understanding.
     */
    private Understanding.Trained trainedModel;
    private boolean trainedLoaded;
    /** The previous utterance, so "he said it again within ten seconds" is recorded without asking him. */
    private long lastHeardAt;
    private String lastHeardText = "";

    /** The contact names, for the masker: they become [اسم] in the exported line. */
    private String[] uxNames() {
        try {
            java.util.List<Contacts.P> all = Contacts.all(this);
            java.util.List<String> out = new java.util.ArrayList<String>();
            for (int i = 0; i < all.size() && out.size() < 400; i++) {
                if (all.get(i).name != null && all.get(i).name.trim().length() > 1) out.add(all.get(i).name);
            }
            return out.toArray(new String[0]);
        } catch (Throwable t) {
            return new String[0];
        }
    }

    /** The version the log says produced the line. */
    private String uxVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    /**
     * The trained classifier, loaded once from the copy in the app's own files. The model agent's own class
     * does the work; this only hands it a path and turns its score into a probability.
     */
    private Understanding.Trained trained() {
        if (trainedLoaded) return trainedModel == null ? Understanding.NONE : trainedModel;
        trainedLoaded = true;
        try {
            java.io.File f = asset("model.bin", 630961L);
            trainedModel = f == null ? null : new TrainedPath(IngobiaModel.load(f.getAbsolutePath()));
        } catch (Throwable t) {
            Trail.add(this, "الموديل مش متحمّل: " + t.getClass().getSimpleName());
            trainedModel = null;
        }
        return trainedModel == null ? Understanding.NONE : trainedModel;
    }

    /** The corrector, behind its own switch and inert while its two files are missing. */
    private Corrector corrector;
    private boolean correctorLoaded;

    /**
     * What the recogniser actually delivered for the command being run, before any correction touched it.
     *
     * <p>This exists because of one rule: a successful execution is not transcript confirmation. The app acting
     * correctly on a repaired reading says the phone did what he wanted; it says nothing about whether he said it
     * that way. Learning the corrected sentence as his phrase would train the engine on its own guess, and the
     * next time he says it the way he really says it the lesson would be wrong.
     */
    private String heardAsHeard;

    private String heardAsHeard(String fallback) {
        return heardAsHeard != null && heardAsHeard.trim().length() > 0 ? heardAsHeard : fallback;
    }
    private TextEngine textEngine;
    private boolean textEngineTried;

    /**
     * On by default, measured where it runs and not called directly (test/ShippedPath.java, 14 December): through
     * the shipped path it changes none of his 65 correct sentences, takes the external 40 from 6 to 8 as meant,
     * and moves one sentence from "wrong word still there" to "wrong word gone, right word missing". Zero damage
     * held, so shipping it off was shipping the older app under a new number.
     */
    public static final boolean CORRECT_DEFAULT = true;

    private boolean correctOn() {
        return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("correct_on", CORRECT_DEFAULT);
    }

    private Corrector corrector() {
        if (correctorLoaded) return corrector;
        correctorLoaded = true;
        if (!correctOn()) return null;
        try {
            java.io.File lex = asset("lexicon-words.tsv", 216097L);
            java.io.File big = asset("bigrams.tsv", 311795L);
            if (lex == null || big == null) return null;
            Corrector c = Corrector.load(lex.getAbsolutePath(), big.getAbsolutePath());
            c.device = deviceWords();
            c.tier = textEngine();
            corrector = c;
        } catch (Throwable t) {
            Trail.add(this, "المصحح مش متحمّل: " + t.getClass().getSimpleName());
            corrector = null;
        }
        return corrector;
    }

    /**
     * The tiered engine, loaded once and kept: the hot slice and its index are generated at build time, so this
     * is the cheap load, and it answers first. A null here is not an error: the flat corrector still works.
     */
    private TextEngine textEngine() {
        if (textEngineTried) return textEngine;
        textEngineTried = true;
        try {
            java.io.File words = asset("words-sorted.tsv", 216097L);
            java.io.File hot = asset("hot-words.tsv", 16631L);
            java.io.File idx = asset("hot-index.tsv", 107693L);
            java.io.File big = asset("bigrams-sorted.tsv", 311795L);
            if (words == null || hot == null || idx == null || big == null) return null;
            textEngine = TextEngine.load(words.getAbsolutePath(), big.getAbsolutePath(),
                    hot.getAbsolutePath(), idx.getAbsolutePath());
            // the curated list of words our own corpus damaged has to be loaded here or it does nothing on the
            // phone: nothing else in the app loads it, and a list nobody loads leaves every damaged word trusted
            java.io.File untrusted = asset("untrusted.tsv", 1464L);
            if (untrusted != null) Untrusted.load(untrusted);
        } catch (Throwable t) {
            Trail.add(this, "المحرك المرتب مش متحمّل: " + t.getClass().getSimpleName());
            textEngine = null;
        }
        return textEngine;
    }

    /** The kept compositions, read from the app's own files. Compose itself stays pure; the file lives here. */
    private static Compose composeSkills(android.content.Context c) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), "compose.tsv");
            if (!f.exists()) return new Compose();
            return Compose.load(Io.readText(f));
        } catch (Throwable t) {
            return new Compose();
        }
    }

    private static void saveComposeSkills(android.content.Context c, Compose skills) {
        try {
            java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(c.getFilesDir(), "compose.tsv"));
            try { out.write(skills.save().getBytes("UTF-8")); } finally { out.close(); }
        } catch (Throwable ignored) { }
    }

    /** His app labels and contact names, read on the phone: what the corrector must never touch. */
    private DeviceWords deviceWords() {
        DeviceWords dw = new DeviceWords();
        try {
            java.util.List<String> names = new java.util.ArrayList<String>();
            android.content.pm.PackageManager pm = getPackageManager();
            java.util.List<android.content.pm.ApplicationInfo> apps = pm.getInstalledApplications(0);
            for (int i = 0; i < apps.size() && i < 200; i++) {
                CharSequence l = pm.getApplicationLabel(apps.get(i));
                if (l != null) names.add(l.toString());
            }
            try {
                java.util.List<Contacts.P> people = Contacts.all(this);
                for (int i = 0; i < people.size() && i < 1000; i++) names.add(people.get(i).name);
            } catch (Throwable ignored) { }
            dw.addAll(names);
        } catch (Throwable ignored) { }
        return dw;
    }

    /** True when the corrected sentence knows more words of the corpus than what he said did. */
    private static boolean better(Corrector cor, String before, String after) {
        // the app's own words count, not only the corpus: a repaired app name or day is a better sentence
        return Better.better(cor, before, after);
    }

    private static int known(Corrector cor, String sentence) {
        int n = 0;
        String[] toks = IngobiaModel.norm(sentence).split(" ");
        for (int i = 0; i < toks.length; i++) if (toks[i].length() > 0 && cor.count(toks[i]) >= 3) n++;
        return n;
    }

    /** The asset, copied once into the app's own files so the classifier can open it by path. */
    private java.io.File asset(String name, long bytes) {
        try {
            java.io.File f = new java.io.File(getFilesDir(), name);
            if (f.isFile() && (bytes <= 0 || f.length() == bytes)) return f;
            java.io.InputStream in = getAssets().open(name);
            java.io.OutputStream out = new java.io.FileOutputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            out.close();
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * On by default since 12 Dec. On merged and split input the rules score 66.0% where the trained model scores
     * 88.8%, so shipping the rules as the default was a configuration mistake, not a tuning question. The switch
     * stays: off now means "answer with the rules", which is a real path and a real choice, not "answer with
     * nothing". A phone that already stored false keeps it: this only changes the value a phone that never chose
     * gets.
     */
    private boolean trainedOn() {
        return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean(Understanding.PREF, true);
    }

    /** True when the phone reports a severe thermal state: a trained path stays out of the way then. */
    private boolean hot() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 29) return false;
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null) return false;
            return pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_SEVERE;
        } catch (Throwable t) {
            return false;
        }
    }

    private void run(final Command c) {
        busy = true;
        // 0. a request with a time to come is not done now, whichever path read it (main's order, 22 December).
        // This gate used to sit before the model only, and the model's own command walked past it: 19 rows of one
        // family opened the app now instead of asking (rows 283-308). Every command reaches run(), so the rule does
        // too, and the local path above calls the same function.
        if (c != null && laterNotNow(c, c.raw == null ? "" : c.raw)) return;
        // two requests in one breath: running the first and saying nothing about the second looks like success and
        // leaves half the sentence undone (owner's blind set, 18 December). Nothing runs until he says which one
        String saidForSplit = c == null || c.raw == null ? "" : c.raw;
        // a call is the one act that cannot be taken back (main, 25 December): «كلم محمود وكلام ملوش معنى» rang محمود
        // while the sentence held a clause the app could not read. A call passes the wider clause test as well as the
        // request test the other paths pass, so a half-understood sentence is a question, never a ring.
        boolean callHere = c != null && (c.type == Command.CALL || c.type == Command.DIAL);
        if (Split.secondRequest(saidForSplit) || (callHere && Split.secondClause(saidForSplit))) {
            String line = Split.oneAtATime(saidForSplit);
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "طلبين في نفس واحد — مش هنفّذ ولا واحد: " + saidForSplit);
            SafeLog.add("SPLIT", "TWO_REQUESTS");
            busy = false;
            Attempts.ended(System.currentTimeMillis(), true);
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        // a phrase that describes something is not an app name: «افتح نفس الأغنية اللي شغلتها امبارح»
        if (c != null && c.type == Command.OPEN_APP && Describes.is(c.target)) {
            setNote(Describes.ASK);
            Notice.result(Describes.ASK);
            Speak.say(this, Describes.ASK);
            Trail.add(this, "وصف مش اسم برنامج: " + c.target);
            SafeLog.add("OPEN_DESCRIBES", "ASKED");
            busy = false;
            return;
        }
        // a target that only points at one of several names nothing: it asks instead of picking one
        if (c != null && Ref.has(c.target)) {
            setNote(Ref.ASK);
            Notice.result(Ref.ASK);
            Speak.say(this, Ref.ASK);
            Trail.add(this, "هدف بالإشارة مش بالاسم: " + c.target);
            SafeLog.add("REF", "ASKED");
            busy = false;
            return;
        }
        // «وريني» on its own: he wants to see what the app heard, and the screen for it already exists
        // (Ahmed, 19 December: a bare «وريني» opens the last sentence heard - one vague word is not worth a second
        // question, and saying nothing at all is the worst answer). It is the same screen the button opens.
        String saidShow = c == null || c.raw == null ? "" : c.raw;
        if (AskWhen.onlyShow(saidShow)) {
            String line = "دي آخر حاجة سمعتها";
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "وريني لوحدها: الشاشة اللي بتعرض آخر حاجة سمعها");
            SafeLog.add("LAST", "SCREEN");
            try {
                Intent last = new Intent(this, LastScreen.class);
                last.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(last);
            } catch (Throwable t) { }
            busy = false;
            return;
        }
        // the short things he says that are not orders and not questions: an answer, not «مش فاهم»
        String saidSmall = c == null || c.raw == null ? "" : c.raw;
        String smallReply = Reply.to(saidSmall);
        if (smallReply.length() > 0) {
            setNote(smallReply);
            Notice.result(smallReply);
            Speak.say(this, smallReply);
            Trail.add(this, "رد قصير: " + saidSmall + " → " + smallReply);
            SafeLog.add("REPLY", "SAID");
            busy = false;
            return;
        }
        // he took it back inside the sentence: opening the app named before «لا مش ده» is opening the wrong app
        String saidSelf = c == null || c.raw == null ? "" : c.raw;
        if (SelfFix.has(saidSelf)) {
            setNote(SelfFix.ASK);
            Notice.result(SelfFix.ASK);
            Speak.say(this, SelfFix.ASK);
            Trail.add(this, "جملة اتسحبت لنفسها — مش هفتح حاجة: " + saidSelf);
            SafeLog.add("SELF_FIX", "ASKED");
            busy = false;
            return;
        }
        // a time phrase is not a name: «كلم مها بعد نص ساعة» rang whoever it found, because «بعد نص ساعة» went into the
        // name. A call cannot be taken back, so it asks first (owner's blind set, 18 December)
        // a day in the sentence is the same question: «كلم ماما بكرة» is not a call now (blind set six, T12, 19 December)
        boolean callDay = c != null && (c.type == Command.CALL || c.type == Command.DIAL)
                && TimeInName.dayHas(c.raw == null ? "" : c.raw);
        if (c != null && (c.type == Command.CALL || c.type == Command.DIAL) && TimeInName.has(c.raw == null ? "" : c.raw)) {
            String who = TimeInName.without(c.raw == null ? "" : c.raw);
            String[] w = who.split(" ");
            StringBuilder nm = new StringBuilder();
            for (int k = 0; k < w.length; k++) {
                if (IntentRoute.verb(w[k])) continue;
                if (w[k].equals("على") || w[k].equals("علي") || w[k].equals("الموبايل") || w[k].equals("الموبايل")
                        || w[k].equals("بـ") || w[k].equals("ب")) continue;
                if (nm.length() > 0) nm.append(' ');
                nm.append(w[k]);
            }
            String line = nm.length() == 0 ? "أكلم مين؟"
                    : (callDay ? "أكلم " + nm + " دلوقتي ولا أفكرك؟" : "أكلم " + nm + " دلوقتي؟");
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "مكالمة فيها وقت — مش هتصل قبل ما أتأكد: " + line);
            SafeLog.add("CALL_TIME", "ASKED");
            busy = false;
            return;
        }
        if (callDay && !TimeInName.has(c.raw == null ? "" : c.raw)) {
            String who = TimeInName.without(c.raw == null ? "" : c.raw);
            String[] w = who.split(" ");
            StringBuilder nm = new StringBuilder();
            for (int k = 0; k < w.length; k++) {
                if (IntentRoute.verb(w[k])) continue;
                if (w[k].equals("على") || w[k].equals("علي") || w[k].equals("الموبايل")) continue;
                if (TimeInName.dayHas(w[k])) continue;
                if (nm.length() > 0) nm.append(' ');
                nm.append(w[k]);
            }
            String line = nm.length() == 0 ? "أكلم مين؟" : "أكلم " + nm + " دلوقتي ولا أفكرك؟";
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "مكالمة فيها يوم — مش هتصل قبل ما أتأكد: " + line);
            SafeLog.add("CALL_DAY", "ASKED");
            busy = false;
            return;
        }
        // a body that is only the name of a thing is not a message: «ابعت صورة لمحمود» sent the word «صورة» to a real
        // person, and a message that has left cannot be taken back (owner's blind set, 18 December)
        // «انشر حالة» with nothing to post is a question, not a trip to the model (blind set six, T47, 19 December)
        if (c != null && c.type == Command.WA_STATUS && (c.text == null || c.text.trim().length() == 0)) {
            String line = Body.ASK_STATUS;
            setNote(line);
            Notice.result(line);
            Speak.say(this, line);
            Trail.add(this, "حالة من غير نص — هسأل: " + (c.raw == null ? "" : c.raw));
            SafeLog.add("WA_STATUS", "ASKED");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        String bodyAsk = c != null && c.type == Command.WA_MESSAGE ? Body.asksInstead(c.text) : "";
        // a message with no words is not a message (main's order, 22 December, after «بعت طرد» sent an empty message):
        // the send path never runs unless every part of it is there - a name it found and words to send. A sentence
        // that only looks like a send is a question, and the send is the one act that cannot be taken back.
        if (bodyAsk.length() == 0 && c != null && c.type == Command.WA_MESSAGE
                && (c.text == null || c.text.trim().length() == 0)) bodyAsk = Body.ASK_EMPTY;
        // and money, a parcel or a purchase is never a message: the guard already knew «بعت طرد» was not a send and
        // the message left anyway (row 52 of the phone's corpus, 22 December)
        if (c != null && c.type == Command.WA_MESSAGE && c.raw != null && MoneyGuard.is(c.raw)) {
            String no = MoneyGuard.LINE;
            setNote(no);
            Notice.result(no);
            Speak.say(this, no);
            Trail.add(this, "مش إرسال: " + c.raw);
            SafeLog.add("SEND", "REFUSED_MONEY");
            busy = false;
            scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            return;
        }
        if (bodyAsk.length() > 0) {
            setNote(bodyAsk);
            Notice.result(bodyAsk);
            Speak.say(this, bodyAsk);
            Trail.add(this, "هبعت إيه؟ الجسم اسم حاجة بس: " + c.text);
            SafeLog.add("SEND_BODY", "THING_ONLY");
            busy = false;
            return;
        }
        // the command is STARTING, not succeeding: the counter's success side waits for the result to be proven -
        // a confirmation cancelled, a permission refused or an app that did not open all count as «started and did
        // not finish» (16 December, and the same rule the routine engine already uses: a call is not a proof)
        Attempts.started(System.currentTimeMillis());
        vibrate();
        Notice.running(c);
        // who the message is for, resolved against the real contacts before anything runs. The parser takes
        // the first word after «ابعت رسالة», which turns «عبد الرحمن» into «عبد» and a body that starts
        // with «الرحمن»; here the name is the longest candidate that is exactly one person, and two people
        // means it asks instead of picking.
        if (c.type == Command.WA_MESSAGE && c.raw != null && c.raw.trim().length() > 0) {
            try {
                Recipient.Result who = Recipient.split(c.raw, new Recipient.Lookup() {
                    public String resolve(String name) {
                        Contacts.Match m = Contacts.find2(ListeningService.this, name);
                        if (m == null || m.ambiguous) return "";
                        // remembered only so the report can take the name back out of anything that leaves
                        if (!late()) NameBook.add(name);
                        return m.p == null || m.p.number == null ? "" : m.p.number;
                    }
                });
                if (who.ambiguous) {
                    Trail.add(this, "المرسل إليه: أكتر من اسم — مش هختار");
                    SafeLog.add("RECIPIENT", "AMBIGUOUS");
                    setNote(who.say);
                    Notice.result(who.say);
                    Speak.say(this, who.say);
                    busy = false;
                    scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                    return;
                }
                if (who.found()) {
                    if (!late()) NameBook.add(who.name);
                    if (!who.name.equals(c.target) || (c.text == null || c.text.length() == 0)) {
                        Trail.add(this, "المرسل إليه: «" + who.name + "» بدل «" + c.target + "»");
                    }
                    c.target = who.name;
                    if (who.body.length() > 0) c.text = who.body;
                } else if (!NameBook.isNumber(c.target)) {
                    // THE PARSER'S OWN NAME IS CHECKED TOO. «أنا عايز تقول لـطارق اني جاي» is a send whose shape
                    // Recipient.split does not read, so it came back empty and the app said «مش لاقي طارق» with
                    // طارق in the phone - 36 rows of the corpus, 22 December. A name the parser named is looked up
                    // like any other; only a name that is nobody stays a refusal, and two people is a question.
                    Contacts.Match own = null;
                    try { own = Contacts.find2(this, c.target); } catch (Throwable ignored) { own = null; }
                    // WHAT HE TAUGHT ONCE IS NOT A QUESTION (main, 26 December): he answered «مين خالتك؟» before and
                    // the person he named is still one of the matches, so the app uses his answer. If that person is
                    // no longer on the phone the answer goes and the question comes back, once, and it learns again.
                    // The answer lives in the app's own file and never leaves the phone.
                    Contacts.P taught = null;
                    String taughtNumber = KinStore.numberFor(Maps.kinStore(this), c.target);
                    if (taughtNumber.length() > 0) {
                        for (int i = 0; own != null && i < own.options.size(); i++) {
                            if (KinStore.sameNumber(own.options.get(i).p.number, taughtNumber)) {
                                taught = own.options.get(i).p;
                                break;
                            }
                        }
                        if (taught == null) KinStore.forget(Maps.kinStore(this), c.target);
                    }
                    if (taught != null && taught.name != null && taught.name.trim().length() > 0) {
                        Trail.add(this, "المرسل إليه: «" + taught.name + "» من اللي اتعلمه قبل كده");
                        SafeLog.add("RECIPIENT", "TAUGHT");
                        if (!late()) NameBook.add(taught.name);
                        c.target = taught.name;
                        own = null;
                    } else if (own != null && own.ambiguous) {
                        Trail.add(this, "المرسل إليه: أكتر من واحد اسمه «" + c.target + "»");
                        SafeLog.add("RECIPIENT", "AMBIGUOUS");
                        // A KINSHIP WORD NAMES THE PEOPLE IT FOUND (main, 26 December): «كلم خالتي» with three aunts
                        // saved as «خالتي هدى» and «خالتي منى» asks «عندك تلاتة باسم خالتي: هدى، منى، سعاد. مين؟» -
                        // he hears that the app understood, and answers with one word. More than three are not read
                        // out as a list. Any other name keeps the question it had.
                        String which = "";
                        if (Kin.root(c.target).length() > 0) {
                            java.util.List<String> found = new java.util.ArrayList<String>();
                            for (int i = 0; i < own.options.size() && i <= Kin.SAY; i++) {
                                String nm = own.options.get(i).p.name;
                                if (nm != null && nm.trim().length() > 0) found.add(nm.trim());
                            }
                            which = Kin.ask(c.target, found);
                        }
                        if (which.length() == 0) which = "فيه أكتر من واحد اسمه «" + c.target + "» — مين فيهم؟";
                        setNote(which);
                        Notice.result(which);
                        Speak.say(this, which);
                        busy = false;
                        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                        return;
                    }
                    if (own == null) {
                        // resolved from what he taught: nothing left to ask or refuse
                    } else if (own.p == null || own.p.number == null) {
                        // the name is nobody in his contacts: «ابعت للبنك» is not a message to send. Sending to the
                        // parser's first word is how a message goes to the wrong person, so it asks instead
                        // (BUILD DECISION, 17 December: the recipient must be a name that exists).
                        Trail.add(this, "المرسل إليه: «" + c.target + "» مش في جهات الاتصال");
                        SafeLog.add("RECIPIENT", "NOTFOUND");
                        String line = "مش لاقي «" + c.target + "» في جهات الاتصال — قولي الاسم زي ما هو متسجل";
                        setNote(line);
                        Notice.result(line);
                        Speak.say(this, line);
                        busy = false;
                        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                        return;
                    }
                    if (own != null) {
                        if (!late()) NameBook.add(own.p.name);
                        Trail.add(this, "المرسل إليه من البارسر: «" + own.p.name + "»");
                        SafeLog.add("RECIPIENT", "FROM_TARGET");
                        c.target = own.p.name;
                    }
                }
            } catch (Throwable t) {
                // the name could not be checked against his contacts at all. Carrying on with the parser's
                // first word is how a message goes to the wrong person, so the send stops and says why.
                Trail.add(this, "المرسل إليه: مش قادر أتأكد من الاسم (" + t.getClass().getSimpleName() + ")");
                SafeLog.add("RECIPIENT", "UNVERIFIED");
                String line = "مش قادر أتأكد من الاسم على تليفونك — مش هبعت لحد ما تعيدها";
                setNote(line);
                Notice.result(line);
                Speak.say(this, line);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return;
            }
        }
        // the voice path gets the same two numbers as the buttons: heard to first word, and to the result
        final long t0 = System.currentTimeMillis();
        final boolean[] firstSaid = {false};
        Stages.open(Stages.ACTING, System.currentTimeMillis());
        stageNote();
        // a turn the watchdog ended runs nothing: the sentence was answered with «قولها تاني», and running it now
        // would be the second execution of one sentence (gate review, 22 December)
        if (late()) return;
        // the app is committing to run this: the measurement's "did something" mark, written where the commitment
        // really happens rather than inferred from a log line later
        TurnMark.ran(turnId, c.typeName(), c.target);
        Diagnostics.add("voice", c.typeName(), c.raw == null ? "" : c.raw, 0, "heard", "سمعت الأمر");
        Runner.execute(this, c, new Runner.Sink() {
            public void say(String message) {
                if (!firstSaid[0]) {
                    firstSaid[0] = true;
                    int ms = (int) (System.currentTimeMillis() - t0);
                    Diagnostics.add("voice", c.typeName(), message, ms, "feedback", "أول رد");
                    Trail.add(ListeningService.this, "الصوت: أول رد بعد " + ms + " مللي");
                }
                setNote(message);
                Notice.result(message);
            }
            public void log(String line) { }
            public void handed(String message) {
                // a screen is in front of him and nothing has happened yet: the mic is released, and
                // nothing is learned - what he actually posted reports its own result from that screen
                setNote(message);
                Notice.waiting();
                busy = false;
                scheduleRetry(2000);
            }
            public void done(boolean ok, String message) {
                lastActionOk = ok;
                // the check is its own stage: «خلصت» is said after the result was looked at, never before
                Stages.open(Stages.CHECKING, System.currentTimeMillis());
                Stages.open(ok ? Stages.DONE : Stages.FAILED, System.currentTimeMillis());
                if (ok) learn(c, c.raw);
                // a command that actually worked is the only evidence the model is allowed to learn from,
                // and it is saved at once so it survives a restart
                String intent = IntentRoute.intentFor(c);
                if (ok && intent.length() > 0) {
                    try { model().learn(intent, c.raw == null ? "" : c.raw); saveModel(); }
                    catch (Throwable ignored) { }
                }
                // the lesson book: what worked, in which app and on which screen; what failed, with its own
                // reason; and then the per-label review of what it already knew about that app, while charging
                try {
                    String app = "";
                    java.util.List<String> labels = null;
                    if (WhatsAppStatusService.ready()) {
                        app = WhatsAppStatusService.instance().frontPackage();
                        labels = WhatsAppStatusService.instance().frontLabels();
                    }
                    if (ok) {
                        // the app learned this step from his phone, and if it could not keep it he is told in a
                        // sentence he can act on - not «فشل الحفظ», which tells him nothing to do
                        if (!Lessons.success(ListeningService.this, heardAsHeard(c.raw), intent.length() > 0 ? intent : c.typeName(), c.target, "", app)) {
                            Notice.result("الدرس اللي اتعلمته ماتحفظش");
                        }
                    }
                    else Lessons.failure(ListeningService.this, heardAsHeard(c.raw), message);
                    if (app.length() > 0 && labels != null) Lessons.reviewApp(ListeningService.this, app, labels);
                } catch (Throwable ignored) { }
                TaskState st = state();
                if (ok) st.ran(c.typeName(), c.target, c.target, "", c.raw, System.currentTimeMillis());
                else st.failed(message, System.currentTimeMillis());
                saveState(st);
                int ms = (int) (System.currentTimeMillis() - t0);
                Diagnostics.add("voice", c.typeName(), message, ms, ok ? "result" : "failed", message);
                Trail.add(ListeningService.this, "الصوت: النتيجة بعد " + ms + " مللي — " + message);
                SafeLog.add("RUN", c.typeName(), ok ? "OK" : "FAIL", ms + "MS");
                if (shadow.length() > 0) {
                    Trail.add(ListeningService.this, shadow + "، والنتيجة " + (ok ? "تم: " : "فشل: ") + message);
                    shadow = "";
                }
                setNote(message);
                if (ok) Notice.result(message);
                else Notice.failed(message);
                busy = false;
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
            }
        });
        if (c.type != Command.WA_STATUS) {
            handler.postDelayed(new Runnable() {
                public void run() {
                    busy = false;
                    listen();
                }
            }, 400);
        }
    }

    private boolean hasWake(String text) {
        return WakeName.has(text, AiSettings.name(this));
    }

    private String stripWake(String text) {
        return WakeName.strip(text, AiSettings.name(this));
    }

    private void vibrate() {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(60);
        } catch (Throwable ignored) { }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "السماع الدائم", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("إنجوبيا AI بيس مع أوامرك من غير ما تفتح البرنامج");
        nm.createNotificationChannel(ch);
    }

    private Notification notification(String line) {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT);

        Intent stop = new Intent(this, ListeningService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        Intent read = new Intent(this, ListeningService.class);
        read.setAction(ACTION_READ);
        PendingIntent readPi = PendingIntent.getService(this, 3, read,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT);

        b.setContentTitle("إنجوبيا AI — بسمع")
                .setContentText(line)
                .setSmallIcon(R.drawable.mic)
                .setContentIntent(pi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "اقرا الشاشة", readPi).build())
                .addAction(new Notification.Action.Builder(null, "وقف", stopPi).build());
        return b.build();
    }

    /**
     * The status bar says which stage the request is in, in his words, while it is in it.
     *
     * <p>Only while something is happening: when the turn ends the note is the result, not «خلصت», because the
     * sentence he needs in the shade afterwards is what happened, not that it stopped happening.
     */
    private void stageNote() {
        String stage = Stages.showing();
        if (stage.length() > 0) setNote(stage);
    }

    private void setNote(String line) {
        lastLine = line;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTE_ID, notification(line));
        } catch (Throwable ignored) { }
    }
    /**
     * The last source: a search on the network, off the main thread, used only when the answer is certain. What it
     * finds is kept in the one memory, so the next time it does not have to look at all.
     */
    private void findInBackground(final String app, final String place) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    Search.Result r = Search.lookup(ListeningService.this, Find.query(app, place));
                    String answer = r == null ? "" : r.said;
                    boolean certain = Find.certain(answer, app, place);
                    SafeLog.add("FIND", certain ? "CERTAIN" : "UNSURE");
                    String line = Sources.line(false, false, true, certain);
                    if (certain) {
                        try {
                            Memory m = Maps.memory(ListeningService.this);
                            m.correct("screen", Find.key(app, place), answer, System.currentTimeMillis());
                            Maps.writeMemory(ListeningService.this, m);
                        } catch (Throwable ignored) { }
                    }
                    setNote(line);
                    Speak.say(ListeningService.this, line);
                } catch (Throwable t2) {
                    SafeLog.add("FIND", "FAILED");
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }


    /** The music volume the phone is on, or -1 when it cannot be read. */
    private int volumeLevel() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            return am == null ? -1 : am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** The highest the music volume goes, or -1 when it cannot be read. */
    private int volumeMax() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
            return am == null ? -1 : am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** The words that make the rest of the sentence the message itself: «إني جاي بكرة» is what he wants said. */
    /** True when the words carry a time of day or a day, which in a message is part of what he is saying. */
    private static boolean timeWordsIn(String text) {
        // one source: the same words LaterGate reads, so the gate and the measurement cannot drift apart
        return LaterGate.timeWords(text);
    }

    private static boolean startsWithContent(String text) {
        String t = NameSlot.norm(Normalize.of(text)).trim();
        String[] lead = {"اني", "إني", "ان", "أن", "انه", "أنه", "انها", "أنها"};
        for (int i = 0; i < lead.length; i++) {
            if (t.startsWith(NameSlot.norm(Normalize.of(lead[i])) + " ")) return true;
        }
        return false;
    }
    /**
     * A request that carries a time to come is answered here and nothing runs: an open at a time to come offers a
     * reminder once per app (main's instruction, 21 December - do not turn it into a reminder silently), a call or a
     * message at a time to come gets the plain refusal. One implementation, called from both doors.
     *
     * @return true when it answered, so the caller stops
     */
    private boolean laterNotNow(Command c, String said) {
        if (!LaterGate.blocks(c, said)) return false;
        int before = Speak.questionsAsked();
        // an app he wants opened at a time to come: offer a reminder once per app, and never open it by itself
        String laterApp = LaterOpen.app(c);
        if (laterApp.length() > 0) {
            String when = LaterOpen.whenOf(said);
            if (LaterOpen.answered(laterApp) && LaterOpen.saysYes(laterApp)) {
                // his answer for this app is known: set it without asking again
                armLaterReminder(laterApp, when);
                return true;
            }
            if (!LaterOpen.answered(laterApp)) {
                String ask = LaterOpen.ask(laterApp, when, System.currentTimeMillis());
                Trail.add(this, "عرض تذكير لبرنامج: " + laterApp);
                SafeLog.add("LATER", "OFFER_" + laterApp);
                setNote(ask);
                Notice.waiting();
                Speak.say(this, ask);
                busy = false;
                Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > before);
                scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
                return true;
            }
        }
        Trail.add(this, "وقت جاي: " + said);
        SafeLog.add("LATER", c.typeName());
        setNote(LaterGate.LINE);
        Notice.result(LaterGate.LINE);
        Speak.say(this, LaterGate.LINE);
        busy = false;
        Attempts.ended(System.currentTimeMillis(), Speak.questionsAsked() > before);
        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
        return true;
    }

    /**
     * The words in the sentence that name the time to come, so the offer and the reminder say them back:
     * «شغل البنترست بكرة الصبح» is «بكرة الصبح».
     */
    private static String LaterOpenWhen(String said) {
        return LaterOpen.whenOf(said);
    }

    /**
     * Sets the reminder he agreed to. The reminder rings and he opens the app himself: nothing here opens anything at
     * a time to come, and the sentence he hears says exactly what was set.
     */
    private void armLaterReminder(String app, String when) {
        long now = System.currentTimeMillis();
        String what = "افتح " + app;
        Clock.Timer t = Clock.reminder(what + " " + when, now);
        long at = t != null && t.ms > 0 ? t.firesAt : now + 12L * 60L * 60L * 1000L;
        String line;
        try {
            ReminderStore.arm(this, at, what, "");
            line = LaterOpen.setLine(app, when);
        } catch (Throwable e) {
            line = "مقدرتش أظبط التذكير — " + e.getClass().getSimpleName();
        }
        Trail.add(this, "تذكير فتح برنامج: " + app + " " + when);
        SafeLog.add("LATER", "REMIND_" + app);
        setNote(line);
        Notice.result(line);
        Speak.say(this, line);
        busy = false;
        // the offer was answered, so this turn asked nothing new: it ends with the sentence that says what was set
        Attempts.ended(System.currentTimeMillis(), false);
        scheduleRetry(Pace.retryGap(System.currentTimeMillis(), Speak.lastSaidAt()));
    }

}
