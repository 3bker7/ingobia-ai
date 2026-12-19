package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The confirmation a model's plan needs before anything of it runs: every step in his words, in order, one
 * button, and the same rules as every other confirmation in this app. One press, one plan, and a press that
 * can happen once.
 *
 * It is also where the promise is kept that a step whose expectation is not met stops everything: the run
 * goes through RouteExec, which checks the screen after every tap and gives up on the first miss. Nothing
 * here learns a route.
 */
public class ConfirmRoute extends Activity {

    public static final String EXTRA_PKG = "pkg";
    public static final String EXTRA_TOKEN = "token";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ran;
    private TextView clock;

    /** How long the route question waits now that the wait is shown and said (Ahmed, 19 December). */
    private static final long AUTO_CLOSE_MS = 45000L;
    private TextView status;
    private TextView goButton;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // one press, one run: the plan comes from a token taken exactly once, so a recreated screen cannot
        // tap the route a second time
        Intent in = getIntent();
        String id = in == null ? null : in.getStringExtra(EXTRA_TOKEN);
        String encoded = Token.take("route", id, System.currentTimeMillis());
        final RoutePlan plan = encoded == null ? null : RoutePlan.decode(encoded);
        if (plan == null) { Notice.failed(b != null ? Token.SAID_RECREATED : Token.said(id)); finish(); return; }
        setContentView(build(plan));
        Notice.waiting();
        Speak.say(this, plan.describe());
        // no timer: the route question waits for his answer (19 December)
    }

    private View build(final RoutePlan plan) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFFF6F1E7);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(col);

        TextView title = new TextView(this);
        title.setText("الخطة جوّه البرنامج");
        title.setTextColor(0xFF1A1A1A);
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        TextView hint = new TextView(this);
        hint.setText("هيدوس في البرنامج خطوة خطوة، وبعد كل خطوة بيتأكد إن الشاشة بقت اللي قال عليها. لو حاجة مش زي ما قال، بيقف");
        hint.setTextColor(0xFF4A463C);
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(10), 0, dp(18));
        col.addView(hint);

        final TextView body = new TextView(this);
        // the sentence is the model's; under it, the target in the words his own screen uses, and under
        // that the technical id, small. The screen is read in the background so the id can be named.
        body.setText(plan.describeForScreen());
        body.setTextColor(0xFF1A1A1A);
        body.setTextSize(20);
        body.setLineSpacing(dp(6), 1f);
        body.setPadding(dp(4), 0, dp(4), dp(18));
        col.addView(body);

        final TextView go = new TextView(this);
        goButton = go;
        // disabled until the label pass finishes: the button must not be pressable while the screen is still
        // showing the model's sentence alone, or a fast press runs a plan nobody compared with the control
        go.setText("بيفحص الشاشة…");
        go.setEnabled(false);
        go.setTextColor(Color.WHITE);
        go.setTextSize(26);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, dp(18), 0, dp(18));
        go.setBackground(box(Color.parseColor("#8A8271"), 16));
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // the token stopped a recreated screen; this stops a screen that is on its way out
                boolean gone = android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed();
                if (!Guards.mayAct(isFinishing(), gone, ran)) {
                    SafeLog.add("ROUTE", "NOT_RUN", Guards.whyNot(isFinishing(), gone, ran));
                    return;
                }
                ran = true;
                go.setEnabled(false);
                go.setText("بينفذ…");
                run(plan);
            }
        });
        col.addView(go);

        // started after the button exists: the pass has to be able to wake it, and a pass that finishes before
        // the button is on screen would leave a screen that can never run anything
        new Thread(new Runnable() {
            public void run() {
                final WhatsAppStatusService svc = WhatsAppStatusService.instance();
                String[] got;
                try {
                    got = labelsFor(svc, plan);
                } catch (Throwable t) {
                    got = new String[0];
                }
                final String[] labels = got;
                runOnUiThread(new Runnable() {
                    public void run() {
                        try {
                            body.setText(android.text.Html.fromHtml(plan.describeForScreenHtml(labels),
                                    android.text.Html.FROM_HTML_MODE_LEGACY));
                        } catch (Throwable ignored) { }
                        // the sentence is the model's and the label is his screen's: when the two share no
                        // word, the step is refused rather than run, and the button goes away with it
                        int bad = plan.disagreement(labels);
                        if (bad < 0 && goButton != null) {
                            // the sentence and the control agree: now the button may run it
                            goButton.setText("نفّذ");
                            goButton.setEnabled(true);
                            goButton.setBackground(box(Color.parseColor("#1E7B3C"), 16));
                            SafeLog.add("ROUTE", "READY", "labels");
                        }
                        if (bad >= 0) {
                            String said = RoutePlan.mismatchSaid(bad);
                            if (status != null) status.setText(said);
                            if (goButton != null) {
                                goButton.setText("مش هينفع");
                                goButton.setEnabled(false);
                                goButton.setBackgroundColor(Color.parseColor("#8A8271"));
                            }
                            Notice.failed(said);
                            Speak.say(ConfirmRoute.this, said);
                        }
                    }
                });
            }
        }).start();

        TextView no = new TextView(this);
        no.setText("إلغاء");
        no.setTextColor(Ink.CANCEL_CREAM);
        no.setMinHeight(dp(88));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setShape(GradientDrawable.RECTANGLE);
        cancelBg.setCornerRadius(dp(18));
        cancelBg.setColor(Color.TRANSPARENT);
        cancelBg.setStroke(dp(2), Ink.CANCEL_CREAM);
        no.setBackground(cancelBg);
        no.setTextSize(20);
        no.setGravity(Gravity.CENTER);
        no.setPadding(0, dp(14), 0, dp(8));
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        col.addView(no);

        // seen and said (19 December): the seconds left, and one warning ten seconds before it closes
        clock = new TextView(this);
        clock.setTextSize(15);
        clock.setTextColor(Ink.CANCEL_CREAM);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, dp(10), 0, 0);
        col.addView(clock);
        CountdownWatch.start(this, handler, clock, AUTO_CLOSE_MS, new Runnable() {
            public void run() { if (!ran) finish(); }
        });

        status = new TextView(this);
        status.setTextColor(0xFF4A463C);
        status.setTextSize(15);
        status.setPadding(0, dp(14), 0, 0);
        col.addView(status);
        return scroll;
    }

    /** The live run: the service reads the screen, taps, and RouteExec decides whether to go on. */
    private void run(final RoutePlan plan) {
        final WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null) {
            String said = "محتاج خدمة الوصول شغالة عشان أتحرك جوّه البرنامج";
            if (status != null) status.setText(said);
            Notice.failed(said);
            Speak.say(this, said);
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                final AccessibilityNodeInfo[] lastRoot = new AccessibilityNodeInfo[1];
                RouteExec.Ui ui = new RouteExec.Ui() {
                    public AccessibilityNodeInfo root() { AccessibilityNodeInfo r = svc.root(); lastRoot[0] = r; return r; }
                    public int width() { return svc.screenWidth(); }
                    public int height() { return svc.screenHeight(); }
                    public boolean tap(RoutePlan.Step s) {
                        if (s.label.length() > 0) return svc.tapLabel(plan.pkg, s.label);
                        return svc.tapIn(plan.pkg, s.tapId, s.tapRole, s.tapCell);
                    }
                    public void settle() { try { Thread.sleep(RouteExec.SETTLE_MS); } catch (Throwable ignored) { } }
                };
                final RouteRun.Out out = RouteExec.run(plan, ui);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (out.ok && plan.nextOffer().length() > 0) {
                            // what he asked for is done, and the next thing is offered as one question
                            String next = "خلصت اللي طلبته. " + plan.nextOffer();
                            if (status != null) status.setText(next);
                            Notice.result(next);
                            Speak.say(ConfirmRoute.this, next);
                            finish();
                            return;
                        }
                        if (out.ok) {
                            // the counter to clear belongs to the screen the plan was made for, and that
                            // screen is gone by now: the phone has moved on. Clearing the screen in front
                            // wrote a key nothing ever read, so the real screen stayed refused. The plan
                            // carries its own screen's digest for exactly this.
                            if (plan.skelDigest != null && plan.skelDigest.length() > 0) {
                                RouteSession.noteSuccessDigest(plan.pkg, plan.skelDigest);
                            } else {
                                Skel last = lastRoot[0] == null ? null
                                        : SkelBuild.of(lastRoot[0], svc.screenWidth(), svc.screenHeight());
                                RouteSession.noteSuccess(plan.pkg, last);
                            }
                            if (status != null) status.setText("خلصت الخطوات كلها");
                            Notice.result("خلصت الخطوات كلها");
                            Speak.say(ConfirmRoute.this, "خلصت الخطوات كلها");
                        } else {
                            if (status != null) status.setText(out.said);
                            Notice.failed(out.said);
                            Speak.say(ConfirmRoute.this, out.said);
                        }
                        finish();
                    }
                });
            }
        }).start();
    }

    /**
     * The label each step's target shows on the screen right now, so the confirmation can name it in his
     * words. Read from the live nodes, never from the plan: a model's idea of a label is not a screen.
     */
    private String[] labelsFor(WhatsAppStatusService svc, RoutePlan plan) {
        String[] out = new String[plan.steps.size()];
        for (int i = 0; i < out.length; i++) out[i] = "";
        if (svc == null) return out;
        try {
            AccessibilityNodeInfo root = svc.root();
            if (root == null) return out;
            int w = svc.screenWidth(), h = svc.screenHeight();
            for (int i = 0; i < plan.steps.size(); i++) {
                RoutePlan.Step s = plan.steps.get(i);
                // the plan names the stable tail of a view id, so the live node is found by its tail, and by
                // role and cell when it has no id: the same two ways the tap itself will look for it
                AccessibilityNodeInfo hit = find(root, s, w, h);
                if (hit == null) continue;
                String text = "";
                try { if (hit.getText() != null) text = String.valueOf(hit.getText()).trim(); } catch (Throwable ignored) { }
                if (text.length() == 0) {
                    try { if (hit.getContentDescription() != null) text = String.valueOf(hit.getContentDescription()).trim(); } catch (Throwable ignored) { }
                }
                out[i] = text;
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** The live node a step names: by the tail of its view id, or by its role sitting in its cell. */
    private AccessibilityNodeInfo find(AccessibilityNodeInfo root, RoutePlan.Step s, int w, int h) {
        java.util.ArrayDeque<AccessibilityNodeInfo> queue = new java.util.ArrayDeque<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        AccessibilityNodeInfo byCell = null;
        while (!queue.isEmpty() && guard++ < 4000) {
            AccessibilityNodeInfo n = queue.removeFirst();
            if (n == null) continue;
            if (s.tapId.length() > 0) {
                String id = "";
                try { id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName(); } catch (Throwable ignored) { }
                if (id.length() > 0 && Skel.idTail(id).equals(s.tapId)) return n;
            } else if (s.tapRole.length() > 0 && byCell == null) {
                try {
                    android.graphics.Rect r = new android.graphics.Rect();
                    n.getBoundsInScreen(r);
                    String cls = n.getClassName() == null ? "" : n.getClassName().toString();
                    if (Skel.role(cls).equals(s.tapRole) && Skel.cell(r.left, r.top, w, h).equals(s.tapCell)) byCell = n;
                } catch (Throwable ignored) { }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.addLast(ch);
            }
        }
        return byCell;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
}
