package com.soft.tvlauncher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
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
                holder.iconContainer.animate()
                        .scaleX(1.16f)
                        .scaleY(1.16f)
                        .setDuration(170)
                        .setInterpolator(new OvershootInterpolator(1.2f))
                        .start();
                holder.iconContainer.setElevation(20f);
                holder.title.setTextColor(0xFFFFFFFF);
            } else {
                holder.iconContainer.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(150)
                        .setInterpolator(new OvershootInterpolator(0.8f))
                        .start();
                holder.iconContainer.setElevation(4f);
                holder.title.setTextColor(0xFFCBD5E1);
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
        View iconContainer;
        ImageView icon;
        TextView title;
        TextView subtitle;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            iconContainer = itemView.findViewById(R.id.icon_container);
            icon = itemView.findViewById(R.id.app_icon);
            title = itemView.findViewById(R.id.app_title);
            subtitle = itemView.findViewById(R.id.app_subtitle);
        }
    }
}
