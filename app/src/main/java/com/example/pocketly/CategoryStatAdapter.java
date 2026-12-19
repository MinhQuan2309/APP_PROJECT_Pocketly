package com.example.pocketly;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Adapter danh sách chi tiết danh mục bên dưới biểu đồ tròn (P2). */
public class CategoryStatAdapter extends RecyclerView.Adapter<CategoryStatAdapter.ViewHolder> {

    public interface Listener {
        void onCategoryClick(StatisticsRepository.CategorySlice slice);
    }

    private final List<StatisticsRepository.CategorySlice> items = new ArrayList<>();
    private final Listener listener;

    public CategoryStatAdapter() {
        this(null);
    }

    public CategoryStatAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<StatisticsRepository.CategorySlice> slices) {
        items.clear();
        if (slices != null) {
            items.addAll(slices);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_stat_category, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StatisticsRepository.CategorySlice item = items.get(position);
        int color = CategoryRepository.parseColor(item.color);

        holder.ivCatIcon.setImageResource(CategoryRepository.getIconResId(item.icon));
        holder.ivCatIcon.setImageTintList(ColorStateList.valueOf(color));
        holder.ivCatIcon.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 38)));

        holder.tvCatName.setText(item.name);
        String pctText = String.format(Locale.US, "%.1f%%", item.percentage);
        holder.tvCatPercent.setText(item.txCount > 0 ? (item.txCount + " GD · " + pctText) : pctText);
        holder.progressCat.setProgress(Math.round(item.percentage));
        holder.progressCat.setProgressTintList(ColorStateList.valueOf(color));
        holder.tvCatAmount.setText(Money.format(item.total));

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCategoryClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCatIcon;
        final TextView tvCatName;
        final TextView tvCatPercent;
        final ProgressBar progressCat;
        final TextView tvCatAmount;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCatIcon = itemView.findViewById(R.id.ivCatIcon);
            tvCatName = itemView.findViewById(R.id.tvCatName);
            tvCatPercent = itemView.findViewById(R.id.tvCatPercent);
            progressCat = itemView.findViewById(R.id.progressCat);
            tvCatAmount = itemView.findViewById(R.id.tvCatAmount);
        }
    }
}
