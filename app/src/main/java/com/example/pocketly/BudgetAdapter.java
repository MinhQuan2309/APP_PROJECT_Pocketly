package com.example.pocketly;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.ViewHolder> {

    public interface Listener {
        void onEdit(Budget budget);
        void onDelete(Budget budget);
    }

    private final List<Budget> items = new ArrayList<>();
    private final Listener listener;

    public BudgetAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<Budget> budgets) {
        items.clear();
        if (budgets != null) {
            items.addAll(budgets);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_budget, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Budget item = items.get(position);
        Context ctx = holder.itemView.getContext();

        int catColor = CategoryRepository.parseColor(item.categoryColor);
        holder.ivIcon.setImageResource(CategoryRepository.getIconResId(item.categoryIcon));
        holder.ivIcon.setImageTintList(ColorStateList.valueOf(catColor));
        holder.ivIcon.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(catColor, 38)));

        holder.tvCategoryName.setText(item.categoryName);
        holder.tvSpentLimit.setText(
                Money.format(item.spentAmount) + " / " + Money.format(item.limitAmount));

        int statusColorRes;
        if (item.isOverLimit()) {
            statusColorRes = R.color.error_300;
        } else if (item.isWarning()) {
            statusColorRes = R.color.warning_300;
        } else {
            statusColorRes = R.color.primary_300;
        }
        int statusColor = ContextCompat.getColor(ctx, statusColorRes);

        int percent = item.getPercent();
        holder.tvPercent.setText(percent + "%");
        holder.tvPercent.setTextColor(statusColor);

        holder.progressBudget.setProgress(Math.min(100, percent));
        holder.progressBudget.setIndicatorColor(statusColor);

        long remaining = item.getRemaining();
        if (remaining < 0) {
            holder.tvRemaining.setText(ctx.getString(R.string.budget_over_format, Money.format(-remaining)));
            holder.tvRemaining.setTextColor(ContextCompat.getColor(ctx, R.color.error_300));
        } else {
            holder.tvRemaining.setText(ctx.getString(R.string.budget_remaining_format, Money.format(remaining)));
            int textColor = item.isWarning() ? R.color.warning_300 : R.color.grey_700;
            holder.tvRemaining.setTextColor(ContextCompat.getColor(ctx, textColor));
        }

        holder.itemView.setOnClickListener(v -> listener.onEdit(item));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView tvCategoryName;
        final TextView tvSpentLimit;
        final TextView tvPercent;
        final ImageButton btnDelete;
        final LinearProgressIndicator progressBudget;
        final TextView tvRemaining;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivIcon);
            tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
            tvSpentLimit = itemView.findViewById(R.id.tvSpentLimit);
            tvPercent = itemView.findViewById(R.id.tvPercent);
            btnDelete = itemView.findViewById(R.id.btnDelete);
            progressBudget = itemView.findViewById(R.id.progressBudget);
            tvRemaining = itemView.findViewById(R.id.tvRemaining);
        }
    }
}
