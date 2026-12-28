package art.rocchastudio.gtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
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
    private Shelves shelves;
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
        TextView brand = Ui.text(this, "", 26);
        brand.setText(Ui.brand());
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        bar.addView(brand);
        String[] labels = {"Início", "Canais", "Filmes", "Séries", "Buscar"};
        int[] icons = {R.drawable.ic_home, R.drawable.ic_tv, R.drawable.ic_movie, R.drawable.ic_series,
                R.drawable.ic_search};
        for (int n = 0; n < labels.length; n++) {
            String name = labels[n];
            Button b = Ui.button(this, name);
            b.setBackgroundResource(R.drawable.tab);
            b.setCompoundDrawablesWithIntrinsicBounds(icons[n], 0, 0, 0);
            b.setCompoundDrawablePadding(Ui.dp(this, 6));
            b.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 16), 0);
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
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        ProgressBar spinner = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFF2DB4FF));
        spinner.setVisibility(View.GONE);
        status.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                spinner.setVisibility(s.toString().startsWith("Carregando") ? View.VISIBLE : View.GONE);
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        line.addView(spinner);
        line.addView(status);
        root.addView(line);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        root.setBackgroundResource(R.drawable.screen);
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
        if (shelves != null) shelves.close();
        shelves = null;
        content.removeAllViews();
        for (Button b : tabs) b.setSelected(b == button);
        if (name.equals("Início")) home();
        else if (name.equals("Buscar")) search();
        else if (name.equals("Canais")) channels();
        else shelves(name.equals("Filmes") ? Item.MOVIE : Item.SERIES);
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
        FrameLayout hero = new FrameLayout(this);
        column.addView(hero, -1, -2);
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

        if (recentMovies != null) { fillHero(hero); fillCatalog(catalog); return; }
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
        }, ok -> { fillHero(hero); fillCatalog(catalog); });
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

    /** Filme em destaque: imagem grande, sinopse e botões. */
    private void fillHero(FrameLayout hero) {
        List<Item> source = topMovies.isEmpty() ? recentMovies : topMovies;
        if (source.isEmpty()) return;
        Item item = source.get((int) (System.currentTimeMillis() / 86400000L % source.size()));

        hero.setBackgroundResource(R.drawable.panel);
        ImageView art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(art, new FrameLayout.LayoutParams(Ui.dp(this, 520), Ui.dp(this, 236), Gravity.END));
        Ui.cover(art, item.image);
        View shade = new View(this);
        shade.setBackgroundResource(R.drawable.scrim);
        hero.addView(shade, -1, Ui.dp(this, 236));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.setPadding(Ui.dp(this, 20), 0, 0, 0);
        TextView tag = Ui.text(this, "EM DESTAQUE", 12);
        tag.setTextColor(0xFF7FD4FF);
        tag.setLetterSpacing(0.2f);
        text.addView(tag);
        TextView title = Ui.text(this, item.name, 28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(title);
        TextView plot = Ui.text(this, "", 13);
        plot.setTextColor(0xFFB9C9E4);
        plot.setMaxLines(3);
        plot.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(plot);
        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), 0, 0);
        Button watch = Ui.button(this, "▶  Assistir");
        watch.setOnClickListener(v -> startActivity(new Intent(this, DetailActivity.class)
                .putExtra("item", item.toJson()).putExtra("autoplay", true)));
        Button more = Ui.button(this, "Mais informações");
        more.setOnClickListener(v -> details(item));
        actions.addView(watch);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-2, -2);
        gap.leftMargin = Ui.dp(this, 10);
        actions.addView(more, gap);
        text.addView(actions);
        hero.addView(text, Ui.dp(this, 470), Ui.dp(this, 236));

        new Thread(() -> {
            try {
                org.json.JSONObject info = new org.json.JSONObject(
                        Xtream.get(x.api("&action=get_vod_info&vod_id=" + item.id))).optJSONObject("info");
                if (info == null) return;
                String about = info.optString("plot", info.optString("description"));
                org.json.JSONArray back = info.optJSONArray("backdrop_path");
                String picture = back != null && back.length() > 0 ? back.optString(0) : "";
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    plot.setText(about.equals("null") ? "" : about);
                    if (!picture.isEmpty()) Ui.cover(art, picture);
                });
            } catch (Exception | OutOfMemoryError e) {
                android.util.Log.w("GTV", e);
            }
        }).start();
    }

    private void fillCatalog(LinearLayout into) {
        row(into, "Filmes adicionados recentemente", recentMovies);
        row(into, "Top 10 • mais bem avaliados", topMovies);
        row(into, "Séries atualizadas", recentSeries);
    }

    private void row(LinearLayout into, String title, List<Item> items) {
        if (items.isEmpty()) return;
        TextView heading = Ui.heading(this, title);
        into.addView(heading);
        Cards cards = new Cards(Cards.Style.POSTER, (item, pos) -> details(item));
        cards.loop = !title.equals("Continuar assistindo") && !title.equals("Minha lista");
        cards.ranked = title.startsWith("Top 10");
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

    // ---------- Filmes e Séries: fileiras por categoria ----------

    private void shelves(String kind) {
        String type = kind.equals(Item.MOVIE) ? "vod" : kind;
        RecyclerView rows = new RecyclerView(this);
        rows.setLayoutManager(new Shelves.TopLayout(this));
        rows.setItemAnimator(null);
        rows.setFocusable(false);
        rows.setClipToPadding(false);
        rows.setPadding(0, 0, 0, Ui.dp(this, 120));
        content.addView(rows);
        load(() -> categories(type), list -> {
            if (list.isEmpty()) { status.setText("Nenhuma categoria."); return; }
            shelves = new Shelves(this, x, kind, list, (item, pos) -> details(item));
            rows.setAdapter(shelves);
            focusFirst(rows);
        });
    }

    private List<Item> categories(String type) throws Exception {
        List<Item> out = new ArrayList<>();
        x.each("&action=get_" + type + "_categories", f -> {
            Item c = new Item();
            c.id = String.valueOf(f.get("category_id"));
            c.name = String.valueOf(f.get("category_name"));
            out.add(c);
        });
        return out;
    }

    /** Leva o controle do menu direto para o primeiro item carregado. */
    private void focusFirst(RecyclerView list) {
        list.postDelayed(() -> {
            if (currentTab.hasFocus() && list.getChildCount() > 0) list.getChildAt(0).requestFocus();
        }, 100);
    }

    // ---------- Canais ----------

    private void channels() {
        LinearLayout columns = new LinearLayout(this);
        Cards shown = new Cards(Cards.Style.CHANNEL, null);
        List<Item> current = shown.items;
        Cards channels = new Cards(Cards.Style.CHANNEL, (item, pos) -> play(current, pos));
        channels.loop = true;
        Cards[] names = new Cards[1];
        names[0] = new Cards(Cards.Style.CATEGORY, (category, pos) -> {
            names[0].selected = category.id;
            names[0].notifyItemRangeChanged(0, names[0].getItemCount());
            channels.set(new ArrayList<>());
            current.clear();
            load(() -> {
                List<Item> out = new ArrayList<>();
                x.each("&action=get_live_streams&category_id=" + category.id,
                        f -> out.add(Xtream.item(Item.LIVE, f)));
                return out;
            }, out -> {
                current.addAll(out);
                channels.set(out);
                if (out.isEmpty()) status.setText("Nada nesta categoria.");
            });
        });
        RecyclerView left = list(new LinearLayoutManager(this), names[0]);
        columns.addView(left, new LinearLayout.LayoutParams(Ui.dp(this, 220), -1));
        columns.addView(list(new LinearLayoutManager(this), channels), new LinearLayout.LayoutParams(0, -1, 1));
        content.addView(columns);
        load(() -> categories("live"), out -> {
            names[0].set(out);
            focusFirst(left);
        });
    }

    // ---------- Buscar ----------

    private void search() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        EditText input = Ui.input(this, "OK para digitar o nome", InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        // o teclado só abre quando a pessoa aperta OK no campo
        input.setShowSoftInputOnFocus(false);
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        input.setOnClickListener(v -> keyboard.showSoftInput(input, 0));
        column.addView(input, -1, -2);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.addView(results);
        column.addView(scroll);
        content.addView(column);
        input.setOnEditorActionListener((v, action, event) -> {
            if (event != null && event.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0);
            String q = input.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (q.length() < 2) {
                status.setText("Digite pelo menos 2 letras.");
                return true;
            }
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
                else results.postDelayed(() -> results.getChildAt(1).requestFocus(), 100);
            });
            return true;
        });
        currentTab.requestFocus();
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

    @Override
    protected void onDestroy() {
        if (shelves != null) shelves.close();
        super.onDestroy();
    }

    private void logout() {
        startActivity(new Intent(this, LoginActivity.class).putExtra("edit", true));
        finish();
    }
}
