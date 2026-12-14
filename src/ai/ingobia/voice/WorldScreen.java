package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * «عالم إنجوبيا»: the sections, and nothing he can change.
 *
 * <p>He asked for two places on the twelfth: «ادخل» holds everything he can control and change, «عالم إنجوبيا»
 * holds all the sections. This is the second one, and the rule that keeps it the second one is that nothing here
 * writes: every row opens a list he can read, and the list is where a row is corrected or removed.
 *
 * <p>The sections are in Sections2, in his words, with the rule that decides which stored row belongs to which
 * section - so the screen and the test that checks the rule cannot disagree.
 */
public class WorldScreen extends Activity {

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        Notice.waiting();
    }

    private View build() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101418"));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText("عالم إنجوبيا");
        title.setTextColor(Color.WHITE);
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText("الأقسام");
        sub.setTextColor(Color.parseColor("#B8BEC6"));
        sub.setTextSize(18);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(14));
        col.addView(sub);

        // the unknown section appears only when it holds something: a heading for rows we did not understand
        // is honest when it is there and noise when it is always there
        List<Sections2.Section> shown = Sections2.shown(Records.Ledger.of(RecordStore.read(this)).lines);
        for (int i = 0; i < shown.size(); i++) {
            final Sections2.Section s = shown.get(i);
            col.addView(button(s.name + " — " + s.what, new View.OnClickListener() {
                public void onClick(View v) {
                    startActivity(RecordList.intent(WorldScreen.this, s.key));
                }
            }));
        }

        col.addView(button("كل الحركات", new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(RecordList.intent(WorldScreen.this));
            }
        }));

        return scroll;
    }

    private View button(String text, View.OnClickListener click) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        t.setTextColor(Color.parseColor("#101418"));
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(18));
        bg.setColor(0xFFFFFFFF);
        t.setBackground(bg);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(80));
        lp.topMargin = dp(10);
        t.setLayoutParams(lp);
        return t;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
