package art.rocchastudio.gtv;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Toast;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private PlayerView view;
    private ArrayList<String> urls, names;
    private int index;
    private boolean live;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        urls = getIntent().getStringArrayListExtra("urls");
        names = getIntent().getStringArrayListExtra("names");
        index = state != null ? state.getInt("index") : getIntent().getIntExtra("index", 0);
        live = getIntent().getBooleanExtra("live", false);
        view = new PlayerView(this);
        setContentView(view);
    }

    @Override
    protected void onStart() {
        super.onStart();
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent("GTV/1.0")
                .setAllowCrossProtocolRedirects(true);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this, http)))
                .build();
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException error) {
                Toast.makeText(PlayerActivity.this,
                        "Não foi possível reproduzir (" + error.getErrorCodeName() + ")", Toast.LENGTH_LONG).show();
            }
        });
        view.setPlayer(player);
        view.requestFocus();
        play();
    }

    private void play() {
        String url = urls.get(index);
        player.setMediaItem(MediaItem.fromUri(url));
        long position = live ? 0 : Xtream.prefs(this).getLong("pos:" + url.hashCode(), 0);
        if (position > 0) player.seekTo(position);
        player.prepare();
        player.play();
        Toast.makeText(this, names.get(index), Toast.LENGTH_SHORT).show();
    }

    private void remember() {
        if (live || player == null) return;
        long position = player.getCurrentPosition(), duration = player.getDuration();
        String key = "pos:" + urls.get(index).hashCode();
        if (player.getPlaybackState() == Player.STATE_ENDED || (duration > 0 && position > duration * 0.95)) {
            Xtream.prefs(this).edit().remove(key).apply();
        } else if (position > 10000) {
            Xtream.prefs(this).edit().putLong(key, position).apply();
        }
    }

    private void skip(int step) {
        int next = index + step;
        if (next < 0 || next >= urls.size()) return;
        remember();
        index = next;
        play();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean next = k == KeyEvent.KEYCODE_MEDIA_NEXT || k == KeyEvent.KEYCODE_CHANNEL_UP
                || (live && k == KeyEvent.KEYCODE_DPAD_UP);
        boolean previous = k == KeyEvent.KEYCODE_MEDIA_PREVIOUS || k == KeyEvent.KEYCODE_CHANNEL_DOWN
                || (live && k == KeyEvent.KEYCODE_DPAD_DOWN);
        if (next || previous) {
            if (down && e.getRepeatCount() == 0) skip(next ? 1 : -1);
            return true;
        }
        if (k != KeyEvent.KEYCODE_BACK && view.dispatchMediaKeyEvent(e)) return true;
        return super.dispatchKeyEvent(e);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("index", index);
    }

    @Override
    protected void onStop() {
        remember();
        view.setPlayer(null);
        player.release();
        player = null;
        super.onStop();
    }
}
