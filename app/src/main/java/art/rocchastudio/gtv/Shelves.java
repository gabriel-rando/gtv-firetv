package art.rocchastudio.gtv;

import android.app.Activity;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Catálogo em fileiras, uma por categoria. Depois da última, volta à primeira. */
final class Shelves extends RecyclerView.Adapter<Shelves.Row> {
    static final class Row extends RecyclerView.ViewHolder {
        TextView title;
        RecyclerView list;
        Cards cards;
        Item category;
        Row(LinearLayout v) { super(v); }
    }

    /** Mantém a fileira selecionada no alto da tela. */
    static final class TopLayout extends LinearLayoutManager {
        TopLayout(Activity a) { super(a); }

        @Override
        public boolean requestChildRectangleOnScreen(RecyclerView parent, View child, Rect rect,
                boolean immediate, boolean focusedChildVisible) {
            int dy = getDecoratedTop(child) - getPaddingTop();
            if (dy == 0) return false;
            if (immediate) parent.scrollBy(0, dy); else parent.smoothScrollBy(0, dy);
            return true;
        }
    }

    private static final int MAX_PER_ROW = 300;

    private final Activity activity;
    private final Xtream x;
    private final String kind;
    private final List<Item> categories;
    private final Cards.Click click;
    private final ExecutorService workers = Executors.newFixedThreadPool(3);
    private final Set<String> loading = new HashSet<>();
    private final Set<Row> rows = new HashSet<>();
    // guarda só as fileiras usadas por último, para poupar memória
    private final Map<String, List<Item>> cache = new LinkedHashMap<String, List<Item>>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, List<Item>> e) { return size() > 24; }
    };

    Shelves(Activity activity, Xtream x, String kind, List<Item> categories, Cards.Click click) {
        this.activity = activity;
        this.x = x;
        this.kind = kind;
        this.categories = categories;
        this.click = click;
    }

    void close() { workers.shutdownNow(); }

    @Override public int getItemCount() {
        return categories.size() >= 3 ? categories.size() * 1000 : categories.size();
    }

    @Override
    public Row onCreateViewHolder(ViewGroup parent, int type) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        Row row = new Row(box);
        row.title = Ui.text(activity, "", 20);
        row.title.setTypeface(null, Typeface.BOLD);
        box.addView(row.title);
        row.cards = new Cards(Cards.Style.POSTER, (item, pos) -> {
            if (!item.id.isEmpty()) click.on(item, pos);
        });
        row.cards.loop = true;
        row.list = new RecyclerView(activity);
        row.list.setLayoutManager(new LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false));
        row.list.setAdapter(row.cards);
        row.list.setItemAnimator(null);
        row.list.setFocusable(false);
        row.list.setClipToPadding(false);
        int p = Ui.dp(activity, 8);
        row.list.setPadding(p, p, p, p);
        box.addView(row.list, -1, Ui.dp(activity, 244));
        return row;
    }

    @Override
    public void onBindViewHolder(Row row, int position) {
        rows.add(row);
        row.category = categories.get(position % categories.size());
        row.title.setText(row.category.name);
        List<Item> ready = cache.get(row.category.id);
        row.cards.set(ready != null ? ready : placeholders("Carregando..."));
        row.list.scrollToPosition(0);
        if (ready == null) fetch(row.category.id);
    }

    private static List<Item> placeholders(String text) {
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Item item = new Item();
            item.name = text;
            out.add(item);
        }
        return out;
    }

    private void fetch(String category) {
        if (workers.isShutdown() || !loading.add(category)) return;
        String action = kind.equals(Item.SERIES) ? "get_series" : "get_vod_streams";
        workers.execute(() -> {
            List<Item> out = new ArrayList<>();
            boolean ok = true;
            try {
                x.each("&action=" + action + "&category_id=" + category, f -> {
                    if (out.size() < MAX_PER_ROW) out.add(Xtream.item(kind, f));
                });
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.w("GTV", e);
                ok = false;
            }
            boolean loaded = ok;
            activity.runOnUiThread(() -> {
                loading.remove(category);
                if (workers.isShutdown()) return;
                List<Item> result = !loaded ? placeholders("Falha ao carregar")
                        : out.isEmpty() ? placeholders("Sem títulos") : out;
                if (loaded) cache.put(category, result);
                for (Row row : rows) {
                    if (row.category.id.equals(category)) row.cards.set(result);
                }
            });
        });
    }
}
