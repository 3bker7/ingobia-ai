package ai.ingobia.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/**
 * What was recorded, newest first, with the day it was saved.
 *
 * Read-only on purpose: a wrong tap on a list of money must not delete anything. Editing and deleting get
 * their own screen with their own confirmation, because losing a record he paid is worse than the tap it
 * would save him.
 *
 * The line above the list is the same sentence he hears when he asks «اقرا مصاريفي», so what he reads and
 * what he hears are never two different answers.
 */
public class RecordList extends Activity {

    /** The caller's way in, the same shape as the other confirmation screens. */
    public static Intent intent(android.content.Context c) {
        Intent i = new Intent(c, RecordList.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** The same list, showing one section of «عالم إنجوبيا»: محفظتي، فواتيري، أقساطي. */
    public static Intent intent(android.content.Context c, String section) {
        Intent i = intent(c);
        i.putExtra(EXTRA_SECTION, section == null ? "" : section);
        return i;
    }

    /** The section this screen is showing, or empty for everything. */
    static final String EXTRA_SECTION = "section";

    private static final int REQ_PICTURE = 41;

    /**
     * A picture he picked: read it, decide with `PictureRead`, and open the confirmation screen with the route
     * that produced it. Nothing is saved here, and a picture the engine cannot trust says so and asks him.
     */
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICTURE || res != RESULT_OK || data == null || data.getData() == null) return;
        String said;
        try {
            android.graphics.Bitmap bmp = android.graphics.ImageDecoder.decodeBitmap(
                    android.graphics.ImageDecoder.createSource(getContentResolver(), data.getData()));
            String text = TessRead.text(this, bmp);
            // The same picture, read a second time by the digit reader, and taken only when the two agree.
            java.util.List<DigitBind.Word> words = TessRead.words(this, bmp);
            DigitBind.Read bound = DigitBind.bind(TessRead.net(this), TessRead.gray(bmp),
                    bmp.getWidth(), bmp.getHeight(), words);
            if (bound == null || !bound.ok) {
                // no OCR model on this phone means no word boxes, and the reader used to need them to run at all.
                // Here it finds the numbers by their own ink and reads them, and because it knows nothing about
                // meaning it never says which number is the total: he is asked to confirm and pick the kind.
                DigitFind.Best found = DigitFind.best(TessRead.net(this), TessRead.gray(bmp),
                        bmp.getWidth(), bmp.getHeight());
                if (found.ok()) {
                    // one reader on its own is not an agreement: it puts a number in front of him and asks.
                    // It used to be built as an agreeing Read here, which was the one way around the rule.
                    bound = DigitBind.digitsOnly(found.found.read.western, found.found.read.text);
                }
            }
            PictureRead.Result rr = PictureRead.readBound(text, bound, System.currentTimeMillis());
            if (rr.ok()) {
                Intent i = ConfirmRecords.intent(this, rr.plan, java.util.UUID.randomUUID().toString());
                i.putExtra(ConfirmRecords.EXTRA_READ, rr.text);
                i.putExtra(ConfirmRecords.EXTRA_ROUTE, rr.route);
                startActivity(i);
                said = rr.plan.headline();
            } else {
                said = rr.reason;
            }
        } catch (Throwable t) {
            said = PictureRead.NOTHING;
        }
        Notice.result(said);
        Speak.say(this, said);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    /** His font size, wrapped around this screen's context (item 12, 19 December). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(FontScale.wrap(base));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Records.Ledger ledger = Records.Ledger.of(RecordStore.read(this));
        setContentView(build(ledger));
        Notice.waiting();
        Speak.say(this, ledger.say());
    }

    private View build(Records.Ledger ledger) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101418"));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText(ledger.say());
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        List<Records.Line> recent = ledger.recent(50);
        // one section of «عالم إنجوبيا» shows its own rows and nothing else: a typo in the section name shows
        // nothing rather than the whole ledger under the wrong heading
        String section = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_SECTION);
        if (section != null && section.length() > 0) recent = Sections2.filter(recent, section);
        if (recent.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(section != null && section.length() > 0 ? Sections2.empty(section) : "لسه مفيش حاجة متسجلة");
            none.setTextColor(Color.parseColor("#B8BEC6"));
            none.setTextSize(19);
            none.setGravity(Gravity.CENTER);
            none.setPadding(0, dp(24), 0, 0);
            col.addView(none);
        }
        // the stored rows, so the row he presses is the row that changes: the list is newest first and the file
        // is oldest first, so the raw line travels with the display instead of an index
        for (int i = 0; i < recent.size(); i++) {
            Records.Line l = recent.get(i);
            // the row's own stored line travels with it: a line the reader skipped does not shift the rows below it
            final String line = l.raw;
            TextView row = new TextView(this);
            row.setText(day(l.at) + "  " + l.text() + (l.edited ? "  (اتعدّل)" : ""));
            row.setTextColor(Color.parseColor("#E8EAED"));
            row.setTextSize(19);
            row.setPadding(0, dp(9), 0, dp(9));
            if (line.length() > 0) {
                // one press opens the screen that corrects or removes this one row, with its own confirmation
                row.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        startActivity(RecordEditScreen.intent(RecordList.this, line));
                    }
                });
            }
            col.addView(row);
        }

        // rung two of the bill ladder: a picture. The engine is a download he chooses, so the button says what
        // it will do when the engine is not there instead of failing silently.
        TextView pic = new TextView(this);
        pic.setText("اقرا صورة فاتورة");
        pic.setTextColor(Color.WHITE);
        pic.setTextSize(21);
        pic.setGravity(Gravity.CENTER);
        pic.setPadding(0, dp(16), 0, dp(16));
        pic.setBackground(box(Color.parseColor("#2E4A63"), 16));
        pic.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // the picture route used to need the downloaded OCR engine before it would even open, so on a
                // phone with nothing installed the digit reader that ships inside the app could never run. It
                // opens when either reader is there: with the OCR engine he gets the words and the amount read
                // twice; without it the numbers are found and read, and he is asked which one is the amount.
                if (!TessRead.ready(RecordList.this) && TessRead.net(RecordList.this) == null) {
                    // the notice travels with the offer, not with a screen he has to go looking for: this is the
                    // moment the app is about to use work it did not make (docs/THIRD-PARTY-NOTICES.md)
                    String said = PictureRead.NO_ENGINE + " · " + PictureRead.OCR_ATTRIBUTION;
                    Notice.result(said);
                    Speak.say(RecordList.this, said);
                    return;
                }
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(i, REQ_PICTURE);
                } catch (Throwable t) {
                    Notice.result("مش قادر أفتح الصور");
                }
            }
        });
        LinearLayout.LayoutParams lpp = new LinearLayout.LayoutParams(-1, -2);
        lpp.topMargin = dp(12);
        col.addView(pic, lpp);

        // the handover file: the records as one document Ingobia can be handed, in the shape its import will
        // read. Where that import looks is the other app's decision, so this only says where the file is.
        TextView exp = new TextView(this);
        exp.setText("طلع ملف السجل");
        exp.setTextColor(Color.WHITE);
        exp.setTextSize(21);
        exp.setGravity(Gravity.CENTER);
        exp.setPadding(0, dp(16), 0, dp(16));
        exp.setBackground(box(Color.parseColor("#2E4A63"), 16));
        exp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                RecordStore.Export f = RecordStore.export(RecordList.this, System.currentTimeMillis());
                String said = f == null
                        ? "الملف ماتكتبش"
                        : f.inDownloads
                          ? "كتبت الملف: " + f.name + " — هتلاقيه في التنزيلات"
                          : "كتبت الملف: " + f.name + " — هتلاقيه في مجلد التطبيق";
                Notice.result(said);
                Speak.say(RecordList.this, said);
            }
        });
        LinearLayout.LayoutParams lpx = new LinearLayout.LayoutParams(-1, -2);
        lpx.topMargin = dp(18);
        col.addView(exp, lpx);

        // the same file, handed straight to Ingobia: no folder, no hunting. Only shown when Ingobia is on the
        // phone and actually takes this kind of file, so a press can never end in "no app can do that".
        if (Share.available(this)) {
            TextView send = new TextView(this);
            send.setText("ابعت الحركات لإنجوبيا");
            send.setTextColor(Color.WHITE);
            send.setTextSize(21);
            send.setGravity(Gravity.CENTER);
            send.setPadding(0, dp(16), 0, dp(16));
            send.setBackground(box(Color.parseColor("#1F6F4A"), 16));
            send.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    String said = Share.send(RecordList.this);
                    Notice.result(said);
                    Speak.say(RecordList.this, said);
                }
            });
            LinearLayout.LayoutParams lps = new LinearLayout.LayoutParams(-1, -2);
            lps.topMargin = dp(12);
            col.addView(send, lps);
        }

        TextView close = new TextView(this);
        close.setText("اقفل");
        close.setTextColor(Color.WHITE);
        close.setTextSize(22);
        close.setGravity(Gravity.CENTER);
        close.setPadding(0, dp(16), 0, dp(16));
        close.setBackground(box(Color.parseColor("#3A4148"), 16));
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(18);
        col.addView(close, lp);
        return scroll;
    }

    /** «١٥/١٢» in his numerals, or «—» for a row written before the date column existed. */
    /** The day a record was saved: one formatter, in Records, so the list and the delete sentence cannot drift. */
    static String day(long at) {
        return Records.day(at);
    }
}
