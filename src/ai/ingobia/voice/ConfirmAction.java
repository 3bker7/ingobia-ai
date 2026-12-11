package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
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
 * What the model proposed, shown as one plain Arabic sentence with the exact name, number and text,
 * and nothing happens unless «نفّذ» is pressed. Closing it, or waiting, does nothing at all.
 */
public class ConfirmAction extends Activity {

    public static final String EXTRA_WHAT = "what";
    public static final String EXTRA_VERB = "verb";
    public static final String EXTRA_TARGET = "target";
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_NUMBER = "number";
    public static final String EXTRA_TEXT = "text";
    private static final long AUTO_CLOSE_MS = 20000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ran;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent in = getIntent();
        final String what = in == null ? "" : in.getStringExtra(EXTRA_WHAT);
        if (what == null || what.length() == 0) { finish(); return; }
        setContentView(build(what, in));
        Speak.say(this, what);
        handler.postDelayed(new Runnable() {
            public void run() { if (!ran) finish(); }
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

    private View build(final String what, final Intent in) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF7F5F0);
        root.setPadding(dp(20), dp(28), dp(20), dp(20));

        TextView head = new TextView(this);
        head.setText("هيحصل إيه؟");
        head.setTextSize(20);
        head.setTextColor(0xFF1B1B1B);
        root.addView(head);

        TextView body = new TextView(this);
        body.setText(what);
        body.setTextSize(19);
        body.setTextColor(0xFF2A2A2A);
        body.setPadding(0, dp(12), 0, dp(22));
        root.addView(body);

        TextView yes = new TextView(this);
        yes.setText("نفّذ");
        yes.setTextSize(22);
        yes.setGravity(Gravity.CENTER);
        yes.setTextColor(0xFFFFFFFF);
        yes.setBackground(box(0xFF1B1B1B, 18));
        yes.setPadding(dp(16), dp(18), dp(16), dp(18));
        yes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (ran) return;
                ran = true;
                handler.removeCallbacksAndMessages(null);
                String verb = in == null ? "" : in.getStringExtra(EXTRA_VERB);
                String target = in == null ? "" : in.getStringExtra(EXTRA_TARGET);
                String name = in == null ? "" : in.getStringExtra(EXTRA_NAME);
                String number = in == null ? "" : in.getStringExtra(EXTRA_NUMBER);
                String text = in == null ? "" : in.getStringExtra(EXTRA_TEXT);
                java.util.List<String> args = new java.util.ArrayList<String>();
                if (text != null && text.length() > 0) args.add(text);
                Action a = new Action(verb, target, args);
                BrainRun.execute(ConfirmAction.this, a, target, name, number, null);
                finish();
            }
        });
        root.addView(yes, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView no = new TextView(this);
        no.setText("إلغاء");
        no.setTextSize(18);
        no.setGravity(Gravity.CENTER);
        no.setTextColor(0xFF6B6B6B);
        no.setPadding(dp(16), dp(16), dp(16), dp(16));
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lpNo = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpNo.topMargin = dp(10);
        root.addView(no, lpNo);

        scroll.addView(root);
        return scroll;
    }
}
