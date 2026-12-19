package ai.ingobia.voice;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The first morning's one question, in two big buttons.
 *
 * <p>Main's review, 19 December: the big screen was reached from a grey line inside «ادخل», and the man who needs
 * it is the man who will not go into «ادخل». So the app asks once, on the first open, and the answer is kept.
 *
 * <p>The choice is stored as one word under «shape» in the app's own preferences. It is read by this screen, by
 * {@link Home} (which opens the simple screen instead of itself when that is the answer) and by the small line at
 * the bottom of the simple screen that leads back. Nothing else reads it, and nothing else decides it.
 */
public class ShapeScreen extends Activity {

    private static final String PREFS = "ingobia";
    private static final String KEY = "shape";

    /** What he chose, or "" when he has not been asked yet. */
    public static String saved(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        } catch (Throwable t) {
            return "";
        }
    }

    /** Keep his answer. A failed write is not hidden: the screen still opens what he pressed. */
    public static void remember(Context c, String shape) {
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, shape).commit();
        } catch (Throwable t) {
            SafeLog.add("SHAPE", "SAVE", "FAIL");
        }
    }

    /** True when the app must open on the simple screen. */
    public static boolean shouldOpenElder(Context c) {
        return ShapePick.elder(saved(c));
    }

    /** Ask once: only while no answer is stored. */
    public static void askIfNew(Activity a) {
        try {
            if (ShapePick.asked(saved(a))) return;
            a.startActivity(new Intent(a, ShapeScreen.class));
        } catch (Throwable t) {
            SafeLog.add("SHAPE", "ASK", "FAIL");
        }
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(0xFFF6F0E4);
        sc.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(20), dp(36), dp(20), dp(36));

        TextView ask = new TextView(this);
        ask.setText(ShapePick.ASK);
        ask.setTextSize(32);
        ask.setTextColor(0xFF141414);
        ask.setGravity(Gravity.CENTER);
        ask.setPadding(0, 0, 0, dp(24));
        col.addView(ask);

        String[] two = ShapePick.choices();
        for (int i = 0; i < two.length; i++) {
            col.addView(button(two[i], i == 0));
        }
        sc.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sc);
        Home.face(sc, false);
        Speak.say(this, ShapePick.ASK);
    }

    /** One answer, drawn as a button he can hit with a thumb: the big shape is the dark one, the plain is outlined. */
    private View button(final String label, boolean first) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(30);
        t.setTextColor(first ? 0xFFFFFFFF : 0xFF141414);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(22));
        g.setColor(first ? 0xFF141414 : 0xFFFFFDF8);
        if (!first) g.setStroke(dp(2), 0xFF141414);
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(120));
        lp.topMargin = dp(14);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { choose(ShapePick.pick(label)); }
        });
        return t;
    }

    /** Keep the answer, then open the screen he asked for: the big one, or the ordinary one underneath. */
    private void choose(String shape) {
        if (shape.length() == 0) return;
        remember(this, shape);
        if (ShapePick.ELDER.equals(shape)) {
            try { startActivity(ElderActivity.intent(this)); } catch (Throwable t) { }
        }
        finish();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
