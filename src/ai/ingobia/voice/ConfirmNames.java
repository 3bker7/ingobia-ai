package ai.ingobia.voice;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The buttons of a screen, confirmed by his eye: the names it read are listed, he ticks the ones that are not buttons,
 * and nothing is saved until he taps save. Big text, his words, one tap each.
 *
 * <p>Ahmed, 16 December: confirmation by eye, not by talking. Every name shown is the screen's own letters, and the
 * floor is the same one the voice path has - the save button refuses under three names and says why.
 */
public final class ConfirmNames extends Activity {

    public static final String EXTRA_NAMES = "names";
    public static final String EXTRA_PKG = "pkg";
    public static final String EXTRA_TITLE = "title";

    /** Open the list over whatever is in front. */
    public static void ask(Context c, List<String> names, String pkg, String title) {
        if (c == null || names == null || names.isEmpty()) return;
        Intent i = new Intent(c, ConfirmNames.class);
        i.putStringArrayListExtra(EXTRA_NAMES, new ArrayList<String>(Confirm.offered(names)));
        i.putExtra(EXTRA_PKG, pkg == null ? "" : pkg);
        i.putExtra(EXTRA_TITLE, title == null ? "" : title);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { c.startActivity(i); } catch (Throwable t) { Speak.say(c, ScreenMap.askLine(names)); }
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final List<String> names = getIntent().getStringArrayListExtra(EXTRA_NAMES);
        final String pkg = getIntent().getStringExtra(EXTRA_PKG);
        final String title = getIntent().getStringExtra(EXTRA_TITLE);
        final List<String> shown = Confirm.offered(names);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 48, 32, 48);

        TextView t = new TextView(this);
        t.setText(Confirm.askLine(shown.size()));
        t.setTextSize(20);
        root.addView(t);

        final List<CheckBox> boxes = new ArrayList<CheckBox>();
        for (int i = 0; i < shown.size(); i++) {
            CheckBox cb = new CheckBox(this);
            cb.setText(shown.get(i));       // the screen's own letters, untouched
            cb.setTextSize(18);
            cb.setPadding(12, 16, 12, 16);
            root.addView(cb);
            boxes.add(cb);
        }

        final TextView say = new TextView(this);
        say.setTextSize(18);
        say.setPadding(0, 16, 0, 16);
        say.setText(Confirm.countLine(shown.size(), 0));
        root.addView(say);

        final Button save = new Button(this);
        save.setText("احفظ");
        save.setTextSize(20);
        save.setPadding(24, 28, 24, 28);
        root.addView(save);

        Button drop = new Button(this);
        drop.setText("بلاش");
        drop.setTextSize(20);
        drop.setPadding(24, 28, 24, 28);
        root.addView(drop);

        View.OnClickListener refresh = new View.OnClickListener() {
            public void onClick(View v) {
                List<String> ticked = ticked(boxes, shown);
                say.setText(Confirm.countLine(shown.size(), ticked.size()));
                save.setEnabled(Confirm.canSave(shown, ticked));
            }
        };
        for (int i = 0; i < boxes.size(); i++) boxes.get(i).setOnClickListener(refresh);
        save.setEnabled(Confirm.canSave(shown, new ArrayList<String>()));
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                List<String> kept = Confirm.kept(shown, ticked(boxes, shown), true);
                int saved = NameSave.save(ConfirmNames.this, kept, pkg, title);
                String line = saved > 0 ? Confirm.countLine(shown.size(), shown.size() - kept.size()) : Capture.THIN;
                Trail.add(ConfirmNames.this, "تأكيد بالعين: حفظ " + saved);
                SafeLog.add("MAP", "EYE_SAVED " + saved);
                Speak.say(ConfirmNames.this, line);
                Notice.result(line);
                finish();
            }
        });
        drop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String line = "خلاص، مش هحفظ حاجة";
                Trail.add(ConfirmNames.this, "تأكيد بالعين: بلاش");
                Speak.say(ConfirmNames.this, line);
                finish();
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    /** The names he ticked, by their exact letters. */
    static List<String> ticked(List<CheckBox> boxes, List<String> shown) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < boxes.size() && i < shown.size(); i++) {
            if (boxes.get(i).isChecked()) out.add(shown.get(i));
        }
        return out;
    }
}
