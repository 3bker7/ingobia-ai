package ai.ingobia.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * The only screen the owner sees: one big microphone, one big line of text, and a voice that says
 * what is happening. Everything technical lives behind a long press on the title.
 */
public class Home extends Activity implements VoiceEngine.Listener {

    public static Home live;

    private static final int INK = 0xFF141414;
    private static final int CREAM = 0xFFF6F0E4;
    private static final int MUTED = 0xFF6B6455;

    private TextView status;
    private TextView heard;
    private TextView micLabel;
    private MicView mic;
    private VoiceEngine voice;
    private boolean listening;
    private long lastTap;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        live = this;
        voice = new VoiceEngine(this, this);
        setContentView(build());
        AppIndex.warm(this);
        say("قول أمرك");
        ensurePackQuietly();
    }

    @Override protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (!listening) startListening();
        }
    }

    @Override protected void onDestroy() {
        if (live == this) live = null;
        if (voice != null) voice.destroy();
        super.onDestroy();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(CREAM);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));

        final TextView title = new TextView(this);
        title.setText("إنجوبيا");
        title.setTextSize(34);
        title.setTextColor(INK);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(18));
        title.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                startActivity(new Intent(Home.this, MainActivity.class));
                return true;
            }
        });
        root.addView(title);

        mic = new MicView(this);
        mic.setInk(0xFFFFFFFF);
        mic.setPadding(dp(60), dp(60), dp(60), dp(60));
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(INK);
        mic.setBackground(g);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(230), dp(230));
        mlp.bottomMargin = dp(10);
        mic.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleListen(); }
        });
        root.addView(mic, mlp);

        micLabel = new TextView(this);
        micLabel.setText("اتكلم");
        micLabel.setTextSize(26);
        micLabel.setTextColor(INK);
        micLabel.setGravity(Gravity.CENTER);
        micLabel.setPadding(0, dp(6), 0, dp(20));
        root.addView(micLabel);

        status = new TextView(this);
        status.setText("جاهز");
        status.setTextSize(28);
        status.setTextColor(INK);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(6), 0, dp(10));
        root.addView(status);

        heard = new TextView(this);
        heard.setText("");
        heard.setTextSize(22);
        heard.setTextColor(MUTED);
        heard.setGravity(Gravity.CENTER);
        root.addView(heard);

        sc.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sc;
    }

    // ---------- listening ----------

    private void toggleListen() {
        long now = System.currentTimeMillis();
        if (now - lastTap < 800) return;
        lastTap = now;
        if (listening) {
            voice.stop();
            listening = false;
            micLabel.setText("اتكلم");
            setStatus("واقف");
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 41);
            say("محتاج أسمعك — وافق على المايك");
            return;
        }
        startListening();
    }

    private void startListening() {
        Speak.stop();
        voice.setLanguage("ar-EG");
        setStatus("بسمعك...");
        voice.start();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == 41) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) startListening();
            else say("من غير إذن المايك مش هقدر أسمعك");
        } else {
            Runner.onPermissionAnswer(this, req, res);
        }
    }

    // ---------- voice engine callbacks ----------

    public void onListening(boolean on) {
        listening = on;
        micLabel.setText(on ? "بسمعك" : "اتكلم");
    }

    public void onPartial(String text) { heard.setText(text); }

    public void onProblem(String message) {
        setStatus(message);
        heard.setText("");
    }

    public void onResults(List<String> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            setStatus("مسمعتش حاجة");
            return;
        }
        String said = candidates.get(0);
        heard.setText(said);

        if (Runner.hasPending()) {
            String n = ArabicText.normText(said);
            if (n.contains("ايوه") || n.contains("تمام") || n.contains("ماشي")
                    || n.contains("ينفع") || n.contains("اكيد") || n.contains("yes")) {
                Runner.confirmPending(this);
                return;
            }
            if (n.contains("لا") || n.contains("غلط") || n.contains("بلاش") || n.contains("no")) {
                Runner.cancelPending(this);
                return;
            }
        }

        Command chosen = null;
        for (int i = 0; i < candidates.size(); i++) {
            Command c = CommandParser.parse(candidates.get(i));
            if (c.type != Command.UNKNOWN) {
                chosen = c;
                break;
            }
        }
        if (chosen == null) {
            setStatus("مش فاهم");
            say("مش فاهم — قول مثلا: اتصل على محمود");
            return;
        }
        execute(chosen);
    }

    private void execute(Command c) {
        Runner.execute(this, c, new Runner.Sink() {
            public void say(String message) { setStatus(message); }
            public void log(String line) { }
            public void done(boolean ok, String message) { setStatus(message); }
        });
    }

    // ---------- helpers ----------

    public void setStatus(String s) {
        if (status != null) status.setText(s);
    }

    public void say(String text) {
        setStatus(text);
        Speak.say(this, text);
    }

    /** Downloads the speech pack without asking, and without numbers on the screen. */
    private void ensurePackQuietly() {
        if (Pack.ready(this) || Pack.sizeOnDisk(this) > 0) return;
        new Thread(new Runnable() {
            public void run() {
                runOnUiThread(new Runnable() {
                    public void run() { say("بنزل حاجة صغيرة مرة واحدة، استنى شوية"); }
                });
                Pack.download(Home.this, new Pack.Progress() {
                    public void onProgress(long done, long total) { }
                    public void onDone(final boolean ok, final String message) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                say(ok ? "خلصت التنزيل، هسمعك اوفلاين" : "التنزيل محتاج نت — هجرب تاني بعدين");
                            }
                        });
                    }
                });
            }
        }).start();
    }
}
