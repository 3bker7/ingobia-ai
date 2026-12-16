package ai.ingobia.voice;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

public class MainActivity extends Activity {

    private static final int CREAM = 0xFFF6F0E4;
    private static final int INK = 0xFF141414;
    private static final int MUTED = 0xFF7A7364;
    private static final int SOFT = 0xFFFFFFFF;
    private static final int LINE = 0xFFE2D9C6;
    private static final int GOOD = 0xFF2E7D5B;
    private static final int BAD = 0xFFB03A2E;
    private static final int REQ_PERMS = 1001;

    private TextView statusView;
    private TextView logView;
    private TextView logAll;
    private boolean logOpen;
    private TextView permView;
    private LinearLayout permRows;
    private TextView langButton;
    private TextView engineView;
    private TextView settingsView;
    private final java.util.ArrayList<TextView> permStates = new java.util.ArrayList<TextView>();
    private final java.util.ArrayList<String> permKeys = new java.util.ArrayList<String>();
    private TextView settingsMsg;
    private TextView cloudMsgView;
    private LinearLayout keysBox;
    private TextView packView;
    private TextView packBtn;
    private TextView modelState;
    private TextView modelOut;
    private TextView modelBtn;
    private LinearLayout packCardRef;
    private ScrollView scroll;
    private TextView listenButton;
    private TextView talkButton;
    private TextView micLine;
    private EditText input;
    private String language = "ar-EG";

    public static MainActivity live;

    /**
     * A command handed in by the device workflow, so a run on the emulator exercises the same path the typed text
     * takes. This activity is not exported, so the extra is reachable only from a shell on a userdebug build -
     * never from another app on his phone.
     */
    public static final String EXTRA_RUN = "run";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        live = this;
        // off the drawing thread: the index is a disk read (RESPONSIVENESS 2)
        new Thread(new Runnable() { public void run() { try { AppIndex.warm(MainActivity.this); } catch (Throwable ignored) { } } }).start();
        Apps.cleanOldLearnedNames(this);
        setContentView(buildUi());
        // what happened while no screen was open (a restart, an install) is waiting here, not lost
        String trail = Trail.read(this);
        if (trail.length() > 0) {
            LogBook.seed(trail);
            renderLog();
        }
        askPermissions();
        final String fromShell = fromShell(getIntent());
        if (fromShell != null && fromShell.length() > 0) {
            final String raw = fromShell;
            // on the screen first, so what ran is visible in the screenshot the workflow keeps
            if (input != null) input.setText(raw);
            new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
                public void run() { runCommand(raw); }
            }, 1500);
        }
        setStatus("جاهز");
        updateEngine();
        checkKeyDot(keyDot);
        if (listenButton != null) listenButton.setText(Mic.continuousLabel(continuousOn()));
        if (micLine != null) micLine.setText(Mic.openLine(continuousOn(), false));
    }

    /**
     * The command handed in by the device workflow, decoded.
     *
     * <p>`am start --es` gives the extra one word, so a sentence with spaces arrives cut in pieces - the first
     * attempt had «عن» read as a package name. The workflow therefore sends the command base64 encoded under a
     * `b64:` prefix, and this decodes it. Plain text is still accepted, so a short single-word command works as is.
     */
    static String fromShell(Intent i) {
        if (i == null) return null;
        String v = i.getStringExtra(EXTRA_RUN);
        if (v == null) return null;
        v = v.trim();
        if (v.startsWith("b64:")) {
            try {
                return new String(android.util.Base64.decode(v.substring(4), android.util.Base64.DEFAULT), "UTF-8").trim();
            } catch (Throwable t) {
                return null;
            }
        }
        return v;
    }

    @Override protected void onResume() {
        super.onResume();
        updatePerms();
        refreshCallLogState();
        refreshSettings();
        renderFirstRun();
        // coming back from Settings: the step he is standing on is the useful line, not the old one
        if (walkingThrough != null && settingsMsg != null) {
            String w = walkthrough(walkingThrough);
            if (w.length() > 0) settingsMsg.setText(w);
        }
    }

    @Override protected void onDestroy() {
        if (live == this) live = null;
        super.onDestroy();
    }

    // ---------- UI ----------

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable box(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        p.bottomMargin = dp(bottom);
        return p;
    }


    /**
     * The browsing loop, run from this screen on this phone.
     *
     * <p>What it is for: the loop has been measured on a computer and never on a phone, and the emulator is not a
     * phone - its System UI hung before the app ran. So the phone runs it, and puts the result on the screen where
     * it can be photographed: how many pages it opened, what it ended with, and the failure in plain words.
     *
     * <p>No key anywhere in this path. It opens the page as a person would, waits for the browser to be the app in
     * front, then reads and presses through the accessibility service the phone already has.
     */
    private void runBrowseOnPhone(final TextView report, final boolean walk) {
        report.setVisibility(View.VISIBLE);
        final WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null) {
            report.setText(PhoneReport.noPermission());
            return;
        }
        final String goal = "الذكاء الاصطناعي";
        report.setText("بفتح المتصفح وأبدأ...");
        boolean opened = false;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://ar.wikipedia.org/w/index.php?search=" + Uri.encode(goal)));
            i.setPackage("com.android.chrome");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            opened = true;
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://ar.wikipedia.org/")));
                opened = true;
            } catch (Throwable t2) {
                report.setText("مفيش متصفح على التليفون");
            }
        }
        if (!opened) return;
        new Thread(new Runnable() {
            public void run() {
                // the browser has to be the app in front before a single node is read: the first device attempt read
                // the launcher and called it a page
                for (int i = 0; i < 30; i++) {
                    String front = Live.foreground(svc);
                    if (front != null && front.toLowerCase(java.util.Locale.ROOT).contains("chrome")) break;
                    try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
                }
                String out;
                try {
                    File dir = new File(getFilesDir(), "browse");
                    if (!dir.exists()) dir.mkdirs();
                    LinkStore store = new LinkStore(new File(dir, "links.tsv"));
                    BrainLog brain = new BrainLog(new File(dir, "brain.jsonl"));
                    // the same memory the computer run uses: a press that led nowhere is not pressed again
                    DeadEnds dead = new DeadEnds(new File(dir, "dead.tsv"));
                    AndroidHand hand = new AndroidHand(svc);
                    String chain = "phone-" + System.currentTimeMillis();
                    // the same entry point the computer uses: Loop.run chooses the mode itself. The walk is the
                    // level-one question ("can it keep moving"), so it is its own button.
                    Loop.Result r = walk
                            ? Loop.walk(hand, goal, store, brain, 89, chain, 5, dead)
                            : Loop.run(hand, goal, store, brain, 89, chain);
                    out = walk ? PhoneReport.walk(r) : PhoneReport.of(r);
                } catch (Throwable t) {
                    out = PhoneReport.failed(t);
                }
                final String text = out;
                runOnUiThread(new Runnable() {
                    public void run() {
                        report.setText(text);
                        setStatus(text);
                    }
                });
            }
        }).start();
    }

    private View buildUi() {
        ScrollView sc = new ScrollView(this);
        scroll = sc;
        sc.setBackgroundColor(CREAM);
        sc.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(18), dp(26), dp(18), dp(34));
        sc.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // the header: a dot that says whether the saved key really works, and the switch for the route
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        final TextView dot = label("●", 20, MUTED, true);
        keyDot = dot;
        dot.setPadding(0, 0, dp(8), 0);
        dot.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setStatus(keyDotWhy);
                // the same safe detail as «تشخيص»: status and provider code, never any key text
                final String id = getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_provider", "groq");
                final String base = getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_base", "");
                final String model = getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_model", "");
                new Thread(new Runnable() {
                    public void run() {
                        final Cloud.Result r = Cloud.diagnose(MainActivity.this, Providers.resolve(id, base), model, KeyRing.key(MainActivity.this));
                        runOnUiThread(new Runnable() {
                            public void run() {
                                Trail.add(MainActivity.this, "المفتاح: " + r.text);
                                setStatus(r.text);
                            }
                        });
                    }
                }).start();
            }
        });
        header.addView(dot);
        header.addView(label("المفتاح", 13, MUTED, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView routeSwitch = label(cloudRouteOn() ? "الطريق الأونلاين: مفتوح" : "الطريق الأونلاين: مقفول", 13, SOFT, true);
        routeSwitch.setPadding(dp(10), dp(6), dp(10), dp(6));
        routeSwitch.setBackground(box(INK, 10, 0));
        routeSwitch.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !cloudRouteOn();
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("cloud_route_on", now).commit();
                routeSwitch.setText(now ? "الطريق الأونلاين: مفتوح" : "الطريق الأونلاين: مقفول");
                setStatus(now ? Route.ON_SAID : Route.OFF_SAID);
                checkKeyDot(dot);
            }
        });
        header.addView(routeSwitch);
        // the lookup's own switch, next to the route's: a question may go to the internet, and the moment he
        // wants it to stop, this is the switch that stops it. It is not hidden in a submenu.
        final TextView lookupSwitch = label(lookupOn() ? "البحث على النت: مفتوح" : "البحث على النت: مقفول",
                13, SOFT, true);
        lookupSwitch.setPadding(dp(10), dp(6), dp(10), dp(6));
        lookupSwitch.setBackground(box(INK, 10, 0));
        LinearLayout.LayoutParams lkp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lkp.leftMargin = dp(8);
        lookupSwitch.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !lookupOn();
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("lookup_on", now).commit();
                lookupSwitch.setText(now ? "البحث على النت: مفتوح" : "البحث على النت: مقفول");
                setStatus(now ? "البحث على النت مفتوح — السؤال بيطلع من التليفون وبيقولك جوابه منين"
                        : "البحث على النت مقفول — مفيش سؤال بيطلع من التليفون");
            }
        });
        header.addView(lookupSwitch, lkp);
        TextView logBtn = label("اللوج", 13, SOFT, true);
        logBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        logBtn.setBackground(box(INK, 10, 0));
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lbp.leftMargin = dp(8);
        logBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try { startActivity(new Intent(MainActivity.this, LogPage.class)); }
                catch (Throwable t) { setStatus("مش قادر أفتح اللوج"); }
            }
        });
        header.addView(logBtn, lbp);
        root.addView(header, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        root.addView(label("إعدادات إنجوبيا", 28, INK, true));
        TextView sub = label("كل حاجة تقنية هنا — الشاشة الأساسية للكلام بس", 14, MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);
        statusView = label("", 14, INK, false);
        statusView.setPadding(0, dp(6), 0, dp(10));
        root.addView(statusView);

        // typed input
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        input = new EditText(this);
        input.setHint("أو اكتب الأمر هنا");
        input.setTextSize(15);
        input.setTextColor(INK);
        input.setHintTextColor(0xFF9C9584);
        input.setBackground(box(SOFT, 16, LINE));
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setSingleLine(true);
        input.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = label("نفّذ", 15, SOFT, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(box(INK, 16, 0));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(dp(74), dp(48));
        glp.leftMargin = dp(8);
        row.addView(go, glp);
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String s = input.getText().toString().trim();
                if (s.length() > 0) runCommand(s);
            }
        });

        root.addView(row, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 16));

        // The loop on this phone, with a report he can photograph.
        // No key, no emulator: the emulator's System UI hung before the app ever ran (14 December, two runs, zero
        // INGOBIA_BROWSE lines), so the only honest way to measure the phone is on the phone. The report says how
        // many pages it opened, what it ended with, and the error in plain words when it fails.
        final TextView browseBtn = label("اسأل على المتصفح (الحلقة كلها)", 16, SOFT, true);
        browseBtn.setGravity(Gravity.CENTER);
        browseBtn.setBackground(box(INK, 16, 0));
        root.addView(browseBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 10));
        final TextView walkBtn = label("امشي خمس صفحات", 15, INK, true);
        walkBtn.setGravity(Gravity.CENTER);
        walkBtn.setBackground(box(SOFT, 16, LINE));
        root.addView(walkBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(48), 0, 10));
        final TextView browseReport = label("", 15, INK, false);
        browseReport.setBackground(box(SOFT, 14, LINE));
        browseReport.setPadding(dp(14), dp(12), dp(14), dp(12));
        browseReport.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        browseReport.setVisibility(View.GONE);
        root.addView(browseReport, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 16));
        browseBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                runBrowseOnPhone(browseReport, false);
            }
        });
        walkBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                runBrowseOnPhone(browseReport, true);
            }
        });

        // language
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setGravity(Gravity.CENTER_VERTICAL);
        langRow.addView(label("لغة السماع:", 13, MUTED, false));
        langButton = label("عربي", 13, INK, true);
        langButton.setGravity(Gravity.CENTER);
        langButton.setBackground(box(SOFT, 12, LINE));
        langButton.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.leftMargin = dp(8);
        langRow.addView(langButton, llp);
        langButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (language.equals("ar-EG")) {
                    language = "en-US";
                    langButton.setText("English");
                } else {
                    language = "ar-EG";
                    langButton.setText("عربي");
                }
                appendLog("لغة السماع: " + (language.equals("ar-EG") ? "عربي" : "English"));
            }
        });
        root.addView(langRow, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6));

        engineView = label("", 12, MUTED, false);
        engineView.setPadding(0, 0, 0, 12);
        root.addView(engineView);

        // the microphone is closed until he presses: «اتكلم» is the only way in, and letting go closes it again
        talkButton = label(Mic.HOLD, 24, SOFT, true);
        talkButton.setGravity(Gravity.CENTER);
        talkButton.setBackground(box(INK, 20, 0));
        talkButton.setPadding(dp(12), dp(28), dp(12), dp(28));
        talkButton.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                int what = e.getAction();
                if (what == MotionEvent.ACTION_DOWN) { startTalk(); return true; }
                if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) { stopTalk(); return true; }
                return false;
            }
        });
        root.addView(talkButton, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8));

        micLine = label(Mic.openLine(false, false), 13, MUTED, false);
        micLine.setPadding(0, 0, 0, 12);
        root.addView(micLine);

        listenButton = label(Mic.continuousLabel(false), 15, SOFT, true);
        listenButton.setGravity(Gravity.CENTER);
        listenButton.setBackground(box(INK, 16, 0));
        listenButton.setPadding(dp(12), dp(14), dp(12), dp(14));
        listenButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 61);
                }
                if (Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 62);
                }
                toggleListening();
            }
        });
        root.addView(listenButton, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6));

        TextView micWarn = label(Mic.WARN, 12, MUTED, false);
        micWarn.setPadding(0, 0, 0, 16);
        root.addView(micWarn);

        // examples
        root.addView(label("أمثلة — دوس على أي واحد", 13, MUTED, true));
        String[] examples = {
            "اتصل على محمود",
            "افتح واتساب",
            "انشر حالة صلي على النبي",
            "ابعت واتس لمحمود يقول أنا في الطريق",
            "open instagram",
            "call Mahmoud",
            "مين آخر حد كلمني",
            "المكالمات اللي مردتش عليها",
            "شغل سورة البقرة",
            "دور في يوتيوب على قرآن"
        };
        for (int i = 0; i < examples.length; i++) {
            final String ex = examples[i];
            TextView chip = label(ex, 14, INK, false);
            chip.setBackground(box(SOFT, 14, LINE));
            chip.setPadding(dp(14), dp(11), dp(14), dp(11));
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { runCommand(ex); }
            });
            root.addView(chip, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 6, 0));
        }

        // permissions card
        LinearLayout permCard = new LinearLayout(this);
        permCard.setOrientation(LinearLayout.VERTICAL);
        permCard.setBackground(box(SOFT, 22, LINE));
        permCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        permCard.addView(label("الصلاحيات", 14, INK, true));
        permView = label("", 13, MUTED, false);
        permView.setPadding(0, dp(8), 0, dp(10));
        permCard.addView(permView);
        // the rows, each with the one press that fixes it: a list that says "press this" without a press is
        // worse than a list that only tells him
        permRows = new LinearLayout(this);
        permRows.setOrientation(LinearLayout.VERTICAL);
        permCard.addView(permRows);

        TextView acc = label("تشغيل صلاحية نشر الحالة", 14, SOFT, true);
        acc.setGravity(Gravity.CENTER);
        acc.setBackground(box(INK, 14, 0));
        acc.setPadding(dp(12), dp(12), dp(12), dp(12));
        acc.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                    setStatus("فعّل «إنجوبيا AI» من قائمة خدمات الوصول");
                } catch (Throwable t) {
                    setStatus(Shortcuts.manualAccessibility(MainActivity.this));
                }
            }
        });
        permCard.addView(acc, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6));

        TextView accHint = label("لو المفتاح مش بيتفعّل: الإعدادات › التطبيقات › إنجوبيا AI › النقط الثلاثة › «السماح بالإعدادات المقيدة»، وبعدها ارجع للشاشة دي وشغّله.", 11, MUTED, false);
        accHint.setPadding(dp(2), 0, dp(2), dp(8));
        permCard.addView(accHint);

        TextView micPerm = label("إذن المايك وجهات الاتصال", 14, INK, true);
        micPerm.setGravity(Gravity.CENTER);
        micPerm.setBackground(box(CREAM, 14, LINE));
        micPerm.setPadding(dp(12), dp(12), dp(12), dp(12));
        micPerm.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askPermissions(); }
        });
        permCard.addView(micPerm, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8));

        TextView voiceSettings = label("إعدادات الصوت واللغة", 14, INK, true);
        voiceSettings.setGravity(Gravity.CENTER);
        voiceSettings.setBackground(box(CREAM, 14, LINE));
        voiceSettings.setPadding(dp(12), dp(12), dp(12), dp(12));
        voiceSettings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));
                } catch (Throwable t) {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Throwable t2) { }
                }
            }
        });
        permCard.addView(voiceSettings, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));

        root.addView(permCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 16));

        // permissions, one row each: plain name, live state, and a button that opens its screen
        LinearLayout setCard = new LinearLayout(this);
        setCard.setOrientation(LinearLayout.VERTICAL);
        setCard.setBackground(box(SOFT, 20, LINE));
        setCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        setCard.addView(label("الصلاحيات والإعدادات", 14, INK, true));
        TextView setHint = label("كل سطر بيوريك مفعّل ولا مقفول، والزرار بيفتح شاشته", 11, MUTED, false);
        setHint.setPadding(0, dp(4), 0, dp(10));
        setCard.addView(setHint);
        settingsMsg = label("", 11, MUTED, false);
        settingsMsg.setPadding(0, dp(8), 0, 0);

        final String[][] rows = {
                {"mic", "المايك — يسمعك"},
                {"contacts", "جهات الاتصال — يلاقي الاسم"},
                {"call", "الاتصال — يعمل مكالمة"},
                {"calllog", "سجل المكالمات — آخر متصل"},
                {"phonestate", "حالة التليفون — يقول مين بيتصل"},
                {"notif", "الإشعارات — يفضل شغال"},
                {"a11y", "إمكانية الوصول — ينشر الحالة"},
                {"battery", "إعفاء البطارية — مايتقفلش"},
                {"auto", "التشغيل التلقائي — بيرجّع البرنامج لوحده لو النظام قفله، مش بيعمل حاجة من نفسه"}
        };
        permKeys.clear();
        permStates.clear();
        for (int i = 0; i < rows.length; i++) {
            final String key = rows[i][0];
            LinearLayout permRow = new LinearLayout(this);
            permRow.setOrientation(LinearLayout.HORIZONTAL);
            permRow.setGravity(Gravity.CENTER_VERTICAL);
            permRow.setPadding(0, dp(7), 0, dp(7));

            TextView name = label(rows[i][1], 13, INK, false);
            permRow.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView state = label("", 12, MUTED, true);
            state.setPadding(dp(6), 0, dp(8), 0);
            permRow.addView(state);
            permKeys.add(key);
            permStates.add(state);

            TextView open = label("google".equals(key) ? "شغّل/اقفل" : "افتح", 13, SOFT, true);
            open.setGravity(Gravity.CENTER);
            open.setBackground(box(INK, 10, 0));
            open.setPadding(dp(14), dp(9), dp(14), dp(9));
            open.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onShortcut(key); }
            });
            permRow.addView(open);
            setCard.addView(permRow);
        }
        setCard.addView(settingsMsg, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 10, 0));
        root.addView(setCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));
        refreshSettings();
        renderFirstRun();

        // offline pack card
        LinearLayout packCard = new LinearLayout(this);
        packCard.setOrientation(LinearLayout.VERTICAL);
        packCard.setBackground(box(SOFT, 20, LINE));
        packCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        packCard.addView(label("موديل ويسبر (30.7 ميجا) — اختياري", 14, INK, true));
        final Speech.State speech = Speech.of(VoskPack.ready(this), android.os.Build.VERSION.SDK_INT);
        TextView speechLine = label(speech.sentence
                + (speech.offline() ? "" : "\n" + Speech.installPath(false)), 12, MUTED, false);
        speechLine.setPadding(0, dp(4), 0, dp(6));
        packCard.addView(speechLine);
        packView = label("", 12, MUTED, false);
        packView.setPadding(0, dp(6), 0, dp(10));
        packCard.addView(packView);
        packBtn = label("نزّل موديل ويسبر (30.7 ميجا)", 15, SOFT, true);
        packBtn.setGravity(Gravity.CENTER);
        packBtn.setBackground(box(INK, 14, 0));
        packBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        packCard.addView(packBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        packBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onPackButton(); }
        });
        packCardRef = packCard;
        root.addView(packCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));
        refreshPack();

        // ---- the search card: one card, the backend state, the Tavily key, and what works without one
        LinearLayout searchCard = new LinearLayout(this);
        searchCard.setOrientation(LinearLayout.VERTICAL);
        searchCard.setBackground(box(SOFT, 20, LINE));
        searchCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        searchCard.addView(label("البحث", 14, INK, true));
        final boolean hasTavily = Search.tavilyKey(this).length() > 0;
        final TextView searchState = label(hasTavily
                ? "بيدور دلوقتي بـ Tavily — أول نتيجتين بنصهم"
                : "بيدور دلوقتي على ويكيبيديا — من غير مفتاح", 12, INK, false);
        searchState.setPadding(0, dp(4), 0, dp(6));
        searchCard.addView(searchState);
        TextView searchWhat = label("من غير مفتاح: سؤال زي «مين رئيس مصر» بيتقال جوابه ومعاه مصدره. بمفتاح Tavily: بيجيب نص أول نتيجتين", 11, MUTED, false);
        searchWhat.setPadding(0, 0, 0, dp(8));
        searchCard.addView(searchWhat);
        final android.widget.EditText tavilyField = new android.widget.EditText(this);
        tavilyField.setHint("مفتاح Tavily (اختياري)");
        tavilyField.setTextSize(12);
        tavilyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tavilyField.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        searchCard.addView(tavilyField, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(6)));
        TextView tavilySave = label("احفظ مفتاح البحث", 14, SOFT, true);
        tavilySave.setGravity(Gravity.CENTER);
        tavilySave.setBackground(box(INK, 12, 0));
        tavilySave.setPadding(dp(12), dp(10), dp(12), dp(10));
        tavilySave.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String typed = tavilyField.getText().toString().trim();
                boolean ok = Search.saveTavilyKey(MainActivity.this, typed);
                if (!ok) {
                    setStatus("المفتاح ماتخزنش — جرّب تاني");
                    return;
                }
                boolean now = Search.tavilyKey(MainActivity.this).length() > 0;
                searchState.setText(now ? "بيدور دلوقتي بـ Tavily — أول نتيجتين بنصهم"
                        : "بيدور دلوقتي على ويكيبيديا — من غير مفتاح");
                tavilyField.setText("");
                setStatus(now ? "مفتاح البحث اتخزن" : "مفتاح البحث اتشال — هيدور على ويكيبيديا");
            }
        });
        searchCard.addView(tavilySave, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        root.addView(searchCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        // does the downloaded model actually work on this phone? one press, real engine, real audio
        LinearLayout modelCard = new LinearLayout(this);
        modelCard.setOrientation(LinearLayout.VERTICAL);
        modelCard.setBackground(box(SOFT, 20, LINE));
        modelCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        modelCard.addView(label("الموديل على التليفون ده", 14, INK, true));
        modelState = label("", 13, INK, false);
        modelState.setPadding(0, dp(6), 0, dp(10));
        modelCard.addView(modelState);
        modelBtn = label("جرّب الموديل", 15, SOFT, true);
        modelBtn.setGravity(Gravity.CENTER);
        modelBtn.setBackground(box(INK, 14, 0));
        modelBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        modelBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { runModelTest(); }
        });
        modelCard.addView(modelBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        modelOut = label("", 12, MUTED, false);
        modelOut.setPadding(0, dp(10), 0, 0);
        modelCard.addView(modelOut);
        root.addView(modelCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));
        refreshModelState();

        // ---- cloud key box: his own API key, his own model, nothing automatic
        LinearLayout cloudCard = new LinearLayout(this);
        cloudCard.setOrientation(LinearLayout.VERTICAL);
        cloudCard.setBackground(box(SOFT, 20, LINE));
        cloudCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        cloudCard.addView(label("موديل بمفتاحك", 14, INK, true));
        TextView onlyTest = label("ده للتجربة بس — مش بيسمع ومش بينفذ أي أمر", 12, MUTED, false);
        onlyTest.setPadding(0, dp(2), 0, dp(6));
        cloudCard.addView(onlyTest);
        final TextView cloudMsg = label(cloudSummary(), 12, MUTED, false);
        cloudMsg.setPadding(0, dp(4), 0, dp(8));
        cloudCard.addView(cloudMsg);
        cloudMsgView = cloudMsg;

        // every key he saved, in one list: tap one to use it, «حذف» to drop it, and one button for all of them
        keysBox = new LinearLayout(this);
        keysBox.setOrientation(LinearLayout.VERTICAL);
        keysBox.setPadding(0, 0, 0, dp(8));
        cloudCard.addView(keysBox);
        renderKeys();

        LinearLayout provRow = new LinearLayout(this);
        provRow.setOrientation(LinearLayout.HORIZONTAL);
        final java.util.List<TextView> provBtns = new java.util.ArrayList<TextView>();
        final java.util.List<String> provIds = java.util.Arrays.asList("gemini", "groq", "nvidia", "custom");
        final java.util.List<String> provNames = java.util.Arrays.asList("Gemini", "Groq", "Nvidia", "آخر");
        final String[] chosenProv = {getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_provider", "groq")};
        for (int i = 0; i < provIds.size(); i++) {
            final String id = provIds.get(i);
            TextView b = label(provNames.get(i), 12, SOFT, true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(10), dp(8), dp(10), dp(8));
            b.setBackground(box(id.equals(chosenProv[0]) ? INK : 0x00000000, 10, id.equals(chosenProv[0]) ? 0 : LINE));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    chosenProv[0] = id;
                    android.content.SharedPreferences.Editor ed = getSharedPreferences("ingobia", MODE_PRIVATE).edit();
                    ed.putString("cloud_provider", id);
                    // a built-in provider must not keep a gateway base behind it, or the key goes to the wrong server
                    if (!"custom".equals(id)) {
                        ed.remove("cloud_base");
                        if (baseRef[0] != null) {
                            selfEdit = true;
                            baseRef[0].setText("");
                            selfEdit = false;
                        }
                    }
                    ed.remove("key_ok_at");     // a different provider is a different question
                    ed.commit();
                    for (int j = 0; j < provBtns.size(); j++) {
                        boolean on = provIds.get(j).equals(id);
                        provBtns.get(j).setBackground(box(on ? INK : 0x00000000, 10, on ? 0 : LINE));
                        provBtns.get(j).setTextColor(on ? SOFT : MUTED);
                    }
                    cloudMsg.setText("الشركة: " + provNames.get(provIds.indexOf(id)) + (id.equals("custom") ? " — اكتب العنوان كامل" : ""));
                }
            });
            provBtns.add(b);
            LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpB.setMargins(dp(3), 0, dp(3), 0);
            provRow.addView(b, lpB);
        }
        cloudCard.addView(provRow, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));

        final android.widget.EditText keyField = new android.widget.EditText(this);
        keyField.setHint("الزق المفتاح هنا");
        keyField.setTextSize(12);
        keyField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyField.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        cloudCard.addView(keyField, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));
        // the trade, said plainly and next to the key: no PIN, no unlock, and therefore no lock on the key
        TextView keyLock = label("المفتاح بيشتغل والتليفون مقفول، عشان تقدر تكلمه من غير ما تفتحه", 11, MUTED, false);
        keyLock.setPadding(0, 0, 0, dp(8));
        cloudCard.addView(keyLock);

        final android.widget.EditText labelField = new android.widget.EditText(this);
        labelField.setHint("اسم قصير للمفتاح (اختياري) — مثلاً: جروق شخصي");
        labelField.setTextSize(12);
        cloudCard.addView(labelField, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(6)));

        final android.widget.EditText baseField = new android.widget.EditText(this);
        baseRef[0] = baseField;
        baseField.setHint("عنوان OpenAI-compatible (اختياري)");
        baseField.setTextSize(12);
        cloudCard.addView(baseField, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(6)));

        final android.widget.EditText modelField = new android.widget.EditText(this);
        modelField.setHint("أو اكتب اسم الموديل بإيدك");
        modelField.setTextSize(12);
        cloudCard.addView(modelField, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(6)));

        final java.util.List<String> models = new java.util.ArrayList<String>();
        final int[] modelAt = {0};
        final TextView modelLine = label("الموديل: -", 12, MUTED, false);
        modelLine.setPadding(0, dp(8), 0, dp(6));
        cloudCard.addView(modelLine);
        // a changed key or base means the old list is not his provider's list any more
        android.text.TextWatcher stale = new android.text.TextWatcher() {
            public void afterTextChanged(android.text.Editable e) {
                if (selfEdit) return;      // the app clearing the field after a save is not a new key
                models.clear();
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().remove("cloud_models").commit();
                modelLine.setText("الموديل: هات القايمة تاني بعد ما تغيّر المفتاح أو العنوان");
                modelLine.setTextColor(MUTED);
            }
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
        };
        keyField.addTextChangedListener(stale);
        baseField.addTextChangedListener(stale);


        LinearLayout cloudRow = new LinearLayout(this);
        cloudRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView getModels = label("هات الموديلات", 13, SOFT, true);
        TextView tryBtn = label("جرّب الموديل", 13, SOFT, true);
        TextView nextModel = label("اختار الموديل", 13, SOFT, true);
        TextView wipeKey = label("امسح المفتاح", 13, SOFT, true);
        TextView diag = label("تشخيص", 13, SOFT, true);
        TextView[] btns = {getModels, tryBtn, nextModel, wipeKey, diag};
        for (int i = 0; i < btns.length; i++) {
            btns[i].setGravity(Gravity.CENTER);
            btns[i].setBackground(box(INK, 10, 0));
            btns[i].setPadding(dp(8), dp(9), dp(8), dp(9));
            LinearLayout.LayoutParams lpB = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpB.setMargins(dp(3), 0, dp(3), 0);
            cloudRow.addView(btns[i], lpB);
        }
        cloudCard.addView(cloudRow);

        getModels.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                press("هات الموديلات");
                saveCloud(chosenProv[0], baseField.getText().toString().trim(), "");
                getModels.setEnabled(false);
                cloudMsg.setText("بيجيب الموديلات…");
                feedback("هات الموديلات");
                stillWorking(cloudMsg, "هات الموديلات");
                final String typed = keyField.getText().toString().trim();
                final Providers.Provider p = provider(chosenProv[0], baseField.getText().toString().trim());
                new Thread(new Runnable() {
                    public void run() {
                        // the key is read here, off the UI thread: the Keystore call does not block the screen
                        final String key = typed.length() > 0 ? typed : KeyRing.key(MainActivity.this);
                        final Cloud.Result r = Cloud.listModels(MainActivity.this, p, key);
                        runOnUiThread(new Runnable() {
                            public void run() {
                                getModels.setEnabled(true);
                                result("هات الموديلات", r.ok ? "جاب الموديلات" : r.text);
                                if (r.ok) {
                                    // a list that came back is the proof: the chip must not stay red after it
                                    chip(keyDot, "المفتاح: شغال", GOOD);
                                    getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                                            .putLong("key_ok_at", System.currentTimeMillis()).commit();
                                }
                                if (!r.ok) {
                                    // the reason belongs on the card, not only in the log under it
                                    modelLine.setText("الموديل: مفيش — " + r.text);
                                    modelLine.setTextColor(BAD);
                                    cloudMsg.setText(r.text);
                                    return;
                                }
                                models.clear();
                                String[] lines = r.text.split("\n");
                                for (int i = 0; i < lines.length; i++) if (lines[i].trim().length() > 0) models.add(lines[i].trim());
                                modelAt[0] = 0;
                                String smallest = Providers.smallest(models);
                                for (int i = 0; i < models.size(); i++) if (models.get(i).equals(smallest)) modelAt[0] = i;
                                modelLine.setText("الموديل: " + models.get(modelAt[0]) + "  (من " + models.size() + ")");
                                modelLine.setTextColor(INK);
                                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putString("cloud_model", models.get(modelAt[0])).commit();
                                cloudMsg.setText(Providers.pickReason(smallest) + " — تقدر تغيّره من «اختار الموديل»");
                                // the list is kept so the picker works after leaving and coming back
                                StringBuilder all = new StringBuilder();
                                for (int i = 0; i < models.size(); i++) { if (i > 0) all.append('\n'); all.append(models.get(i)); }
                                getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                                        .putString("cloud_models", all.toString()).commit();
                                // one add, three answers. Calling it twice would put two copies of the same key
                                // in the list, which is a different defect from the one being fixed here.
                                int added = keyField.getText().toString().trim().length() > 0
                                        ? KeyRing.add(MainActivity.this, labelField.getText().toString(), chosenProv[0],
                                            baseField.getText().toString().trim(), modelField.getText().toString().trim(), key)
                                        : KeyRing.ADD_FAILED;
                                if (added == KeyRing.ADD_OK) {
                                    selfEdit = true;
                                    keyField.setText("");
                                    selfEdit = false;
                                    cloudMsg.setText(cloudSummary());
                                    renderKeys();
                                    // a new key starts from zero: nothing it inherits may say it already works
                                    getSharedPreferences("ingobia", MODE_PRIVATE).edit().remove("key_ok_at").commit();
                                    checkKeyDot(keyDot);
                                    boolean told = getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("key_notice_shown", false);
                                    if (!told) {
                                        // said once, in plain words: this is the change from "nothing automatic"
                                        getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("key_notice_shown", true).commit();
                                        android.app.AlertDialog.Builder d = new android.app.AlertDialog.Builder(MainActivity.this);
                                        d.setTitle("حاجة لازم تعرفها");
                                        d.setMessage("بما إن فيه مفتاح، كلامك هيطلع من التليفون للموديل لوحده كل مرة يكون فيه نت، عشان يفهمك أحسن.\n\nلو مش عايز، امسح المفتاح أو اقفل «الطريق الأونلاين» من فوق، ويفضل يسمع ويفهم محلي عادي.");
                                        d.setPositiveButton("فهمت", null);
                                        d.show();
                                    }
                                } else if (added == KeyRing.ADD_SAVED_NO_PROVIDER) {
                                    // it saved but the app does not know its provider: from his side that is the same
                                    // failure - a key that looks saved and a cloud feature that is dead
                                    renderKeys();
                                    cloudMsg.setText("المفتاح اتحفظ بس المزوّد ماظبطش — اختاره من الإعدادات");
                                } else if (keyField.getText().toString().trim().length() > 0) {
                                    // the key did not save: the list is full or the phone's keystore refused it.
                                    // The sentence says what to do, because everything that depends on the key is
                                    // dead while this screen still looks ready.
                                    cloudMsg.setText("المفتاح ماتحفظش — الصقه تاني");
                                }
                            }
                        });
                    }
                }).start();
            }
        });
        tryBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                press("جرّب الموديل");
                saveCloud(chosenProv[0], baseField.getText().toString(), modelField.getText().toString());
                tryBtn.setEnabled(false);
                cloudMsg.setText("بيبعت للموديل…");
                feedback("جرّب الموديل");
                stillWorking(cloudMsg, "جرّب الموديل");
                final String typed = keyField.getText().toString().trim();
                final Providers.Provider p = provider(chosenProv[0], baseField.getText().toString().trim());
                // a name he typed is sent exactly as typed: never checked against the list, never rewritten
                final String typedModel = modelField.getText().toString().trim();
                final String model = typedModel.length() > 0 ? typedModel
                        : (models.isEmpty() ? "" : models.get(modelAt[0]));
                new Thread(new Runnable() {
                    public void run() {
                        final String key = typed.length() > 0 ? typed : KeyRing.key(MainActivity.this);
                        final Cloud.Result r = Cloud.chat(MainActivity.this, p, model, key, "قل: تمام");
                        runOnUiThread(new Runnable() {
                            public void run() {
                                tryBtn.setEnabled(true);
                                result("جرّب الموديل", r.ok ? "رد" : r.text);
                                cloudMsg.setText(r.ok ? ("رد الموديل: " + r.text) : ("مش راضي: " + r.text));
                                // only the outcome goes to disk: a provider's own text can echo part of the key
                                Trail.add(MainActivity.this, "تجربة الموديل (" + p.id + "، " + model + "): " + (r.ok ? "نجح" : "فشل — " + r.text));
                            }
                        });
                    }
                }).start();
            }
        });
        diag.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                press("تشخيص");
                diag.setEnabled(false);
                cloudMsg.setText("بيشخّص…");
                feedback("تشخيص");
                stillWorking(cloudMsg, "تشخيص");
                final String typed = modelField.getText().toString().trim();
                final String baseNow = baseField.getText().toString().trim();
                final Providers.Provider p = provider(chosenProv[0], baseNow);
                final String picked = typed.length() > 0 ? typed
                        : (models.isEmpty() ? getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_model", "") : models.get(modelAt[0]));
                new Thread(new Runnable() {
                    public void run() {
                        final String key = keyField.getText().toString().trim().length() > 0
                                ? keyField.getText().toString().trim() : KeyRing.key(MainActivity.this);
                        final Cloud.Result r = Cloud.diagnose(MainActivity.this, p, picked, key);
                        runOnUiThread(new Runnable() {
                            public void run() {
                                diag.setEnabled(true);
                                // the record goes to the trail so «كل اللوج» carries it in one tap
                                Trail.add(MainActivity.this, "تشخيص (" + p.id + "): " + r.text);
                                cloudMsg.setText(r.text);
                                result("تشخيص", r.ok ? "الموديل رد" : "فشل");
                            }
                        });
                    }
                }).start();
            }
        });

        nextModel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (models.isEmpty()) { cloudMsg.setText("هات الموديلات الأول"); return; }
                // every model the last fetch returned, with the one picked for him marked as the default
                final String auto = Providers.smallest(models);
                // the one he is on goes to the top, then everything the provider returned, in full
                final java.util.List<String> ordered = new java.util.ArrayList<String>();
                String current = models.get(modelAt[0]);
                ordered.add(current);
                for (int i = 0; i < models.size(); i++) if (!models.get(i).equals(current)) ordered.add(models.get(i));
                final String[] items = new String[ordered.size()];
                for (int i = 0; i < ordered.size(); i++) {
                    String id = ordered.get(i);
                    boolean isDefault = id.equals(auto);
                    items[i] = id + (isDefault ? "  — الافتراضي" : "") + (i == 0 ? "  ✓ (المختار دلوقتي)" : "");
                }
                final int checked = 0;
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("اختار الموديل")
                        .setSingleChoiceItems(items, checked, new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int which) {
                                String picked = ordered.get(which);
                                modelAt[0] = models.indexOf(picked);
                                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putString("cloud_model", picked).commit();
                                modelLine.setText("الموديل: " + picked + "  (من " + models.size() + ")");
                                modelLine.setTextColor(INK);
                                cloudMsg.setText("الموديل اتغير — «جرّب الموديل» يتأكد");
                                d.dismiss();
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
        wipeKey.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // this button deletes the key in use, not every key: the list below is where all of them go
                String id = KeyRing.selectedId(MainActivity.this);
                if (id.length() == 0) {
                    KeyVault.clear(MainActivity.this);      // the older single key, if it is still there
                    cloudMsg.setText("مفيش مفتاح في الاستخدام");
                    return;
                }
                KeyRing.delete(MainActivity.this, id);
                keyField.setText("");
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().remove("key_ok_at").commit();
                cloudMsg.setText(cloudSummary());
                Trail.add(MainActivity.this, "المستخدم مسح المفتاح اللي في الاستخدام");
                renderKeys();
            }
        });
        root.addView(callLogPermCard(), lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 14, 0));
        root.addView(cloudCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));
        root.addView(captureCard(), lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        // ---- self test: proves the chain and leaves a playable recording
        LinearLayout testCard = new LinearLayout(this);
        testCard.setOrientation(LinearLayout.VERTICAL);
        testCard.setBackground(box(SOFT, 20, LINE));
        testCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        testCard.addView(label("اختبر المسار كامل", 14, INK, true));
        final TextView testOut = label("دوس واتكلم: بيسمع، بيسجل الملف، ويقول هيتنفذ إيه", 12, MUTED, false);
        testOut.setPadding(0, dp(6), 0, dp(8));
        testCard.addView(testOut);
        TextView testBtn = label("ابدأ الاختبار", 14, SOFT, true);
        testBtn.setGravity(Gravity.CENTER);
        testBtn.setBackground(box(INK, 12, 0));
        testBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        testBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                testOut.setText("بسمع...");
                SelfTest.run(MainActivity.this, "", new SelfTest.Report() {
                    public void onStep(final String line) {
                        runOnUiThread(new Runnable() { public void run() { testOut.setText(testOut.getText() + "\n" + line); } });
                    }
                    public void onDone(final String line) {
                        runOnUiThread(new Runnable() { public void run() { testOut.setText(testOut.getText() + "\n" + line); } });
                    }
                });
            }
        });
        testCard.addView(testBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        root.addView(testCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        // engine card: what would listen right now, and the learned names he can clear
        LinearLayout engCard = new LinearLayout(this);
        engCard.setOrientation(LinearLayout.VERTICAL);
        engCard.setBackground(box(SOFT, 20, LINE));
        engCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        engCard.addView(label("المحرك", 14, INK, true));
        // the line follows the engine that will really listen, not the one we wish for
        String engineLine;
        if (Apps.localEngineActive(this)) {
            engineLine = "بيسمع دلوقتي: محلي (Vosk) — من غير نت";
        } else if (Pack.ready(this) && EnginePick.WHISPER.equals(Apps.chosenEngine(this))) {
            engineLine = "بيسمع دلوقتي: محلي (ويسبر)";
        } else if (Pack.ready(this)) {
            engineLine = "بيسمع دلوقتي: محلي (ويسبر) — حزمة فوسك العربي مش نازلة";
        } else {
            engineLine = "مفيش حزمة نازلة — نزّل واحدة من الاتنين عشان يسمع من غير نت";
        }
        TextView engView = label(engineLine, 13, MUTED, false);
        engView.setPadding(0, dp(6), 0, dp(10));
        engCard.addView(engView);
        TextView forgetBtn = label("امسح الأسماء المتعلمة", 14, SOFT, true);
        forgetBtn.setGravity(Gravity.CENTER);
        forgetBtn.setBackground(box(INK, 12, 0));
        forgetBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        forgetBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int n = AppIndex.forgetAll(MainActivity.this);
                Trail.add(MainActivity.this, "مسح الأسماء المتعلمة: " + n);
                setStatus("مسحت " + n + " اسم متعلم");
            }
        });
        engCard.addView(forgetBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));

        // the pack is only ever fetched by this button: nothing downloads on its own
        final boolean voskNow = VoskPack.readyCached(this, null);
        final TextView packState = label(voskNow ? "حزمة فوسك العربي موجودة (104 ميجا)" : "حزمة فوسك العربي — بنشوف لو نازلة…", 12, MUTED, false);
        packState.setPadding(0, 0, 0, dp(6));
        engCard.addView(packState);
        TextView voskBtn = label(voskNow ? "امسح حزمة فوسك" : "نزّل حزمة فوسك", 14, SOFT, true);
        voskBtn.setGravity(Gravity.CENTER);
        voskBtn.setBackground(box(INK, 12, 0));
        voskBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        final TextView voskBtnRef = voskBtn;
        // the answer arrives after the screen is up, so building the screen never walks the disk
        VoskPack.warm(this, new Runnable() {
            public void run() {
                boolean ok = VoskPack.readyCached(MainActivity.this, null);
                packState.setText(ok ? "حزمة فوسك العربي موجودة (104 ميجا)" : "حزمة فوسك العربي مش نازلة (104 ميجا)");
                voskBtnRef.setText(ok ? "امسح حزمة فوسك" : "نزّل حزمة فوسك");
                updateEngine();
            }
        });
        voskBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (VoskPack.ready(MainActivity.this)) {
                    Trail.add(MainActivity.this, "مسح حزمة فوسك من الزرار");
                    deleteTree(VoskPack.modelsRoot(MainActivity.this));
                    getSharedPreferences("ingobia", MODE_PRIVATE).edit().remove("vosk_model_dir").commit();
                    VoskPack.forget();
                    packState.setText("حزمة فوسك العربي مش نازلة (104 ميجا)");
                    voskBtnRef.setText("نزّل حزمة فوسك");
                    return;
                }
                voskBtnRef.setEnabled(false);
                voskBtnRef.setText("بينزّل...");
                Trail.add(MainActivity.this, "بدأ تنزيل حزمة فوسك من الزرار");
                VoskPack.install(MainActivity.this, new VoskPack.Progress() {
                    public void onProgress(final String stage, final int percent, final String line) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                packState.setText(stage + " " + percent + "% — " + line);
                                voskBtnRef.setText(stage + " " + percent + "%");
                            }
                        });
                    }
                    public void onDone(final boolean ok, final String why) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                voskBtnRef.setEnabled(true);
                                voskBtnRef.setText(ok ? "امسح حزمة فوسك" : "نزّل حزمة فوسك");
                                packState.setText(ok ? "حزمة فوسك جاهزة" : why);
                                appendLog("حزمة فوسك: " + why);
                            }
                        });
                    }
                });
            }
        });
        engCard.addView(voskBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));

        // the model as a brain: it proposes one action for the last sentence, and nothing runs without the button
        TextView brainBtn = label("اسأل الموديل على آخر جملة", 14, SOFT, true);
        brainBtn.setGravity(Gravity.CENTER);
        brainBtn.setBackground(box(INK, 12, 0));
        brainBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        final TextView brainOut = label("", 12, MUTED, false);
        brainOut.setPadding(0, dp(8), 0, 0);
        brainBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String last = getSharedPreferences("ingobia", MODE_PRIVATE).getString("last_heard", "");
                if (last == null || last.length() == 0) { brainOut.setText("مفيش جملة مسموعة لسه — اتكلم الأول"); return; }
                brainOut.setText("بنسأل الموديل...");
                BrainRun.ask(MainActivity.this, last, new BrainRun.Report() {
                    public void onStep(final String line) {
                        runOnUiThread(new Runnable() { public void run() { brainOut.setText(brainOut.getText() + "\n" + line); } });
                    }
                    public void onDone(final String line) {
                        runOnUiThread(new Runnable() { public void run() { brainOut.setText(brainOut.getText() + "\n" + line); } });
                    }
                });
            }
        });
        engCard.addView(brainBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));
        engCard.addView(brainOut);
        root.addView(engCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        // update card
        LinearLayout upCard = new LinearLayout(this);
        upCard.setOrientation(LinearLayout.VERTICAL);
        upCard.setBackground(box(SOFT, 20, LINE));
        upCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        upCard.addView(label("تحديث البرنامج", 14, INK, true));
        final TextView verView = label("الإصدار " + Updater.versionName(this) + " (" + Updater.versionCode(this) + ")", 13, MUTED, false);
        verView.setPadding(0, dp(4), 0, dp(10));
        upCard.addView(verView);
        final TextView upBtn = label("حدّث البرنامج", 15, SOFT, true);
        upBtn.setGravity(Gravity.CENTER);
        upBtn.setBackground(box(INK, 14, 0));
        upBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        upCard.addView(upBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        final TextView upInfo = label("", 12, MUTED, false);
        upInfo.setPadding(0, dp(8), 0, 0);
        upCard.addView(upInfo);
        upBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { checkUpdate(upBtn, upInfo); }
        });
        root.addView(upCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 16));

        // ---- the first two minutes: three items, each read from what the app can see, never from a button
        LinearLayout firstCard = new LinearLayout(this);
        firstCard.setOrientation(LinearLayout.VERTICAL);
        firstCard.setBackground(box(SOFT, 20, LINE));
        firstCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        firstHead = label("أول حاجة — التلاتة دول", 14, INK, true);
        firstCard.addView(firstHead);
        firstOut = new LinearLayout(this);
        firstOut.setOrientation(LinearLayout.VERTICAL);
        firstOut.setPadding(0, dp(6), 0, 0);
        firstCard.addView(firstOut);
        firstBlocked = label("", 12, MUTED, false);
        firstBlocked.setPadding(0, dp(6), 0, 0);
        firstCard.addView(firstBlocked);
        root.addView(firstCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        // ---- «اللي سمعته»: what the engine handed us and what we made of it, on this phone only
        LinearLayout heardCard = new LinearLayout(this);
        heardCard.setOrientation(LinearLayout.VERTICAL);
        heardCard.setBackground(box(SOFT, 20, LINE));
        heardCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        heardCard.addView(label("اللي سمعته", 14, INK, true));
        TextView heardHint = label("آخر طلباتك: اللي المحرك سمعه، واللي فهمته منه. ده على تليفونك بس ومش بيتبعت لحد", 12, MUTED, false);
        heardHint.setPadding(0, dp(2), 0, dp(10));
        heardCard.addView(heardHint);
        TextView heardBtn = label("وريني", 15, SOFT, true);
        heardBtn.setGravity(Gravity.CENTER);
        heardBtn.setBackground(box(INK, 14, 0));
        heardBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        heardCard.addView(heardBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        heardOut = label("", 12, MUTED, false);
        heardOut.setPadding(0, dp(10), 0, 0);
        heardOut.setTextIsSelectable(true);
        heardCard.addView(heardOut);
        heardBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                HeardStore.loadOnce(MainActivity.this);
                if (heardOut != null) heardOut.setText(Heard.page());
                setStatus("دي آخر طلباتك زي ما البرنامج سمعها");
            }
        });
        root.addView(heardCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        // ---- the diagnostics page: one press, one plain report, and nothing read from his other apps
        LinearLayout diagCard = new LinearLayout(this);
        diagCard.setOrientation(LinearLayout.VERTICAL);
        diagCard.setBackground(box(SOFT, 20, LINE));
        diagCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        diagCard.addView(label("افحص التطبيق", 14, INK, true));
        // first thing on the page: can this app's engine even load on this phone. It is the one fact only
        // his phone can answer, and it decides whether offline hearing is possible there at all.
        final boolean engineFits = Abi.engineSupported(android.os.Build.SUPPORTED_ABIS);
        TextView diagAbi = label("الجهاز: " + Profile.current(this).line() + " · "
                + Abi.code(android.os.Build.SUPPORTED_ABIS) + " · " + Abi.list(android.os.Build.SUPPORTED_ABIS),
                12, engineFits ? MUTED : INK, true);
        diagAbi.setPadding(0, dp(4), 0, 0);
        diagCard.addView(diagAbi);
        // The ABI list says what the phone is; these two say what this build managed to do with it: the
        // voice pack on disk, and whether the native engine actually loads here. «ينفع» is a capability
        // check, and a capability check is not the same as a library that loaded.
        final TextView diagEngine = label("الحزمة والمحرك: بيتأكد…", 12, MUTED, false);
        diagEngine.setPadding(0, dp(2), 0, 0);
        diagCard.addView(diagEngine);
        new Thread(new Runnable() {
            public void run() {
                final long bytes = Pack.sizeOnDisk(MainActivity.this);
                final boolean loaded = Whisper.available();
                final String why = Whisper.lastError();
                runOnUiThread(new Runnable() {
                    public void run() {
                        String pack = bytes > 0
                                ? "الحزمة: نازلة (" + (bytes / (1024 * 1024)) + " ميجا)"
                                : "الحزمة: مش نازلة";
                        String engine = loaded ? "المحرك: اشتغل"
                                : "المحرك: مش شغال" + (why.length() == 0 ? "" : " — " + why);
                        diagEngine.setText(pack + " · " + engine);
                        diagEngine.setTextColor(loaded ? MUTED : INK);
                    }
                });
            }
        }).start();
        TextView diagHint = label("تقرير واحد بحالة التطبيق — من غير أسامي ولا رسايل ولا كلامك", 12, MUTED, false);
        diagHint.setPadding(0, dp(2), 0, dp(10));
        diagCard.addView(diagHint);
        TextView diagBtn = label("افحص التطبيق", 15, SOFT, true);
        diagBtn.setGravity(Gravity.CENTER);
        diagBtn.setBackground(box(INK, 14, 0));
        diagBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        diagCard.addView(diagBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
        diagOut = label("", 11, MUTED, false);
        diagOut.setTypeface(Typeface.MONOSPACE);
        diagOut.setPadding(0, dp(10), 0, 0);
        diagOut.setTextIsSelectable(true);
        diagCard.addView(diagOut);
        LinearLayout diagRow = new LinearLayout(this);
        diagRow.setOrientation(LinearLayout.HORIZONTAL);
        diagRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView diagCopy = label("انسخ التقرير", 12, SOFT, true);
        diagCopy.setGravity(Gravity.CENTER);
        diagCopy.setBackground(box(INK, 10, 0));
        diagCopy.setPadding(dp(12), dp(8), dp(12), dp(8));
        diagCopy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (lastReport.length() == 0) lastReport = diagnosticsReport();
                copyToClipboard(lastReport);
                setStatus("التقرير اتنسخ — ابعته زي ما هو");
            }
        });
        TextView diagSend = label("ابعته", 12, SOFT, true);
        diagSend.setGravity(Gravity.CENTER);
        diagSend.setBackground(box(INK, 10, 0));
        diagSend.setPadding(dp(12), dp(8), dp(12), dp(8));
        diagSend.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { shareReport(); }
        });
        LinearLayout.LayoutParams dp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        diagRow.addView(diagCopy, dp1);
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dp2.leftMargin = dp(8);
        diagRow.addView(diagSend, dp2);
        diagCard.addView(diagRow, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 10, 0));
        diagBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                SafeLog.add("REPORT", "OK");
                lastReport = diagnosticsReport();
                if (diagOut != null) diagOut.setText(lastReport);
                setStatus("الفحص خلص — التقرير تحت، وتقدر تنسخه أو تبعته");
                appendLog("فحص: تم");
            }
        });
        root.addView(diagCard, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 18, 0));

        LinearLayout logHead = new LinearLayout(this);
        logHead.setOrientation(LinearLayout.HORIZONTAL);
        logHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView logTitle = label("آخر الأخطاء", 13, INK, true);
        logHead.addView(logTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        logAll = label("كل اللوج", 12, SOFT, true);
        logAll.setGravity(Gravity.CENTER);
        logAll.setBackground(box(INK, 10, 0));
        logAll.setPadding(dp(12), dp(8), dp(12), dp(8));
        logAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                logOpen = !logOpen;
                if (logAll != null) logAll.setText(logOpen ? "أقل" : "كل اللوج");
                renderLog();
            }
        });
        logHead.addView(logAll);
        root.addView(logHead);

        // two ways out of the log: the safe one he should use by default, and the full one for a bug
        LinearLayout copyRow = new LinearLayout(this);
        copyRow.setOrientation(LinearLayout.HORIZONTAL);
        copyRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView copySafe = label(LogCopy.SAFE_LABEL, 12, SOFT, true);
        copySafe.setGravity(Gravity.CENTER);
        copySafe.setBackground(box(INK, 10, 0));
        copySafe.setPadding(dp(12), dp(8), dp(12), dp(8));
        copySafe.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // the default copy: the shape of every command, none of his words
                copyToClipboard(LogCopy.safe(LogBook.text()));
                setStatus(LogCopy.SAFE_DONE);
            }
        });
        TextView copyFull = label(LogCopy.FULL_LABEL, 12, SOFT, true);
        copyFull.setGravity(Gravity.CENTER);
        copyFull.setBackground(box(INK, 10, 0));
        copyFull.setPadding(dp(12), dp(8), dp(12), dp(8));
        copyFull.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // full detail, and it carries his own words, so the warning comes before the copy
                copyToClipboard(LogCopy.full(LogBook.text()));
                setStatus(LogCopy.FULL_DONE);
            }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copyRow.addView(copySafe, cp);
        LinearLayout.LayoutParams cp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cp2.leftMargin = dp(8);
        copyRow.addView(copyFull, cp2);
        root.addView(copyRow, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10));
        logView = label("", 11, MUTED, false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setPadding(0, dp(6), 0, 0);
        root.addView(logView);

        return sc;
    }

    // ---------- commands ----------

    private void runCommand(final String raw) {
        appendLog("كتبت: " + raw);
        // the split, the contacts and the installed apps are read off the thread that draws, so the screen keeps
        // drawing while it decides; the answer comes back here and only then does the old path run
        PlanRun.fromPartsAsync(this, raw, new PlanRun.Answered() {
            public void answered(boolean handled) {
                // a compound sentence is one plan with one confirmation, never two screens stacked on each other
                if (!handled) runOne(raw);
            }
        });
    }

    private void runOne(String raw) {
        Command c = CommandParser.parse(raw);
        if ((c.type == Command.LAST_CALL || c.type == Command.MISSED_CALLS)
                && checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            // the example cannot work without it, so it says so and offers the button, not a generic failure
            setStatus("المثال ده محتاج إذن سجل المكالمات — دوس «اسمح بقراءة سجل المكالمات» في الإعدادات");
            Speak.say(this, "محتاج إذن سجل المكالمات");
            Trail.add(this, "سجل المكالمات: الإذن مش متاخد — الأمر ماتنفذش");
            if (scroll != null && callLogCard != null) {
                final int y = callLogCard.getTop();
                scroll.post(new Runnable() { public void run() { scroll.smoothScrollTo(0, y); } });
            }
            return;
        }
        if (c.type == Command.UNKNOWN) {
            setStatus("مش فاهم الأمر — جرب: اتصل على محمود");
            return;
        }
        execute(c, raw);
    }

    private void execute(Command c, String heard) {
        final long t0 = System.currentTimeMillis();
        Runner.execute(this, c, new Runner.Sink() {
            public void say(String message) { setStatus(message); }
            public void log(String line) { appendLog(line); }
            public void done(boolean ok, String message) {
                setStatus(message);
                appendLog((ok ? "تم: " : "وقف: ") + message + " — " + (System.currentTimeMillis() - t0) + "ms");
            }
        });
    }

    // ---------- permissions ----------

    private void askPermissions() {
        java.util.ArrayList<String> need = new java.util.ArrayList<String>();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO);
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.CALL_PHONE);
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_CONTACTS);
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_PHONE_STATE);
        if (checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_CALL_LOG);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) need.add("android.permission.POST_NOTIFICATIONS");
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERMS);
    }

    private boolean granted(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean accessibilityOn() {
        try {
            String flat = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (flat == null) return false;
            String me = getPackageName() + "/" + WhatsAppStatusService.class.getName();
            return flat.contains(me);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Whether he turned always-on listening on himself. Off until he says so. */
    private boolean continuousOn() {
        return ListeningService.continuousOn(this);
    }

    private void setContinuous(boolean on) {
        getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("continuous_on", on).apply();
        if (listenButton != null) listenButton.setText(Mic.continuousLabel(on));
        if (micLine != null) micLine.setText(Mic.openLine(on, false));
    }

    /** He pressed «اتكلم»: the microphone opens for as long as he holds it. */
    private void startTalk() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            setStatus(Mic.NEED_PERMISSION);
            askPermissions();
            return;
        }
        Intent i = new Intent(this, ListeningService.class);
        i.setAction(ListeningService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            if (micLine != null) micLine.setText(Mic.openLine(continuousOn(), true));
            setStatus(Mic.openLine(continuousOn(), true));
        } catch (Throwable t) {
            setStatus("مش قادر أفتح المايك");
        }
    }

    /** He let go: the microphone closes. */
    private void stopTalk() {
        if (continuousOn()) return;                 // always-on is his choice and it outlives the press
        Intent i = new Intent(this, ListeningService.class);
        i.setAction(ListeningService.ACTION_STOP);
        try { startService(i); } catch (Throwable ignored) { }
        if (micLine != null) micLine.setText(Mic.openLine(false, false));
    }

    private void toggleListening() {
        if (continuousOn()) {
            setContinuous(false);
            Intent i = new Intent(this, ListeningService.class);
            i.setAction(ListeningService.ACTION_STOP);
            startService(i);
            setStatus("وقفت السماع الدائم");
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            setStatus("محتاج إذن المايك الأول");
            askPermissions();
            return;
        }
        Intent i = new Intent(this, ListeningService.class);
        i.setAction(ListeningService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            setContinuous(true);
            setStatus("السماع الدائم شغال — قول «يا إنجوبيا» وبعدها أمرك. " + Mic.WARN);
            appendLog("سماع دائم: شغال");
        } catch (Throwable t) {
            setStatus("مش قادر أشغّل السماع الدائم");
        }
    }

    /** The engine card asks the system about the recogniser, which costs time: it runs off the screen. */
    private String keyDotWhy = "المفتاح: لسه ماشفناه";
    private TextView keyDot;

    private boolean cloudRouteOn() {
        return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("cloud_route_on", false);
    }

    /** On unless he turned it off: the lookup has its own switch so nothing leaves the phone unseen. */
    private boolean lookupOn() {
        return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("lookup_on", true);
    }

    /**
     * One cheap call decides the dot: the model list, not a chat. On open and after a key is saved only.
     * The dot is neutral until the answer lands, so the screen never waits for it.
     */
    void checkKeyDot(final TextView dot) {
        if (dot == null) return;
        if (!Net.online(this)) {
            chip(dot, "المفتاح: مفيش نت", MUTED);
            return;
        }
        long okAt = getSharedPreferences("ingobia", MODE_PRIVATE).getLong("key_ok_at", 0);
        if (KeyRing.key(this).length() == 0) {
            chip(dot, "مفيش مفتاح", MUTED);
            return;
        }
        if (!cloudRouteOn()) {
            chip(dot, "الطريق الأونلاين مقفول", MUTED);
            return;
        }
        chip(dot, "المفتاح: بنسأل…", MUTED);
        new Thread(new Runnable() {
            public void run() {
                final String id = getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_provider", "groq");
                final String base = getSharedPreferences("ingobia", MODE_PRIVATE).getString("cloud_base", "");
                final Cloud.Result r = Cloud.listModels(MainActivity.this, provider(id, base), KeyRing.key(MainActivity.this));
                runOnUiThread(new Runnable() {
                    public void run() {
                        long ok = getSharedPreferences("ingobia", MODE_PRIVATE).getLong("key_ok_at", 0);
                        boolean fresh = ok > 0 && System.currentTimeMillis() - ok < 30 * 60 * 1000L;
                        if (r.ok || fresh) {
                            // a fetch that succeeded a moment ago outranks a probe that failed now
                            keyDotWhy = r.ok ? "شغال" : "شغال — آخر قايمة رجعت، والفحص ده فشل: " + r.text;
                            chip(dot, "المفتاح: شغال", GOOD);
                            if (r.ok) getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                                    .putLong("key_ok_at", System.currentTimeMillis()).commit();
                        } else if (r.slow()) {
                            // a wait that ran out says nothing about the key, so the chip does not claim it is bad
                            keyDotWhy = "النت بطيء — مش عارف أتأكد";
                            chip(dot, "المفتاح: النت بطيء — مش عارف أتأكد", MUTED);
                        } else if (r.rejected()) {
                            keyDotWhy = r.text == null || r.text.length() == 0 ? "المفتاح مرفوض" : r.text;
                            chip(dot, "المفتاح: مرفوض", BAD);
                        } else {
                            // anything else is not a verdict on the key either: no answer is not a refusal
                            keyDotWhy = (r.text == null || r.text.length() == 0 ? "مش عارف أتأكد" : r.text);
                            chip(dot, "المفتاح: مش عارف أتأكد", MUTED);
                        }
                        Trail.add(MainActivity.this, "المفتاح: " + keyDotWhy);
                    }
                });
            }
        }).start();
    }

    /** The chip says its state in words, not only in colour, so it reads without a tap. */
    private void chip(TextView v, String words, int color) {
        if (v == null) return;
        keyDotWhy = words.replace("المفتاح: ", "");
        v.setText(words);
        v.setTextColor(color);
    }

    private void updateEngine() {
        if (engineView == null) return;
        new Thread(new Runnable() {
            public void run() {
                final boolean whisper = VoiceEngine.whisperUsable(MainActivity.this);
                final boolean pack = VoskPack.ready(MainActivity.this);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (engineView == null) return;
                        if (whisper) {
                            engineView.setText("محرك الصوت: الموديل جوّه البرنامج ✓ — بيسمع من غير نت");
                            return;
                        }
                        engineView.setText(pack
                                ? "محرك الصوت: حزمة العربي على تليفونك ✓ — بيسمع من غير نت"
                                : "محرك الصوت: محتاج حزمة العربي — من غيرها مش هيسمعك، ومفيش صوت بيطلع من التليفون");
                    }
                });
            }
        }).start();
    }

    /**
     * The self-check screen: every permission the app depends on, its state read from the system right now,
     * when it was last verified, and one press to fix the ones that can be fixed. A permission that was there
     * the last time the app acted and is gone now is called what it is: revoked, not denied.
     */
    private void updatePerms() {
        updateEngine();
        String[] kinds = {Perms.MIC, Perms.CONTACTS, Perms.CALL, Perms.PHONE_STATE, Perms.CALL_LOG,
                Perms.NOTIFICATIONS, Perms.OVERLAY, Perms.ACCESSIBILITY, Perms.BATTERY, Perms.INSTALL};
        boolean allGood = true;
        if (permRows != null) permRows.removeAllViews();
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < kinds.length; i++) {
            final String kind = kinds[i];
            final int st = PermsCheck.state(this, kind);
            if (st != Perms.GRANTED) allGood = false;
            summary.append(Perms.line(kind, st, PermsCheck.lastVerified(this, kind))).append('\n');
            if (permRows == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(4), 0, dp(4));
            TextView name = label(Perms.line(kind, st, PermsCheck.lastVerified(this, kind)), 12,
                    st == Perms.GRANTED ? MUTED : INK, false);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (st != Perms.GRANTED) {
                TextView fix = label("افتح", 12, SOFT, true);
                fix.setPadding(dp(10), dp(6), dp(10), dp(6));
                fix.setBackground(box(INK, 10, 0));
                fix.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { fixPermission(kind); }
                });
                row.addView(fix);
            }
            permRows.addView(row);
        }
        permView.setText(allGood ? "كل حاجة مفتوحة" : "في حاجات مقفولة — دوس «افتح» جنبها");
        permView.setTextColor(allGood ? GOOD : BAD);
    }

    /** One press per permission, and it opens the screen that actually holds the switch. */
    private void fixPermission(String kind) {
        PermsCheck.fix(this, kind);
        setStatus(Perms.said(kind, PermsCheck.state(this, kind)));
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        updatePerms();
        setStatus("الصلاحيات اتحدثت");
    }

    // ---------- small helpers ----------

    private void setStatus(String s) {
        if (statusView != null) statusView.setText(s);
    }

    /**
     * «علّم الشاشة دي»: the control he needs to teach the app a screen without instructions. One card,
     * one switch, one honest sentence about what it does and what it never does.
     */
    private View captureCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(SOFT, 20, LINE));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.addView(label("علّم الشاشة دي", 14, INK, true));

        TextView why = label("زرار صغير في الإشعار، ولو عايزه زرار عايم على الشاشة كمان. بيقرا الشاشة اللي قدامك مرة واحدة لما تدوس، ويقولك اتعلم إيه. مش بيدوس، ومش بيكتب، ومش بيطلع من البرنامج اللي انت فيه.", 12, MUTED, false);
        why.setPadding(0, dp(4), 0, dp(10));
        card.addView(why);

        final TextView state = label("", 12, MUTED, false);
        final TextView accState = label("", 12, MUTED, false);
        final TextView floatState = label("", 12, MUTED, false);
        final Runnable paint = new Runnable() {
            public void run() {
                state.setText(CaptureService.running() ? "الزرار شغال — هتلاقيه في الإشعار" : "الزرار واقف");
                accState.setText(WhatsAppStatusService.ready()
                        ? "إذن الوصول شغال، فأقدر أقرا الشاشة"
                        : "إذن الوصول مقفول — من الإعدادات › إمكانية الوصول › إنجوبيا");
                boolean on = CaptureService.wantsBubble(MainActivity.this);
                boolean can = CaptureService.canBubble(MainActivity.this);
                floatState.setText(!on ? "الزرار العايم مقفول"
                        : (can ? "الزرار العايم ظاهر على الشاشة" : "محتاج إذن «يظهر فوق التطبيقات» عشان يبان"));
            }
        };

        final TextView start = label(CaptureService.running() ? "وقّف الزرار" : "شغّل الزرار", 14, SOFT, true);
        start.setGravity(Gravity.CENTER);
        start.setBackground(box(INK, 14, 0));
        start.setPadding(dp(14), dp(12), dp(14), dp(12));
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, CaptureService.class);
                i.setAction(CaptureService.running() ? CaptureService.ACTION_STOP : CaptureService.ACTION_START);
                try { startService(i); } catch (Throwable t) { setStatus("مش قادر أشغّل الزرار"); }
                start.setText(CaptureService.running() ? "شغّل الزرار" : "وقّف الزرار");
                paint.run();
            }
        });
        card.addView(start, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));

        TextView floatBtn = label("الزرار العايم على الشاشة", 13, SOFT, true);
        floatBtn.setGravity(Gravity.CENTER);
        floatBtn.setBackground(box(INK, 12, 0));
        floatBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        floatBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean on = CaptureService.wantsBubble(MainActivity.this);
                if (on) {
                    CaptureService.setBubble(MainActivity.this, false);
                    restartCapture();
                    paint.run();
                    return;
                }
                if (!CaptureService.canBubble(MainActivity.this)) {
                    // the permission is his to give, in the system's own screen, not a dialog of mine
                    setStatus("اسمح بـ«يظهر فوق التطبيقات» لإنجوبيا، وارجع هنا");
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:" + getPackageName())));
                    } catch (Throwable ignored) { }
                    return;
                }
                CaptureService.setBubble(MainActivity.this, true);
                restartCapture();
                paint.run();
            }
        });
        card.addView(floatBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));

        final TextView selfLine = label(WhatsAppStatusService.selfExploreOn(this)
                ? "يتعلم البرامج لوحده: شغال" : "يتعلم البرامج لوحده: مقفول", 12, MUTED, false);
        selfLine.setPadding(0, dp(6), 0, dp(6));
        TextView selfBtn = label("علّم البرامج لوحده: شغّل/اقفل", 13, SOFT, true);
        selfBtn.setGravity(Gravity.CENTER);
        selfBtn.setBackground(box(INK, 12, 0));
        selfBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        selfBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !WhatsAppStatusService.selfExploreOn(MainActivity.this);
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("self_explore", now).commit();
                if (!now) WhatsAppStatusService.stopExplore();     // the switch is also the stop
                selfLine.setText(now ? "يتعلم البرامج لوحده: شغال" : "يتعلم البرامج لوحده: مقفول");
                setStatus(now ? "هيتعلم البرامج لوحده لما تحتاجها" : "التعلم لوحده اتقفل — هيفضل يعمل اللي اتعلمه بس");
            }
        });
        card.addView(selfBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));
        card.addView(selfLine);

        TextView forget = label("امسح كل اللي اتعلمه", 13, 0xFFFFFFFF, true);
        forget.setGravity(Gravity.CENTER);
        forget.setBackground(box(0xFFB3261E, 12, 0));
        forget.setPadding(dp(12), dp(11), dp(12), dp(11));
        forget.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("امسح كل اللي اتعلمه؟")
                        .setTitle("امسح كل اللي اتعلمه؟")
                        .setMessage("هيمسح الشاشات اللي اتعلمها، والدروس اللي اتعلمها من أوامرك، والموديل المحلي. مش هيتمسح أي حاجة من برامجك.")
                        .setPositiveButton("امسح", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) {
                                Maps.wipe(MainActivity.this);
                                Lessons.wipe(MainActivity.this);
                                getSharedPreferences("ingobia", MODE_PRIVATE).edit().remove("intent_model").commit();
                                setStatus("اتمسح كل اللي اتعلمه");
                                Trail.add(MainActivity.this, "المستخدم مسح كل اللي اتعلمه");
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
        card.addView(forget, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(10)));

        final TextView modelLine = label(getSharedPreferences("ingobia", MODE_PRIVATE)
                .getBoolean("model_live", ListeningService.MODEL_LIVE_DEFAULT) ? "الموديل بيقرر: شغال" : "الموديل بيقرر: مقفول (وضع الظل)", 12, MUTED, false);
        modelLine.setPadding(0, dp(6), 0, dp(4));
        TextView modelBtn = label("الموديل يقرر: شغّل/اقفل", 13, SOFT, true);
        modelBtn.setGravity(Gravity.CENTER);
        modelBtn.setBackground(box(INK, 12, 0));
        modelBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        modelBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("model_live", ListeningService.MODEL_LIVE_DEFAULT);
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("model_live", now).commit();
                modelLine.setText(now ? "الموديل بيقرر: شغال" : "الموديل بيقرر: مقفول (وضع الظل)");
                setStatus(now ? "الموديل هيقرر لما البارسر مايفهمش" : "الموديل رجع وضع الظل — بيكتب توقعه بس");
                Trail.add(MainActivity.this, "الموديل: " + (now ? "شغال" : "ظل"));
            }
        });
        card.addView(modelBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(8)));
        card.addView(modelLine);
        // the condition for turning it on, written down before it is turned on, not after
        TextView flip = label("مش هيتشغّل غير لما اللوج يبيّن: بيكسب البارسر في الحاجات اللي البارسر بيفهمها، وبيساعد في اللي مش بيفهمها، ومفيش زيادة في الأخطاء الواثقة، والرد في أقل من ثانيتين.", 11, MUTED, false);
        flip.setPadding(0, dp(2), 0, dp(8));
        card.addView(flip);

        TextView learned = label("الشاشات اللي اتعلمتها", 13, SOFT, true);
        learned.setGravity(Gravity.CENTER);
        learned.setBackground(box(INK, 12, 0));
        learned.setPadding(dp(12), dp(11), dp(12), dp(11));
        learned.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try { startActivity(new Intent(MainActivity.this, LearnedPage.class)); }
                catch (Throwable t) { setStatus("مش قادر أفتح الشاشات"); }
            }
        });
        card.addView(learned, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(10)));

        paint.run();
        card.addView(state);
        accState.setPadding(0, dp(4), 0, 0);
        card.addView(accState);
        floatState.setPadding(0, dp(2), 0, 0);
        card.addView(floatState);
        return card;
    }

    /** The floating button is drawn when the service starts, so a change means a fresh start. */
    private void restartCapture() {
        try {
            Intent stop = new Intent(this, CaptureService.class);
            stop.setAction(CaptureService.ACTION_STOP);
            startService(stop);
            Intent go = new Intent(this, CaptureService.class);
            go.setAction(CaptureService.ACTION_START);
            startService(go);
        } catch (Throwable ignored) { }
    }

    /** One line about the key in use, said the same way wherever it is asked. */
    private String cloudSummary() {
        Keys.Entry e = KeyRing.selected(this);
        if (e != null) {
            if (KeyRing.key(this).length() == 0)
                return "المفتاح «" + e.label + "» مش مقروء — امسحه والزق واحد تاني";
            return "المفتاح المستخدم: " + e.label + " · " + Keys.providerName(e.provider);
        }
        if (KeyRing.invalidated(this)) return "المفتاح اتلغى على الجهاز — الزقه تاني";
        if (KeyVault.has(this)) return "فيه مفتاح متخزن مشفر";
        return "مفيش مفتاح";
    }

    /** The saved keys: what each one is called, which provider, the tail of it, and which one is in use. */
    private void renderKeys() {
        if (keysBox == null) return;
        keysBox.removeAllViews();
        java.util.List<Keys.Entry> list = KeyRing.all(this);
        if (list.size() == 0) {
            keysBox.addView(label("مفيش مفاتيح متخزنة — الزق واحد فوق", 12, MUTED, false));
            return;
        }
        final String sel = KeyRing.selectedId(this);
        for (int i = 0; i < list.size(); i++) {
            final Keys.Entry e = list.get(i);
            final boolean on = e.id.equals(sel);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = label((on ? "● " : "○ ") + KeyRing.rowText(this, e), 12, on ? INK : MUTED, on);
            name.setPadding(dp(8), dp(10), dp(8), dp(10));
            name.setBackground(box(on ? SOFT : 0x00000000, 10, on ? INK : LINE));
            name.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!KeyRing.select(MainActivity.this, e.id)) return;
                    if (cloudMsgView != null) cloudMsgView.setText(cloudSummary());
                    checkKeyDot(keyDot);
                    renderKeys();
                }
            });
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = label("حذف", 12, 0xFFB3261E, true);
            del.setPadding(dp(12), dp(10), dp(4), dp(10));
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    KeyRing.delete(MainActivity.this, e.id);
                    if (cloudMsgView != null) cloudMsgView.setText(cloudSummary());
                    checkKeyDot(keyDot);
                    renderKeys();
                }
            });
            row.addView(del);
            keysBox.addView(row, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, dp(6)));
        }
        TextView wipeAll = label("امسح كل المفاتيح", 12, 0xFFB3261E, true);
        wipeAll.setPadding(dp(8), dp(10), dp(8), dp(10));
        wipeAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("امسح كل المفاتيح؟")
                        .setMessage("هيمسح " + KeyRing.all(MainActivity.this).size() + " مفتاح من التليفون، ومش هينفع أرجعهم.")
                        .setPositiveButton("امسح الكل", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) {
                                KeyRing.wipeAll(MainActivity.this);
                                if (cloudMsgView != null) cloudMsgView.setText(cloudSummary());
                                checkKeyDot(keyDot);
                                renderKeys();
                                Trail.add(MainActivity.this, "المستخدم مسح كل المفاتيح");
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
        keysBox.addView(wipeAll);
    }

    private void appendLog(String s) {
        LogBook.add(s);
        renderLog();
    }

    /** Two lines by default: the newest reason first. «كل اللوج» opens the rest. */
    private void renderLog() {
        if (logView == null) return;
        // what he copies leaves the phone: the command shape stays, the dictated body becomes «…»
        // on his own screen the name stays; it is the copy that goes out that must not carry it
        String all = LogMask.maskBodies(LogBook.text());
        if (logOpen) {
            logView.setText(all);
            return;
        }
        String[] lines = all.split("\n");
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (int i = 0; i < lines.length && shown < 2; i++) {
            if (lines[i].trim().length() == 0) continue;
            sb.append(lines[i]).append('\n');
            shown++;
        }
        logView.setText(sb.toString().trim());
    }

    /** One place for the clipboard, so both copy buttons behave the same way. */
    private void copyToClipboard(String text) {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("ingobia", text == null ? "" : text));
        } catch (Throwable t) {
            setStatus("مش قادر أنسخ");
        }
    }

    private void checkUpdate(final TextView btn, final TextView info) {
        if (!Net.online(this)) {
            info.setText("مفيش نت دلوقتي — التحديث محتاج نت، والبرنامج شغال من غيره");
            return;
        }
        btn.setEnabled(false);
        info.setText("بيسأل على أحدث نسخة...");
        Updater.check(new Updater.Check() {
            public void onResult(final int code, final String name, final String url, final String notes, final String sha) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        int mine = Updater.versionCode(MainActivity.this);
                        if (code <= mine) {
                            info.setText("عندك أحدث نسخة: " + Updater.versionName(MainActivity.this) + " (" + mine + ")");
                            btn.setEnabled(true);
                            return;
                        }
                        info.setText("عندك " + Updater.versionName(MainActivity.this) + " (" + mine + ")، فيه " + name + " (" + code + ")");
                        btn.setEnabled(true);
                        downloadAndInstall(btn, info, url, sha);
                    }
                });
            }
            public void onError(final String m) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        info.setText("مش قادر أوصل للسيرفر — " + m);
                        btn.setEnabled(true);
                    }
                });
            }
        });
    }

    private void downloadAndInstall(final TextView btn, final TextView info, final String url, final String sha) {
        if (!Updater.canInstall(this)) {
            Updater.openInstallPermission(this);
            info.setText("اسمح للبرنامج إنه يثبّت نفسه، وبعدين دوس «حاول تاني»");
            btn.setText("حاول تاني");
            btn.setEnabled(true);
            return;
        }
        btn.setEnabled(false);
        btn.setText("بينزّل...");
        info.setText("بيجيب النسخة الجديدة...");
        new Thread(new Runnable() {
            public void run() {
                Updater.download(MainActivity.this, url, new Updater.Progress() {
                    public void onProgress(final long done, final long total) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                int pct = total > 0 ? (int) (done * 100 / total) : 0;
                                info.setText("بيجيب النسخة الجديدة... " + pct + "%");
                            }
                        });
                    }
                    public void onDone(final boolean ok, final String message) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                if (!ok) {
                                    info.setText("التنزيل مكملش — " + message);
                                    btn.setText("حاول تاني");
                                    btn.setEnabled(true);
                                    return;
                                }
                                info.setText("بيتحقق من الملف...");
                                final java.io.File apk = Updater.apkFile(MainActivity.this);
                                new Thread(new Runnable() {
                                    public void run() {
                                        final String bad = Updater.verifyApk(MainActivity.this, apk, sha);
                                        runOnUiThread(new Runnable() {
                                            public void run() {
                                                if (bad != null) {
                                                    info.setText("الملف اللي نزل مش سليم — " + bad + ". هفتحلك لينك التحميل بالمتصفح");
                                                    btn.setText("نزّل من المتصفح");
                                                    btn.setEnabled(true);
                                                    openBrowserDownload();
                                                    return;
                                                }
                                                info.setText("بيجهّز التثبيت...");
                                                String problem = Updater.install(MainActivity.this, apk);
                                                if (problem == null) {
                                                    info.setText("خلص — اسمح بالتركيب من الشاشة اللي هتظهر");
                                                    btn.setText("حدّث البرنامج");
                                                    btn.setEnabled(true);
                                                } else {
                                                    info.setText("مش قادر أحدّث من جوه — " + problem + ". هفتحلك لينك التحميل بالمتصفح");
                                                    btn.setText("نزّل من المتصفح");
                                                    btn.setEnabled(true);
                                                    openBrowserDownload();
                                                }
                                            }
                                        });
                                    }
                                }).start();
                            }
                        });
                    }
                });
            }
        }).start();
    }

    private void openBrowserDownload() {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://3bker7.github.io/ingobia-ai/ingobia-ai.apk"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            // he pressed download and nothing happened. A press that does nothing with no word is the failure
            // he reads as «البرنامج باظ».
            setStatus("مش قادر أفتح المتصفح — افتح الموقع من عنده");
        }
    }

    private void refreshPack() {
        if (packView == null || packBtn == null) return;
        final boolean engineFits = Abi.engineSupported(android.os.Build.SUPPORTED_ABIS);
        packBtn.setVisibility(firstPackBtn != null || !engineFits ? View.GONE : View.VISIBLE);
        packBtn.setEnabled(true);
        long have = Pack.sizeOnDisk(this);
        if (!engineFits) {
            packView.setText(Abi.CANNOT);
            packView.setTextColor(INK);     // the reason a download is not offered is not small print
            return;
        }
        if (Pack.ready(this)) {
            packView.setText("موديل ويسبر موجود على التليفون (" + (have / (1024 * 1024)) + " ميجا) — بتفضل مع تحديثات البرنامج");
            packBtn.setText("امسح موديل ويسبر");
            verifyPackQuietly();
        } else if (have > 0) {
            packView.setText("موديل ويسبر ناقص: نزل " + (have / (1024 * 1024)) + " من 30.7 ميجا — التنزيل بيكمّل من نفس المكان");
            packBtn.setText("كمّل التنزيل");
        } else {
            packView.setText("موديل ويسبر مش موجود (30.7 ميجا). من غيره البرنامج بيستخدم محرك التليفون.");
            packBtn.setText("نزّل موديل ويسبر (30.7 ميجا)");
        }
    }

    /** Checks the file's fingerprint off the UI thread and only speaks if something is wrong. */
    private void verifyPackQuietly() {
        new Thread(new Runnable() {
            public void run() {
                final int st = Pack.state(MainActivity.this);
                Trail.add(MainActivity.this, Pack.describe(MainActivity.this));
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (st == Pack.CORRUPT) {
                            // kept, not deleted: the file stays on the phone until he chooses to replace it
                            packView.setText("الملف موجود بس فيه مشكلة (البصمة مش مطابقة) — تقدر تنزله تاني");
                            packBtn.setText("نزّل موديل ويسبر تاني");
                            Trail.add(MainActivity.this, Pack.describe(MainActivity.this));
                            updateEngine();
                        } else if (st == Pack.OK) {
                            long have = Pack.sizeOnDisk(MainActivity.this);
                            packView.setText("موديل ويسبر موجود وسليم (" + (have / (1024 * 1024)) + " ميجا) — بتفضل مع تحديثات البرنامج");
                            packBtn.setText("امسح موديل ويسبر");
                        }
                    }
                });
            }
        }).start();
    }

    /** Asked once: which app on this phone should play songs and Quran. */
    public void askMusicApp(final String query) {
        runOnUiThread(new Runnable() {
            public void run() {
                if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                final java.util.List<Music.App> apps = Music.candidates(MainActivity.this);
                if (apps.isEmpty()) {
                    setStatus("مفيش برنامج أغاني على التليفون");
                    return;
                }
                String[] names = new String[apps.size()];
                for (int i = 0; i < apps.size(); i++) names[i] = apps.get(i).label;
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("برنامج الأغاني والقرآن")
                        .setItems(names, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                Music.App a = apps.get(which);
                                Music.choose(MainActivity.this, a.pkg, a.label);
                                setStatus("اخترت " + a.label);
                                appendLog("برنامج الموسيقى: " + a.label);
                                if (query != null && query.length() > 0) {
                                    Media.Result r = Media.play(MainActivity.this, query);
                                    setStatus(r.message);
                                    appendLog(r.message);
                                }
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
    }

    private void onPackButton() {
        try {
            onPackButtonInner();
        } catch (Throwable t) {
            String m = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            if (packView != null) packView.setText("حصل خطأ قبل ما التنزيل يبدأ — " + m);
            if (packBtn != null) packBtn.setEnabled(true);
            appendLog("خطأ في زرار الحزمة: " + m);
            setStatus("زرار الحزمة وقع — " + m);
        }
    }

    /** The provider the buttons and the base field describe right now. */
    private static Providers.Provider provider(String id, String base) {
        // one normalisation, shared with the tests and with every other caller
        return Providers.resolve(id, base);
    }

    /** Saves what he typed so the rest of the app uses it, not only the screen that is open. */
    private void saveCloud(String id, String base, String model) {
        android.content.SharedPreferences.Editor e = getSharedPreferences("ingobia", MODE_PRIVATE).edit();
        e.putString("cloud_provider", base != null && base.trim().length() > 0 ? "custom" : id);
        if (base != null) e.putString("cloud_base", Providers.normalizeBase(base));
        e.remove("key_ok_at");      // whatever was proven green was proven with the old settings
        if (model != null && model.trim().length() > 0) e.putString("cloud_model", model.trim());
        e.commit();
    }

    /** Deletes a folder and everything under it. Used only by the button that says it will. */
    private static void deleteTree(java.io.File f) {
        if (f == null || !f.exists()) return;
        java.io.File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) deleteTree(kids[i]);
        f.delete();
    }

    private void onPackButtonInner() {
        appendLog("دوست على تنزيل الحزمة");
        if (Pack.ready(this)) {
            Pack.delete(this);
            refreshPack();
            updateEngine();
            setStatus("مسحت الحزمة");
            return;
        }
        // the download needs no permission at all: the microphone is only needed to use the pack
        packBtn.setEnabled(false);
        packBtn.setText("بينزّل...");
        if (firstPackBtn != null) {
            firstPackBtn.setEnabled(false);
            firstPackBtn.setText("بينزّل...");
        }
        packView.setText("بيبدأ التنزيل... (لو النت قطع هيكمل من نفس المكان)");
        appendLog("بدأ تنزيل الحزمة من " + Pack.URL);
        new Thread(new Runnable() {
            public void run() {
                Pack.download(MainActivity.this, new Pack.Progress() {
                    public void onProgress(final long done, final long total) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                int mb = (int) (done / (1024 * 1024));
                                int pct = total > 0 ? (int) (done * 100 / total) : 0;
                                packView.setText("بينزّل " + pct + "% — " + mb + " من 30.7 ميجا");
                                if (firstPackBtn != null) firstPackBtn.setText("بينزّل " + pct + "%");
                            }
                        });
                    }
                    public void onDone(final boolean ok, final String message) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                packBtn.setEnabled(true);
                                refreshPack();
                                renderFirstRun();   // a finished download takes the block away by itself
                                // the reason goes last, so refreshPack cannot wipe it off the screen
                                packView.setText(message);
                                appendLog("الحزمة: " + message);
                                updateEngine();
                                refreshModelState();
                                setStatus(ok ? "موديل ويسبر جاهز — هسمعك من غير نت" : message);
                            }
                        });
                    }
                });
            }
        }).start();
    }

    // ---------- does the model really run on this phone? ----------

    private static final String PREF_MODEL = "model_last";
    private static final String PREF_MODEL_TEXT = "model_last_text";
    /** Press to feedback, and press to result: the two numbers the freeze is judged by. */
    /** Says it is still working if the answer has not come in a few seconds, so the screen is never dead. */
    private void stillWorking(final TextView where, final String what) {
        final String before = where.getText().toString();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            public void run() {
                String now = where.getText().toString();
                if (now.equals(before)) {
                    where.setText(before + " — لسه بيشتغل، استنى شوية");
                    Trail.add(MainActivity.this, what + ": لسه بيشتغل بعد 6 ثواني");
                }
            }
        }, 6000L);
    }

    private LinearLayout callLogCard;
    private TextView callLogState;

    /**
     * The call log is a sensitive permission, so it is asked for on a card that says why, with a button,
     * and the state shown afterwards. A permanent refusal gets a button to the app's own settings page.
     */
    private View callLogPermCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(SOFT, 20, LINE));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.addView(label("سجل المكالمات", 14, INK, true));
        TextView why = label("محتاجه عشان تعرف مين كلمك ومين مردتش عليه — ومش بيتبعت لحاجة برة التليفون.", 12, MUTED, false);
        why.setPadding(0, dp(6), 0, dp(8));
        card.addView(why);
        callLogState = label("", 12, MUTED, false);
        callLogState.setPadding(0, 0, 0, dp(8));
        card.addView(callLogState);
        final TextView grant = label("اسمح بقراءة سجل المكالمات", 14, SOFT, true);
        grant.setGravity(Gravity.CENTER);
        grant.setBackground(box(INK, 12, 0));
        grant.setPadding(dp(12), dp(10), dp(12), dp(10));
        grant.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (granted(Manifest.permission.READ_CALL_LOG)) { setStatus("الإذن متاخد بالفعل"); return; }
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean("calllog_asked", true).commit();
                requestPermissions(new String[]{Manifest.permission.READ_CALL_LOG}, 41);
            }
        });
        card.addView(grant);
        final TextView open = label("افتح إعدادات البرنامج", 13, MUTED, false);
        open.setGravity(Gravity.CENTER);
        open.setPadding(0, dp(10), 0, 0);
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    android.content.Intent i = new android.content.Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Throwable t) { setStatus("مش قادر أفتح الإعدادات — افتحها بإيدك"); }
            }
        });
        card.addView(open);
        callLogCard = card;
        refreshCallLogState();
        return card;
    }

    /**
     * The state line comes from a real read, not from the permission check alone: the same one-row query
     * the command runs, off the main thread, so this card and the home screen can never disagree.
     */
    private void refreshCallLogState() {
        if (callLogState == null) return;
        boolean on = granted(Manifest.permission.READ_CALL_LOG);
        boolean asked = getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean("calllog_asked", false);
        if (!on) {
            if (asked && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG)) {
                callLogState.setText("الحالة: مرفوض نهائي — افتح إعدادات البرنامج واسمحه من هناك");
                callLogState.setTextColor(BAD);
            } else if (asked) {
                callLogState.setText("الحالة: مرفوض — تقدر تسمحه من الزرار");
                callLogState.setTextColor(BAD);
            } else {
                callLogState.setText("الحالة: لسه ماتطلبش");
                callLogState.setTextColor(MUTED);
            }
            return;
        }
        callLogState.setText("الحالة: ممنوح — بنجرب نقرا…");
        callLogState.setTextColor(MUTED);
        new Thread(new Runnable() {
            public void run() {
                String line = "";
                int color = GOOD;
                android.database.Cursor cur = null;
                try {
                    cur = getContentResolver().query(android.provider.CallLog.Calls.CONTENT_URI,
                            new String[]{android.provider.CallLog.Calls.DATE},
                            null, null, android.provider.CallLog.Calls.DATE + " DESC");
                    line = cur == null ? "الحالة: ممنوح — والقراءة رجّعت مفيش" : "الحالة: ممنوح — والقراءة شغالة ✓";
                } catch (Throwable t) {
                    color = BAD;
                    String why = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
                    line = "الحالة: ممنوح — والقراءة فشلت: " + why;
                } finally {
                    if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
                }
                final String lineOut = line;
                final int c2 = color;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (callLogState == null) return;
                        callLogState.setText(lineOut);
                        callLogState.setTextColor(c2);
                    }
                });
            }
        }).start();
    }

    /** True while the app is the one changing a field, so its own edits do not look like his. */
    private boolean selfEdit;
    /** The base field, reachable from the provider chips, which are built before it exists. */
    private final android.widget.EditText[] baseRef = new android.widget.EditText[1];

    private long pressedAt;
    private void press(String what) {
        pressedAt = System.currentTimeMillis();
        Diagnostics.add("ui", what, "", 0, "press", what);
    }
    private void feedback(String what) {
        long ms = pressedAt == 0 ? 0 : System.currentTimeMillis() - pressedAt;
        Diagnostics.add("ui", what, "", (int) ms, "feedback", what);
        Trail.add(this, "الضغط: " + what + " — أول رد في " + ms + " مللي");
    }
    private void result(String what, String line) {
        long ms = pressedAt == 0 ? 0 : System.currentTimeMillis() - pressedAt;
        Diagnostics.add("ui", what, line, (int) ms, "result", line);
        Trail.add(this, "الضغط: " + what + " — النتيجة بعد " + ms + " مللي: " + line);
        pressedAt = 0;
    }

    private static final String PREF_MODEL_MS = "model_last_ms";
    private static final String PREF_MODEL_WHY = "model_last_why";

    /** The one line the owner reads: does the model work here, or is something missing. */
    private void refreshModelState() {
        if (modelState == null) return;
        String line;
        int color = INK;
        if (!Pack.ready(this)) {
            line = "الموديل: موديل ويسبر مش موجود على التليفون (30.7 ميجا)";
            color = BAD;
            if (modelBtn != null) modelBtn.setText("نزّل موديل ويسبر الأول");
        } else {
            String last = getSharedPreferences("ingobia", MODE_PRIVATE).getString(PREF_MODEL, "");
            if ("ok".equals(last)) {
                line = "الموديل: موديل ويسبر شغال";
                color = GOOD;
            } else if ("fail".equals(last)) {
                line = "الموديل: موديل ويسبر فشل تحميله";
                color = BAD;
            } else {
                line = "الموديل: موديل ويسبر موجود — ما اتجربش";
            }
            if (modelBtn != null) modelBtn.setText("جرّب الموديل");
        }
        modelState.setText(line);
        modelState.setTextColor(color);
        String why = getSharedPreferences("ingobia", MODE_PRIVATE).getString(PREF_MODEL_WHY, "");
        if (modelOut != null) modelOut.setText(why);
    }

    /** Feeds a short clip that ships inside the app through the same engine the microphone uses. */
    private void runModelTest() {
        if (!Pack.ready(this)) {
            setStatus("نزّل موديل ويسبر الأول");
            Speak.say(this, "نزّل موديل ويسبر الأول");
            appendLog("تجربة الموديل: الحزمة ناقصة — بوديه على التنزيل");
            if (packCardRef != null && scroll != null) {
                final int y = packCardRef.getTop();
                scroll.post(new Runnable() {
                    public void run() { scroll.smoothScrollTo(0, y); }
                });
            }
            if (packBtn != null) packBtn.requestFocus();
            return;
        }
        modelBtn.setEnabled(false);
        modelBtn.setText("بيجرب...");
        modelState.setText("الموديل: بيجرب دلوقتي");
        modelOut.setText("");
        final File model = Pack.modelFile(this);
        appendLog("تجربة الموديل: " + model.getAbsolutePath());
        new Thread(new Runnable() {
            public void run() {
                long t0 = System.currentTimeMillis();
                String text = null;
                String why = null;
                int rate = 0;
                int ms = 0;
                try {
                    Wav.Clip clip = Wav.read(getAssets().open("model-test.wav"));
                    rate = clip.rate;
                    if (rate != 16000) throw new java.io.IOException("الملف مش 16 كيلو هرتز");
                    if (!VoiceEngine.openModel(MainActivity.this)) throw new java.io.IOException("المحرك مش قادر يفتح الحزمة");
                    text = VoiceEngine.transcribe(MainActivity.this, clip.pcm);
                    if (text == null) throw new java.io.IOException("المحرك مقدرش يقرا الصوت");
                    text = text.trim();
                    if (text.length() == 0) throw new java.io.IOException("مطلعش كلام من الملف");
                } catch (Throwable t) {
                    String m = t.getMessage();
                    why = t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
                }
                final long took = System.currentTimeMillis() - t0;
                final String got = text;
                final String bad = why;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                        modelBtn.setEnabled(true);
                        modelBtn.setText("جرّب تاني");
                        boolean ok = bad == null && got != null;
                        StringBuilder out = new StringBuilder();
                        if (ok) {
                            out.append("سمع: «").append(got).append("»\n");
                            out.append("الزمن: ").append(took).append(" مللي\n");
                            out.append("الحزمة: ").append(model.getAbsolutePath()).append("\n");
                            out.append("حجمها: ").append(model.length() / (1024 * 1024)).append(" ميجا");
                            appendLog("تجربة الموديل نجحت: " + got + " — " + took + " مللي");
                        } else {
                            out.append("مش شغال: ").append(bad == null ? "سبب غير معروف" : bad).append("\n");
                            out.append("الحزمة: ").append(model.getAbsolutePath());
                            appendLog("تجربة الموديل فشلت: " + bad);
                        }
                        getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                                .putString(PREF_MODEL, ok ? "ok" : "fail")
                                .putString(PREF_MODEL_WHY, out.toString())
                                .putLong(PREF_MODEL_MS, took)
                                .apply();
                        refreshModelState();
                        if (ok) {
                            setStatus("الموديل شغال");
                            Speak.say(MainActivity.this, "الموديل شغال");
                        } else {
                            setStatus("الموديل مش شغال");
                            Speak.say(MainActivity.this, "الموديل مش شغال");
                        }
                    }
                });
            }
        }).start();
    }

    // ---------- settings shortcuts ----------

    private boolean batteryExempt() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean notificationsOn() {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 24) return nm != null && nm.areNotificationsEnabled();
            return nm != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean stateOf(String key) {
        if ("mic".equals(key)) return granted(Manifest.permission.RECORD_AUDIO);
        if ("contacts".equals(key)) return granted(Manifest.permission.READ_CONTACTS);
        if ("call".equals(key)) return granted(Manifest.permission.CALL_PHONE);
        if ("calllog".equals(key)) return granted(Manifest.permission.READ_CALL_LOG);
        if ("phonestate".equals(key)) return granted(Manifest.permission.READ_PHONE_STATE);
        if ("notif".equals(key)) return notificationsOn();
        if ("a11y".equals(key)) return accessibilityOn();
        if ("battery".equals(key)) return batteryExempt();
        if ("auto".equals(key)) return ListeningService.shouldKeep(this);
        return false;
    }

    private void refreshSettings() {
        for (int i = 0; i < permKeys.size() && i < permStates.size(); i++) {
            boolean on = stateOf(permKeys.get(i));
            TextView t = permStates.get(i);
            t.setText(on ? "مفعّل" : "مقفول");
            t.setTextColor(on ? 0xFF1B7F3B : 0xFFB3261E);
        }
    }

    /** The three items, read from the system each time the screen comes back, never from what he pressed. */
    private java.util.List<FirstRun.Item> firstItems() {
        boolean a11y = WhatsAppStatusService.instance() != null;
        boolean mic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        boolean battery = false;
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            battery = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable ignored) { }
        return FirstRun.items(a11y, mic, battery);
    }

    /** Draws the checklist: a tick or a cross, the sentence, and one press that opens the screen it names. */
    private void renderFirstRun() {
        if (firstOut == null) return;
        firstOut.removeAllViews();
        // the pack first when this phone cannot say it hears Arabic offline: it is the only certain way
        // there, so it says its size, that it is one time, and what changes after it
        final Speech.State speech = Speech.of(VoskPack.ready(this), android.os.Build.VERSION.SDK_INT);
        final int packBlock = FirstRun.packBlock(speech.kind, Pack.ready(this),
                Abi.engineSupported(android.os.Build.SUPPORTED_ABIS));
        firstPackBtn = null;
        if (firstHead != null) {
            firstHead.setText(packBlock == FirstRun.PACK_NONE ? "أول حاجة — التلاتة دول"
                    : "أول حاجة — الحزمة، وبعدها التلاتة دول");
        }
        if (packBlock == FirstRun.PACK_CANNOT) {
            // 30.7 MB that cannot load is worse than no offer at all: say why, and offer nothing
            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            block.setBackground(box(CREAM, 14, INK));
            block.setPadding(dp(14), dp(14), dp(14), dp(14));
            block.addView(label("حزمة العربي مش هتفيد على التليفون ده", 16, INK, true));
            TextView why = label(Abi.CANNOT, 12, INK, false);
            why.setPadding(0, dp(6), 0, 0);
            block.addView(why);
            firstOut.addView(block, lp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6));
        }
        if (packBlock == FirstRun.PACK_DOWNLOAD) {
            final long have = Pack.sizeOnDisk(this);
            LinearLayout block = new LinearLayout(this);
            block.setOrientation(LinearLayout.VERTICAL);
            block.setBackground(box(CREAM, 14, INK));
            block.setPadding(dp(14), dp(14), dp(14), dp(14));
            block.addView(label(FirstRun.PACK_TITLE, 16, INK, true));
            TextView why = label(FirstRun.packLine(speech.kind, false), 12, INK, false);
            why.setPadding(0, dp(6), 0, dp(10));
            block.addView(why);
            if (have > 0) {
                TextView part = label("نزل " + (have / 1048576) + " من 30.7 ميجا — التنزيل بيكمّل من نفس المكان",
                        12, INK, false);
                part.setPadding(0, 0, 0, dp(8));
                block.addView(part);
            }
            firstPackBtn = label(have > 0 ? "كمّل التنزيل" : "نزّل الحزمة دلوقتي", 16, SOFT, true);
            firstPackBtn.setGravity(Gravity.CENTER);
            firstPackBtn.setBackground(box(INK, 14, 0));
            firstPackBtn.setPadding(dp(14), dp(14), dp(14), dp(14));
            firstPackBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onPackButton(); }
            });
            block.addView(firstPackBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0));
            firstOut.addView(block, lp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6));
        }
        final java.util.List<FirstRun.Item> items = firstItems();
        for (int i = 0; i < items.size(); i++) {
            final FirstRun.Item it = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(5), 0, dp(5));
            TextView mark = label(it.done() ? "✓" : "✗", 15, it.done() ? INK : SOFT, true);
            mark.setPadding(dp(2), 0, dp(8), 0);
            row.addView(mark);
            TextView what = label(it.name + " — " + it.line, 12, MUTED, false);
            row.addView(what, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (!it.done()) {
                TextView open = label("افتح", 12, SOFT, true);
                open.setGravity(Gravity.CENTER);
                open.setBackground(box(INK, 10, 0));
                open.setPadding(dp(10), dp(7), dp(10), dp(7));
                open.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { openFirstRunItem(it.key); }
                });
                row.addView(open);
            }
            firstOut.addView(row);
        }
        if (firstBlocked != null) firstBlocked.setText(FirstRun.blockedLine(items));
        refreshPack();   // one download button on screen, not two
    }

    /**
     * One press per item, to the screen that holds it. Nothing here presses inside Settings: the app opens the
     * screen it can name and leaves the switch to him.
     */
    private void openFirstRunItem(String key) {
        try {
            if ("a11y".equals(key)) Shortcuts.accessibility(this);
            else if ("mic".equals(key)) askPermissions();
            else if ("battery".equals(key)) Shortcuts.battery(this);
            setStatus("افتحت الشاشة — رجّع لي وأنا هشوف الحالة لوحدي");
        } catch (Throwable t) {
            setStatus("الشاشة دي مش بتفتح من برّه");
        }
        refreshSettings();
    }

    /** Which walkthrough is on screen, so coming back from Settings updates it instead of leaving it stale. */
    private String walkingThrough;

    private LinearLayout firstOut;
    private TextView firstBlocked;
    private TextView firstHead;
    private TextView firstPackBtn;
    private TextView diagOut;
    private TextView heardOut;
    private String lastReport = "";

    /**
     * The report he can send us: one plain text, built from facts this app already holds. It reads no
     * other app, opens nothing and touches nothing: the screen it names is the last one the accessibility
     * service already saw, and the names in the log are the app's own record of names it used, taken back
     * out and replaced by a count.
     */
    private String diagnosticsReport() {
        Report.Facts f = new Report.Facts();
        try {
            f.version = Updater.versionName(this);
            f.versionCode = Updater.versionCode(this);
            f.skin = OemPath.skin(android.os.Build.MANUFACTURER, android.os.Build.BRAND);
            f.android = android.os.Build.VERSION.RELEASE == null ? "?" : android.os.Build.VERSION.RELEASE;
            f.abi = Abi.code(android.os.Build.SUPPORTED_ABIS) + " · " + Abi.list(android.os.Build.SUPPORTED_ABIS);
            f.device = Profile.current(this).line();
            WhatsAppStatusService svc = WhatsAppStatusService.instance();
            f.serviceOn = svc != null;
            f.frontPkg = WhatsAppStatusService.lastFrontPkg();
            f.frontSeen = f.frontPkg.length() > 0;
            if (f.frontSeen) {
                TreeGate.Verdict v = svc != null
                        ? svc.gate(f.frontPkg, "")
                        : TreeGate.forApp(Dicts.get(this), f.frontPkg, "", false);
                f.frontState = v.kind;
            }
            f.serviceUp = Alive.upLine(System.currentTimeMillis());
            f.speech = Speech.modeLine(Speech.of(VoskPack.ready(this), android.os.Build.VERSION.SDK_INT));
            f.engines = Timing.code();
            f.firstRun = FirstRun.code(firstItems());
            f.namesKnown = NameBook.count();
            f.screensMapped = Maps.count(this);
            f.logLines = SafeLog.count();
            f.dictionary = Dicts.state();
            // how many requests were done on the first thing he said, and how many he gave up on
            f.attempts = Attempts.report();
            f.events = SafeLog.lines(Report.LOG_LINES);
            f.knownNames = NameBook.all();
        } catch (Throwable t) {
            f.events = SafeLog.lines(Report.LOG_LINES);
            f.knownNames = NameBook.all();
        }
        return Report.build(f);
    }

    /** One press, the report leaves as text he can paste anywhere: nothing to hunt for in a folder. */
    private void shareReport() {
        if (lastReport.length() == 0) {
            lastReport = diagnosticsReport();
            if (diagOut != null) diagOut.setText(lastReport);
        }
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, "تقرير إنجوبيا AI");
            send.putExtra(Intent.EXTRA_TEXT, lastReport);
            startActivity(Intent.createChooser(send, "ابعت التقرير"));
        } catch (Throwable t) {
            copyToClipboard(lastReport);
            setStatus("مفيش برنامج للإرسال — التقرير اتنسخ بدل ما يتبعت");
        }
    }

    /**
     * The settings walkthrough for one need, from the dictionary's oem_path rows for this phone's skin:
     * the steps numbered in Arabic, and where he is standing when the screen can be read. It never
     * presses anything, so he follows it with his own finger.
     */
    private String walkthrough(String need) {
        String skin = OemPath.skin(android.os.Build.MANUFACTURER, android.os.Build.BRAND);
        OemPath.Guide g = OemPath.forDevice(Dicts.get(this), Profile.current(this), need, "إنجوبيا AI");
        if (g.missing) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(g.intro());
        for (int i = 0; i < g.steps.size(); i++) sb.append('\n').append(g.step(i));
        try {
            WhatsAppStatusService svc = WhatsAppStatusService.instance();
            if (svc != null) {
                int at = g.progress(svc.frontLabels());
                sb.append('\n').append(at < 0
                        ? "لسه مش باين إنك في أي خطوة منهم على الشاشة اللي قدامي"
                        : "إنت واقف عند " + g.step(at));
            }
        } catch (Throwable ignored) { }
        return sb.toString();
    }

    private void onShortcut(String key) {
        try {
            Shortcuts.Step st = null;
            if ("mic".equals(key) || "contacts".equals(key) || "call".equals(key)
                    || "calllog".equals(key) || "phonestate".equals(key)) {
                if (!stateOf(key)) {
                    askPermissions();
                    settingsMsg.setText("لو الأندرويد سأل، وافق — وبعدها اضغط «افتح» تاني لو محتاج");
                    refreshSettings();
                    return;
                }
                st = Shortcuts.appDetails(this);
            } else if ("notif".equals(key)) {
                st = Shortcuts.notifications(this);
            } else if ("a11y".equals(key)) {
                st = Shortcuts.accessibility(this);
                walkingThrough = OemPath.A11Y;
                if (st != null) st = new Shortcuts.Step(st.opened, st.message + "\n" + walkthrough(OemPath.A11Y));
            } else if ("battery".equals(key)) {
                st = Shortcuts.battery(this);
                walkingThrough = OemPath.BATTERY;
                if (st != null) st = new Shortcuts.Step(st.opened, st.message + "\n" + walkthrough(OemPath.BATTERY));
            } else if ("auto".equals(key)) {
                st = Shortcuts.autostart(this);
                walkingThrough = OemPath.AUTOSTART;
                if (st != null && !stateOf("auto")) {
                    // still off after the screen: the written route stays on screen instead of "opened"
                    st = new Shortcuts.Step(st.opened, st.message + "\nالطريق اليدوي: " + Shortcuts.manualAutostart(MainActivity.this));
                }
                if (st != null) {
                    String w = walkthrough(OemPath.AUTOSTART);
                    if (w.length() > 0) st = new Shortcuts.Step(st.opened, st.message + "\n" + w);
                }
            }
            if (st != null) {
                settingsMsg.setText(st.message);
                appendLog("إعدادات: " + st.message);
                if (!st.opened) setStatus("الشاشة دي مش بتفتح من برّه — الطريق مكتوب تحت");
            }
            refreshSettings();
        } catch (Throwable t) {
            String m = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            settingsMsg.setText("مش قادر أفتح الشاشة — " + m);
            appendLog("خطأ في الإعدادات: " + m);
        }
    }
}
