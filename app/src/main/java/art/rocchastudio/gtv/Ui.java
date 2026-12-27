package art.rocchastudio.gtv;

import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

final class Ui {
    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, int size) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(0xFFF2F5FA);
        t.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));
        return t;
    }

    static EditText input(Context c, String hint, int type) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(type);
        return e;
    }

    static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        return b;
    }
}
