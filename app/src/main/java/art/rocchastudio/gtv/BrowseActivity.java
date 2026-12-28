package art.rocchastudio.gtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;

/** Menu no topo: Início, Canais, Filmes, Séries, Buscar. */
public class BrowseActivity extends Activity {
    private Xtream x;
    private FrameLayout content;
    private TextView status;
    private String tab = "";
    private int request;                       // descarta respostas antigas
    private final List<Button> tabs = new ArrayList<>();
    private Button currentTab;
    private LinearLayout mine;                 // Continuar assistindo + Minha lista
    private List<Item> recentMovies, topMovies, recentSeries;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        x = Xtream.load(this);
        if (x == null) { logout(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 36), Ui.dp(this, 20), Ui.dp(this, 36), Ui.dp(this, 12));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = Ui.text(this, "Randotv", 24);
        brand.setTextColor(0xFF2D9CFF);
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        bar.addView(brand);
        for (String name : new String[] {"Início", "Canais", "Filmes", "Séries", "Buscar"}) {
            Button b = Ui.button(this, name);
            b.setOnClickListener(v -> open(name, b));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = Ui.dp(this, 8);
            bar.addView(b, lp);
            tabs.add(b);
        }
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        Button account = Ui.button(this, "Conta");
        account.setOnClickListener(v -> logout());
        bar.addView(account);
        root.addView(bar);

        status = Ui.text(this, "", 14);
        root.addView(status);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        root.setBackgroundColor(0xFF060912);
        content.setBackgroundColor(0xFF060912);
        setContentView(root);
        open("Início", tabs.get(0));
        tabs.get(0).requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mine != null && tab.equals("Início")) fillMine();
    }

    private void open(String name, Button button) {
        tab = name;
        currentTab = button;
        request++;
        status.setText("");
        mine = null;
        content.removeAllViews();
        for (Button b : tabs) b.setSelected(b == button);
        if (name.equals("Início")) home();
        else if (name.equals("Buscar")) search();
        else catalog(name.equals("Canais") ? Item.LIVE : name.equals("Filmes") ? Item.MOVIE : Item.SERIES);
    }

    private interface Job<T> { T run() throws Exception; }
    private interface Done<T> { void accept(T result); }

    private <T> void load(Job<T> job, Done<T> done) {
        int id = ++request;
        status.setText("Carregando...");
        new Thread(() -> {
            T result = null;
            try {
                result = job.run();
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.w("GTV", e);
            }
            T value = result;
            runOnUiThread(() -> {
                if (id != request || isDestroyed()) return;
                if (value == null) {
                    status.setText("Falha ao carregar. Selecione o menu para tentar de novo.");
                    return;
                }
                status.setText("");
                done.accept(value);
            });
        }).start();
    }

    // ---------- Início ----------

    private void home() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        mine = new LinearLayout(this);
        mine.setOrientation(LinearLayout.VERTICAL);
        column.addView(mine);
        LinearLayout catalog = new LinearLayout(this);
        catalog.setOrientation(LinearLayout.VERTICAL);
        column.addView(catalog);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.addView(column);
        content.addView(scroll);
        fillMine();

        if (recentMovies != null) { fillCatalog(catalog); return; }
        load(() -> {
            PriorityQueue<Item> recent = queue(Comparator.comparingLong(i -> i.added));
            PriorityQueue<Item> top = queue(Comparator.comparingDouble(i -> i.rating));
            PriorityQueue<Item> series = queue(Comparator.comparingLong(i -> i.added));
            x.each("&action=get_vod_streams", f -> {
                Item i = Xtream.item(Item.MOVIE, f);
                keep(recent, i, 24);
                if (i.rating <= 10) keep(top, i, 10);
            });
            x.each("&action=get_series", f -> keep(series, Xtream.item(Item.SERIES, f), 24));
            recentMovies = sorted(recent);
            topMovies = sorted(top);
            recentSeries = sorted(series);
            return Boolean.TRUE;
        }, ok -> fillCatalog(catalog));
    }

    private static PriorityQueue<Item> queue(Comparator<Item> order) {
        return new PriorityQueue<>(32, order);
    }

    private static void keep(PriorityQueue<Item> q, Item i, int max) {
        q.add(i);
        if (q.size() > max) q.poll();
    }

    private static List<Item> sorted(PriorityQueue<Item> q) {
        List<Item> out = new ArrayList<>();
        while (!q.isEmpty()) out.add(0, q.poll());
        return out;
    }

    private void fillMine() {
        boolean hadFocus = mine.hasFocus();
        mine.removeAllViews();
        row(mine, "Continuar assistindo", Store.list(this, "progress"));
        row(mine, "Minha lista", Store.list(this, "favorites"));
        if (hadFocus && currentTab != null) currentTab.requestFocus();
    }

    private void fillCatalog(LinearLayout into) {
        row(into, "Filmes adicionados recentemente", recentMovies);
        row(into, "Top 10 • mais bem avaliados", topMovies);
        row(into, "Séries atualizadas", recentSeries);
    }

    private void row(LinearLayout into, String title, List<Item> items) {
        if (items.isEmpty()) return;
        TextView heading = Ui.text(this, title, 20);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        into.addView(heading);
        Cards cards = new Cards(Cards.Style.POSTER, (item, pos) -> details(item));
        cards.loop = !title.equals("Continuar assistindo") && !title.equals("Minha lista");
        cards.set(items);
        RecyclerView list = list(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false), cards);
        list.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));
        into.addView(list, -1, Ui.dp(this, 244));
    }

    private RecyclerView list(RecyclerView.LayoutManager layout, Cards cards) {
        RecyclerView r = new RecyclerView(this);
        r.setLayoutManager(layout);
        r.setAdapter(cards);
        r.setItemAnimator(null);
        r.setClipToPadding(false);
        r.setFocusable(false);
        return r;
    }

    // ---------- Canais, Filmes, Séries ----------

    private void catalog(String kind) {
        String type = kind.equals(Item.MOVIE) ? "vod" : kind;
        LinearLayout columns = new LinearLayout(this);
        boolean live = kind.equals(Item.LIVE);
        Cards items = new Cards(Cards.Style.CHANNEL, null);
        Cards shown = new Cards(live ? Cards.Style.CHANNEL : Cards.Style.POSTER,
                (item, pos) -> { if (live) play(items.items, pos); else details(item); });
        shown.loop = true;
        Cards[] categories = new Cards[1];
        categories[0] = new Cards(Cards.Style.CATEGORY, (category, pos) -> {
            categories[0].selected = category.id;
            categories[0].notifyItemRangeChanged(0, categories[0].getItemCount());
            shown.set(new ArrayList<>());
            String action = kind.equals(Item.SERIES) ? "get_series" : "get_" + type + "_streams";
            load(() -> {
                List<Item> out = new ArrayList<>();
                x.each("&action=" + action + "&category_id=" + category.id, f -> out.add(Xtream.item(kind, f)));
                return out;
            }, out -> {
                items.items.clear();
                items.items.addAll(out);
                shown.set(out);
                if (out.isEmpty()) status.setText("Nada nesta categoria.");
            });
        });
        RecyclerView names = list(new LinearLayoutManager(this), categories[0]);
        columns.addView(names,
                new LinearLayout.LayoutParams(Ui.dp(this, 220), -1));
        RecyclerView grid = list(live ? new LinearLayoutManager(this) : new GridLayoutManager(this, 5), shown);
        grid.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        if (!live) {
            grid.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                int span = Math.max(3, (r - l - Ui.dp(this, 20)) / Ui.dp(this, 130));
                GridLayoutManager g = (GridLayoutManager) grid.getLayoutManager();
                if (g.getSpanCount() != span) g.setSpanCount(span);
            });
        }
        columns.addView(grid, new LinearLayout.LayoutParams(0, -1, 1));
        content.addView(columns);

        load(() -> {
            List<Item> out = new ArrayList<>();
            x.each("&action=get_" + type + "_categories", f -> {
                Item c = new Item();
                c.id = String.valueOf(f.get("category_id"));
                c.name = String.valueOf(f.get("category_name"));
                out.add(c);
            });
            return out;
        }, out -> {
            categories[0].set(out);
            // leva o controle direto para a primeira categoria
            names.post(() -> {
                if (currentTab.hasFocus() && names.getChildCount() > 0) names.getChildAt(0).requestFocus();
            });
        });
    }

    // ---------- Buscar ----------

    private void search() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        EditText input = Ui.input(this, "Nome do filme, série ou canal", InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        column.addView(input, -1, -2);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(results);
        column.addView(scroll);
        content.addView(column);
        input.setOnEditorActionListener((v, action, event) -> {
            if (event != null && event.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            String q = input.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (q.length() < 2) return true;
            results.removeAllViews();
            load(() -> {
                List<List<Item>> found = new ArrayList<>();
                String[][] sources = {{Item.MOVIE, "get_vod_streams"}, {Item.SERIES, "get_series"},
                        {Item.LIVE, "get_live_streams"}};
                for (String[] source : sources) {
                    List<Item> out = new ArrayList<>();
                    x.each("&action=" + source[1], f -> {
                        Item i = Xtream.item(source[0], f);
                        if (out.size() < 60 && i.name.toLowerCase(Locale.ROOT).contains(q)) out.add(i);
                    });
                    found.add(out);
                }
                return found;
            }, found -> {
                row(results, "Filmes", found.get(0));
                row(results, "Séries", found.get(1));
                row(results, "Canais", found.get(2));
                if (results.getChildCount() == 0) status.setText("Nada encontrado.");
            });
            return true;
        });
        input.requestFocus();
    }

    // ---------- Navegação ----------

    private void details(Item item) {
        if (item.kind.equals(Item.LIVE)) {
            List<Item> one = new ArrayList<>();
            one.add(item);
            play(one, 0);
            return;
        }
        Intent i = new Intent(this, DetailActivity.class).putExtra("item", item.toJson());
        if (item.kind.equals(Item.EPISODE)) i.putExtra("play", item.id);
        startActivity(i);
    }

    private void play(List<Item> queue, int index) {
        PlayerActivity.queue = new ArrayList<>(queue);
        startActivity(new Intent(this, PlayerActivity.class).putExtra("index", index));
    }

    @Override
    public void onBackPressed() {
        if (content.hasFocus()) currentTab.requestFocus();
        else if (!tab.equals("Início")) { open("Início", tabs.get(0)); tabs.get(0).requestFocus(); }
        else super.onBackPressed();
    }

    private void logout() {
        startActivity(new Intent(this, LoginActivity.class).putExtra("edit", true));
        finish();
    }
}
