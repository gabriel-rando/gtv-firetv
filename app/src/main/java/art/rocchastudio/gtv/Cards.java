package art.rocchastudio.gtv;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

/** Listas do app: capas, canais, categorias e episódios. */
final class Cards extends RecyclerView.Adapter<Cards.Holder> {
    enum Style { POSTER, CHANNEL, CATEGORY, EPISODE }

    interface Click { void on(Item item, int position); }

    static final class Holder extends RecyclerView.ViewHolder {
        ImageView image;
        TextView title, detail;
        ProgressBar progress;
        TextView badge;
        Holder(LinearLayout v) { super(v); }
    }

    private final Style style;
    private final Click click;
    final List<Item> items = new ArrayList<>();
    String selected = "";
    boolean ranked;            // mostra 1, 2, 3... sobre a capa
    boolean loop;              // no fim da lista, volta ao começo

    Cards(Style style, Click click) {
        this.style = style;
        this.click = click;
        setHasStableIds(true);
    }

    @Override public long getItemId(int position) { return position; }

    void set(List<Item> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @Override public int getItemCount() {
        return loop && items.size() >= 12 ? items.size() * 1000 : items.size();
    }

    @Override
    public Holder onCreateViewHolder(ViewGroup parent, int type) {
        Context c = parent.getContext();
        LinearLayout box = new LinearLayout(c);
        Holder h = new Holder(box);
        Ui.focusable(box, style == Style.POSTER ? 1.08f : 1.02f);
        int p = Ui.dp(c, 4);
        box.setPadding(p, p, p, p);
        h.title = Ui.text(c, "", style == Style.POSTER ? 12 : 16);
        h.title.setEllipsize(TextUtils.TruncateAt.END);
        h.title.setMaxLines(style == Style.CATEGORY || style == Style.POSTER ? 1 : 2);
        h.progress = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        h.progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF2DB4FF));
        ViewGroup.MarginLayoutParams lp;
        if (style == Style.POSTER) {
            box.setOrientation(LinearLayout.VERTICAL);
            h.image = new ImageView(c);
            h.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            android.widget.FrameLayout art = new android.widget.FrameLayout(c);
            art.addView(h.image, -1, -1);
            h.badge = Ui.text(c, "", 12);
            h.badge.setTypeface(null, android.graphics.Typeface.BOLD);
            art.addView(h.badge, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START));
            box.addView(art, -1, Ui.dp(c, 168));
            box.addView(h.progress, -1, Ui.dp(c, 4));
            box.addView(h.title, -1, -2);
            lp = new RecyclerView.LayoutParams(Ui.dp(c, 120), -2);
        } else {
            box.setGravity(Gravity.CENTER_VERTICAL);
            if (style != Style.CATEGORY) {
                h.image = new ImageView(c);
                boolean episode = style == Style.EPISODE;
                h.image.setScaleType(episode ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
                box.addView(h.image, Ui.dp(c, episode ? 128 : 64), Ui.dp(c, episode ? 72 : 42));
            }
            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(h.title);
            if (style == Style.EPISODE) {
                h.detail = Ui.text(c, "", 12);
                h.detail.setTextColor(0xFF9AA8C0);
                h.detail.setMaxLines(2);
                h.detail.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(h.detail);
                texts.addView(h.progress, -1, Ui.dp(c, 4));
            }
            box.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            lp = new RecyclerView.LayoutParams(-1, -2);
        }
        int m = Ui.dp(c, 5);
        lp.setMargins(m, m, m, m);
        box.setLayoutParams(lp);
        return h;
    }

    @Override
    public void onBindViewHolder(Holder h, int position) {
        Item item = items.get(position % items.size());
        h.title.setText(item.kind.equals(Item.EPISODE) && style == Style.POSTER
                ? item.seriesName + " T" + item.season + " E" + item.number : item.name);
        if (h.image != null) {
            if (style == Style.CHANNEL) Ui.image(h.image, item.image);
            else Ui.cover(h.image, item.image);
        }
        if (h.badge != null) {
            boolean number = ranked;
            boolean rated = !number && item.rating > 0 && item.rating <= 10;
            h.badge.setVisibility(number || rated ? android.view.View.VISIBLE : android.view.View.GONE);
            h.badge.setText(number ? String.valueOf(position % items.size() + 1)
                    : "★ " + String.format(java.util.Locale.ROOT, "%.1f", item.rating));
            h.badge.setTextSize(number ? 44 : 11);
            h.badge.setTextColor(number ? 0xFF7FD4FF : 0xFFFFFFFF);
            h.badge.setShadowLayer(8, 0, 0, 0xFF000000);
            h.badge.setBackgroundColor(number ? 0 : 0xB0061430);
        }
        if (h.detail != null) h.detail.setText(item.plot);
        h.progress.setProgress(item.percent());
        h.progress.setVisibility(item.percent() > 0 ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
        h.itemView.setSelected(style == Style.CATEGORY && item.id.equals(selected));
        h.itemView.setOnClickListener(v -> {
            int now = h.getBindingAdapterPosition();
            if (now >= 0) click.on(items.get(now % items.size()), now % items.size());
        });
    }
}
