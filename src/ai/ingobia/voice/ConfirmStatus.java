package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
 * The only door to a WhatsApp status. It shows the exact words that would be posted and nothing is
 * published until «انشر» is pressed; «إلغاء» or silence closes it and publishes nothing. The old path
 * posted straight away, which is exactly what the owner said must never happen.
 */
public class ConfirmStatus extends Activity {

    public static final String EXTRA_TOKEN = "token";

    private final Handler handler = new Handler(Looper.getMainLooper());
    public static final String EXTRA_RAW = "raw";
    private boolean posted;
    private TextView clock;

    /** How long the question waits now that the wait is shown and said (Ahmed, 19 December). */
    private static final long AUTO_CLOSE_MS = 20000L;

    /** Bring the app back in front of whatever it had to open, so the result is seen and not only heard. */
    private void comeBack() {
        try {
            Intent i = new Intent(this, Home.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
        } catch (Throwable ignored) { }
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // one press, one post: the payload comes out of a token that can be taken exactly once, so a rotation
        // or a process death does not hand the same screen a live button again (Token, not a field)
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_TOKEN);
        String text = Token.take("status", id, System.currentTimeMillis());
        if (text == null || text.trim().length() == 0) {
            // a rebuilt screen is not a used one: the payload went to the instance before it, and nothing ran
            Notice.failed(b != null ? Token.SAID_RECREATED : Token.said(id));
            finish();
            return;
        }
        setContentView(build(text));
        Notice.waiting();
        Speak.say(this, "هتنشر الحالة دي؟");
        // no timer: «هتنشر الحالة دي؟» waits for his answer (19 December)
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** The sentence he said, carried from the voice path so the result can be attached to it. */
    private String raw() {
        try {
            Intent in = getIntent();
            String r = in == null ? "" : in.getStringExtra(EXTRA_RAW);
            return r == null ? "" : r;
        } catch (Throwable t) {
            return "";
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private View build(final String text) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF7F5F0);
        root.setPadding(dp(20), dp(28), dp(20), dp(20));

        TextView head = new TextView(this);
        head.setText("هتنشر الحالة دي؟");
        head.setTextSize(22);
        head.setTextColor(0xFF1B1B1B);
        root.addView(head);

        TextView body = new TextView(this);
        body.setText("«" + text + "»");
        // the sentence he is about to publish is the biggest thing on the screen, not the smallest (item 10,
        // 19 December: it was 17sp while the buttons were 22sp, so the thing he must check was the hardest to read)
        body.setTextSize(22);
        body.setTextColor(0xFF3A3A3A);
        body.setPadding(0, dp(14), 0, dp(22));
        root.addView(body);

        TextView yes = new TextView(this);
        yes.setText("انشر");
        yes.setTextSize(22);
        yes.setGravity(Gravity.CENTER);
        yes.setTextColor(0xFFFFFFFF);
        yes.setBackground(box(0xFF1B1B1B, 18));
        yes.setPadding(dp(16), dp(18), dp(16), dp(18));
        yes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // a fast double tap must not publish twice, and neither must a screen that is closing: the
                // token already stopped a recreated screen, this stops one on its way out
                boolean gone = android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed();
                if (!Guards.mayAct(isFinishing(), gone, posted)) {
                    SafeLog.add("WA", "STATUS", "NOT_ACTED");
                    return;
                }
                posted = true;
                handler.removeCallbacksAndMessages(null);
                WhatsAppStatusService service = WhatsAppStatusService.instance();
                if (service == null) {
                    Notice.failed("الحالة محتاجة إذن");
                    Speak.say(ConfirmStatus.this, "الحالة محتاجة إذن");
                    finish();
                    return;
                }
                service.postStatus(text, new WhatsAppStatusService.Callback() {
                    public void onStep(String message) { Trail.add(ConfirmStatus.this, "حالة: " + message); }
                    public void onDone(boolean ok, String message) {
                        // the terminal result, from the service that did it: this is the only place a
                        // status command is reported as done, and the only place it can be learned from
                        ListeningService.statusResult(ConfirmStatus.this, ok, raw());
                        if (ok) Notice.result(message);
                        else Notice.failed(message);
                        Speak.say(ConfirmStatus.this, message);
                        Trail.add(ConfirmStatus.this, "حالة: " + message);
                        // he was left looking at WhatsApp with the result spoken behind him and the app nowhere
                        // (Ahmed, 16 December). The result belongs on Ingobia's own screen, so it comes forward.
                        comeBack();
                        finish();
                    }
                });
                Speak.say(ConfirmStatus.this, "بنشر");
            }
        });
        root.addView(yes, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView no = new TextView(this);
        no.setText("إلغاء");
        no.setTextSize(20);
        no.setGravity(Gravity.CENTER);
        no.setTextColor(Ink.CANCEL_CREAM);
        no.setMinHeight(dp(88));
        GradientDrawable cancelBg = new GradientDrawable();
        cancelBg.setShape(GradientDrawable.RECTANGLE);
        cancelBg.setCornerRadius(dp(18));
        cancelBg.setColor(Color.TRANSPARENT);
        cancelBg.setStroke(dp(2), Ink.CANCEL_CREAM);
        no.setBackground(cancelBg);
        no.setPadding(dp(16), dp(16), dp(16), dp(16));
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Notice.result("مفيش حالة اتنشرت");
                finish();
            }
        });
        LinearLayout.LayoutParams lpNo = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpNo.topMargin = dp(10);
        root.addView(no, lpNo);

        // the seconds he has, on the screen and said out loud (19 December): a timer he cannot see is a screen
        // that closes behind his back
        clock = new TextView(this);
        clock.setTextSize(18);
        clock.setTextColor(Ink.CANCEL_CREAM);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, dp(10), 0, 0);
        root.addView(clock);
        CountdownWatch.start(this, handler, clock, AUTO_CLOSE_MS, new Runnable() {
            public void run() { if (!posted) finish(); }
        });

        scroll.addView(root);
        return scroll;
    }
}
