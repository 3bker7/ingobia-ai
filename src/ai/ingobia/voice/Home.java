package ai.ingobia.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * The only screen the owner sees: one big microphone, one big line of text, and a voice that says
 * what is happening. Everything technical lives behind a long press on the title.
 */
public class Home extends Activity implements VoiceEngine.Listener {

    public static Home live;

    private static final int INK = 0xFF141414;
    private static final int CREAM = 0xFFF6F0E4;
    private static final int MUTED = 0xFF6B6455;

    private TextView status;
    private TextView heard;
    private TextView diag;
    private TextView notice;
    private TextView action;
    private TextView skip;
    private TextView stop;
    private TextView micLabel;
    private TextView stopBtn;
    private MicView mic;
    private ListeningView listenView;
    private VoiceEngine voice;
    private boolean listening;
    private long lastTap;
    private int activeSession = -1;
    private final Handler noticeHandler = new Handler(Looper.getMainLooper());
    private final Runnable noticeHide = new Runnable() {
        public void run() {
            if (notice != null) {
                notice.setText("");
                notice.setVisibility(View.GONE);
            }
        }
    };
    /** The centre line, driven from anywhere in the app through Notice. */
    private final Notice.Screen noticeScreen = new Notice.Screen() {
        public void notice(final String text, final long hideAfterMs) {
            runOnUiThread(new Runnable() {
                public void run() { showNotice(text, hideAfterMs); }
            });
        }
    };

    /**
     * A measurement run, asked for from adb: {@code am start -n ai.ingobia.voice/.Home --es measure all}. It reads
     * the screen and makes a gesture on a background thread so the home screen still draws, and it writes its
     * numbers to the log with one tag, because that is what a workflow can grep and what a person can read.
     */
    private StripView strip;

    /** A number from an intent extra, or the default when it is missing or not a number. */
    private static int number(String s, int fallback) {
        try { return s == null || s.trim().length() == 0 ? fallback : Integer.parseInt(s.trim()); }
        catch (Throwable t) { return fallback; }
    }

    private void measureIfAsked() {
        String what = getIntent() == null ? null : getIntent().getStringExtra("measure");
        if (what == null || what.length() == 0) return;
        // this screen is exported because it is the icon he presses, so the door has to know who is knocking: the
        // token is generated for this build and compiled in, and an ask without it is refused - the app carries on
        // exactly as if nothing was asked (main's blocking review, 22 December)
        String token = getIntent().getStringExtra("token");
        if (!BuildToken.VALUE.equals(token) || "unset".equals(BuildToken.VALUE)) {
            android.util.Log.i("INGOBIA_MEASURE", "refused: the ask did not carry this build's token");
            return;
        }
        // a sentence driven from adb through the service's own door: `--es measure turns --es said "…"`. The shell
        // cannot start ListeningService itself (it is exported=false since 14 December, and rightly so), so the
        // app hands the sentence over exactly as the elder screen does — same action, same method, same codes in
        // the log. The words are never written to the log; only the codes the service already prints.
        // the corpus, row by row, on the phone: `--es measure corpus --es corpus <file> --es out <file>`. The rows
        // are the held-out set, said the way he says them, and the file it writes is the evidence (main, 22 December).
        if ("corpus".equalsIgnoreCase(what.trim())) {
            // the paths are the app's own, never the intent's: a file path handed in from outside is control over
            // where this app reads and writes (main's blocking review, 22 December)
            java.io.File dir = getExternalFilesDir(null);
            if (dir == null) {
                android.util.Log.i("INGOBIA_CORPUS", "no external files directory: nothing to measure");
                return;
            }
            java.io.File in = new java.io.File(dir, Measure.CORPUS_IN);
            java.io.File out = new java.io.File(dir, Measure.CORPUS_OUT);
            int from = number(getIntent().getStringExtra("from"), 0);
            int max = number(getIntent().getStringExtra("max"), 100000);
            int budget = number(getIntent().getStringExtra("budget"), 600);
            android.util.Log.i("INGOBIA_CORPUS", "asked in=" + in.getName() + " out=" + out.getName()
                    + " from=" + from + " max=" + max + " budget=" + budget);
            Measure.corpus(this, in.getAbsolutePath(), out.getAbsolutePath(), from, max, budget);
            return;
        }
        if ("turns".equalsIgnoreCase(what.trim())) {
            String said = getIntent().getStringExtra("said");
            // a code only, never the words: the run has to be able to tell "the door was reached" from "the door
            // was never called", and an empty log answered neither (run 50856180720).
            boolean hasSentence = said != null && said.trim().length() > 0;
            android.util.Log.i("INGOBIA_MEASURE", "turns asked hasSentence=" + hasSentence);
            if (said != null && said.trim().length() > 0) {
                try {
                    int before = -1;
                    try { before = RecordStore.read(this).size(); } catch (Throwable ignored) { }
                    android.util.Log.i("INGOBIA_STORE", "before " + before + " rows");
                    Listen.say(this, said, true);
                    android.util.Log.i("INGOBIA_MEASURE", "turns dispatched");
                } catch (Throwable t) {
                    SafeLog.add("MEASURE", "FAILED", t.getClass().getSimpleName());
                    android.util.Log.i("INGOBIA_MEASURE", "turns failed " + t.getClass().getSimpleName());
                }
            }
            return;
        }
        // the strip's own drag, driven through the same touch handler a finger goes through. A device run cannot
        // be trusted to deliver a swipe to the right place on a slow emulator, so the app moves itself and says
        // where it ended up; what a finger still has to prove is only that the framework delivers the touch.
        if ("strip".equalsIgnoreCase(what.trim()) && strip != null) {
            final StripView sv = strip;
            new Thread(new Runnable() {
                public void run() {
                    try { Thread.sleep(2500); } catch (InterruptedException ignored) { }
                    sv.post(new Runnable() {
                        public void run() {
                            int before = (int) sv.getY();
                            android.util.Log.i("INGOBIA_STRIP", "drive before=" + before);
                            long t = android.os.SystemClock.uptimeMillis();
                            int x = 360, y0 = before + 40;
                            android.view.MotionEvent down = android.view.MotionEvent.obtain(
                                    t, t, android.view.MotionEvent.ACTION_DOWN, x, y0, 0);
                            android.view.MotionEvent move = android.view.MotionEvent.obtain(
                                    t, t + 200, android.view.MotionEvent.ACTION_MOVE, x, y0 - 300, 0);
                            android.view.MotionEvent up = android.view.MotionEvent.obtain(
                                    t, t + 400, android.view.MotionEvent.ACTION_UP, x, y0 - 300, 0);
                            sv.dispatchTouchEvent(down);
                            sv.dispatchTouchEvent(move);
                            sv.dispatchTouchEvent(up);
                            down.recycle(); move.recycle(); up.recycle();
                            int after = (int) sv.getY();
                            android.util.Log.i("INGOBIA_STRIP", "drive after=" + after
                                    + " moved=" + (after != before));
                        }
                    });
                }
            }).start();
            return;
        }
        // the app's own stop codes, printed so a device job can put them in its artifact. SafeLog refuses anything
        // but a code and short ASCII tokens, so this cannot carry a word he said or a name from his screen
        if ("safelog".equalsIgnoreCase(what.trim())) {
            for (String line : SafeLog.lines(SafeLog.MAX)) android.util.Log.i("INGOBIA-SAFELOG", line);
            android.util.Log.i("INGOBIA-SAFELOG", "done count=" + SafeLog.count());
            return;
        }
        final String mode = what;
        // entered, said out loud: without this line an empty measurement cannot be told apart from a hook that was
        // never reached, which is exactly the reading that cost three device runs
        android.util.Log.i(Measure.TAG, "asked mode=" + mode);
        new Thread(new Runnable() {
            public void run() {
                try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
                try {
                    android.accessibilityservice.AccessibilityService svc = WhatsAppStatusService.instance();
                    MeasureMode plan = Measure.forMode(mode);
                    if (plan.apps) Measure.apps(Home.this);
                    if (plan.tree) Measure.tree(svc, 15);
                    if (plan.gesture) Measure.gesture(svc, 5);
                    if (plan.tree) Measure.tree(svc, 15);
                    android.util.Log.i(Measure.TAG, "done mode=" + mode);
                } catch (Throwable t) {
                    // an instrument that dies quietly is the instrument that lies: the failure goes to the same log
                    android.util.Log.i(Measure.TAG, "failed mode=" + mode + " " + t.getClass().getSimpleName());
                }
            }
        }, "ingobia-measure").start();
    }

    /**
     * The measurement is asked for from adb, and adb usually arrives while Home is already in front: without this,
     * the intent went to a running activity, measureIfAsked was never called, and every device run produced an
     * empty measure.txt and an empty safelog.txt while the job still said it had taken the measurement. A number
     * that is never taken looks exactly like a number that could not be taken, which is how row 48 stayed open.
     */
    @Override protected void onNewIntent(android.content.Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        try { measureIfAsked(); } catch (Throwable ignored) { }
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        live = this;
        // evidence first: an uncaught exception is written down, and the previous run's end is classified
        // (crash, system kill, or clean) before anything else happens
        // the UI-thread rule, mechanically: in debug every disk read, disk write and slow call on this thread is
        // reported with a stack trace instead of quietly costing him a second of freeze (RESPONSIVENESS §2)
        try {
            if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                android.os.StrictMode.setThreadPolicy(new android.os.StrictMode.ThreadPolicy.Builder()
                        .detectDiskReads().detectDiskWrites().detectCustomSlowCalls()
                        .penaltyLog().build());
            }
        } catch (Throwable ignored) { }
        try { Crash.install(this); } catch (Throwable ignored) { }
        try { Crash.onStart(this); } catch (Throwable ignored) { }
        try { measureIfAsked(); } catch (Throwable ignored) { }
        // the shape he chose on the first morning (19 December): the simple screen opens instead of this one, and
        // the device run is not redirected - a measurement asked for from adb must still land on this screen
        boolean measured = getIntent() != null && getIntent().getStringExtra("measure") != null;
        if (!measured) {
            try {
                if (ShapeScreen.shouldOpenElder(this)) {
                    startActivity(ElderActivity.intent(this));
                    finish();
                    return;
                }
            } catch (Throwable ignored) { }
        }
        voice = new VoiceEngine(this, this);
        setContentView(build());
        Notice.attach(noticeScreen);
        // the one question, asked once and only while nothing is stored: which shape do you want. The question
        // speaks alone: this screen holds its own line until he has answered (19 December)
        holdSpeech = !measured && !ShapePick.asked(ShapeScreen.saved(this));
        if (!measured) ShapeScreen.askIfNew(this);
        // the index and the dictionary are disk reads that parse a large file, and both used to happen here, on
        // the drawing thread, before the first screen could be shown: that is the freeze he described, in the
        // one place every launch passes through. They go to a worker, and the screen is not held for them.
        new Thread(new Runnable() {
            public void run() {
                try { AppIndex.warm(Home.this); } catch (Throwable ignored) { }
                try { Apps.cleanOldLearnedNames(Home.this); } catch (Throwable ignored) { }
                // what the bundled dictionary contributes, said once in the log instead of being assumed
                try { Trail.add(Home.this, Dicts.get(Home.this) == null ? "القاموس مش متحمّل" : Dicts.state()); }
                catch (Throwable ignored) { }
            }
        }).start();
        // the self-review: only when the phone is charging, only marks what went stale, never acts
        try { Lessons.review(this, true, null); } catch (Throwable ignored) { }
        if (Pack.ready(this)) {
            setStatus("جاهز");
            verifyPackQuietly();      // size is not proof: check the fingerprint once, in the background
            warmModel();              // so the first tap starts recording at once instead of loading the model
        } else {
            Trail.add(this, Pack.describe(this));
            showDownload();
        }
    }

    @Override protected void onDestroy() {
        Notice.detach(noticeScreen);
        noticeHandler.removeCallbacksAndMessages(null);
        if (live == this) live = null;
        if (voice != null) voice.destroy();
        super.onDestroy();
    }

    /**
     * True while the shape question is on the screen: this screen keeps its own line for later (19 December).
     * On the first open the question and «الحزمة مية وأربعة ميجا» were spoken in the same moment and one cut the
     * other off. The question speaks first and alone; what this screen was going to say is said once, after he
     * has answered.
     */
    private boolean holdSpeech;
    private String heldLine;

    /** Say a line now, or hold it while the shape question is up and say it when he has answered. */
    private void sayOrHold(String line) {
        if (line == null || line.length() == 0) return;
        if (holdSpeech) { heldLine = line; return; }
        Speak.say(this, line);
    }

    @Override protected void onResume() {
        super.onResume();
        if (holdSpeech && ShapePick.asked(ShapeScreen.saved(this))) {
            holdSpeech = false;
            String line = heldLine;
            heldLine = null;
            if (line != null && line.length() > 0) Speak.say(this, line);
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private View build() {
        // the strip floats over the screen, so the screen is wrapped rather than rebuilt: nothing that was
        // already laid out moves, and the strip can be dragged over it
        FrameLayout wrap = new FrameLayout(this);
        wrap.addView(screen(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        try {
            StripView strip = new StripView(this);
            this.strip = strip;
            // inside Ingobia's own screens the strip is hidden: the design has the microphone and his two places
            // and nothing else. It still floats over other apps, which is what it is for (Ahmed, 16 December).
            strip.setVisibility(View.GONE);
            wrap.addView(strip, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            strip.restore();
        } catch (Throwable ignored) { }
        try {
            // the design's listening screen: it appears over the first screen the moment the microphone opens
            // and goes away when it stops, so there are two screens instead of one crowded one (16 December)
            listenView = new ListeningView(this, new View.OnClickListener() {
                public void onClick(View v) { stopNow(); }
            });
            listenView.setVisibility(View.GONE);
            wrap.addView(listenView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable ignored) { }
        face(wrap, false);
        return wrap;
    }


    /** The design's Arabic face on every piece of text in this view tree. */
    static void face(View v, boolean heavy) {
        if (v instanceof android.widget.TextView) {
            Typefaces.apply((android.widget.TextView) v, heavy);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) face(g.getChildAt(i), heavy);
        }
    }

    private View screen() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(CREAM);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));

        final TextView title = new TextView(this);
        title.setText(HomePlan.TITLE);
        title.setTextSize(34);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(18));
        root.addView(title);

        mic = new MicView(this);
        mic.setInk(0xFFFFFFFF);
        mic.setPadding(dp(60), dp(60), dp(60), dp(60));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(INK);
        mic.setBackground(g);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(230), dp(230));
        mlp.bottomMargin = dp(10);
        mic.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleListen(); }
        });
        // the biggest button in the app gets a name for TalkBack (item 11, 19 December)
        mic.setContentDescription(HomePlan.micDescription(false));
        root.addView(mic, mlp);

        micLabel = new TextView(this);
        // the design's words (Ahmed, 16 December): the button under the circle says what to do, not what it is
        micLabel.setText(HomePlan.MIC);
        micLabel.setTextSize(30);
        micLabel.setTextColor(INK);
        micLabel.setGravity(Gravity.CENTER);
        micLabel.setPadding(0, dp(6), 0, dp(20));
        root.addView(micLabel);

        stopBtn = new TextView(this);
        stopBtn.setText("وقف");
        stopBtn.setTextSize(26);
        stopBtn.setTextColor(0xFFFFFFFF);
        stopBtn.setGravity(Gravity.CENTER);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setShape(GradientDrawable.RECTANGLE);
        sbg.setCornerRadius(dp(20));
        sbg.setColor(0xFFB3261E);
        stopBtn.setBackground(sbg);
        stopBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { stopNow(); }
        });
        stopBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(84));
        slp.bottomMargin = dp(10);
        root.addView(stopBtn, slp);

        // the centre notice: what is running, that he must press, or how it ended. It replaces itself
        // and clears after a few seconds, so it never becomes a second status line that has to be read.
        notice = new TextView(this);
        notice.setText("");
        notice.setTextSize(22);
        notice.setTextColor(CREAM);
        notice.setGravity(Gravity.CENTER);
        notice.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable nbg = new GradientDrawable();
        nbg.setShape(GradientDrawable.RECTANGLE);
        nbg.setCornerRadius(dp(16));
        nbg.setColor(INK);
        notice.setBackground(nbg);
        notice.setVisibility(View.GONE);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.bottomMargin = dp(10);
        root.addView(notice, nlp);

        // the design's second line, and it never changes: it is what teaches him he can call the app by name
        TextView sub = new TextView(this);
        sub.setText(HomePlan.callLine(AiSettings.name(this)));
        sub.setTextSize(20);
        sub.setTextColor(0xFF6E655A);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(4));
        root.addView(sub);

        status = new TextView(this);
        // the working line: it is the only line that tells him what to do next («نزّل الصوت»، «المايك»، «النت»),
        // so it is not the smallest thing on the screen (main's item 17, 19 December: it was 15sp grey, under three
        // buttons). It is 20sp and it is drawn in the same ink as the words around it, so it reads as the instruction
        // it is.
        status.setText("");
        status.setTextSize(HomePlan.STATUS_SP);
        status.setTextColor(HomePlan.STATUS_INK);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(6), 0, dp(10));


        action = new TextView(this);
        // the speech pack, and the only thing on this screen that needs the internet on an app that promises
        // it works without it: the button says what it downloads and what it needs
        action.setText("نزّل الصوت — محتاج إنترنت");
        action.setTextSize(34);
        action.setTextColor(0xFFFFFFFF);
        action.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(24));
        bg.setColor(INK);
        action.setBackground(bg);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110));
        alp.topMargin = dp(16);
        action.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startPackDownload(); }
        });
        // the pack lives in «ادخل» now: the home screen is the microphone and his two places, nothing else
        action.setVisibility(View.GONE);
        root.addView(action, alp);

        LinearLayout dlRow = new LinearLayout(this);
        dlRow.setOrientation(LinearLayout.HORIZONTAL);
        stop = new TextView(this);
        stop.setText("وقف");
        stop.setTextSize(26);
        stop.setTextColor(0xFFFFFFFF);
        stop.setGravity(Gravity.CENTER);
        GradientDrawable stg = new GradientDrawable();
        stg.setShape(GradientDrawable.RECTANGLE);
        stg.setCornerRadius(dp(20));
        stg.setColor(0xFFB3261E);
        stop.setBackground(stg);
        stop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { Pack.cancel(); }
        });
        stop.setVisibility(View.GONE);
        dlRow.addView(stop, new LinearLayout.LayoutParams(0, dp(84), 1f));
        dlRow.setVisibility(View.GONE);
        root.addView(dlRow);

        TextView enter = new TextView(this);
        // his two places, in his words: «ادخل» holds everything he can control and change, and «عالم إنجوبيا»
        // holds the sections. Two, not three - a third place is the beginning of a menu he did not ask for.
        enter.setText(HomePlan.ENTER);
        enter.setTextSize(30);
        enter.setTextColor(0xFFFFFFFF);
        enter.setGravity(Gravity.CENTER);
        GradientDrawable eg = new GradientDrawable();
        eg.setShape(GradientDrawable.RECTANGLE);
        eg.setCornerRadius(dp(22));
        eg.setColor(INK);
        enter.setBackground(eg);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(84));
        elp.topMargin = dp(14);
        enter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Home.this, EnterScreen.class)); }
        });
        root.addView(enter, elp);

        TextView world = new TextView(this);
        world.setText(HomePlan.WORLD);
        world.setTextSize(30);
        world.setTextColor(INK);
        world.setGravity(Gravity.CENTER);
        GradientDrawable wg = new GradientDrawable();
        wg.setShape(GradientDrawable.RECTANGLE);
        wg.setCornerRadius(dp(22));
        wg.setColor(0xFFFFFDF8);
        wg.setStroke(dp(1), 0xFFDED4C3);
        world.setBackground(wg);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(84));
        wlp.topMargin = dp(10);
        world.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Home.this, WorldScreen.class)); }
        });
        root.addView(world, wlp);

        // the way back to the simple screen, at any time (main's review, 19 December): a button, not a grey label,
        // because a line that looks like a label is a line nobody presses. It sits under the two places, so the
        // first screen is still the microphone and his two places, with this one way out below them.
        TextView simple = new TextView(this);
        simple.setText(ShapePick.HOME_LINE);
        simple.setTextSize(22);
        simple.setTextColor(INK);
        simple.setGravity(Gravity.CENTER);
        GradientDrawable sg = new GradientDrawable();
        sg.setShape(GradientDrawable.RECTANGLE);
        sg.setCornerRadius(dp(20));
        sg.setColor(0xFFF6F0E4);
        sg.setStroke(dp(2), INK);
        simple.setBackground(sg);
        LinearLayout.LayoutParams smp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(76));
        smp.topMargin = dp(10);
        simple.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(ElderActivity.intent(Home.this)); }
        });
        root.addView(simple, smp);
        // the pack line and the working line live here, under his two places, small (Ahmed, 16 December)
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(14);
        root.addView(status, statusLp);

        // «جرّب حركة»: the smallest honest place to watch a routine run - one tap, and the report says what happened
        TextView tryIt = new TextView(this);
        tryIt.setText(HomePlan.TRY_IT);
        tryIt.setTextSize(20);
        tryIt.setTextColor(0xFF141414);
        tryIt.setGravity(Gravity.CENTER);
        GradientDrawable tg = new GradientDrawable();
        tg.setShape(GradientDrawable.RECTANGLE);
        tg.setCornerRadius(dp(20));
        tg.setColor(0xFFF6F0E4);
        tg.setStroke(dp(2), 0xFF141414);
        tryIt.setBackground(tg);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(72));
        tlp.topMargin = dp(10);
        tryIt.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Home.this, TryRoutine.class)); }
        });
        // the design's home screen is the microphone and his two places: «جرّب حركة» stays a screen but is not a
        // third button on this one (Ahmed, 16 December). It is reached from «ادخل».
        tryIt.setVisibility(View.GONE);
        root.addView(tryIt, tlp);

        heard = new TextView(this);
        heard.setText("");
        heard.setTextSize(22);
        heard.setTextColor(MUTED);
        heard.setGravity(Gravity.CENTER);
        root.addView(heard);

        diag = new TextView(this);
        diag.setText("");
        diag.setTextSize(15);
        diag.setTextColor(MUTED);
        diag.setGravity(Gravity.CENTER);
        diag.setPadding(0, dp(6), 0, 0);
        root.addView(diag);

        sc.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    // ---------- listening ----------

    /** The listening screen shows while the microphone is open, with what he heard so far. */
    private void showListening(boolean on) {
        if (listenView == null) return;
        listenView.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) listenView.heard("", "");
    }

    private void toggleListen() {
        long now = System.currentTimeMillis();
        if (now - lastTap < 800) return;
        lastTap = now;
        if (listening) {
            voice.stop();
            listening = false;
            micLabel.setText("اتكلم");
            if (mic != null) mic.setContentDescription(HomePlan.micDescription(false));
            setStatus("واقف");
            showListening(false);
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 41);
            say("محتاج أسمعك — وافق على المايك");
            return;
        }
        startListening();
    }

    private void startListening() {
        if (SpeechGate.muted()) {
            long wait = SpeechGate.remainingMs() + 200L;
            setStatus("استنى...");
            status.postDelayed(new Runnable() {
                public void run() { if (!listening) startListening(); }
            }, wait);
            return;
        }
        voice.setLanguage("ar-EG");
        setStatus("بسمعك...");
        // and it says so while it listens, so the name is never a lie (item 11)
        if (mic != null) mic.setContentDescription(HomePlan.micDescription(true));
        // the local engine first, but only when its pack is really here and he chose it.
        // If it cannot open, the screen says why: no quiet switch to another engine.
        if (Apps.localEngineActive(this)) {
            listenLocally();
            return;
        }
        voice.start();
        activeSession = voice.session();
    }

    /** The new path: Vosk streaming straight off the microphone, 8 seconds at most. */
    private void listenLocally() {
        final long t0 = System.currentTimeMillis();
        Diagnostics.add("engine", "vosk", "", 0, "start", "المايك");
        Thread t = new Thread(new Runnable() {
            public void run() {
                final VoskEngine engine = new VoskEngine(VoskPack.dir(Home.this), Apps.grammarPhrases(Home.this));
                if (!engine.open()) {
                    final String why = engine.lastError();
                    Diagnostics.add("engine", "vosk", "", System.currentTimeMillis() - t0, "failed", why);
                    runOnUiThread(new Runnable() { public void run() { onProblem(why); } });
                    return;
                }
                StreamRecorder.Result r = StreamRecorder.capture(engine, StreamRecorder.MAX_MS, new StreamRecorder.Screen() {
                    public void heard(final String partial) {
                        runOnUiThread(new Runnable() { public void run() { onPartial(partial); } });
                    }
                });
                engine.close();
                final long ms = System.currentTimeMillis() - t0;
                Diagnostics.add("engine", "vosk", r.text, ms, r.ok() ? "heard" : "none", r.why == null ? "" : r.why);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (r.ok()) {
                            java.util.List<String> one = new java.util.ArrayList<String>();
                            one.add(r.text);
                            onResults(one);
                        } else {
                            onProblem(r.why);
                        }
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == 41) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) startListening();
            else say("محتاج المايك");
        } else {
            Runner.onPermissionAnswer(this, req, res);
        }
    }

    // ---------- voice engine callbacks ----------

    public void onListening(boolean on) {
        listening = on;
        micLabel.setText(on ? "بسمعك" : "اتكلم");
        if (stopBtn != null) stopBtn.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    /** Always gets the screen back, whatever the engine is doing. */
    private void stopNow() {
        try { if (voice != null) voice.stop(); } catch (Throwable ignored) { }
        showListening(false);
        listening = false;
        setStatus("واقف");
        if (micLabel != null) micLabel.setText("اتكلم");
        if (stopBtn != null) stopBtn.setVisibility(View.GONE);
        diag.setText("");
        Trail.add(this, "المستخدم دوس «وقف»");
    }

    public void onPartial(String text) {
        heard.setText(text);
        if (listenView != null) listenView.heard(text, "");
    }

    public void onProblem(String message) {
        setStatus(shortLine(message));
        heard.setText("");
        Trail.add(this, "السماع: " + (message == null ? "بدون رسالة" : message));
    }

    /** What the engine is doing right now, under the line it heard. */
    public void onStage(String stage) {
        if (diag != null) diag.setText(stage == null ? "" : stage);
    }

    /**
     * Nothing on the home screen may be a paragraph, and nothing may be a shrug either: every line
     * says what actually went wrong. The full sentence goes to the log behind «ادخل جوا».
     */
    private String shortLine(String m) {
        // the words and the order live in HomePlan, so a test can read them without a phone (19 December)
        return HomePlan.shortLine(m);
    }

    public void onResults(List<String> candidates) {
        // the listening screen shows what he said, and «فهمت» only when the app repaired or added something
        if (listenView != null && candidates != null && !candidates.isEmpty()) {
            String said0 = candidates.get(0);
            String fixed = said0;
            try { fixed = VerbFix.fix(said0); } catch (Throwable ignored) { }
            listenView.heard(said0, fixed);
        }
        if (candidates == null || candidates.isEmpty()) {
            setStatus("مش سامعك");
            return;
        }
        String said = candidates.get(0);
        // he must always see what the engine heard, even when it is thrown away after that
        heard.setText("سمعت: " + said);
        try {
            // the app's memory of what it just heard: if this write fails the next «تاني» has nothing true to
            // lean on, so the failure is recorded instead of dropped
            if (!getSharedPreferences("ingobia", MODE_PRIVATE).edit().putString("last_heard", said).commit()) {
                Diagnostics.add("heard", "آخر حاجة سمعها ماتحفظتش", "", 0, "failed", "commit");
            }
        } catch (Throwable t) {
            Diagnostics.add("heard", "آخر حاجة سمعها ماتحفظتش", "", 0, "failed", t.getClass().getSimpleName());
        }
        int gate = Gate.check(activeSession, voice.session(), SpeechGate.muted(), said);
        if (gate != Gate.OK) {
            String why = Gate.reason(gate);
            setStatus(why.length() == 0 ? "مش سامعك" : why);
            diag.setText("النص مرفوض: " + (why.length() == 0 ? "سبب غير معروف" : why));
            Trail.add(this, "القرار: رفض (" + why + ") — «" + said + "»");
            return;
        }
        Trail.add(this, "القرار: مقبول — «" + said + "»");

        Command chosen = null;
        for (int i = 0; i < candidates.size(); i++) {
            Command c = CommandParser.parse(candidates.get(i));
            if (c.type != Command.UNKNOWN) {
                chosen = c;
                break;
            }
        }
        if (chosen == null) {
            say("مش فاهم");
            return;
        }
        execute(chosen);
    }

    private void execute(Command c) {
        Notice.running(c);
        Runner.execute(this, c, new Runner.Sink() {
            public void say(String message) {
                setStatus(message);
                Notice.result(message);
            }
            public void log(String line) { }
            public void done(boolean ok, String message) {
                setStatus(message);
                if (ok) Notice.result(message);
                else Notice.failed(message);
            }
        });
    }

    // ---------- helpers ----------

    /** One line in the middle, replaced in place; a finished line clears itself. */
    private void showNotice(String text, long hideAfterMs) {
        if (notice == null) return;
        noticeHandler.removeCallbacks(noticeHide);
        if (text == null || text.trim().length() == 0) {
            notice.setText("");
            notice.setVisibility(View.GONE);
            return;
        }
        notice.setText(text);
        notice.setVisibility(View.VISIBLE);
        if (hideAfterMs > 0) noticeHandler.postDelayed(noticeHide, hideAfterMs);
    }

    public void setStatus(String s) {
        if (status != null) status.setText(s);
    }

    public void say(String text) {
        setStatus(text);
        Speak.say(this, text);
    }

    /** Loads the model in the background so it is ready before he speaks. */
    private void warmModel() {
        new Thread(new Runnable() {
            public void run() {
                long t0 = System.currentTimeMillis();
                boolean ok = VoiceEngine.openModel(Home.this);
                Trail.add(Home.this, "تحضير الموديل: " + (ok ? "جاهز" : "فشل") + " في "
                        + (System.currentTimeMillis() - t0) + " مللي");
            }
        }).start();
    }

    private void verifyPackQuietly() {
        // a build with no native engine cannot load the pack: the download would spend his data and change
        // nothing, so the card says what this build is instead of offering it
        if (!Flavour.hasEngine(this)) {
            setStatus(Flavour.NO_ENGINE_SAID);
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                final int st = Pack.state(Home.this);
                Trail.add(Home.this, Pack.describe(Home.this));   // once at open, off the drawing thread
                if (st == Pack.OK) return;
                runOnUiThread(new Runnable() {
                    public void run() {
                        // the file is kept, not deleted: he decides whether to download it again
                        Trail.add(Home.this, Pack.describe(Home.this));
                        setStatus("الحزمة فيها مشكلة");
                        Speak.say(Home.this, "الملف فيه مشكلة");
                        showDownload();
                    }
                });
            }
        }).start();
    }

    private void showDownload() {
        long have = Pack.sizeOnDisk(this);
        boolean partial = have > 0;
        // the same measured figure the first-run card carries, counted in decimal megabytes so the number on
        // screen and the number of bytes on disk are the same number
        // the pack is downloaded from «ادخل», not from the microphone screen: the design has the microphone and his
        // two places and nothing else (Ahmed, 16 December). The line points at where the download lives now.
        setStatus(HomePlan.PACK_LINE);
        if (action != null) action.setVisibility(View.GONE);
        if (stop != null) stop.setVisibility(View.GONE);
        sayOrHold("الحزمة مية وأربعة ميجا، مرة واحدة بس");
    }

    /** One button, one job: fetch the pack, say the progress, then hand the microphone back. */
    private void startPackDownload() {
        if (action != null) {
            action.setEnabled(false);
            action.setVisibility(View.GONE);
        }
        setStatus("بنزّل 0%");
        Speak.say(this, "بنزل");
        if (stop != null) stop.setVisibility(View.VISIBLE);
        new Thread(new Runnable() {
            public void run() {
                final long started = System.currentTimeMillis();
                Pack.download(Home.this, new Pack.Progress() {
                    private int lastSaid;
                    public void onProgress(final long done, final long total) {
                        final int pct = total > 0 ? (int) (done * 100 / total) : 0;
                        final long secs = Math.max(1, (System.currentTimeMillis() - started) / 1000);
                        final double speed = (done / 1048576.0) / secs;
                        runOnUiThread(new Runnable() {
                            public void run() {
                                setStatus("بنزّل " + pct + "% — " + (done / 1000000) + " من " + PackRules.MB_LINE + " — "
                                        + String.format(java.util.Locale.US, "%.1f", speed) + " ميجا/ث");
                            }
                        });
                        if (pct >= lastSaid + 25) {
                            lastSaid = pct;
                            Speak.say(Home.this, "بنزل " + pct + " في المية");
                        }
                    }
                    public void onDone(final boolean ok, final String message) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                if (action != null) action.setEnabled(true);
                                if (stop != null) stop.setVisibility(View.GONE);
                                if (ok) {
                                    setStatus("بيتحقق...");
                                    new Thread(new Runnable() {
                                        public void run() {
                                            final int st = Pack.state(Home.this);
                                            runOnUiThread(new Runnable() {
                                                public void run() {
                                                    if (st == Pack.OK) {
                                                        setStatus("جاهز");
                                                        Speak.say(Home.this, "خلصت التنزيل");
                                                    } else {
                                                        setStatus("الملف ناقص — نزّله تاني");
                                                        Speak.say(Home.this, "الملف ناقص");
                                                        showDownload();
                                                    }
                                                }
                                            });
                                        }
                                    }).start();
                                } else if (message != null && message.contains("وقفت")) {
                                    setStatus("واقف");
                                    Speak.say(Home.this, "وقفت التنزيل");
                                    showDownload();
                                } else {
                                    setStatus("محتاج نت");
                                    Speak.say(Home.this, "محتاج نت");
                                    showDownload();
                                }
                            }
                        });
                    }
                });
            }
        }).start();
    }
}
