package com.soft.tvlauncher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.Locale;

public class AppTableAdapter extends RecyclerView.Adapter<AppTableAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(AppModel app);
    }

    private final List<AppModel> items;
    private final OnItemClickListener listener;

    public AppTableAdapter(List<AppModel> items, OnItemClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app_table_row, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppModel app = items.get(position);
        holder.index.setText(String.format(Locale.getDefault(), "%02d", position + 1));
        holder.title.setText(app.getTitle());
        holder.pkg.setText(app.getPackageName());

        if (app.getIcon() != null) {
            holder.icon.setImageDrawable(app.getIcon());
        } else if (app.getIconRes() != 0) {
            holder.icon.setImageResource(app.getIconRes());
        }

        holder.itemView.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                holder.index.setTextColor(0xFF38BDF8);
                holder.title.setTextColor(0xFFFFFFFF);
                holder.pkg.setTextColor(0xFFCBD5E1);
                holder.action.setTextColor(0xFF38BDF8);
                holder.action.setText("Başlat ↵");
            } else {
                holder.index.setTextColor(0xFF64748B);
                holder.title.setTextColor(0xFFF1F5F9);
                holder.pkg.setTextColor(0xFF64748B);
                holder.action.setTextColor(0xFF94A3B8);
                holder.action.setText("Aç");
            }
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(app);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView index;
        ImageView icon;
        TextView title;
        TextView pkg;
        TextView action;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            index = itemView.findViewById(R.id.row_index);
            icon = itemView.findViewById(R.id.row_icon);
            title = itemView.findViewById(R.id.row_title);
            pkg = itemView.findViewById(R.id.row_package);
            action = itemView.findViewById(R.id.row_action);
        }
    }
}
