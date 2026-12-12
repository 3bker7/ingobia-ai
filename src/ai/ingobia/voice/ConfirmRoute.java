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
    public static final String EXTRA_PLAN = "plan";
    private static final long AUTO_CLOSE_MS = 45000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ran;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent in = getIntent();
        String encoded = in == null ? "" : in.getStringExtra(EXTRA_PLAN);
        final RoutePlan plan = RoutePlan.decode(encoded);
        if (plan == null) { finish(); return; }
        setContentView(build(plan));
        Notice.waiting();
        Speak.say(this, plan.describe());
        handler.postDelayed(new Runnable() {
            public void run() { if (!ran) finish(); }
        }, AUTO_CLOSE_MS);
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

        TextView body = new TextView(this);
        // the sentence is the model's; the id under it is what he is actually approving
        body.setText(plan.describeForScreen());
        body.setTextColor(0xFF1A1A1A);
        body.setTextSize(20);
        body.setLineSpacing(dp(6), 1f);
        body.setPadding(dp(4), 0, dp(4), dp(18));
        col.addView(body);

        final TextView go = new TextView(this);
        go.setText("نفّذ");
        go.setTextColor(Color.WHITE);
        go.setTextSize(26);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, dp(18), 0, dp(18));
        go.setBackground(box(Color.parseColor("#1E7B3C"), 16));
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ran) return;
                ran = true;
                go.setEnabled(false);
                go.setText("بينفذ…");
                run(plan);
            }
        });
        col.addView(go);

        TextView no = new TextView(this);
        no.setText("إلغاء");
        no.setTextColor(Color.parseColor("#B8BEC6"));
        no.setTextSize(20);
        no.setGravity(Gravity.CENTER);
        no.setPadding(0, dp(14), 0, dp(8));
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        col.addView(no);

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
                    public boolean tap(RoutePlan.Step s) { return svc.tapIn(plan.pkg, s.tapId, s.tapRole, s.tapCell); }
                    public void settle() { try { Thread.sleep(RouteExec.SETTLE_MS); } catch (Throwable ignored) { } }
                };
                final RouteRun.Out out = RouteExec.run(plan, ui);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (out.ok) {
                            // the key is the screen that succeeded: a null screen wrote a key nothing ever
                            // reads, so the failure counter of the real screen was never cleared
                            Skel last = lastRoot[0] == null ? null
                                    : SkelBuild.of(lastRoot[0], svc.screenWidth(), svc.screenHeight());
                            RouteSession.noteSuccess(plan.pkg, last);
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

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
}
