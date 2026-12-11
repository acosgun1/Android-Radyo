package com.sade.radyo;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class StationAdapter extends RecyclerView.Adapter<StationAdapter.Holder> {

    public interface Listener {
        void onStationClick(Station s);
        void onFavoriteClick(Station s);
    }

    private final List<Station> items = new ArrayList<>();
    private final Favorites favorites;
    private final Listener listener;
    private String currentId;
    private boolean showCountry;

    public StationAdapter(Favorites favorites, Listener listener) {
        this.favorites = favorites;
        this.listener = listener;
    }

    public void setItems(List<Station> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    public void setShowCountry(boolean v) {
        showCountry = v;
    }

    public List<Station> getItems() {
        return new ArrayList<>(items);
    }

    public void setCurrentId(String id) {
        if (id == null ? currentId == null : id.equals(currentId)) return;
        currentId = id;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(Ui.win(parent.getContext()) ? R.layout.w_item_station : R.layout.item_station, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Station s = items.get(position);
        Context c = h.itemView.getContext();
        boolean playing = s.id.equals(currentId);
        boolean fav = favorites.contains(s);

        boolean win = Ui.win(c);
        if (win) {
            h.card.setActivated(playing);
            if (h.num != null) h.num.setText((position + 1) + ".");
            h.name.setText(s.name);
            h.name.setTextColor(playing ? 0xFFFFFFFF : Winamp.GREEN);
            h.tag.setText(playing ? "\u25BA" : s.cc.toUpperCase(java.util.Locale.ROOT));
            h.tag.setTextColor(playing ? 0xFFFFFFFF : Winamp.GREEN);
            h.star.setText(fav ? "\u2605" : "\u2606");
            h.star.setTextColor(fav ? Winamp.YELLOW : Winamp.DIM);
            h.card.setOnClickListener(v -> listener.onStationClick(s));
            h.star.setOnClickListener(v -> listener.onFavoriteClick(s));
            return;
        }
        h.card.setBackground(playing
                ? (win ? Ui.box(c, 0xFF0A246A, 0, 1, 0xFF0A246A)
                : Ui.hGradient(c, 0x2EFF5722, Ui.c(c, R.color.card), 12, 1, 0xFFFF5722))
                : Ui.box(c, Ui.c(c, R.color.card), 12, 1, Ui.c(c, R.color.line)));
        h.iconBox.setBackground(Ui.box(c, playing ? 0x38FF5722 : Ui.c(c, R.color.box), 10, 0, 0));
        h.icon.setText(playing ? "📊" : s.icon());
        Ui.loadLogo(h.logo, s, ok -> h.icon.setVisibility(ok ? View.GONE : View.VISIBLE));

        h.name.setText(s.name);
        h.name.setTextColor(playing ? Ui.c(c, R.color.o3) : Ui.c(c, R.color.text));
        h.name.setTypeface(playing ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif-medium", Typeface.NORMAL));

        String t = showCountry && !s.cc.isEmpty() ? Countries.flag(s.cc) + " " + s.tagText() : s.tagText();
        h.tag.setText(playing ? "● Canlı • " + t : t);
        h.tag.setTextColor(playing ? Ui.c(c, R.color.green) : Ui.c(c, R.color.t9e));

        h.star.setText(fav ? "★" : "☆");
        h.star.setTextColor(fav ? Ui.c(c, R.color.star) : Ui.c(c, R.color.star_off));

        h.card.setOnClickListener(v -> listener.onStationClick(s));
        h.star.setOnClickListener(v -> listener.onFavoriteClick(s));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View card;
        final TextView icon, name, tag, star, num;
        final View iconBox;
        final android.widget.ImageView logo;

        Holder(View v) {
            super(v);
            card = v.findViewById(R.id.card);
            icon = v.findViewById(R.id.icon);
            iconBox = v.findViewById(R.id.iconBox);
            logo = v.findViewById(R.id.logo);
            name = v.findViewById(R.id.name);
            tag = v.findViewById(R.id.tag);
            star = v.findViewById(R.id.star);
            num = v.findViewById(R.id.num);
        }
    }
}
