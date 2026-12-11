package com.sade.radyo;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Favoriler listesi; basili tutup surukleyerek siralanir. */
public class FavAdapter extends RecyclerView.Adapter<FavAdapter.Holder> {

    public interface Listener {
        void onPlay(Station s, List<Station> all);
        void onRemove(Station s);
        void onMoved(int from, int to);
    }

    private final List<Station> items = new ArrayList<>();
    private final Listener listener;
    private String playingId;

    public FavAdapter(Listener l) {
        listener = l;
    }

    public void setItems(List<Station> list, String playingId) {
        items.clear();
        items.addAll(list);
        this.playingId = playingId;
        notifyDataSetChanged();
    }

    /** Suruklerken gorunumu gunceller, kaydi Listener yapar. */
    public void move(int from, int to) {
        Collections.swap(items, from, to);
        notifyItemMoved(from, to);
    }

    public void commit(int from, int to) {
        listener.onMoved(from, to);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.w_item_fav, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Station s = items.get(position);
        Context c = h.itemView.getContext();
        boolean playing = s.id.equals(playingId);
        h.itemView.setBackgroundResource(Ui.res(c, position % 2 == 1 ? "dRowAlt" : "dRow"));
        h.itemView.setActivated(playing);
        if (h.num != null) h.num.setText(String.format(java.util.Locale.ROOT, Ui.str(c, "rowNumFmt", "%d."), position + 1));
        h.name.setText(s.name);
        h.name.setTextColor(playing ? Ui.a(c, "cRowSelText") : Ui.a(c, "cLcdText"));
        h.tag.setText(playing ? "\u25BA" : s.cc.toUpperCase(java.util.Locale.ROOT));
        h.tag.setTextColor(playing ? Ui.a(c, "cRowSelText") : Ui.a(c, "cLcdText"));
        h.remove.setTextColor(Ui.a(c, "cFav"));
        h.itemView.setOnClickListener(v -> listener.onPlay(s, new ArrayList<>(items)));
        h.remove.setOnClickListener(v -> listener.onRemove(s));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView icon, name, tag, remove, num;
        final View iconBox;
        final android.widget.ImageView logo;

        Holder(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            iconBox = v.findViewById(R.id.iconBox);
            logo = v.findViewById(R.id.logo);
            name = v.findViewById(R.id.name);
            tag = v.findViewById(R.id.tag);
            remove = v.findViewById(R.id.remove);
            num = v.findViewById(R.id.num);
        }
    }
}
