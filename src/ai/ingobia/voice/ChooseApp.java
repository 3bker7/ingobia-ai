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
    private static final long AUTO_CLOSE_MS = 30000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout list;
    private TextView head;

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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(build());
        Speak.say(this, "اختار برنامج الأغاني");
        handler.postDelayed(new Runnable() { public void run() { finish(); } }, AUTO_CLOSE_MS);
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
            TextView row = new TextView(this);
            row.setText(a.label);
            row.setTextSize(28);
            row.setTextColor(0xFF141414);
            row.setGravity(Gravity.CENTER);
            row.setBackground(box(0xFFFFFFFF, 22, 0xFF141414));
            row.setPadding(dp(16), dp(16), dp(16), dp(16));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    handler.removeCallbacksAndMessages(null);
                    Music.choose(ChooseApp.this, a.pkg, a.label);
                    Media.Result r = Media.play(ChooseApp.this, query);
                    Speak.say(ChooseApp.this, r.message);
                    finish();
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(12);
            list.addView(row, rlp);
        }
    }
}
