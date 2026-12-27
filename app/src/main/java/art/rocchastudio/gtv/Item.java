package art.rocchastudio.gtv;

import org.json.JSONException;
import org.json.JSONObject;

/** Canal, filme, série ou episódio. */
final class Item {
    static final String LIVE = "live", MOVIE = "movie", SERIES = "series", EPISODE = "episode";

    String kind = MOVIE, id = "", name = "", image = "", ext = "mp4";
    String seriesId = "", seriesName = "", plot = "";
    int season, number;
    double rating;
    long added, position, duration;

    String key() { return kind + ":" + id; }

    int percent() { return duration > 0 ? (int) Math.min(100, position * 100 / duration) : 0; }

    String toJson() {
        try {
            return new JSONObject().put("kind", kind).put("id", id).put("name", name).put("image", image)
                    .put("ext", ext).put("seriesId", seriesId).put("seriesName", seriesName)
                    .put("season", season).put("number", number).put("rating", rating)
                    .put("position", position).put("duration", duration).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static Item from(JSONObject o) {
        Item i = new Item();
        i.kind = o.optString("kind", MOVIE);
        i.id = o.optString("id");
        i.name = o.optString("name");
        i.image = o.optString("image");
        i.ext = o.optString("ext", "mp4");
        i.seriesId = o.optString("seriesId");
        i.seriesName = o.optString("seriesName");
        i.season = o.optInt("season");
        i.number = o.optInt("number");
        i.rating = o.optDouble("rating", 0);
        i.position = o.optLong("position");
        i.duration = o.optLong("duration");
        return i;
    }

    static Item parse(String json) {
        try {
            return from(new JSONObject(json));
        } catch (JSONException e) {
            return new Item();
        }
    }
}
