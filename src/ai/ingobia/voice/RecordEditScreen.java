package ai.ingobia.voice;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Correcting one record, or removing it, with a confirmation of its own.
 *
 * He saves a wrong number once, so this screen exists. It never writes on the strength of a button: the button
 * opens the sentence from RecordEdit - what it will become, or what will go - and only his yes writes. A removal
 * says that it cannot be undone, because it cannot.
 */
public class RecordEditScreen extends Activity {

    static final String EXTRA_ROW = "row";

    /** The caller's way in, the same shape as the other screens. */
    public static Intent intent(android.content.Context c, String row) {
        Intent i = new Intent(c, RecordEditScreen.class);
        i.putExtra(EXTRA_ROW, row == null ? "" : row);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private RecordRow row;
    private EditText amount;
    private EditText name;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        row = RecordRow.parse(getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_ROW));
        if (row == null) {
            Notice.failed("مش لاقي الحركة دي");
            Speak.say(this, "مش لاقي الحركة دي");
            finish();
            return;
        }
        setContentView(build());
        Notice.waiting();
        Speak.say(this, "تقدر تعدل " + row.text() + " أو تمسحها");
    }

    private View build() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101418"));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText("عدّل " + row.text());
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        amount = new EditText(this);
        amount.setText(Records.money(row.piastres));
        amount.setInputType(InputType.TYPE_CLASS_NUMBER);
        amount.setTextSize(20);
        amount.setTextColor(Color.WHITE);
        amount.setHint("المبلغ بالجنيه");
        col.addView(amount);

        name = new EditText(this);
        name.setText(row.category);
        name.setTextSize(20);
        name.setTextColor(Color.WHITE);
        name.setHint("اسم الحاجة");
        col.addView(name);

        TextView save = button("احفظ التعديل", "#2E7D32");
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { confirmChange(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(18);
        col.addView(save, lp);

        TextView del = button("امسح الحركة", "#8E2420");
        del.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { confirmDelete(); }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
        lp2.topMargin = dp(10);
        col.addView(del, lp2);

        TextView close = button("اقفل", "#3A4148");
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(-1, -2);
        lp3.topMargin = dp(10);
        col.addView(close, lp3);
        return scroll;
    }

    private TextView button(String text, String color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(21);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(16), 0, dp(16));
        t.setBackground(box(Color.parseColor(color), 16));
        return t;
    }

    /** The amount as he typed it: digits only, in his numerals or ours, and nothing invented when it is empty. */
    static long piastres(String typed) {
        if (typed == null) return 0;
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < typed.length(); i++) {
            char ch = typed.charAt(i);
            int ar = "٠١٢٣٤٥٦٧٨٩".indexOf(ch);
            if (ar >= 0) digits.append((char) ('0' + ar));
            else if (ch >= '0' && ch <= '9') digits.append(ch);
        }
        if (digits.length() == 0 || digits.length() > 7) return 0;
        try { return Long.parseLong(digits.toString()) * 100L; } catch (Throwable t) { return 0; }
    }

    private void confirmChange() {
        final RecordEdit.Out out = RecordEdit.change(row, piastres(amount.getText() == null ? "" : amount.getText().toString()),
                name.getText() == null ? "" : name.getText().toString());
        if (!out.ok) {
            Notice.failed(out.said);
            Speak.say(this, out.said);
            return;
        }
        ask(out.said, new Runnable() {
            public void run() {
                boolean done = RecordStore.replace(RecordEditScreen.this, row.raw, out.line);
                done(done, "اتعدلت", "التعديل ماتحفظش");
            }
        });
    }

    private void confirmDelete() {
        final RecordEdit.Out out = RecordEdit.remove(row);
        if (!out.ok) {
            Notice.failed(out.said);
            Speak.say(this, out.said);
            return;
        }
        ask(out.said, new Runnable() {
            public void run() {
                boolean done = RecordStore.drop(RecordEditScreen.this, row.raw);
                done(done, "اتمسحت", "المسح ماحصلش");
            }
        });
    }

    /** One question, his yes, then the write. Nothing is written before the yes. */
    private void ask(String said, final Runnable yes) {
        new AlertDialog.Builder(this)
                .setMessage(said)
                .setPositiveButton("أيوه", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { yes.run(); }
                })
                .setNegativeButton("لأ", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { finish(); }
                })
                .show();
    }

    private void done(boolean ok, String good, String bad) {
        if (ok) {
            Notice.result(good);
            Speak.say(this, good);
            startActivity(RecordList.intent(this));
        } else {
            Notice.failed(bad);
            Speak.say(this, bad);
        }
        finish();
    }
}
