package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * «ادخل»: the four cards of the design. Each one says what is true now, and one press does the thing the card is
 * about. The words come from {@link EnterPlan}, so the screen and its test cannot drift apart.
 */
public final class EnterScreen extends Activity {

    private static final int CREAM = 0xFFF6F2EA;
    private static final int INK = 0xFF17130F;
    private static final int MUTED = 0xFF6E655A;
    private static final int BORDER = 0xFFDED4C3;
    private static final int CARD = 0xFFFFFDF8;
    public static final String SITE = "https://3bker7.github.io/ingobia-ai/";

    private LinearLayout col;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private EnterPlan.State state() {
        EnterPlan.State s = new EnterPlan.State();
        s.engine = AiSettings.engine(this);
        s.version = versionOrNothing();
        try {
            s.lastHeard = getSharedPreferences("ingobia", MODE_PRIVATE).getString("last_heard", "");
        } catch (Throwable ignored) { }
        s.packReady = Pack.ready(this);
        return s;
    }

    /** The version on the phone, or nothing: a screen never shows a question mark where a number belongs. */
    private String versionOrNothing() {
        try {
            String v = Updater.versionName(this);
            if (v == null) return "";
            v = v.trim();
            if (v.length() == 0 || v.equals("?") || v.equals("null")) return "";
            return v;
        } catch (Throwable t) {
            return "";
        }
    }

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(CREAM);
        sc.setFillViewport(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(20), dp(26), dp(20), dp(26));
        sc.addView(col, new ViewGroup.LayoutParams(-1, -2));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(EnterPlan.TITLE);
        title.setTextSize(26);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(roundButton("›", new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        }));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        col.addView(head, hlp);

        cards();
        Home.face(sc, false);
        return sc;
    }

    private void cards() {
        while (col.getChildCount() > 1) col.removeViewAt(col.getChildCount() - 1);
        for (EnterPlan.Card c : EnterPlan.cards(state())) col.addView(card(c));
    }

    private View card(final EnterPlan.Card c) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(26));
        bg.setColor(CARD);
        bg.setStroke(dp(1), BORDER);
        card.setBackground(bg);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(14);
        card.setLayoutParams(clp);

        TextView cap = new TextView(this);
        cap.setText(c.cap);
        cap.setTextSize(15);
        cap.setTextColor(MUTED);
        card.addView(cap);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        row.addView(button(c));
        TextView value = new TextView(this);
        value.setText(c.value);
        value.setTextSize(22);
        value.setTextColor(INK);
        value.setMaxLines(2);
        value.setGravity(Gravity.END);
        value.setPadding(dp(10), 0, 0, 0);
        row.addView(value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(8);
        card.addView(row, rlp);
        return card;
    }

    private View button(final EnterPlan.Card c) {
        TextView b = new TextView(this);
        b.setText(c.action);
        b.setTextSize(c.strong ? 18 : 15);
        b.setTextColor(c.strong ? 0xFFFFFFFF : MUTED);
        b.setGravity(Gravity.CENTER);
        if (c.strong) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.RECTANGLE);
            g.setCornerRadius(dp(22));
            g.setColor(INK);
            b.setBackground(g);
            b.setPadding(dp(18), dp(9), dp(18), dp(9));
        }
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { press(c); }
        });
        return b;
    }

    /** What each card's press really does. */
    private void press(EnterPlan.Card c) {
        if (EnterPlan.ACT_EAR.equals(c.action)) {
            String next = AiSettingsPlan.nextEngine(AiSettings.engine(this));
            boolean saved = AiSettings.setEngine(this, next);
            cards();
            Speak.say(this, saved ? "السماع بقى " + AiSettingsPlan.engineWords(next) : "ماعرفتش أحفظ الاختيار");
            return;
        }
        if (EnterPlan.ACT_UPDATE.equals(c.action)) {
            // the new version lives on the site; this opens it, it does not install anything by itself
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE))); }
            catch (Throwable t) { Speak.say(this, "مش لاقي متصفح أفتح بيه الموقع"); }
            return;
        }
        if (EnterPlan.ACT_LAST.equals(c.action)) {
            try { startActivity(new Intent(this, LogPage.class)); }
            catch (Throwable t) { Speak.say(this, "مش قادر أفتح اللوج"); }
            return;
        }
        // «تفاصيل»: everything he can change today, on the settings screen that already holds it
        try { startActivity(new Intent(this, MainActivity.class)); }
        catch (Throwable t) { Speak.say(this, "مش قادر أفتح الإعدادات"); }
    }

    private TextView roundButton(String mark, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(mark);
        t.setTextSize(20);
        t.setTextColor(INK);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(CARD);
        g.setStroke(dp(1), BORDER);
        t.setBackground(g);
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        return t;
    }
}
