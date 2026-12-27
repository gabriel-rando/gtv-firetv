package art.rocchastudio.gtv;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** "Continuar assistindo" e "Minha lista", guardados no aparelho. */
final class Store {
    static List<Item> list(Context c, String name) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(Xtream.prefs(c).getString(name, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Item.from(a.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        return out;
    }

    private static void write(Context c, String name, List<Item> items) {
        JSONArray a = new JSONArray();
        try {
            for (Item i : items) a.put(new JSONObject(i.toJson()));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        Xtream.prefs(c).edit().putString(name, a.toString()).apply();
    }

    static Item progress(Context c, Item item) {
        for (Item i : list(c, "progress")) if (i.key().equals(item.key())) return i;
        return null;
    }

    /** Uma entrada por filme ou por série, a mais recente primeiro. */
    static void saveProgress(Context c, Item item) {
        List<Item> all = list(c, "progress");
        all.removeIf(i -> i.key().equals(item.key())
                || (!item.seriesId.isEmpty() && i.seriesId.equals(item.seriesId)));
        all.add(0, item);
        while (all.size() > 60) all.remove(all.size() - 1);
        write(c, "progress", all);
    }

    static void removeProgress(Context c, Item item) {
        List<Item> all = list(c, "progress");
        all.removeIf(i -> i.key().equals(item.key()));
        write(c, "progress", all);
    }

    static boolean isFavorite(Context c, Item item) {
        for (Item i : list(c, "favorites")) if (i.key().equals(item.key())) return true;
        return false;
    }

    static void toggleFavorite(Context c, Item item) {
        List<Item> all = list(c, "favorites");
        if (!all.removeIf(i -> i.key().equals(item.key()))) all.add(0, item);
        write(c, "favorites", all);
    }
}
