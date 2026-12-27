package art.rocchastudio.gtv;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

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

    static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "GTV/1.0");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
