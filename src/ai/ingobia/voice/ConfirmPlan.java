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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Every step of one plan on one screen, in order, in Arabic, with the exact name and the exact text.
 * One button confirms all of it, and it can be pressed once. Closing the screen, or waiting, runs nothing.
 */
public class ConfirmPlan extends Activity {

    public static final String EXTRA_ID = "id";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_PLAN = "plan";
    private static final long AUTO_CLOSE_MS = 30000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ran;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent in = getIntent();
        String text = in == null ? "" : in.getStringExtra(EXTRA_TEXT);
        if (text == null || text.length() == 0) { finish(); return; }
        setContentView(build(text));
        Notice.waiting();
        Speak.say(this, text);
        handler.postDelayed(new Runnable() {
            public void run() {
                if (ran) return;
                ran = true;
                Pending.cancel(getIntent() == null ? null : getIntent().getStringExtra(EXTRA_ID));
                Notice.result("مفيش حاجة اتعملت");
                finish();
            }
        }, AUTO_CLOSE_MS);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private View build(final String text) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101418"));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText("هيحصل الآتي");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        TextView body = new TextView(this);
        body.setText(text);
        body.setTextColor(Color.parseColor("#E8EAED"));
        body.setTextSize(20);
        body.setPadding(0, dp(18), 0, dp(18));
        body.setLineSpacing(dp(6), 1f);
        col.addView(body);

        final TextView go = new TextView(this);
        go.setText("نفّذ");
        go.setTextColor(Color.WHITE);
        go.setTextSize(24);
        go.setGravity(Gravity.CENTER);
        go.setPadding(0, dp(18), 0, dp(18));
        go.setBackground(box(Color.parseColor("#1E7B3C"), 16));
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ran) return;                    // one press is the whole confirmation
                ran = true;
                go.setEnabled(false);
                go.setText("بينفذ…");
                Intent in = getIntent();
                String id = in == null ? null : in.getStringExtra(EXTRA_ID);
                Plan plan = Pending.take(id, System.currentTimeMillis());
                String shown = in == null ? "" : in.getStringExtra(EXTRA_PLAN);
                if (plan != null && shown != null && shown.length() > 0 && !shown.equals(plan.encode())) {
                    // the plan that runs must be the plan on the screen, word for word
                    plan = null;
                }
                if (plan == null) {
                    // expired, already used, or a different plan than the one on screen
                    go.setText("خلص وقتها — قولها تاني");
                    Notice.failed("الشاشة دي خلص وقتها — قولها تاني");
                    Speak.say(ConfirmPlan.this, "الشاشة دي خلص وقتها — قولها تاني");
                    return;
                }
                // the send record is keyed on this screen's own id: one press, one send
                PlanRun.run(ConfirmPlan.this, plan, id);
                finish();
            }
        });
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(-1, -2);
        goLp.topMargin = dp(10);
        col.addView(go, goLp);

        TextView no = new TextView(this);
        no.setText("إلغاء");
        no.setTextColor(Ink.CANCEL_DARK);
        no.setMinHeight(dp(88));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setShape(GradientDrawable.RECTANGLE);
        cancelBg.setCornerRadius(dp(18));
        cancelBg.setColor(Color.TRANSPARENT);
        cancelBg.setStroke(dp(2), Ink.CANCEL_DARK);
        no.setBackground(cancelBg);
        no.setTextSize(20);
        no.setGravity(Gravity.CENTER);
        no.setPadding(0, dp(16), 0, dp(8));
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ran = true;
                Pending.cancel(getIntent() == null ? null : getIntent().getStringExtra(EXTRA_ID));
                finish();
            }
        });
        col.addView(no);
        return scroll;
    }
}
