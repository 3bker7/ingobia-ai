package ai.ingobia.voice;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The whole log on one page, reached from the header. It exists so that copying it out is a deliberate
 * act with the two choices side by side: the safe copy with his words taken out, and the full one that
 * says on it, and under it, that his words are in there.
 */
public final class LogPage extends Activity {

    private static final int INK = 0xFF141414;
    private static final int CREAM = 0xFFF6F0E4;
    private static final int MUTED = 0xFF6B6455;

    private TextView status;
    private TextView body;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        render();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private boolean on(String key) {
        return getSharedPreferences("ingobia", MODE_PRIVATE).getBoolean(key, false);
    }

    /** One developer switch: the state, what it does, and one press to change it. */
    private TextView devSwitch(final String key, final String name, final String why) {
        final TextView t = new TextView(this);
        t.setTextSize(15);
        t.setTextColor(INK);
        t.setPadding(dp(10), dp(10), dp(10), dp(10));
        t.setText(name + ": " + (on(key) ? "شغال" : "مقفول") + "\n" + why);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !on(key);
                getSharedPreferences("ingobia", MODE_PRIVATE).edit().putBoolean(key, now).commit();
                t.setText(name + ": " + (now ? "شغال" : "مقفول") + "\n" + why);
                setStatus(now ? "اتفتح «" + name + "» — قول أمر وشوف" : "اتقفل «" + name + "»");
            }
        });
        return t;
    }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(radius));
        d.setColor(color);
        return d;
    }

    private TextView button(String text, int size) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setBackground(box(INK, 12));
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        return t;
    }

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(CREAM);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16), dp(22), dp(16), dp(22));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(LogCopy.TITLE);
        title.setTextSize(26);
        title.setTextColor(INK);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView back = button("رجوع", 14);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(head);

        TextView sub = new TextView(this);
        sub.setText("ده كل اللي البرنامج عمله. اللي بيتنسخ من غير كلامك الأول، والكامل لو انت اللي هتبعته.");
        sub.setTextSize(13);
        sub.setTextColor(MUTED);
        sub.setPadding(0, dp(8), 0, dp(12));
        root.addView(sub);

        status = new TextView(this);
        status.setText("");
        status.setTextSize(13);
        status.setTextColor(INK);
        status.setPadding(0, 0, 0, dp(10));
        root.addView(status);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView safe = button(LogCopy.SAFE_LABEL, 14);
        safe.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                copy(LogCopy.safe(LogBook.text()));
                setStatus(LogCopy.SAFE_DONE);
            }
        });
        row.addView(safe, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView full = button(LogCopy.FULL_LABEL, 14);
        full.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                copy(LogCopy.full(LogBook.text()));
                setStatus(LogCopy.FULL_DONE);
            }
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        flp.leftMargin = dp(8);
        row.addView(full, flp);
        root.addView(row);

        // ---- the user-experience log: off by default, the consent sentence, the fields, one press to delete
        LinearLayout ux = new LinearLayout(this);
        ux.setOrientation(LinearLayout.VERTICAL);
        ux.setBackground(box(0xFFF4F1EA, 14));
        ux.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView uxHead = new TextView(this);
        uxHead.setTextSize(15);
        uxHead.setTextColor(INK);
        uxHead.setText("تسجيل تجربتك");
        ux.addView(uxHead);

        final TextView uxState = new TextView(this);
        uxState.setTextSize(13);
        uxState.setTextColor(MUTED);
        uxState.setPadding(0, dp(6), 0, dp(8));
        uxState.setText(UxStore.stateLine(this));
        ux.addView(uxState);

        TextView uxDevice = new TextView(this);
        uxDevice.setTextSize(12);
        uxDevice.setTextColor(MUTED);
        uxDevice.setPadding(0, 0, 0, dp(6));
        uxDevice.setText("التليفون: " + UxLog.deviceFacts(Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
                Build.MANUFACTURER, Build.MODEL, Build.VERSION.SDK_INT >= 30));
        ux.addView(uxDevice);

        TextView uxConsent = new TextView(this);
        uxConsent.setTextSize(13);
        uxConsent.setTextColor(INK);
        uxConsent.setText(UxLog.CONSENT);
        ux.addView(uxConsent);

        TextView uxFields = new TextView(this);
        uxFields.setTextSize(12);
        uxFields.setTextColor(MUTED);
        StringBuilder fl = new StringBuilder("اللي بيتكتب:\n");
        for (int i = 0; i < UxLog.FIELDS.length; i++) fl.append("• ").append(UxLog.FIELDS[i]).append('\n');
        uxFields.setText(fl.toString());
        uxFields.setPadding(0, dp(8), 0, dp(8));
        ux.addView(uxFields);

        LinearLayout uxRow = new LinearLayout(this);
        uxRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView uxSwitch = button(UxStore.on(this) ? "اقفل التسجيل" : "شغّل التسجيل", 14);
        uxSwitch.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = !UxStore.on(LogPage.this);
                UxStore.set(LogPage.this, now);
                uxSwitch.setText(now ? "اقفل التسجيل" : "شغّل التسجيل");
                uxState.setText(UxStore.stateLine(LogPage.this));
                setStatus(now ? "التسجيل شغال" : "التسجيل اتقفل — مفيش حاجة بتتكتب من دلوقتي");
            }
        });
        uxRow.addView(uxSwitch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView uxDelete = button("امسح الملف", 14);
        uxDelete.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean had = UxStore.clear(LogPage.this);
                setStatus(had ? "الملف اتمسح" : "مفيش ملف يتمسح");
                uxState.setText(UxStore.stateLine(LogPage.this));
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dlp.leftMargin = dp(8);
        uxRow.addView(uxDelete, dlp);
        ux.addView(uxRow);
        root.addView(ux);

        // the warning stays on the page, not only in a toast that disappears
        TextView warn = new TextView(this);
        warn.setText(LogCopy.FULL_WARNING);
        warn.setTextSize(12);
        warn.setTextColor(0xFFB3261E);
        warn.setPadding(0, dp(6), 0, dp(12));
        root.addView(warn);

        // Developer only: the two switches that change how a sentence is read. Both off by default, both
        // reachable from this screen alone, and nothing on the main screen mentions them.
        TextView devTitle = new TextView(this);
        devTitle.setText("للمطوّر — مش محتاج تلمسهم");
        devTitle.setTextSize(13);
        devTitle.setTextColor(MUTED);
        devTitle.setPadding(0, dp(14), 0, dp(6));
        root.addView(devTitle);
        root.addView(devSwitch(Understanding.PREF, "الموديل المتدرب (شغال افتراضيًا)",
                "يفهم الجملة بموديل متدرب بدل القواعد، ولو مش متأكد أو بطيء أو التليفون سخن بيرجع للقواعد"));
        root.addView(devSwitch("correct_on", "المصحح",
                "يصلّح الكلمة اللي المايك سمعها غلط، وبس لو التصحيح أوضح من اللي قلته"));

        body = new TextView(this);
        body.setTextSize(11);
        body.setTextColor(INK);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextDirection(View.TEXT_DIRECTION_LTR);
        root.addView(body);

        sc.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    private void render() {
        if (body == null) return;
        String all = LogBook.text();
        if (all.length() == 0) all = Trail.read(this);
        // the page shows the same masked lines the settings screen shows; the full text only ever
        // leaves the phone when he presses the full button
        body.setText(LogCopy.safe(all));
    }

    private void setStatus(String s) {
        if (status != null) status.setText(s);
    }

    private void copy(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("ingobia-log", text));
        } catch (Throwable ignored) { }
    }
}
