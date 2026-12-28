package art.rocchastudio.gtv;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.util.List;

public class PlayerActivity extends Activity {
    /** Fila atual: canais, um filme ou todos os episódios da série. */
    static List<Item> queue;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Xtream x;
    private ExoPlayer player;
    private PlayerView view;
    private TextView title, next;
    private int index, countdown;

    private final Runnable autosave = new Runnable() {
        @Override public void run() {
            remember();
            handler.postDelayed(this, 10000);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (countdown <= 0) { skip(1); return; }
            next.setText("Próximo episódio em " + countdown-- + "s\n" + queue.get(index + 1).name
                    + "\nOK: assistir agora   Voltar: cancelar");
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        x = Xtream.load(this);
        if (x == null || queue == null || queue.isEmpty()) { finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        index = state != null ? state.getInt("index") : getIntent().getIntExtra("index", 0);
        index = Math.max(0, Math.min(index, queue.size() - 1));

        FrameLayout root = new FrameLayout(this);
        view = new PlayerView(this);
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        view.setShowSubtitleButton(true);
        root.addView(view);
        android.view.View bar = view.findViewById(androidx.media3.ui.R.id.exo_progress);
        if (bar instanceof androidx.media3.ui.DefaultTimeBar) {
            ((androidx.media3.ui.DefaultTimeBar) bar).setPlayedColor(0xFF2DB4FF);
            ((androidx.media3.ui.DefaultTimeBar) bar).setScrubberColor(0xFF7FD4FF);
        }
        title = Ui.text(this, "", 20);
        title.setBackgroundColor(0xB0000000);
        FrameLayout.LayoutParams top = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        top.setMargins(Ui.dp(this, 36), Ui.dp(this, 24), 0, 0);
        root.addView(title, top);
        next = Ui.text(this, "", 18);
        next.setBackgroundResource(R.drawable.panel);
        next.setVisibility(View.GONE);
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        corner.setMargins(0, 0, Ui.dp(this, 36), Ui.dp(this, 36));
        root.addView(next, corner);
        root.setBackgroundColor(0xFF000000);
        setContentView(root);
        view.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)
                visibility -> title.setVisibility(visibility));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (view == null) return;
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent("GTV/1.0")
                .setAllowCrossProtocolRedirects(true);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this, http)))
                .setSeekBackIncrementMs(10000)
                .setSeekForwardIncrementMs(10000)
                .build();
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_ENDED) ended();
            }
            @Override public void onIsPlayingChanged(boolean playing) {
                if (!playing) remember();
            }
            @Override public void onPlayerError(PlaybackException error) {
                Toast.makeText(PlayerActivity.this,
                        "Não foi possível reproduzir (" + error.getErrorCodeName() + ")", Toast.LENGTH_LONG).show();
            }
        });
        view.setPlayer(player);
        view.requestFocus();
        play();
        handler.postDelayed(autosave, 10000);
    }

    private Item current() { return queue.get(index); }

    private boolean live() { return current().kind.equals(Item.LIVE); }

    private void play() {
        cancelNext();
        Item item = current();
        String url = live() ? x.stream("live", item.id, "ts")
                : x.stream(item.kind.equals(Item.EPISODE) ? "series" : "movie", item.id, item.ext);
        Item saved = live() ? null : Store.progress(this, item);
        player.setMediaItem(MediaItem.fromUri(url), saved != null && saved.position > 0 ? saved.position : C.TIME_UNSET);
        player.prepare();
        player.play();
        title.setText(item.kind.equals(Item.EPISODE)
                ? item.seriesName + "  •  T" + item.season + "  " + item.name : item.name);
        title.setVisibility(View.VISIBLE);
        view.showController();
    }

    private void remember() {
        if (player == null || live()) return;
        if (player.getPlaybackState() != Player.STATE_READY && player.getPlaybackState() != Player.STATE_BUFFERING) return;
        long position = player.getCurrentPosition(), duration = player.getDuration();
        if (duration == C.TIME_UNSET || position < 10000) return;
        if (position > duration * 0.95) { finished(); return; }
        Item item = current();
        item.position = position;
        item.duration = duration;
        Store.saveProgress(this, item);
    }

    /** Tira de "Continuar assistindo"; numa série, deixa o próximo episódio no lugar. */
    private void finished() {
        Store.removeProgress(this, current());
        if (current().kind.equals(Item.EPISODE) && index + 1 < queue.size()) {
            Item following = queue.get(index + 1);
            following.position = 0;
            following.duration = 0;
            Store.saveProgress(this, following);
        }
    }

    private void ended() {
        if (live()) return;
        finished();
        if (current().kind.equals(Item.EPISODE) && index + 1 < queue.size()) {
            view.hideController();
            countdown = 8;
            next.setVisibility(View.VISIBLE);
            handler.post(tick);
        } else {
            finish();
        }
    }

    private void cancelNext() {
        handler.removeCallbacks(tick);
        next.setVisibility(View.GONE);
    }

    private void skip(int step) {
        int target = index + step;
        if (target < 0 || target >= queue.size()) return;
        remember();
        index = target;
        play();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (player == null) return super.dispatchKeyEvent(e);
        int k = e.getKeyCode();
        boolean press = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
        if (next.getVisibility() == View.VISIBLE) {
            if (ok || k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (press) skip(1); return true; }
            if (k == KeyEvent.KEYCODE_BACK) { if (press) { cancelNext(); finish(); } return true; }
        }
        boolean forward = k == KeyEvent.KEYCODE_MEDIA_NEXT || k == KeyEvent.KEYCODE_CHANNEL_UP
                || (live() && k == KeyEvent.KEYCODE_DPAD_UP);
        boolean backward = k == KeyEvent.KEYCODE_MEDIA_PREVIOUS || k == KeyEvent.KEYCODE_CHANNEL_DOWN
                || (live() && k == KeyEvent.KEYCODE_DPAD_DOWN);
        if (forward || backward) {
            if (press) skip(forward ? 1 : -1);
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK) {
            if (view.isControllerFullyVisible() && player.isPlaying()) {
                if (press) view.hideController();
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        // Com os controles escondidos: OK pausa, esquerda/direita pulam 10 segundos.
        if (!view.isControllerFullyVisible()) {
            boolean left = k == KeyEvent.KEYCODE_DPAD_LEFT, right = k == KeyEvent.KEYCODE_DPAD_RIGHT;
            if (ok) {
                if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                    if (player.isPlaying()) player.pause(); else player.play();
                    view.showController();
                }
                return true;
            }
            if ((left || right) && !live()) {
                if (e.getAction() == KeyEvent.ACTION_DOWN) {
                    if (left) player.seekBack(); else player.seekForward();
                    view.showController();
                }
                return true;
            }
        }
        return view.dispatchKeyEvent(e) || super.dispatchKeyEvent(e);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("index", index);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            remember();
            view.setPlayer(null);
            player.release();
            player = null;
        }
        super.onStop();
    }
}
