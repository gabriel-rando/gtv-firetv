package art.rocchastudio.gtv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Abertura: o nome aparece com brilho e som. OK pula. */
public class SplashActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next = this::open;
    private MediaPlayer sound;
    private boolean done;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundResource(R.drawable.screen);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView name = Ui.text(this, "", 78);
        name.setText(Ui.brand());
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setShadowLayer(40, 0, 0, 0xFF2DB4FF);
        name.setPadding(Ui.dp(this, 30), Ui.dp(this, 10), Ui.dp(this, 30), Ui.dp(this, 10));
        box.addView(name, -2, -2);
        View line = new View(this);
        line.setBackgroundResource(R.drawable.accent);
        box.addView(line, Ui.dp(this, 280), Ui.dp(this, 4));
        root.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(root);

        name.setAlpha(0f);
        name.setScaleX(0.5f);
        name.setScaleY(0.5f);
        line.setScaleX(0f);
        name.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(450).setDuration(800)
                .setInterpolator(new OvershootInterpolator()).start();
        line.animate().scaleX(1f).setStartDelay(900).setDuration(700)
                .setInterpolator(new DecelerateInterpolator()).start();
        box.animate().scaleX(1.12f).scaleY(1.12f).alpha(0f).setStartDelay(2500).setDuration(400).start();

        sound = MediaPlayer.create(this, R.raw.intro);
        if (sound != null) sound.start();
        handler.postDelayed(next, 2900);
    }

    private void open() {
        if (done || isFinishing()) return;
        done = true;
        handler.removeCallbacks(next);
        startActivity(new Intent(this, LoginActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            open();
            return true;
        }
        return super.onKeyUp(code, e);
    }

    @Override
    protected void onStop() {
        // saiu durante a abertura: não continua por trás
        handler.removeCallbacks(next);
        if (!done) finish();
        if (sound != null) {
            sound.release();
            sound = null;
        }
        super.onStop();
    }
}
