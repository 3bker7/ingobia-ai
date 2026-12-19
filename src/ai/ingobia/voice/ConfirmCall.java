package ai.ingobia.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The only door to a phone call. It shows who is about to be dialled and their number, and nothing
 * is dialled unless the big «اتصل» button is pressed. If nobody answers it closes by itself.
 */
public class ConfirmCall extends Activity {

    public static final String EXTRA_TOKEN = "token";
    private static final int REQ_CALL = 91;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private String number = "";
    private String who = "";
    private boolean dialled;
    /** True while the dial permission dialog is up: the screen must not close itself under the dialog. */
    private boolean asking;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // one press, one dial: the name and the number come out of a token that can be taken exactly once
        String id = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_TOKEN);
        String payload = Token.take("call", id, System.currentTimeMillis());
        String name = "";
        number = "";
        if (payload == null) {
            // a rebuilt screen is not a used one: the payload went to the instance before it, and nothing ran
            Notice.failed(b != null ? Token.SAID_RECREATED : Token.said(id));
            finish();
            return;
        }
        int bar = payload.indexOf('\u0001');
        if (bar >= 0) { name = payload.substring(0, bar); number = payload.substring(bar + 1); }
        who = name;
        if (number == null) number = "";
        if (number.replaceAll("[^0-9+]", "").length() < 4) {
            Notice.failed("مفيش رقم");
            setContentView(build(name, "مفيش رقم"));
            handler.postDelayed(new Runnable() { public void run() { finish(); } }, 4000L);
            return;
        }
        setContentView(build(name, number));
        Notice.waiting();
        Speak.say(this, "هتتكلم مع " + name + "؟");
        // no timer: the question stays until he answers it (19 December). A confirm that closes by itself takes his
        // choice away and says nothing about what happened, and «مفيش حاجة اتعملت» is only honest while he can see
        // the two buttons. He leaves by «اتصل» or «إلغاء», and back still works.
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radius));
        g.setColor(color);
        return g;
    }

    private View build(String name, String number) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(0xFFF6F0E4);
        root.setPadding(dp(22), dp(40), dp(22), dp(40));

        TextView head = new TextView(this);
        head.setText("هتتكلم مع");
        head.setTextSize(26);
        head.setTextColor(0xFF6B6455);
        head.setGravity(Gravity.CENTER);
        root.addView(head);

        TextView who = new TextView(this);
        who.setText(name);
        who.setTextSize(40);
        who.setTextColor(0xFF141414);
        who.setGravity(Gravity.CENTER);
        who.setPadding(0, dp(10), 0, dp(6));
        root.addView(who);

        TextView num = new TextView(this);
        num.setText(number);
        num.setTextSize(30);
        num.setTextColor(0xFF6B6455);
        num.setGravity(Gravity.CENTER);
        num.setPadding(0, 0, 0, dp(34));
        root.addView(num);

        TextView call = new TextView(this);
        call.setText("اتصل");
        call.setTextSize(34);
        call.setTextColor(0xFFFFFFFF);
        call.setGravity(Gravity.CENTER);
        call.setBackground(box(0xFF1B7F3B, 24));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110));
        clp.bottomMargin = dp(16);
        call.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { dial(); }
        });
        root.addView(call, clp);

        TextView cancel = new TextView(this);
        cancel.setText("إلغاء");
        cancel.setTextSize(32);
        cancel.setTextColor(0xFF141414);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(box(0xFFE7DFCF, 24));
        LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96));
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        root.addView(cancel, xlp);

        return root;
    }

    /** The one place that decides whether this screen may still act. */
    private boolean mayAct() {
        boolean gone = android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed();
        return Guards.mayAct(isFinishing(), gone, dialled);
    }

    private void dial() {
        if (!mayAct()) { SafeLog.add("CALL", "NOT_ACTED", Guards.whyNot(isFinishing(), false, dialled)); return; }
        // pre-flight: the permissions a call needs are read from the system now, and a missing one is said
        // before the dial rather than reported afterwards as a generic failure
        java.util.List<String> missing = PermsCheck.missing(this, "call");
        if (!missing.isEmpty()) {
            String kind = missing.get(0);
            String line = Perms.said(kind, PermsCheck.state(this, kind));
            android.widget.Toast.makeText(this, line, android.widget.Toast.LENGTH_LONG).show();
            Speak.say(this, line);
            PermsCheck.fix(this, kind);
            return;
        }
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            asking = true;
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQ_CALL);
            return;
        }
        doDial();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == REQ_CALL) {
            asking = false;
            // the answer can arrive after the screen has closed itself: it must not dial from there
            if (!mayAct()) { SafeLog.add("CALL", "NOT_ACTED", "late"); finish(); return; }
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) doDial();
            else {
                Notice.failed("من غير اذن الاتصال مش هعرف اتصل");
                Speak.say(this, "من غير اذن الاتصال مش هعرف اتصل");
                finish();
            }
        }
    }

    private void doDial() {
        if (!mayAct()) { SafeLog.add("CALL", "NOT_ACTED", Guards.whyNot(isFinishing(), false, dialled)); return; }
        dialled = true;
        handler.removeCallbacksAndMessages(null);
        try {
            Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            Notice.result(Dial.done(who));
        } catch (Throwable t) {
            String why = Dial.failure(t);
            Notice.failed(why);
            Speak.say(this, why);
        }
        finish();
    }
}
