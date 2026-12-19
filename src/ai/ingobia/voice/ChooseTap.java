package ai.ingobia.voice;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The screen that turns a proposal into his decision.
 *
 * <p>The route path matches an exact label and that does not change. When it does not find one, {@link TapAsk}
 * decides what to say: one close control is a question naming it, two are a question asking which. This screen
 * shows that question with big buttons and his words, and nothing is pressed until he presses it.
 *
 * <p>What it is not: a picker that acts. It records what he chose in {@link #picked} and finishes. The caller that
 * is mid-walk reads it and does the pressing, so the write-ahead tap gate still sees every tap.
 */
public final class ChooseTap extends Activity {

    public static final String EXTRA_SAY = "say";
    public static final String EXTRA_A = "a";
    public static final String EXTRA_B = "b";
    public static final String EXTRA_ALABEL = "alabel";
    public static final String EXTRA_BLABEL = "blabel";

    /** The id he chose, "" until he chooses, and NEVER when he backs out. */
    public static volatile String picked = "";
    /** True when he answered the question at all, including answering "no". */
    public static volatile boolean answered = false;

    public static void ask(Context c, TapAsk q) {
        picked = "";
        answered = false;
        Intent i = new Intent(c, ChooseTap.class);
        i.putExtra(EXTRA_SAY, q.said);
        if (q.kind == TapAsk.ONE) {
            i.putExtra(EXTRA_A, q.proposedId());
            i.putExtra(EXTRA_ALABEL, labelOf(q.one));
        } else {
            i.putExtra(EXTRA_A, q.a == null ? "" : q.a.viewId);
            i.putExtra(EXTRA_ALABEL, labelOf(q.a));
            i.putExtra(EXTRA_B, q.b == null ? "" : q.b.viewId);
            i.putExtra(EXTRA_BLABEL, labelOf(q.b));
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Throwable t) { Speak.say(c, q.said); }
    }

    private static String labelOf(Match.Node n) {
        if (n == null) return "";
        if (n.text != null && n.text.length() > 0) return n.text;
        if (n.desc != null && n.desc.length() > 0) return n.desc;
        return n.viewId;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String say = getIntent().getStringExtra(EXTRA_SAY);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));

        TextView t = new TextView(this);
        t.setText(say == null || say.length() == 0 ? "أنهي واحد؟" : say);
        t.setTextSize(20);
        root.addView(t);

        String aId = getIntent().getStringExtra(EXTRA_A);
        String aLabel = getIntent().getStringExtra(EXTRA_ALABEL);
        String bId = getIntent().getStringExtra(EXTRA_B);
        String bLabel = getIntent().getStringExtra(EXTRA_BLABEL);
        if (aId != null && aId.length() > 0) root.addView(button(aLabel, aId));
        if (bId != null && bId.length() > 0) root.addView(button(bLabel, bId));
        root.addView(no());
        setContentView(root);
        // he must hear the question too: the screen is the record, the voice is how he uses it
        Speak.say(this, say);
    }

    private Button button(String label, final String id) {
        Button btn = new Button(this);
        btn.setText(label == null || label.length() == 0 ? "ده" : label);
        btn.setTextSize(22);
        btn.setPadding(dp(16), dp(14), dp(16), dp(14));
        btn.setMinHeight(dp(48));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(12), 0, dp(12));
        btn.setLayoutParams(lp);
        btn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                picked = id;
                answered = true;
                finish();
            }
        });
        return btn;
    }

    private Button no() {
        Button btn = new Button(this);
        btn.setText("لأ، مفيش حاجة");
        btn.setTextSize(20);
        btn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                picked = "";
                answered = true;
                finish();
            }
        });
        return btn;
    }

    @Override public void onBackPressed() {
        picked = "";
        answered = true;
        super.onBackPressed();
    }
}
