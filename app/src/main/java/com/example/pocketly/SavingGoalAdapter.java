package com.example.pocketly;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Adapter danh sách mục tiêu tiết kiệm (P5). */
public class SavingGoalAdapter extends RecyclerView.Adapter<SavingGoalAdapter.ViewHolder> {

    public interface Listener {
        void onDeposit(SavingGoal goal);
        void onEdit(SavingGoal goal);
        void onDelete(SavingGoal goal);
    }

    private final List<SavingGoal> items = new ArrayList<>();
    private final Listener listener;

    public SavingGoalAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<SavingGoal> goals) {
        items.clear();
        if (goals != null) {
            items.addAll(goals);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_saving_goal, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SavingGoal goal = items.get(position);
        Context ctx = holder.itemView.getContext();

        holder.tvGoalName.setText(goal.name);

        int pct = goal.getProgressPercent();
        holder.tvGoalPercent.setText(String.format(Locale.US, "%d%%", pct));
        holder.tvGoalAmounts.setText(ctx.getString(
                R.string.saving_progress_format,
                Money.format(goal.savedAmount),
                Money.format(goal.targetAmount)));
        holder.progressGoal.setProgress(pct);

        int indicatorColor;
        if (goal.isCompleted()) {
            indicatorColor = ContextCompat.getColor(ctx, R.color.success_300);
            holder.tvGoalStatus.setText(R.string.saving_status_done);
            holder.tvGoalStatus.setTextColor(indicatorColor);
            holder.tvGoalMonthly.setText(R.string.saving_completed_label);
            holder.tvGoalMonthly.setTextColor(indicatorColor);
        } else if (goal.isOverdue()) {
            indicatorColor = ContextCompat.getColor(ctx, R.color.error_300);
            holder.tvGoalStatus.setText(R.string.saving_status_overdue);
            holder.tvGoalStatus.setTextColor(indicatorColor);
            holder.tvGoalMonthly.setText(ctx.getString(
                    R.string.saving_monthly_format,
                    Money.format(goal.getMonthlyNeeded())));
            holder.tvGoalMonthly.setTextColor(indicatorColor);
        } else {
            indicatorColor = ContextCompat.getColor(ctx, R.color.primary_300);
            holder.tvGoalStatus.setText(ctx.getString(
                    R.string.saving_status_months_left, goal.getMonthsRemaining()));
            holder.tvGoalStatus.setTextColor(indicatorColor);
            holder.tvGoalMonthly.setText(ctx.getString(
                    R.string.saving_monthly_format,
                    Money.format(goal.getMonthlyNeeded())));
            holder.tvGoalMonthly.setTextColor(ContextCompat.getColor(ctx, R.color.grey_700));
        }
        holder.progressGoal.setIndicatorColor(indicatorColor);

        String deadlineDisp = goal.getDeadlineDisplay();
        if (!deadlineDisp.isEmpty()) {
            holder.tvGoalDeadline.setVisibility(View.VISIBLE);
            holder.tvGoalDeadline.setText(ctx.getString(R.string.saving_deadline_format, deadlineDisp));
        } else {
            holder.tvGoalDeadline.setVisibility(View.GONE);
        }

        holder.btnDeposit.setOnClickListener(v -> listener.onDeposit(goal));
        holder.btnEdit.setOnClickListener(v -> listener.onEdit(goal));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(goal));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvGoalName;
        final TextView tvGoalStatus;
        final TextView tvGoalAmounts;
        final TextView tvGoalPercent;
        final LinearProgressIndicator progressGoal;
        final TextView tvGoalDeadline;
        final TextView tvGoalMonthly;
        final Button btnDeposit;
        final Button btnEdit;
        final ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvGoalName = itemView.findViewById(R.id.tvGoalName);
            tvGoalStatus = itemView.findViewById(R.id.tvGoalStatus);
            tvGoalAmounts = itemView.findViewById(R.id.tvGoalAmounts);
            tvGoalPercent = itemView.findViewById(R.id.tvGoalPercent);
            progressGoal = itemView.findViewById(R.id.progressGoal);
            tvGoalDeadline = itemView.findViewById(R.id.tvGoalDeadline);
            tvGoalMonthly = itemView.findViewById(R.id.tvGoalMonthly);
            btnDeposit = itemView.findViewById(R.id.btnDeposit);
            btnEdit = itemView.findViewById(R.id.btnEdit);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
