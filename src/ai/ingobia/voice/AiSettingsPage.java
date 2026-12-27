package ai.ingobia.voice;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * «إعدادات الكلام والذكاء»: the six rows of the design, each one showing what the app really does, and changing only what
 * the app can honour. The words come from {@link AiSettingsPlan}, so a row cannot say one thing here and
 * another thing in a test.
 */
public final class AiSettingsPage extends Activity {

    private static final int CREAM = 0xFFF6F2EA;
    private static final int INK = 0xFF17130F;
    private static final int MUTED = 0xFF6E655A;
    private static final int BORDER = 0xFFDED4C3;
    private static final int CARD = 0xFFFFFDF8;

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

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(CREAM);
        sc.setFillViewport(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dp(20), dp(26), dp(20), dp(26));
        sc.addView(col, new ViewGroup.LayoutParams(-1, -2));

        // the header: the name in the middle, and one round way back
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("إعدادات الكلام والذكاء");
        title.setTextSize(26);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        head.addView(title, tlp);
        head.addView(roundButton("›", new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        }));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(14);
        col.addView(head, hlp);

        rows();
        Home.face(sc, false);
        return sc;
    }

    /** The six rows, rebuilt from the truth every time something changes. */
    private void rows() {
        while (col.getChildCount() > 1) col.removeViewAt(col.getChildCount() - 1);
        AiSettingsPlan.State s = AiSettings.state(this);
        s.lastTurn = GiveUpStore.last(this);
        col.addView(lastCard(s.lastTurn));
        for (AiSettingsPlan.Row r : AiSettingsPlan.rows(s)) col.addView(card(r));
    }

    /** «آخر مرة»: how the last request ended, as its own card and not as a row among the settings. */
    private View lastCard(String line) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(26));
        bg.setColor(CARD);
        bg.setStroke(dp(1), BORDER);
        c.setBackground(bg);
        TextView t = new TextView(this);
        t.setText("آخر مرة");
        t.setTextSize(14);
        t.setTextColor(MUTED);
        c.addView(t);
        TextView v = new TextView(this);
        String body = line == null ? "" : line;
        // the card's own title is «آخر مرة», so the line under it does not say it again
        if (body.startsWith("آخر مرة: ")) body = body.substring("آخر مرة: ".length());
        if (body.length() == 0) body = "لسه ماسمعتش منك حاجة";
        v.setText(body);
        v.setTextSize(17);
        v.setTextColor(INK);
        v.setPadding(0, dp(6), 0, 0);
        c.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }

    private View card(final AiSettingsPlan.Row r) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(26));
        bg.setColor(CARD);
        bg.setStroke(dp(1), BORDER);
        card.setBackground(bg);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(14);
        card.setLayoutParams(clp);

        TextView label = new TextView(this);
        label.setText(r.label);
        label.setTextSize(21);
        label.setTextColor(INK);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        card.addView(label, llp);
        card.addView(control(r));
        return card;
    }

    private View control(final AiSettingsPlan.Row r) {
        if (r.kind == AiSettingsPlan.TOGGLE) {
            final boolean on = r.value.equals("شغال");
            final SwitchView sw = new SwitchView(this, on);
            LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(dp(52), dp(30));
            swlp.leftMargin = dp(10);
            sw.setLayoutParams(swlp);
            sw.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean now = !on;
                    sw.setOn(now);
                    boolean saved;
                    if (AiSettingsPlan.R_LEARN.equals(r.id)) saved = AiSettings.setLearn(AiSettingsPage.this, now);
                    else saved = AiSettings.setSpeak(AiSettingsPage.this, now);
                    rows();
                    if (!saved) { Speak.say(AiSettingsPage.this, "ماعرفتش أحفظ الاختيار"); return; }
                    Speak.say(AiSettingsPage.this, now ? "شغال" : "مقفول");
                }
            });
            return sw;
        }

        if (r.kind == AiSettingsPlan.STATUS) {
            TextView v = new TextView(this);
            v.setText(r.value);
            v.setTextSize(15);
            v.setTextColor(MUTED);
            v.setGravity(Gravity.CENTER);
            v.setPadding(dp(12), dp(8), dp(12), dp(8));
            if (AiSettingsPlan.R_ALONE.equals(r.id)) {
                // the permissions row is not a switch: it opens the phone's own page for this app
                v.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) { openAppSettings(); }
                });
            } else if (AiSettingsPlan.R_ASK.equals(r.id)) {
                // and the ask row is not a switch either: pressing it says what it means
                v.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) { Speak.say(AiSettingsPage.this, AiSettingsPlan.ASK_MEANING); }
                });
            }
            return v;
        }

        // a chip: the current value, and a press to change it
        TextView chip = new TextView(this);
        chip.setText(r.value + " ‹");
        chip.setTextSize(16);
        chip.setTextColor(INK);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(16), dp(8), dp(16), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(18));
        g.setColor(0xFFF1EADC);
        chip.setBackground(g);
        chip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (AiSettingsPlan.R_NAME.equals(r.id)) askName();
                else if (AiSettingsPlan.R_MODE_PACK.equals(r.id) || AiSettingsPlan.R_MODE_PHONE.equals(r.id)) {
                    String want = AiSettingsPlan.R_MODE_PACK.equals(r.id) ? EnginePick.VOSK : EnginePick.GOOGLE;
                    boolean saved = AiSettings.setEngine(AiSettingsPage.this, want);
                    rows();
                    if (!saved) { Speak.say(AiSettingsPage.this, "ماعرفتش أحفظ الاختيار"); return; }
                    String line = Ear.modeLine(want, VoskPack.ready(AiSettingsPage.this),
                            GoogleEar.available(AiSettingsPage.this));
                    Speak.say(AiSettingsPage.this, "بقيت بسمع " + line);
                    if (line.indexOf("نزّل حزمة العربي") >= 0) {
                        startActivity(new android.content.Intent(AiSettingsPage.this, MainActivity.class));
                    }
                }
                else if (AiSettingsPlan.R_EAR.equals(r.id)) {
                    String next = AiSettingsPlan.nextEngine(AiSettings.engine(AiSettingsPage.this));
                    boolean saved = AiSettings.setEngine(AiSettingsPage.this, next);
                    rows();
                    if (!saved) { Speak.say(AiSettingsPage.this, "ماعرفتش أحفظ الاختيار"); return; }
                    // the switch is never silent: the status line says which mode is running now, and if the pack
                    // is not on the phone it says so and opens the screen where it is downloaded (main, 27 December)
                    String line = Ear.modeLine(next, VoskPack.ready(AiSettingsPage.this),
                            GoogleEar.available(AiSettingsPage.this));
                    Speak.say(AiSettingsPage.this, "بقيت بسمع " + line);
                    if (line.indexOf("نزّل حزمة العربي") >= 0) {
                        startActivity(new android.content.Intent(AiSettingsPage.this, MainActivity.class));
                    }
                }
            }
        });
        return chip;
    }

    /** The name is typed by him, said back before it is saved, and the first screen uses it from then on. */
    private void askName() {
        final EditText in = new EditText(this);
        in.setText(AiSettings.name(this));
        in.setTextSize(20);
        in.setSingleLine(true);
        in.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        in.setGravity(Gravity.CENTER);
        new AlertDialog.Builder(this)
                .setTitle("اسم النداء")
                .setMessage("اكتب الاسم اللي تناديني بيه")
                .setView(in)
                .setPositiveButton("احفظ", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String said = in.getText() == null ? "" : in.getText().toString();
                        String clean = AiSettingsPlan.cleanName(said);
                        if (clean.length() == 0) {
                            Speak.say(AiSettingsPage.this, "الاسم فاضي — ماغيرتش حاجة");
                            return;
                        }
                        boolean saved = AiSettings.setName(AiSettingsPage.this, clean);
                        rows();
                        Speak.say(AiSettingsPage.this, saved
                                ? "من دلوقتي قول يا " + clean
                                : "ماعرفتش أحفظ الاسم");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void openAppSettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            Speak.say(this, "مش لاقي شاشة الأذونات — افتحها من إعدادات التليفون");
        }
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
