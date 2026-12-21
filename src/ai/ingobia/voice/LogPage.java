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
 * «اللي حصل في التطبيق»: the last few things that happened, each on one line he can read.
 *
 * <p>Ahmed's screen review, 19 December, item 18: this page was the developer's page - a monospaced log at 11sp, an
 * English field list, a privacy statement, and a row of switches marked as being for the developer. He is not a developer, and a page
 * that says it is not for him is a page that should not be in front of him.
 *
 * <p>What it shows now: the last things the app did, in its own Arabic, newest first, one per line, with the day and
 * the hour. Lines with Latin in them are left out - those are the app talking to itself, not to him. The full log is
 * still written and still copyable from here for the days it is needed.
 */
public class LogPage extends Activity {

    /** How many lines he sees: enough to answer «إيه اللي حصل»، and not a wall. */
    private static final int LINES = 12;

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
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(18), dp(24), dp(18), dp(24));

        TextView title = new TextView(this);
        title.setText(LogCopy.TITLE);
        title.setTextSize(26);
        title.setTextColor(0xFF141414);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(8));
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText(LogCopy.SUB);
        sub.setTextSize(18);
        sub.setTextColor(Ink.QUIET_ON_CREAM);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(18));
        col.addView(sub);

        String lines = LogCopy.readable(Trail.read(this), LINES);
        TextView body = new TextView(this);
        body.setText(lines.length() == 0 ? LogCopy.EMPTY : lines);
        body.setTextSize(18);
        body.setTextColor(0xFF141414);
        body.setGravity(Gravity.START);
        body.setLineSpacing(dp(8), 1f);
        col.addView(body);

        TextView copy = new TextView(this);
        copy.setText(LogCopy.SAFE_LABEL);
        copy.setTextSize(20);
        copy.setTextColor(0xFF141414);
        copy.setGravity(Gravity.CENTER);
        copy.setMinHeight(dp(48));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(18));
        bg.setColor(0xFFFFFDF8);
        bg.setStroke(dp(2), 0xFF141414);
        copy.setBackground(bg);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, dp(48));
        clp.topMargin = dp(20);
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText(LogCopy.TITLE, LogCopy.safe(LogBook.text())));
                    Speak.say(LogPage.this, LogCopy.SAFE_DONE);
                } catch (Throwable t) {
                    Speak.say(LogPage.this, "مش قادر أنسخ");
                }
            }
        });
        col.addView(copy, clp);

        // his own words, handed over by his own press: the page above shows what happened, and this button carries
        // the file of what he said so it can be measured as a real set (main's instruction, 21 December)
        TextView words = new TextView(this);
        words.setText(WordsShare.LABEL);
        words.setTextSize(20);
        words.setTextColor(0xFF141414);
        words.setGravity(Gravity.CENTER);
        words.setMinHeight(dp(48));
        GradientDrawable wbg = new GradientDrawable();
        wbg.setShape(GradientDrawable.RECTANGLE);
        wbg.setCornerRadius(dp(18));
        wbg.setColor(0xFFFFFDF8);
        wbg.setStroke(dp(2), 0xFF141414);
        words.setBackground(wbg);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, dp(48));
        wlp.topMargin = dp(10);
        words.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String said = WordsShare.share(LogPage.this);
                Speak.say(LogPage.this, said);
            }
        });
        col.addView(words, wlp);

        // «اختبر نفسك»: one press says what works on this phone and what needs a permission (main's instruction,
        // 21 December). It reads and shows only - no call, no send, no setting changed.
        TextView self = new TextView(this);
        self.setText(SelfCheck.TITLE);
        self.setTextSize(20);
        self.setTextColor(0xFF141414);
        self.setGravity(Gravity.CENTER);
        self.setMinHeight(dp(48));
        GradientDrawable sbg = new GradientDrawable();
        sbg.setShape(GradientDrawable.RECTANGLE);
        sbg.setCornerRadius(dp(18));
        sbg.setColor(0xFFEAF3E4);
        sbg.setStroke(dp(2), 0xFF141414);
        self.setBackground(sbg);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(48));
        slp.topMargin = dp(10);
        self.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new android.content.Intent(LogPage.this, SelfCheckPage.class));
            }
        });
        col.addView(self, slp);

        TextView note = new TextView(this);
        note.setText(WordsShare.NOTE);
        note.setTextSize(15);
        note.setTextColor(0xFF5A5A5A);
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = dp(6);
        col.addView(note, nlp);

        TextView back = new TextView(this);
        back.setText(LastPlan.BACK);
        back.setTextSize(20);
        back.setTextColor(0xFFFFFFFF);
        back.setGravity(Gravity.CENTER);
        GradientDrawable bbg = new GradientDrawable();
        bbg.setShape(GradientDrawable.RECTANGLE);
        bbg.setCornerRadius(dp(18));
        bbg.setColor(0xFF141414);
        back.setBackground(bbg);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(48));
        blp.topMargin = dp(10);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        col.addView(back, blp);

        sc.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sc);
        Home.face(sc, false);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
