package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The elder screen, drawn from {@link Elder}: one big button, one line of text, three screens.
 *
 * The screen is deliberately plain. It has no menu, no list and nothing to scroll: a title, a line, and one button
 * he cannot miss, with a second button only where a question needs two answers. What is spoken is the same sentence
 * that is on the screen, because he may be reading it or hearing it and the two must never disagree.
 *
 * A sentence he confirms runs through the same service that runs a spoken command. There is no second command path
 * for this screen: it hears him, shows what it heard, and hands the confirmed words to the one place that acts.
 */
public class ElderActivity extends Activity implements ElderFeed.Listener {

    /** What the elder screen is showing, so the service can hand back a sentence and a result. */
    private static volatile ElderActivity live;

    private Elder elder = new Elder();
    private LinearLayout col;
    private TextView title;
    private TextView line;
    private TextView note;
    private TextView primary;
    private TextView secondary;

    private static final int REQ_MIC = 71;

    /** The button as it is drawn: bigger than the minimum the rules allow, because the pictures asked for it. */
    /** The smallest a button may be; it grows past this when his text size is larger, instead of clipping. */
    private static final int BUTTON_DP = 88;

    /**
     * Gone on 14 December: two extras that opened the screen straight onto a confirm or a result with any text
     * an intent carried. The activity is exported so the launcher can open it, so any app on the phone could
     * put «بعتت الرسالة لمحمود» in front of him and he would believe it. A screen that can be made to say
     * something happened when nothing happened is worse than no screen: it is the app lying with its own face.
     * The three screens are reached now only by using the app, and the device run taps its way to them.
     */

    public static Intent intent(android.content.Context c) {
        Intent i = new Intent(c, ElderActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        live = this;
        ElderFeed.attach(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(24), dp(24), dp(24), dp(24));
        col.setBackgroundColor(Color.parseColor("#101820"));

        title = text(34, Color.WHITE, true);
        line = text(28, Color.parseColor("#D8E4EE"), false);
        note = text(20, Color.parseColor("#A9BCCB"), false);
        primary = button("#1F6F43");
        secondary = outlined();

        col.addView(title);
        col.addView(space(24));
        col.addView(line);
        col.addView(note);
        col.addView(space(40));
        col.addView(primary);
        col.addView(space(16));
        col.addView(secondary);

        // the way out of this shape, at the very bottom and small, so nobody is trapped in it (19 December): it is
        // a line his father will not press by accident, and the hand that set the app up can undo it from here
        TextView back = text(18, Color.parseColor("#8FA6B8"), false);
        back.setText(ShapePick.BACK);
        back.setGravity(Gravity.CENTER);
        back.setPadding(0, dp(34), 0, dp(8));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ShapeScreen.remember(ElderActivity.this, ShapePick.NORMAL);
                try { startActivity(new Intent(ElderActivity.this, Home.class)); } catch (Throwable t) { }
                finish();
            }
        });
        col.addView(back);
        // the screen scrolls: at the system's largest text size the confirm button was pushed off the bottom and
        // the big screen had no way to reach it (review of 16 December, item 3)
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101820"));
        scroll.setFillViewport(true);
        scroll.addView(col, new android.widget.FrameLayout.LayoutParams(-1, -2));
        setContentView(scroll);
        show(elder.home());
        // the device run photographs the confirmation and the result without a microphone: the same two calls the
        // service makes, from an intent, and nothing else is reachable this way
        showFrom(getIntent());
    }

    /**
     * The same screen opened again with a different sample. Without this the device run has to force-stop the app
     * between pictures, and force-stopping three times in a row is what starved the emulator.
     */
    @Override protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        setIntent(in);
        showFrom(in);
    }

    /** The screen it opens on is the home screen, always. What it says comes from what the app did, not from
     *  whatever an intent asked for. */
    private void showFrom(Intent in) {
        show(elder.home());
    }

    @Override protected void onDestroy() {
        ElderFeed.detach(this);
        if (live == this) live = null;
        super.onDestroy();
    }

    /** The service calls this with the sentence it heard, so he can confirm it before anything runs. */
    public static void heard(String sentence) {
        final ElderActivity a = live;
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            public void run() { a.show(a.elder.confirm(sentence)); }
        });
    }

    /** Every result in the app arrives here, from one place, so the big screen cannot miss one. */
    public void result(final String what, final boolean ok) {
        runOnUiThread(new Runnable() {
            public void run() { show(elder.done(what, ok)); }
        });
    }

    private void show(Elder.Screen shown) {
        if (shown == null) return;
        // a phone with no Arabic voice gets the line that says so, on every screen, instead of silence
        final Elder.Screen s = Elder.withVoiceNotice(shown, Speak.hasArabic(this), Speak.NO_VOICE_LINE);
        title.setText(s.title);
        line.setText(s.line);
        note.setText(s.note);
        note.setVisibility(s.note.length() > 0 ? View.VISIBLE : View.GONE);
        // tapping the sentence itself says it again: hearing it back is the whole point of the confirmation, and
        // it must not cost him saying the sentence a second time
        line.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String said = elder.heard();
                if (said.length() > 0) Speak.say(ElderActivity.this, said);
            }
        });
        line.setTextSize(s.textSp - 2);
        primary.setText(s.primary);
        primary.setTextSize(s.textSp);
        primary.setVisibility(s.primary.length() > 0 ? View.VISIBLE : View.GONE);
        primary.getLayoutParams().height = dp(s.buttonDp);
        secondary.setText(s.secondary);
        secondary.setTextSize(s.textSp);
        secondary.setVisibility(s.secondary.length() > 0 ? View.VISIBLE : View.GONE);
        secondary.getLayoutParams().height = dp(s.buttonDp);
        primary.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { press(elder.state(), true); }
        });
        secondary.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { press(elder.state(), false); }
        });
        if (s.spoken.length() > 0) Speak.say(this, s.spoken);
    }

    /** The one place a press goes: no screen has a button that does something else. */
    private void press(int state, boolean yes) {
        if (state == Elder.LISTENING) {
            Intent stop = new Intent(this, ListeningService.class);
            stop.setAction(ListeningService.ACTION_STOP);
            try { startService(stop); } catch (Throwable ignored) { }
            show(elder.cancelled());
            return;
        }
        if (state == Elder.HOME) {
            startListening();
            return;
        }
        if (state == Elder.CONFIRM) {
            if (!yes) {
                show(elder.cancelled());
                return;
            }
            String sentence = elder.heard();
            Intent i = new Intent(this, ListeningService.class);
            i.setAction(ListeningService.ACTION_SAID);
            i.putExtra(ListeningService.EXTRA_SAID, sentence);
            try {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            } catch (Throwable t) {
                show(elder.done("مش قادر أشغّل الخدمة", false));
            }
            return;
        }
        show(elder.home());
    }

    /** He pressed the one button: ask for the microphone once, then listen through the app's own service. */
    private void startListening() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {android.Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        show(elder.listening());
        Intent i = new Intent(this, ListeningService.class);
        i.setAction(ListeningService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } catch (Throwable t) {
            show(elder.done("مش قادر أشغّل السماع", false));
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        if (req == REQ_MIC) {
            if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) startListening();
            else show(elder.done("محتاج إذن المايك عشان أسمعك", false));
        }
    }

    private TextView text(int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    /**
     * The quieter answer: the same size and the same text, drawn as an outline instead of a filled block, so a hand
     * aiming for the green one cannot land on it by accident while it is still easy to hit on purpose.
     */
    private TextView outlined() {
        TextView t = new TextView(this);
        t.setTextColor(Color.parseColor("#D8E4EE"));
        t.setGravity(Gravity.CENTER);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        bg.setStroke(dp(2), Color.parseColor("#8FA6B8"));
        bg.setCornerRadius(dp(18));
        t.setBackground(bg);
        t.setMinHeight(dp(BUTTON_DP));
        t.setPadding(dp(12), dp(18), dp(12), dp(18));
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private TextView button(String color) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(color));
        bg.setCornerRadius(dp(18));
        t.setBackground(bg);
        t.setMinHeight(dp(BUTTON_DP));
        t.setPadding(dp(12), dp(18), dp(12), dp(18));
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private View space(int dp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dp)));
        return v;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
