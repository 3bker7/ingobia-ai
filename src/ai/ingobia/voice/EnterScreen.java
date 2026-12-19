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

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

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
        head.addView(backButton(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        }));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        col.addView(head, hlp);

        cards();
        col.addView(fontRow());
        col.addView(elderRow());
        Home.face(sc, false);
        return sc;
    }

    /**
     * The elder screen's way in: a quiet line under the cards, and one press opens it.
     *
     * <p>Owner's review of every screen, 19 December: the screen was dead. It stays closed to other apps (that is
     * what keeps another app's words out of his father's screen) and is opened from inside the app instead.
     */
    private View elderRow() {
        TextView row = new TextView(this);
        row.setText(EnterPlan.ELDER_LINE);
        row.setTextSize(EnterPlan.MIN_WORDS_SP);
        row.setTextColor(MUTED);
        row.setMinHeight(dp(EnterPlan.MIN_TOUCH_DP));
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(10), dp(16), dp(10), dp(16));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try { startActivity(ElderActivity.intent(EnterScreen.this)); }
                catch (Throwable t) { Speak.say(EnterScreen.this, "مش قادر أفتح الشاشة البسيطة"); }
            }
        });
        return row;
    }

    /**
     * The font size control (Ahmed's screen review, 19 December, item 12): one press, three sizes, and the screen
     * redraws at the size he chose. It says what it is now and what the press will do, because a control that only
     * says «حجم الخط» makes him press it to find out.
     */
    private View fontRow() {
        TextView row = new TextView(this);
        row.setText(FontPlan.HEAD + ": " + FontPlan.pressLine(FontScale.saved(this)));
        row.setTextSize(EnterPlan.MIN_WORDS_SP);
        row.setTextColor(INK);
        row.setGravity(Gravity.CENTER);
        row.setMinHeight(dp(EnterPlan.MIN_TOUCH_DP));
        row.setPadding(dp(10), dp(12), dp(10), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(18));
        bg.setColor(CARD);
        bg.setStroke(dp(2), INK);
        row.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        row.setLayoutParams(lp);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int next = FontPlan.next(FontScale.saved(EnterScreen.this));
                FontScale.save(EnterScreen.this, next);
                Speak.say(EnterScreen.this, "الخط بقى " + FontPlan.label(next));
                recreate();
            }
        });
        return row;
    }

    /** The voice pack: one big button while it is missing, and a plain «نازلة ✓» once it is on the phone. */
    private View packBlock() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final boolean ready = Pack.ready(this);
        final TextView line = new TextView(this);
        line.setText(EnterPlan.packLine(ready));
        line.setTextSize(15);
        line.setTextColor(MUTED);
        box.addView(line);
        final TextView progress = new TextView(this);
        progress.setTextSize(15);
        progress.setTextColor(MUTED);
        box.addView(progress);
        String label = EnterPlan.packButton(ready);
        if (label.length() == 0) return box;
        final TextView dl = new TextView(this);
        dl.setText(label);
        dl.setTextSize(22);
        dl.setTextColor(0xFFFFFFFF);
        dl.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(22));
        g.setColor(INK);
        dl.setBackground(g);
        dl.setPadding(dp(18), dp(14), dp(18), dp(14));
        final TextView size = new TextView(this);
        size.setText(EnterPlan.packSize(Pack.EXPECTED_BYTES));
        size.setTextSize(14);
        size.setTextColor(MUTED);
        dl.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dl.setEnabled(false);
                dl.setText("بينزّل...");
                new Thread(new Runnable() {
                    public void run() {
                        Pack.download(EnterScreen.this, new Pack.Progress() {
                            public void onProgress(final long done, final long total) {
                                runOnUiThread(new Runnable() {
                                    public void run() {
                                        int pct = total > 0 ? (int) (done * 100 / total) : 0;
                                        progress.setText(pct + "٪ · " + (done / (1024 * 1024)) + " من "
                                                + Math.max(1, total / (1024 * 1024)) + " ميجا");
                                    }
                                });
                            }
                            public void onDone(final boolean ok, final String message) {
                                runOnUiThread(new Runnable() {
                                    public void run() {
                                        cards();
                                        if (!ok) Speak.say(EnterScreen.this, message);
                                    }
                                });
                            }
                        });
                    }
                }).start();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        box.addView(dl, lp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(6);
        box.addView(size, slp);
        return box;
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
        // the ear card carries the way to get the voice: it was buried in the old settings screen and he could
        // not find it at all (Ahmed, 16 December)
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
        if (EnterPlan.CAP_EAR.equals(c.cap)) {
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = dp(12);
            card.addView(packBlock(), plp);
        }
        return card;
    }

    private View button(final EnterPlan.Card c) {
        TextView b = new TextView(this);
        b.setText(c.action);
        b.setTextSize(c.strong ? EnterPlan.MIN_WORDS_SP + 2 : EnterPlan.MIN_WORDS_SP);
        b.setTextColor(c.strong ? 0xFFFFFFFF : INK);
        b.setMinHeight(dp(EnterPlan.MIN_TOUCH_DP));
        b.setGravity(Gravity.CENTER);
        if (c.strong) {
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.RECTANGLE);
            g.setCornerRadius(dp(22));
            g.setColor(INK);
            b.setBackground(g);
            b.setPadding(dp(18), dp(12), dp(18), dp(12));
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
            // «وريني» means show me, not show me the log (Ahmed, 19 December, item 6)
            try { startActivity(new Intent(this, LastScreen.class)); }
            catch (Throwable t) { Speak.say(this, "مش قادر أفتح اللي حصل"); }
            return;
        }
        // «تفاصيل»: everything he can change today, on the settings screen that already holds it
        try { startActivity(new Intent(this, MainActivity.class)); }
        catch (Throwable t) { Speak.say(this, "مش قادر أفتح الإعدادات"); }
    }

    /**
     * The way back: a word and a shape, at the 48dp floor (Ahmed's screen review, 19 December, item 7).
     *
     * <p>It was a 46dp circle with a bare «›» in it. A word says where it goes; an arrow on its own is a puzzle.
     */
    private TextView backButton(View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(EnterPlan.BACK);
        t.setTextSize(EnterPlan.MIN_WORDS_SP);
        t.setTextColor(INK);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(18));
        g.setColor(CARD);
        g.setStroke(dp(1), BORDER);
        t.setBackground(g);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(96), dp(EnterPlan.MIN_TOUCH_DP));
        t.setLayoutParams(lp);
        return t;
    }
}
