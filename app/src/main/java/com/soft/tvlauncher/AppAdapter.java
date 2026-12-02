package com.soft.tvlauncher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class AppAdapter extends RecyclerView.Adapter<AppAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(AppModel app);
    }

    private final List<AppModel> items;
    private final OnItemClickListener listener;

    public AppAdapter(List<AppModel> items, OnItemClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppModel app = items.get(position);
        holder.title.setText(app.getTitle());
        holder.subtitle.setText(app.getSubtitle());

        if (app.getIcon() != null) {
            holder.icon.setImageDrawable(app.getIcon());
        } else if (app.getIconRes() != 0) {
            holder.icon.setImageResource(app.getIconRes());
        }

        holder.itemView.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                v.animate()
                        .scaleX(1.09f)
                        .scaleY(1.09f)
                        .setDuration(150)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                v.setElevation(18f);
                holder.title.setTextColor(0xFFFFFFFF);
            } else {
                v.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(150)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
                v.setElevation(0f);
                holder.title.setTextColor(0xFFE2E8F0);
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
        ImageView icon;
        TextView title;
        TextView subtitle;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.app_icon);
            title = itemView.findViewById(R.id.app_title);
            subtitle = itemView.findViewById(R.id.app_subtitle);
        }
    }
}
