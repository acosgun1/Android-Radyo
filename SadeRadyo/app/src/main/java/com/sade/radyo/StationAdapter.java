package com.sade.radyo;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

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

    public StationAdapter(Favorites favorites, Listener listener) {
        this.favorites = favorites;
        this.listener = listener;
    }

    public void setItems(List<Station> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    public void setCurrentId(String id) {
        currentId = id;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_station, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Station s = items.get(position);
        boolean active = s.id.equals(currentId);
        h.name.setText(active ? "♪  " + s.name : s.name);
        h.info.setText(s.info.isEmpty() ? "Canlı yayın" : s.info);
        h.star.setText(favorites.contains(s) ? "★" : "☆");
        h.row.setBackgroundResource(active ? R.drawable.row_bg_active : R.drawable.row_bg);
        h.row.setOnClickListener(v -> listener.onStationClick(s));
        h.star.setOnClickListener(v -> listener.onFavoriteClick(s));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View row;
        final TextView name;
        final TextView info;
        final MaterialButton star;

        Holder(View v) {
            super(v);
            row = v.findViewById(R.id.row);
            name = v.findViewById(R.id.name);
            info = v.findViewById(R.id.info);
            star = v.findViewById(R.id.star);
        }
    }
}
