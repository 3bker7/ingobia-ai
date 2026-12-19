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
 * The two real choices when a step stops: retry it, or open the app so he finishes it himself, or drop the
 * rest. Big buttons, his words, one tap. Nothing here decides anything else.
 */
public final class ChooseNext extends Activity {

    public static final String EXTRA_SAY = "say";
    public static final String EXTRA_PKG = "pkg";

    /** What he picked, for the caller to act on; "" until he picks. */
    public static volatile String picked = "";

    public static void ask(Context c, String say, String pkg) {
        picked = "";
        Intent i = new Intent(c, ChooseNext.class);
        i.putExtra(EXTRA_SAY, say);
        i.putExtra(EXTRA_PKG, pkg);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Throwable t) { Speak.say(c, say); }
    }

    /** Pixels are not a size: the same 24 is a thumb-sized gap on one phone and a hairline on another (item 9). */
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
        t.setText(say == null ? "الخطوة وقفت" : say);
        t.setTextSize(20);
        root.addView(t);

        root.addView(button(Walk.CHOICE_RETRY));
        root.addView(button(Walk.CHOICE_OPEN));
        root.addView(button(Walk.CHOICE_STOP));
        setContentView(root);
    }

    private Button button(final String label) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(20);
        btn.setPadding(dp(16), dp(14), dp(16), dp(14));
        btn.setMinHeight(dp(48));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                picked = label;
                Trail.add(ChooseNext.this, "اختار: " + label);
                finish();
            }
        });
        return btn;
    }
}
