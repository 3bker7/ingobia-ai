package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * One screen for the four that create something: the resolved time in words, one press, and three
 * different sentences afterwards — done, cancelled, failed. Nothing runs before the press.
 */
public final class ConfirmAssist extends Activity {

    public static final String EXTRA_SAY = "say";
    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_AT = "at";
    public static final String EXTRA_WHAT = "what";

    public static void show(ContextHolder h, String say, int kind, long at, String what) { }

    /** The caller's way in: an Activity is started from the service with these extras. */
    public static Intent intent(android.content.Context c, String say, int kind, long at, String what) {
        Intent i = new Intent(c, ConfirmAssist.class);
        i.putExtra(EXTRA_SAY, say);
        i.putExtra(EXTRA_KIND, kind);
        i.putExtra(EXTRA_AT, at);
        i.putExtra(EXTRA_WHAT, what);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** Kept for source compatibility with older callers; unused. */
    public static final class ContextHolder { }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String say = getIntent().getStringExtra(EXTRA_SAY);
        final int kind = getIntent().getIntExtra(EXTRA_KIND, Assist.NONE);
        final long at = getIntent().getLongExtra(EXTRA_AT, 0);
        final String what = getIntent().getStringExtra(EXTRA_WHAT);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(40, 60, 40, 60);

        TextView t = new TextView(this);
        t.setText(say == null ? "أأكد؟" : say);
        t.setTextSize(22);
        root.addView(t);

        Button yes = new Button(this);
        yes.setText("أيوه، ظبطه");
        yes.setTextSize(22);
        yes.setPadding(24, 30, 24, 30);
        yes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String said = AssistRun.run(ConfirmAssist.this, kind, at, what);
                if (said != null && said.startsWith("مقدرتش")) Notice.failed(said);
                else Notice.result(said);
                Speak.say(ConfirmAssist.this, said);
                Trail.add(ConfirmAssist.this, "المساعد: " + said);
                finish();
            }
        });
        root.addView(yes, lp());

        Button no = new Button(this);
        no.setText("لأ");
        no.setTextSize(22);
        no.setPadding(24, 30, 24, 30);
        no.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Notice.result(AssistRun.CANCELLED);
                Speak.say(ConfirmAssist.this, AssistRun.CANCELLED);
                Trail.add(ConfirmAssist.this, "المساعد: اتلغى");
                finish();
            }
        });
        root.addView(no, lp());
        setContentView(root);
        Notice.waiting();
    }

    private LinearLayout.LayoutParams lp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = 24;
        return p;
    }
}
