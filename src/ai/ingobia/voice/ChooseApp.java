package ai.ingobia.voice;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The first time something is to be played, the owner picks the app himself: nothing is chosen or
 * saved on his behalf. It works from anywhere, including from the background listening service.
 */
public class ChooseApp extends Activity {

    public static final String EXTRA_QUERY = "query";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView clock;

    /** How long the app question waits now that the wait is shown and said (Ahmed, 19 December). */
    private static final long AUTO_CLOSE_MS = 30000L;
    private LinearLayout list;
    private TextView head;

    public static final String EXTRA_PKGS = "pkgs";
    public static final String EXTRA_LABELS = "labels";
    public static final String EXTRA_SPOKEN = "spoken";

    /** A short list of apps that all fit the spoken name; the pick is remembered for those words. */
    public static void show(Context c, String spoken, java.util.List<AppIndex.Hit> hits, Runner.Sink sink) {
        try {
            String[] pkgs = new String[hits.size()];
            String[] labels = new String[hits.size()];
            for (int i = 0; i < hits.size(); i++) {
                labels[i] = hits.get(i).label;
                android.content.ComponentName cn = hits.get(i).intent.getComponent();
                pkgs[i] = cn == null ? "" : cn.getPackageName();
            }
            Intent i = new Intent(c, ChooseApp.class);
            i.putExtra(EXTRA_PKGS, pkgs);
            i.putExtra(EXTRA_LABELS, labels);
            i.putExtra(EXTRA_SPOKEN, spoken);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            sink.say("مش قادر أفتح شاشة البرامج");
            Speak.say(c, "مش قادر أفتح شاشة البرامج");
        }
    }

    /** Opens the picker from wherever the command came from. The screen does the talking. */
    public static void ask(Context c, String query, Runner.Sink sink) {
        try {
            Intent i = new Intent(c, ChooseApp.class);
            i.putExtra(EXTRA_QUERY, query);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            sink.say("مش قادر أفتح شاشة البرامج");
            Speak.say(c, "مش قادر أفتح شاشة البرامج");
        }
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        String[] rawPkgs = getIntent() == null ? null : getIntent().getStringArrayExtra(EXTRA_PKGS);
        String[] rawLabels = getIntent() == null ? null : getIntent().getStringArrayExtra(EXTRA_LABELS);
        // a list of twenty apps is not a choice: three at most, best first
        int keep = rawPkgs == null ? 0 : Math.min(3, rawPkgs.length);
        final String[] pkgs = rawPkgs == null ? null : java.util.Arrays.copyOf(rawPkgs, keep);
        final String[] labels = rawLabels == null ? null : java.util.Arrays.copyOf(rawLabels, Math.min(keep, rawLabels.length));
        final String spoken = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_SPOKEN);
        if (pkgs != null && labels != null && pkgs.length == labels.length && pkgs.length > 0) {
            head.setText("أنهي برنامج؟");
            Speak.say(this, "فيه أكتر من برنامج — اختار");
            for (int i = 0; i < pkgs.length; i++) {
                final String pkg = pkgs[i];
                final String label = labels[i];
                addRow(label, new View.OnClickListener() {
                    public void onClick(View v) {
                        handler.removeCallbacksAndMessages(null);
                        boolean opened = false;
                        try {
                            Intent i2 = getPackageManager().getLaunchIntentForPackage(pkg);
                            if (i2 != null) {
                                i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i2);
                                opened = true;
                                Speak.say(ChooseApp.this, "فتحت " + label);
                            }
                        } catch (Throwable ignored) { }
                        // the name is only learned once the app really opened: a wrong guess is not remembered
                        if (opened && spoken != null && pkg.length() > 0) {
                            AppIndex.remember(ChooseApp.this, spoken, pkg, label);
                            Trail.add(ChooseApp.this, "اتعلم اسم: «" + spoken + "» = " + label);
                        }
                        finish();
                    }
                });
            }
            if (spoken != null && spoken.length() > 0) {
                addRow("ده مش هو", new View.OnClickListener() {
                    public void onClick(View v) {
                        handler.removeCallbacksAndMessages(null);
                        AppIndex.forget(ChooseApp.this, spoken);
                        Trail.add(ChooseApp.this, "اتمسح اسم متعلم: «" + spoken + "»");
                        Speak.say(ChooseApp.this, "مسحت الاسم");
                        finish();
                    }
                });
            }
            // no timer: «ده هو؟» waits for his answer (19 December)
            return;
        }
        Speak.say(this, "اختار برنامج الأغاني");
        // no timer: the list of apps waits for him to pick one (19 December)
        final String query = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_QUERY);
        new Thread(new Runnable() {
            public void run() {
                final java.util.List<Music.App> apps = Music.candidates(ChooseApp.this);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                        fill(apps, query);
                    }
                });
            }
        }).start();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radius));
        g.setColor(color);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(0xFFF6F0E4);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(22), dp(34), dp(22), dp(34));

        head = new TextView(this);
        head.setText("بدور على البرامج...");
        head.setTextSize(30);
        head.setTextColor(0xFF141414);
        head.setGravity(Gravity.CENTER);
        head.setPadding(0, 0, 0, dp(18));
        root.addView(head);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView cancel = new TextView(this);
        cancel.setText("إلغاء");
        cancel.setTextSize(28);
        cancel.setTextColor(0xFF141414);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(box(0xFFE7DFCF, 22, 0));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(92));
        clp.topMargin = dp(6);
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        root.addView(cancel, clp);

        // seen and said (19 December): the seconds left on the list, and one warning before it closes
        clock = new TextView(this);
        clock.setTextSize(15);
        clock.setTextColor(0xFF4A4438);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, dp(10), 0, 0);
        root.addView(clock);
        CountdownWatch.start(this, handler, clock, AUTO_CLOSE_MS, new Runnable() {
            public void run() { finish(); }
        });

        sc.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    private void fill(final java.util.List<Music.App> apps, final String query) {
        if (apps == null || apps.isEmpty()) {
            head.setText("مفيش برنامج أغاني على التليفون");
            Speak.say(this, "مفيش برنامج أغاني على التليفون");
            return;
        }
        head.setText("أنهي برنامج؟");
        for (int i = 0; i < apps.size(); i++) {
            final Music.App a = apps.get(i);
            addRow(a.label, new View.OnClickListener() {
                public void onClick(View v) {
                    handler.removeCallbacksAndMessages(null);
                    Music.choose(ChooseApp.this, a.pkg, a.label);
                    Media.Result r = Media.play(ChooseApp.this, query);
                    Speak.say(ChooseApp.this, r.message);
                    finish();
                }
            });
        }
    }

    /** One big button per app. */
    private void addRow(String label, View.OnClickListener click) {
        TextView row = new TextView(this);
        row.setText(label);
        row.setTextSize(28);
        row.setTextColor(0xFF141414);
        row.setGravity(Gravity.CENTER);
        row.setBackground(box(0xFFFFFFFF, 22, 0xFF141414));
        row.setPadding(dp(16), dp(16), dp(16), dp(16));
        row.setOnClickListener(click);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(12);
        list.addView(row, rlp);
    }
}
