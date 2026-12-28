package art.rocchastudio.gtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Capa, sinopse, botões e, nas séries, temporadas e episódios. */
public class DetailActivity extends Activity {
    private Xtream x;
    private Item item;
    private ImageView backdrop, poster;
    private TextView info, plot;
    private LinearLayout buttons, seasons;
    private Cards episodes;
    private final List<Item> all = new ArrayList<>();
    private int season = -1;
    private String autoplay;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        x = Xtream.load(this);
        item = Item.parse(getIntent().getStringExtra("item"));
        if (x == null) { finish(); return; }
        autoplay = state == null ? getIntent().getStringExtra("play") : null;
        // Um episódio de "Continuar assistindo" abre a página da série.
        if (item.kind.equals(Item.EPISODE)) {
            Item series = new Item();
            series.kind = Item.SERIES;
            series.id = item.seriesId;
            series.name = item.seriesName;
            series.image = item.image;
            item = series;
        }

        FrameLayout root = new FrameLayout(this);
        backdrop = new ImageView(this);
        backdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        backdrop.setAlpha(0.45f);
        root.addView(backdrop, -1, -1);
        android.view.View shade = new android.view.View(this);
        shade.setBackgroundResource(R.drawable.scrim);
        root.addView(shade, -1, -1);

        LinearLayout row = new LinearLayout(this);
        row.setPadding(Ui.dp(this, 40), Ui.dp(this, 28), Ui.dp(this, 40), Ui.dp(this, 16));
        poster = new ImageView(this);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        row.addView(poster, Ui.dp(this, 180), Ui.dp(this, 270));
        Ui.cover(poster, item.image);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(Ui.dp(this, 24), 0, 0, 0);
        TextView title = Ui.text(this, item.name, 28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setMaxLines(2);
        column.addView(title);
        info = Ui.text(this, "Carregando...", 14);
        info.setTextColor(0xFF9AA8C0);
        column.addView(info);
        plot = Ui.text(this, "", 14);
        plot.setMaxLines(item.kind.equals(Item.SERIES) ? 3 : 8);
        plot.setEllipsize(android.text.TextUtils.TruncateAt.END);
        column.addView(plot);
        buttons = new LinearLayout(this);
        buttons.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        column.addView(buttons);
        seasons = new LinearLayout(this);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.addView(seasons);
        column.addView(scroll);
        episodes = new Cards(Cards.Style.EPISODE, (e, pos) -> playEpisode(e.id));
        RecyclerView list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(episodes);
        list.setItemAnimator(null);
        list.setFocusable(false);
        column.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        row.addView(column, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(row);
        root.setBackgroundResource(R.drawable.screen);
        setContentView(root);
        refreshButtons();
        loadInfo();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (buttons == null) return;
        refreshButtons();
        if (season >= 0) showSeason(season);
    }

    private void loadInfo() {
        boolean series = item.kind.equals(Item.SERIES);
        new Thread(() -> {
            JSONObject result = null;
            try {
                result = new JSONObject(Xtream.get(x.api(series
                        ? "&action=get_series_info&series_id=" + item.id
                        : "&action=get_vod_info&vod_id=" + item.id)));
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.w("GTV", e);
            }
            JSONObject data = result;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (data == null) { info.setText("Não foi possível carregar os detalhes."); return; }
                show(data);
            });
        }).start();
    }

    private static String value(JSONObject o, String... keys) {
        if (o == null) return "";
        for (String k : keys) {
            String v = o.optString(k, "");
            if (!v.isEmpty() && !v.equals("null") && !v.equals("0")) return v;
        }
        return "";
    }

    private void show(JSONObject data) {
        JSONObject meta = data.optJSONObject("info");
        StringBuilder line = new StringBuilder();
        for (String part : new String[] {value(meta, "releasedate", "releaseDate"), value(meta, "genre"),
                value(meta, "duration"), value(meta, "rating").isEmpty() ? "" : "★ " + value(meta, "rating")}) {
            if (part.isEmpty()) continue;
            if (line.length() > 0) line.append("  •  ");
            line.append(part);
        }
        info.setText(line);
        plot.setText(value(meta, "plot", "description"));
        String cover = value(meta, "movie_image", "cover");
        if (!cover.isEmpty()) { item.image = cover; Ui.cover(poster, cover); }
        JSONArray back = meta == null ? null : meta.optJSONArray("backdrop_path");
        Ui.image(backdrop, back != null && back.length() > 0 ? back.optString(0) : item.image);
        JSONObject movie = data.optJSONObject("movie_data");
        if (movie != null) item.ext = movie.optString("container_extension", item.ext);
        if (item.kind.equals(Item.SERIES)) readEpisodes(data);
        else if (getIntent().getBooleanExtra("autoplay", false)) {
            getIntent().removeExtra("autoplay");
            playMovie(false);
        }
    }

    private void readEpisodes(JSONObject data) {
        List<JSONArray> groups = new ArrayList<>();
        JSONObject byNumber = data.optJSONObject("episodes");
        if (byNumber != null) {
            for (Iterator<String> it = byNumber.keys(); it.hasNext(); ) {
                JSONArray g = byNumber.optJSONArray(it.next());
                if (g != null) groups.add(g);
            }
        } else {
            JSONArray arrays = data.optJSONArray("episodes");
            for (int i = 0; arrays != null && i < arrays.length(); i++) groups.add(arrays.optJSONArray(i));
        }
        all.clear();
        for (JSONArray g : groups) {
            for (int i = 0; g != null && i < g.length(); i++) {
                JSONObject e = g.optJSONObject(i);
                if (e == null) continue;
                Item ep = new Item();
                ep.kind = Item.EPISODE;
                ep.id = e.optString("id");
                ep.season = e.optInt("season");
                ep.number = e.optInt("episode_num");
                ep.name = ep.number + ". " + e.optString("title");
                ep.ext = e.optString("container_extension", "mp4");
                JSONObject meta = e.optJSONObject("info");
                String still = value(meta, "movie_image");
                ep.image = still.isEmpty() ? item.image : still;
                ep.plot = value(meta, "plot");
                ep.seriesId = item.id;
                ep.seriesName = item.name;
                all.add(ep);
            }
        }
        all.sort((a, b) -> a.season != b.season ? a.season - b.season : a.number - b.number);
        if (all.isEmpty()) return;

        seasons.removeAllViews();
        int last = -1;
        for (Item ep : all) {
            if (ep.season == last) continue;
            last = ep.season;
            int number = ep.season;
            Button b = Ui.button(this, "Temporada " + number);
            b.setTag(number);
            b.setOnClickListener(v -> showSeason(number));
            seasons.addView(b);
        }
        Item resume = resumeEpisode();
        showSeason(resume != null ? resume.season : all.get(0).season);
        refreshButtons();
        if (autoplay != null) {
            String id = autoplay;
            autoplay = null;
            playEpisode(id);
        }
    }

    private void showSeason(int number) {
        season = number;
        for (int i = 0; i < seasons.getChildCount(); i++) {
            seasons.getChildAt(i).setSelected((Integer) seasons.getChildAt(i).getTag() == number);
        }
        List<Item> out = new ArrayList<>();
        Item saved = resumeEpisode();
        for (Item ep : all) {
            if (ep.season != number) continue;
            boolean current = saved != null && saved.id.equals(ep.id);
            ep.position = current ? saved.position : 0;
            ep.duration = current ? saved.duration : 0;
            out.add(ep);
        }
        episodes.set(out);
    }

    private Item resumeEpisode() {
        for (Item p : Store.list(this, "progress")) {
            if (item.kind.equals(Item.SERIES) && p.seriesId.equals(item.id)) return p;
        }
        return null;
    }

    private Button action(String label, Runnable run) {
        Button b = Ui.button(this, label);
        b.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = Ui.dp(this, 10);
        buttons.addView(b, lp);
        return b;
    }

    private void refreshButtons() {
        int focused = buttons.indexOfChild(buttons.getFocusedChild());
        boolean first = buttons.getChildCount() == 0;
        buttons.removeAllViews();
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        if (item.kind.equals(Item.MOVIE)) {
            Item saved = Store.progress(this, item);
            if (saved != null) {
                action("▶  Continuar (" + time(saved.position) + ")", () -> playMovie(false));
                action("Do início", () -> playMovie(true));
            } else {
                action("▶  Assistir", () -> playMovie(false));
            }
        } else if (!all.isEmpty()) {
            Item saved = resumeEpisode();
            Item target = saved != null ? saved : all.get(0);
            action((saved != null ? "▶  Continuar T" : "▶  Assistir T") + target.season + " E" + target.number,
                    () -> playEpisode(target.id));
        }
        action(Store.isFavorite(this, item) ? "✓ Na minha lista" : "+ Minha lista", () -> {
            Store.toggleFavorite(this, item);
            refreshButtons();
        });
        if (focused >= 0 || first || getCurrentFocus() == null) {
            buttons.getChildAt(Math.max(0, Math.min(focused, buttons.getChildCount() - 1))).requestFocus();
        }
    }

    private static String time(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format("%d:%02d", s / 60, s % 60);
    }

    private void playMovie(boolean restart) {
        if (restart) Store.removeProgress(this, item);
        List<Item> one = new ArrayList<>();
        one.add(item);
        start(one, 0);
    }

    private void playEpisode(String id) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) { start(all, i); return; }
        }
    }

    private void start(List<Item> queue, int index) {
        PlayerActivity.queue = new ArrayList<>(queue);
        startActivity(new Intent(this, PlayerActivity.class).putExtra("index", index));
    }
}
