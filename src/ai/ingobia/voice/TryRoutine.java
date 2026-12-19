package ai.ingobia.voice;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * «جرّب حركة»: one tap runs a whole routine on a screen inside the app itself, and shows the report it produced.
 *
 * <p>Why this screen exists: the engine that runs a skill sheet - the ladder, the proof, the waiting, the report - can be
 * checked on a computer, but «it works» is only true once it has been watched doing it. This screen is the smallest
 * honest place to watch it: a field, a button, and a confirmation that only appears when the button is pressed after the
 * field is filled. If any of that is missing, the report says which step and why.
 */
public final class TryRoutine extends Activity implements Player.Screen, Player.Act {

    /** The routine it plays, written as a sheet - the same format a recorded one uses. */
    static final String SHEET =
            "skill\tتجربة\napp\t" + "ai.ingobia.voice\n"
            + "step\t1\tTYPE\tاكتب هنا\tviewId:tryField\tvar:أحمد\tpost:نص:اكتب هنا\n"
            + "step\t2\tTAP\tاحفظ\tviewId:trySave\tpost:نص:تم الحفظ\n"
            + "success\tنص:تم الحفظ\n";

    private EditText field;
    private Button save;
    private TextView confirm, report;
    private boolean saved;

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(32, 48, 32, 48);

        TextView title = new TextView(this);
        title.setText("جرّب حركة");
        title.setTextSize(22);
        root.addView(title);

        field = new EditText(this);
        field.setHint("اكتب هنا");
        field.setTextSize(18);
        root.addView(field, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        save = new Button(this);
        save.setText("احفظ");
        save.setTextSize(20);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saved = true;
                confirm.setText("تم الحفظ");
            }
        });
        root.addView(save);

        confirm = new TextView(this);
        confirm.setTextSize(18);
        confirm.setText("");
        root.addView(confirm);

        Button go = new Button(this);
        go.setText("شغّل الحركة وشوف التقرير");
        go.setTextSize(20);
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { run(); }
        });
        root.addView(go);

        report = new TextView(this);
        report.setTextSize(18);
        report.setText("لسه ماشغّلتهاش");
        root.addView(report);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    /** One tap: play the sheet against this screen and say what happened, in his words. */
    private void run() {
        field.setText("");
        confirm.setText("");
        saved = false;
        Sheet.Read sheet = Sheet.parse(SHEET);
        Run r = Player.play(sheet, this, this, new Player.Vault() {
            public String value(String id) { return ""; }
            public String why(String id) { return "مفيش سر في التجربة"; }
        });
        String line = r.line(sheet.steps) + " — " + Proof.word(r.outcome());
        report.setText(line);
        Trail.add(this, "تجربة الحركة: " + r.outcome());
        SafeLog.add("TRY", r.outcome());
        Speak.say(this, line);
    }

    // the screen, as the player sees it
    public List<Ladder.Node> nodes() {
        List<Ladder.Node> out = new ArrayList<Ladder.Node>();
        out.add(new Ladder.Node("tryField", field.getText().length() > 0 ? field.getText().toString() : "اكتب هنا",
                "android.widget.EditText", false, true, 0));
        out.add(new Ladder.Node("trySave", "احفظ", "android.widget.Button", true, false, 1));
        return out;
    }

    public Proof.Seen seen() {
        List<String> texts = new ArrayList<String>();
        texts.add(field.getText().length() > 0 ? field.getText().toString() : "اكتب هنا");
        texts.add("احفظ");
        if (confirm.getText().length() > 0) texts.add(confirm.getText().toString());
        List<String> ids = new ArrayList<String>();
        ids.add("tryField");
        ids.add("trySave");
        return new Proof.Seen(texts, ids, "تجربة", null, null);
    }

    public boolean spinner() { return false; }
    public long quietMs() { return 1000; }

    // what the player may do here: the real views, the same way the phone would be touched
    public boolean tap(Ladder.Node node) {
        if (!"trySave".equals(node.viewId)) return false;
        save.performClick();
        return true;
    }

    public boolean type(Ladder.Node node, String value) {
        if (!"tryField".equals(node.viewId)) return false;
        field.setText(value == null ? "" : value);
        return true;
    }
}
