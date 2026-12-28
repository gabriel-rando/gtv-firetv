package art.rocchastudio.gtv;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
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
        e.setTypeface(android.graphics.Typeface.DEFAULT);
        e.setTextSize(18);
        e.setTextColor(0xFFF2F5FA);
        e.setHintTextColor(0xFF8290A8);
        e.setBackgroundResource(R.drawable.field);
        e.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        e.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {
                e.setHint(s.length() == 0 ? hint : "");
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        return e;
    }

    static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundResource(R.drawable.button);
        b.setStateListAnimator(null);
        return b;
    }

    /** Borda amarela e leve zoom no item selecionado pelo controle. */
    static void focusable(View v, float scale) {
        v.setFocusable(true);
        v.setClickable(true);
        v.setBackgroundResource(R.drawable.card);
        v.setOnFocusChangeListener((view, focused) -> view.animate()
                .scaleX(focused ? scale : 1f).scaleY(focused ? scale : 1f).setDuration(120).start());
    }

    static void image(ImageView view, String url) {
        Glide.with(view).load(url == null || url.isEmpty() ? null : url)
                .placeholder(new ColorDrawable(0xFF121A2E)).into(view);
    }

    static android.text.SpannableString brand() {
        android.text.SpannableString s = new android.text.SpannableString("Randotv");
        s.setSpan(new android.text.style.ForegroundColorSpan(0xFF2DB4FF), 5, 7, 0);
        return s;
    }

    /** Título de fileira com um traço azul ao lado. */
    static TextView heading(Context c, String s) {
        TextView t = text(c, s, 19);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        android.graphics.drawable.Drawable bar = c.getDrawable(R.drawable.accent);
        bar.setBounds(0, 0, dp(c, 5), dp(c, 20));
        t.setCompoundDrawables(bar, null, null, null);
        t.setCompoundDrawablePadding(dp(c, 10));
        return t;
    }

    /** Imagem com cantos arredondados. */
    static void cover(ImageView view, String url) {
        Glide.with(view).load(url == null || url.isEmpty() ? null : url)
                .placeholder(new ColorDrawable(0xFF12264A))
                .transform(new CenterCrop(), new RoundedCorners(dp(view.getContext(), 8))).into(view);
    }
}
