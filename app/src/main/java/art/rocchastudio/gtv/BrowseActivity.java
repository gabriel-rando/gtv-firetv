package art.rocchastudio.gtv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Abas no topo, categorias à esquerda, conteúdo à direita. */
public class BrowseActivity extends Activity {
    static final class Item {
        final String id, name, ext;
        Item(String id, String name, String ext) { this.id = id; this.name = name; this.ext = ext; }
        @Override public String toString() { return name; }
    }

    private static final String LIVE = "live", MOVIE = "movie", SERIES = "series";

    private Xtream x;
    private String tab = LIVE;
    private ArrayAdapter<Item> categories, items;
    private final List<Item> allItems = new ArrayList<>();
    private ListView categoryList, itemList;
    private TextView status;
    private EditText search;
    private int request;           // descarta respostas antigas
    private boolean inEpisodes;
    private String lastCategory;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        x = Xtream.load(this);
        if (x == null) { logout(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout bar = new LinearLayout(this);
        addTab(bar, "Canais", LIVE);
        addTab(bar, "Filmes", MOVIE);
        addTab(bar, "Séries", SERIES);
        search = Ui.input(this, "Buscar nesta categoria", InputType.TYPE_CLASS_TEXT);
        bar.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        Button account = Ui.button(this, "Conta");
        account.setOnClickListener(v -> logout());
        bar.addView(account);
        root.addView(bar);

        status = Ui.text(this, "", 14);
        root.addView(status);

        LinearLayout columns = new LinearLayout(this);
        categories = adapter();
        items = adapter();
        categoryList = new ListView(this);
        categoryList.setAdapter(categories);
        itemList = new ListView(this);
        itemList.setAdapter(items);
        columns.addView(categoryList, new LinearLayout.LayoutParams(0, -1, 1));
        columns.addView(itemList, new LinearLayout.LayoutParams(0, -1, 2));
        root.addView(columns, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        categoryList.setOnItemClickListener((p, v, pos, id) -> loadItems(categories.getItem(pos).id));
        itemList.setOnItemClickListener((p, v, pos, id) -> choose(pos));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        loadCategories();
    }

    private ArrayAdapter<Item> adapter() {
        return new ArrayAdapter<Item>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int pos, View reuse, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, reuse, parent);
                t.setTextSize(18);
                return t;
            }
        };
    }

    private void addTab(LinearLayout bar, String label, String kind) {
        Button b = Ui.button(this, label);
        b.setOnClickListener(v -> { tab = kind; loadCategories(); });
        bar.addView(b);
    }

    private interface Parser { List<Item> parse(String json) throws Exception; }
    private interface Done { void accept(List<Item> list); }

    private void fetch(String query, Parser parser, Done done) {
        int mine = ++request;
        status.setText("Carregando...");
        new Thread(() -> {
            List<Item> list = null;
            try {
                list = parser.parse(Xtream.get(x.api(query)));
            } catch (Exception | OutOfMemoryError e) {
                list = null;
            }
            List<Item> result = list;
            runOnUiThread(() -> {
                if (mine != request || isDestroyed()) return;
                if (result == null) {
                    status.setText("Falha ao carregar. Escolha a aba ou categoria para tentar de novo.");
                    return;
                }
                status.setText(result.isEmpty() ? "Nada encontrado." : "");
                done.accept(result);
            });
        }).start();
    }

    private static List<Item> parseList(String json, String idKey, String nameKey) throws Exception {
        JSONArray a = new JSONArray(json);
        List<Item> out = new ArrayList<>(a.length());
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            out.add(new Item(o.optString(idKey), o.optString(nameKey), o.optString("container_extension", "mp4")));
        }
        return out;
    }

    private void loadCategories() {
        inEpisodes = false;
        categories.clear();
        allItems.clear();
        items.clear();
        search.setText("");
        String action = tab.equals(LIVE) ? "get_live_categories"
                : tab.equals(MOVIE) ? "get_vod_categories" : "get_series_categories";
        fetch("&action=" + action, j -> parseList(j, "category_id", "category_name"), list -> {
            categories.addAll(list);
            categoryList.requestFocus();
        });
    }

    private void loadItems(String category) {
        inEpisodes = false;
        lastCategory = category;
        String action = tab.equals(LIVE) ? "get_live_streams"
                : tab.equals(MOVIE) ? "get_vod_streams" : "get_series";
        String idKey = tab.equals(SERIES) ? "series_id" : "stream_id";
        fetch("&action=" + action + "&category_id=" + category, j -> parseList(j, idKey, "name"), this::show);
    }

    private void loadEpisodes(Item series) {
        fetch("&action=get_series_info&series_id=" + series.id, json -> {
            JSONObject root = new JSONObject(json);
            List<JSONArray> seasons = new ArrayList<>();
            JSONObject byNumber = root.optJSONObject("episodes");
            if (byNumber != null) {
                List<String> keys = new ArrayList<>();
                for (Iterator<String> it = byNumber.keys(); it.hasNext(); ) keys.add(it.next());
                keys.sort((a, b) -> a.length() != b.length() ? a.length() - b.length() : a.compareTo(b));
                for (String k : keys) seasons.add(byNumber.getJSONArray(k));
            } else {
                JSONArray arrays = root.getJSONArray("episodes");
                for (int i = 0; i < arrays.length(); i++) seasons.add(arrays.getJSONArray(i));
            }
            List<Item> out = new ArrayList<>();
            for (JSONArray season : seasons) {
                for (int i = 0; i < season.length(); i++) {
                    JSONObject e = season.getJSONObject(i);
                    String label = "T" + e.optString("season", "?") + " E" + e.optString("episode_num", "?")
                            + "  " + e.optString("title");
                    out.add(new Item(e.optString("id"), label, e.optString("container_extension", "mp4")));
                }
            }
            return out;
        }, list -> {
            inEpisodes = true;
            search.setText("");
            show(list);
        });
    }

    private void show(List<Item> list) {
        allItems.clear();
        allItems.addAll(list);
        filter();
        itemList.requestFocus();
    }

    private void filter() {
        String q = search.getText().toString().toLowerCase(Locale.ROOT);
        List<Item> out = new ArrayList<>();
        for (Item i : allItems) if (i.name.toLowerCase(Locale.ROOT).contains(q)) out.add(i);
        items.clear();
        items.addAll(out);
    }

    private void choose(int pos) {
        Item item = items.getItem(pos);
        if (tab.equals(SERIES) && !inEpisodes) { loadEpisodes(item); return; }

        ArrayList<String> urls = new ArrayList<>(), names = new ArrayList<>();
        // Canais e episódios viram uma fila para trocar sem voltar à lista.
        int count = tab.equals(MOVIE) ? 1 : items.getCount();
        for (int i = 0; i < count; i++) {
            Item it = tab.equals(MOVIE) ? item : items.getItem(i);
            urls.add(tab.equals(LIVE) ? x.stream(LIVE, it.id, "ts") : x.stream(tab, it.id, it.ext));
            names.add(it.name);
        }
        int index = tab.equals(MOVIE) ? 0 : pos;
        // Limita a fila: o Intent tem tamanho máximo.
        int from = Math.max(0, index - 100), to = Math.min(urls.size(), index + 100);
        startActivity(new Intent(this, PlayerActivity.class)
                .putStringArrayListExtra("urls", new ArrayList<>(urls.subList(from, to)))
                .putStringArrayListExtra("names", new ArrayList<>(names.subList(from, to)))
                .putExtra("index", index - from)
                .putExtra("live", tab.equals(LIVE)));
    }

    @Override
    public void onBackPressed() {
        if (inEpisodes) {
            // volta à lista de séries da categoria
            loadItems(lastCategory);
            return;
        }
        if (!categoryList.hasFocus()) categoryList.requestFocus();
        else super.onBackPressed();
    }

    private void logout() {
        startActivity(new Intent(this, LoginActivity.class).putExtra("edit", true));
        finish();
    }
}
