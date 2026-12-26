package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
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
 * When the name the owner said fits more than one person, this screen shows the names and numbers
 * and nothing happens until he picks one. It is the only way past an unclear name, and picking a
 * name ends where a single match ends: the call confirmation for a call, and for a message the plan
 * screen that names this person and these words before WhatsApp opens.
 */
public class ChooseContact extends Activity {

    public static final String EXTRA_NAMES = "names";
    public static final String EXTRA_NUMBERS = "numbers";
    public static final String EXTRA_ASKED = "asked";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_MODE = "mode";
    public static final String MODE_CALL = "call";
    public static final String MODE_MESSAGE = "message";

    private final Handler handler = new Handler(Looper.getMainLooper());

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String[] names = getIntent().getStringArrayExtra(EXTRA_NAMES);
        String[] numbers = getIntent().getStringArrayExtra(EXTRA_NUMBERS);
        String asked = getIntent().getStringExtra(EXTRA_ASKED);
        String text = getIntent().getStringExtra(EXTRA_TEXT);
        String mode = getIntent().getStringExtra(EXTRA_MODE);
        if (mode == null) mode = MODE_CALL;
        if (asked == null) asked = "";
        if (names == null || numbers == null || names.length == 0 || names.length != numbers.length) {
            setContentView(build(asked, new String[0], new String[0], mode, text));
            handler.postDelayed(new Runnable() { public void run() { finish(); } }, 3000L);
            return;
        }
        setContentView(build(asked, names, numbers, mode, text));
        if (names.length == 1) Speak.say(this, "أكد الاسم");
        else if (sameName(names)) Speak.say(this, names[0] + " عنده أكتر من رقم");
        else Speak.say(this, "أكتر من واحد بنفس الاسم");
        // no timer: which number, or which person, is his answer to give (19 December)
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    /** One person with two numbers reads differently from two people: the question is the same, the words are not. */
    private static boolean sameName(String[] names) {
        if (names.length < 2) return false;
        for (int i = 1; i < names.length; i++) if (!names[i].equals(names[0])) return false;
        return true;
    }

    private GradientDrawable box(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radius));
        g.setColor(color);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    private View build(String asked, String[] names, String[] numbers, final String mode, final String text) {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(0xFFF6F0E4);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(22), dp(34), dp(22), dp(34));

        TextView head = new TextView(this);
        head.setText(names.length == 1 ? "هو ده؟" : (sameName(names) ? "أنهي رقم؟" : "مين فيهم؟"));
        head.setTextSize(30);
        head.setTextColor(0xFF141414);
        head.setGravity(Gravity.CENTER);
        root.addView(head);

        if (asked.length() > 0) {
            TextView sub = new TextView(this);
            sub.setText("قلت: " + asked);
            sub.setTextSize(22);
            sub.setTextColor(0xFF6B6455);
            sub.setGravity(Gravity.CENTER);
            sub.setPadding(0, dp(8), 0, dp(18));
            root.addView(sub);
        }

        for (int i = 0; i < names.length && i < Pick.MAX_OPTIONS; i++) {
            final String name = names[i];
            final String number = numbers[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(box(0xFFFFFFFF, 22, 0xFF141414));
            row.setPadding(dp(16), dp(14), dp(16), dp(14));
            row.setGravity(Gravity.CENTER);

            TextView who = new TextView(this);
            who.setText(name);
            who.setTextSize(30);
            who.setTextColor(0xFF141414);
            who.setGravity(Gravity.CENTER);
            row.addView(who);

            TextView num = new TextView(this);
            num.setText(number);
            num.setTextSize(22);
            num.setTextColor(0xFF6B6455);
            num.setGravity(Gravity.CENTER);
            num.setPadding(0, dp(4), 0, 0);
            row.addView(num);

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { pick(name, number, mode, text); }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(14);
            root.addView(row, rlp);
        }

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

    private void pick(String name, String number, String mode, String text) {
        handler.removeCallbacksAndMessages(null);
        // HIS ANSWER TO «مين خالتك؟» IS KEPT ON THIS PHONE (main, 26 December): he picked a person for a kinship
        // word, so the word means that person from now on and the app does not ask again. It stays until he changes
        // it, and it goes when the contact goes - KinStore holds both rules.
        try {
            String asked = getIntent().getStringExtra(EXTRA_ASKED);
            if (asked != null && Kin.root(asked).length() > 0) {
                KinStore.remember(Maps.kinStore(this), asked, name, number);
            }
        } catch (Throwable t) {
            Trail.add(this, "اسم القرابة ماتحفظش: " + t.getClass().getSimpleName());
        }
        if (MODE_MESSAGE.equals(mode)) {
            // the choice ends where a single match ends: the confirmation screen, naming this person and these
            // words. It used to open the chat itself, so the path with a choice was the path without the screen.
            int route = SendGate.route(Wa.installed(this), text);
            if (route == SendGate.NOTHING) {
                Speak.say(this, "واتساب مش متسطب على التليفون");
                finish();
                return;
            }
            if (route == SendGate.OPEN_CHAT) {
                // nothing to send yet: the chat opens empty and he types it himself, which is not a send
                if (!Wa.openChat(this, number, "")) Speak.say(this, "مش قادر أفتح واتساب");
                finish();
                return;
            }
            PlanRun.show(this, SendGate.plan(name, number, text), "");
            finish();
            return;
        }
        Intent i = new Intent(this, ConfirmCall.class);
        i.putExtra(ConfirmCall.EXTRA_TOKEN, Token.put("call",
                (name == null ? "" : name) + "\u0001" + (number == null ? "" : number),
                System.currentTimeMillis()));
        startActivity(i);
        finish();
    }
}
