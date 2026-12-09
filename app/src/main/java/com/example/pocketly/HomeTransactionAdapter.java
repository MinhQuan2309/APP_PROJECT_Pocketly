package com.example.pocketly;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Adapter danh sách 5 giao dịch gần nhất trên Trang chủ (P1). */
public class HomeTransactionAdapter extends RecyclerView.Adapter<HomeTransactionAdapter.ViewHolder> {

    public interface Listener {
        void onTransactionClick(HomeRepository.RecentTransaction transaction);
    }

    private final List<HomeRepository.RecentTransaction> items = new ArrayList<>();
    private final Listener listener;

    public HomeTransactionAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<HomeRepository.RecentTransaction> transactions) {
        items.clear();
        if (transactions != null) {
            items.addAll(transactions);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_home_transaction, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HomeRepository.RecentTransaction item = items.get(position);
        Context ctx = holder.itemView.getContext();

        int color = CategoryRepository.parseColor(item.categoryColor);
        holder.ivCategoryIcon.setImageResource(CategoryRepository.getIconResId(item.categoryIcon));
        holder.ivCategoryIcon.setImageTintList(ColorStateList.valueOf(color));
        holder.ivCategoryIcon.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 38)));

        holder.tvCategoryName.setText(item.categoryName);
        holder.tvSubtitle.setText(buildSubtitle(item));

        long signedAmount = item.isIncome() ? item.amount : -item.amount;
        holder.tvAmount.setText(Money.formatSigned(signedAmount));
        int amountColor = item.isIncome() ? R.color.success_300 : R.color.error_300;
        holder.tvAmount.setTextColor(ContextCompat.getColor(ctx, amountColor));

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTransactionClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String buildSubtitle(HomeRepository.RecentTransaction item) {
        StringBuilder sb = new StringBuilder();
        if (item.note != null && !item.note.trim().isEmpty()) {
            sb.append(item.note.trim()).append(" · ");
        }
        sb.append(item.walletName);
        String dateLabel = HomeRepository.formatDateLabel(item.date);
        if (!dateLabel.isEmpty()) {
            sb.append(" · ").append(dateLabel);
        }
        return sb.toString();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCategoryIcon;
        final TextView tvCategoryName;
        final TextView tvSubtitle;
        final TextView tvAmount;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCategoryIcon = itemView.findViewById(R.id.ivCategoryIcon);
            tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
            tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
            tvAmount = itemView.findViewById(R.id.tvAmount);
        }
    }
}
