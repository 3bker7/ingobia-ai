package ai.ingobia.voice;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The page «وريني» opens: the last sentence the app heard, and what to do if it is wrong.
 *
 * <p>Ahmed's screen review, 19 December, item 6: this card opened the developer log - English words and a privacy
 * statement - and «وريني» does not mean that. The log is still there for the days it is needed; it is not what a
 * card on «ادخل» opens.
 */
public class LastScreen extends Activity {

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String said = "";
        try {
            said = getSharedPreferences("ingobia", MODE_PRIVATE).getString("last_heard", "");
        } catch (Throwable t) {
            SafeLog.add("LAST", "READ", "FAIL");
        }
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(0xFFF6F0E4);
        sc.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(20), dp(36), dp(20), dp(36));

        TextView title = new TextView(this);
        title.setText(LastPlan.TITLE);
        title.setTextSize(26);
        title.setTextColor(0xFF141414);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(20));
        col.addView(title);

        TextView line = new TextView(this);
        line.setText(LastPlan.heard(said));
        line.setTextSize(LastPlan.has(said) ? 28 : 22);
        line.setTextColor(0xFF141414);
        line.setGravity(Gravity.CENTER);
        line.setPadding(0, 0, 0, dp(18));
        col.addView(line);

        TextView again = new TextView(this);
        again.setText(LastPlan.AGAIN);
        again.setTextSize(18);
        again.setTextColor(0xFF5F594E);
        again.setGravity(Gravity.CENTER);
        again.setPadding(0, 0, 0, dp(26));
        col.addView(again);

        TextView back = new TextView(this);
        back.setText(LastPlan.BACK);
        back.setTextSize(26);
        back.setTextColor(0xFFFFFFFF);
        back.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(20));
        bg.setColor(0xFF141414);
        back.setBackground(bg);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        col.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88)));

        sc.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sc);
        Home.face(sc, false);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
