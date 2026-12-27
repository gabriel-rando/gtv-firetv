package art.rocchastudio.gtv;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** Acesso à API Xtream Codes e dados de login salvos no aparelho. */
final class Xtream {
    final String server, user, pass;

    Xtream(String server, String user, String pass) {
        String s = server.trim();
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        this.server = s.replaceFirst("^(https?://[^/]+/.*):\\d+$", "$1");
        this.user = user.trim();
        this.pass = pass.trim();
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("gtv", Context.MODE_PRIVATE);
    }

    static Xtream load(Context c) {
        SharedPreferences p = prefs(c);
        String s = p.getString("server", "");
        return s.isEmpty() ? null : new Xtream(s, p.getString("user", ""), p.getString("pass", ""));
    }

    void save(Context c) {
        prefs(c).edit().putString("server", server).putString("user", user).putString("pass", pass).apply();
    }

    String api(String extra) {
        return server + "/player_api.php?username=" + Uri.encode(user) + "&password=" + Uri.encode(pass) + extra;
    }

    /** kind: live, movie ou series */
    String stream(String kind, String id, String ext) {
        return server + "/" + kind + "/" + Uri.encode(user) + "/" + Uri.encode(pass) + "/" + id + "." + ext;
    }

    static InputStream open(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "GTV/1.0");
        return c.getInputStream();
    }

    static String get(String address) throws IOException {
        try (InputStream in = open(address)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    interface Visitor { void visit(Map<String, String> fields); }

    /** Lê listas enormes item por item, sem carregar tudo na memória do Fire Stick. */
    void each(String query, Visitor visitor) throws IOException {
        try (JsonReader r = new JsonReader(new InputStreamReader(open(api(query)), "UTF-8"))) {
            r.beginArray();
            Map<String, String> fields = new HashMap<>();
            while (r.hasNext()) {
                fields.clear();
                r.beginObject();
                while (r.hasNext()) {
                    String name = r.nextName();
                    JsonToken t = r.peek();
                    if (t == JsonToken.STRING || t == JsonToken.NUMBER) fields.put(name, r.nextString());
                    else r.skipValue();
                }
                r.endObject();
                visitor.visit(fields);
            }
            r.endArray();
        }
    }

    static Item item(String kind, Map<String, String> f) {
        Item i = new Item();
        i.kind = kind;
        i.id = text(f, kind.equals(Item.SERIES) ? "series_id" : "stream_id");
        i.name = text(f, "name");
        i.image = text(f, kind.equals(Item.SERIES) ? "cover" : "stream_icon");
        String ext = text(f, "container_extension");
        i.ext = ext.isEmpty() ? "mp4" : ext;
        i.rating = number(text(f, "rating"));
        i.added = (long) number(text(f, kind.equals(Item.SERIES) ? "last_modified" : "added"));
        return i;
    }

    private static String text(Map<String, String> f, String key) {
        String v = f.get(key);
        return v == null ? "" : v;
    }

    static double number(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
